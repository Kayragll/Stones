package com.stoneplague;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.phys.Vec3;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Otomatik testler: ./gradlew runGameTestServer */
@GameTestHolder(StonePlague.MODID)
@PrefixGameTestTemplate(false)
public class StonePlagueGameTests {

    /** Taş zombi, kimse bakmazken ineğe yürüyüp onu taşa çevirmeli. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void infectionSpreads(GameTestHelper h) {
        Zombie zombie = h.spawn(EntityType.ZOMBIE, 1, 2, 1);
        Cow cow = h.spawnWithNoFreeWill(EntityType.COW, 5, 2, 5);
        Petrification.petrify(zombie);
        h.succeedWhen(() -> h.assertTrue(Petrification.isPetrified(cow), "inek henüz taşlaşmadı"));
    }

    /** Brain kullanan canlılar (köylü) da taşlaşınca avlanmalı. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void brainMobHunts(GameTestHelper h) {
        Villager villager = h.spawn(EntityType.VILLAGER, 1, 2, 1);
        Cow cow = h.spawnWithNoFreeWill(EntityType.COW, 5, 2, 5);
        Petrification.petrify(villager);
        h.succeedWhen(() -> h.assertTrue(Petrification.isPetrified(cow), "köylü ineğe ulaşamadı"));
    }

    /** Slime kendi zıplama kontrolünü dinlemese de ineğe gidip onu taşlaştırmalı. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void slimeHunts(GameTestHelper h) {
        net.minecraft.world.entity.monster.Slime slime = h.spawn(EntityType.SLIME, 1, 2, 1);
        slime.setSize(2, true);
        Cow cow = h.spawnWithNoFreeWill(EntityType.COW, 5, 2, 5);
        Petrification.petrify(slime);
        h.succeedWhen(() -> h.assertTrue(Petrification.isPetrified(cow), "slime ineğe ulaşamadı"));
    }

    /** Uçan canlılar da avlanmalı (havada süzülerek). */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void flyerHunts(GameTestHelper h) {
        net.minecraft.world.entity.animal.Bee bee = h.spawn(EntityType.BEE, 1, 2, 1);
        Cow cow = h.spawnWithNoFreeWill(EntityType.COW, 5, 2, 5);
        Petrification.petrify(bee);
        h.succeedWhen(() -> h.assertTrue(Petrification.isPetrified(cow), "arı ineğe ulaşamadı"));
    }

    /** Taş canlıların vanilla saldırıları hasar vermemeli (tek saldırıları taşlaştırma). */
    @GameTest(template = "arena")
    public static void noVanillaAttacks(GameTestHelper h) {
        Zombie zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        Cow cow = h.spawnWithNoFreeWill(EntityType.COW, 5, 2, 5);
        Petrification.petrify(zombie);
        float hp = cow.getHealth();
        cow.hurt(h.getLevel().damageSources().mobAttack(zombie), 5.0F);
        h.assertTrue(cow.getHealth() == hp, "taş canlının vanilla saldırısı hasar verdi");
        h.succeed();
    }

    // ---------- Hız: her taş canlı moveSpeed (blok/saniye) hızına ulaşmalı ----------

    @GameTest(template = "track", timeoutTicks = 200)
    public static void speedZombie(GameTestHelper h) { measureSpeed(h, EntityType.ZOMBIE); }

    @GameTest(template = "track", timeoutTicks = 200)
    public static void speedCow(GameTestHelper h) { measureSpeed(h, EntityType.COW); }

    @GameTest(template = "track", timeoutTicks = 200)
    public static void speedSlime(GameTestHelper h) { measureSpeed(h, EntityType.SLIME); }

    @GameTest(template = "track", timeoutTicks = 200)
    public static void speedBee(GameTestHelper h) { measureSpeed(h, EntityType.BEE); }

    private static void measureSpeed(GameTestHelper h, EntityType<? extends net.minecraft.world.entity.Mob> type) {
        net.minecraft.world.entity.Mob mob = h.spawn(type, 1, 2, 2);
        h.spawnWithNoFreeWill(EntityType.COW, 22, 2, 2);
        Petrification.petrify(mob);
        double expected = Config.MOVE_SPEED.get();
        h.runAfterDelay(15, () -> {
            double x0 = mob.getX(), z0 = mob.getZ();
            h.runAfterDelay(20, () -> {
                double dx = mob.getX() - x0, dz = mob.getZ() - z0;
                double bps = Math.sqrt(dx * dx + dz * dz); // 20 tick = 1 saniye
                System.out.println("SPEED " + type.toShortString() + " = " + String.format("%.2f", bps) + " blok/sn");
                h.assertTrue(bps >= expected * 0.75 && bps <= expected * 1.3,
                        type.toShortString() + " hızı " + String.format("%.2f", bps) + " blok/sn, beklenen ~" + expected);
                h.succeed();
            });
        });
    }

    /** Kazma dışındaki hasar işlemez; ateş tutmaz. */
    @GameTest(template = "arena")
    public static void immuneToNonPickaxe(GameTestHelper h) {
        Zombie zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 3, 2, 3);
        Petrification.petrify(zombie);
        float hp = zombie.getHealth();
        DamageSource generic = h.getLevel().damageSources().generic();
        zombie.hurt(generic, 10.0F);
        zombie.hurt(h.getLevel().damageSources().inFire(), 10.0F);
        zombie.igniteForSeconds(5);
        h.runAfterDelay(5, () -> {
            h.assertTrue(zombie.getHealth() == hp, "taş canlı hasar aldı: " + zombie.getHealth());
            h.assertFalse(zombie.isOnFire(), "taş canlı yanıyor");
            h.assertTrue(zombie.isAlive(), "taş canlı öldü");
            h.succeed();
        });
    }

    /** /kill gibi bypass hasarı yine öldürür, ölünce taş düşürür. */
    @GameTest(template = "arena")
    public static void killDropsCobble(GameTestHelper h) {
        Cow cow = h.spawnWithNoFreeWill(EntityType.COW, 3, 2, 3);
        Petrification.petrify(cow);
        cow.hurt(h.getLevel().damageSources().fellOutOfWorld(), 1000.0F);
        h.runAfterDelay(25, () -> {
            h.assertItemEntityPresent(net.minecraft.world.item.Items.COBBLESTONE);
            h.assertItemEntityNotPresent(net.minecraft.world.item.Items.BEEF);
            h.succeed();
        });
    }

    /** Taşlaşma NBT'ye kaydedilip geri yüklenmeli. */
    @GameTest(template = "arena")
    public static void petrificationPersists(GameTestHelper h) {
        Cow cow = h.spawnWithNoFreeWill(EntityType.COW, 3, 2, 3);
        Petrification.petrify(cow);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        cow.saveWithoutId(tag);
        Cow copy = EntityType.COW.create(h.getLevel());
        copy.load(tag);
        h.assertTrue(Petrification.isPetrified(copy), "taşlaşma kaydedilmedi");
        h.assertTrue(copy.isPersistenceRequired(), "taş canlı despawn olabilir");
        h.succeed();
    }

    // ---------- Bakış testleri (ayrı batch: başka testlerin canlılarını dondurmasın) ----------

    /** Oyuncu bakarken taş canlı kıpırdamamalı; arkasını dönünce ineğe gidip onu taşlaştırmalı. */
    @GameTest(template = "arena", batch = "gaze_freeze", timeoutTicks = 300)
    public static void gazeFreezes(GameTestHelper h) {
        ServerPlayer player = placePlayer(h, h.makeMockServerPlayerInLevel(), 1, 1);
        Zombie zombie = h.spawn(EntityType.ZOMBIE, 5, 2, 5);
        Cow cow = h.spawnWithNoFreeWill(EntityType.COW, 5, 2, 1);
        Petrification.petrify(zombie);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, zombie.getEyePosition());
        h.runAfterDelay(10, () -> {
            Vec3 start = zombie.position();
            h.runAfterDelay(60, () -> {
                double moved = zombie.position().distanceTo(start);
                h.assertTrue(moved < 0.05, "bakılırken taş canlı hareket etti: " + moved);
                h.assertFalse(Petrification.isPetrified(cow), "bakılırken inek taşlaştı");
                // Şimdi arkanı dön.
                Vec3 away = player.getEyePosition().subtract(zombie.getEyePosition().subtract(player.getEyePosition()));
                player.lookAt(EntityAnchorArgument.Anchor.EYES, away);
                h.succeedWhen(() -> {
                    h.assertTrue(Petrification.isPetrified(cow), "arkası dönükken inek taşlaşmadı: z=" + h.relativeVec(zombie.position()) + " c=" + h.relativeVec(cow.position())
                            + " p=" + h.relativeVec(player.position()) + " tgt=" + zombie.getData(StonePlague.BRAIN_STATE).target
                            + " frozen=" + zombie.getData(StonePlague.BRAIN_STATE).frozen + " look=" + player.getViewVector(1));
                    h.getLevel().getServer().getPlayerList().remove(player);
                });
            });
        });
    }

    /** Oyuncu arkasını dönerse taş canlı gelir; oyuncu ölür ve yerinde heykel kalır. */
    @GameTest(template = "arena", batch = "gaze_attack", timeoutTicks = 300)
    public static void lookingAwayKills(GameTestHelper h) {
        ServerPlayer player = placePlayer(h, makeSurvivalPlayer(h), 1, 1);
        Zombie zombie = h.spawn(EntityType.ZOMBIE, 5, 2, 5);
        Petrification.petrify(zombie);
        // Taş canlının tam tersi yöne bak.
        Vec3 away = player.getEyePosition().subtract(zombie.getEyePosition().subtract(player.getEyePosition()));
        player.lookAt(EntityAnchorArgument.Anchor.EYES, away);
        h.succeedWhen(() -> {
            h.assertTrue(player.isDeadOrDying(), "oyuncu hâlâ yaşıyor");
            h.assertEntityPresent(StonePlague.STONE_STATUE.get());
            h.getLevel().getServer().getPlayerList().remove(player);
        });
    }

    // ---------- Karanlık ve ışık ----------

    /** Arena'yı taş duvar ve tavanla kapat: içeri hiç gök ışığı girmez. */
    private static void darkBox(GameTestHelper h) {
        net.minecraft.world.level.block.state.BlockState stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) {
                h.setBlock(x, 5, z, stone);
                if (x == 0 || x == 6 || z == 0 || z == 6) {
                    for (int y = 2; y <= 4; y++) h.setBlock(x, y, z, stone);
                }
            }
        }
    }

    /** Karanlıkta bakılsa bile hareket eder. */
    @GameTest(template = "arena", batch = "dark_free", timeoutTicks = 300)
    public static void darkMovesFreely(GameTestHelper h) {
        darkBox(h);
        ServerPlayer player = placePlayer(h, h.makeMockServerPlayerInLevel(), 1, 1);
        Zombie zombie = h.spawn(EntityType.ZOMBIE, 4, 2, 4);
        Cow cow = h.spawnWithNoFreeWill(EntityType.COW, 4, 2, 1);
        Petrification.petrify(zombie);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, zombie.getEyePosition());
        h.succeedWhen(() -> {
            h.assertTrue(Petrification.isPetrified(cow), "karanlıkta taş canlı hareket etmedi");
            h.getLevel().getServer().getPlayerList().remove(player);
        });
    }

    /** Meşale ışığında bakılınca yine donar. */
    @GameTest(template = "arena", batch = "dark_torch", timeoutTicks = 200)
    public static void torchLightFreezes(GameTestHelper h) {
        darkBox(h);
        h.setBlock(4, 2, 3, net.minecraft.world.level.block.Blocks.TORCH.defaultBlockState());
        ServerPlayer player = placePlayer(h, h.makeMockServerPlayerInLevel(), 1, 1);
        Zombie zombie = h.spawn(EntityType.ZOMBIE, 4, 2, 4);
        Cow cow = h.spawnWithNoFreeWill(EntityType.COW, 4, 2, 1);
        Petrification.petrify(zombie);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, zombie.getEyePosition());
        h.runAfterDelay(10, () -> {
            Vec3 start = zombie.position();
            h.runAfterDelay(60, () -> {
                h.getLevel().getServer().getPlayerList().remove(player);
                h.assertTrue(zombie.position().distanceTo(start) < 0.05, "meşale ışığında bakılırken hareket etti");
                h.assertBlockPresent(net.minecraft.world.level.block.Blocks.TORCH, 4, 2, 3);
                h.succeed();
            });
        });
    }

    /** Kimse bakmazken meşaleyi söndürür (yerine yanmış çubuk düşer). */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void extinguishesTorch(GameTestHelper h) {
        darkBox(h);
        h.setBlock(1, 2, 1, net.minecraft.world.level.block.Blocks.TORCH.defaultBlockState());
        Zombie zombie = h.spawn(EntityType.ZOMBIE, 4, 2, 4);
        Petrification.petrify(zombie);
        h.succeedWhen(() -> {
            h.assertBlockNotPresent(net.minecraft.world.level.block.Blocks.TORCH, 1, 2, 1);
            h.assertItemEntityPresent(net.minecraft.world.item.Items.STICK);
        });
    }

    // ---------- Taşlaşmış Topraklar ----------

    /** Çimli zemin, çiçek ve oyuncu bloğu olan bir alanı taşlaştır: biyom değişmeli, çim/çiçek kalmamalı, tahta durmalı. */
    @GameTest(template = "arena")
    public static void corruptsGround(GameTestHelper h) {
        var grass = net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState();
        for (int x = 0; x <= 6; x++) for (int z = 0; z <= 6; z++) h.setBlock(x, 1, z, grass);
        h.setBlock(2, 2, 2, net.minecraft.world.level.block.Blocks.POPPY.defaultBlockState());
        h.setBlock(4, 1, 4, net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState());
        net.minecraft.core.BlockPos c = h.absolutePos(new net.minecraft.core.BlockPos(3, 2, 3));
        PetrifiedLand.corrupt(h.getLevel(), c.getX() + 0.5, c.getZ() + 0.5, 3);
        h.assertTrue(PetrifiedLand.isPetrifiedBiome(h.getLevel(), c), "biyom değişmedi");
        h.assertBlockNotPresent(net.minecraft.world.level.block.Blocks.POPPY, 2, 2, 2);
        for (int x = 2; x <= 4; x++) for (int z = 2; z <= 4; z++) {
            if (x == 4 && z == 4) continue;
            h.assertBlockNotPresent(net.minecraft.world.level.block.Blocks.GRASS_BLOCK, x, 1, z);
        }
        h.assertBlockPresent(net.minecraft.world.level.block.Blocks.OAK_PLANKS, 4, 1, 4);
        h.succeed();
    }

    /** Ağaç taşlaşır: gövde taş olur, yapraklar dökülmez taşa döner, hiç yaprak kalmaz. */
    @GameTest(template = "track")
    public static void treePetrifies(GameTestHelper h) {
        var log = net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState();
        var leaves = net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState();
        h.setBlock(5, 2, 2, log);
        h.setBlock(5, 3, 2, log);
        int[][] crown = {{5, 4, 2}, {4, 4, 2}, {6, 4, 2}, {5, 4, 1}, {5, 4, 3}, {4, 3, 2}, {6, 3, 2}};
        for (int[] c : crown) h.setBlock(c[0], c[1], c[2], leaves);
        net.minecraft.core.BlockPos c = h.absolutePos(new net.minecraft.core.BlockPos(5, 2, 2));
        PetrifiedLand.corrupt(h.getLevel(), c.getX() + 0.5, c.getZ() + 0.5, 2);
        int stone = 0;
        for (int[] k : crown) {
            var st = h.getBlockState(new net.minecraft.core.BlockPos(k[0], k[1], k[2]));
            h.assertFalse(st.is(net.minecraft.tags.BlockTags.LEAVES), "yaprak kaldı: " + st);
            if (!st.isAir()) stone++;
        }
        h.assertTrue(stone >= 3, "taç taşa dönmedi (taş blok: " + stone + ")");
        for (int y = 2; y <= 3; y++) {
            var st = h.getBlockState(new net.minecraft.core.BlockPos(5, y, 2));
            h.assertTrue(!st.is(net.minecraft.tags.BlockTags.LOGS) && !st.isAir(), "gövde taşlaşmadı: " + st);
        }
        h.succeed();
    }

    /** Taşlaşmış Topraklar'da doğal doğan canlı taş heykel olarak doğar. */
    @GameTest(template = "arena")
    public static void biomeSpawnsStatues(GameTestHelper h) {
        net.minecraft.core.BlockPos c = h.absolutePos(new net.minecraft.core.BlockPos(3, 2, 3));
        PetrifiedLand.corrupt(h.getLevel(), c.getX() + 0.5, c.getZ() + 0.5, 3);
        Zombie zombie = EntityType.ZOMBIE.spawn(h.getLevel(), c, net.minecraft.world.entity.MobSpawnType.NATURAL);
        h.assertTrue(zombie != null && Petrification.isPetrified(zombie), "biyomda doğan zombi taşlaşmamış");
        h.succeed();
    }

    // ---------- Yeni taş yaratıklar ----------

    /** Karartan, yanına gitmeden uzaktaki meşaleyi söndürür. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void gloomExtinguishesFromAfar(GameTestHelper h) {
        darkBox(h);
        h.setBlock(1, 2, 1, net.minecraft.world.level.block.Blocks.TORCH.defaultBlockState());
        var gloom = h.spawn(StonePlague.GLOOM_STATUE.get(), 5, 2, 5);
        net.minecraft.world.phys.Vec3 torch = net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1)));
        h.succeedWhen(() -> {
            h.assertBlockNotPresent(net.minecraft.world.level.block.Blocks.TORCH, 1, 2, 1);
            h.assertTrue(gloom.position().distanceTo(torch) > 3.0, "Karartan meşalenin yanına yürüdü");
        });
    }

    /** Taşlaşmış Golem, ulaşamadığı hedefe duvarı kırarak gider. */
    @GameTest(template = "hall", timeoutTicks = 600)
    public static void golemBreaksWall(GameTestHelper h) {
        var cobble = net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState();
        for (int z = 0; z <= 6; z++) for (int y = 2; y <= 8; y++) h.setBlock(12, y, z, cobble);
        h.spawn(StonePlague.PETRIFIED_GOLEM.get(), 3, 2, 3);
        Cow cow = h.spawnWithNoFreeWill(EntityType.COW, 24, 2, 3);
        h.succeedWhen(() -> {
            h.assertTrue(Petrification.isPetrified(cow), "Taşlaşmış Golem duvarı aşıp ineğe ulaşamadı");
            int broken = 0;
            for (int z = 0; z <= 6; z++) for (int y = 2; y <= 8; y++) {
                if (!h.getBlockState(new net.minecraft.core.BlockPos(12, y, z)).is(net.minecraft.world.level.block.Blocks.COBBLESTONE)) broken++;
            }
            h.assertTrue(broken >= 4, "duvardan yeterince blok kırılmadı: " + broken);
        });
    }

    // ---------- Taş Kalbi ----------

    /** Kalp kırılınca çevresindeki taş canlılar paramparça olur. (Ayrı batch: komşu testlerin canlılarını öldürmesin.) */
    @GameTest(template = "arena", batch = "heart_shatter")
    public static void heartShatters(GameTestHelper h) {
        h.setBlock(3, 2, 3, StonePlague.STONE_HEART.get().defaultBlockState());
        Zombie zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        Petrification.petrify(zombie);
        h.runAfterDelay(2, () -> {
            h.getLevel().destroyBlock(h.absolutePos(new net.minecraft.core.BlockPos(3, 2, 3)), false);
            h.runAfterDelay(2, () -> {
                h.assertFalse(zombie.isAlive(), "kalp kırıldı ama taş canlı hayatta");
                h.succeed();
            });
        });
    }

    /** Monolit, biyom değiştirici ile overworld biyomlarının yeraltı yapılarına eklenmiş olmalı. */
    @GameTest(template = "arena")
    public static void heartInWorldgen(GameTestHelper h) {
        var reg = h.getLevel().registryAccess();
        var placedKey = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.PLACED_FEATURE,
                StonePlague.id("stone_heart"));
        var placed = reg.registryOrThrow(net.minecraft.core.registries.Registries.PLACED_FEATURE).getHolderOrThrow(placedKey);
        for (var biomeKey : java.util.List.of(net.minecraft.world.level.biome.Biomes.PLAINS, net.minecraft.world.level.biome.Biomes.DARK_FOREST,
                net.minecraft.world.level.biome.Biomes.DESERT)) {
            var biome = reg.registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getOrThrow(biomeKey);
            var steps = biome.getGenerationSettings().features();
            int idx = net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_STRUCTURES.ordinal();
            h.assertTrue(steps.size() > idx && steps.get(idx).contains(placed), biomeKey.location() + " biyomunda Taş Kalbi yok");
        }
        h.succeed();
    }

    /** Dolu kaya içinde monolit odası oluşur, kalp ortada açıkta durur. */
    @GameTest(template = "arena", batch = "heart_gen", timeoutTicks = 100)
    public static void heartMonolithGenerates(GameTestHelper h) {
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        net.minecraft.core.BlockPos origin = h.absolutePos(new net.minecraft.core.BlockPos(3, 30, 3));
        var level = h.getLevel();
        for (var p : net.minecraft.core.BlockPos.betweenClosed(origin.offset(-9, -8, -9), origin.offset(9, 8, 9))) {
            level.setBlock(p, stone, 2);
        }
        boolean ok = com.stoneplague.worldgen.StoneHeartFeature.generate(level, origin, level.random);
        h.assertTrue(ok, "monolit oluşturulamadı");
        net.minecraft.core.BlockPos heart = null;
        for (var p : net.minecraft.core.BlockPos.betweenClosed(origin.offset(-1, -8, -1), origin.offset(1, 8, 1))) {
            if (level.getBlockState(p).is(StonePlague.STONE_HEART.get())) heart = p.immutable();
        }
        h.assertTrue(heart != null, "kalp bloğu yok");
        h.assertTrue(level.getBlockEntity(heart) instanceof com.stoneplague.block.StoneHeartBlockEntity, "kalp blok varlığı yok");
        // Kalbin dört yanı açık olmalı.
        for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            h.assertTrue(level.getBlockState(heart.relative(d)).isAir() || !level.getBlockState(heart.relative(d)).isSolid(),
                    "kalbin " + d + " yanı kapalı");
        }
        h.assertTrue(level.getBlockState(origin.offset(5, 0, 0)).isAir(), "oda oyulmamış");
        h.succeed();
    }

    private static ServerPlayer placePlayer(GameTestHelper h, ServerPlayer player, int x, int z) {
        Vec3 pos = h.absoluteVec(new Vec3(x + 0.5, 2, z + 0.5));
        player.teleportTo(h.getLevel(), pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    private static ServerPlayer makeSurvivalPlayer(GameTestHelper h) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "stone-victim"), false);
        ServerPlayer player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isCreative() { return false; }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        h.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }

    /**
     * Sadece STONEPLAGUE_SHOWCASE ortam değişkeni varken: dünya spawn'ının önüne bir sıra taş canlı dizer
     * (ekran görüntüsü almak için). Normal test çalıştırmalarında hiçbir şey yapmaz.
     */
    @GameTest(template = "arena", batch = "zz_showcase")
    public static void showcase(GameTestHelper h) {
        if (System.getenv("STONEPLAGUE_SHOWCASE") == null) {
            h.succeed();
            return;
        }
        net.minecraft.server.level.ServerLevel level = h.getLevel();
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_SPAWN_RADIUS).set(0, level.getServer());
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        level.setDayTime("night".equals(System.getenv("STONEPLAGUE_SHOWCASE")) ? 18000 : 6000);
        net.minecraft.core.BlockPos spawn = level.getSharedSpawnPos();
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, spawn.getX(), spawn.getZ());
        boolean heartMode = "heart".equals(System.getenv("STONEPLAGUE_SHOWCASE"));
        EntityType<?>[] types = heartMode
                ? new EntityType<?>[]{StonePlague.GLOOM_STATUE.get(), EntityType.ZOMBIE, StonePlague.PETRIFIED_GOLEM.get(), EntityType.COW, StonePlague.GLOOM_STATUE.get()}
                : new EntityType<?>[]{StonePlague.GLOOM_STATUE.get(), EntityType.ZOMBIE, EntityType.COW, EntityType.VILLAGER,
                StonePlague.PETRIFIED_GOLEM.get(), StonePlague.STONE_STATUE.get(), EntityType.SPIDER, EntityType.SHEEP, StonePlague.GLOOM_STATUE.get()};
        for (int i = 0; i < types.length; i++) {
            net.minecraft.world.entity.Entity e = types[i].create(level);
            if (!(e instanceof net.minecraft.world.entity.Mob mob)) continue;
            double x = spawn.getX() + 0.5 + (i - types.length / 2) * (heartMode ? 3.0 : 1.6);
            double z = spawn.getZ() + 0.5 + 5 + Math.abs(i - types.length / 2) * 0.4;
            if (heartMode) { // pencerenin önünü kapatmasınlar: iki yana diz
                x = spawn.getX() + 0.5 + (i < types.length / 2 ? -1 : 1) * (6 + (i % 3) * 3.2);
                z = spawn.getZ() + 0.5 + 4 + i;
            }
            mob.moveTo(x, y, z, 180, 0);
            mob.setYHeadRot(180);
            mob.yBodyRot = 180;
            level.addFreshEntity(mob);
            Petrification.petrify(mob);
        }
        if (heartMode) {
            var rock = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
            // Oda tabanı göz hizasının biraz altında olsun.
            net.minecraft.core.BlockPos c = new net.minecraft.core.BlockPos(spawn.getX(), y + 4, spawn.getZ() + 17);
            for (var p : net.minecraft.core.BlockPos.betweenClosed(c.offset(-10, -5, -10), c.offset(10, 9, 10))) level.setBlock(p, rock, 2);
            com.stoneplague.worldgen.StoneHeartFeature.generate(level, c, net.minecraft.util.RandomSource.create(7));
            // Oyuncuya bakan tarafta göz hizasında geniş bir giriş aç.
            for (var p : net.minecraft.core.BlockPos.betweenClosed(new net.minecraft.core.BlockPos(c.getX() - 3, y, c.getZ() - 10),
                    new net.minecraft.core.BlockPos(c.getX() + 3, y + 5, c.getZ() - 5))) {
                level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            h.succeed();
            return;
        }
        // Biyom vitrini: ağaçlar, çiçekler, çimen; sonra önündeki alanı taşlaştır (kenarı oyuncunun önünde kalsın).
        net.minecraft.util.RandomSource rnd = net.minecraft.util.RandomSource.create(42);
        var features = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.CONFIGURED_FEATURE);
        var oak = features.getHolderOrThrow(net.minecraft.data.worldgen.features.TreeFeatures.OAK);
        var birch = features.getHolderOrThrow(net.minecraft.data.worldgen.features.TreeFeatures.BIRCH);
        for (int i = 0; i < 70; i++) {
            int tx = spawn.getX() + rnd.nextInt(61) - 30, tz = spawn.getZ() + 6 + rnd.nextInt(50);
            if (Math.abs(tx - spawn.getX()) < 7 && tz < spawn.getZ() + 12) continue; // heykellerin önünü kapatma
            var tp = new net.minecraft.core.BlockPos(tx, y, tz);
            (rnd.nextInt(4) == 0 ? birch : oak).value().place(level, level.getChunkSource().getGenerator(), rnd, tp);
        }
        var flowers = new net.minecraft.world.level.block.Block[]{net.minecraft.world.level.block.Blocks.SHORT_GRASS,
                net.minecraft.world.level.block.Blocks.SHORT_GRASS, net.minecraft.world.level.block.Blocks.SHORT_GRASS,
                net.minecraft.world.level.block.Blocks.POPPY, net.minecraft.world.level.block.Blocks.DANDELION,
                net.minecraft.world.level.block.Blocks.CORNFLOWER};
        for (int dx = -40; dx <= 40; dx++) for (int dz = -4; dz <= 60; dz++) {
            var fp = new net.minecraft.core.BlockPos(spawn.getX() + dx, y, spawn.getZ() + dz);
            if (rnd.nextFloat() < 0.18F && level.getBlockState(fp).isAir()
                    && level.getBlockState(fp.below()).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) {
                level.setBlock(fp, flowers[rnd.nextInt(flowers.length)].defaultBlockState(), 2);
            }
        }
        PetrifiedLand.corrupt(level, spawn.getX() + 0.5, spawn.getZ() + 30.5, 25);
        PetrifiedLand.flush(level);
        h.succeed();
    }
}
