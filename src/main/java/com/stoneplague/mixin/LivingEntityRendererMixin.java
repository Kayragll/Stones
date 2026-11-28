package com.stoneplague.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stoneplague.client.StoneRender;
import net.minecraft.client.model.EntityModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stoneplague.Petrification;
import com.stoneplague.client.StoneTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    /** Taşlaşmış her canlının texture'ını düz taş texture'ı ile değiştir. */
    @ModifyExpressionValue(method = "getRenderType", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;getTextureLocation(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation stoneplague$stoneTexture(ResourceLocation original, @Local(argsOnly = true) LivingEntity entity) {
        return Petrification.isPetrified(entity) ? StoneTexture.ATLAS : original;
    }

    /** Model çizilirken küp yüzeylerinin ayrı ayrı kaplanmasını aç. */
    @WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void stoneplague$stoneModel(EntityModel<?> model, PoseStack pose, VertexConsumer buffer, int light, int overlay, int color,
                                        Operation<Void> original, @Local(argsOnly = true) LivingEntity entity) {
        if (!Petrification.isPetrified(entity)) {
            original.call(model, pose, buffer, light, overlay, color);
            return;
        }
        StoneRender.active = true;
        StoneRender.seed = entity.getUUID().hashCode();
        StoneRender.tone = entity instanceof com.stoneplague.entity.GloomStatue ? 0.55F : 1.0F;
        try {
            original.call(model, pose, buffer, light, overlay, color);
        } finally {
            StoneRender.active = false;
        }
    }

    /**
     * Donmuş (yerinden kıpırdamayan) taş canlıda yürüme animasyonunu tick'ler arası ara değer olmadan çiz.
     * Aksi halde animasyon hızı sıfırlanmadığı için bacaklar her karede ileri geri titrer.
     */
    @ModifyExpressionValue(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/WalkAnimationState;speed(F)F"))
    private float stoneplague$steadyLimbAmount(float original, @Local(argsOnly = true) LivingEntity entity) {
        return isStill(entity) ? entity.walkAnimation.speed() : original;
    }

    @ModifyExpressionValue(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/WalkAnimationState;position(F)F"))
    private float stoneplague$steadyLimbSwing(float original, @Local(argsOnly = true) LivingEntity entity) {
        return isStill(entity) ? entity.walkAnimation.position() : original;
    }

    private static boolean isStill(LivingEntity entity) {
        return Petrification.isPetrified(entity)
                && entity.getX() == entity.xo && entity.getY() == entity.yo && entity.getZ() == entity.zo;
    }

    /** Idle animasyonlarını (kanat çırpma, kol sallanma vb.) dondur. */
    @ModifyExpressionValue(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;getBob(Lnet/minecraft/world/entity/LivingEntity;F)F"))
    private float stoneplague$freezeBob(float original, @Local(argsOnly = true) LivingEntity entity) {
        return Petrification.isPetrified(entity) ? 0.0F : original;
    }

    /** Katmanları (zırh, eşya, parlayan gözler, koyun yünü...) çizme; sadece taş gövde kalsın. */
    @WrapWithCondition(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/Entity;FFFFFF)V"))
    private boolean stoneplague$hideLayers(RenderLayer<?, ?> layer, PoseStack pose, MultiBufferSource buffer, int light,
                                           Entity entity, float a, float b, float c, float d, float e, float f) {
        return !Petrification.isPetrified(entity);
    }
}
