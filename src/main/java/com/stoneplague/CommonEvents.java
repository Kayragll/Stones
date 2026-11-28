package com.stoneplague;

import com.stoneplague.entity.StoneStatue;
import com.stoneplague.network.PetrifiedSyncPayload;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = StonePlague.MODID)
public final class CommonEvents {
    private CommonEvents() {}

    // ---------- Senkronizasyon ----------
    @SubscribeEvent
    public static void startTracking(PlayerEvent.StartTracking event) {
        Entity target = event.getTarget();
        if (target instanceof Mob && target.getData(StonePlague.PETRIFIED) && event.getEntity() instanceof ServerPlayer sp
                && sp.connection != null && sp.connection.hasChannel(PetrifiedSyncPayload.TYPE)) {
            PacketDistributor.sendToPlayer(sp, new PetrifiedSyncPayload(target.getId(), true));
        }
    }

    // ---------- Doğal spawn ----------
    @SubscribeEvent
    public static void finalizeSpawn(FinalizeSpawnEvent event) {
        MobSpawnType type = event.getSpawnType();
        if (type != MobSpawnType.NATURAL && type != MobSpawnType.CHUNK_GENERATION) return;
        Mob mob = event.getEntity();
        // Taşlaşmış Topraklar'da doğan her canlı taş heykeldir (sayı sınırıyla).
        if (event.getLevel().getBiome(mob.blockPosition()).is(PetrifiedLand.BIOME)) {
            int nearby = event.getLevel().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(48),
                    Petrification::isPetrified).size();
            if (nearby >= Config.BIOME_STATUE_CAP.get()) {
                event.setSpawnCancelled(true);
            } else if (Petrification.canBePetrified(mob)) {
                Petrification.petrify(mob);
            }
            return;
        }
        if (!Petrification.canBePetrified(mob)) return;
        if (mob.getRandom().nextDouble() >= Config.NATURAL_SPAWN_CHANCE.get()) return;
        int nearby = event.getLevel().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(64),
                Petrification::isPetrified).size();
        if (nearby >= Config.NATURAL_SPAWN_NEARBY_CAP.get()) return;
        Petrification.petrify(mob);
    }

    // ---------- Biyom yayılması ----------
    @SubscribeEvent
    public static void levelTick(net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (level.getGameTime() % 20 == 0) {
            PetrifiedLand.spreadTick(level);
            PetrifiedLand.flush(level);
        }
    }

    // ---------- Tick sonrası: donmuş dönüşü kilitle ----------
    @SubscribeEvent
    public static void postTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide && Petrification.isPetrified(mob)) {
            StoneBrain.postTick(mob);
        }
    }

    // ---------- Hasar: sadece kazma ----------
    @SubscribeEvent
    public static void incomingDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        // Taş canlıların tek saldırısı taşlaştırmadır: vanilla saldırıları (slime teması, balon balığı vb.) iptal.
        if (!source.is(StonePlague.PETRIFICATION)
                && (Petrification.isPetrified(source.getEntity()) || Petrification.isPetrified(source.getDirectEntity()))) {
            event.setCanceled(true);
            return;
        }
        if (!Petrification.isPetrified(event.getEntity())) return;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return; // /kill ve boşluk
        Mob stone = (Mob) event.getEntity();
        if (source.getDirectEntity() instanceof Player player && source.getEntity() == player) {
            if (player.getMainHandItem().is(ItemTags.PICKAXES)) {
                event.setAmount(event.getAmount() * Config.PICKAXE_DAMAGE_MULTIPLIER.get().floatValue());
                stone.level().playSound(null, stone.getX(), stone.getY(), stone.getZ(),
                        SoundEvents.STONE_HIT, SoundSource.HOSTILE, 1.0F, 0.9F);
                return;
            }
            player.displayClientMessage(Component.translatable("message.stoneplague.need_pickaxe"), true);
            stone.level().playSound(null, stone.getX(), stone.getY(), stone.getZ(),
                    SoundEvents.STONE_HIT, SoundSource.HOSTILE, 0.6F, 1.6F);
        }
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void knockback(LivingKnockBackEvent event) {
        if (Petrification.isPetrified(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void effects(MobEffectEvent.Applicable event) {
        if (Petrification.isPetrified(event.getEntity())) event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    @SubscribeEvent
    public static void conversion(LivingConversionEvent.Pre event) {
        // Taş zombi suda boğulup normal drowned'a dönüşmesin, vb.
        if (Petrification.isPetrified(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void split(MobSplitEvent event) {
        // Taş slime bölünürse yavruları da taş olsun.
        if (Petrification.isPetrified(event.getParent())) {
            event.getChildren().forEach(Petrification::petrify);
        }
    }

    // ---------- Ölüm ----------
    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        if (event.getEntity() instanceof Player player && event.getSource().is(StonePlague.PETRIFICATION)) {
            StoneStatue statue = StonePlague.STONE_STATUE.get().create(level);
            if (statue != null) {
                statue.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
                statue.setYHeadRot(player.getYHeadRot());
                statue.yBodyRot = player.yBodyRot;
                statue.setCustomName(Component.translatable("entity.stoneplague.stone_statue.named", player.getName()));
                statue.setCustomNameVisible(false);
                level.addFreshEntity(statue);
                Petrification.stoneEffects(level, statue, false);
                if (PetrifiedLand.canAlterTerrain(level)) PetrifiedLand.corrupt(level, statue.getX(), statue.getZ(), 3);
            }
        } else if (Petrification.isPetrified(event.getEntity())) {
            Petrification.stoneEffects(level, event.getEntity(), true);
        }
    }

    @SubscribeEvent
    public static void drops(LivingDropsEvent event) {
        if (!Petrification.isPetrified(event.getEntity())) return;
        event.getDrops().clear();
        Entity e = event.getEntity();
        int count = 1 + e.getRandom().nextInt(3);
        event.getDrops().add(new ItemEntity(e.level(), e.getX(), e.getY() + 0.5, e.getZ(), new ItemStack(Items.COBBLESTONE, count)));
        if (e.getRandom().nextFloat() < 0.15F) {
            event.getDrops().add(new ItemEntity(e.level(), e.getX(), e.getY() + 0.5, e.getZ(), new ItemStack(Items.GRAVEL)));
        }
    }

    // ---------- Komutlar ----------
    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("stoneplague")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("petrify").then(Commands.argument("targets", EntityArgument.entities())
                        .executes(ctx -> {
                            int n = 0;
                            for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
                                if (e instanceof Mob mob && !Petrification.isPetrified(mob)
                                        && !mob.getType().is(StonePlague.PETRIFICATION_IMMUNE)) {
                                    Petrification.petrify(mob);
                                    n++;
                                }
                            }
                            int count = n;
                            ctx.getSource().sendSuccess(() -> Component.translatable("commands.stoneplague.petrify", count), true);
                            return n;
                        })))
                .then(Commands.literal("biome").then(Commands.argument("radius", IntegerArgumentType.integer(1, 48))
                        .executes(ctx -> {
                            ServerLevel level = ctx.getSource().getLevel();
                            var pos = ctx.getSource().getPosition();
                            int n = PetrifiedLand.corrupt(level, pos.x, pos.z, IntegerArgumentType.getInteger(ctx, "radius"));
                            PetrifiedLand.flush(level);
                            ctx.getSource().sendSuccess(() -> Component.translatable("commands.stoneplague.biome", n), true);
                            return n;
                        })))
                .then(Commands.literal("heart").executes(ctx -> {
                    ServerLevel level = ctx.getSource().getLevel();
                    BlockPos at = BlockPos.containing(ctx.getSource().getPosition()).below(12);
                    boolean ok = com.stoneplague.worldgen.StoneHeartFeature.generate(level, at, level.random);
                    if (ok) ctx.getSource().sendSuccess(() -> Component.translatable("commands.stoneplague.heart", at.getX(), at.getY(), at.getZ()), true);
                    else ctx.getSource().sendFailure(Component.translatable("commands.stoneplague.heart.failed"));
                    return ok ? 1 : 0;
                }))
                .then(Commands.literal("cure").then(Commands.argument("targets", EntityArgument.entities())
                        .executes(ctx -> {
                            int n = 0;
                            for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
                                if (e instanceof Mob mob && Petrification.isPetrified(mob)) {
                                    Petrification.cure(mob);
                                    n++;
                                }
                            }
                            int count = n;
                            ctx.getSource().sendSuccess(() -> Component.translatable("commands.stoneplague.cure", count), true);
                            return n;
                        }))));
    }
}
