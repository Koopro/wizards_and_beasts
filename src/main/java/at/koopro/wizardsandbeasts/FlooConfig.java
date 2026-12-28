package at.koopro.wizardsandbeasts;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Floo registration, travel timing and address matching. */
final class FlooConfig {
    private final ModConfigSpec.IntValue flooLitTimeoutTicks;
    private final ModConfigSpec.IntValue flooDepartureWindupTicks;
    private final ModConfigSpec.IntValue flooMisfireChancePercent;
    private final ModConfigSpec.IntValue flooSpeakTypoTolerance;
    private final ModConfigSpec.IntValue flooTravelCooldownTicks;
    private final ModConfigSpec.BooleanValue flooFuzzyMatch;
    private final ModConfigSpec.IntValue flooRegistrationFeeKnuts;
    private final ModConfigSpec.IntValue flooTicksPerCharge;

    FlooConfig(ModConfigSpec.Builder builder) {
        flooLitTimeoutTicks = builder
                .comment("How long a Floo hearth stays green after a pinch of powder, in ticks.",
                        "Default 1800 = 90 seconds: long enough to open the destination list, read it, type an",
                        "address and commit, without a hearth lit and walked away from lighting a room all night.",
                        "Floo Flames in front of the hearth hold their own charge clock on top of this; whichever",
                        "runs out first takes the fire.")
                .defineInRange("flooLitTimeoutTicks", 1800, 20, 72000);
        flooDepartureWindupTicks = builder
                .comment("Ticks between naming a destination and actually leaving the grate.",
                        "This is the ritual: the fire roars, the traveller is held, and the hop only commits at",
                        "the end of it. Set 0 to teleport the instant the destination is confirmed, which is the",
                        "old behaviour and reads as a warp menu.")
                .defineInRange("flooDepartureWindupTicks", 40, 0, 200);
        flooMisfireChancePercent = builder
                .comment("Chance in percent that a hop from the destination LIST comes out at the wrong grate.",
                        "Typing an address in SPEAK mode ignores this: a spoken address misfires when it is",
                        "mumbled - see flooSpeakTypoTolerance - so the risk is the player's own aim, not a die.",
                        "Set 0 to make list travel perfectly reliable.")
                .defineInRange("flooMisfireChancePercent", 10, 0, 100);
        flooSpeakTypoTolerance = builder
                .comment("How many characters a spoken address may be wrong by and still connect somewhere.",
                        "0 refuses anything but an exact address. At the default of 2, \"Diagon Alle\" reaches",
                        "Diagon Alley - and \"Diagonally\" is close enough to be understood as SOMETHING, which is",
                        "what lands you in Knockturn Alley instead. Beyond this distance nothing answers at all.")
                .defineInRange("flooSpeakTypoTolerance", 2, 0, 10);
        flooTravelCooldownTicks = builder
                .comment("Ticks a wizard must wait after arriving before the Network will take them again.",
                        "Default 60 = three seconds, which is roughly how long the arrival stagger lasts:",
                        "the cooldown is over at about the moment a player has their feet back under them,",
                        "so it is felt as the stagger rather than as a separate restriction.",
                        "This is what stops a hearth being a place you chain hops from as fast as you can",
                        "click. Set 0 to allow back-to-back travel.")
                .defineInRange("flooTravelCooldownTicks", 60, 0, 12000);
        flooFuzzyMatch = builder
                .comment("If true, a spoken address that is nearly right still connects - to somewhere.",
                        "This is what makes mumbling a destination interesting rather than merely wrong:",
                        "within flooSpeakTypoTolerance the Network understands you as meaning SOMETHING, and",
                        "sends you to the misfire table for it. Set false and only an exact address is heard;",
                        "anything else is refused outright with no journey and no soot.")
                .define("flooFuzzyMatch", true);
        flooRegistrationFeeKnuts = builder
                .comment("Cost in knuts to register a hearth on the Floo Network with the Ministry Handbook.",
                        "Default 493 = one Galleon: a real expense early on, trivial later, which is the right",
                        "shape for a one-off piece of paperwork. Free in creative and for this mod's admins.",
                        "Charged only while the Gringotts module is on; with no vault to bill there is nothing",
                        "to collect, and a fee nobody could pay would make registration unreachable instead of",
                        "costly. The name-tag path is unaffected - it costs a name tag, and always did.")
                .defineInRange("flooRegistrationFeeKnuts", 493, 0, Integer.MAX_VALUE);
        flooTicksPerCharge = builder
                .comment("How long one unused Floo charge lasts before it burns down on its own, in ticks.",
                        "Default 1200 = one minute per hop.")
                .defineInRange("flooTicksPerCharge", 1200, 20, 24000);
    }

    void refresh() {
        Config.flooLitTimeoutTicks = flooLitTimeoutTicks.get();
        Config.flooDepartureWindupTicks = flooDepartureWindupTicks.get();
        Config.flooMisfireChancePercent = flooMisfireChancePercent.get();
        Config.flooSpeakTypoTolerance = flooSpeakTypoTolerance.get();
        Config.flooTicksPerCharge = flooTicksPerCharge.get();
        Config.flooTravelCooldownTicks = flooTravelCooldownTicks.get();
        Config.flooFuzzyMatch = flooFuzzyMatch.get();
        Config.flooRegistrationFeeKnuts = flooRegistrationFeeKnuts.get();
    }
}
