package com.stoneplague;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Taşlaşmış Topraklar'ın blok karışımı. Rastgele tuz-biber değil: dünya tohumuna bağlı gürültü
 * haritasıyla lekeler halinde bölgeler (çakıllık, andezitlik, kırıktaş, yosunlu kesimler) oluşur
 * ve bunlar birbirine geçer.
 */
public final class StonePalette {
    private StonePalette() {}

    // ---------- tohumlu, sürekli 2D değer gürültüsü ----------
    private static double hash01(long seed, int x, int z) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33; h *= 0xFF51AFD7ED558CCDL; h ^= h >>> 33; h *= 0xC4CEB9FE1A85EC53L; h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    private static double noise(long seed, double x, double z) {
        int x0 = Mth.floor(x), z0 = Mth.floor(z);
        double tx = x - x0, tz = z - z0;
        double sx = tx * tx * (3 - 2 * tx), sz = tz * tz * (3 - 2 * tz);
        double a = Mth.lerp(sx, hash01(seed, x0, z0), hash01(seed, x0 + 1, z0));
        double b = Mth.lerp(sx, hash01(seed, x0, z0 + 1), hash01(seed, x0 + 1, z0 + 1));
        return Mth.lerp(sz, a, b);
    }

    private static double fbm(long seed, int x, int z, double scale) {
        return noise(seed, x / scale, z / scale) * 0.65 + noise(seed + 7, x / (scale * 0.45), z / (scale * 0.45)) * 0.35;
    }

    private static BlockState pick(RandomSource rng, Object... weighted) {
        int total = 0;
        for (int i = 1; i < weighted.length; i += 2) total += (Integer) weighted[i];
        int r = rng.nextInt(total);
        for (int i = 0; i < weighted.length; i += 2) {
            r -= (Integer) weighted[i + 1];
            if (r < 0) return ((Block) weighted[i]).defaultBlockState();
        }
        return Blocks.STONE.defaultBlockState();
    }

    /** Yüzey bloğu. */
    public static BlockState surface(long seed, int x, int z, RandomSource rng) {
        double zone = fbm(seed + 101, x, z, 11.0);  // hangi bölge
        double moss = fbm(seed + 202, x, z, 8.0);   // yosun lekeleri
        boolean mossy = moss > 0.62;
        BlockState s;
        if (zone < 0.24) {
            // çakıllık / döküntü
            s = pick(rng, Blocks.GRAVEL, 60, Blocks.ANDESITE, 20, Blocks.COBBLESTONE, 15, Blocks.TUFF, 5);
        } else if (zone < 0.44) {
            // gri andezit-tüf kesimi
            s = pick(rng, Blocks.ANDESITE, 40, Blocks.STONE, 30, Blocks.TUFF, 20, Blocks.GRAVEL, 10);
        } else if (zone < 0.70) {
            // asıl taş zemin, arada çatlamış taş tuğla kalıntıları
            s = pick(rng, Blocks.STONE, 40, Blocks.COBBLESTONE, 35, Blocks.CRACKED_STONE_BRICKS, 8,
                    Blocks.STONE_BRICKS, 4, Blocks.ANDESITE, 8, Blocks.SMOOTH_STONE, 5);
        } else {
            // kırıktaş ve harabe
            s = pick(rng, Blocks.COBBLESTONE, 45, Blocks.MOSSY_COBBLESTONE, 25, Blocks.CRACKED_STONE_BRICKS, 12,
                    Blocks.STONE, 10, Blocks.COBBLED_DEEPSLATE, 8);
        }
        if (mossy && rng.nextFloat() < (float) ((moss - 0.62) * 3.5 + 0.35)) s = mossify(s, rng);
        return s;
    }

    private static BlockState mossify(BlockState s, RandomSource rng) {
        if (s.is(Blocks.COBBLESTONE) || s.is(Blocks.STONE) || s.is(Blocks.ANDESITE)) {
            return (rng.nextFloat() < 0.8F ? Blocks.MOSSY_COBBLESTONE : Blocks.MOSS_BLOCK).defaultBlockState();
        }
        if (s.is(Blocks.STONE_BRICKS) || s.is(Blocks.CRACKED_STONE_BRICKS)) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        return s;
    }

    /** Yüzeyin altındaki birkaç blok. */
    public static BlockState subsurface(RandomSource rng) {
        return pick(rng, Blocks.STONE, 60, Blocks.ANDESITE, 18, Blocks.GRAVEL, 12, Blocks.TUFF, 10);
    }

    /** Taşlaşmış ağaç gövdesi. */
    public static BlockState trunk(RandomSource rng) {
        return pick(rng, Blocks.STONE, 45, Blocks.ANDESITE, 30, Blocks.COBBLESTONE, 15, Blocks.TUFF, 10);
    }

    /** Taşlaşmış yaprak (taç). */
    public static BlockState canopy(RandomSource rng) {
        return pick(rng, Blocks.MOSSY_COBBLESTONE, 30, Blocks.MOSS_BLOCK, 18, Blocks.COBBLESTONE, 12,
                Blocks.MOSSY_STONE_BRICKS, 10, Blocks.STONE, 10, Blocks.ANDESITE, 10, Blocks.TUFF, 5, Blocks.COBBLED_DEEPSLATE, 5);
    }

    /** Küçük kaya. */
    public static BlockState boulder(long seed, int x, int z, RandomSource rng) {
        return fbm(seed + 202, x, z, 8.0) > 0.55
                ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                : pick(rng, Blocks.COBBLESTONE, 50, Blocks.ANDESITE, 30, Blocks.STONE, 20);
    }

    /** Yerde moloz: yarım blok veya devrik basamak. */
    public static BlockState rubble(RandomSource rng) {
        Block[] slabs = {Blocks.COBBLESTONE_SLAB, Blocks.MOSSY_COBBLESTONE_SLAB, Blocks.ANDESITE_SLAB, Blocks.STONE_SLAB,
                Blocks.STONE_BRICK_SLAB};
        Block[] stairs = {Blocks.COBBLESTONE_STAIRS, Blocks.MOSSY_COBBLESTONE_STAIRS, Blocks.ANDESITE_STAIRS,
                Blocks.STONE_BRICK_STAIRS};
        if (rng.nextFloat() < 0.65F) {
            return slabs[rng.nextInt(slabs.length)].defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        }
        return stairs[rng.nextInt(stairs.length)].defaultBlockState()
                .setValue(StairBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(rng));
    }
}
