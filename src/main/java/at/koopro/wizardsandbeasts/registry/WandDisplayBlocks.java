package at.koopro.wizardsandbeasts.registry;

import at.koopro.wizardsandbeasts.wand.display.WandBoxBlock;
import at.koopro.wizardsandbeasts.wand.display.WandBoxItem;
import at.koopro.wizardsandbeasts.wand.display.WandDisplayBlockEntity;
import at.koopro.wizardsandbeasts.wand.display.WandStandBlock;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.Set;

/**
 * Showing a wand: the Ollivanders wand box (Ollivander hands every sold wand over in one) and the wand stand. Their
 * blockstates, models and textures are hand-built ({@code tools/wand_kit/box/boxkit.py}), so datagen skips them
 * ({@code ModModelProvider.handAuthoredBlocks}).
 */
@NullMarked
public final class WandDisplayBlocks {

    private WandDisplayBlocks() {}

    public static final DeferredBlock<WandBoxBlock> WAND_BOX = ModBlocks.BLOCKS.registerBlock("wand_box",
            WandBoxBlock::new, () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN)
                    .sound(SoundType.WOOD).strength(0.4f).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<WandBoxItem> WAND_BOX_ITEM = ModItems.ITEMS.registerItem("wand_box",
            props -> new WandBoxItem(WAND_BOX.get(), props.useBlockDescriptionPrefix().stacksTo(16)
                    // Our own "Holds: …" line replaces vanilla's "Wand x1" container line.
                    .component(DataComponents.TOOLTIP_DISPLAY,
                            TooltipDisplay.DEFAULT.withHidden(DataComponents.CONTAINER, true))));

    public static final DeferredBlock<WandStandBlock> WAND_STAND = ModBlocks.BLOCKS.registerBlock("wand_stand",
            WandStandBlock::new, () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN)
                    .sound(SoundType.WOOD).strength(1.0f).noOcclusion());
    public static final DeferredItem<BlockItem> WAND_STAND_ITEM = ModItems.ITEMS.registerSimpleBlockItem("wand_stand", WAND_STAND);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WandDisplayBlockEntity>> WAND_DISPLAY =
            ModBlockEntities.BLOCK_ENTITY_TYPES.register("wand_display", () -> new BlockEntityType<>(
                    WandDisplayBlockEntity::new, Set.<Block>of(WAND_BOX.get(), WAND_STAND.get())));

    /** Creative-tab order. */
    public static List<DeferredItem<? extends BlockItem>> items() {
        return List.of(WAND_BOX_ITEM, WAND_STAND_ITEM);
    }

    public static List<DeferredBlock<? extends Block>> blocks() {
        return List.of(WAND_BOX, WAND_STAND);
    }

    public static void init() {}
}
