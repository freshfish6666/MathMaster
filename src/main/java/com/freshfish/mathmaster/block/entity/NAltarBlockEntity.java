package com.freshfish.mathmaster.block.entity;

import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.block.NAltarBlock;
import com.freshfish.mathmaster.config.MathMasterConfig;
import com.freshfish.mathmaster.init.ModBlockEntities;
import com.freshfish.mathmaster.init.ModBlocks;
import com.freshfish.mathmaster.ritual.NAltarRitualHandler;
import com.freshfish.mathmaster.ritual.NAltarBloodDifficulty;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** The lower half owns one persistent blood-sacrifice round. */
public final class NAltarBlockEntity extends BlockEntity {
    public static final double RADIUS=10.0;
    public static final ResourceKey<LootTable> REWARD_TABLE=ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath("mathmaster","n/blood_sacrifice"));
    private static final DustParticleOptions PURPLE=new DustParticleOptions(new Vector3f(.42F,.15F,1F),1.8F);
    private int offerings;
    private boolean active;
    private int pulseTicks;
    private boolean indexed;
    private final Set<UUID> counted=new HashSet<>();
    private final Set<UUID> contributors=new HashSet<>();

    public NAltarBlockEntity(BlockPos pos,BlockState state) { super(ModBlockEntities.N_ALTAR.get(),pos,state); }

    public int offerings() { return offerings; }

    public boolean isBloodSacrifice() {
        return level instanceof ServerLevel && !isRemoved() && getBlockState().is(ModBlocks.N_ALTAR.get())
                && NAltarBlock.hasBloodBase(level, worldPosition);
    }

    private void synchronizeMode() {
        if (!(level instanceof ServerLevel server)) return;
        boolean blood=isBloodSacrifice();
        boolean dormant = !NAltarBlock.allowedDimension(server);
        if (dormant) pulseTicks = 0;
        syncHalf(server, worldPosition, getBlockState(), blood, dormant);
        // Structure placement can update the lower half after the upper half's final shape pass.
        BlockPos above = worldPosition.above();
        BlockState upper = server.getBlockState(above);
        if (upper.is(ModBlocks.N_ALTAR.get()) && upper.getValue(NAltarBlock.HALF) == DoubleBlockHalf.UPPER) {
            syncHalf(server, above, upper, blood, dormant);
        }
        if(blood!=active || dormant && (offerings != 0 || !counted.isEmpty())) {
            active=blood;
            offerings=0;
            counted.clear();
            contributors.clear();
            setChanged();
        }
        if(blood && !indexed) { NAltarRitualHandler.register(server,this); indexed=true; }
        else if(!blood && indexed) { NAltarRitualHandler.unregister(server,worldPosition); indexed=false; }
    }

    private static void syncHalf(ServerLevel server, BlockPos pos, BlockState state, boolean blood, boolean dormant) {
        // Older saves can contain both the active rune and the pulse light outside the Overworld.
        BlockState desired = state.setValue(NAltarBlock.BLOOD_SACRIFICE, blood);
        if (dormant) desired = desired.setValue(NAltarBlock.SACRIFICE_GLOW, 0);
        if (state != desired) server.setBlockAndUpdate(pos, desired);
    }

    public static void serverTick(Level level,BlockPos pos,BlockState state,NAltarBlockEntity altar) {
        if(!(level instanceof ServerLevel server)) return;
        altar.synchronizeMode();
        if(altar.active) {
            if(Math.floorMod(server.getGameTime()+pos.asLong(),20)==0) altar.refreshBuffs(server);
            if(altar.offerings>=MathMasterConfig.nAltarOfferings()) altar.finish(server);
        }
        altar.tickPulse(server);
    }

    private void refreshBuffs(ServerLevel server) {
        Vec3 center=Vec3.atCenterOf(worldPosition);
        var effects=NAltarBloodDifficulty.effectsFor(NAltarBloodDifficulty.averageIq(server,center));
        for(Mob mob:server.getEntitiesOfClass(Mob.class,new AABB(center,center).inflate(RADIUS),
                entity -> entity.isAlive() && NAltarRitualHandler.isTarget(entity)
                        && entity.position().distanceToSqr(center)<=RADIUS*RADIUS)) {
            // Vanilla merging retains stronger and longer external effects; no direct attribute writes.
            for(var effect:effects) mob.addEffect(new MobEffectInstance(effect,25,0));
        }
    }

    public void acceptSacrifice(UUID id) {
        acceptSacrifice(id, null);
    }

    public void acceptSacrifice(UUID id, UUID contributor) {
        if(isRemoved() || !(level instanceof ServerLevel) || !level.hasChunkAt(worldPosition)
                || level.getBlockEntity(worldPosition)!=this) return;
        synchronizeMode();
        if(!active || !(level instanceof ServerLevel server) || !counted.add(id)) return;
        if (contributor != null) contributors.add(contributor);
        offerings=Math.min(offerings+1,MathMasterConfig.nAltarOfferings());
        pulseTicks=40;
        server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,worldPosition.getX()+.5,worldPosition.getY()+1,
                worldPosition.getZ()+.5,18,.4,.65,.4,.02);
        setChanged();
        if(offerings>=MathMasterConfig.nAltarOfferings()) finish(server);
    }

    private void finish(ServerLevel server) {
        BlockPos base=worldPosition.below();
        if(!server.getBlockState(base).is(ModBlocks.LINGXU_BLOCK.get())) return;
        // Neighbor updates may reset the round as soon as the base is replaced.
        var participants = Set.copyOf(contributors);
        if(!server.setBlockAndUpdate(base,Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING,getBlockState().getValue(NAltarBlock.FACING)))) return;
        if(server.getBlockEntity(base) instanceof ChestBlockEntity chest) {
            var namedChest=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CHEST);
            namedChest.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    Component.translatable("container.mathmaster.n_altar_reward"));
            chest.applyComponentsFromItemStack(namedChest);
            chest.setLootTable(REWARD_TABLE,server.random.nextLong());
            chest.setChanged();
            for (UUID player : participants) MathAdvancements.award(server.getServer(), player, "geometry/blood");
        }
        synchronizeMode();
    }

    private void tickPulse(ServerLevel server) {
        if(pulseTicks>0 && pulseTicks%5==0) {
            server.sendParticles(PURPLE,worldPosition.getX()+.5,worldPosition.getY()+1,worldPosition.getZ()+.5,
                    Math.max(1,pulseTicks/3),.55,.9,.55,.015);
        }
        int glow=pulseTicks>0 ? (15*pulseTicks+39)/40 : 0;
        BlockState current=getBlockState();
        if(current.getValue(NAltarBlock.SACRIFICE_GLOW)!=glow) {
            server.setBlockAndUpdate(worldPosition,current.setValue(NAltarBlock.SACRIFICE_GLOW,glow));
        }
        if(pulseTicks>0) pulseTicks--;
    }

    @Override public void onLoad() {
        super.onLoad();
        if(level instanceof ServerLevel server && isBloodSacrifice()) {
            NAltarRitualHandler.register(server,this); indexed=true;
        }
    }
    @Override public void setRemoved() {
        if(level instanceof ServerLevel server) NAltarRitualHandler.unregister(server,worldPosition);
        indexed=false;
        super.setRemoved();
    }
    @Override public void onChunkUnloaded() {
        if(level instanceof ServerLevel server) NAltarRitualHandler.unregister(server,worldPosition);
        indexed=false;
    }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.saveAdditional(tag,registries);
        tag.putInt("Offerings",offerings);
        tag.putBoolean("BloodRoundActive",active);
        ListTag ids=new ListTag();
        for(UUID id:counted) ids.add(StringTag.valueOf(id.toString()));
        tag.put("CountedSacrifices",ids);
        ListTag participants = new ListTag();
        for (UUID player : contributors) participants.add(NbtUtils.createUUID(player));
        tag.put("Contributors", participants);
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.loadAdditional(tag,registries);
        offerings=Math.clamp(tag.getInt("Offerings"),0,4096);
        active=tag.getBoolean("BloodRoundActive");
        contributors.clear();
        var participants = tag.getList("Contributors", Tag.TAG_INT_ARRAY);
        for (int i = 0; active && i < Math.min(offerings, participants.size()); i++) {
            if (participants.getIntArray(i).length == 4) contributors.add(NbtUtils.loadUUID(participants.get(i)));
        }
        counted.clear();
        for(var entry:tag.getList("CountedSacrifices",8)) {
            if(counted.size()>=4096) break;
            try { counted.add(UUID.fromString(entry.getAsString())); }
            catch(IllegalArgumentException ignored) { }
        }
        pulseTicks=0;
    }
}
