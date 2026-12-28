package at.koopro.wizardsandbeasts;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Casting bounds and server spell rules, refreshed at their respective points in Config.onLoad. */
final class SpellConfig {
    private final ModConfigSpec.DoubleValue spellPowerSoftCapKnee;
    private final ModConfigSpec.DoubleValue spellPowerMaxMultiplier;
    private final ModConfigSpec.DoubleValue spellPowerMinMultiplier;
    private final ModConfigSpec.DoubleValue spellCooldownMinMultiplier;
    private final ModConfigSpec.DoubleValue spellCooldownMaxMultiplier;
    private final ModConfigSpec.DoubleValue spellDamageMultiplier;
    private final ModConfigSpec.DoubleValue spellCooldownMultiplier;
    private final ModConfigSpec.DoubleValue spellRangeMultiplier;
    private final ModConfigSpec.BooleanValue allowUnforgivableCurses;
    private final ModConfigSpec.BooleanValue spellBlockDamage;

    SpellConfig(ModConfigSpec.Builder builder) {
        spellPowerSoftCapKnee = builder
                .comment("Composed spell damage multiplier below which nothing is compressed. Above it, each",
                        "further point of multiplier buys less, approaching spellPowerMaxMultiplier without",
                        "reaching it. See SpellPower.java and DEVELOPER_REFERENCE.md for the formula.")
                .defineInRange("spellPowerSoftCapKnee", 1.5, 0.1, 10.0);
        spellPowerMaxMultiplier = builder
                .comment("Asymptotic ceiling for the composed spell damage multiplier. Must exceed",
                        "spellPowerSoftCapKnee.")
                .defineInRange("spellPowerMaxMultiplier", 3.0, 0.2, 20.0);
        spellPowerMinMultiplier = builder
                .comment("Hard floor for the composed spell damage multiplier, so a stack of penalties cannot",
                        "reduce a cast to nothing. Must not exceed spellPowerSoftCapKnee.")
                .defineInRange("spellPowerMinMultiplier", 0.25, 0.01, 1.0);
        spellCooldownMinMultiplier = builder
                .comment("Hard floor for the composed cooldown multiplier (lower = faster). The anti-spam guard:",
                        "0.25 means a fully-invested caster still waits a quarter of the base cooldown.")
                .defineInRange("spellCooldownMinMultiplier", 0.25, 0.01, 1.0);
        spellCooldownMaxMultiplier = builder
                .comment("Hard ceiling for the composed cooldown multiplier, so a stack of penalties cannot",
                        "lock a spell away for minutes.")
                .defineInRange("spellCooldownMaxMultiplier", 2.0, 1.0, 10.0);
        // ── Server-wide spell rules (administered from the Control Center's Magic and Dark Arts sections) ──
        spellDamageMultiplier = builder
                .comment("Scales every spell's base damage before any caster bonus. 1.0 plays each spell as",
                        "authored; 0 makes spells harmless. Applied to the base, so the spell power soft cap",
                        "and ceiling still bound what bonuses add on top.")
                .defineInRange("spellDamageMultiplier", 1.0, 0.0, 10.0);
        spellCooldownMultiplier = builder
                .comment("Scales every spell's base cooldown. 1.0 is as authored, 0.5 halves every cooldown.",
                        "The cooldown floor (spellCooldownMinMultiplier) still applies to caster bonuses.")
                .defineInRange("spellCooldownMultiplier", 1.0, 0.1, 10.0);
        spellRangeMultiplier = builder
                .comment("Scales the range of every targeted, cone and beam spell. Projectiles are unaffected:",
                        "they fly until they hit something.")
                .defineInRange("spellRangeMultiplier", 1.0, 0.25, 4.0);
        allowUnforgivableCurses = builder
                .comment("If false, every spell the spell law classes as Unforgivable (Avada Kedavra, Crucio,",
                        "Imperio as shipped) is refused at the cast, for everyone. They can still be learned.")
                .define("allowUnforgivableCurses", true);
        spellBlockDamage = builder
                .comment("If false, spell explosions do not break blocks and spells do not set blocks alight.",
                        "Entities are still hurt and ignited. Use on servers where spells must not grief builds.")
                .define("spellBlockDamage", true);
    }

    void refreshBounds() {
        Config.spellPowerSoftCapKnee = spellPowerSoftCapKnee.get().floatValue();
        Config.spellPowerMaxMultiplier = spellPowerMaxMultiplier.get().floatValue();
        Config.spellPowerMinMultiplier = spellPowerMinMultiplier.get().floatValue();
        Config.spellCooldownMinMultiplier = spellCooldownMinMultiplier.get().floatValue();
        Config.spellCooldownMaxMultiplier = spellCooldownMaxMultiplier.get().floatValue();
    }

    void refreshRules() {
        Config.spellDamageMultiplier = spellDamageMultiplier.get().floatValue();
        Config.spellCooldownMultiplier = spellCooldownMultiplier.get().floatValue();
        Config.spellRangeMultiplier = spellRangeMultiplier.get().floatValue();
        Config.allowUnforgivableCurses = allowUnforgivableCurses.get();
        Config.spellBlockDamage = spellBlockDamage.get();
    }
}
