package at.koopro.wizardsandbeasts;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Wand allegiance and affinity settings applied before the server publishes its rules. */
final class WandConfig {
    private final ModConfigSpec.BooleanValue enableWandAllegiance;
    private final ModConfigSpec.DoubleValue wandAffinityStrength;
    private final ModConfigSpec.DoubleValue wandBondGrowthMultiplier;
    private final ModConfigSpec.IntValue wandDefeatsToWin;
    private final ModConfigSpec.DoubleValue wandNeglectLossMultiplier;
    private final ModConfigSpec.BooleanValue wandForeignBackfire;

    WandConfig(ModConfigSpec.Builder builder) {
        enableWandAllegiance = builder
                .comment("If true, wand allegiance compatibility, binding, and transfer mechanics are active.")
                .define("enableWandAllegiance", true);
        // ── Wands: numbers the stat resolver and the allegiance rules already use in one place each ──
        wandAffinityStrength = builder
                .comment("How much a wand's wood and core cast modifiers count. 1 as authored; 0 makes every wood and",
                        "core cast alike; 2 doubles each one's difference from neutral.")
                .defineInRange("wandAffinityStrength", 1.0, 0.0, 2.0);
        wandBondGrowthMultiplier = builder
                .comment("Multiplies how fast a wand's bond with its wizard deepens with use.")
                .defineInRange("wandBondGrowthMultiplier", 1.0, 0.0, 5.0);
        wandDefeatsToWin = builder
                .comment("Defeats of its master that win an ordinary wand, before its wood's temperament adjusts it.",
                        "The Elder Wand is always won with one.")
                .defineInRange("wandDefeatsToWin", 1, 1, 5);
        wandNeglectLossMultiplier = builder
                .comment("Multiplies how fast an unused wand's bond cools once its grace period is over. 0 turns",
                        "neglect off. Neglect alone never takes a bond below reluctance.")
                .defineInRange("wandNeglectLossMultiplier", 1.0, 0.0, 5.0);
        wandForeignBackfire = builder
                .comment("If true (as shipped), a wand whose wood turns on a stranger (hawthorn) backfires in a hand",
                        "it does not know. A broken wand always backfires.")
                .define("wandForeignBackfire", true);
    }

    void refresh() {
        Config.enableWandAllegiance = enableWandAllegiance.get();
        Config.wandAffinityStrength = wandAffinityStrength.get().floatValue();
        Config.wandBondGrowthMultiplier = wandBondGrowthMultiplier.get().floatValue();
        Config.wandDefeatsToWin = wandDefeatsToWin.get();
        Config.wandNeglectLossMultiplier = wandNeglectLossMultiplier.get().floatValue();
        Config.wandForeignBackfire = wandForeignBackfire.get();
    }
}
