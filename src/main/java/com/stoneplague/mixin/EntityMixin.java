package com.stoneplague.mixin;

import com.stoneplague.Petrification;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
    /** Taş yanmaz (lav, ateş, güneş). */
    @Inject(method = "fireImmune", at = @At("HEAD"), cancellable = true)
    private void stoneplague$fireImmune(CallbackInfoReturnable<Boolean> cir) {
        if (Petrification.isPetrified((Entity) (Object) this)) cir.setReturnValue(true);
    }

    /** Oklar ve diğer mermiler taştan seker. */
    @Inject(method = "deflection", at = @At("HEAD"), cancellable = true)
    private void stoneplague$deflect(Projectile projectile, CallbackInfoReturnable<ProjectileDeflection> cir) {
        if (Petrification.isPetrified((Entity) (Object) this)) cir.setReturnValue(ProjectileDeflection.REVERSE);
    }
}
