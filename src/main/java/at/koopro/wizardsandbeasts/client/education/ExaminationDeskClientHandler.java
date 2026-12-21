package at.koopro.wizardsandbeasts.client.education;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.block.ExaminationDeskBlock;
import at.koopro.wizardsandbeasts.client.education.gui.OWLExamScreen;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class ExaminationDeskClientHandler {

    private ExaminationDeskClientHandler() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ExaminationDeskBlock.onClientInteract = ExaminationDeskClientHandler::openDeskScreen;
    }

    /** The desk screen in every state: the server's view decides whether it shows a sitting, results or buttons. */
    public static void openDeskScreen() {
        Minecraft.getInstance().setScreen(new OWLExamScreen());
    }
}
