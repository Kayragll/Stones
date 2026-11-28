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

    /** Bakılmadığında hareket eden taş canlının sürtünme sesi. */
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_GRIND =
            SOUNDS.register("stone_grind", () -> SoundEvent.createVariableRangeEvent(id("stone_grind")));
    /** Taş canlı yaklaşınca sadece oyuncunun duyduğu kalp atışı. */
    public static final DeferredHolder<SoundEvent, SoundEvent> HEARTBEAT =
            SOUNDS.register("heartbeat", () -> SoundEvent.createVariableRangeEvent(id("heartbeat")));
    /** Bir canlı taşa dönüşürken çatlama sesi. */
    public static final DeferredHolder<SoundEvent, SoundEvent> PETRIFY =
            SOUNDS.register("petrify", () -> SoundEvent.createVariableRangeEvent(id("petrify")));

    /** Kalıcı: bu canlı taşlaştı mı? (NBT'ye kaydedilir) */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> PETRIFIED =
            ATTACHMENTS.register("petrified", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());

    /** Geçici: av hedefi, donma durumu vb. (kaydedilmez) */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<StoneBrain.State>> BRAIN_STATE =
            ATTACHMENTS.register("brain_state", () -> AttachmentType.builder(StoneBrain.State::new).build());

    /** Geçici: oyuncunun göz kuruluğu ve kırpma durumu. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Blink.State>> BLINK_STATE =
            ATTACHMENTS.register("blink_state", () -> AttachmentType.builder(Blink.State::new).build());

    public static final DeferredHolder<EntityType<?>, EntityType<StoneStatue>> STONE_STATUE =
            ENTITIES.register("stone_statue", () -> EntityType.Builder.of(StoneStatue::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10)
                    .build(MODID + ":stone_statue"));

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
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, com.stoneplague.client.ClientConfig.SPEC);

        modBus.addListener(this::registerAttributes);
        modBus.addListener(this::registerPayloads);
        modBus.addListener(this::creativeTabs);
    }

    private void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(STONE_STATUE.get(), StoneStatue.createAttributes().build());
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2");
        registrar.playToClient(PetrifiedSyncPayload.TYPE, PetrifiedSyncPayload.STREAM_CODEC, PetrifiedSyncPayload::handle);
        registrar.playToClient(com.stoneplague.network.BlinkSyncPayload.TYPE, com.stoneplague.network.BlinkSyncPayload.STREAM_CODEC,
                com.stoneplague.network.BlinkSyncPayload::handle);
        registrar.playToServer(com.stoneplague.network.BlinkRequestPayload.TYPE, com.stoneplague.network.BlinkRequestPayload.STREAM_CODEC,
                com.stoneplague.network.BlinkRequestPayload::handle);
    }

    private void creativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(STONE_STATUE_SPAWN_EGG);
        }
    }
}
