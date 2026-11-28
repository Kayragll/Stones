package com.stoneplague;

import com.mojang.serialization.Codec;
import com.stoneplague.entity.StoneStatue;
import com.stoneplague.network.PetrifiedSyncPayload;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@Mod(StonePlague.MODID)
public class StonePlague {
    public static final String MODID = "stoneplague";

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    // ---- Registries ----
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    private static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<net.minecraft.world.level.levelgen.feature.Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, MODID);

    /** Taş Kalbi: yeraltı monolitinin kalbi, salgının kaynağı. */
    public static final net.neoforged.neoforge.registries.DeferredBlock<com.stoneplague.block.StoneHeartBlock> STONE_HEART =
            BLOCKS.register("stone_heart", () -> new com.stoneplague.block.StoneHeartBlock(
                    net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                            .mapColor(net.minecraft.world.level.material.MapColor.DEEPSLATE)
                            .strength(30.0F, 1200.0F).requiresCorrectToolForDrops()
                            .sound(net.minecraft.world.level.block.SoundType.DEEPSLATE)
                            .lightLevel(s -> 6)
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> STONE_HEART_ITEM = ITEMS.registerSimpleBlockItem(STONE_HEART);
    public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>,
            net.minecraft.world.level.block.entity.BlockEntityType<com.stoneplague.block.StoneHeartBlockEntity>> STONE_HEART_BE =
            BLOCK_ENTITIES.register("stone_heart", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(com.stoneplague.block.StoneHeartBlockEntity::new, STONE_HEART.get()).build(null));
    public static final DeferredHolder<net.minecraft.world.level.levelgen.feature.Feature<?>, com.stoneplague.worldgen.StoneHeartFeature> STONE_HEART_FEATURE =
            FEATURES.register("stone_heart", () -> new com.stoneplague.worldgen.StoneHeartFeature(
                    net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration.CODEC));

    /** Bakılmadığında hareket eden taş canlının sürtünme sesi. */
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_GRIND =
            SOUNDS.register("stone_grind", () -> SoundEvent.createVariableRangeEvent(id("stone_grind")));
    /** Taş canlı yaklaşınca sadece oyuncunun duyduğu kalp atışı. */
    public static final DeferredHolder<SoundEvent, SoundEvent> HEARTBEAT =
            SOUNDS.register("heartbeat", () -> SoundEvent.createVariableRangeEvent(id("heartbeat")));
    /** Taş Kalbi'nin derin nabzı. */
    public static final DeferredHolder<SoundEvent, SoundEvent> HEART_PULSE =
            SOUNDS.register("heart_pulse", () -> SoundEvent.createVariableRangeEvent(id("heart_pulse")));
    /** Karartan bir ışığı söndürmeden önce titreme sesi. */
    public static final DeferredHolder<SoundEvent, SoundEvent> TORCH_FLICKER =
            SOUNDS.register("torch_flicker", () -> SoundEvent.createVariableRangeEvent(id("torch_flicker")));
    /** Bir canlı taşa dönüşürken çatlama sesi. */
    public static final DeferredHolder<SoundEvent, SoundEvent> PETRIFY =
            SOUNDS.register("petrify", () -> SoundEvent.createVariableRangeEvent(id("petrify")));

    /** Kalıcı: bu canlı taşlaştı mı? (NBT'ye kaydedilir) */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> PETRIFIED =
            ATTACHMENTS.register("petrified", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());

    /** Geçici: av hedefi, donma durumu vb. (kaydedilmez) */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<StoneBrain.State>> BRAIN_STATE =
            ATTACHMENTS.register("brain_state", () -> AttachmentType.builder(StoneBrain.State::new).build());

    public static final DeferredHolder<EntityType<?>, EntityType<StoneStatue>> STONE_STATUE =
            ENTITIES.register("stone_statue", () -> EntityType.Builder.of(StoneStatue::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10)
                    .build(MODID + ":stone_statue"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.stoneplague.entity.GloomStatue>> GLOOM_STATUE =
            ENTITIES.register("gloom_statue", () -> EntityType.Builder.of(com.stoneplague.entity.GloomStatue::new, MobCategory.MISC)
                    .sized(0.6F, 2.9F).eyeHeight(2.55F).clientTrackingRange(10)
                    .build(MODID + ":gloom_statue"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.stoneplague.entity.PetrifiedGolem>> PETRIFIED_GOLEM =
            ENTITIES.register("petrified_golem", () -> EntityType.Builder.of(com.stoneplague.entity.PetrifiedGolem::new, MobCategory.MISC)
                    .sized(1.4F, 2.7F).eyeHeight(2.3F).clientTrackingRange(12)
                    .build(MODID + ":petrified_golem"));

    public static final DeferredItem<Item> GLOOM_STATUE_SPAWN_EGG = ITEMS.register("gloom_statue_spawn_egg",
            () -> new DeferredSpawnEggItem(GLOOM_STATUE, 0x3A3A3E, 0x6E6A58, new Item.Properties()));
    public static final DeferredItem<Item> PETRIFIED_GOLEM_SPAWN_EGG = ITEMS.register("petrified_golem_spawn_egg",
            () -> new DeferredSpawnEggItem(PETRIFIED_GOLEM, 0x8A8A8A, 0x3E3E3E, new Item.Properties()));

    public static final DeferredItem<Item> STONE_STATUE_SPAWN_EGG = ITEMS.register("stone_statue_spawn_egg",
            () -> new DeferredSpawnEggItem(STONE_STATUE, 0x7F7F7F, 0x4A4A4A, new Item.Properties()));

    public static final ResourceKey<DamageType> PETRIFICATION =
            ResourceKey.create(Registries.DAMAGE_TYPE, id("petrification"));

    /** Bu etiketteki canlılar asla taşlaşmaz (ejderha, wither...). */
    public static final TagKey<EntityType<?>> PETRIFICATION_IMMUNE =
            TagKey.create(Registries.ENTITY_TYPE, id("petrification_immune"));

    public StonePlague(IEventBus modBus, ModContainer container) {
        ATTACHMENTS.register(modBus);
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        SOUNDS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        FEATURES.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, com.stoneplague.client.ClientConfig.SPEC);

        modBus.addListener(this::registerAttributes);
        modBus.addListener(this::registerPayloads);
        modBus.addListener(this::creativeTabs);
        modBus.addListener(this::spawnPlacements);
    }

    private void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(STONE_STATUE.get(), StoneStatue.createAttributes().build());
        event.put(GLOOM_STATUE.get(), com.stoneplague.entity.GloomStatue.createGloomAttributes().build());
        event.put(PETRIFIED_GOLEM.get(), com.stoneplague.entity.PetrifiedGolem.createGolemAttributes().build());
    }

    private void spawnPlacements(net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent event) {
        // Taş heykel Taşlaşmış Topraklar'da her ışıkta, zeminde doğabilir.
        for (var type : java.util.List.of(STONE_STATUE.get(), GLOOM_STATUE.get(), PETRIFIED_GOLEM.get())) {
            event.register(type, net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    net.minecraft.world.entity.Mob::checkMobSpawnRules,
                    net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2");
        registrar.playToClient(PetrifiedSyncPayload.TYPE, PetrifiedSyncPayload.STREAM_CODEC, PetrifiedSyncPayload::handle);

    }

    private void creativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(STONE_STATUE_SPAWN_EGG);
            event.accept(GLOOM_STATUE_SPAWN_EGG);
            event.accept(PETRIFIED_GOLEM_SPAWN_EGG);
        }
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(STONE_HEART_ITEM);
        }
    }
}
