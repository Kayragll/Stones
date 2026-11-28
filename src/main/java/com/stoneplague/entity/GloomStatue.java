package com.stoneplague.entity;

import com.stoneplague.LightSources;
import com.stoneplague.StonePlague;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Karartan: uzun, koyu taş figür. Yakınındaki ışıklar titrer; kimse bakmazken
 * yürümeden, uzaktan ışıkları tek tek söndürür (söndüreceği ışık önce şiddetle titrer).
 */
public class GloomStatue extends StoneStatue {
    public static final int FLICKER_RADIUS = 10;
    public static final int EXTINGUISH_RADIUS = 12;
    private static final int WARN_TICKS = 30;

    private final List<BlockPos> nearbyLights = new ArrayList<>();
    private BlockPos pending;
    private int pendingAt;
    private int cooldownUntil;

    public GloomStatue(EntityType<? extends GloomStatue> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createGloomAttributes() {
        return StoneStatue.createAttributes().add(Attributes.MAX_HEALTH, 30.0);
    }

    @Override
    public boolean walksToLights() {
        return false; // uzaktan söndürür
    }

    @Override
    public double speedFactor() {
        return 1.1;
    }

    @Override
    public void stoneTick(ServerLevel level, boolean frozen) {
        int t = this.tickCount;
        if ((t + getId()) % 40 == 0) refreshLights(level);

        // Varlığı ışıkları titretir.
        if (t % 6 == 0) {
            for (BlockPos p : nearbyLights) {
                if (random.nextFloat() < 0.35F && LightSources.isExtinguishable(level.getBlockState(p))) {
                    level.sendParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 0.75, p.getZ() + 0.5, 1, 0.08, 0.05, 0.08, 0.005);
                    if (random.nextBoolean()) {
                        level.sendParticles(ParticleTypes.SMALL_FLAME, p.getX() + 0.5, p.getY() + 0.7, p.getZ() + 0.5, 1, 0.1, 0.05, 0.1, 0.01);
                    }
                }
            }
        }

        if (frozen) {
            pending = null; // bakılınca vazgeçer
            return;
        }
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        if (pending != null) {
            if (!LightSources.isExtinguishable(level.getBlockState(pending))) {
                pending = null;
            } else if (t >= pendingAt) {
                LightSources.extinguish(level, pending, this);
                pending = null;
                cooldownUntil = t + 30 + random.nextInt(40);
            } else if (t % 3 == 0) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, pending.getX() + 0.5, pending.getY() + 0.7, pending.getZ() + 0.5,
                        2, 0.12, 0.1, 0.12, 0.01);
            }
        } else if (t >= cooldownUntil) {
            BlockPos best = null;
            double bestD = EXTINGUISH_RADIUS * EXTINGUISH_RADIUS;
            for (BlockPos p : nearbyLights) {
                double d = p.distToCenterSqr(position());
                if (d <= bestD && LightSources.isExtinguishable(level.getBlockState(p))) {
                    bestD = d;
                    best = p;
                }
            }
            if (best != null) {
                pending = best;
                pendingAt = t + WARN_TICKS;
                level.playSound(null, best, StonePlague.TORCH_FLICKER.get(), SoundSource.HOSTILE, 1.0F,
                        0.9F + random.nextFloat() * 0.2F);
            }
        }
    }

    private void refreshLights(ServerLevel level) {
        nearbyLights.clear();
        BlockPos c = blockPosition();
        int r = EXTINGUISH_RADIUS;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -4, -r), c.offset(r, 5, r))) {
            if (LightSources.isExtinguishable(level.getBlockState(p))) nearbyLights.add(p.immutable());
        }
    }
}
