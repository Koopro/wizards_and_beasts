package at.koopro.wizardsandbeasts.entity.creature;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.List;

/** Stolen stacks stay with the creature through chunk unloads and must drop only once. */
final class BeastLoot {
    private static final int CAPACITY = 8;
    private static final String KEY = "CarriedLoot";
    private final List<ItemStack> stacks = new ArrayList<>();

    boolean isEmpty() {
        return stacks.isEmpty();
    }

    boolean steal(GenericBeastEntity beast, Player player) {
        var inventory = player.getInventory();
        List<Integer> filled = new ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (!inventory.getItem(i).isEmpty()) filled.add(i);
        }
        if (filled.isEmpty()) return false;
        int slot = filled.get(beast.getRandom().nextInt(filled.size()));
        ItemStack stolen = inventory.removeItem(slot, 1);
        if (stolen.isEmpty()) return false;
        if (stacks.size() < CAPACITY) {
            stacks.add(stolen);
        } else {
            player.drop(stolen, false, false);
        }
        return true;
    }

    void drop(GenericBeastEntity beast, ServerLevel level) {
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) beast.spawnAtLocation(level, stack);
        }
        stacks.clear();
    }

    void save(ValueOutput output) {
        if (!stacks.isEmpty()) output.store(KEY, ItemStack.CODEC.listOf(), List.copyOf(stacks));
    }

    void load(ValueInput input) {
        stacks.clear();
        stacks.addAll(input.read(KEY, ItemStack.CODEC.listOf()).orElse(List.of()));
    }
}
