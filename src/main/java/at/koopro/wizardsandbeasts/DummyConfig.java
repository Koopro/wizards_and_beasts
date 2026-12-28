package at.koopro.wizardsandbeasts;

import at.koopro.wizardsandbeasts.Config.DummyDpsMode;
import at.koopro.wizardsandbeasts.Config.DummyNumberMode;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Duelling dummy reports, practice costs and scarecrow behaviour. */
final class DummyConfig {
    private final ModConfigSpec.EnumValue<DummyNumberMode> dummyDamageNumbers;
    private final ModConfigSpec.BooleanValue dummyShowHearts;
    private final ModConfigSpec.EnumValue<DummyDpsMode> dummyDpsMode;
    private final ModConfigSpec.IntValue dummyBoutTimeoutTicks;
    private final ModConfigSpec.IntValue dummyHealth;
    private final ModConfigSpec.IntValue dummyBossHealth;
    private final ModConfigSpec.IntValue dummyArmor;
    private final ModConfigSpec.BooleanValue dummyProtectEquipment;
    private final ModConfigSpec.DoubleValue dummyXpPerDamage;
    private final ModConfigSpec.BooleanValue dummyScarecrow;
    private final ModConfigSpec.IntValue dummyScareRadius;
    private final ModConfigSpec.BooleanValue dummyDecoy;

    DummyConfig(ModConfigSpec.Builder builder) {
        dummyDamageNumbers = builder
                .comment("Who sees the floating damage numbers a duelling dummy throws off.",
                        "SELF shows them only to the wizard who landed the hit; ALL shows every player's",
                        "hits to everyone in range, which is what a practice hall wants. NONE leaves the",
                        "dummy working and silent.")
                .defineEnum("dummyDamageNumbers", DummyNumberMode.SELF);
        dummyShowHearts = builder
                .comment("If true, damage numbers are shown in hearts rather than half-heart points.",
                        "Off by default because every other number the mod prints - spell power, brew",
                        "potency, armour - is in points, and one display in a different unit is worse",
                        "than a slightly less friendly one.")
                .define("dummyShowHearts", false);
        dummyDpsMode = builder
                .comment("How the dummy reports damage per second on the action bar.",
                        "DYNAMIC updates the running average on every hit; ON_RESET prints one summary",
                        "when the bout ends; OFF never reports.")
                .defineEnum("dummyDpsMode", DummyDpsMode.DYNAMIC);
        dummyBoutTimeoutTicks = builder
                .comment("Ticks without a hit before a bout is considered over: the dummy heals back to",
                        "full and the next hit starts a fresh DPS window. Too short and a spell with a",
                        "long cast time reads as two bouts; too long and an abandoned dummy never resets.")
                .defineInRange("dummyBoutTimeoutTicks", 60, 20, 6000);
        dummyHealth = builder
                .comment("Maximum health of a duelling dummy in training mode. It cannot be killed at any",
                        "value - reaching zero resets it - so this only decides how many hits fit in a",
                        "bout before the reset interrupts the reading.")
                .defineInRange("dummyHealth", 200, 1, 1024);
        dummyBossHealth = builder
                .comment("Maximum health while in boss mode, which a dummy enters when given a banner.",
                        "Boss mode also raises a boss bar, so this is the number that bar measures.")
                .defineInRange("dummyBossHealth", 1000, 1, 100000);
        dummyArmor = builder
                .comment("Armour points a bare dummy has before anything is equipped on it. 0 makes the",
                        "dummy a plain damage readout; raise it to practise against a target that soaks.",
                        "Armour from robes actually hung on the dummy is added on top of this.")
                .defineInRange("dummyArmor", 0, 0, 30);
        dummyProtectEquipment = builder
                .comment("If true, wands and weapons take no durability damage from hitting a dummy.",
                        "On by default: an hour of practice should not cost a wand.")
                .define("dummyProtectEquipment", true);
        dummyXpPerDamage = builder
                .comment("Experience orbs dropped per point of damage dealt to a dummy. 0 disables it.",
                        "Deliberately off by default - a dummy that pays out turns practice into a grind.")
                .defineInRange("dummyXpPerDamage", 0.0, 0.0, 10.0);
        dummyScarecrow = builder
                .comment("If true, a dummy wearing a carved pumpkin keeps animals away and suppresses",
                        "hostile spawns around itself.")
                .define("dummyScarecrow", true);
        dummyScareRadius = builder
                .comment("Radius in blocks of the scarecrow effect. Ignored when dummyScarecrow is false.")
                .defineInRange("dummyScareRadius", 12, 1, 64);
        dummyDecoy = builder
                .comment("If true, a dummy wearing a player head draws hostile mobs onto itself.",
                        "Off by default: a decoy that works is a wall against every raid the server has,",
                        "and that is a decision an operator should make on purpose.")
                .define("dummyDecoy", false);
    }

    void refresh() {
        Config.dummyDamageNumbers = dummyDamageNumbers.get();
        Config.dummyShowHearts = dummyShowHearts.get();
        Config.dummyDpsMode = dummyDpsMode.get();
        Config.dummyBoutTimeoutTicks = dummyBoutTimeoutTicks.get();
        Config.dummyHealth = dummyHealth.get();
        Config.dummyBossHealth = dummyBossHealth.get();
        Config.dummyArmor = dummyArmor.get();
        Config.dummyProtectEquipment = dummyProtectEquipment.get();
        Config.dummyXpPerDamage = dummyXpPerDamage.get();
        Config.dummyScarecrow = dummyScarecrow.get();
        Config.dummyScareRadius = dummyScareRadius.get();
        Config.dummyDecoy = dummyDecoy.get();
    }
}
