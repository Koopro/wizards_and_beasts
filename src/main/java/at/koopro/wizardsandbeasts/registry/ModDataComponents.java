package at.koopro.wizardsandbeasts.registry;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.item.wand.WandItem;
import at.koopro.wizardsandbeasts.ministry.licence.LicenseData;
import at.koopro.wizardsandbeasts.artefact.sneakoscope.SneakoscopeFocus;
import at.koopro.wizardsandbeasts.wand.stat.WandCore;
import at.koopro.wizardsandbeasts.wand.WandComponents;
import net.minecraft.core.BlockPos;
import at.koopro.wizardsandbeasts.wand.stat.WandFlexibility;
import at.koopro.wizardsandbeasts.wand.stat.WandLength;
import at.koopro.wizardsandbeasts.item.wand.ExpelliarmusDropTag;
import at.koopro.wizardsandbeasts.wand.stat.WandWood;
import at.koopro.wizardsandbeasts.trunk.TrunkAccessMode;
import at.koopro.wizardsandbeasts.trunk.PocketArchetype;
import at.koopro.wizardsandbeasts.wand.cast.WandAllegiance;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import net.minecraft.nbt.CompoundTag;
import org.jspecify.annotations.Nullable;
import java.util.Optional;
import java.util.UUID;

public class ModDataComponents {

    private static final Identifier ELDER_WOOD_KEY =
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "elder");
    private static final Identifier THESTRAL_TAIL_HAIR_KEY =
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "thestral_tail_hair");

    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, WizardsAndBeastsMod.MODID);

    /** A recovered artefact's site, curse, depth and worth (treasure/). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<at.koopro.wizardsandbeasts.treasure.TreasureArtefact>> TREASURE_ARTEFACT =
            DATA_COMPONENTS.register("treasure_artefact", () ->
                    DataComponentType.<at.koopro.wizardsandbeasts.treasure.TreasureArtefact>builder()
                            .persistent(at.koopro.wizardsandbeasts.treasure.TreasureArtefact.CODEC)
                            .networkSynchronized(at.koopro.wizardsandbeasts.treasure.TreasureArtefact.STREAM_CODEC)
                            .build());

    /** Pages of a written book in invisible ink, until Aparecium brings them out (world/story/). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.List<net.minecraft.network.chat.Component>>> HIDDEN_INK =
            DATA_COMPONENTS.register("hidden_ink", () ->
                    DataComponentType.<java.util.List<net.minecraft.network.chat.Component>>builder()
                            .persistent(net.minecraft.network.chat.ComponentSerialization.CODEC.listOf(1, 16))
                            .networkSynchronized(net.minecraft.network.chat.ComponentSerialization.STREAM_CODEC
                                    .apply(net.minecraft.network.codec.ByteBufCodecs.list(16)))
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WandWood>> WAND_WOOD =
            DATA_COMPONENTS.register("wand_wood_legacy", () ->
                    DataComponentType.<WandWood>builder()
                            .persistent(WandWood.CODEC)
                            .networkSynchronized(WandWood.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WandCore>> WAND_CORE =
            DATA_COMPONENTS.register("wand_core_legacy", () ->
                    DataComponentType.<WandCore>builder()
                            .persistent(WandCore.CODEC)
                            .networkSynchronized(WandCore.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WandLength>> WAND_LENGTH =
            DATA_COMPONENTS.register("wand_length_legacy", () ->
                    DataComponentType.<WandLength>builder()
                            .persistent(WandLength.CODEC)
                            .networkSynchronized(WandLength.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WandFlexibility>> WAND_FLEXIBILITY =
            DATA_COMPONENTS.register("wand_flexibility_legacy", () ->
                    DataComponentType.<WandFlexibility>builder()
                            .persistent(WandFlexibility.CODEC)
                            .networkSynchronized(WandFlexibility.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WandAllegiance>> WAND_ALLEGIANCE =
            DATA_COMPONENTS.register("wand_allegiance_legacy", () ->
                    DataComponentType.<WandAllegiance>builder()
                            .persistent(WandAllegiance.CODEC)
                            .networkSynchronized(WandAllegiance.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> CREATION_TICK =
            DATA_COMPONENTS.register("creation_tick", () ->
                    DataComponentType.<Long>builder()
                            .persistent(com.mojang.serialization.Codec.LONG)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG)
                            .build());

    /** A sealed Howler's message, written by its sender. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> HOWLER_MESSAGE =
            DATA_COMPONENTS.register("howler_message", () ->
                    DataComponentType.<String>builder()
                            .persistent(com.mojang.serialization.Codec.STRING)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8)
                            .build());

    /** Who sealed a Howler: name for the shout, so the whole room knows whose mother it is. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> HOWLER_AUTHOR =
            DATA_COMPONENTS.register("howler_author", () ->
                    DataComponentType.<String>builder()
                            .persistent(com.mojang.serialization.Codec.STRING)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8)
                            .build());

    /** Game time a sealed Howler first sat in someone else's pocket; it opens itself a minute later. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> HOWLER_ARMED_AT =
            DATA_COMPONENTS.register("howler_armed_at", () ->
                    DataComponentType.<Long>builder()
                            .persistent(com.mojang.serialization.Codec.LONG)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG)
                            .build());

    /** What a Remembrall's holder has forgotten (a {@code Remembrall.Forgotten} name); absent when nothing. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> REMEMBRALL_FORGOTTEN =
            DATA_COMPONENTS.register("remembrall_forgotten", () ->
                    DataComponentType.<String>builder()
                            .persistent(com.mojang.serialization.Codec.STRING)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8)
                            .build());

    /** A wand's last few spells, newest first: what Prior Incantato reads back (Goblet of Fire ch. 9). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.List<String>>> WAND_ECHO =
            DATA_COMPONENTS.register("wand_echo", () ->
                    DataComponentType.<java.util.List<String>>builder()
                            .persistent(com.mojang.serialization.Codec.STRING.listOf())
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8
                                    .apply(net.minecraft.network.codec.ByteBufCodecs.list()))
                            .build());

    /** Famous wizard card variant id (e.g. "dumbledore"). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> WIZARD_CARD_ID =
            DATA_COMPONENTS.register("wizard_card_id", () ->
                    DataComponentType.<String>builder()
                            .persistent(com.mojang.serialization.Codec.STRING)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8)
                            .build());

    /** Number of lights currently stored in a Deluminator. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STORED_LIGHTS =
            DATA_COMPONENTS.register("stored_lights", () ->
                    DataComponentType.<Integer>builder()
                            .persistent(com.mojang.serialization.Codec.INT)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT)
                            .build());

    /** Portkey destination (world-local). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> PORTKEY_TARGET =
            DATA_COMPONENTS.register("portkey_target", () ->
                    DataComponentType.<BlockPos>builder()
                            .persistent(BlockPos.CODEC)
                            .networkSynchronized(BlockPos.STREAM_CODEC)
                            .build());

    /** The world a Portkey's destination is in; a Portkey only travels within it. Absent on older stacks. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> PORTKEY_DIMENSION =
            DATA_COMPONENTS.register("portkey_dimension", () ->
                    DataComponentType.<Identifier>builder()
                            .persistent(Identifier.CODEC)
                            .networkSynchronized(Identifier.STREAM_CODEC)
                            .build());

    /**
     * Fully-qualified id of the {@link at.koopro.wizardsandbeasts.brew.Brew} contained in
     * a brew bottle. Resolved at consumption time via
     * {@link at.koopro.wizardsandbeasts.brew.Brews#byId(String)}.
     */
    /**
     * Whose hair went into this bottle: {@code "<uuid> <name>"}.
     *
     * <p>A single string rather than a pair of components, because the two halves are meaningless
     * apart — a sample with a UUID and no name cannot be rendered, and one with a name and no UUID
     * cannot be looked up. Keeping them in one component makes a half-set sample unrepresentable.
     *
     * <p>Set by {@code /wandb brew polyjuice sample} until the cauldron accepts a hair item. Read by
     * {@code BrewEffect.PolyjuiceDisguise} at the moment the bottle is drunk.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> POLYJUICE_TARGET =
            DATA_COMPONENTS.register("polyjuice_target", () ->
                    DataComponentType.<String>builder()
                            .persistent(com.mojang.serialization.Codec.STRING)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8)
                            .build());

    /**
     * The spell written on a spell source — a book, a page, a set of notes. Absent means blank.
     *
     * <p>Network-synchronised because the client draws the source's name and tooltip from it: a book
     * that says "Standard Book of Spells" in hand and only reveals which spell it holds once the
     * server answers would make choosing which one to read a guess. See
     * {@code at.koopro.wizardsandbeasts.spell.learning.SpellSource}.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SPELL_SOURCE =
            DATA_COMPONENTS.register("spell_source", () ->
                    DataComponentType.<String>builder()
                            .persistent(com.mojang.serialization.Codec.STRING)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8)
                            .build());

    /**
     * Which textbook a {@code standard_book_of_spells} stack is: an id in {@code spell_books/}. A book of several
     * spells (chapters), read whole and never spent; {@link #SPELL_SOURCE} stays the one-spell page form.
     * Synchronised so the client can name the book (title and author are lang keys built from the id).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SPELL_BOOK =
            DATA_COMPONENTS.register("spell_book", () ->
                    DataComponentType.<String>builder()
                            .persistent(com.mojang.serialization.Codec.STRING)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> BREW_ID =
            DATA_COMPONENTS.register("brew_id", () ->
                    DataComponentType.<String>builder()
                            .persistent(com.mojang.serialization.Codec.STRING)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8)
                            .build());

    /**
     * Game time at which a broom's polish wears off, absent when it is not polished.
     *
     * <p>An absolute tick rather than a countdown, so a broom in a chest stays honest without being
     * ticked. {@code BroomPolishItem.inventoryTick} strips it once it has passed, which is what lets
     * the tooltip and the entity both read "present" as "polished" without needing the clock.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> POLISHED_UNTIL_TICK =
            DATA_COMPONENTS.register("polished_until_tick", () ->
                    DataComponentType.<Long>builder()
                            .persistent(com.mojang.serialization.Codec.LONG)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> BROOM_DEFINITION =
            DATA_COMPONENTS.register("broom_definition", () ->
                    DataComponentType.<Identifier>builder()
                            .persistent(Identifier.CODEC)
                            .networkSynchronized(ByteBufCodecs.STRING_UTF8.map(
                                    Identifier::parse,
                                    Identifier::toString))
                            .build());

    /** The fittings on a broom ({@code broom.fitting}); absent for none. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<at.koopro.wizardsandbeasts.broom.fitting.BroomFittings>> BROOM_FITTINGS =
            DATA_COMPONENTS.register("broom_fittings", () ->
                    DataComponentType.<at.koopro.wizardsandbeasts.broom.fitting.BroomFittings>builder()
                            .persistent(at.koopro.wizardsandbeasts.broom.fitting.BroomFittings.CODEC)
                            .networkSynchronized(at.koopro.wizardsandbeasts.broom.fitting.BroomFittings.STREAM_CODEC)
                            .build());

    /** A courier parcel's addressing and deadline ({@code travel.courier.CourierParcel}). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<at.koopro.wizardsandbeasts.travel.courier.CourierParcel>> COURIER_PARCEL =
            DATA_COMPONENTS.register("courier_parcel", () ->
                    DataComponentType.<at.koopro.wizardsandbeasts.travel.courier.CourierParcel>builder()
                            .persistent(at.koopro.wizardsandbeasts.travel.courier.CourierParcel.CODEC)
                            .networkSynchronized(at.koopro.wizardsandbeasts.travel.courier.CourierParcel.STREAM_CODEC)
                            .build());

    /** RGB a broom's slipstream is dyed; absent for the broom's own trail. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> BROOM_TRAIL_DYE =
            DATA_COMPONENTS.register("broom_trail_dye", () ->
                    DataComponentType.<Integer>builder()
                            .persistent(com.mojang.serialization.Codec.INT)
                            .networkSynchronized(ByteBufCodecs.INT)
                            .build());

    /** The room a packed tent belongs to. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> TENT_ID =
            DATA_COMPONENTS.register("tent_id", () ->
                    DataComponentType.<UUID>builder()
                            .persistent(net.minecraft.core.UUIDUtil.CODEC)
                            .networkSynchronized(net.minecraft.core.UUIDUtil.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> POCKET_CASE_ID =
            DATA_COMPONENTS.register("pocket_case_id", () ->
                    DataComponentType.<UUID>builder()
                            .persistent(net.minecraft.core.UUIDUtil.CODEC)
                            .networkSynchronized(net.minecraft.core.UUIDUtil.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> POCKET_ID =
            DATA_COMPONENTS.register("pocket_id", () ->
                    DataComponentType.<UUID>builder()
                            .persistent(net.minecraft.core.UUIDUtil.CODEC)
                            .networkSynchronized(net.minecraft.core.UUIDUtil.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PocketArchetype>> POCKET_ARCHETYPE =
            DATA_COMPONENTS.register("pocket_archetype", () ->
                    DataComponentType.<PocketArchetype>builder()
                            .persistent(PocketArchetype.CODEC)
                            .networkSynchronized(ByteBufCodecs.STRING_UTF8.map(
                                    value -> PocketArchetype.valueOf(value.toUpperCase(java.util.Locale.ROOT)),
                                    PocketArchetype::getSerializedName))
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<TrunkAccessMode>> POCKET_ACCESS_MODE =
            DATA_COMPONENTS.register("pocket_access_mode", () ->
                    DataComponentType.<TrunkAccessMode>builder()
                            .persistent(TrunkAccessMode.CODEC)
                            .networkSynchronized(ByteBufCodecs.STRING_UTF8.map(
                                    value -> TrunkAccessMode.valueOf(value.toUpperCase(java.util.Locale.ROOT)),
                                    TrunkAccessMode::getSerializedName))
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> POCKET_TEMPLATE_ID =
            DATA_COMPONENTS.register("pocket_template_id", () ->
                    DataComponentType.<String>builder()
                            .persistent(com.mojang.serialization.Codec.STRING)
                            .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                            .build());

    /**
     * Lore: the Elder Wand (and similar artifacts) cannot be mended by Reparo.
     * Set on stacks that represent such wands; absent means false.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> WAND_ELDER_WAND =
            DATA_COMPONENTS.register("wand_elder_wand", () ->
                    DataComponentType.<Boolean>builder()
                            .persistent(com.mojang.serialization.Codec.BOOL)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.BOOL)
                            .build());

    /** Stable id for a physical wand instance (disarm log / allegiance). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.UUID>> WAND_INSTANCE_ID =
            DATA_COMPONENTS.register("wand_instance_id", () ->
                    DataComponentType.<java.util.UUID>builder()
                            .persistent(net.minecraft.core.UUIDUtil.CODEC)
                            .networkSynchronized(net.minecraft.core.UUIDUtil.STREAM_CODEC)
                            .build());

    /** True when the trunk is in Muggle-Worthy mode — displays as a mundane suitcase, blocks non-owner entry. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> POCKET_MUGGLE_WORTHY =
            DATA_COMPONENTS.register("pocket_muggle_worthy", () ->
                    DataComponentType.<Boolean>builder()
                            .persistent(com.mojang.serialization.Codec.BOOL)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.BOOL)
                            .build());

    /** True when the case has been locked from outside — players inside cannot exit via hatch or door. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> POCKET_LOCKED_EXTERNALLY =
            DATA_COMPONENTS.register("pocket_locked_externally", () ->
                    DataComponentType.<Boolean>builder()
                            .persistent(com.mojang.serialization.Codec.BOOL)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.BOOL)
                            .build());

    /** True when all latches are secured. Set false on drop; set true on normal exit or external lock. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> POCKET_LATCH_SECURED =
            DATA_COMPONENTS.register("pocket_latch_secured", () ->
                    DataComponentType.<Boolean>builder()
                            .persistent(com.mojang.serialization.Codec.BOOL)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.BOOL)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ExpelliarmusDropTag>> EXPELLIARMUS_DROP =
            DATA_COMPONENTS.register("expelliarmus_drop", () ->
                    DataComponentType.<ExpelliarmusDropTag>builder()
                            .persistent(ExpelliarmusDropTag.CODEC)
                            .networkSynchronized(ExpelliarmusDropTag.STREAM_CODEC)
                            .build());

    // ── Deathly Hallows ──────────────────────────────────────────

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> RESURRECTION_STONE_USES =
            DATA_COMPONENTS.register("resurrection_stone_uses", () ->
                    DataComponentType.<Integer>builder()
                            .persistent(com.mojang.serialization.Codec.INT)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT)
                            .build());

    // ── Horcrux Vessels (shared) ─────────────────────────────────

    /** The brewing recipes written on a loose recipe page (full recipe ids). Textbooks read theirs from data. */
    /** How well a bottle was brewed, a percentage of every duration it gives (brew/BrewQuality). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> BREW_QUALITY =
            DATA_COMPONENTS.register("brew_quality", () ->
                    DataComponentType.<Integer>builder()
                            .persistent(com.mojang.serialization.Codec.INT)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT)
                            .build());

    /**
     * How a potion ingredient was prepared (brewing remake P2): chopped, powdered, moon-picked … Absent means raw.
     * The item model swaps its icon on this (items/&lt;ingredient&gt;.json selects on it).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<at.koopro.wizardsandbeasts.brew.process.PrepForm>> PREP_FORM =
            DATA_COMPONENTS.register("prep_form", () ->
                    DataComponentType.<at.koopro.wizardsandbeasts.brew.process.PrepForm>builder()
                            .persistent(at.koopro.wizardsandbeasts.brew.process.PrepForm.CODEC)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT.map(
                                    i -> at.koopro.wizardsandbeasts.brew.process.PrepForm.values()[i], Enum::ordinal))
                            .build());

    /** Which animal a pet carrier holds ({@link at.koopro.wizardsandbeasts.item.pet.PetCarrierItem}). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<at.koopro.wizardsandbeasts.item.pet.PetChoice>> PET =
            DATA_COMPONENTS.register("pet", () ->
                    DataComponentType.<at.koopro.wizardsandbeasts.item.pet.PetChoice>builder()
                            .persistent(at.koopro.wizardsandbeasts.item.pet.PetChoice.CODEC)
                            .networkSynchronized(at.koopro.wizardsandbeasts.item.pet.PetChoice.STREAM_CODEC)
                            .build());

    /** How well it was prepared, 0-100 in steps of ten so prepared stacks still stack (brew/prep/PrepBeat). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PREP_QUALITY =
            DATA_COMPONENTS.register("prep_quality", () ->
                    DataComponentType.<Integer>builder()
                            .persistent(com.mojang.serialization.Codec.intRange(0, 100))
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.List<String>>> BREW_RECIPES =
            DATA_COMPONENTS.register("brew_recipes", () ->
                    DataComponentType.<java.util.List<String>>builder()
                            .persistent(com.mojang.serialization.Codec.STRING.listOf())
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8
                                    .apply(net.minecraft.network.codec.ByteBufCodecs.list(16)))
                            .build());

    /** Which Sword of Gryffindor this is: the id the world's {@code GryffindorSword} record holds for the one sword. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.UUID>> GRYFFINDOR_SWORD_ID =
            DATA_COMPONENTS.register("gryffindor_sword_id", () ->
                    DataComponentType.<java.util.UUID>builder()
                            .persistent(net.minecraft.core.UUIDUtil.CODEC)
                            .networkSynchronized(net.minecraft.core.UUIDUtil.STREAM_CODEC)
                            .build());

    /** The Sword of Gryffindor has taken in basilisk venom (by killing a basilisk) and can end a Horcrux. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> VENOM_IMBUED =
            DATA_COMPONENTS.register("venom_imbued", () ->
                    DataComponentType.<Boolean>builder()
                            .persistent(com.mojang.serialization.Codec.BOOL)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.BOOL)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> SOUL_FRAGMENT_INTACT =
            DATA_COMPONENTS.register("soul_fragment_intact", () ->
                    DataComponentType.<Boolean>builder()
                            .persistent(com.mojang.serialization.Codec.BOOL)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.BOOL)
                            .build());

    /** What the diary remembers of whoever writes in it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<at.koopro.wizardsandbeasts.artefact.diary.DiaryMemory>> DIARY_MEMORY =
            DATA_COMPONENTS.register("diary_memory", () ->
                    DataComponentType.<at.koopro.wizardsandbeasts.artefact.diary.DiaryMemory>builder()
                            .persistent(at.koopro.wizardsandbeasts.artefact.diary.DiaryMemory.CODEC)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Optional<UUID>>> DIARY_POSSESSING =
            DATA_COMPONENTS.register("diary_possessing", () ->
                    DataComponentType.<Optional<UUID>>builder()
                            .persistent(net.minecraft.core.UUIDUtil.CODEC.optionalFieldOf("value").codec())
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> RING_STONE_PRESENT =
            DATA_COMPONENTS.register("ring_stone_present", () ->
                    DataComponentType.<Boolean>builder()
                            .persistent(com.mojang.serialization.Codec.BOOL)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.BOOL)
                            .build());

    // ── Unique Artefacts ─────────────────────────────────────────

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> PHILOSOPHERS_STONE_DESTROYED =
            DATA_COMPONENTS.register("philosophers_stone_destroyed", () ->
                    DataComponentType.<Boolean>builder()
                            .persistent(com.mojang.serialization.Codec.BOOL)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.BOOL)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PENSIEVE_MEMORIES_STORED =
            DATA_COMPONENTS.register("pensieve_memories_stored", () ->
                    DataComponentType.<Integer>builder()
                            .persistent(com.mojang.serialization.Codec.INT)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT)
                            .build());

    /** The memory inside a filled memory vial. An empty vial has none. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<at.koopro.wizardsandbeasts.memory.MemoryEntry>> VIAL_MEMORY =
            DATA_COMPONENTS.register("vial_memory", () ->
                    DataComponentType.<at.koopro.wizardsandbeasts.memory.MemoryEntry>builder()
                            .persistent(at.koopro.wizardsandbeasts.memory.MemoryEntry.CODEC)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs
                                    .fromCodec(at.koopro.wizardsandbeasts.memory.MemoryEntry.CODEC))
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Optional<UUID>>> MIRROR_PAIR_ID =
            DATA_COMPONENTS.register("mirror_pair_id", () ->
                    DataComponentType.<Optional<UUID>>builder()
                            .persistent(net.minecraft.core.UUIDUtil.CODEC.optionalFieldOf("value").codec())
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Optional<String>>> MIRROR_RECIPIENT_NAME =
            DATA_COMPONENTS.register("mirror_recipient_name", () ->
                    DataComponentType.<Optional<String>>builder()
                            .persistent(com.mojang.serialization.Codec.STRING.optionalFieldOf("value").codec())
                            .build());

    // ── Containers & Dark Arts ────────────────────────────────────

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> HAND_OF_GLORY_CANDLE_LIT =
            DATA_COMPONENTS.register("hand_of_glory_candle_lit", () ->
                    DataComponentType.<Boolean>builder()
                            .persistent(com.mojang.serialization.Codec.BOOL)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.BOOL)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MOODYS_TRUNK_ACTIVE_LOCK =
            DATA_COMPONENTS.register("moodys_trunk_active_lock", () ->
                    DataComponentType.<Integer>builder()
                            .persistent(com.mojang.serialization.Codec.INT)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> MOODYS_TRUNK_BASE_ID =
            DATA_COMPONENTS.register("moodys_trunk_base_id", () ->
                    DataComponentType.<UUID>builder()
                            .persistent(net.minecraft.core.UUIDUtil.CODEC)
                            .networkSynchronized(net.minecraft.core.UUIDUtil.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> HERMIONES_BAG_INVENTORY =
            DATA_COMPONENTS.register("hermiones_bag_inventory", () ->
                    DataComponentType.<CompoundTag>builder()
                            .persistent(CompoundTag.CODEC)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> BLOOD_PACT_BROKEN =
            DATA_COMPONENTS.register("blood_pact_broken", () ->
                    DataComponentType.<Boolean>builder()
                            .persistent(com.mojang.serialization.Codec.BOOL)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.BOOL)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Optional<UUID>>> PACT_UUID =
            DATA_COMPONENTS.register("pact_uuid", () ->
                    DataComponentType.<Optional<UUID>>builder()
                            .persistent(net.minecraft.core.UUIDUtil.CODEC.optionalFieldOf("value").codec())
                            .networkSynchronized(ByteBufCodecs.optional(net.minecraft.core.UUIDUtil.STREAM_CODEC))
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Optional<UUID>>> PACT_PARTNER_UUID =
            DATA_COMPONENTS.register("pact_partner_uuid", () ->
                    DataComponentType.<Optional<UUID>>builder()
                            .persistent(net.minecraft.core.UUIDUtil.CODEC.optionalFieldOf("value").codec())
                            .networkSynchronized(ByteBufCodecs.optional(net.minecraft.core.UUIDUtil.STREAM_CODEC))
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> NEWTS_CASE_MUGGLE_WORTHY =
            DATA_COMPONENTS.register("newts_case_muggle_worthy", () ->
                    DataComponentType.<Boolean>builder()
                            .persistent(com.mojang.serialization.Codec.BOOL)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.BOOL)
                            .build());

    /**
     * Suspicious entities the Sneakoscope saw on its last sweep.
     *
     * <p>Network-synchronised on purpose and load-bearing: this single int is the whole channel the
     * Sneakoscope's client presentation runs on. The spinning model, the orbiting motes, the alarm
     * tint and the tooltip all read it off the held stack, which means the item needs no payload of
     * its own. Absent means zero — a resting Sneakoscope carries no component at all.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> LAST_THREAT_COUNT =
            DATA_COMPONENTS.register("last_threat_count", () ->
                    DataComponentType.<Integer>builder()
                            .persistent(com.mojang.serialization.Codec.INT)
                            .networkSynchronized(ByteBufCodecs.VAR_INT)
                            .build());

    /** Sneakoscope focused mode, plus the sector of the nearest suspect while it is on. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SneakoscopeFocus>> SNEAKOSCOPE_FOCUS =
            DATA_COMPONENTS.register("sneakoscope_focus", () ->
                    DataComponentType.<SneakoscopeFocus>builder()
                            .persistent(SneakoscopeFocus.CODEC)
                            .networkSynchronized(SneakoscopeFocus.STREAM_CODEC)
                            .build());

    /**
     * The Ministry licence written on a scroll.
     *
     * <p>Network-synchronised, and that is what makes the licence screen, the holographic seal and the
     * REVOKED tooltip free of any payload of their own: the scroll replicates, so the client already
     * holds the document the server stamped.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LicenseData>> LICENSE_DATA =
            DATA_COMPONENTS.register("license_data", () ->
                    DataComponentType.<LicenseData>builder()
                            .persistent(LicenseData.CODEC)
                            .networkSynchronized(LicenseData.STREAM_CODEC)
                            .build());

    /**
     * A Dragot that is not worth what it says it is.
     *
     * <p>A flag rather than a separate item, and that choice is load-bearing twice over: a devalued
     * coin must be <em>indistinguishable</em> from a good one until somebody looks at it, and a stack
     * carrying the component cannot merge with one that does not — so a bad coin in a purse of good
     * ones stays exactly one bad coin instead of quietly infecting or vanishing into the pile.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> DRAGOT_DEVALUED =
            DATA_COMPONENTS.register("dragot_devalued", () ->
                    DataComponentType.<Boolean>builder()
                            .persistent(com.mojang.serialization.Codec.BOOL)
                            .networkSynchronized(ByteBufCodecs.BOOL)
                            .build());

    /**
     * A weapon that has had pure silver drawn over it.
     *
     * <p>One boolean and no level: silvering is permanent, does not stack, and does not wear off, so
     * there is nothing to store but the fact. Network-synchronised so the client can say so on the
     * tooltip without asking.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> SILVERED =
            DATA_COMPONENTS.register("silvered", () ->
                    DataComponentType.<Boolean>builder()
                            .persistent(com.mojang.serialization.Codec.BOOL)
                            .networkSynchronized(ByteBufCodecs.BOOL)
                            .build());

    /**
     * Seconds of concealment an ordinary Invisibility Cloak has left.
     *
     * <p>Absent means a full starting charge rather than empty, so cloaks that predate the mechanic
     * and a bare {@code /give} both produce a working cloak. Never set on the Deathly Hallow — see
     * {@link at.koopro.wizardsandbeasts.creature.demiguise.CloakCharges}.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CLOAK_CHARGES =
            DATA_COMPONENTS.register("cloak_charges", () ->
                    DataComponentType.<Integer>builder()
                            .persistent(com.mojang.serialization.Codec.INT)
                            .networkSynchronized(ByteBufCodecs.VAR_INT)
                            .build());

    /**
     * Whether a hooded robe's hood is worn up.
     *
     * <p>Absent means down, so a robe from {@code /give} or from a world that predates the toggle
     * starts with the hood on the shoulders — the state the wearer can see themselves in.
     *
     * <p>Read on the client every frame by {@code DeathEaterRobeRenderer}, which is why this is
     * {@code networkSynchronized}: a component that only persisted would flip for the wearer and
     * stay wrong for everyone else.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> HOOD_UP =
            DATA_COMPONENTS.register("hood_up", () ->
                    DataComponentType.<Boolean>builder()
                            .persistent(com.mojang.serialization.Codec.BOOL)
                            .networkSynchronized(ByteBufCodecs.BOOL)
                            .build());

    /**
     * A robe's livery and rank ({@code equipment.wardrobe.Outfit}). Absent = the cut's default
     * livery at rank 0. Synced so every viewer draws the same robe; set only by
     * {@code Wardrobe#stamp} on the server.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<at.koopro.wizardsandbeasts.equipment.wardrobe.Outfit>> OUTFIT =
            DATA_COMPONENTS.register("outfit", () ->
                    DataComponentType.<at.koopro.wizardsandbeasts.equipment.wardrobe.Outfit>builder()
                            .persistent(at.koopro.wizardsandbeasts.equipment.wardrobe.Outfit.CODEC)
                            .networkSynchronized(at.koopro.wizardsandbeasts.equipment.wardrobe.Outfit.STREAM_CODEC)
                            .build());

    private ModDataComponents() {
    }

    public static boolean isElderWand(ItemStack stack) {
        return Boolean.TRUE.equals(stack.get(WAND_ELDER_WAND.get()));
    }

    /** Lore pairing: elder wood + thestral tail hair (Tales of Beedle the Bard). */
    public static boolean isElderWandWoodAndCorePair(@Nullable Identifier wood, @Nullable Identifier core) {
        return ELDER_WOOD_KEY.equals(wood) && THESTRAL_TAIL_HAIR_KEY.equals(core);
    }

    /**
     * Sets or clears {@link #WAND_ELDER_WAND} from the stack's wand wood/core components.
     * Call after any code path that assigns {@link WandComponents#WAND_WOOD} / {@link WandComponents#WAND_CORE}.
     */
    public static void refreshElderWandMarker(ItemStack stack) {
        if (!(stack.getItem() instanceof WandItem)) {
            return;
        }
        if (isElderWandWoodAndCorePair(WandComponents.getWood(stack), WandComponents.getCore(stack))) {
            stack.set(WAND_ELDER_WAND.get(), true);
        } else {
            stack.remove(WAND_ELDER_WAND.get());
        }
    }
}
