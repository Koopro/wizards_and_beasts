package at.koopro.wizardsandbeasts.command;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class WizardsAndBeastsCommands {
    private WizardsAndBeastsCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        WandbCommands.register(event);
    }
}
