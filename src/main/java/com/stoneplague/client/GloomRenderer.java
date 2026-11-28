package com.stoneplague.client;

import com.stoneplague.entity.GloomStatue;
import net.minecraft.client.model.EndermanModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Karartan: uzun, ince taş figür (Enderman gövde yapısı), koyu taş tonu (StoneRender). */
public class GloomRenderer extends MobRenderer<GloomStatue, EndermanModel<GloomStatue>> {
    private static final ResourceLocation SIZE_REFERENCE = ResourceLocation.withDefaultNamespace("textures/entity/enderman/enderman.png");

    public GloomRenderer(EntityRendererProvider.Context context) {
        super(context, new EndermanModel<>(context.bakeLayer(ModelLayers.ENDERMAN)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(GloomStatue entity) {
        return SIZE_REFERENCE;
    }
}
