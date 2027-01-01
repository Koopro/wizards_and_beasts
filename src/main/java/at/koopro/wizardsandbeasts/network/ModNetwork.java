package at.koopro.wizardsandbeasts.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import at.koopro.wizardsandbeasts.network.broom.ModNetworkBroom;
import at.koopro.wizardsandbeasts.network.map.ModNetworkMap;
import at.koopro.wizardsandbeasts.network.currency.ModNetworkVault;
import at.koopro.wizardsandbeasts.network.apparition.ModNetworkAbilities;
import at.koopro.wizardsandbeasts.network.trunk.ModNetworkPocket;
import at.koopro.wizardsandbeasts.network.education.ModNetworkOWLs;
import at.koopro.wizardsandbeasts.network.floo.ModNetworkFloo;
import at.koopro.wizardsandbeasts.network.bloodpact.ModNetworkBloodPact;
import at.koopro.wizardsandbeasts.network.form.ModNetworkForm;
import at.koopro.wizardsandbeasts.network.skill.ModNetworkSkills;
import at.koopro.wizardsandbeasts.network.heritage.ModNetworkType;
import at.koopro.wizardsandbeasts.network.bestiary.ModNetworkBestiary;
import at.koopro.wizardsandbeasts.network.handbook.ModNetworkHandbook;
import at.koopro.wizardsandbeasts.network.bestiary.niffler.ModNetworkNiffler;
import at.koopro.wizardsandbeasts.network.spell.ModNetworkSpells;
import at.koopro.wizardsandbeasts.network.debug.ModNetworkBeamDebug;
import at.koopro.wizardsandbeasts.network.wand.ModNetworkWand;
import at.koopro.wizardsandbeasts.network.character.ModNetworkCharacter;
import at.koopro.wizardsandbeasts.network.stats.ModNetworkStats;
import at.koopro.wizardsandbeasts.network.trinket.ModNetworkTrinkets;
import at.koopro.wizardsandbeasts.network.petrify.ModNetworkPetrify;
import at.koopro.wizardsandbeasts.network.ability.ModNetworkAbilityFramework;
import at.koopro.wizardsandbeasts.network.ministry.ModNetworkMinistry;
import at.koopro.wizardsandbeasts.network.standing.ModNetworkStanding;

public class ModNetwork {

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");

        ModNetworkBroom.register(registrar);
        at.koopro.wizardsandbeasts.network.equipment.OpenWardrobeC2SPayload.register(registrar);
        at.koopro.wizardsandbeasts.network.equipment.WardrobeRenderPayloads.register(registrar);
        at.koopro.wizardsandbeasts.network.equipment.WardrobeOutfitPayloads.register(registrar);
        at.koopro.wizardsandbeasts.network.story.OldTraceS2CPayload.register(registrar);
        ModNetworkMap.register(registrar);
        ModNetworkSpells.register(registrar);
        ModNetworkVault.register(registrar);
        ModNetworkType.register(registrar);
        ModNetworkForm.register(registrar);
        at.koopro.wizardsandbeasts.network.pose.ModNetworkPose.register(registrar);
        ModNetworkAbilities.register(registrar);
        ModNetworkBeamDebug.register(registrar);
        at.koopro.wizardsandbeasts.network.outline.ModNetworkOutline.register(registrar);
        at.koopro.wizardsandbeasts.network.feedback.ModNetworkFeedback.register(registrar);
        ModNetworkSkills.register(registrar);
        ModNetworkWand.register(registrar);
        ModNetworkBestiary.register(registrar);
        at.koopro.wizardsandbeasts.network.animagus.ModNetworkAnimagus.register(registrar);
        ModNetworkHandbook.register(registrar);
        ModNetworkPocket.register(registrar);
        ModNetworkNiffler.register(registrar);
        ModNetworkOWLs.register(registrar);
        at.koopro.wizardsandbeasts.network.career.ModNetworkCareer.register(registrar);
        at.koopro.wizardsandbeasts.network.education.ModNetworkEducation.register(registrar);
        at.koopro.wizardsandbeasts.network.journey.ModNetworkJourney.register(registrar);
        at.koopro.wizardsandbeasts.network.location.ModNetworkLocation.register(registrar);
        at.koopro.wizardsandbeasts.network.companion.ModNetworkCompanion.register(registrar);
        ModNetworkFloo.register(registrar);
        at.koopro.wizardsandbeasts.network.travel.ModNetworkTravel.register(registrar);
        ModNetworkBloodPact.register(registrar);
        ModNetworkAzkaban.register(registrar);
        ModNetworkCharacter.register(registrar);
        ModNetworkStats.register(registrar);
        ModNetworkTrinkets.register(registrar);
        ModNetworkPetrify.register(registrar);
        at.koopro.wizardsandbeasts.network.disguise.ModNetworkDisguise.register(registrar);
        ModNetworkAbilityFramework.register(registrar);
        ModNetworkMinistry.register(registrar);
        ModNetworkStanding.register(registrar);
        at.koopro.wizardsandbeasts.network.module.ModNetworkModules.register(registrar);
        at.koopro.wizardsandbeasts.network.brew.ModNetworkBrew.register(registrar);
        at.koopro.wizardsandbeasts.network.debug.ModNetworkDebugPanel.register(registrar);
        at.koopro.wizardsandbeasts.network.armor.ModNetworkArmor.register(registrar);
        at.koopro.wizardsandbeasts.network.dummy.ModNetworkDummy.register(registrar);
        at.koopro.wizardsandbeasts.network.admin.ModNetworkAdmin.register(registrar);
        at.koopro.wizardsandbeasts.network.visual.ModNetworkVisual.register(registrar);
        at.koopro.wizardsandbeasts.network.creature.ModNetworkCreature.register(registrar);
    }
}
