package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.block.brew.CauldronBlockEntity;
import at.koopro.wizardsandbeasts.brew.Brews;
import at.koopro.wizardsandbeasts.item.brew.BrewItem;
import at.koopro.wizardsandbeasts.registry.ConsumableItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/**
 * The brewing loop's mechanics fixes (Phase 5, slice 1): a pot no longer swallows a sword; an Occamy eggshell refines
 * a silver brew on a plain click and is kept when it cannot; leftovers come back out; brew points follow the recipe's
 * tier; the bottle comes back after drinking.
 */
public final class BrewingFixTests {

    private BrewingFixTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        // The pot's own scenarios (a sword refused, refining, points) moved to PotTests with the brewing remake.
        tests.add("brewing_drinking_returns_the_bottle",
                "brewing: drinking a brew gives the glass bottle back",
                BrewingFixTests::drinkingReturnsTheBottle);
    }

    private static void drinkingReturnsTheBottle(GameTestHelper helper) {
        ServerPlayer player = player(helper, "PotDrinker");
        try {
            player.getInventory().clearContent();
            ItemStack brew = BrewItem.of(Brews.byId("wizards_and_beasts:pepperup_potion"));
            player.setItemInHand(InteractionHand.MAIN_HAND, brew);
            brew.getItem().finishUsingItem(brew, helper.getLevel(), player);
            boolean bottle = player.getInventory().getNonEquipmentItems().stream().anyMatch(s -> s.is(Items.GLASS_BOTTLE));
            check(helper, bottle, () -> "no glass bottle came back");
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, player);
        }
    }

    // ── setup ───────────────────────────────────────────────────────────

    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, GameType.SURVIVAL);
        WizardTestSupport.parkAtOrigin(helper, player);
        return player;
    }
}
