package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.brew.prep.PrepStacks;
import at.koopro.wizardsandbeasts.brew.prep.PrepTool;
import at.koopro.wizardsandbeasts.brew.process.PrepForm;
import at.koopro.wizardsandbeasts.registry.BrewIngredientRegistry;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;
import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.retire;

/**
 * The potion knife, mortar and silver dagger in a survival player's hands (brewing remake P2): the ingredient in the
 * off hand, use held for a number of ticks through the server's own use-item path, let go, and the world checked:
 * one ingredient gone, one prepared ingredient in the inventory with the form and quality the beat promises.
 */
public final class PrepToolTests {

    private PrepToolTests() {
    }

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("prep_knife_slices_ginger_in_the_beat", "prep: a knife let go mid-window slices ginger, fine work",
                h -> prepare(h, "wandb-prep-knife", BrewIngredientRegistry.POTION_KNIFE.get(), "ginger_root", false,
                        windowMiddle(PrepTool.KNIFE), PrepForm.SLICED, 100));
        tests.add("prep_knife_sneaking_chops_ginger", "prep: sneaking with the knife chops instead",
                h -> prepare(h, "wandb-prep-chop", BrewIngredientRegistry.POTION_KNIFE.get(), "ginger_root", true,
                        windowMiddle(PrepTool.KNIFE), PrepForm.CHOPPED, 100));
        tests.add("prep_mortar_powders_moonstone", "prep: the mortar powders moonstone (OP12)",
                h -> prepare(h, "wandb-prep-mortar", BrewIngredientRegistry.MORTAR_AND_PESTLE.get(), "moonstone", false,
                        PrepTool.MORTAR.windowHi() + 3, PrepForm.POWDERED, 60));
        tests.add("prep_dagger_crushes_the_bean", "prep: the silver dagger crushes the sopophorous bean (HBP9)",
                h -> prepare(h, "wandb-prep-dagger", BrewIngredientRegistry.SILVER_DAGGER.get(), "sopophorous_bean",
                        false, windowMiddle(PrepTool.DAGGER), PrepForm.CRUSHED, 100));
        tests.add("prep_let_go_at_once_does_nothing", "prep: let go almost at once and nothing is used",
                PrepToolTests::tooQuick);
        tests.add("prep_refuses_what_is_already_prepared", "prep: an already prepared ingredient is refused",
                PrepToolTests::refusesPrepared);
    }

    private static int windowMiddle(PrepTool tool) {
        return (tool.windowLo() + tool.windowHi()) / 2;
    }

    private static Item ingredient(String id) {
        return BrewIngredientRegistry.ingredients().get(id).get();
    }

    private static ServerPlayer brewer(GameTestHelper helper, String name, Item tool, ItemStack offhand) {
        ServerPlayer p = WizardTestSupport.placeMockPlayer(helper, name, GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(1.5, 1.0, 1.5));
        p.snapTo(at.x, at.y, at.z, 0f, 0f);
        p.setNoGravity(true);
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tool));
        p.setItemInHand(InteractionHand.OFF_HAND, offhand);
        return p;
    }

    private static void begin(GameTestHelper helper, ServerPlayer p) {
        p.gameMode.useItem(p, helper.getLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
    }

    private static int countPrepared(ServerPlayer p, Item item, PrepForm form) {
        int n = 0;
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) {
            if (s.is(item) && PrepStacks.form(s) == form) n += s.getCount();
        }
        return n;
    }

    private static ItemStack firstPrepared(ServerPlayer p, Item item) {
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) {
            if (s.is(item) && PrepStacks.form(s) != PrepForm.RAW) return s;
        }
        return ItemStack.EMPTY;
    }

    private static void prepare(GameTestHelper helper, String name, Item tool, String ingredientId, boolean sneak,
                                int holdTicks, PrepForm want, int wantQuality) {
        Item item = ingredient(ingredientId);
        ServerPlayer p = brewer(helper, name, tool, new ItemStack(item, 3));
        p.setShiftKeyDown(sneak);
        helper.startSequence()
                .thenExecute(() -> {
                    begin(helper, p);
                    check(helper, p.isUsingItem(), () -> "the tool did not start: " + ingredientId);
                })
                .thenExecuteFor(holdTicks, p::doTick)
                .thenExecute(() -> {
                    p.releaseUsingItem();
                    check(helper, p.getOffhandItem().getCount() == 2,
                            () -> "one " + ingredientId + " should be used, off hand now holds "
                                    + p.getOffhandItem().getCount());
                    ItemStack made = firstPrepared(p, item);
                    check(helper, !made.isEmpty(), () -> "no prepared " + ingredientId + " came back");
                    check(helper, PrepStacks.form(made) == want,
                            () -> ingredientId + " came back " + PrepStacks.form(made) + ", wanted " + want);
                    check(helper, PrepStacks.quality(made) == wantQuality,
                            () -> ingredientId + " quality " + PrepStacks.quality(made) + " after " + holdTicks
                                    + " ticks, wanted " + wantQuality);
                })
                .thenExecute(() -> retire(helper, p))
                .thenSucceed();
    }

    private static void tooQuick(GameTestHelper helper) {
        Item ginger = ingredient("ginger_root");
        ServerPlayer p = brewer(helper, "wandb-prep-quick", BrewIngredientRegistry.POTION_KNIFE.get(),
                new ItemStack(ginger, 3));
        helper.startSequence()
                .thenExecute(() -> begin(helper, p))
                .thenExecuteFor(2, p::doTick)
                .thenExecute(() -> {
                    p.releaseUsingItem();
                    check(helper, p.getOffhandItem().getCount() == 3, () -> "a two-tick tap used an ingredient");
                    check(helper, countPrepared(p, ginger, PrepForm.SLICED) == 0, () -> "a two-tick tap sliced ginger");
                })
                .thenExecute(() -> retire(helper, p))
                .thenSucceed();
    }

    private static void refusesPrepared(GameTestHelper helper) {
        Item ginger = ingredient("ginger_root");
        ItemStack sliced = PrepStacks.prepared(new ItemStack(ginger), PrepForm.SLICED, 80);
        ServerPlayer p = brewer(helper, "wandb-prep-again", BrewIngredientRegistry.POTION_KNIFE.get(), sliced);
        helper.startSequence()
                .thenExecute(() -> {
                    begin(helper, p);
                    check(helper, !p.isUsingItem(), () -> "the knife started on ginger that was already sliced");
                })
                .thenExecute(() -> retire(helper, p))
                .thenSucceed();
    }
}
