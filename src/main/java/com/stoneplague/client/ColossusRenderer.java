package com.stoneplague.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stoneplague.entity.StoneColossus;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Dev Heykel: oyuncu heykeli modelinin 2.4 kat büyütülmüşü. */
public class ColossusRenderer extends HumanoidMobRenderer<StoneColossus, StoneStatueModel<StoneColossus>> {
    public static final float SCALE = 2.4F;

    public ColossusRenderer(EntityRendererProvider.Context context) {
        super(context, new StoneStatueModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F * SCALE);
    }

    @Override
    protected void scale(StoneColossus entity, PoseStack pose, float partialTick) {
        pose.scale(SCALE, SCALE, SCALE);
    }

    @Override
    public ResourceLocation getTextureLocation(StoneColossus entity) {
        return StoneStatueRenderer.PLAYER_SIZE_REFERENCE;
    }
}
