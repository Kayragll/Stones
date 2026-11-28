package com.stoneplague;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Taşlaşmış her mob'un vanilla AI'ı yerine çalışan beyin.
 * MobMixin, Mob#serverAiStep'i iptal edip bunu çağırır.
 */
public final class StoneBrain {
    private StoneBrain() {}

    /** Hitbox'lar arasında bu kadar boşluk kalsa bile "dokundu" sayılır. */
    private static final double TOUCH_REACH = 0.25;

    /** Kaydedilmeyen, sadece çalışma sırasında tutulan durum. */
    public static final class State {
        public LivingEntity target;
        public boolean frozen;
    }

    public static void tick(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level)) return;
        State state = mob.getData(StonePlague.BRAIN_STATE);

        if (mob.isNoGravity()) mob.setNoGravity(false);
        mob.clearFire();

        // 1) Dokunma: değdiği her canlıyı taşa çevir.
        AABB box = mob.getBoundingBox().inflate(TOUCH_REACH);
        List<LivingEntity> touching = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != mob && Petrification.canBePetrified(e));
        for (LivingEntity e : touching) {
            Petrification.touch(mob, e);
        }

        // 2) Sadece yerde yürüyebilen canlılar avlanır; uçan/yüzen olanlar hareketsiz heykel olur.
        boolean canHunt = mob.getNavigation() instanceof GroundPathNavigation;
        state.frozen = !canHunt || isObserved(level, mob);

        if (state.frozen) {
            mob.getNavigation().stop();
            Vec3 v = mob.getDeltaMovement();
            mob.setDeltaMovement(0, Math.min(v.y, 0), 0);
            mob.setSpeed(0);
            mob.setZza(0);
            mob.setXxa(0);
            mob.setYya(0);
            mob.setJumping(false);
            return;
        }

        // 3) Avlan.
        int phase = (mob.tickCount + mob.getId()) % 10;
        if (state.target != null && (!state.target.isAlive() || !Petrification.canBePetrified(state.target)
                || state.target.distanceToSqr(mob) > sq(Config.HUNT_RANGE.get() * 1.5))) {
            state.target = null;
        }
        if (state.target == null && phase == 0) {
            state.target = findTarget(level, mob);
        }
        if (state.target != null) {
            double speed = Config.SPEED_MULTIPLIER.get();
            if (mob.distanceToSqr(state.target) < 2.5 * 2.5 && Math.abs(mob.getY() - state.target.getY()) < 1.0) {
                // Çok yakın: yol bulma hedefin bir blok önünde durur, doğrudan üstüne yürü.
                mob.getNavigation().stop();
                mob.getMoveControl().setWantedPosition(state.target.getX(), state.target.getY(), state.target.getZ(), speed);
            } else if (phase == 0 || mob.getNavigation().isDone()) {
                mob.getNavigation().moveTo(state.target, speed);
            }
            mob.getLookControl().setLookAt(state.target, 30.0F, 30.0F);
        }

        mob.getNavigation().tick();
        mob.getMoveControl().tick();
        mob.getLookControl().tick();
        mob.getJumpControl().tick();
    }

    private static LivingEntity findTarget(ServerLevel level, Mob mob) {
        double range = Config.HUNT_RANGE.get();
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class,
                mob.getBoundingBox().inflate(range), e -> e != mob && Petrification.canBePetrified(e));
        candidates.sort((a, b) -> Double.compare(a.distanceToSqr(mob), b.distanceToSqr(mob)));
        int tries = 0;
        for (LivingEntity c : candidates) {
            if (c.distanceToSqr(mob) > range * range) break;
            if (++tries > 4) break; // yol bulma pahalı; en yakın birkaç adayı dene
            Path path = mob.getNavigation().createPath(c, 0);
            if (path != null && path.canReach()) return c;
        }
        // Ulaşılabilir yol yoksa yine de en yakın oyuncuya yönel (kapıları zorlasınlar).
        for (LivingEntity c : candidates) {
            if (c instanceof Player && c.distanceToSqr(mob) <= range * range) return c;
        }
        return null;
    }

    /** Herhangi bir oyuncu bu taş canlıyı görüyor mu? */
    public static boolean isObserved(ServerLevel level, Mob mob) {
        double cos = Math.cos(Math.toRadians(Config.OBSERVE_HALF_ANGLE.get()));
        double maxDistSq = sq(Config.OBSERVE_RANGE.get());
        boolean blindnessBreaks = Config.BLINDNESS_BREAKS_GAZE.get();
        Vec3[] points = {
                mob.getEyePosition(),
                mob.position().add(0, mob.getBbHeight() * 0.5, 0),
                mob.position().add(0, 0.15, 0)
        };
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || !player.isAlive()) continue;
            if (player.distanceToSqr(mob) > maxDistSq) continue;
            if (blindnessBreaks && (player.hasEffect(MobEffects.BLINDNESS) || player.hasEffect(MobEffects.DARKNESS))) continue;
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getViewVector(1.0F);
            for (Vec3 p : points) {
                Vec3 to = p.subtract(eye);
                double len = to.length();
                if (len < 1.0E-4) return true;
                if (look.dot(to.scale(1.0 / len)) < cos) continue;
                // VISUAL: cam gibi şeffaf bloklar görüşü engellemez.
                HitResult hit = level.clip(new ClipContext(eye, p, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
                if (hit.getType() == HitResult.Type.MISS) return true;
            }
        }
        return false;
    }

    /** Tick sonunda: donmuşsa dönüşleri kilitle, böylece kafa/gövde bile kıpırdamaz. */
    public static void postTick(Mob mob) {
        State state = mob.getData(StonePlague.BRAIN_STATE);
        if (!state.frozen) return;
        mob.setYRot(mob.yRotO);
        mob.setXRot(mob.xRotO);
        mob.yHeadRot = mob.yHeadRotO;
        mob.yBodyRot = mob.yBodyRotO;
    }

    private static double sq(double d) {
        return d * d;
    }
}
