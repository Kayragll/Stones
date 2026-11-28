package com.stoneplague;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import com.stoneplague.entity.StoneStatue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * Taşlaşmış her mob'un vanilla AI'ı yerine çalışan beyin.
 * MobMixin, Mob#serverAiStep'i iptal edip bunu çağırır.
 * Canlının kendi hareket kontrolü kullanılmaz (slime gibi bazıları "şuraya git" komutunu dinlemez);
 * bunun yerine her taş canlı burada aynı şekilde yürütülür / uçurulur / yüzdürülür.
 */
public final class StoneBrain {
    private StoneBrain() {}

    /** Hitbox'lar arasında bu kadar boşluk kalsa bile "dokundu" sayılır. */
    private static final double TOUCH_REACH = 0.25;
    /**
     * Yerde yürüme: zza=1 iken düz zeminde denge hızı = 20 * 0.98 * speed / (1 - 0.6 * 0.91)
     * ~= 43.2 * speed blok/saniye (oyuncu: 0.1 -> 4.3). Bu sayı ile blok/saniye -> Mob#setSpeed değerine çevrilir.
     */
    private static final double WALK_BPS_PER_SPEED = 43.2;

    public enum Mode { WALK, FLY, SWIM }

    /** Kaydedilmeyen, sadece çalışma sırasında tutulan durum. */
    public static final class State {
        public LivingEntity target;
        public boolean frozen;
        boolean jumping;
        int nextGrindTick;
        boolean direct;
        /** Söndürmeye gittiği ışık bloğu. */
        public BlockPos lightTarget;
        int lightTicks;
        int lightCooldownUntil;
    }

    public static Mode modeOf(Mob mob) {
        if (mob instanceof FlyingMob || mob instanceof FlyingAnimal || mob instanceof Bat
                || mob.getNavigation() instanceof FlyingPathNavigation) {
            return Mode.FLY;
        }
        if (mob instanceof WaterAnimal || mob.getNavigation() instanceof WaterBoundPathNavigation) {
            return Mode.SWIM;
        }
        return Mode.WALK;
    }

    public static void tick(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level)) return;
        State state = mob.getData(StonePlague.BRAIN_STATE);
        Mode mode = modeOf(mob);

        boolean wantNoGravity = mode == Mode.FLY;
        if (mob.isNoGravity() != wantNoGravity) mob.setNoGravity(wantNoGravity);
        mob.clearFire();

        // 1) Dokunma: değdiği her canlıyı taşa çevir.
        AABB box = mob.getBoundingBox().inflate(TOUCH_REACH);
        List<LivingEntity> touching = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != mob && Petrification.canBePetrified(e));
        for (LivingEntity e : touching) {
            Petrification.touch(mob, e);
        }

        // 1b) Ara sıra altındaki zemini taşlaştır: Taşlaşmış Topraklar böyle doğar.
        int corruptEvery = Config.MOB_CORRUPT_INTERVAL.get();
        if (corruptEvery > 0 && mob.onGround() && (mob.tickCount + mob.getId() * 7) % corruptEvery == 0
                && PetrifiedLand.canAlterTerrain(level)) {
            PetrifiedLand.corrupt(level, mob.getX(), mob.getZ(), 2);
        }

        // 2) Hedef seç (donmuşken de: bakış kesildiği an hemen atılabilsin).
        int phase = (mob.tickCount + mob.getId()) % 10;
        if (state.target != null && (!state.target.isAlive() || !Petrification.canBePetrified(state.target)
                || state.target.level() != level
                || state.target.distanceToSqr(mob) > sq(Config.HUNT_RANGE.get() * 1.5))) {
            state.target = null;
        }
        if (state.target == null && phase == 0) {
            Petrification.ensureFollowRange(mob);
            state.target = findTarget(level, mob, mode);
        }
        updateLightTarget(level, mob, state);

        // 3) Biri görüyorsa: tamamen dur (uçanlar havada asılı kalır).
        state.frozen = isObserved(level, mob);
        StoneStatue statue = mob instanceof StoneStatue st ? st : null;
        if (statue != null) statue.stoneTick(level, state.frozen);
        if (state.frozen) {
            mob.getNavigation().stop();
            Vec3 v = mob.getDeltaMovement();
            mob.setDeltaMovement(0, mode == Mode.WALK ? Math.min(v.y, 0) : (mode == Mode.FLY ? 0 : v.y * 0.5), 0);
            stopInput(mob);
            state.jumping = false;
            return;
        }

        // 4) Ne yapacak: ışık söndürme fırsatı mı, av mı?
        LivingEntity target = state.target;
        boolean preyClose = target != null && mob.distanceToSqr(target) < 4.0 * 4.0;
        Vec3 goal;
        Entity goalEntity = null;
        if (state.lightTarget != null && !preyClose) {
            Vec3 light = Vec3.atCenterOf(state.lightTarget);
            if (mob.getEyePosition().distanceToSqr(light) < 2.4 * 2.4 || mob.position().distanceToSqr(light) < 2.0 * 2.0) {
                LightSources.extinguish(level, state.lightTarget, mob);
                state.lightTarget = null;
                return;
            }
            if (++state.lightTicks > 160) { // ulaşamıyor: bir süre vazgeç
                state.lightTarget = null;
                state.lightCooldownUntil = mob.tickCount + 200;
                return;
            }
            goal = light;
            mob.getLookControl().setLookAt(light.x, light.y, light.z);
        } else if (target != null) {
            goal = target.position().add(0, target.getBbHeight() * 0.5, 0);
            goalEntity = target;
            mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        } else {
            mob.getNavigation().stop();
            stopInput(mob);
            if (mode == Mode.FLY) mob.setDeltaMovement(mob.getDeltaMovement().scale(0.8));
            return;
        }
        mob.getLookControl().tick();

        // 5) Hareket (sonunda sürtünme sesi).
        double bps = Config.MOVE_SPEED.get() * (statue != null ? statue.speedFactor() : 1.0);
        switch (mode) {
            case FLY -> home(mob, goal, bps / 20.0);
            case SWIM -> {
                if (mob.isInWater()) home(mob, goal, bps * Config.SWIM_SPEED_FACTOR.get() / 20.0);
                else stopInput(mob);
            }
            case WALK -> walk(mob, state, goal, goalEntity, bps, phase, statue != null && statue.breaksBlocks());
        }
        playGrind(level, mob, state);
    }

    /** Yakında söndürülebilir ışık var mı? (Seyrek tarar.) */
    private static void updateLightTarget(ServerLevel level, Mob mob, State state) {
        if (!Config.EXTINGUISH_LIGHTS.get() || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                || (mob instanceof StoneStatue st && !st.walksToLights())) {
            state.lightTarget = null;
            return;
        }
        if (state.lightTarget != null && !LightSources.isExtinguishable(level.getBlockState(state.lightTarget))) {
            state.lightTarget = null;
        }
        if (state.lightTarget == null && mob.tickCount >= state.lightCooldownUntil
                && (mob.tickCount + mob.getId()) % 30 == 0) {
            state.lightTarget = LightSources.findNearby(level, mob.blockPosition(), Config.EXTINGUISH_RADIUS.get());
            state.lightTicks = 0;
        }
    }

    private static void walk(Mob mob, State state, Vec3 goal, Entity goalEntity, double bps, int phase, boolean breaker) {
        double wx, wy, wz;
        boolean close = mob.position().distanceToSqr(goal.x, mob.getY(), goal.z) < 2.5 * 2.5
                && Math.abs(mob.getY() - (goalEntity != null ? goalEntity.getY() : goal.y - 0.5)) < 1.0;
        if (close) {
            // Çok yakın: yol bulma hedefin bir blok önünde durur, doğrudan üstüne yürü.
            mob.getNavigation().stop();
            wx = goal.x; wy = goalEntity != null ? goalEntity.getY() : Math.floor(goal.y); wz = goal.z;
        } else {
            if (phase == 0 || (!state.direct && mob.getNavigation().isDone())) {
                if (goalEntity != null) mob.getNavigation().moveTo(goalEntity, 1.0);
                else mob.getNavigation().moveTo(goal.x, Math.floor(goal.y), goal.z, 1.0);
                Path path = mob.getNavigation().getPath();
                // Blok kıranlar ulaşılamayan hedefe dümdüz yürür (duvarları kırarak).
                state.direct = breaker && (path == null || !path.canReach());
            }
            if (state.direct) {
                mob.getNavigation().stop();
                wx = goal.x; wy = mob.getY(); wz = goal.z;
            } else {
                // Navigasyon yolu ilerletir ve sıradaki noktayı MoveControl'e yazar; oradan okuyup kendimiz yürürüz.
                mob.getNavigation().tick();
                if (mob.getNavigation().isDone() || !mob.getMoveControl().hasWanted()) {
                    stopInput(mob);
                    mob.getJumpControl().tick();
                    return;
                }
                wx = mob.getMoveControl().getWantedX();
                wy = mob.getMoveControl().getWantedY();
                wz = mob.getMoveControl().getWantedZ();
            }
        }

        // Canlının kendi hız özelliğinden bağımsız: inek de zombi de aynı hızda gelir.
        float speed = (float) (bps / WALK_BPS_PER_SPEED);
        if (state.jumping) {
            setWalkSpeed(mob, speed);
            if (mob.onGround()) state.jumping = false;
        } else {
            // Vanilla MoveControl MOVE_TO mantığı, her canlıda aynı şekilde.
            double dx = wx - mob.getX(), dz = wz - mob.getZ(), dy = wy - mob.getY();
            if (dx * dx + dy * dy + dz * dz < 2.5E-7) {
                mob.setZza(0);
            } else {
                float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
                mob.setYRot(Mth.approachDegrees(mob.getYRot(), yaw, 90.0F));
                mob.yBodyRot = mob.getYRot();
                setWalkSpeed(mob, speed);
                BlockPos pos = mob.blockPosition();
                BlockState bs = mob.level().getBlockState(pos);
                VoxelShape shape = bs.getCollisionShape(mob.level(), pos);
                if (dy > mob.maxUpStep() && dx * dx + dz * dz < Math.max(1.0F, mob.getBbWidth())
                        || !shape.isEmpty() && mob.getY() < shape.max(Direction.Axis.Y) + pos.getY()
                        && !bs.is(BlockTags.DOORS) && !bs.is(BlockTags.FENCES)) {
                    mob.getJumpControl().jump();
                    state.jumping = true;
                }
            }
        }
        mob.getJumpControl().tick();
    }

    /** Hareket ederken aralıklarla taş sürtünme sesi (sesler üst üste binerek kesintisiz duyulur). */
    private static void playGrind(ServerLevel level, Mob mob, State state) {
        if (mob.tickCount < state.nextGrindTick) return;
        Vec3 v = mob.getDeltaMovement();
        boolean moving = v.x * v.x + v.z * v.z > 0.0016 || mob.getNavigation().isInProgress();
        if (!moving) return;
        float size = Math.max(0.6F, Math.min(2.0F, mob.getBbWidth() * mob.getBbHeight()));
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), StonePlague.STONE_GRIND.get(), SoundSource.HOSTILE,
                0.9F, (1.15F - size * 0.2F) * (0.9F + level.random.nextFloat() * 0.2F));
        state.nextGrindTick = mob.tickCount + 11 + level.random.nextInt(4);
    }

    /** Mob#setSpeed ileri girdiyi de aynı değere eşitler (hız ~ değerin karesi olur); girdiyi 1 yaparak doğrusal yap. */
    private static void setWalkSpeed(Mob mob, float speed) {
        mob.setSpeed(speed);
        mob.setZza(1.0F);
    }

    /** Uçan/yüzen: hedefe dümdüz süzül. */
    private static void home(Mob mob, Vec3 to, double speed) {
        Vec3 from = mob.position().add(0, mob.getBbHeight() * 0.5, 0);
        Vec3 dir = to.subtract(from);
        double len = dir.length();
        if (len < 1.0E-3) return;
        mob.setDeltaMovement(dir.scale(Math.min(speed, len) / len));
        float yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90.0F;
        mob.setYRot(yaw);
        mob.yBodyRot = yaw;
        mob.yHeadRot = yaw;
        stopInput(mob);
    }

    private static void stopInput(Mob mob) {
        mob.setSpeed(0);
        mob.setZza(0);
        mob.setXxa(0);
        mob.setYya(0);
        mob.setJumping(false);
    }

    private static LivingEntity findTarget(ServerLevel level, Mob mob, Mode mode) {
        double range = Config.HUNT_RANGE.get();
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class,
                mob.getBoundingBox().inflate(range), e -> e != mob && Petrification.canBePetrified(e)
                        && e.distanceToSqr(mob) <= range * range);
        candidates.sort((a, b) -> Double.compare(a.distanceToSqr(mob), b.distanceToSqr(mob)));

        if (mode != Mode.WALK) {
            for (LivingEntity c : candidates) {
                if (mode == Mode.SWIM && !c.isInWater()) continue;
                if (mob.hasLineOfSight(c)) return c;
            }
            return null;
        }

        int tries = 0;
        for (LivingEntity c : candidates) {
            if (++tries > 4) break; // yol bulma pahalı; en yakın birkaç adayı dene
            Path path = mob.getNavigation().createPath(c, 0);
            if (path != null && path.canReach()) return c;
        }
        // Blok kıranlar için duvar engel değil: en yakın canlıya git.
        if (mob instanceof StoneStatue st && st.breaksBlocks() && !candidates.isEmpty()) return candidates.get(0);
        // Ulaşılabilir yol yoksa yine de en yakın oyuncuya yönel (kapıları zorlasınlar).
        for (LivingEntity c : candidates) {
            if (c instanceof Player) return c;
        }
        return null;
    }

    /**
     * Herhangi bir oyuncu bu taş canlıyı görüyor mu?
     * Görmek için: bakış konisinde olmalı, arada blok olmamalı
     * ve o nokta aydınlık olmalı (ya da oyuncunun elinde ışık / gece görüşü olmalı).
     */
    public static boolean isObserved(ServerLevel level, Mob mob) {
        double cos = Math.cos(Math.toRadians(Config.OBSERVE_HALF_ANGLE.get()));
        double maxDistSq = sq(Config.OBSERVE_RANGE.get());
        boolean blindnessBreaks = Config.BLINDNESS_BREAKS_GAZE.get();
        int minLight = Config.MIN_LIGHT_TO_SEE.get();
        double handLightSq = sq(Config.HAND_LIGHT_RADIUS.get());
        Vec3[] points = {
                mob.getEyePosition(),
                mob.position().add(0, mob.getBbHeight() * 0.5, 0),
                mob.position().add(0, 0.15, 0)
        };
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || !player.isAlive()) continue;
            if (player.distanceToSqr(mob) > maxDistSq) continue;
            if (blindnessBreaks && (player.hasEffect(MobEffects.BLINDNESS) || player.hasEffect(MobEffects.DARKNESS))) continue;
            boolean nightVision = player.hasEffect(MobEffects.NIGHT_VISION);
            boolean handLight = LightSources.holdsLight(player);
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getViewVector(1.0F);
            for (Vec3 p : points) {
                Vec3 to = p.subtract(eye);
                double len = to.length();
                if (len < 1.0E-4) return true;
                if (look.dot(to.scale(1.0 / len)) < cos) continue;
                // Karanlıkta göremezsin.
                boolean lit = nightVision || (handLight && len * len <= handLightSq)
                        || level.getMaxLocalRawBrightness(BlockPos.containing(p)) >= minLight;
                if (!lit) continue;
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
