package com.stoneplague.worldgen;

import com.mojang.serialization.Codec;
import com.stoneplague.StonePlague;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Yeraltında bir mağara odası ve ortasında taş bir monolit. Monolitin ortasında,
 * dört köşe sütunu arasında açıkta duran Taş Kalbi.
 */
public class StoneHeartFeature extends Feature<NoneFeatureConfiguration> {
    private static final int RX = 7;   // oda yatay yarıçapı
    private static final int RY = 6;   // oda dikey yarıçapı
    private static final int FLAGS = Block.UPDATE_CLIENTS;

    public StoneHeartFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        return generate(ctx.level(), ctx.origin(), ctx.random());
    }

    /** Odayı ve monoliti oluşturur. Yer uygun değilse (sıvı, çok boşluk) false. */
    public static boolean generate(WorldGenLevel level, BlockPos c, RandomSource rng) {
        // 1) Uygunluk: sıvı olmamalı, çoğunlukla dolu kaya olmalı.
        int solid = 0, total = 0;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-RX - 1, -RY - 1, -RX - 1), c.offset(RX + 1, RY + 1, RX + 1))) {
            BlockState s = level.getBlockState(p);
            if (!s.getFluidState().isEmpty()) return false;
            total++;
            if (!s.isAir()) solid++;
        }
        if (solid < total * 0.6) return false;

        // 2) Odayı oy (düzensiz elipsoit), tabanı düz.
        int floorY = c.getY() - RY + 2;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-RX, -RY, -RX), c.offset(RX, RY, RX))) {
            double dx = (p.getX() - c.getX()) / (double) RX, dy = (p.getY() - c.getY()) / (double) RY,
                    dz = (p.getZ() - c.getZ()) / (double) RX;
            double d = dx * dx + dy * dy + dz * dz;
            if (d > 1.0 + (rng.nextDouble() - 0.5) * 0.18 || p.getY() < floorY) continue;
            if (level.getBlockState(p).is(Blocks.BEDROCK)) continue;
            level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
        }
        // Taban: kırık derin kayrak, tüf, çakıl karışımı.
        for (int dx = -RX; dx <= RX; dx++) {
            for (int dz = -RX; dz <= RX; dz++) {
                BlockPos f = new BlockPos(c.getX() + dx, floorY - 1, c.getZ() + dz);
                if (!level.getBlockState(f.above()).isAir() || level.getBlockState(f).is(Blocks.BEDROCK)) continue;
                level.setBlock(f, floorBlock(rng), FLAGS);
            }
        }

        // 3) Monolit: 3x3 taban, kalbin olduğu katta sadece 4 köşe sütunu (kalp her yönden görünür), tepede piramit.
        int heartY = floorY + 4;
        int topY = floorY + 9;
        for (int y = floorY; y <= topY; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    boolean corner = dx != 0 && dz != 0;
                    boolean center = dx == 0 && dz == 0;
                    if (y == heartY && !corner) continue;            // açık kat
                    if (y >= topY - 1 && !center) continue;          // tepe incelir
                    BlockPos p = new BlockPos(c.getX() + dx, y, c.getZ() + dz);
                    BlockState s;
                    if (y >= topY - 1) s = Blocks.CHISELED_TUFF_BRICKS.defaultBlockState();
                    else if (corner) s = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                    else if (y == heartY - 1 || y == heartY + 1) s = Blocks.CHISELED_TUFF_BRICKS.defaultBlockState();
                    else s = (rng.nextFloat() < 0.75F ? Blocks.TUFF_BRICKS : Blocks.DEEPSLATE_TILES).defaultBlockState();
                    level.setBlock(p, s, FLAGS);
                }
            }
        }
        level.setBlock(new BlockPos(c.getX(), heartY, c.getZ()), StonePlague.STONE_HEART.get().defaultBlockState(), Block.UPDATE_ALL);

        // 4) Doğa: duvarlarda parlayan liken, tavandan meyveli sarmaşık, yerde yosun ve moloz.
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-RX, floorY - c.getY(), -RX), c.offset(RX, RY, RX))) {
            if (!level.getBlockState(p).isAir()) continue;
            if (Math.abs(p.getX() - c.getX()) <= 1 && Math.abs(p.getZ() - c.getZ()) <= 1) continue; // monolitin içi
            BlockPos below = p.below();
            BlockState belowState = level.getBlockState(below);
            if (p.getY() == floorY && belowState.isFaceSturdy(level, below, Direction.UP)) {
                float r = rng.nextFloat();
                if (r < 0.07F) level.setBlock(p, Blocks.MOSS_CARPET.defaultBlockState(), FLAGS);
                else if (r < 0.10F) level.setBlock(p, slab(rng), FLAGS);
                continue;
            }
            BlockPos above = p.above();
            if (level.getBlockState(above).isFaceSturdy(level, above, Direction.DOWN) && rng.nextFloat() < 0.09F) {
                hangVines(level, p, rng);
                continue;
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos w = p.relative(d);
                if (level.getBlockState(w).isFaceSturdy(level, w, d.getOpposite()) && rng.nextFloat() < 0.07F) {
                    level.setBlock(p, Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(d), true), FLAGS);
                    break;
                }
            }
        }
        return true;
    }

    private static BlockState floorBlock(RandomSource rng) {
        float r = rng.nextFloat();
        if (r < 0.40F) return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        if (r < 0.65F) return Blocks.TUFF.defaultBlockState();
        if (r < 0.80F) return Blocks.DEEPSLATE_TILES.defaultBlockState();
        if (r < 0.92F) return Blocks.GRAVEL.defaultBlockState();
        return Blocks.MOSS_BLOCK.defaultBlockState();
    }

    private static BlockState slab(RandomSource rng) {
        Block b = rng.nextBoolean() ? Blocks.COBBLED_DEEPSLATE_SLAB : Blocks.TUFF_SLAB;
        return b.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    }

    private static void hangVines(WorldGenLevel level, BlockPos top, RandomSource rng) {
        int len = 1 + rng.nextInt(5);
        int placed = 0;
        while (placed < len && level.getBlockState(top.below(placed)).isAir()) placed++;
        for (int i = 0; i < placed; i++) {
            boolean tip = i == placed - 1;
            BlockState v = (tip ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState()
                    .setValue(CaveVines.BERRIES, rng.nextFloat() < 0.35F);
            level.setBlock(top.below(i), v, FLAGS);
        }
    }
}
