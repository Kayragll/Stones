package com.stoneplague.block;

import com.stoneplague.Petrification;
import com.stoneplague.PetrifiedLand;
import com.stoneplague.StonePlague;
import com.stoneplague.entity.StoneStatue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Taş Kalbi'nin işleyişi:
 *  - Düzenli boğuk borozan sesi (uzağa duyulur, yaklaştıkça yükselir).
 *  - Tam üstündeki yüzeyi zamanla genişleyen bir alanda taşlaştırır.
 *  - Odasında birkaç taş canlıyı muhafız olarak tutar.
 *  - Biyomun kendi kendine yayılması yalnızca bir kalbin yakınında olur.
 */
public class StoneHeartBlockEntity extends BlockEntity {
    /** Sunucuda yüklü, aktif kalpler (boyut başına). */
    private static final Map<ResourceKey<Level>, Set<BlockPos>> ACTIVE = new HashMap<>();
    /** İstemcide yüklü kalpler (atmosfer efektleri için). */
    public static final Set<BlockPos> CLIENT_HEARTS = new HashSet<>();

    public static final int START_RADIUS = 6;
    public static final int MAX_RADIUS = 40;

    private int surfaceRadius = START_RADIUS;

    public StoneHeartBlockEntity(BlockPos pos, BlockState state) {
        super(StonePlague.STONE_HEART_BE.get(), pos, state);
    }

    public static boolean isNearActiveHeart(Level level, BlockPos pos, double range) {
        Set<BlockPos> set = ACTIVE.get(level.dimension());
        if (set == null) return false;
        double r2 = range * range;
        for (BlockPos h : set) {
            double dx = h.getX() - pos.getX(), dz = h.getZ() - pos.getZ();
            if (dx * dx + dz * dz <= r2) return true;
        }
        return false;
    }

    // ---------- yaşam döngüsü ----------
    @Override
    public void onLoad() {
        super.onLoad();
        if (level == null) return;
        if (level.isClientSide) CLIENT_HEARTS.add(worldPosition.immutable());
        else ACTIVE.computeIfAbsent(level.dimension(), k -> new HashSet<>()).add(worldPosition.immutable());
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        forget();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        forget();
    }

    private void forget() {
        if (level == null) return;
        if (level.isClientSide) CLIENT_HEARTS.remove(worldPosition);
        else {
            Set<BlockPos> set = ACTIVE.get(level.dimension());
            if (set != null) set.remove(worldPosition);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        surfaceRadius = Mth.clamp(tag.getInt("SurfaceRadius"), START_RADIUS, MAX_RADIUS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("SurfaceRadius", surfaceRadius);
    }

    // ---------- tick ----------
    public static void serverTick(Level lvl, BlockPos pos, BlockState state, StoneHeartBlockEntity be) {
        if (!(lvl instanceof ServerLevel level)) return;
        long t = level.getGameTime() + (pos.asLong() & 63);
        RandomSource rng = level.random;

        if (t % 120 == 0) {
            // Boğuk borozan: ~64 blok uzaktan duyulur, yaklaştıkça yükselir.
            level.playSound(null, pos, StonePlague.HEART_HORN.get(), SoundSource.HOSTILE, 4.0F, 0.96F + rng.nextFloat() * 0.08F);
            level.sendParticles(ParticleTypes.ASH, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 24, 1.2, 1.2, 1.2, 0.02);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()),
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.4, 0.4, 0.4, 0.05);
        }
        if (t % 600 == 0 && be.surfaceRadius < MAX_RADIUS) {
            be.surfaceRadius++;
            be.setChanged();
        }
        if (t % 200 == 0 && PetrifiedLand.canAlterTerrain(level)) {
            // Üstteki yüzey taşlaşır.
            double ang = rng.nextDouble() * Math.PI * 2;
            double dist = Math.sqrt(rng.nextDouble()) * be.surfaceRadius;
            PetrifiedLand.corrupt(level, pos.getX() + 0.5 + Math.cos(ang) * dist, pos.getZ() + 0.5 + Math.sin(ang) * dist, 3);
        }
        if (t % 400 == 0) spawnGuardian(level, pos, rng);
    }

    /** Odada 2'den az taş canlı varsa bir muhafız doğur. */
    private static void spawnGuardian(ServerLevel level, BlockPos heart, RandomSource rng) {
        int near = level.getEntitiesOfClass(Mob.class, new AABB(heart).inflate(12), Petrification::isPetrified).size();
        if (near >= 2) return;
        float r = rng.nextFloat();
        EntityType<? extends StoneStatue> type = r < 0.55F ? StonePlague.STONE_STATUE.get()
                : r < 0.85F ? StonePlague.GLOOM_STATUE.get() : StonePlague.PETRIFIED_GOLEM.get();
        for (int i = 0; i < 16; i++) {
            BlockPos p = heart.offset(rng.nextInt(11) - 5, rng.nextInt(9) - 6, rng.nextInt(11) - 5);
            if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)) continue;
            StoneStatue s = type.create(level);
            if (s == null) return;
            s.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, rng.nextFloat() * 360, 0);
            if (!level.noCollision(s)) continue;
            level.addFreshEntity(s);
            return;
        }
    }

    /** Kalp kırıldı: çevresindeki bütün taş canlılar paramparça olur. */
    public static void shatter(ServerLevel level, BlockPos pos) {
        Set<BlockPos> set = ACTIVE.get(level.dimension());
        if (set != null) set.remove(pos);
        for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(48), Petrification::isPetrified)) {
            m.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
        }
        level.playSound(null, pos, StonePlague.PETRIFY.get(), SoundSource.HOSTILE, 3.0F, 0.5F);
        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5F, 0.6F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()),
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 120, 1.0, 1.0, 1.0, 0.2);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(pos.getX(), pos.getY(), pos.getZ()) < 96 * 96) {
                p.displayClientMessage(Component.translatable("message.stoneplague.heart_shattered"), true);
            }
        }
    }
}
