package com.stoneplague.entity;

import com.stoneplague.StonePlague;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Taşlaşmış Golem: taşa dönmüş demir golem. Yavaş, çok dayanıklı; yol bulamazsa önündeki blokları kırarak ilerler. */
public class PetrifiedGolem extends StoneStatue {
    /** Bu sertliğin üstündeki blokları kıramaz (obsidyen 50, ana kaya -1). */
    public static final float MAX_HARDNESS = 20.0F;

    public PetrifiedGolem(EntityType<? extends PetrifiedGolem> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createGolemAttributes() {
        return StoneStatue.createAttributes()
                .add(Attributes.MAX_HEALTH, 100.0)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    public double speedFactor() {
        return 0.6;
    }

    @Override
    public boolean breaksBlocks() {
        return true;
    }

    @Override
    public void stoneTick(ServerLevel level, boolean frozen) {
        if (frozen) return;
        Vec3 v = getDeltaMovement();
        boolean moving = v.x * v.x + v.z * v.z > 0.0009 || this.zza > 0;
        if (moving && tickCount % 14 == 0) {
            level.playSound(null, getX(), getY(), getZ(), StonePlague.STONE_GRIND.get(), SoundSource.HOSTILE, 1.8F, 0.45F + random.nextFloat() * 0.1F);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.STONE_FALL, SoundSource.HOSTILE, 1.4F, 0.5F);
        }
        if (moving && tickCount % 3 == 0 && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            breakAhead(level);
        }
    }

    /** Baktığı yöndeki, zeminin üstündeki blokları kır. */
    private void breakAhead(ServerLevel level) {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double dx = -Mth.sin(yaw) * 0.7, dz = Mth.cos(yaw) * 0.7;
        AABB box = getBoundingBox().move(dx, 0, dz);
        box = new AABB(box.minX, getY() + 0.6, box.minZ, box.maxX, box.maxY, box.maxZ);
        int broken = 0;
        for (BlockPos p : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ),
                Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ))) {
            BlockState s = level.getBlockState(p);
            if (s.isAir() || s.getCollisionShape(level, p).isEmpty()) continue;
            float hardness = s.getDestroySpeed(level, p);
            if (hardness < 0 || hardness > MAX_HARDNESS) continue;
            if (level.destroyBlock(p, true, this) && ++broken >= 4) break;
        }
    }
}
