package com.stoneplague.client;

import com.stoneplague.entity.StoneStatue;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class StoneStatueRenderer extends HumanoidMobRenderer<StoneStatue, StoneStatueModel<StoneStatue>> {
    static final ResourceLocation PLAYER_SIZE_REFERENCE = ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");

    public StoneStatueRenderer(EntityRendererProvider.Context context) {
        super(context, new StoneStatueModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(StoneStatue entity) {
        // Heykel oyuncu modelini (64x64) kullanır; mixin bunu taş desenine çevirir.
        return PLAYER_SIZE_REFERENCE;
    }
}
