package at.koopro.wizardsandbeasts.ministry.building;

import at.koopro.wizardsandbeasts.ministry.building.blueprint.MinistryBlueprint;
import at.koopro.wizardsandbeasts.ministry.law.TraceService;
import at.koopro.wizardsandbeasts.ministry.trace.CaseStage;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryCaseData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;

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
    }

    private static MutableComponent plea(String plea, ChatFormatting colour) {
        return Component.translatable(KEY + "plead." + plea).withStyle(style -> style.withColor(colour).withUnderlined(true)
                .withClickEvent(new ClickEvent.RunCommand("/wandb ministry summons answer " + plea)));
    }
}
