package at.koopro.wizardsandbeasts.wand.display;

import at.koopro.wizardsandbeasts.item.wand.WandItem;
import at.koopro.wizardsandbeasts.registry.WandDisplayBlocks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.component.ItemContainerContents;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/** Wands in boxes: Ollivander hands a sold wand over boxed; opening the box (use it in the air) gives the wand. */
@NullMarked
public final class WandBoxes {

    /** Ollivander's own lining. */
    public static final DyeColor OLLIVANDER_VELVET = DyeColor.RED;

    private WandBoxes() {}

    /** A closed box holding {@code wand}, lined in {@code velvet}. */
    public static ItemStack boxed(ItemStack wand, DyeColor velvet) {
        ItemStack box = new ItemStack(WandDisplayBlocks.WAND_BOX_ITEM.get());
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(wand.copyWithCount(1))));
        if (velvet != WandBoxBlock.DEFAULT_VELVET) {
            box.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(WandBoxBlock.VELVET, velvet));
        }
        return box;
    }

    /** How Ollivander hands a wand over. */
    public static ItemStack fromOllivander(ItemStack wand) {
        return boxed(wand, OLLIVANDER_VELVET);
    }

    /** The wand in a box item, or empty. */
    public static ItemStack contents(ItemStack stack) {
        if (!stack.is(WandDisplayBlocks.WAND_BOX_ITEM.get())) {
            return ItemStack.EMPTY;
        }
        ItemStack inside = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyOne();
        return inside.getItem() instanceof WandItem ? inside : ItemStack.EMPTY;
    }

    /** The wand itself, or the wand in a box: for anything that asks "which wand is this stack". */
    public static ItemStack wandOf(ItemStack stack) {
        return stack.getItem() instanceof WandItem ? stack : contents(stack);
    }
}
