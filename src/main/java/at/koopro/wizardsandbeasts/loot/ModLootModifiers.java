package at.koopro.wizardsandbeasts.loot;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/**
 * Global loot modifier serializers. Modifier instances live under a namespace's {@code loot_modifiers}
 * directory — plural, as {@code LootModifierManager} hard-codes that folder name — and each one must also
 * be listed in {@code data/neoforge/loot_modifiers/global_loot_modifiers.json} or it is never loaded.
 */
public final class ModLootModifiers {

    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> GLOBAL_LOOT_MODIFIER_SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, WizardsAndBeastsMod.MODID);

    public static final Supplier<MapCodec<AddItemLootModifier>> ADD_ITEM =
            GLOBAL_LOOT_MODIFIER_SERIALIZERS.register("add_item", () -> AddItemLootModifier.CODEC);

    public static final Supplier<MapCodec<ModuleGatedLootModifier>> MODULE_GATED =
            GLOBAL_LOOT_MODIFIER_SERIALIZERS.register("module_gated", () -> ModuleGatedLootModifier.CODEC);

    public static final Supplier<MapCodec<BestiaryHarvestLootModifier>> BESTIARY_HARVEST =
            GLOBAL_LOOT_MODIFIER_SERIALIZERS.register("bestiary_harvest",
                    () -> BestiaryHarvestLootModifier.CODEC);

    public static final Supplier<MapCodec<DevaluedDragotLootModifier>> DEVALUED_DRAGOT =
            GLOBAL_LOOT_MODIFIER_SERIALIZERS.register("devalued_dragot",
                    () -> DevaluedDragotLootModifier.CODEC);

    /** Cursed artefacts in the chests of treasure sites (treasure/TreasureSites). */
    public static final Supplier<MapCodec<at.koopro.wizardsandbeasts.treasure.TreasureLootModifier>> TREASURE =
            GLOBAL_LOOT_MODIFIER_SERIALIZERS.register("treasure",
                    () -> at.koopro.wizardsandbeasts.treasure.TreasureLootModifier.CODEC);

    public static final Supplier<MapCodec<FelixFortuneLootModifier>> FELIX_FORTUNE =
            GLOBAL_LOOT_MODIFIER_SERIALIZERS.register("felix_fortune",
                    () -> FelixFortuneLootModifier.CODEC);

    public static final Supplier<MapCodec<SpellbookLootModifier>> SPELLBOOK =
            GLOBAL_LOOT_MODIFIER_SERIALIZERS.register("spellbook",
                    () -> SpellbookLootModifier.CODEC);

    /** Loose potion recipe pages in libraries and ruins (brew/knowledge). */
    public static final Supplier<MapCodec<RecipePageLootModifier>> RECIPE_PAGE =
            GLOBAL_LOOT_MODIFIER_SERIALIZERS.register("recipe_page",
                    () -> RecipePageLootModifier.CODEC);

    /** A few weighted draws from a pool: the potion store cupboard in chests (brewing remake P2). */
    public static final Supplier<MapCodec<AddFromPoolLootModifier>> ADD_FROM_POOL =
            GLOBAL_LOOT_MODIFIER_SERIALIZERS.register("add_from_pool",
                    () -> AddFromPoolLootModifier.CODEC);

    private ModLootModifiers() {}
}
