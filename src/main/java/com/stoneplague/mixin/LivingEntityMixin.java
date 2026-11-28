package com.stoneplague.mixin;

import com.stoneplague.Petrification;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    /** Durunca yürüme animasyonu olduğu pozda donar (bacaklar adım ortasında kalır). */
    @Inject(method = "calculateEntityAnimation", at = @At("HEAD"), cancellable = true)
    private void stoneplague$freezeWalk(boolean includeHeight, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (Petrification.isPetrified(self) && self.getX() == self.xo && self.getY() == self.yo && self.getZ() == self.zo) {
            ci.cancel();
        }
    }

    /** Taş canlılar itilemez (oyuncu yürüyerek onları kaydıramaz). */
    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    private void stoneplague$notPushable(CallbackInfoReturnable<Boolean> cir) {
        if (Petrification.isPetrified((LivingEntity) (Object) this)) cir.setReturnValue(false);
    }
}
