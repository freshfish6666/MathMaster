package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.axiom.AlgebraRing;
import com.freshfish.mathmaster.entity.*;
import com.freshfish.mathmaster.event.ConfirmedDeathEffects;
import com.freshfish.mathmaster.init.ModEntities;
import java.util.*;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Five mixed waves; persistent rosters and native mob/boss properties, independent of IQ. */
@EventBusSubscriber(modid=MathMaster.MODID)
public final class ZenosDreamEncounter {
    public static final Vec3 CENTER=FiveEntity.DREAM_POSITION.add(0,FiveEntity.PLATFORM_HEIGHT,0);
    public static final int BETWEEN_WAVES=60, FAR_DELAY=200;
    public static final double SPAWN_RADIUS=10, FAR_RADIUS=64;
    private static final int SPAWN_SLOTS_PER_TICK = 4;
    private static final int SPAWN_RETRY_TICKS = 8;
    private static final String WAVE="mathmaster_zenos_dream_wave";
    private ZenosDreamEncounter() {}
    public static int count(int wave, int players) { return ZenosDreamWaves.roster(wave,players).size(); }
    public static boolean eligible(ServerPlayer player) {
        var mode=player.gameMode.getGameModeForPlayer();
        return player.isAlive() && !player.isRemoved() && ZenosDream.isDream(player.level())
                && (mode==GameType.SURVIVAL || mode==GameType.ADVENTURE);
    }
    public static void arrived(ServerPlayer player) {
        if(!ZenosDream.isDream(player.level()))return;
        var data=ZenosDreamEncounterData.get(player.serverLevel());
        if(data.greeted.add(player.getUUID())) {
            data.setDirty();player.sendSystemMessage(Component.translatable("message.mathmaster.zenos_dream.greeting"));
        }
    }
    public static boolean member(Mob mob) {
        return mob.level() instanceof ServerLevel level && ZenosDream.isDream(level)
                && mob.getPersistentData().contains(WAVE) && ZenosDreamEncounterData.get(level).active(mob.getUUID());
    }
    private static boolean validTarget(Mob mob, LivingEntity target) {
        return target instanceof ServerPlayer player && player.level()==mob.level() && eligible(player)
                && (!(mob instanceof NineEntity) || !AlgebraRing.digitized(player));
    }
    /** getTarget is authoritative: loss of sight/range, vanilla retargeting and null assignments cannot erase hostility. */
    @Nullable public static LivingEntity target(Mob mob, @Nullable LivingEntity current) {
        if(validTarget(mob,current))return current;
        ServerPlayer nearest=null;double distance=Double.MAX_VALUE;
        for(var player:((ServerLevel)mob.level()).players()) {
            double d=player.distanceToSqr(mob);
            if(validTarget(mob,player) && d<distance) {nearest=player;distance=d;}
        }
        return nearest;
    }
    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if(event.getLevel() instanceof ServerLevel level && ZenosDream.isDream(level)) advance(level);
    }
    static void advance(ServerLevel level) {
        if (ZenosDreamReset.busy()) return;
        var data=ZenosDreamEncounterData.get(level);
        if(data.complete) { ZenosDreamParkour.advance(level); return; }
        if(!ZenosDreamProgress.get(level).secondActivated())return;
        int players=(int)level.players().stream().filter(ZenosDreamEncounter::eligible).count();
        if(players==0 || level.getDifficulty()==Difficulty.PEACEFUL)return;
        if(ZenosDreamFive.ensure(level)==null)return;
        if(data.wave==0) { data.begin(players); announce(level,"message.mathmaster.zenos_dream.wave",data.wave,data.waveSize); }
        if(data.intermission>0) {
            data.intermission--;data.setDirty();
            if(data.intermission>0)return;
            data.begin(players);announce(level,"message.mathmaster.zenos_dream.wave",data.wave,data.waveSize);
        }
        long spawnTick = ++data.spawnTick;
        int spawnBudget = SPAWN_SLOTS_PER_TICK;
        for(var slot:List.copyOf(data.slots.values())) {
            if(slot.resolved)continue;
            var entity=level.getEntity(slot.id);
            if(entity instanceof Mob mob) {
                if(!slot.spawned) {slot.spawned=true;data.setDirty();}
                track(data,slot,mob);
                if(ConfirmedDeathEffects.isConfirmed(mob)) {data.resolve(slot.id);continue;}
                if(!mob.isAlive())continue; // A cancelled death with zero health is not a confirmed kill.
                if(mob.position().distanceToSqr(CENTER)>FAR_RADIUS*FAR_RADIUS) {
                    slot.farTicks++;data.setDirty();
                    if(slot.farTicks>=FAR_DELAY) {mob.discard();data.resolve(slot.id);}
                } else if(slot.farTicks!=0) {slot.farTicks=0;data.setDirty();}
                continue;
            }
            if(entity!=null)continue; // Never replace an unexpected owner of an existing UUID.
            var chunk=new ChunkPos(slot.chunk);
            // At most 21 known slots; short-lived tickets only while eligible players are present.
            level.getChunkSource().addRegionTicket(TicketType.POST_TELEPORT,chunk,2,slot.id.hashCode());
            if(!level.areEntitiesLoaded(slot.chunk) || !level.isPositionEntityTicking(chunk.getMiddleBlockPosition(1)))continue;
            if(slot.spawned) {data.resolve(slot.id);continue;}
            if (spawnBudget == 0 || spawnTick < slot.nextSpawnTick) continue;
            spawnBudget--;
            spawn(level,data,slot);
            // Leave failed slots intact and stagger the next search while other members can spawn.
            if (!slot.spawned) slot.nextSpawnTick = spawnTick + SPAWN_RETRY_TICKS
                    + Math.floorMod(slot.id.hashCode(), 5);
        }
        if(data.slots.isEmpty() || data.slots.values().stream().anyMatch(slot->!slot.resolved))return;
        if(data.wave==ZenosDreamWaves.WAVES) {
            data.complete=true;data.setDirty();announce(level,"message.mathmaster.zenos_dream.complete");
            ZenosDreamParkour.advance(level);
        } else if(data.intermission==0) {data.intermission=BETWEEN_WAVES;data.setDirty();}
    }
    private static void track(ZenosDreamEncounterData data,ZenosDreamEncounterData.Slot slot,Entity entity) {
        long chunk=entity.chunkPosition().toLong();
        if(slot.chunk!=chunk) {slot.chunk=chunk;data.setDirty();}
    }
    private static void spawn(ServerLevel level,ZenosDreamEncounterData data,ZenosDreamEncounterData.Slot slot) {
        Mob mob=slot.kind.type().create(level);
        if(mob==null)return;
        mob.setUUID(slot.id);mob.setPersistenceRequired();mob.setCanPickUpLoot(false);
        if(slot.kind==ZenosDreamWaves.Kind.SKELETON)mob.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.BOW));
        mob.getPersistentData().putInt(WAVE,data.wave);
        for(int attempt=0;attempt<40;attempt++) {
            double angle=level.random.nextDouble()*Math.PI*2, radius=Math.sqrt(level.random.nextDouble())*SPAWN_RADIUS;
            Vec3 point=CENTER.add(Math.cos(angle)*radius,1+level.random.nextDouble(),Math.sin(angle)*radius);
            mob.moveTo(point.x,point.y,point.z,level.random.nextFloat()*360,0);
            BlockPos pos=BlockPos.containing(point);
            if(!level.isPositionEntityTicking(pos) || !level.areEntitiesLoaded(new ChunkPos(pos).toLong())
                    || !level.noCollision(mob,mob.getBoundingBox())
                    || level.players().stream().anyMatch(p->p.isAlive()&&p.position().distanceToSqr(point)<4)
                    || level.getEntitiesOfClass(Mob.class,mob.getBoundingBox().inflate(1),other->other.isAlive()&&!(other instanceof FiveEntity)).size()>0)continue;
            if(level.addFreshEntity(mob)) {slot.spawned=true;track(data,slot,mob);data.setDirty();}
            return; // A cancelled spawn retries this slot later; never silently shrink the wave.
        }
    }
    @SubscribeEvent public static void leaving(EntityLeaveLevelEvent event) {
        if(!(event.getEntity() instanceof Mob mob) || !(event.getLevel() instanceof ServerLevel level)
                || !ZenosDream.isDream(level) || !mob.getPersistentData().contains(WAVE))return;
        var data=ZenosDreamEncounterData.get(level);var slot=data.slots.get(mob.getUUID());
        if(slot==null || slot.resolved)return;
        track(data,slot,mob);
        var reason=mob.getRemovalReason();
        if(reason!=null && reason!=Entity.RemovalReason.UNLOADED_TO_CHUNK && reason!=Entity.RemovalReason.UNLOADED_WITH_PLAYER)
            data.resolve(slot.id);
    }
    @SubscribeEvent public static void joining(EntityJoinLevelEvent event) {
        if(!(event.getEntity() instanceof Mob mob) || !(event.getLevel() instanceof ServerLevel level)
                || !mob.getPersistentData().contains(WAVE))return;
        var dream=level.getServer().getLevel(ZenosDream.LEVEL);
        if(dream==null)return;
        var data=ZenosDreamEncounterData.get(dream);var slot=data.slots.get(mob.getUUID());
        if(!ZenosDream.isDream(level) || data.complete || slot==null || slot.resolved) {
            // Never let a resolved/out-of-dimension actor reappear after the next wave has begun.
            event.setCanceled(true);data.resolve(mob.getUUID());
        }
    }
    private static void announce(ServerLevel level,String key,Object... args) {
        for(var player:level.players())player.sendSystemMessage(Component.translatable(key,args));
    }
}
