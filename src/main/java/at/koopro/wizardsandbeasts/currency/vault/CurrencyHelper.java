package at.koopro.wizardsandbeasts.currency.vault;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class CurrencyHelper {

    public static final int KNUTS_PER_SICKLE = 29;
    public static final int SICKLES_PER_GALLEON = 17;
    public static final int KNUTS_PER_GALLEON = KNUTS_PER_SICKLE * SICKLES_PER_GALLEON; // 493
    /**
     * @deprecated Superseded by the {@code dragotGalleonRate} server config, which defaults to 0.8
     *     Galleons per Dragot rather than the 0.2326 this implies. Never read by anything — it was
     *     declared and forgotten — and a fixed integer ratio is the wrong shape for a Dragot anyway:
     *     the exchange rate moves within a spread and the bank takes a cut. See
     *     {@code at.koopro.wizardsandbeasts.currency.dragot.DragotRates}. Kept only so the discrepancy
     *     is visible rather than silently resolved in a commit nobody reads.
     */
    @Deprecated
    public static final int DRAGOTS_PER_10_GALLEONS = 43;
    public static final Identifier KNUT_ID = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "knut");
    public static final Identifier SICKLE_ID = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "sickle");
    public static final Identifier GALLEON_ID = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "galleon");

    private CurrencyHelper() {
    }

    /**
     * The most a vault may hold, in Knuts: about two trillion Galleons. Far beyond anything play produces, and far
     * enough below {@code Long.MAX_VALUE} that a total in Knuts can never overflow. Credits past it are refused
     * ({@link PlayerVaultData#credit}) rather than wrapping a balance negative.
     */
    public static final long MAX_VAULT_KNUTS = 1_000_000_000_000_000L;

    /**
     * The value of a pile of coins in Knuts. Saturates at {@code Long.MAX_VALUE} instead of wrapping, so a corrupt
     * or hand-edited vault can never read as negative (and so never as "can afford" by accident).
     */
    public static long toKnuts(long galleons, long sickles, long knuts) {
        try {
            return Math.addExact(Math.addExact(Math.multiplyExact(galleons, (long) KNUTS_PER_GALLEON),
                    Math.multiplyExact(sickles, (long) KNUTS_PER_SICKLE)), knuts);
        } catch (ArithmeticException overflow) {
            return galleons < 0 || sickles < 0 || knuts < 0 ? Long.MIN_VALUE : Long.MAX_VALUE;
        }
    }

    public static int countItem(Inventory inventory, Item item) {
        int total = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    public static boolean removeItems(Inventory inventory, Item item, int amount) {
        int remaining = amount;
        for (int i = 0; i < inventory.getContainerSize() && remaining > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item)) {
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                remaining -= take;
            }
        }
        return remaining == 0;
    }

    public static void giveItems(Inventory inventory, Item item, int amount) {
        int remaining = amount;
        while (remaining > 0) {
            int batch = Math.min(remaining, item.getDefaultMaxStackSize());
            ItemStack stack = new ItemStack(item, batch);
            at.koopro.wizardsandbeasts.util.InventoryHandover.giveOrDrop(inventory.player, stack);
            remaining -= batch;
        }
    }

    /**
     * Break a total knut value into optimal Galleon/Sickle/Knut denominations.
     * Returns {galleons, sickles, knuts}.
     */
    /** {@code knuts} rounded up to a whole Sickle, as a counter quotes a service; 0 stays 0, negatives are 0. */
    public static long roundUpToSickle(long knuts) {
        if (knuts <= 0) {
            return 0L;
        }
        return Math.ceilDiv(knuts, KNUTS_PER_SICKLE) * KNUTS_PER_SICKLE;
    }

    public static long[] fromKnuts(long totalKnuts) {
        if (totalKnuts < 0) {
            throw new IllegalArgumentException("negative amount of money: " + totalKnuts);
        }
        long g = totalKnuts / KNUTS_PER_GALLEON;
        long remainder = totalKnuts % KNUTS_PER_GALLEON;
        long s = remainder / KNUTS_PER_SICKLE;
        long k = remainder % KNUTS_PER_SICKLE;
        return new long[]{g, s, k};
    }

    /**
     * An amount as people read it: one kind of coin in words ("2 Sickles"), several in short ("2g 5s 14k"). The letters
     * are small because the game's font draws a capital S like a 5, and two Sickles read as twenty-five.
     */
    public static String formatCurrency(long galleons, long sickles, long knuts) {
        if (sickles <= 0 && knuts <= 0 && galleons > 0) {
            return inWords(galleons, "Galleon");
        }
        if (galleons <= 0 && knuts <= 0 && sickles > 0) {
            return inWords(sickles, "Sickle");
        }
        if (galleons <= 0 && sickles <= 0) {
            return inWords(Math.max(0, knuts), "Knut");
        }
        StringBuilder sb = new StringBuilder();
        if (galleons > 0) {
            sb.append(String.format("%,dg", galleons));
        }
        if (sickles > 0) {
            sb.append(sb.isEmpty() ? "" : " ").append(String.format("%,ds", sickles));
        }
        if (knuts > 0) {
            sb.append(sb.isEmpty() ? "" : " ").append(String.format("%,dk", knuts));
        }
        return sb.toString();
    }

    private static String inWords(long count, String coin) {
        return String.format("%,d %s%s", count, coin, count == 1 ? "" : "s");
    }

    /**
     * Format a total knut value as a denomination breakdown string.
     */
    public static String formatFromKnuts(long totalKnuts) {
        if (totalKnuts < 0) {
            // A debt or a difference: the same coins with a sign, never a negative Sickle count.
            return "-" + formatFromKnuts(totalKnuts == Long.MIN_VALUE ? Long.MAX_VALUE : -totalKnuts);
        }
        long[] parts = fromKnuts(totalKnuts);
        return formatCurrency(parts[0], parts[1], parts[2]);
    }

    public static boolean isCanonicalCoin(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return isCanonicalCoinId(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public static boolean isCanonicalCoinId(Identifier id) {
        return KNUT_ID.equals(id) || SICKLE_ID.equals(id) || GALLEON_ID.equals(id);
    }

    public static int canonicalCoinValue(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        return canonicalCoinValue(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public static int canonicalCoinValue(Identifier id) {
        if (GALLEON_ID.equals(id)) return KNUTS_PER_GALLEON;
        if (SICKLE_ID.equals(id)) return KNUTS_PER_SICKLE;
        if (KNUT_ID.equals(id)) return 1;
        return 0;
    }

    /**
     * Returns the slot index containing the highest-value canonical coin id.
     * Non-canonical ids are ignored. Ties prefer the lowest slot index.
     */
    public static int selectHighestCanonicalCoinSlot(List<Identifier> itemIdsBySlot) {
        int bestSlot = -1;
        int bestValue = -1;
        for (int i = 0; i < itemIdsBySlot.size(); i++) {
            int value = canonicalCoinValue(itemIdsBySlot.get(i));
            if (value > bestValue) {
                bestValue = value;
                bestSlot = i;
            }
        }
        return bestSlot;
    }
}
