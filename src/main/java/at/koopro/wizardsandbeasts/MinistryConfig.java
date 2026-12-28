package at.koopro.wizardsandbeasts;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Character age, Ministry law and standing in the common config. */
final class MinistryConfig {
    private final ModConfigSpec.IntValue ministryDaysPerYear;
    private final ModConfigSpec.IntValue ministryNewCharacterAge;
    private final ModConfigSpec.DoubleValue ministryNotorietyDecayPerSecond;
    private final ModConfigSpec.IntValue ministryAppealWindowDays;
    private final ModConfigSpec.IntValue ministryAppealFeeKnuts;
    private final ModConfigSpec.IntValue ministryLicenceFeeKnuts;
    private final ModConfigSpec.IntValue ministryLicenceTermDays;
    private final ModConfigSpec.BooleanValue ministryPlayerAurors;
    private final ModConfigSpec.BooleanValue ministryNpcCases;
    private final ModConfigSpec.IntValue azkabanSentenceMinutes;
    private final ModConfigSpec.BooleanValue ministryBribery;
    private final ModConfigSpec.IntValue standingAxisBound;
    private final ModConfigSpec.IntValue standingLeanThresholdPercent;
    private final ModConfigSpec.IntValue standingStrongThresholdPercent;
    private final ModConfigSpec.IntValue standingMinistryRankCredit;

    MinistryConfig(ModConfigSpec.Builder builder) {
        ministryDaysPerYear = builder
                .comment("In-game days one year of a character's life takes. An underage wizard comes of age - and",
                        "the Trace lifts - after (17 - age) of these years. World time, not play time: it passes for",
                        "everyone at once, in every dimension.")
                .defineInRange("ministryDaysPerYear", 8, 1, 3650);
        ministryNewCharacterAge = builder
                .comment("The age a brand-new character starts at. 0 keeps every character of age (the default), so",
                        "no one is placed under the Trace unless an admin sets an age. 11 to 16 starts new players",
                        "underage. Existing characters are never changed by this setting.")
                .defineInRange("ministryNewCharacterAge", 0, 0, 16);
        ministryNotorietyDecayPerSecond = builder
                .comment("Notoriety a wizard sheds per second while lying low (no unpaid fine, not a fugitive).",
                        "0.05 ships the designed pace: a spree takes real time to cool. 0 keeps notoriety forever.")
                .defineInRange("ministryNotorietyDecayPerSecond", 0.05, 0.0, 1.0);
        ministryAppealWindowDays = builder
                .comment("In-game days after a hearing during which a contested ruling may be appealed to the full",
                        "Wizengamot. 0 turns appeals off.")
                .defineInRange("ministryAppealWindowDays", 3, 0, 30);
        ministryAppealFeeKnuts = builder
                .comment("Fee in Knuts to lodge an appeal, taken from the vault and refunded in full if the ruling is",
                        "reduced or overturned. 2465 = 5 Galleons. 0 makes appeals free. Charged only with Gringotts on.")
                .defineInRange("ministryAppealFeeKnuts", 2465, 0, 1000000);
        ministryLicenceFeeKnuts = builder
                .comment("Fee in Knuts the Ministry's licence office charges to issue or renew a licence. 986 = 2",
                        "Galleons. 0 makes licences free. Licences won by examination are still issued free.")
                .defineInRange("ministryLicenceFeeKnuts", 986, 0, 1000000);
        ministryLicenceTermDays = builder
                .comment("In-game days a licence issued or renewed at the licence office stays valid. 0 (the default)",
                        "issues licences that never expire. Licences already in the world are never changed.")
                .defineInRange("ministryLicenceTermDays", 0, 0, 3650);
        ministryPlayerAurors = builder
                .comment("Whether players with the Auror profession (or Ministry rank Auror) may work cases from the",
                        "Auror Office's board: examine scenes, question witnesses and apprehend suspects. The",
                        "Ministry's own procedural Aurors keep working either way.")
                .define("ministryPlayerAurors", true);
        ministryNpcCases = builder
                .comment("Whether the Auror Office posts cases against non-player culprits, so an Auror has work",
                        "when no player breaks the law.")
                .define("ministryNpcCases", true);
        azkabanSentenceMinutes = builder
                .comment("Minutes of time played an Unforgivable costs in Azkaban; lesser crimes cost 60% of it, repeat",
                        "offenders up to twice. Work in the cell shortens it. Needs the Azkaban module and an Azkaban in",
                        "this world; 0 = nobody is locked up and the referral only costs the wand.")
                .defineInRange("azkabanSentenceMinutes", 20, 0, 240);
        ministryBribery = builder
                .comment("Whether a Knockturn fence can bribe a clerk to lose a case file. Only while a case is still",
                        "under investigation and never for an Unforgivable; a bribe that is caught is its own offence.")
                .define("ministryBribery", true);
        standingAxisBound = builder
                .comment("Magnitude of every magical-standing axis. Each axis runs -bound to +bound with 0",
                        "as true neutrality. Raising it makes standing slower to move, not deeper: the deed",
                        "values in data/<ns>/magical_deeds/ are absolute, so a 200 bound halves their effect.")
                .defineInRange("standingAxisBound", 100, 1, 10000);
        standingLeanThresholdPercent = builder
                .comment("Percent of the axis bound at which a wizard is described as leaning one way.",
                        "Below this the axis reads as neutral and gates keyed to a lean do not open.")
                .defineInRange("standingLeanThresholdPercent", 25, 1, 99);
        standingStrongThresholdPercent = builder
                .comment("Percent of the axis bound at which the axis becomes a fact about the character.",
                        "Must exceed standingLeanThresholdPercent; if it does not, the two are ordered at",
                        "read time rather than leaving the leaning band unreachable.")
                .defineInRange("standingStrongThresholdPercent", 60, 1, 100);
        standingMinistryRankCredit = builder
                .comment("Ministry standing conferred per rank step: Obliviator 1x, Auror 2x, Magical Law",
                        "Enforcement 3x, Minister 4x. Notoriety is subtracted from it, so at the default a",
                        "clean Auror sits well into the trusted band and a wanted one does not.",
                        "Set 0 to make Ministry standing purely a measure of how wanted you are.")
                .defineInRange("standingMinistryRankCredit", 20, 0, 10000);
    }

    void refresh() {
        Config.ministryDaysPerYear = ministryDaysPerYear.get();
        Config.ministryNewCharacterAge = ministryNewCharacterAge.get();
        Config.ministryNotorietyDecayPerSecond = ministryNotorietyDecayPerSecond.get();
        Config.ministryAppealWindowDays = ministryAppealWindowDays.get();
        Config.ministryAppealFeeKnuts = ministryAppealFeeKnuts.get();
        Config.ministryLicenceFeeKnuts = ministryLicenceFeeKnuts.get();
        Config.ministryLicenceTermDays = ministryLicenceTermDays.get();
        Config.ministryPlayerAurors = ministryPlayerAurors.get();
        Config.ministryNpcCases = ministryNpcCases.get();
        Config.azkabanSentenceMinutes = azkabanSentenceMinutes.get();
        Config.ministryBribery = ministryBribery.get();
        Config.standingAxisBound = standingAxisBound.get();
        Config.standingLeanThresholdPercent = standingLeanThresholdPercent.get();
        Config.standingStrongThresholdPercent = standingStrongThresholdPercent.get();
        Config.standingMinistryRankCredit = standingMinistryRankCredit.get();
    }
}
