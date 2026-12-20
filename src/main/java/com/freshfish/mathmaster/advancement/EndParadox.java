package com.freshfish.mathmaster.advancement;

import com.freshfish.mathmaster.MathMaster;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** The two conversations belong to the listener, regardless of their order or either NPC's fate. */
public final class EndParadox {
    private static final ResourceLocation FAMILIAR =
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "end/familiar");

    private EndParadox() {}

    static void onCaptive(ServerPlayer player) {
        mark(player, "captive");
    }

    public static void onIdentity(ServerPlayer player) {
        mark(player, "identity");
    }

    private static void mark(ServerPlayer player, String criterion) {
        if (player.isFakePlayer()) return;
        var entry = player.server.getAdvancements().get(FAMILIAR);
        if (entry != null && entry.value().criteria().containsKey(criterion)) {
            player.getAdvancements().award(entry, criterion);
        }
    }
}
