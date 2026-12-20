package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.client.PrismBeamRenderer;
import com.freshfish.mathmaster.entity.QAltarRitualEntity;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import static com.freshfish.mathmaster.entity.QAltarRitualEntity.*;

/** Animate the same named cuboids as the complete D statue. Coordinates below are item-model pixels. */
public final class QAltarRitualRenderer extends EntityRenderer<QAltarRitualEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "models/item/q_altar.json");
    private static final ResourceLocation STONE = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "block/q_altar");
    private final List<Piece> pieces;

    public QAltarRitualRenderer(EntityRendererProvider.Context context) {
        super(context);
        var sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(STONE);
        List<Piece> loaded;
        try (var reader = context.getResourceManager().openAsReader(MODEL)) {
            loaded = bake(JsonParser.parseReader(reader).getAsJsonObject(), sprite);
        } catch (IOException | RuntimeException failure) {
            LogUtils.getLogger().warn("Cannot animate Q altar model {}", MODEL, failure);
            loaded = List.of();
        }
        pieces = loaded;
    }

    static List<Piece> bake(com.google.gson.JsonObject json, TextureAtlasSprite sprite) {
        var elements = BlockModel.fromString(json.toString()).getElements();
        var names = json.getAsJsonArray("elements");
        var bakery = new FaceBakery();
        List<Piece> result = new ArrayList<>();
        for (int i = 0; i < elements.size(); i++) {
            var e = elements.get(i);
            var label = names.get(i).getAsJsonObject().get("name");
            String name = label == null ? "" : label.getAsString();
            // The plinth would otherwise spin through the summoner as four full-width slabs.
            boolean base = name.startsWith("Basalt ") || name.equals("Recessed brass") || name.equals("Honed top");
            int cols = base ? 4 : 1, rows = base ? 2 : 1;
            for (int col = 0; col < cols; col++) for (int row = 0; row < rows; row++) {
                float dx = (e.to.x - e.from.x) / cols, dz = (e.to.z - e.from.z) / rows;
                var from = new Vector3f(e.from.x + dx * col, e.from.y, e.from.z + dz * row);
                var to = new Vector3f(from.x + dx, e.to.y, from.z + dz);
                var faces = new ArrayList<BakedQuad>();
                for (var entry : e.faces.entrySet()) {
                    var side = entry.getKey();
                    var face = base ? tile(entry.getValue(), side, col, row) : entry.getValue();
                    faces.add(bakery.bakeQuad(from, to, face, sprite, side, BlockModelRotation.X0_Y0, e.rotation, e.shade));
                }
                result.add(new Piece(base ? name + " " + (col * rows + row) : name,
                        (from.x + to.x) / 2, (from.y + to.y) / 2, (from.z + to.z) / 2, faces));
            }
        }
        return result;
    }

    // Preserve the continuous texture across the 4 x 2 cuts, including the reversed back and bottom UVs.
    private static BlockElementFace tile(BlockElementFace face, Direction side, int col, int row) {
        float[] uv = face.uv().uvs;
        float u = switch (side) {
            case WEST -> row / 2F;
            case EAST -> (1 - row) / 2F;
            case NORTH -> (3 - col) / 4F;
            default -> col / 4F;
        };
        float du = side.getAxis() == Direction.Axis.X ? .5F : .25F;
        float v = side == Direction.UP ? row / 2F : side == Direction.DOWN ? (1 - row) / 2F : 0;
        float dv = side.getAxis() == Direction.Axis.Y ? .5F : 1;
        var slice = new BlockFaceUV(new float[]{Mth.lerp(u, uv[0], uv[2]), Mth.lerp(v, uv[1], uv[3]),
                Mth.lerp(u + du, uv[0], uv[2]), Mth.lerp(v + dv, uv[1], uv[3])}, face.uv().rotation);
        return new BlockElementFace(face.cullForDirection(), face.tintIndex(), face.texture(), slice);
    }

    @Override public ResourceLocation getTextureLocation(QAltarRitualEntity ritual) { return TextureAtlas.LOCATION_BLOCKS; }

    @Override public void render(QAltarRitualEntity ritual, float yaw, float partial, PoseStack pose,
            MultiBufferSource buffers, int light) {
        float t = ritual.age(partial);
        if (t >= END) return;
        float look = ritual.lookYaw();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-ritual.facing().toYRot()));
        pose.scale(1F / 16, 1F / 16, 1F / 16);
        pose.translate(-8, 14.75, -8);
        draw(pose, buffers, t, look, light, false);
        draw(pose, buffers, t, look, LightTexture.FULL_BRIGHT, true);
        if (t >= SNAP && t < SHATTER) cracks(pose, buffers, t);
        pose.popPose();
    }

    private void draw(PoseStack pose, MultiBufferSource buffers, float t, float look, int light, boolean luminous) {
        var consumer = buffers.getBuffer(luminous ? RenderType.eyes(TextureAtlas.LOCATION_BLOCKS)
                : RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS));
        for (Piece piece : pieces) {
            if (t >= SNAP + 20 && piece.detaches()) continue;
            pose.pushPose();
            float glow = piece.animate(pose, t, look);
            pose.scale(16, 16, 16);
            if (!luminous || glow > 0) {
                for (var face : piece.faces) {
                    consumer.putBulkData(pose.last(), face, luminous ? glow : 1, luminous ? glow * .78F : 1,
                            luminous ? glow * .4F : 1, 1, light, OverlayTexture.NO_OVERLAY);
                }
            }
            pose.popPose();
        }
    }

    record Piece(String name, float x, float y, float z, List<BakedQuad> faces) {
        boolean chain() { return name.contains(" rail ") || name.contains(" bridge ") || name.startsWith("Connector"); }
        boolean detaches() { return chain() || name.startsWith("Tail"); }

        float animate(PoseStack pose, float age, float look) {
            float t = Math.min(FREEZE, age);
            boolean chain = chain();
            boolean tail = name.startsWith("Tail");
            boolean ring = tail || name.equals("West") || name.equals("East") || name.startsWith("Crown") || name.startsWith("Return");
            boolean loose = chain || tail;
            float elapsed = age - (loose ? SNAP : SHATTER);
            float lift = smooth(t, 30, SNAP);
            float glow = 0;
            if (ring) {
                float spin = Math.min(1, t / SNAP);
                float shake = t > SNAP && t < FREEZE ? 4 * Mth.sin(2 * t) : 0;
                rotate(pose, Axis.ZP, -360 * spin * spin * spin + shake, 8, 19.75F, 2);
                glow = smooth(t, 14, 60);
            } else if (name.equals("Bowed head")) {
                float up = smooth(t, 30, 61);
                rotate(pose, Axis.YP, look * up, x, y, z);
                rotate(pose, Axis.XP, -22.5F * up, x, y, z);
            } else if (name.startsWith("Bound ") || name.equals("Manacle")) {
                rotate(pose, Axis.ZP, 28 * lift + 14 * smooth(t, SNAP, 77), 14, 12.25F, 9);
                if (name.equals("Manacle")) glow = smooth(t, 26, 31);
            } else if (chain) {
                pose.translate(14.5, -9.15, 9.5);
                pose.mulPose(Axis.ZP.rotationDegrees(-10.7F * lift));
                pose.scale(1, 1 + .085F * lift, 1);
                pose.translate(-14.5, 9.15, -9.5);
                glow = smooth(t, 16 + y, 21 + y);
            } else if (name.startsWith("Sword ") || name.startsWith("Edge ") || name.equals("Guard") || name.equals("Grip")) {
                rotate(pose, Axis.XP, -38 * lift, 2, 12.25F, 9);
            } else if (name.startsWith("Recessed brass") || name.equals("Anchor")) {
                glow = smooth(t, 0, 10);
            }
            if (elapsed > 0) {
                float fraction = Mth.clamp(elapsed / 20, 0, 1);
                int seed = Integer.rotateLeft(name.hashCode() * 0x9e3779b9, 11);
                float side = x == 8 ? ((seed & 1) == 0 ? -1 : 1) : Math.signum(x - 8);
                float speed = 19 + (seed & 15);
                float height = 17 + (seed >> 5 & 15);
                pose.translate(side * speed * fraction, (height - 37 * fraction) * fraction,
                        ((seed >> 9 & 31) - 15) * fraction);
                pose.translate(x, y, z);
                pose.mulPose(Axis.XP.rotationDegrees(side * fraction * 290));
                pose.mulPose(Axis.ZP.rotationDegrees(speed * fraction * 11));
                float scale = Math.max(.001F, 1 - smooth(fraction, .12F, 1));
                pose.scale(scale, scale, scale);
                pose.translate(-x, -y, -z);
            }
            return glow;
        }
    }

    private static float smooth(float t, float start, float end) {
        float f = Mth.clamp((t - start) / (end - start), 0, 1);
        return f * f * (3 - 2 * f);
    }

    private static void rotate(PoseStack pose, Axis axis, float angle, float x, float y, float z) {
        pose.translate(x, y, z);
        pose.mulPose(axis.rotationDegrees(angle));
        pose.translate(-x, -y, -z);
    }

    private static void cracks(PoseStack pose, MultiBufferSource buffers, float t) {
        float f = smooth(t, SNAP, FREEZE);
        fissure(pose, buffers, f, 11.08, 8,8, 6.9,6, 8,5.3, 5.5,3, 6,1, 5,-3, 6,-5, 4.6,-9.6);
        fissure(pose, buffers, f, 11.08, 8,8, 10,9.5, 9,10.3, 11,12.8);
        fissure(pose, buffers, f, 11.08, 8,8, 10,5, 9,4, 12,2.6);
        fissure(pose, buffers, smooth(t, 82, FREEZE), 15.08, 5,-10.1, 3,-11.2, 4,-12.8, 1,-14.7);
        fissure(pose, buffers, smooth(t, 82, FREEZE), 15.08, 5,-10.1, 9,-11.4, 12,-10.7, 15,-14.7);
    }

    private static void fissure(PoseStack pose, MultiBufferSource buffers, float f, double z, double... xy) {
        double steps = f * (xy.length / 2 - 1);
        for (int i = 0; i < steps; i++) {
            int k = i * 2;
            var from = new Vec3(xy[k], xy[k + 1], z);
            var to = from.lerp(new Vec3(xy[k + 2], xy[k + 3], z), Math.min(1, steps - i));
            PrismBeamRenderer.ray(pose, buffers, from, to, .23, 0x48FF8C1E);
            PrismBeamRenderer.ray(pose, buffers, from, to, .075, 0xFFFFE591);
        }
    }
}
