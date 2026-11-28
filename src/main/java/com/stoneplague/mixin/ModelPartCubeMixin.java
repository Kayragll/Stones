package com.stoneplague.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stoneplague.client.StoneRender;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelPart.Cube.class)
public abstract class ModelPartCubeMixin {
    @Shadow @Final private ModelPart.Polygon[] polygons;

    /** Taşlaşmış canlı çizilirken her yüzü taş deseninin ayrı bir parçasıyla kapla. */
    @Inject(method = "compile", at = @At("HEAD"), cancellable = true)
    private void stoneplague$stoneFaces(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color, CallbackInfo ci) {
        if (StoneRender.active) {
            StoneRender.compileCube(this, this.polygons, pose, buffer, light, overlay, color);
            ci.cancel();
        }
    }
}
