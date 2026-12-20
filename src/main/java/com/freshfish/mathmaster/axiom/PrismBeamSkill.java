package com.freshfish.mathmaster.axiom;

import com.freshfish.mathmaster.imprint.ImprintEffects;
import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.intelligence.IntelligenceManager;
import com.freshfish.mathmaster.menu.AxiomCaseMenu;
import com.freshfish.mathmaster.network.PrismBeamStatePayload;
import com.freshfish.mathmaster.pollution.DigitalPollutionManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import top.theillusivec4.curios.api.event.CurioChangeEvent;

/** Equipment, charge, IQ snapshot, four pulses and cleanup are all server authoritative. */
@net.neoforged.fml.common.EventBusSubscriber(modid = MathMaster.MODID)
public final class PrismBeamSkill {
    public static final int CHARGE_TICKS = 30, RELEASE_TICKS = 40, COOLDOWN_TICKS = 300, RETRY_TICKS = 40;
    public static final double RADIUS = .25;
    private static final ResourceLocation SLOW = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,"prism_cast_slow");
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,"charged_light"));
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private PrismBeamSkill() {}
    public static float damage(int iq) { return (float)(4 + .06 * Math.clamp(iq,0,200)); }
    public static double range(int iq) { return 12 + .04 * Math.clamp(iq,0,200); }
    public static int phase(ServerPlayer player) {
        var session=SESSIONS.get(player.getUUID()); return session==null ? 0 : session.released ? 2 : 1;
    }
    public static void press(ServerPlayer player) {
        if (!validPlayer(player) || !GeometricPrism.SKILL_ID.equals(GeometricPrism.selectedSkill(player)) || SESSIONS.containsKey(player.getUUID())) return;
        int cooldown=player.getData(ModAttachments.AXIOM_SKILL_DATA).getPrismCooldownTicks();
        if (AxiomCooldownHandler.applyRingBypass(player,cooldown)>0) {
            player.displayClientMessage(Component.translatable("message.mathmaster.prism.cooldown",(cooldown+19)/20),true); return;
        }
        GeodesicSkill.cancel(player);
        PlayfairAxiomSkill.cancel(player,false);
        ReturnSkill.cancel(player);
        var session=new Session(player);
        SESSIONS.put(player.getUUID(),session);
        var speed=player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed!=null) {
            speed.removeModifier(SLOW);
            speed.addTransientModifier(new AttributeModifier(SLOW,-.6,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        sync(player,session);
    }
    public static void heartbeat(ServerPlayer player) {
        var session=SESSIONS.get(player.getUUID());
        if(session!=null && !session.released) session.lastInput=player.level().getGameTime();
    }
    /** Releasing the key only cancels a charge; a fired beam completes without holding the key. */
    public static void release(ServerPlayer player) {
        var session=SESSIONS.get(player.getUUID());
        if(session!=null && !session.released) cancel(player);
    }
    public static void cancel(ServerPlayer player) {
        var session=SESSIONS.remove(player.getUUID());
        var speed=player.getAttribute(Attributes.MOVEMENT_SPEED);
        if(speed!=null) speed.removeModifier(SLOW);
        if(session==null) return;
        if(!session.released) setCooldown(player,RETRY_TICKS);
        send(player,new PrismBeamStatePayload(player.getId(),0,0,player.getEyePosition(),Vec3.ZERO,0));
    }
    private static void setCooldown(ServerPlayer player,int ticks) {
        var data=player.getData(ModAttachments.AXIOM_SKILL_DATA);
        data.setPrismCooldownTicks(Math.max(data.getPrismCooldownTicks(),AxiomCooldownHandler.applyRingBypass(player,ticks)));
    }
    public static void enforceEquipment(ServerPlayer player) {
        if(!GeometricPrism.isEquipped(player)) return;
        if(player.containerMenu instanceof AxiomCaseMenu menu) menu.ejectGeometry(player);
        EquippedAxiomCase.find(player).ifPresent(box -> {
            if(!(player.containerMenu instanceof AxiomCaseMenu menu) || !menu.isSource(box))
                GeometricPrism.ejectGeometry(player,box);
        });
    }
    @SubscribeEvent public static void onCurioChange(CurioChangeEvent event) {
        if(event.getEntity() instanceof ServerPlayer player) {
            enforceEquipment(player);
            if(!GeometricPrism.isEquipped(player)) cancel(player);
        }
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if(!(event.getEntity() instanceof ServerPlayer player)) return;
        enforceEquipment(player);
        var session=SESSIONS.get(player.getUUID());
        if(session==null) {
            var speed=player.getAttribute(Attributes.MOVEMENT_SPEED);
            if(speed!=null) speed.removeModifier(SLOW);
            return;
        }
        if(!validPlayer(player) || player.level().dimension()!=session.dimension
                || !GeometricPrism.SKILL_ID.equals(GeometricPrism.selectedSkill(player))) { cancel(player); return; }
        if(!session.released) {
            if(player.level().getGameTime()-session.lastInput>15) { cancel(player); return; }
            if(++session.charged>=CHARGE_TICKS) {
                session.released=true;
                session.direction=player.getLookAngle().normalize();
                session.yaw=player.getYRot(); session.pitch=player.getXRot();
                int iq=IntelligenceManager.getEffectiveIq(player);
                session.damage=damage(iq); session.range=range(iq);
                setCooldown(player,AlgebraRing.reduceCooldown(AlgebraRing.equipped(player),COOLDOWN_TICKS));
                DigitalPollutionManager.add(player,AlgebraRing.pollutionCost(player,6));
                ImprintEffects.onAxiomCast(player);
                if(!player.isAlive() || SESSIONS.get(player.getUUID())!=session) return;
                pulse(player,session);
            }
        } else {
            player.setYRot(session.yaw);
            player.setXRot(session.pitch);
            player.setYHeadRot(session.yaw);
            if(++session.emitted>=RELEASE_TICKS) { cancel(player); return; }
            if(session.emitted%10==0) pulse(player,session);
        }
        if(player.isAlive() && SESSIONS.get(player.getUUID())==session) sync(player,session);
    }
    private static boolean validPlayer(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isPassenger()
                && GeometricPrism.isEquipped(player);
    }
    public static double clippedLength(LivingEntity player,Vec3 direction,double range) {
        Vec3 start=player.getEyePosition(),end=start.add(direction.scale(range));
        return player.level().clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player))
                .getLocation().distanceTo(start);
    }
    private static void pulse(ServerPlayer player,Session session) {
        Vec3 start=player.getEyePosition();
        double length=clippedLength(player,session.direction,session.range);
        if(length<1E-4) return;
        Vec3 end=start.add(session.direction.scale(Math.max(0,length-1E-4)));
        var source=new DamageSource(player.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DAMAGE),player);
        for(var victim:player.level().getEntitiesOfClass(LivingEntity.class,new AABB(start,end).inflate(RADIUS),
                target -> target!=player && target.isAlive() && !target.isSpectator())) {
            var hit=victim.getBoundingBox().inflate(RADIUS).clip(start,end);
            if(victim.getBoundingBox().inflate(RADIUS).contains(start) || hit.isPresent()) {
                // The widened beam must not reach a target whose body is behind a wall.
                Vec3 point=hit.orElse(start);
                var box=victim.getBoundingBox();
                Vec3 body=new Vec3(Math.clamp(point.x,box.minX,box.maxX),
                        Math.clamp(point.y,box.minY,box.maxY),Math.clamp(point.z,box.minZ,box.maxZ));
                var obstacle=player.level().clip(new ClipContext(start,body,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player));
                if(obstacle.getLocation().distanceTo(start)+1E-4>=start.distanceTo(body)) victim.hurt(source,session.damage);
            }
        }
    }
    private static void sync(ServerPlayer player,Session session) {
        Vec3 direction=session.released ? session.direction : player.getLookAngle();
        double distance=session.released ? session.range : range(IntelligenceManager.getEffectiveIq(player));
        send(player,new PrismBeamStatePayload(player.getId(),session.released?2:1,
                session.released?RELEASE_TICKS-session.emitted:CHARGE_TICKS-session.charged,
                player.getEyePosition(),direction,clippedLength(player,direction,distance)));
    }
    private static void send(ServerPlayer player,PrismBeamStatePayload payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,payload);
    }
    @SubscribeEvent public static void death(LivingDeathEvent event) {
        if(event.getEntity() instanceof ServerPlayer player) cancel(player);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if(event.getEntity() instanceof ServerPlayer player) cancel(player);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if(event.getEntity() instanceof ServerPlayer player) cancel(player);
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if(event.getEntity() instanceof ServerPlayer player) cancel(player);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { SESSIONS.clear(); }
    private static final class Session {
        final ResourceKey<Level> dimension;
        int charged,emitted;
        long lastInput;
        boolean released;
        float damage;
        float yaw,pitch;
        double range;
        Vec3 direction=Vec3.ZERO;
        Session(ServerPlayer player) { dimension=player.level().dimension(); lastInput=player.level().getGameTime(); }
    }
}
