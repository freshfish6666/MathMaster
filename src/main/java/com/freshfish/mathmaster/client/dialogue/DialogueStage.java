package com.freshfish.mathmaster.client.dialogue;

import com.freshfish.mathmaster.dialogue.DialogueScript;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/** Renders actors in actual GUI coordinates, including vanilla's model scissor. */
final class DialogueStage {
    private static final float PLAYER_PORTRAIT_CENTER = 1.37F;
    private static final float PLAYER_PORTRAIT_HEIGHT = 1.28F;
    private final Map<ResourceLocation, Optional<LivingEntity>> models = new HashMap<>();

    void render(GuiGraphics graphics, DialogueScript.Actor actor, int x, int y, int width, int height, float alpha) {
        if (actor == null || width < 1 || height < 1 || alpha <= 0) return;
        switch (actor) {
            case DialogueScript.Picture picture -> renderPicture(graphics, picture, x, y, width, height, alpha);
            case DialogueScript.PlayerActor ignored -> renderPlayer(graphics, x, y, width, height);
            case DialogueScript.EntityActor entity ->
                    renderModel(graphics, models.computeIfAbsent(entity.type(), DialogueStage::createModel).orElse(null),
                            x, y, width, height);
        }
    }

    private static void renderPlayer(GuiGraphics graphics, int x, int y, int width, int height) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        int size = Math.max(1, Math.round(height / PLAYER_PORTRAIT_HEIGHT));
        // The inventory renderer adds this offset to the entity's bounding-box center, then clips to the frame.
        float offset = PLAYER_PORTRAIT_CENTER - player.getBbHeight() / (2 * player.getScale());
        InventoryScreen.renderEntityInInventoryFollowsAngle(graphics, x, y, x + width, y + height,
                size, offset, .35F, 0, player);
    }

    private static Optional<LivingEntity> createModel(ResourceLocation id) {
        var level = Minecraft.getInstance().level;
        if (level == null) return Optional.empty();
        return BuiltInRegistries.ENTITY_TYPE.getOptional(id).flatMap(type -> {
            if (!(type.create(level) instanceof LivingEntity living)) return Optional.empty();
            // Detached previews are drawn even when the in-world camera faces away from their origin.
            living.noCulling = true;
            return Optional.of(living);
        });
    }

    private static void renderPicture(GuiGraphics graphics, DialogueScript.Picture picture,
                                      int x, int y, int width, int height, float alpha) {
        float scale = Math.min(width / (float) picture.width(), height / (float) picture.height());
        int imageWidth = Math.max(1, Math.round(picture.width() * scale));
        int imageHeight = Math.max(1, Math.round(picture.height() * scale));
        RenderSystem.enableBlend();
        graphics.setColor(1, 1, 1, alpha);
        try {
            graphics.blit(picture.texture(), x + (width - imageWidth) / 2, y + (height - imageHeight) / 2,
                    imageWidth, imageHeight, picture.u(), picture.v(), picture.width(), picture.height(),
                    picture.textureWidth(), picture.textureHeight());
        } finally {
            graphics.setColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
        }
    }

    private static void renderModel(GuiGraphics graphics, LivingEntity model, int x, int y, int width, int height) {
        if (model == null) return;
        float size = Math.min(height * .83F / Math.max(.5F, model.getBbHeight()),
                width * .8F / Math.max(.5F, model.getBbWidth()));
        InventoryScreen.renderEntityInInventoryFollowsAngle(graphics, x, y, x + width, y + height,
                Math.max(1, Math.round(size)), 0, .35F, 0, model);
    }
}
