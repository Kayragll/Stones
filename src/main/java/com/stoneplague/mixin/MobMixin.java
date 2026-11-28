package com.stoneplague.mixin;

import com.stoneplague.Petrification;
import com.stoneplague.StoneBrain;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class MobMixin {
    /** Taşlaşmış mob'larda vanilla AI (goal'lar ve brain) tamamen devre dışı, yerine StoneBrain çalışır. */
    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void stoneplague$serverAiStep(CallbackInfo ci) {
        Mob self = (Mob) (Object) this;
        if (Petrification.isPetrified(self)) {
            StoneBrain.tick(self);
            ci.cancel();
        }
    }

    @Inject(method = "playAmbientSound", at = @At("HEAD"), cancellable = true)
    private void stoneplague$silence(CallbackInfo ci) {
        if (Petrification.isPetrified((Mob) (Object) this)) ci.cancel();
    }
}
