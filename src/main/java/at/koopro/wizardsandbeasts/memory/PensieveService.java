package at.koopro.wizardsandbeasts.memory;

import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.CanonItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import at.koopro.wizardsandbeasts.registry.TrinketItemRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * What a Pensieve does with the memories one brings to it.
 *
 * <p>GoF ch. 30, Dumbledore: one siphons the excess thoughts from one's mind and pours them into the basin. So a
 * painful memory left there stops weighing on its owner, who can take it back. HBP and DH ch. 33 carry memories from
 * one wizard to another in a phial: the vial holds a copy, and a friend's memory can be looked at but is nobody
 * else's joy or pain.
 */
public final class PensieveService {

    /** Written to the wire by ordinal: add at the end. */
    public enum Action { PATRONUS, LEAVE_IN_BASIN, TAKE_BACK, FILL_VIAL, POUR_AWAY }

    private PensieveService() {}

    /** Does it, if this wizard carries a Pensieve and the memory allows it; whether anything changed. */
    public static boolean act(ServerPlayer player, Action action, String memoryKey) {
        if (!ModuleManager.isEnabled(Module.ARTEFACTS) || !carriesPensieve(player)) {
            return false;
        }
        PlayerMemoryData data = player.getData(ModAttachments.MEMORIES.get());
        boolean done = switch (action) {
            case PATRONUS -> data.togglePatronus(memoryKey);
            case LEAVE_IN_BASIN -> data.setInBasin(memoryKey, true);
            case TAKE_BACK -> data.setInBasin(memoryKey, false);
            case FILL_VIAL -> data.find(memoryKey).map(memory -> fillVial(player, memory)).orElse(false);
            case POUR_AWAY -> data.pourAway(memoryKey);
        };
        if (done) {
            player.level().playSound(null, player.blockPosition(),
                    action == Action.FILL_VIAL ? SoundEvents.BOTTLE_FILL : SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS, 0.6f, 1.2f);
        }
        return done;
    }

    public static boolean carriesPensieve(Player player) {
        return player.getInventory().contains(stack -> stack.is(TrinketItemRegistry.PENSIEVE.get()));
    }

    public static int emptyVials(Player player) {
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (isEmptyVial(stack)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static boolean isEmptyVial(ItemStack stack) {
        return stack.is(CanonItemRegistry.MEMORY_VIAL.get()) && !stack.has(ModDataComponents.VIAL_MEMORY.get());
    }

    private static boolean fillVial(ServerPlayer player, MemoryEntry memory) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (isEmptyVial(stack)) {
                ItemStack filled = stack.split(1);
                filled.set(ModDataComponents.VIAL_MEMORY.get(), memory.inVial(player.getGameProfile().name()));
                if (!player.getInventory().add(filled)) {
                    player.drop(filled, false);
                }
                return true;
            }
        }
        return false;
    }

    /** Pours a vial's memory into the wizard's own Pensieve; false when they have that memory already. */
    public static boolean pourIn(ServerPlayer player, MemoryEntry memory) {
        PlayerMemoryData data = player.getData(ModAttachments.MEMORIES.get());
        boolean own = memory.from().equals(player.getGameProfile().name());
        boolean known = data.memories().stream().anyMatch(m -> m.source().equals(memory.source())
                && m.createdGameTime() == memory.createdGameTime()
                && (m.from().equals(memory.from()) || own && !m.borrowed()));
        if (known) {
            return false;
        }
        data.addMemory(memory);
        return true;
    }
}
