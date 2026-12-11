package at.koopro.wizardsandbeasts.wand.display;

import at.koopro.wizardsandbeasts.registry.WandDisplayBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * The one wand a wand box or a wand stand holds: saved with the block, sent to clients so the real wand (with its
 * look) can be drawn on the velvet or across the cradles.
 *
 * <p>A box keeps its wand when broken: the wand travels in the dropped box item as {@code minecraft:container}
 * (loot table {@code copy_components}), so it is never spilled. A stand spills its wand like a display case.
 */
@NullMarked
public class WandDisplayBlockEntity extends BlockEntity {

    private ItemStack wand = ItemStack.EMPTY;

    public WandDisplayBlockEntity(BlockPos pos, BlockState state) {
        super(WandDisplayBlocks.WAND_DISPLAY.get(), pos, state);
    }

    public ItemStack wand() {
        return wand;
    }

    /** Holds {@code stack} (empty to clear) and returns what was held before. */
    public ItemStack hold(ItemStack stack) {
        ItemStack before = wand;
        wand = stack;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        return before;
    }

    private boolean keepsWandWhenBroken() {
        return getBlockState().getBlock() instanceof WandBoxBlock;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        wand = input.read("wand", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!wand.isEmpty()) {
            output.store("wand", ItemStack.OPTIONAL_CODEC, wand);
        }
    }

    // ── the box item carries its wand ────────────────────────────────────

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        if (keepsWandWhenBroken()) {
            wand = components.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyOne();
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (keepsWandWhenBroken() && !wand.isEmpty()) {
            components.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(wand)));
        }
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard("wand");
    }

    // ── sync ─────────────────────────────────────────────────────────────

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !wand.isEmpty() && !keepsWandWhenBroken()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), wand);
        }
    }
}
