package com.stoneplague.client;

import com.stoneplague.entity.PetrifiedGolem;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class PetrifiedGolemRenderer extends MobRenderer<PetrifiedGolem, PetrifiedGolemModel> {
    private static final ResourceLocation SIZE_REFERENCE = ResourceLocation.withDefaultNamespace("textures/entity/iron_golem/iron_golem.png");

    public PetrifiedGolemRenderer(EntityRendererProvider.Context context) {
        super(context, new PetrifiedGolemModel(context.bakeLayer(ModelLayers.IRON_GOLEM)), 0.7F);
    }

    @Override
    public ResourceLocation getTextureLocation(PetrifiedGolem entity) {
        return SIZE_REFERENCE;
    }
}
