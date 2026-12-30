package at.koopro.wizardsandbeasts.ministry.building;

import at.koopro.wizardsandbeasts.ministry.building.blueprint.MinistryBlueprint;
import at.koopro.wizardsandbeasts.ministry.law.TraceService;
import at.koopro.wizardsandbeasts.ministry.trace.CaseStage;
import at.koopro.wizardsandbeasts.ministry.trace.EvidenceRules;
import at.koopro.wizardsandbeasts.ministry.trace.Incident;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryCaseData;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace;
import at.koopro.wizardsandbeasts.ministry.trace.OpenCase;
import at.koopro.wizardsandbeasts.network.ministry.CourtOpenS2CPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;

/**
 * Courtroom Ten, where a summons is answered. The hearing itself is {@code MinistryTrace.answer}; this says who may be
 * heard and puts the question. A summons is a summons to a place: a wizard answers it here and not from their bed.
 */
@NullMarked
public final class Courtroom {

    private static final String KEY = "ministry.wizards_and_beasts.court.";

    private Courtroom() {}

    /** Whether somebody stands (or sits) in Courtroom Ten. */
    public static boolean isIn(ServerPlayer wizard) {
        MinistryBlueprint.Spot dock = MinistryBuilding.blueprint().spot("dock");
        return wizard.level().dimension() == MinistryBuilding.LEVEL
                && Math.abs(wizard.getX() - dock.x()) <= 23 && Math.abs(wizard.getZ() - 18.5) <= 11
                && wizard.getY() < dock.y() + 10;
    }

    /**
     * Whether a wizard may answer their case where they are. A summons still running is answered in the courtroom. Once it
     * has lapsed a wizard may give themselves up anywhere, and in a world without the building (its dimension is missing)
     * there is nowhere to go, so anywhere will do.
     */
    public static boolean mayAnswer(ServerPlayer wizard) {
        var server = wizard.level().getServer();
        return isIn(wizard) || server.getLevel(MinistryBuilding.LEVEL) == null
                || MinistryCaseData.get(server).dossier(wizard.getUUID()).openCase()
                        .filter(open -> open.stage() == CaseStage.SUMMONED).isEmpty();
    }

    /** Somebody sat down in the chained chair. */
    static void callToOrder(ServerPlayer accused) {
        if (!isIn(accused) || !TraceService.isActive()) {
            return;
        }
        var open = MinistryCaseData.get(accused.level().getServer()).dossier(accused.getUUID()).openCase();
        if (open.isEmpty() || open.get().stage() == CaseStage.INVESTIGATING) {
            accused.sendSystemMessage(Component.translatable(KEY + (open.isEmpty() ? "nothing" : "not_yet"))
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        accused.sendSystemMessage(Component.translatable(KEY + "charge", accused.getDisplayName()).withStyle(ChatFormatting.GOLD));
        accused.sendSystemMessage(Component.empty().append(plea("contest", ChatFormatting.AQUA)).append("   ")
                .append(plea("guilty", ChatFormatting.RED)));
        // The chair faces the bench, whichever way its sitter came to it.
        accused.forceSetRotation(MinistryBuilding.blueprint().spot("dock").yaw(), false, -6.0f, false);
        // The lines above stay as the way back to the question for whoever closes the sheet to look around.
        PacketDistributor.sendToPlayer(accused, new CourtOpenS2CPayload(charges(accused, open.get())));
    }

    /** The charges as the court reads them out, the newest first where there are too many. */
    static List<CourtOpenS2CPayload.Charge> charges(ServerPlayer accused, OpenCase open) {
        MinistryCaseData data = MinistryCaseData.get(accused.level().getServer());
        List<CourtOpenS2CPayload.Charge> out = new ArrayList<>();
        for (long id : open.incidents().reversed()) {
            Incident incident = data.incident(id);
            if (incident == null || out.size() >= CourtOpenS2CPayload.MAX_CHARGES) {
                continue;
            }
            int muggles = incident.muggleWitnesses();
            Component act = Component.translatable(KEY + (muggles > 1 ? "act.muggles" : muggles == 1 ? "act.muggle" : "act"),
                    MinistryTrace.spellName(incident.spellId()), muggles);
            boolean proven = data.evidence(id).isEmpty() && incident.attributed()
                    || EvidenceRules.meetsStandard(data.strength(id), incident.legalClass(), 0);
            out.add(new CourtOpenS2CPayload.Charge(act, proven));
        }
        return out;
    }

    private static MutableComponent plea(String plea, ChatFormatting colour) {
        return Component.translatable(KEY + "plead." + plea).withStyle(style -> style.withColor(colour).withUnderlined(true)
                .withClickEvent(new ClickEvent.RunCommand("/wandb ministry summons answer " + plea)));
    }
}
