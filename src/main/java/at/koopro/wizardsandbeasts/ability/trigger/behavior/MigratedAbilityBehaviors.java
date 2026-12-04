package at.koopro.wizardsandbeasts.ability.trigger.behavior;

import at.koopro.wizardsandbeasts.ability.AbilityIds;
import at.koopro.wizardsandbeasts.ability.AnimagusAbilityService;
import at.koopro.wizardsandbeasts.ability.trigger.AbilityBehaviors;
import at.koopro.wizardsandbeasts.heritage.obscurial.ObscurialAbility;
import at.koopro.wizardsandbeasts.heritage.obscurial.ObscurialServerLogic;
import at.koopro.wizardsandbeasts.heritage.veela.VeelaAllure;
import org.jspecify.annotations.NullMarked;

/**
 * One-time wiring for every ability migrated off a dedicated keybind onto the wheel. Called once from the
 * mod constructor, alongside {@code AbilityDebugBehaviors.bootstrap()}.
 */
@NullMarked
public final class MigratedAbilityBehaviors {

    private MigratedAbilityBehaviors() {}

    public static void bootstrap() {
        AbilityBehaviors.register(AbilityIds.APPARITION, ApparitionAbilityBehavior.INSTANCE);
        AbilityBehaviors.register(AbilityIds.APPARITION_TRAVEL, ApparitionTravelAbilityBehavior.INSTANCE);
        AbilityBehaviors.register(AbilityIds.LEGILIMENCY, LegilimencyAbilityBehavior.INSTANCE);
        AbilityBehaviors.register(AbilityIds.ANIMAGUS_FORM, AnimagusFormAbilityBehavior.INSTANCE);
        AbilityBehaviors.register(AbilityIds.ANIMAGUS_BEAST_ABILITY,
                new SimpleAbilityBehavior(AnimagusAbilityService::useActive));
        AbilityBehaviors.register(AbilityIds.OBSCURIAL_FORM, ObscurialFormAbilityBehavior.INSTANCE);
        AbilityBehaviors.register(AbilityIds.VEELA_FORM, HeritageFormAbilityBehavior.VEELA);
        AbilityBehaviors.register(AbilityIds.VAMPIRE_FORM, VampireBatAbilityBehavior.INSTANCE);
        AbilityBehaviors.register(AbilityIds.VEELA_ALLURE,
                new SimpleAbilityBehavior(VeelaAllure::allure));
        AbilityBehaviors.register(AbilityIds.METAMORPH_HAIR,
                new SimpleAbilityBehavior(at.koopro.wizardsandbeasts.heritage.identity.Metamorphmagus::cycle));
        // House-elf arts: a miss (nothing looked at, nothing raw to cook, no elf to call) spends no cooldown.
        AbilityBehaviors.register(AbilityIds.ELF_SNAP, new at.koopro.wizardsandbeasts.ability.trigger.AbilityBehavior() {
            @Override
            public boolean onActivate(net.minecraft.server.level.ServerPlayer player, at.koopro.wizardsandbeasts.ability.def.AbilityDefinition def) {
                return at.koopro.wizardsandbeasts.heritage.elf.ElfMagic.snap(player);
            }
        });
        AbilityBehaviors.register(AbilityIds.ELF_KITCHEN, new at.koopro.wizardsandbeasts.ability.trigger.AbilityBehavior() {
            @Override
            public boolean onActivate(net.minecraft.server.level.ServerPlayer player, at.koopro.wizardsandbeasts.ability.def.AbilityDefinition def) {
                return at.koopro.wizardsandbeasts.heritage.elf.ElfMagic.kitchen(player) > 0;
            }
        });
        AbilityBehaviors.register(AbilityIds.STAR_READING, new at.koopro.wizardsandbeasts.ability.trigger.AbilityBehavior() {
            @Override
            public boolean onActivate(net.minecraft.server.level.ServerPlayer player, at.koopro.wizardsandbeasts.ability.def.AbilityDefinition def) {
                return at.koopro.wizardsandbeasts.heritage.centaur.StarReading.readAloud(player);
            }
        });
        AbilityBehaviors.register(AbilityIds.CALL_HOUSE_ELF, new at.koopro.wizardsandbeasts.ability.trigger.AbilityBehavior() {
            @Override
            public boolean onActivate(net.minecraft.server.level.ServerPlayer player, at.koopro.wizardsandbeasts.ability.def.AbilityDefinition def) {
                return at.koopro.wizardsandbeasts.heritage.elf.HouseElfBond.call(player) > 0;
            }
        });
        AbilityBehaviors.register(AbilityIds.OBSCURIAL_STRESS_VENT,
                new SimpleAbilityBehavior(ObscurialServerLogic::stressVent));
        AbilityBehaviors.register(AbilityIds.OBSCURUS_SURGE,
                new SimpleAbilityBehavior(player -> ObscurialServerLogic.useAbility(player, ObscurialAbility.SURGE.spellId())));
        AbilityBehaviors.register(AbilityIds.OBSCURUS_GRASP,
                new SimpleAbilityBehavior(player -> ObscurialServerLogic.useAbility(player, ObscurialAbility.GRASP.spellId())));
    }
}
