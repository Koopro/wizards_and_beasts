package at.koopro.wizardsandbeasts.item.trinket;

import at.koopro.wizardsandbeasts.memory.MemoryEntry;
import at.koopro.wizardsandbeasts.memory.MemoryText;
import at.koopro.wizardsandbeasts.memory.PensieveService;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.network.trinket.PensieveOpenS2CPayload;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import at.koopro.wizardsandbeasts.util.InventoryHandover;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * A crystal phial for one memory. Filled at a Pensieve, given to a friend, and poured into theirs: like Snape's in
 * DH ch. 33 it says nothing without a basin to pour it in.
 */
public class MemoryVialItem extends Item {

    private static final String KEY = "item.wizards_and_beasts.memory_vial.";

    public MemoryVialItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        MemoryEntry memory = stack.get(ModDataComponents.VIAL_MEMORY.get());
        if (memory == null) {
            tooltipAdder.accept(Component.translatable(KEY + "empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltipAdder.accept(Component.translatable(KEY + "holds", memory.from(), MemoryText.name(memory))
                .withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.translatable(KEY + "use").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        MemoryEntry memory = stack.get(ModDataComponents.VIAL_MEMORY.get());
        if (memory == null || !ModuleManager.isEnabled(Module.ARTEFACTS)) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer reader)) {
            return InteractionResult.SUCCESS;
        }
        if (!PensieveService.carriesPensieve(reader)) {
            reader.displayClientMessage(Component.translatable(KEY + "needs_pensieve"), true);
            return InteractionResult.FAIL;
        }
        if (!PensieveService.pourIn(reader, memory)) {
            reader.displayClientMessage(Component.translatable(KEY + "known"), true);
            return InteractionResult.FAIL;
        }
        ItemStack emptied = stack.split(1);
        emptied.remove(ModDataComponents.VIAL_MEMORY.get());
        if (stack.isEmpty()) {
            reader.setItemInHand(hand, emptied);
        } else {
            InventoryHandover.giveOrDrop(reader, emptied);
        }
        level.playSound(null, reader.blockPosition(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.6f, 1.2f);
        PensieveOpenS2CPayload.open(reader, memory.key());
        return InteractionResult.SUCCESS;
    }
}
