package com.stoneplague;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Taşlaşmış Topraklar biyomu: taş canlıların etrafında doğar, kenarlarından yavaşça yayılır.
 * Zemin gürültü haritasına göre lekeler halinde karışık taş türlerine dönüşür; ağaçlar taşlaşır.
 * Sadece doğal zemin, bitkiler ve doğal ağaçlar değişir; oyuncu yapılarına dokunulmaz.
 */
public final class PetrifiedLand {
    private PetrifiedLand() {}

    public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, StonePlague.id("petrified_wastes"));

    /** Biyomu değişen, istemcilere yeniden gönderilecek chunk'lar. */
    private static final Map<ServerLevel, Set<ChunkAccess>> DIRTY = new WeakHashMap<>();

    public static boolean isPetrifiedBiome(Level level, BlockPos pos) {
        return level.getBiome(pos).is(BIOME);
    }

    public static boolean canAlterTerrain(ServerLevel level) {
        return Config.PETRIFY_TERRAIN.get() && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    // ------------------------------------------------------------------ yama dönüştürme

    /** (cx, cz) çevresinde yaklaşık daire şeklinde, kenarı düzensiz bir alanı taşlaştırır. Dönüşen sütun sayısını döner. */
    public static int corrupt(ServerLevel level, double cx, double cz, int radius) {
        RandomSource rng = level.random;
        Holder<Biome> biome = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(BIOME);
        int bx = Mth.floor(cx), bz = Mth.floor(cz);
        Map<Long, Set<Long>> quartsByChunk = new HashMap<>();
        int changed = 0;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > radius + 0.5) continue;
                if (d > radius - 1.0 && rng.nextFloat() < 0.5F) continue; // düzensiz kenar
                int x = bx + dx, z = bz + dz;
                if (!level.hasChunk(x >> 4, z >> 4)) continue;
                if (petrifyColumn(level, x, z, rng)) changed++;
                long chunk = ChunkPos.asLong(x >> 4, z >> 4);
                quartsByChunk.computeIfAbsent(chunk, k -> new HashSet<>())
                        .add(ChunkPos.asLong(QuartPos.fromBlock(x), QuartPos.fromBlock(z)));
            }
        }
        setBiome(level, biome, quartsByChunk);
        return changed;
    }

    private static void setBiome(ServerLevel level, Holder<Biome> biome, Map<Long, Set<Long>> quartsByChunk) {
        for (Map.Entry<Long, Set<Long>> e : quartsByChunk.entrySet()) {
            ChunkPos cp = new ChunkPos(e.getKey());
            ChunkAccess chunk = level.getChunk(cp.x, cp.z);
            Set<Long> quarts = e.getValue();
            chunk.fillBiomesFromNoise((qx, qy, qz, sampler) -> quarts.contains(ChunkPos.asLong(qx, qz))
                    ? biome : chunk.getNoiseBiome(qx, qy, qz), level.getChunkSource().randomState().sampler());
            chunk.setUnsaved(true);
            DIRTY.computeIfAbsent(level, k -> new HashSet<>()).add(chunk);
        }
    }

    /** Biriken biyom değişikliklerini istemcilere gönder (saniyede bir). */
    public static void flush(ServerLevel level) {
        Set<ChunkAccess> set = DIRTY.remove(level);
        if (set != null && !set.isEmpty()) {
            level.getChunkSource().chunkMap.resendBiomesForChunks(new ArrayList<>(set));
        }
    }

    // ------------------------------------------------------------------ tek sütun

    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static boolean isNaturalGround(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || s.is(BlockTags.BASE_STONE_OVERWORLD)
                || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.CLAY);
    }

    private static boolean isPlant(BlockState s) {
        if (s.is(BlockTags.CROPS)) return false; // tarlalar oyuncunundur
        return s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS) || s.is(Blocks.SWEET_BERRY_BUSH)
                || s.is(Blocks.MOSS_CARPET) || s.is(Blocks.SNOW) || s.is(Blocks.PINK_PETALS)
                || (s.canBeReplaced() && s.getFluidState().isEmpty());
    }

    /** Bir sütunu yukarıdan aşağı taşlaştırır. Bir şey değiştiyse true. */
    private static boolean petrifyColumn(ServerLevel level, int x, int z, RandomSource rng) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        int minY = Math.max(level.getMinBuildHeight(), top - 28);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean changed = false;
        boolean underCanopy = false;
        boolean firstSolid = true;
        long seed = level.getSeed();
        for (int y = top; y > minY; y--) {
            BlockState s = level.getBlockState(p.set(x, y, z));
            if (s.isAir() || s.is(Blocks.BARRIER) || isOvergrowth(s)) continue;
            if (!s.getFluidState().isEmpty()) return changed;              // su/lav: dokunma
            if (s.is(BlockTags.LEAVES)) {
                if (s.hasProperty(LeavesBlock.PERSISTENT) && s.getValue(LeavesBlock.PERSISTENT)) return changed; // oyuncu koymuş
                // Taş yapraklar: taç taşa döner, yer yer boşluklar kalır; üstü yosun, altından parlayan meyve sarkar.
                if (rng.nextFloat() < 0.14F) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
                } else {
                    level.setBlock(p, StonePalette.canopy(rng), FLAGS);
                    overgrowCanopy(level, p.immutable(), firstSolid, rng);
                }
                underCanopy = true;
                firstSolid = false;
                changed = true;
                continue;
            }
            if (s.is(BlockTags.LOGS)) {
                if (!underCanopy) return changed;                           // kütük ev olabilir: dokunma
                level.setBlock(p, StonePalette.trunk(rng), FLAGS);         // taşlaşmış gövde
                overgrowTrunk(level, p.immutable(), rng);
                firstSolid = false;
                changed = true;
                continue;
            }
            if (isPlant(s)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
                changed = true;
                continue;
            }
            if (isNaturalGround(s)) {
                level.setBlock(p, StonePalette.surface(seed, x, z, rng), FLAGS);
                for (int k = 1; k <= 3; k++) {
                    BlockPos below = p.below(k);
                    if (isNaturalGround(level.getBlockState(below))) {
                        level.setBlock(below, StonePalette.subsurface(rng), FLAGS);
                    }
                }
                decorate(level, p.above(), seed, x, z, rng);
                return true;
            }
            return changed; // başka bir şey (oyuncu bloğu, buz, ...): dur
        }
        return changed;
    }

    // ------------------------------------------------------------------ doğa geri alıyor

    /** Taşlaşmış ağaçların üstündeki bitkiler: sütun yürüyüşünde bunlara dokunulmaz. */
    private static boolean isOvergrowth(BlockState s) {
        return s.is(Blocks.CAVE_VINES) || s.is(Blocks.CAVE_VINES_PLANT) || s.is(Blocks.VINE)
                || s.is(Blocks.GLOW_LICHEN) || s.is(Blocks.MOSS_CARPET);
    }

    /** Taş taç bloğu: üstüne yosun halısı, altından parlayan meyveli mağara sarmaşığı, yanlarına liken. */
    private static void overgrowCanopy(ServerLevel level, BlockPos pos, boolean topOfColumn, RandomSource rng) {
        BlockPos up = pos.above();
        if (topOfColumn && rng.nextFloat() < 0.4F && level.getBlockState(up).isAir()) {
            level.setBlock(up, Blocks.MOSS_CARPET.defaultBlockState(), FLAGS);
        }
        BlockPos down = pos.below();
        if (rng.nextFloat() < 0.22F && level.getBlockState(down).isAir()) {
            int len = 1 + rng.nextInt(4);
            int placed = 0;
            BlockPos.MutableBlockPos m = down.mutable();
            while (placed < len && level.getBlockState(m).isAir()) {
                placed++;
                m.move(0, -1, 0);
            }
            // Gövde üstte, uç (meyveli olabilir) en altta.
            for (int i = 0; i < placed; i++) {
                BlockPos vp = down.below(i);
                boolean tip = i == placed - 1;
                BlockState vine = (tip ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState()
                        .setValue(net.minecraft.world.level.block.CaveVines.BERRIES, rng.nextFloat() < 0.5F);
                level.setBlock(vp, vine, FLAGS);
            }
        }
        if (rng.nextFloat() < 0.12F) attachToSide(level, pos, Blocks.GLOW_LICHEN, rng);
    }

    /** Taş gövde: yanlarına sarmaşık ve parlayan liken. */
    private static void overgrowTrunk(ServerLevel level, BlockPos pos, RandomSource rng) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            float r = rng.nextFloat();
            if (r < 0.22F) attach(level, pos, d, Blocks.VINE);
            else if (r < 0.30F) attach(level, pos, d, Blocks.GLOW_LICHEN);
        }
    }

    private static void attachToSide(ServerLevel level, BlockPos pos, Block block, RandomSource rng) {
        attach(level, pos, Direction.Plane.HORIZONTAL.getRandomDirection(rng), block);
    }

    /** pos bloğunun d yönündeki boş hücreye, yüzü pos'a dönük bir sarmaşık/liken koy. */
    private static void attach(ServerLevel level, BlockPos pos, Direction d, Block block) {
        BlockPos at = pos.relative(d);
        if (!level.getBlockState(at).isAir()) return;
        Direction face = d.getOpposite();
        BlockState state = block == Blocks.VINE
                ? Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(face), true)
                : block.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(face), true);
        level.setBlock(at, state, FLAGS);
    }

    /** Yer yer moloz basamakları ve küçük kaya yığınları. */
    private static void decorate(ServerLevel level, BlockPos above, long seed, int x, int z, RandomSource rng) {
        if (!level.getBlockState(above).isAir()) return;
        float r = rng.nextFloat();
        if (r < 0.035F) {
            level.setBlock(above, StonePalette.rubble(rng), FLAGS);
        } else if (r < 0.045F) {
            level.setBlock(above, StonePalette.boulder(seed, x, z, rng), FLAGS);
            if (rng.nextFloat() < 0.35F && level.getBlockState(above.above()).isAir()) {
                level.setBlock(above.above(), StonePalette.rubble(rng), FLAGS);
            }
            if (rng.nextFloat() < 0.4F) attachToSide(level, above, Blocks.GLOW_LICHEN, rng);
        } else if (r < 0.075F) {
            level.setBlock(above, Blocks.MOSS_CARPET.defaultBlockState(), FLAGS);
        }
    }

    // ------------------------------------------------------------------ yayılma

    /** Oyuncuların çevresinde biyom kenarlarından yavaşça yayıl. LevelTickEvent'ten saniyede bir çağrılır. */
    public static void spreadTick(ServerLevel level) {
        int attempts = Config.SPREAD_ATTEMPTS.get();
        if (attempts <= 0 || !canAlterTerrain(level)) return;
        RandomSource rng = level.random;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            for (int i = 0; i < attempts; i++) {
                int x = Mth.floor(player.getX()) + rng.nextInt(161) - 80;
                int z = Mth.floor(player.getZ()) + rng.nextInt(161) - 80;
                if (!level.hasChunk(x >> 4, z >> 4)) continue;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (!isPetrifiedBiome(level, new BlockPos(x, y, z))) continue;
                // Biyom yalnızca bir Taş Kalbi'nin yakınında kendiliğinden yayılır.
                if (Config.SPREAD_REQUIRES_HEART.get() && !com.stoneplague.block.StoneHeartBlockEntity
                        .isNearActiveHeart(level, new BlockPos(x, y, z), Config.HEART_SPREAD_RANGE.get())) continue;
                double ang = rng.nextDouble() * Math.PI * 2;
                int dist = 3 + rng.nextInt(4);
                int tx = x + Mth.floor(Math.cos(ang) * dist), tz = z + Mth.floor(Math.sin(ang) * dist);
                if (!level.hasChunk(tx >> 4, tz >> 4)) continue;
                int ty = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
                if (isPetrifiedBiome(level, new BlockPos(tx, ty, tz))) continue;
                corrupt(level, tx + 0.5, tz + 0.5, 2 + rng.nextInt(2));
            }
        }
    }
}
