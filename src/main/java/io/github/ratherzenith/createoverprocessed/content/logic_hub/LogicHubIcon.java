package io.github.ratherzenith.createoverprocessed.content.logic_hub;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import com.simibubi.create.foundation.gui.AllIcons;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * A Create icon whose pixels come from one of our own slider textures instead of Create's shared
 * icon atlas. It is used both by the world-space value box and by the value settings screen.
 */
public class LogicHubIcon extends AllIcons {

    private final ResourceLocation texture;

    public LogicHubIcon(ResourceLocation texture) {
        super(0, 0);
        this.texture = texture;
    }

    @Override
    public void render(GuiGraphics graphics, int x, int y) {
        graphics.blit(texture, x, y, 0, 0, 0, 16, 16, 16, 16);
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buffer, int color) {
        VertexConsumer builder = buffer.getBuffer(RenderType.text(texture));
        Matrix4f matrix = ms.last()
            .pose();

        float red = (color >> 16 & 255) / 255f;
        float green = (color >> 8 & 255) / 255f;
        float blue = (color & 255) / 255f;

        vertex(builder, matrix, 0, 0, red, green, blue, 0, 0);
        vertex(builder, matrix, 0, 1, red, green, blue, 0, 1);
        vertex(builder, matrix, 1, 1, red, green, blue, 1, 1);
        vertex(builder, matrix, 1, 0, red, green, blue, 1, 0);
    }

    private static void vertex(VertexConsumer builder, Matrix4f matrix, float x, float y,
                               float red, float green, float blue, float u, float v) {
        builder.vertex(matrix, x, y, 0)
            .color(red, green, blue, 1)
            .uv(u, v)
            .uv2(LightTexture.FULL_BRIGHT)
            .endVertex();
    }
}
