package at.koopro.wizardsandbeasts.client.handbook;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.handbook.HandbookBook;
import at.koopro.wizardsandbeasts.handbook.HandbookEntry;
import at.koopro.wizardsandbeasts.handbook.HandbookRecipes;
import at.koopro.wizardsandbeasts.handbook.PlayerHandbookData;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.network.handbook.HandbookActionC2SPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * This client's side of the reader's handbook: the progress the server last sent, the place they last stopped
 * reading, and the two things a reader can tell the server (an entry read, a ribbon laid or lifted).
 *
 * <p>Reading and ribbons are applied here at once and sent on; the server's answer replaces them a moment later.
 * The server decides, so a refused change simply comes back undone.
 */
@NullMarked
public final class HandbookClient {

    private static volatile PlayerHandbookData progress = PlayerHandbookData.EMPTY;
    private static @Nullable Identifier lastRead;
    private static volatile Map<Identifier, HandbookRecipes.Sketch> recipes = Map.of();

    private HandbookClient() {}

    public static PlayerHandbookData progress() {
        return progress;
    }

    /** The recipe a page names, as the server sketched it. */
    public static Optional<HandbookRecipes.Sketch> recipe(Identifier id) {
        return Optional.ofNullable(recipes.get(id));
    }

    public static void acceptRecipes(Map<Identifier, HandbookRecipes.Sketch> sketches) {
        recipes = Map.copyOf(sketches);
    }

    public static Optional<Identifier> lastRead() {
        return Optional.ofNullable(lastRead);
    }

    /** The server's word on this reader's progress, with the entries it has just opened to them. */
    public static void accept(PlayerHandbookData data, List<Identifier> announce) {
        progress = data;
        if (announce.isEmpty() || !ModuleManager.isEnabled(Module.HANDBOOK)) {
            return;
        }
        HandbookBook book = HandbookBook.client();
        List<HandbookEntry> opened = new ArrayList<>();
        for (Identifier id : announce) {
            book.entry(id).ifPresent(opened::add);
        }
        if (opened.isEmpty()) {
            return;
        }
        Component line = opened.size() == 1
                ? Component.translatable("gui.wizards_and_beasts.handbook.memo.one", Component.translatable(opened.getFirst().title()))
                : Component.translatable("gui.wizards_and_beasts.handbook.memo.many", opened.size());
        Minecraft mc = Minecraft.getInstance();
        mc.getToastManager().addToast(new HandbookMemoToast(line, opened.getFirst().icon()));
    }

    /** The reader opened {@code entry}. */
    public static void read(HandbookEntry entry) {
        lastRead = entry.id();
        if (!progress.hasRead(entry.id()) && progress.canRead(entry)) {
            progress = progress.withRead(entry.id());
            ClientPacketDistributor.sendToServer(new HandbookActionC2SPayload(HandbookActionC2SPayload.Action.READ, entry.id()));
        }
    }

    /** Lays a ribbon in {@code entry}, or lifts it. */
    public static void toggleRibbon(HandbookEntry entry) {
        if (!progress.canRead(entry)) {
            return;
        }
        progress = progress.toggleBookmark(entry.id());
        ClientPacketDistributor.sendToServer(new HandbookActionC2SPayload(HandbookActionC2SPayload.Action.BOOKMARK, entry.id()));
    }

    /** Clears what this client holds when it leaves a world: progress is per world. */
    public static void reset() {
        progress = PlayerHandbookData.EMPTY;
        lastRead = null;
    }

    @EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
    public static final class Lifecycle {
        private Lifecycle() {}

        @SubscribeEvent
        public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
            reset();
        }
    }
}
