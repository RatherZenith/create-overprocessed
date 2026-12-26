package io.github.ratherzenith.createoverprocessed.content.tickermanual;

import com.mojang.blaze3d.vertex.PoseStack;

import com.simibubi.create.AllPartialModels;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;

/**
 * Renders Create's stock keeper hat on the head of players with an active ticker manual.
 *
 * <p>The transform mirrors Create's {@code CreateHatArmorLayer}; for the standard 8x8x8 player head
 * cube its cube-based formula reduces to a fixed translation and unit scale.
 */
public class TickerManualHatLayer extends RenderLayer<Player, PlayerModel<Player>> {

    public TickerManualHatLayer(RenderLayerParent<Player, PlayerModel<Player>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buffer, int light, Player player, float limbSwing,
                       float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        // A helmet replaces the hat, just like Create's entity hats.
        if (!player.getItemBySlot(EquipmentSlot.HEAD)
            .isEmpty())
            return;
        if (!TickerManualItem.isActive(player))
            return;

        ModelPart head = getParentModel().head;
        if (head.isEmpty())
            return;

        ms.pushPose();
        head.translateAndRotate(ms);

        // (cube.minY - cube.maxY) / 16 for the vanilla head cube (-8..0), scale stays 1.
        ms.translate(0, -0.5F, 0);
        ms.scale(1, -1, -1);
        ms.translate(0, -2.25F / 16.0F, 0);
        TransformStack.of(ms)
            .rotateXDegrees(-8.5F);

        CachedBuffers.partial(AllPartialModels.LOGISTICS_HAT, Blocks.AIR.defaultBlockState())
            .disableDiffuse()
            .light(light)
            .renderInto(ms, buffer.getBuffer(Sheets.cutoutBlockSheet()));
        ms.popPose();
    }
}
