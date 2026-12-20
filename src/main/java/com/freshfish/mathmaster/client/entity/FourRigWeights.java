package com.freshfish.mathmaster.client.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Solves the hip and hem weights once when the resource is loaded. */
final class FourRigWeights {
    private static final int PARTS = FourRig.Part.values().length;
    private static final int LIMIT = 4;

    private record Point(float x, float y, float z) {
        float distanceSqr(Point other) {
            float dx = x - other.x, dy = y - other.y, dz = z - other.z;
            return dx * dx + dy * dy + dz * dz;
        }
    }

    private FourRigWeights() {}

    static FourRig.Binding[] bindMesh(float[][] corners, boolean armed) {
        var ids = new HashMap<Point, Integer>();
        var positions = new ArrayList<Point>();
        int[] cornerIds = new int[corners.length];
        for (int i = 0; i < corners.length; i++) {
            float[] corner = corners[i];
            var point = new Point(corner[0], corner[1], corner[2]);
            cornerIds[i] = ids.computeIfAbsent(point, key -> {
                positions.add(key);
                return positions.size() - 1;
            });
        }

        List<Set<Integer>> adjacent = new ArrayList<>(positions.size());
        for (int i = 0; i < positions.size(); i++) adjacent.add(new HashSet<>());
        for (int i = 0; i < cornerIds.length; i += 4) {
            for (int j = 0; j < 4; j++) {
                int from = cornerIds[i + j], to = cornerIds[i + ((j + 1) & 3)];
                if (from == to) continue;
                adjacent.get(from).add(to);
                adjacent.get(to).add(from);
            }
        }
        var initial = new FourRig.Binding[positions.size()];
        float[][] field = new float[positions.size()][PARTS];
        for (int i = 0; i < positions.size(); i++) {
            Point p = positions.get(i);
            var binding = FourRig.bind(p.x(), p.y(), p.z(), armed);
            initial[i] = binding;
            for (int j = 0; j < binding.joints().length; j++) {
                field[i][binding.joints()[j]] += binding.weights()[j];
            }
        }
        float[][] next = new float[field.length][PARTS];
        for (int pass = 0; pass < 5; pass++) {
            for (int i = 0; i < field.length; i++) {
                Point p = positions.get(i);
                float factor = smoothing(p, armed);
                if (factor == 0F || adjacent.get(i).isEmpty()) {
                    System.arraycopy(field[i], 0, next[i], 0, PARTS);
                    continue;
                }
                float total = 0F;
                java.util.Arrays.fill(next[i], 0F);
                for (int neighbor : adjacent.get(i)) {
                    float influence = 1F / (.012F + p.distanceSqr(positions.get(neighbor)));
                    total += influence;
                    for (int j = 0; j < PARTS; j++) next[i][j] += influence * field[neighbor][j];
                }
                for (int j = 0; j < PARTS; j++) {
                    next[i][j] = field[i][j] * (1F - factor) + next[i][j] * (factor / total);
                }
            }
            float[][] previous = field;
            field = next;
            next = previous;
        }
        // UV seams can duplicate vertices. Every corner at one position uses
        // the same normalized solution, even when its normal or UV differs.
        var bindings = new FourRig.Binding[positions.size()];
        for (int i = 0; i < bindings.length; i++) {
            Point p = positions.get(i);
            bindings[i] = smoothing(p, armed) > 0F ? compact(field[i], initial[i].sole()) : initial[i];
        }
        if (armed) smoothArmedArm(positions, adjacent, bindings);
        var result = new FourRig.Binding[cornerIds.length];
        for (int i = 0; i < result.length; i++) result[i] = bindings[cornerIds[i]];
        return result;
    }

    private static void smoothArmedArm(List<Point> positions, List<Set<Integer>> adjacent, FourRig.Binding[] bindings) {
        int[] joints = {FourRig.Part.BODY.ordinal(), FourRig.Part.ARM_B.ordinal(),
                FourRig.Part.LEFT_FOREARM.ordinal(), FourRig.Part.LEFT_HAND.ordinal()};
        float[][] weights = new float[positions.size()][];
        float[] blend = new float[positions.size()];
        for (int i = 0; i < positions.size(); i++) {
            Point p = positions.get(i);
            var arm = FourRig.bindArmedArm(p.x(), p.y(), p.z());
            if (arm != null) weights[i] = arm.weights().clone();
            // Smooth across actual mesh edges so the cuff bends as a continuous surface.
            blend[i] = .62F * fade(.14F, .26F, p.x()) * fade(-.95F, -.72F, p.y())
                    * (1F - fade(.12F, .24F, p.y())) * (1F - fade(.17F, .28F, p.z()));
        }
        for (int pass = 0; pass < 8; pass++) {
            float[][] next = weights.clone();
            for (int i = 0; i < weights.length; i++) {
                if (blend[i] == 0 || adjacent.get(i).isEmpty()) continue;
                float[] mean = new float[4];
                float total = 0;
                for (int neighbor : adjacent.get(i)) {
                    float influence = 1F / (.002F + positions.get(i).distanceSqr(positions.get(neighbor)));
                    float[] values = weights[neighbor];
                    if (values == null) mean[0] += influence;
                    else for (int j = 0; j < mean.length; j++) mean[j] += influence * values[j];
                    total += influence;
                }
                for (int j = 0; j < mean.length; j++) {
                    float value = weights[i] == null ? (j == 0 ? 1F : 0F) : weights[i][j];
                    mean[j] = value + blend[i] * (mean[j] / total - value);
                }
                next[i] = mean[0] < .999F ? mean : null;
            }
            weights = next;
        }
        for (int i = 0; i < bindings.length; i++) {
            if (weights[i] != null) bindings[i] = new FourRig.Binding(joints, weights[i], false);
        }
    }

    private static float smoothing(Point p, boolean armed) {
        float waist = armed ? fade(-.20F, -.05F, p.y()) : fade(-.49F, -.16F, p.y());
        return .50F * waist * (1F - fade(.25F, .52F, p.y()))
                * (1F - fade(.25F, .43F, Math.abs(p.x())));
    }

    private static FourRig.Binding compact(float[] field, boolean sole) {
        int[] joints = new int[LIMIT];
        float[] weights = new float[LIMIT];
        float total = 0F;
        int count = 0;
        while (count < LIMIT) {
            int best = 0;
            for (int i = 1; i < field.length; i++) {
                if (field[i] > field[best]) best = i;
            }
            if (field[best] < .008F) break;
            joints[count] = best;
            weights[count++] = field[best];
            total += field[best];
            field[best] = 0F;
        }
        for (int i = 0; i < count; i++) weights[i] /= total;
        return new FourRig.Binding(java.util.Arrays.copyOf(joints, count), java.util.Arrays.copyOf(weights, count), sole);
    }

    private static float fade(float min, float max, float value) {
        float t = Math.max(0F, Math.min(1F, (value - min) / (max - min)));
        return t * t * (3F - 2F * t);
    }
}
