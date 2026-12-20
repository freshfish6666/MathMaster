package com.freshfish.mathmaster.client.entity;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.Direction;

final class SteveRig {
    static final String LOWER = "lower";
    private static final String HINGE = "hinge";
    private static final Set<Direction> SIDES =
            Set.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);
    private static final Set<Direction> UPPER_FACES =
            Set.of(Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);

    private SteveRig() {}

    static ModelPart player(ModelPart vanilla) {
        return player(vanilla, false);
    }

    static ModelPart player(ModelPart vanilla, boolean slim) {
        Map<String, ModelPart> parts = vanillaParts(vanilla, "head", "hat", "body", "jacket", "ear", "cloak");
        int width = slim ? 3 : 4;
        splitLimbs(vanilla, parts, false, 0.0F, width);
        parts.put("right_sleeve", limb(vanilla, "right_sleeve", 1 - width, -2, 40, 32, .25F, false, 64, width));
        parts.put("left_sleeve", limb(vanilla, "left_sleeve", -1, -2, 48, 48, .25F, false, 64, width));
        parts.put("right_pants", limb(vanilla, "right_pants", -2, 0, 0, 32, .25F, false, 64));
        parts.put("left_pants", limb(vanilla, "left_pants", -2, 0, 0, 48, .25F, false, 64));
        return new ModelPart(List.of(), parts);
    }

    static ModelPart armor(ModelPart vanilla, float shell) {
        Map<String, ModelPart> parts = vanillaParts(vanilla, "head", "hat", "body");
        splitLimbs(vanilla, parts, true, shell, 4);
        return new ModelPart(List.of(), parts);
    }

    private static Map<String, ModelPart> vanillaParts(ModelPart vanilla, String... names) {
        Map<String, ModelPart> parts = new LinkedHashMap<>();
        for (String name : names) {
            parts.put(name, vanilla.getChild(name));
        }
        return parts;
    }

    private static void splitLimbs(ModelPart vanilla, Map<String, ModelPart> parts, boolean armor, float shell, int width) {
        int height = armor ? 32 : 64;
        float legShell = armor ? shell - .1F : shell;
        parts.put("right_arm", limb(vanilla, "right_arm", 1 - width, -2, 40, 16, shell, false, height, width));
        parts.put("left_arm", limb(vanilla, "left_arm", -1, -2, armor ? 40 : 32, armor ? 16 : 48,
                shell, armor, height, width));
        parts.put("right_leg", limb(vanilla, "right_leg", -2, 0, 0, 16, legShell, false, height));
        parts.put("left_leg", limb(vanilla, "left_leg", -2, 0, armor ? 0 : 16, armor ? 16 : 48,
                legShell, armor, height));
    }

    private static ModelPart limb(ModelPart vanilla, String name, float x, float y, int u, int v,
                                  float shell, boolean mirror, int textureHeight) {
        return limb(vanilla, name, x, y, u, v, shell, mirror, textureHeight, 4);
    }

    private static ModelPart limb(ModelPart vanilla, String name, float x, float y, int u, int v,
                                  float shell, boolean mirror, int textureHeight, int width) {
        float halfShell = shell * .5F;
        var upper = cube(u, v, x, y - halfShell, width, 6, shell, halfShell, mirror, textureHeight, UPPER_FACES);
        var lower = cube(u, v + 6, x, halfShell, width, 6, shell, halfShell, mirror, textureHeight, SIDES);
        // The underside of the glove or boot keeps the unsplit cube's original UVs.
        var end = cube(u, v, x, halfShell, width, 6, shell, halfShell, mirror, textureHeight, Set.of(Direction.UP));
        var filler = cube(u, v + 5, x, -1.5F, width, 3, shell - .08F, .12F, mirror, textureHeight,
                Set.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN));
        PartPose joint = PartPose.offset(0, y + 6, 0);
        return part(List.of(upper), Map.of(
                LOWER, part(List.of(lower, end), Map.of(), joint),
                HINGE, part(List.of(filler), Map.of(), joint)), vanilla.getChild(name).getInitialPose());
    }

    private static ModelPart.Cube cube(int u, int v, float x, float y, int width, float length,
                                       float shell, float yShell, boolean mirror, int textureHeight,
                                       Set<Direction> faces) {
        return new ModelPart.Cube(u, v, x, y, -2, width, length, 4, shell, yShell, shell, mirror,
                64, textureHeight, faces);
    }

    private static ModelPart part(List<ModelPart.Cube> cubes, Map<String, ModelPart> children, PartPose pose) {
        ModelPart result = new ModelPart(cubes, children);
        result.setInitialPose(pose);
        result.loadPose(pose);
        return result;
    }

    static void bend(ModelPart limb, float pitch) {
        limb.getChild(LOWER).xRot = pitch;
        limb.getChild(HINGE).xRot = pitch * .5F;
    }

    static void copyLimb(ModelPart source, ModelPart dest) {
        dest.copyFrom(source);
        dest.getChild(LOWER).copyFrom(source.getChild(LOWER));
        dest.getChild(HINGE).copyFrom(source.getChild(HINGE));
    }
}
