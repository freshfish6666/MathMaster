package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.EndParadox;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.dialogue.DialogueScript;
import com.freshfish.mathmaster.event.ConfirmedDeathEffects;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.network.FourDialoguePayload;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** A single hall guardian's throne, dialogue sessions, and challenge handoff. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class FourHallChallenge {
    public static final ResourceLocation SCRIPT = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "four_challenge");
    private static final String MARKER = "MathMasterHallGuardian";
    private static final String ANCHOR = "MathMasterHallThrone";
    private static final String CHALLENGED = "MathMasterHallChallenged";
    private static final String CONTRIBUTORS = "FourContributors";
    private static final double PROTECTION_RADIUS = 4;
    private static final double TALK_RANGE_SQUARED = 36;

    private static final class ScriptHolder {
        static final DialogueScript GRAPH = load();

        private static DialogueScript load() {
            String path = "/assets/" + SCRIPT.getNamespace() + "/dialogue/" + SCRIPT.getPath() + ".json";
            try (var in = Objects.requireNonNull(FourHallChallenge.class.getResourceAsStream(path), path);
                 var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                return DialogueScript.parse(JsonParser.parseReader(reader).getAsJsonObject());
            } catch (IOException exception) {
                throw new IllegalStateException("Could not read " + path, exception);
            }
        }
    }

    private record Session(ServerPlayer player, UUID token, int revision, String node) {}

    private final FourEntity owner;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Set<UUID> contributors = new HashSet<>();
    private boolean guardian;
    private BlockPos anchor;

    FourHallChallenge(FourEntity owner) {
        this.owner = owner;
    }

    boolean challenged() { return guardian && !owner.awaitsHallChallenge(); }

    void recordDamage(ServerPlayer player) {
        if (challenged() && !player.isSpectator() && !player.isFakePlayer()) contributors.add(player.getUUID());
    }

    // Armed-form recovery to 50% is not a new challenge. Only a full heal erases contributions.
    void fullRecovery() { if (!contributors.isEmpty()) contributors.clear(); }

    void read(CompoundTag tag) {
        guardian = tag.getBoolean(MARKER);
        anchor = NbtUtils.readBlockPos(tag, ANCHOR).orElse(null);
        if (guardian && !tag.getBoolean(CHALLENGED)) owner.setAwaitingHallChallenge(true);
        contributors.clear();
        if (challenged() && owner.getHealth() < owner.getMaxHealth()) {
            for (Tag id : tag.getList(CONTRIBUTORS, Tag.TAG_INT_ARRAY)) {
                if (id instanceof IntArrayTag array && array.size() == 4) contributors.add(NbtUtils.loadUUID(id));
            }
        }
    }

    void save(CompoundTag tag) {
        if (!guardian) return;
        tag.putBoolean(MARKER, true);
        tag.put(ANCHOR, NbtUtils.writeBlockPos(anchor()));
        tag.putBoolean(CHALLENGED, !owner.awaitsHallChallenge());
        if (!contributors.isEmpty()) {
            var players = new ListTag();
            for (UUID id : contributors) players.add(NbtUtils.createUUID(id));
            tag.put(CONTRIBUTORS, players);
        }
    }

    private BlockPos anchor() {
        return anchor == null ? owner.blockPosition() : anchor;
    }

    private void placeGuardian(BlockPos throne) {
        guardian = true;
        anchor = throne.immutable();
        Vec3 feet = Vec3.atBottomCenterOf(anchor);
        owner.moveTo(feet.x, feet.y, feet.z, 180, 0);
        owner.setAwaitingHallChallenge(true);
    }

    void waitAtThrone() {
        if (anchor == null) anchor = owner.blockPosition();
        Vec3 feet = Vec3.atBottomCenterOf(anchor);
        if (owner.distanceToSqr(feet) > 1e-6) owner.setPos(feet);
        owner.setDeltaMovement(Vec3.ZERO);
        owner.resetFallDistance();
        sessions.values().removeIf(session -> {
            if (canTalk(session.player())) return false;
            close(session);
            return true;
        });
        Player focus = owner.level().getNearestPlayer(owner.getX(), owner.getY(), owner.getZ(), 12,
                entity -> entity instanceof Player player && player.isAlive() && !player.isSpectator()
                        && owner.hasLineOfSight(player));
        if (focus != null) {
            Vec3 delta = focus.getEyePosition().subtract(owner.getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
            float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance()));
            float turn = Mth.approachDegrees(owner.getYRot(), yaw, 12);
            owner.setYRot(turn);
            owner.setYBodyRot(turn);
            owner.setYHeadRot(turn);
            owner.setXRot(Mth.approachDegrees(owner.getXRot(), Mth.clamp(pitch, -30, 30), 8));
        }
    }

    private boolean canTalk(ServerPlayer player) {
        return owner.awaitsHallChallenge() && owner.isAlive() && player.isAlive() && !player.isSpectator()
                && player.connection.isAcceptingMessages() && player.level() == owner.level()
                && owner.distanceToSqr(player) <= TALK_RANGE_SQUARED;
    }

    void open(ServerPlayer player) {
        if (!canTalk(player)) return;
        var session = new Session(player, UUID.randomUUID(), 0, ScriptHolder.GRAPH.start());
        sessions.put(player.getUUID(), session);
        send(session, session.node());
    }

    void select(ServerPlayer player, FourDialoguePayload.Select request) {
        var session = sessions.get(player.getUUID());
        if (session == null || session.player() != player || !session.token().equals(request.token())) return;
        if (request.choice() == FourDialoguePayload.Select.CLOSE || !canTalk(player)) {
            sessions.remove(player.getUUID());
            close(session);
            return;
        }
        if (session.revision() != request.revision() || !session.node().equals(request.node())) return;
        ScriptHolder.GRAPH.nodes().get(session.node()).target(request.choice())
                .ifPresent(target -> advance(session, target));
    }

    private void advance(Session session, String target) {
        if (target.isEmpty()) {
            sessions.remove(session.player().getUUID());
            close(session);
            return;
        }
        if (target.equals("begin")) {
            if (session.player().isCreative() || owner.level().getDifficulty() == Difficulty.PEACEFUL) {
                target = "unavailable";
            } else if (!takeEmblem(session.player())) {
                target = "missing";
            } else {
                owner.setAwaitingHallChallenge(false);
                owner.setTarget(session.player());
                closeAll();
                return;
            }
        }
        var next = new Session(session.player(), session.token(), session.revision() + 1, target);
        sessions.put(session.player().getUUID(), next);
        send(next, next.node());
        if (target.equals("identity")) EndParadox.onIdentity(session.player());
    }

    private static boolean takeEmblem(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (!stack.is(ModItems.PARADOX_EMBLEM.get())) continue;
            stack.shrink(1);
            inventory.setChanged();
            return true;
        }
        return false;
    }

    private void send(Session session, String node) {
        PacketDistributor.sendToPlayer(session.player(), new FourDialoguePayload(owner.getId(), session.token(),
                session.revision(), node));
    }

    private void close(Session session) {
        if (session.player().connection.isAcceptingMessages()) send(session, "");
    }

    void closeAll() {
        sessions.values().forEach(this::close);
        sessions.clear();
    }

    @SubscribeEvent
    public static void registerCommand(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mathmasterhall").requires(source -> source.hasPermission(2))
                .then(Commands.literal("guardian").then(Commands.argument("throne", BlockPosArgument.blockPos())
                        .executes(context -> {
                            var source = context.getSource();
                            BlockPos throne = BlockPosArgument.getLoadedBlockPos(context, "throne");
                            var four = ModEntities.FOUR.get().create(source.getLevel());
                            if (four != null) {
                                four.hallChallenge().placeGuardian(throne);
                                if (source.getLevel().noCollision(four) && source.getLevel().addFreshEntity(four)) {
                                    source.sendSuccess(() -> Component.translatable("commands.mathmaster.hall.guardian"), false);
                                    return 1;
                                }
                            }
                            source.sendFailure(Component.translatable("commands.mathmaster.hall.guardian_failed"));
                            return 0;
                        }))));
    }

    @SubscribeEvent
    public static void preventDuplicate(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.loadedFromDisk()
                || !(event.getEntity() instanceof FourEntity four) || !four.hallChallenge().guardian) return;
        BlockPos throne = four.hallChallenge().anchor();
        if (!level.getEntities(ModEntities.FOUR.get(), existing -> existing != four && existing.isAlive()
                && existing.hallChallenge().guardian && throne.equals(existing.hallChallenge().anchor())).isEmpty()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void leavePower(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof FourEntity four) || !(four.level() instanceof ServerLevel level)
                || !four.hallChallenge().challenged()) return;
        Vec3 position = four.position();
        BlockPos throne = four.hallChallenge().anchor();
        ConfirmedDeathEffects.defer(event, "four_hall_power", () -> FourPowerOrb.leaveAt(level, position, throne));
        var players = Set.copyOf(four.hallChallenge().contributors);
        ConfirmedDeathEffects.defer(event, "four_hall_victory", () -> {
            for (UUID player : players) MathAdvancements.award(level.getServer(), player, "end/defeat");
        });
    }

    @SubscribeEvent
    public static void protectFromMining(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && protectedAt(level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void protectFromMobs(LivingDestroyBlockEvent event) {
        if (protectedAt(event.getEntity().level(), event.getPos())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void protectFromExplosion(ExplosionEvent.Detonate event) {
        if (!event.getLevel().isClientSide()) {
            event.getAffectedBlocks().removeIf(pos -> protectedAt(event.getLevel(), pos));
        }
    }

    private static boolean protectedAt(Level level, BlockPos pos) {
        return !level.getEntitiesOfClass(FourEntity.class, new AABB(pos).inflate(PROTECTION_RADIUS + .01),
                four -> four.isAlive() && four.awaitsHallChallenge()
                        && four.hallChallenge().anchor().distSqr(pos) <= PROTECTION_RADIUS * PROTECTION_RADIUS)
                .isEmpty();
    }
}
