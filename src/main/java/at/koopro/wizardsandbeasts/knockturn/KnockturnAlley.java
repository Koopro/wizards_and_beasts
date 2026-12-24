package at.koopro.wizardsandbeasts.knockturn;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.diagon.DiagonAlley;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Knockturn Alley's people in the pocket that holds Diagon Alley ("a dingy alleyway that seemed to be made up entirely of
 * shops devoted to the Dark Arts", <i>Chamber of Secrets</i> ch. 4). The clock is the Overworld's; the pocket has none.
 * Looked at once a second, and only while somebody is in the pocket.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class KnockturnAlley {

    /** The one place all of them keep ({@code locations/knockturn_alley.json}). */
    public static final Identifier LOCATION = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "knockturn_alley");
    private static final int LOOK_TICKS = 20;

    private static @Nullable KnockturnPeople people;

    private KnockturnAlley() {}

    /** The shift the world's clock is in. */
    public static KnockturnShifts.Shift shift(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return KnockturnShifts.at(overworld.getSeed(), overworld.getDayTime());
    }

    public static boolean open() {
        return ModuleManager.isEnabled(Module.SETTLEMENTS) && ModuleManager.isEnabled(Module.MINISTRY);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % LOOK_TICKS != 0) {
            return;
        }
        ServerLevel pocket = server.getLevel(DiagonAlley.LEVEL);
        if (pocket == null || pocket.players().isEmpty()) {
            return;
        }
        if (people == null) {
            people = new KnockturnPeople(pocket, DiagonAlley.ORIGIN);
        }
        if (open()) {
            people.settle(shift(server));
        } else {
            people.clear();
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        if (people != null) {
            people.close();
            people = null;
        }
    }
}
