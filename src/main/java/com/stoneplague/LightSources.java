package com.stoneplague;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;

/** Taş canlıların söndürebildiği ışıklar ve oyuncunun elinde tuttuğu ışık. */
public final class LightSources {
    private LightSources() {}

    public static boolean isTorch(BlockState s) {
        return s.is(Blocks.TORCH) || s.is(Blocks.WALL_TORCH) || s.is(Blocks.SOUL_TORCH) || s.is(Blocks.SOUL_WALL_TORCH);
    }

    public static boolean isExtinguishable(BlockState s) {
        if (isTorch(s) || s.is(Blocks.LANTERN) || s.is(Blocks.SOUL_LANTERN) || s.is(Blocks.JACK_O_LANTERN)) return true;
        boolean litType = s.is(BlockTags.CANDLES) || s.is(BlockTags.CANDLE_CAKES) || s.is(BlockTags.CAMPFIRES);
        return litType && s.hasProperty(BlockStateProperties.LIT) && s.getValue(BlockStateProperties.LIT);
    }

    /** En yakın söndürülebilir ışık (yoksa null). */
    public static BlockPos findNearby(ServerLevel level, BlockPos center, int radius) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-radius, -2, -radius), center.offset(radius, 3, radius))) {
            if (!isExtinguishable(level.getBlockState(p))) continue;
            double d = p.distSqr(center);
            if (d < bestDist) {
                bestDist = d;
                best = p.immutable();
            }
        }
        return best;
    }

    /** Işığı söndür: meşale -> yanmış çubuk, fener devrilir, mum/kamp ateşi söner, balkabağı fener -> oyma balkabağı. */
    public static void extinguish(ServerLevel level, BlockPos pos, Entity stone) {
        BlockState s = level.getBlockState(pos);
        if (!isExtinguishable(s)) return;
        if (isTorch(s)) {
            level.removeBlock(pos, false);
            Block.popResource(level, pos, new ItemStack(Items.STICK));
        } else if (s.is(Blocks.LANTERN) || s.is(Blocks.SOUL_LANTERN)) {
            level.destroyBlock(pos, true, stone);
        } else if (s.is(Blocks.JACK_O_LANTERN)) {
            level.setBlock(pos, Blocks.CARVED_PUMPKIN.defaultBlockState()
                    .setValue(CarvedPumpkinBlock.FACING, s.getValue(CarvedPumpkinBlock.FACING)), Block.UPDATE_ALL);
        } else {
            level.setBlock(pos, s.setValue(BlockStateProperties.LIT, false), Block.UPDATE_ALL);
        }
        level.gameEvent(stone, GameEvent.BLOCK_CHANGE, pos);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.7F, 0.8F + level.random.nextFloat() * 0.3F);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 6, 0.15, 0.15, 0.15, 0.01);
    }

    /** Oyuncunun elinde ışık saçan bir blok (meşale, fener, parıltı taşı...) var mı? */
    public static boolean holdsLight(Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof BlockItem bi && bi.getBlock().defaultBlockState().getLightEmission() >= 10) {
                return true;
            }
        }
        return false;
    }
}
