package at.koopro.wizardsandbeasts.animagus.ritual;

import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.registry.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * The things the Animagus ritual is made of (CANON_ANIMAGUS.md §1.2). Sprites and models are written by
 * {@code tools/animagus_ritual_sprites.py}, so datagen leaves them alone.
 */
@NullMarked
public final class RitualItems {

    /** Held in the mouth from one full moon to the next. From a grown Mandrake when it is pulled. */
    public static final DeferredItem<MandrakeLeafItem> MANDRAKE_LEAF =
            ModItems.ITEMS.registerItem("mandrake_leaf", MandrakeLeafItem::new);

    /** "A silver teaspoon of dew": marks a shaded spot and, seven days later, takes the dew from it. */
    public static final DeferredItem<SilverTeaspoonItem> SILVER_TEASPOON =
            ModItems.ITEMS.registerItem("silver_teaspoon", props -> new SilverTeaspoonItem(props.stacksTo(1)));

    /** The teaspoon full: dew no sun and no foot touched for seven days. */
    public static final DeferredItem<Item> DEW_TEASPOON =
            ModItems.ITEMS.registerItem("dew_teaspoon", props -> new Item(props.stacksTo(1)));

    /** Death's-head Hawk-moth chrysalis. The potato hawk-moth: it pupates in the soil of potato fields. */
    public static final DeferredItem<Item> DEATHS_HEAD_CHRYSALIS =
            ModItems.ITEMS.registerSimpleItem("deaths_head_chrysalis");

    /** The blood-red mouthful the storm leaves in a phial done right. */
    public static final DeferredItem<AnimagusDraughtItem> ANIMAGUS_DRAUGHT =
            ModItems.ITEMS.registerItem("animagus_draught", props -> new AnimagusDraughtItem(props.stacksTo(1), false));

    /** What the storm leaves in a phial that was disturbed. */
    public static final DeferredItem<AnimagusDraughtItem> MURKY_ANIMAGUS_DRAUGHT =
            ModItems.ITEMS.registerItem("murky_animagus_draught",
                    props -> new AnimagusDraughtItem(props.stacksTo(1), true));

    /** Placed from a crystal phial (crouch and use it on a block top), never crafted. */
    public static final DeferredBlock<RitualPhialBlock> RITUAL_PHIAL =
            ModBlocks.BLOCKS.registerBlock("animagus_phial", RitualPhialBlock::new,
                    () -> BlockBehaviour.Properties.of().instabreak().noOcclusion().sound(SoundType.GLASS));

    private RitualItems() {}

    public static List<DeferredItem<? extends Item>> items() {
        return List.of(MANDRAKE_LEAF, SILVER_TEASPOON, DEW_TEASPOON, DEATHS_HEAD_CHRYSALIS, ANIMAGUS_DRAUGHT,
                MURKY_ANIMAGUS_DRAUGHT);
    }

    /** Forces class loading so the DeferredRegister entries exist before registration fires. */
    public static void init() {}
}
