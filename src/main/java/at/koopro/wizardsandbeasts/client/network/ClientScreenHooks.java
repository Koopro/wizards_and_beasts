package at.koopro.wizardsandbeasts.client.network;

import at.koopro.wizardsandbeasts.client.floo.gui.FlooNetworkScreen;
import at.koopro.wizardsandbeasts.client.bestiary.gui.BestiaryScreen;
import at.koopro.wizardsandbeasts.client.handbook.HandbookScreen;
import at.koopro.wizardsandbeasts.client.gui.character.CharacterSheetScreen;
import at.koopro.wizardsandbeasts.client.currency.gui.GringottsScreen;
import at.koopro.wizardsandbeasts.client.heritage.gui.HeritageSelectionScreen;
import at.koopro.wizardsandbeasts.client.trinket.gui.DiaryPossessionScreen;
import at.koopro.wizardsandbeasts.client.trinket.gui.DiaryWriteScreen;
import at.koopro.wizardsandbeasts.client.trinket.gui.MirrorCallScreen;
import at.koopro.wizardsandbeasts.client.trinket.gui.MirrorViewScreen;
import at.koopro.wizardsandbeasts.client.trinket.gui.PensieveScreen;
import at.koopro.wizardsandbeasts.floo.FlooDestinationDto;
import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.UUID;

public final class ClientScreenHooks {
    private ClientScreenHooks() {
    }

    /** Opens the Floo network screen. Reflectively invoked from common code via
     *  {@link at.koopro.wizardsandbeasts.network.ClientScreenHooksInvoker}, so the
     *  {@code FlooNetworkScreen} reference never loads server-side. */
    public static void openFlooNetworkScreen(List<FlooDestinationDto> destinations,
                                             String originAddress) {
        Minecraft.getInstance().setScreen(
                new FlooNetworkScreen(destinations, originAddress));
    }

    /** Opens the Ministry registration form. Reflectively invoked, like the network screen. */
    public static void openFlooRegistrationScreen(net.minecraft.core.BlockPos hearthPos,
                                                   String currentAddress, int feeKnuts) {
        Minecraft.getInstance().setScreen(
                new at.koopro.wizardsandbeasts.client.floo.gui.FlooRegistrationScreen(
                        hearthPos, currentAddress, feeKnuts));
    }

    /**
     * Opens the counter -- or, when it is already open, leaves it be: the server sends this after every
     * vault action, and the screen reads the synced vault live. Replacing it each time reset the chosen
     * amount, the tab and keyboard focus on every click.
     */
    public static void openGringottsScreen() {
        if (Minecraft.getInstance().screen instanceof GringottsScreen) {
            return;
        }
        Minecraft.getInstance().setScreen(new GringottsScreen());
    }

    /** Editor for the beam system. */
    public static void openBeamStyleScreen() {
        Minecraft.getInstance().setScreen(
                new at.koopro.wizardsandbeasts.client.spell.gui.BeamStyleScreen());
    }

    public static void openHeritageSelectionScreen() {
        Minecraft.getInstance().setScreen(new HeritageSelectionScreen());
    }

    public static void openBestiaryScreen() {
        Minecraft.getInstance().setScreen(new BestiaryScreen());
    }

    public static void openHandbookScreen() {
        Minecraft.getInstance().setScreen(new HandbookScreen());
    }

    public static void openCharacterSheetScreen() {
        Minecraft.getInstance().setScreen(new CharacterSheetScreen());
    }

    public static void openLicenceScreen(boolean offHand) {
        Minecraft.getInstance().setScreen(
                new at.koopro.wizardsandbeasts.client.ministry.gui.MinistryLicenceScreen(offHand));
    }

    public static void openCourtScreen(at.koopro.wizardsandbeasts.network.ministry.CourtOpenS2CPayload court) {
        Minecraft.getInstance().setScreen(new at.koopro.wizardsandbeasts.client.ministry.gui.CourtScreen(court));
    }

    public static void openLiftScreen() {
        Minecraft.getInstance().setScreen(new at.koopro.wizardsandbeasts.client.ministry.gui.LiftScreen());
    }

    public static void openTelephoneScreen(net.minecraft.core.BlockPos box) {
        Minecraft.getInstance().setScreen(new at.koopro.wizardsandbeasts.client.ministry.gui.TelephoneScreen(box));
    }

    /** The box in the Atrium closes its door; the server sends its rider up a moment later. */
    public static void openBoxDepartureScreen() {
        Minecraft.getInstance().setScreen(
                new at.koopro.wizardsandbeasts.client.ministry.gui.BoxDepartureScreen(false, () -> {}));
    }

    /** The Knight Bus: the board closes, the ride is dark, the ride is over. */
    public static void showBusRide(at.koopro.wizardsandbeasts.network.travel.BusRideS2CPayload.Part part) {
        at.koopro.wizardsandbeasts.client.travel.KnightBusScreen.show(part);
    }

    /** Snatchers have the player, or the player comes to in their camp. */
    public static void showCarriedOff(boolean waking) {
        at.koopro.wizardsandbeasts.client.snatcher.CarriedOffScreen.show(waking);
    }

    public static void openErisedScreen(at.koopro.wizardsandbeasts.artefact.erised.ErisedVisionS2CPayload vision) {
        Minecraft.getInstance().setScreen(new at.koopro.wizardsandbeasts.client.artefact.ErisedScreen(vision));
    }

    /** Opens the Pensieve, or shows an open one what has changed in it. */
    public static void openPensieveScreen(at.koopro.wizardsandbeasts.network.trinket.PensieveOpenS2CPayload view) {
        if (Minecraft.getInstance().screen instanceof PensieveScreen open) {
            open.show(view);
            return;
        }
        Minecraft.getInstance().setScreen(new PensieveScreen(view));
    }

    public static void openMirrorCallScreen(UUID pairId, String twin) {
        Minecraft.getInstance().setScreen(new MirrorCallScreen(pairId, twin));
    }

    public static void hearMirror(String text, boolean own) {
        MirrorViewScreen.hear(text, own);
    }

    public static void openMirrorViewScreen(UUID otherUuid, String otherName) {
        Minecraft.getInstance().setScreen(new MirrorViewScreen(otherUuid, otherName));
    }

    public static void updateMirrorPresence(float yaw, float pitch) {
        MirrorViewScreen.updatePresence(yaw, pitch);
    }

    public static void closeMirror(String reason) {
        MirrorViewScreen.closeFromServer(reason);
    }

    public static void openDiaryWriteScreen() {
        Minecraft.getInstance().setScreen(new DiaryWriteScreen());
    }

    public static void openSortingScreen(at.koopro.wizardsandbeasts.house.SortingOfferS2CPayload offer) {
        Minecraft.getInstance().setScreen(new at.koopro.wizardsandbeasts.client.house.SortingScreen(offer));
    }

    public static void openHowlerWriteScreen() {
        Minecraft.getInstance().setScreen(new at.koopro.wizardsandbeasts.client.trinket.gui.HowlerWriteScreen());
    }

    public static void appendDiaryReply(net.minecraft.network.chat.Component line, int tier) {
        DiaryWriteScreen.appendReply(line, tier);
    }

    public static void openDiaryPossession(net.minecraft.network.chat.Component line) {
        Minecraft.getInstance().setScreen(new DiaryPossessionScreen(line));
    }
}
