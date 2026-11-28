package com.stoneplague;

import com.stoneplague.entity.StoneStatue;
import com.stoneplague.network.PetrifiedSyncPayload;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.network.PacketDistributor;

/** Taşlaşma ile ilgili tüm ortak yardımcılar. */
public final class Petrification {
    private Petrification() {}

    public static boolean isPetrified(Entity entity) {
        if (entity == null) return false;
        return entity instanceof StoneStatue || (entity instanceof Mob && entity.getData(StonePlague.PETRIFIED));
    }

    /** Bu canlı bir taş canlının dokunuşuyla taşlaşabilir/öldürülebilir mi? */
    public static boolean canBePetrified(LivingEntity target) {
        if (!target.isAlive() || isPetrified(target)) return false;
        if (target instanceof Player player) {
            return Config.PETRIFY_PLAYERS.get() && !player.isCreative() && !player.isSpectator();
        }
        return target instanceof Mob && !target.getType().is(StonePlague.PETRIFICATION_IMMUNE);
    }

    /** Bir mob'u taşa çevirir. */
    public static void petrify(Mob mob) {
        if (isPetrified(mob)) return;
        mob.setData(StonePlague.PETRIFIED, true);
        mob.setPersistenceRequired();
        mob.setSilent(true);
        mob.clearFire();
        mob.removeAllEffects();
        mob.setTarget(null);
        mob.setAggressive(false);
        mob.getNavigation().stop();
        mob.ejectPassengers();
        mob.stopRiding();
        mob.setNoGravity(false);
        if (mob instanceof net.minecraft.world.entity.ambient.Bat bat) bat.setResting(false);
        ensureFollowRange(mob);
        if (mob.level() instanceof ServerLevel level) {
            PacketDistributor.sendToPlayersTrackingEntity(mob, new PetrifiedSyncPayload(mob.getId(), true));
            stoneEffects(level, mob, false);
        }
    }

    /** Yol bulma menzili (inek: 16) avlanma menzilinden kısaysa uzat; yoksa uzaktaki hedefe yol bulamaz. */
    public static void ensureFollowRange(Mob mob) {
        var attr = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE);
        double needed = Config.HUNT_RANGE.get() + 8.0;
        if (attr != null && attr.getBaseValue() < needed) attr.setBaseValue(needed);
    }

    /** Taşlaşmayı geri alır (komut ile test için). */
    public static void cure(Mob mob) {
        if (mob instanceof StoneStatue) {
            mob.discard();
            return;
        }
        if (!isPetrified(mob)) return;
        mob.setData(StonePlague.PETRIFIED, false);
        mob.setSilent(false);
        if (mob.level() instanceof ServerLevel) {
            PacketDistributor.sendToPlayersTrackingEntity(mob, new PetrifiedSyncPayload(mob.getId(), false));
        }
    }

    /** Taş canlı bir hedefe dokundu: mob ise taşlaşır, oyuncu ise ölür (ölüm olayı heykeli oluşturur). */
    public static void touch(Mob stone, LivingEntity target) {
        if (!canBePetrified(target)) return;
        if (target instanceof Player player) {
            ServerLevel level = (ServerLevel) player.level();
            DamageSource source = new DamageSource(
                    level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                            .getHolderOrThrow(StonePlague.PETRIFICATION),
                    stone);
            player.hurt(source, Float.MAX_VALUE);
        } else if (target instanceof Mob mob) {
            petrify(mob);
        }
    }

    public static void stoneEffects(ServerLevel level, Entity entity, boolean breaking) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                entity.getX(), entity.getY() + entity.getBbHeight() / 2, entity.getZ(),
                breaking ? 60 : 30, entity.getBbWidth() / 2, entity.getBbHeight() / 3, entity.getBbWidth() / 2, 0.1);
        if (breaking) {
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.STONE_BREAK, SoundSource.HOSTILE, 1.0F, 0.8F);
        } else {
            // Taşa dönüşme: yayılan çatlaklar + kırılma
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    StonePlague.PETRIFY.get(), SoundSource.HOSTILE, 1.2F, 0.9F + level.random.nextFloat() * 0.2F);
        }
    }
}
