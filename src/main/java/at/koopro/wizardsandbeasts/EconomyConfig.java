package at.koopro.wizardsandbeasts;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Service prices, market adjustments and fines in the common config. */
final class EconomyConfig {
    private final ModConfigSpec.IntValue skillRespecCostKnuts;
    private final ModConfigSpec.IntValue skillUnlearnCostKnutsPerPoint;
    private final ModConfigSpec.IntValue ollivanderWandPriceKnuts;
    private final ModConfigSpec.IntValue wandCarePriceKnuts;
    private final ModConfigSpec.IntValue licenceEndorsementFeeKnuts;
    private final ModConfigSpec.IntValue marketPriceScalePercent;
    private final ModConfigSpec.IntValue marketRecoveryScalePercent;
    private final ModConfigSpec.IntValue illicitDetectionScalePercent;
    private final ModConfigSpec.IntValue explorationFeeScalePercent;
    private final ModConfigSpec.IntValue ministryFineScalePercent;

    EconomyConfig(ModConfigSpec.Builder builder) {
        skillRespecCostKnuts = builder
                .comment("Cost in knuts to respec the skill web. Default 493 = one Galleon.",
                        "A fee rather than a point penalty on purpose: a percentage loss compounds across",
                        "respecs and can strand a player permanently under the 60-point cap, which is the one",
                        "failure this web must not have. Coins can be earned back; earned points cannot.",
                        "Charged only while the Gringotts module is on; set 0 to make respec free.")
                .defineInRange("skillRespecCostKnuts", 493, 0, Integer.MAX_VALUE);
        skillUnlearnCostKnutsPerPoint = builder
                .comment("Cost in knuts per skill point to unlearn one level of one node. Default 29 = one Sickle a point,",
                        "never more than skillRespecCostKnuts in total. The cheap door, so trying a node is not a gamble",
                        "with the whole web. Charged only while the Gringotts module is on; set 0 to make unlearning free.")
                .defineInRange("skillUnlearnCostKnutsPerPoint", 29, 0, Integer.MAX_VALUE);
        ollivanderWandPriceKnuts = builder
                .comment("Price in knuts of every wand after a player's first from Ollivander's trial. Default 3451 =",
                        "seven Galleons (Philosopher's Stone ch. 5). The first wand is always free: a new character has",
                        "no money and cannot cast without one. Charged only while the Gringotts module is on; 0 = free.")
                .defineInRange("ollivanderWandPriceKnuts", 3451, 0, Integer.MAX_VALUE);
        wandCarePriceKnuts = builder
                .comment("What Ollivander charges, in knuts, to tend a wand on the brink of snapping; a less worn wand costs",
                        "its share of this, rounded up to a Sickle. Default 986 = two Galleons. Wands wear only from",
                        "explosions; a snapped wand is beyond him. Charged only while the Gringotts module is on; 0 = free.")
                .defineInRange("wandCarePriceKnuts", 986, 0, Integer.MAX_VALUE);
        licenceEndorsementFeeKnuts = builder
                .comment("The Ministry's fee, in knuts, per rank when a licence is endorsed: rank 1 costs this, rank 2 twice",
                        "it, rank 3 three times. Default 986 = 2, 4 and 6 Galleons, twelve in all (the canon Apparition",
                        "course fee). Taken only when every other requirement is met. Charged only while the Gringotts",
                        "module is on; 0 = endorsements cost only parchment and ink.")
                .defineInRange("licenceEndorsementFeeKnuts", 986, 0, Integer.MAX_VALUE);
        marketPriceScalePercent = builder
                .comment("Percentage applied to every trader's prices (location markets), both what they pay for goods and",
                        "what they ask. 100 ships the books as written. Supply and demand still move each good around it.")
                .defineInRange("marketPriceScalePercent", 100, 10, 1000);
        marketRecoveryScalePercent = builder
                .comment("Percentage applied to how fast a trader forgets what was recently sold to it (each market's",
                        "half-life). 100 = as written; 200 = demand comes back twice as fast, which also doubles the most",
                        "any one good can pay the server per day. Lower it if materials are flooding in.")
                .defineInRange("marketRecoveryScalePercent", 100, 25, 400);
        illicitDetectionScalePercent = builder
                .comment("Percentage applied to the chance that a deal with a fence reaches the Ministry. 100 as designed,",
                        "0 = never (the black market becomes a better-paying shop), 300 = the Ministry hears of most deals.",
                        "Fences only trade while the Ministry module is on.")
                .defineInRange("illicitDetectionScalePercent", 100, 0, 1000);
        explorationFeeScalePercent = builder
                .comment("Percentage applied to the Ministry's finder's fee for the first field record of each species",
                        "(paid once per species per player, scaled by its Ministry rating). 0 turns the fee off.")
                .defineInRange("explorationFeeScalePercent", 100, 0, 1000);
        ministryFineScalePercent = builder
                .comment("Percentage applied to every Ministry fine. 100 ships the tariff as designed",
                        "(2 Galleons for unlicensed Apparition, 10 for an unregistered Animagus), 200 doubles it,",
                        "0 turns fines off entirely while leaving the criminal record intact.",
                        "Only paperwork offences carry a fine at all - the Unforgivables are answered with a",
                        "sentence, so scaling this never touches them. Fines are charged only while the",
                        "Gringotts module is on; with no vault to bill there is nothing to collect.")
                .defineInRange("ministryFineScalePercent", 100, 0, 10000);
    }

    void refresh() {
        Config.skillRespecCostKnuts = skillRespecCostKnuts.get();
        Config.skillUnlearnCostKnutsPerPoint = skillUnlearnCostKnutsPerPoint.get();
        Config.ollivanderWandPriceKnuts = ollivanderWandPriceKnuts.get();
        Config.wandCarePriceKnuts = wandCarePriceKnuts.get();
        Config.licenceEndorsementFeeKnuts = licenceEndorsementFeeKnuts.get();
        Config.ministryFineScalePercent = ministryFineScalePercent.get();
        Config.marketPriceScalePercent = marketPriceScalePercent.get();
        Config.marketRecoveryScalePercent = marketRecoveryScalePercent.get();
        Config.illicitDetectionScalePercent = illicitDetectionScalePercent.get();
        Config.explorationFeeScalePercent = explorationFeeScalePercent.get();
    }
}
