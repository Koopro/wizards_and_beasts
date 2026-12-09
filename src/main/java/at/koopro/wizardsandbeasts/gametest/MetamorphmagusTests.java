package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageAPI;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.heritage.identity.Metamorphmagus;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** Heritage remake P4d: the Metamorphmagus birth trait, its hair, and the operator's grant. */
public final class MetamorphmagusTests {

    private MetamorphmagusTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("heritage_metamorphmagus_changes_hair_at_will",
                "heritage: a Metamorphmagus cycles hair colours and back to their own; an operator can grant and take it",
                MetamorphmagusTests::changesHairAtWill);
    }

    private static void changesHairAtWill(GameTestHelper helper) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "Tonks");
        WizardTestSupport.parkAtOrigin(helper, player);
        try {
            HeritageAPI.commit(player, Heritage.WIZARDKIND, HeritageVariant.HALF_BLOOD);
            Metamorphmagus.grant(player, false); // the birth roll may have made one; start from none
            WizardTestSupport.check(helper, !Metamorphmagus.is(player), () -> "still a Metamorphmagus after removal");
            Metamorphmagus.cycle(player);
            WizardTestSupport.check(helper, Metamorphmagus.hair(player) == Metamorphmagus.NATURAL,
                    () -> "someone who is not one changed their hair");

            Metamorphmagus.grant(player, true);
            WizardTestSupport.check(helper, HeritageAPI.getData(player).hasTrait(Metamorphmagus.TRAIT),
                    () -> "the granted birth trait does not show as a trait");
            Metamorphmagus.cycle(player);
            WizardTestSupport.check(helper, Metamorphmagus.hair(player) == Metamorphmagus.PALETTE.getFirst(),
                    () -> "first change is not the first colour: " + Integer.toHexString(Metamorphmagus.hair(player)));
            for (int i = 1; i < Metamorphmagus.PALETTE.size(); i++) {
                Metamorphmagus.cycle(player);
            }
            Metamorphmagus.cycle(player);
            WizardTestSupport.check(helper, Metamorphmagus.hair(player) == Metamorphmagus.NATURAL,
                    () -> "the cycle did not come back to their own hair");

            Metamorphmagus.cycle(player);
            Metamorphmagus.grant(player, false);
            WizardTestSupport.check(helper, Metamorphmagus.hair(player) == Metamorphmagus.NATURAL,
                    () -> "taking the gift left a colour behind");
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, player);
        }
    }
}
