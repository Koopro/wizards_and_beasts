package at.koopro.wizardsandbeasts.azkaban.inmate;

import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSite;
import at.koopro.wizardsandbeasts.azkaban.prison.SentenceRules;
import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.AzkabanBlueprint;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryCaseData;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace;
import at.koopro.wizardsandbeasts.ministry.trace.NpcCase;
import at.koopro.wizardsandbeasts.ministry.trace.NpcCaseRules;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.street.Shifts;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** What Azkaban's prisoners say that depends on the prison, the week or the Auror Office. */
@NullMarked
public final class InmateTalk {

    static final String KEY = "inmate.wizards_and_beasts.";
    private static final String BEARING = "ministry.wizards_and_beasts.casework.bearing.";
    /** She has it from others, and others round. */
    private static final int ROUND = 50;

    private InmateTalk() {}

    /** The answer to a topic whose reply is not always the same, or null for the one in the role's file. */
    public static @Nullable Component answer(SettlementNpcEntity npc, String topic) {
        MinecraftServer server = npc.level().getServer();
        int cell = topic.equals("story") && InmatePeople.is(npc) ? InmatePeople.cellOf(npc) : -1;
        AzkabanSite site = cell < 0 || server == null ? null : AzkabanSite.built(server);
        return site == null ? null : Component.translatable(KEY + "story." + Inmates.story(InmatePeople.seed(server, site),
                cell, Inmates.week(Shifts.now(server))));
    }

    /** {@code player} has asked about {@code topic}: the Death Eater, asked about her friends, gives one of them away. */
    public static void asked(SettlementNpcEntity npc, ServerPlayer player, String topic) {
        if (!topic.equals("friends") || !npc.roleId().endsWith(":" + Inmates.MAD) || !ModuleManager.isEnabled(Module.MINISTRY)) {
            return;
        }
        InmateRecord record = player.getData(ModAttachments.INMATES.get());
        MinecraftServer server = player.level().getServer();
        long now = MinistryTrace.now(server);
        for (NpcCase posted : MinistryCaseData.get(server).npcCases()) {
            if (posted.aurorAt(now).isEmpty() && !posted.identified() && !record.betrayed().contains(posted.id())
                    && posted.dimension().equals(npc.level().dimension().identifier())) {
                player.setData(ModAttachments.INMATES.get(), record.heardOf(posted.id()));
                npc.say(player, hideout(npc.blockPosition(), posted.hideout()));
                return;
            }
        }
    }

    static Component hideout(BlockPos here, BlockPos there) {
        int dx = there.getX() - here.getX();
        int dz = there.getZ() - here.getZ();
        return Component.translatable(KEY + "betrays", Component.translatable(BEARING + NpcCaseRules.bearing(dx, dz)),
                Math.max(1L, Math.round(Math.hypot(dx, dz) / ROUND)) * ROUND);
    }

    // ---- what the old one knows

    /** Everything there is to know in this prison. */
    static List<Inmates.Truth> known(AzkabanSite site) {
        List<Inmates.Truth> known = new ArrayList<>(List.of(Inmates.Truth.values()));
        if (site.chests().isEmpty()) {
            known.remove(Inmates.Truth.CHEST);
        }
        return known;
    }

    static Component truth(MinecraftServer server, AzkabanSite site, int cell) {
        long day = day(server);
        long seed = InmatePeople.seed(server, site);
        return truth(site, Inmates.truth(seed, cell, day, known(site)), Math.floorMod(day, 1024));
    }

    static Component truth(AzkabanSite site, Inmates.Truth truth, int pick) {
        return switch (truth) {
            case HINGE -> Component.translatable(KEY + "truth.hinge", SentenceRules.HEARING);
            case PASSAGE -> {
                Vec3 shaft = site.shaft();
                yield Component.translatable(KEY + "truth.passage", Component.translatable(BEARING + NpcCaseRules.bearing(
                        (int) (site.caveMouth().getX() - shaft.x), (int) (site.caveMouth().getZ() - shaft.z))));
            }
            case GATE -> Component.translatable(KEY + "truth.gate", SentenceRules.clock(SentenceRules.ALARM_TICKS));
            case CHEST -> {
                AzkabanBlueprint.ChestRoom chest = site.chests().get(pick % site.chests().size());
                yield Component.translatable(KEY + "truth.chest", Component.translatable(KEY + "room." + chest.room()),
                        Component.translatable(BEARING + NpcCaseRules.bearing(chest.east(), chest.south())));
            }
        };
    }

    static long day(MinecraftServer server) {
        return Math.floorDiv(server.overworld().getGameTime(), 24000L);
    }
}
