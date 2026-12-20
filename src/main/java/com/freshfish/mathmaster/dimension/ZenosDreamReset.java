package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FiveEntity;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModBlocks;
import com.freshfish.mathmaster.mixin.DreamResetChunksAccess;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Generation-stamped restoration also invalidates unloaded terrain/entities, without deleting live region files. */
@EventBusSubscriber(modid=MathMaster.MODID)
public final class ZenosDreamReset {
    private static final Map<Long,Work> WORK=new LinkedHashMap<>();
    private static final java.util.Queue<Runnable> LOADS=new java.util.concurrent.ConcurrentLinkedQueue<>();
    private static final TicketType<Long> TICKET=TicketType.create("mathmaster_dream_reset",Long::compare);
    private static final String ENTITY_GENERATION="mathmaster_dream_generation";
    private static boolean restoring, pendingNotice;
    private ZenosDreamReset() {}
    /** Only an explicit whole-dream reset blocks global gameplay; remote repairs are independent. */
    public static boolean busy() { return pendingNotice; }
    public static boolean reset(MinecraftServer server) {
        var level=server.getLevel(ZenosDream.LEVEL);if(level==null||!WORK.isEmpty()||busy())return false;
        // Resolve protected/failed evacuation before changing challenge state or terrain.
        for(var p:List.copyOf(level.players())) if(!p.isAlive()||!ZenosDream.leave(p))return false;
        var epoch=ZenosDreamResetData.get(level);if(epoch.generation==Long.MAX_VALUE)return false;
        epoch.generation++;epoch.setDirty();pendingNotice=true;
        replace(level,"mathmaster_zenos_dream_progress",new ZenosDreamProgress());
        replace(level,"mathmaster_zenos_dream_encounter",new ZenosDreamEncounterData());
        replace(level,"mathmaster_zenos_dream_parkour",new ZenosDreamParkourData());
        replace(level,"mathmaster_zenos_dream_black_fog",new ZenosDreamBlackFogData());
        ZenosDreamBlackFog.clearTransient();
        for(var entity:level.getAllEntities()) if(!(entity instanceof Player)&&!entity.getUUID().equals(FiveEntity.DREAM_UUID))entity.discard();
        for(var holder:((DreamResetChunksAccess)level.getChunkSource().chunkMap).mathmaster$resetChunks()) {
            var chunk=holder.getFullChunkFuture().getNow(ChunkHolder.UNLOADED_LEVEL_CHUNK).orElse(null);if(chunk!=null)enqueue(level,chunk);
        }
        // Prepare all authored gameplay chunks before permitting a new entry; remote old chunks restore on load.
        for(int x=-1;x<=12;x++)for(int z=-2;z<=1;z++)enqueue(level,level.getChunk(x,z));
        server.getPlayerList().getPlayers().forEach(p->{ZenosDreamAtmosphere.sync(p,true);ZenosDreamEncounterMusic.sync(p,true);ZenosDreamBlackFog.sync(p,true);});
        return true;
    }
    private static void replace(ServerLevel level,String name,net.minecraft.world.level.saveddata.SavedData data) {
        data.setDirty();level.getDataStorage().set(name,data);
    }
    private static void enqueue(ServerLevel level,LevelChunk chunk) {
        long generation=ZenosDreamResetData.get(level).generation;
        if(generation==0||chunk.getData(ModAttachments.DREAM_GENERATION)==generation)return;
        long key=chunk.getPos().toLong();
        if(!WORK.containsKey(key)) {WORK.put(key,new Work(chunk,level.getMinBuildHeight()));level.getChunkSource().addRegionTicket(TICKET,chunk.getPos(),0,key);}
    }
    static boolean chunkReady(ServerLevel level,int x,int z) {
        var chunk=level.getChunk(x,z);
        long generation=ZenosDreamResetData.get(level).generation;
        if(generation==0||chunk.getData(ModAttachments.DREAM_GENERATION)==generation)return true;
        enqueue(level,chunk);return false;
    }
    static boolean entryReady(ServerLevel level,net.minecraft.world.phys.Vec3 destination) {
        if(busy())return false;
        boolean ready=true;
        // Evaluate every required chunk; short-circuiting here would enqueue only one per entry attempt.
        for(int x=-1;x<=0;x++)for(int z=-1;z<=0;z++)ready &= chunkReady(level,x,z);
        return chunkReady(level,net.minecraft.util.Mth.floor(destination.x)>>4,net.minecraft.util.Mth.floor(destination.z)>>4)&&ready;
    }
    @SubscribeEvent public static void load(ChunkEvent.Load event) {
        if(event.getLevel() instanceof ServerLevel level&&ZenosDream.isDream(level)&&event.getChunk() instanceof LevelChunk chunk) {
            Runnable loaded=()-> {
                if(event.isNewChunk()) {
                    // Fresh flat terrain is already correct. Never turn view-distance generation into reset work.
                    chunk.setData(ModAttachments.DREAM_GENERATION,ZenosDreamResetData.get(level).generation);
                    chunk.setUnsaved(true);
                } else enqueue(level,chunk);
            };
            // Attachment-only stamping is safe here. Tickets for old chunks wait until FULL promotion.
            if(event.isNewChunk()&&level.getServer().isSameThread())loaded.run();
            else LOADS.add(loaded);
        }
    }
    @SubscribeEvent public static void entity(EntityJoinLevelEvent event) {
        if(!(event.getLevel() instanceof ServerLevel level)||!ZenosDream.isDream(level)||event.getEntity() instanceof Player)return;
        if(restoring) {event.setCanceled(true);event.getEntity().discard();return;}
        var entity=event.getEntity();long generation=ZenosDreamResetData.get(level).generation;
        if(event.loadedFromDisk()&&entity.getPersistentData().getLong(ENTITY_GENERATION)<generation&&!entity.getUUID().equals(FiveEntity.DREAM_UUID)) {
            event.setCanceled(true);entity.discard();return;
        }
        entity.getPersistentData().putLong(ENTITY_GENERATION,generation);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void tick(LevelTickEvent.Post event) {
        if(event.getLevel() instanceof ServerLevel level&&ZenosDream.isDream(level))advance(level);
    }
    static void advance(ServerLevel level) {
        for(Runnable load;(load=LOADS.poll())!=null;)load.run();
        if(WORK.isEmpty())return;
        var entry=WORK.entrySet().iterator().next();var work=entry.getValue();var chunk=work.chunk;
        level.getChunkSource().addRegionTicket(TICKET,chunk.getPos(),0,entry.getKey());
        var pos=new BlockPos.MutableBlockPos();int end=Math.min(work.y+64,level.getMaxBuildHeight());
        restoring=true;
        try {
        for(int y=work.y;y<end;y++)for(int x=0;x<16;x++)for(int z=0;z<16;z++) {
            pos.set(chunk.getPos().getMinBlockX()+x,y,chunk.getPos().getMinBlockZ()+z);
            var state=y>=ZenosDreamWater.BOTTOM&&y<=ZenosDreamWater.TOP?ModBlocks.DIGITALLY_POLLUTED_WATER.get().defaultBlockState():Blocks.AIR.defaultBlockState();
            if(!chunk.getBlockState(pos).equals(state))level.setBlock(pos,state,18);
        }
        } finally {restoring=false;}
        work.y=end;
        if(end==level.getMaxBuildHeight()) {
            chunk.setData(ModAttachments.DREAM_GENERATION,ZenosDreamResetData.get(level).generation);chunk.setUnsaved(true);
            WORK.remove(entry.getKey());level.getChunkSource().removeRegionTicket(TICKET,chunk.getPos(),0,entry.getKey());
            if(WORK.isEmpty()) {
                ZenosDream.prepare(level);
                if(pendingNotice) {pendingNotice=false;level.getServer().getPlayerList().broadcastSystemMessage(net.minecraft.network.chat.Component.translatable("commands.mathmaster.zenos_dream.reset_complete"),false);}
            }
        }
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event){WORK.clear();LOADS.clear();pendingNotice=restoring=false;}
    private static final class Work {final LevelChunk chunk;int y;Work(LevelChunk chunk,int y){this.chunk=chunk;this.y=y;}}
}
