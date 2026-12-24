package at.koopro.wizardsandbeasts.client.travel;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.network.travel.BusHailC2SPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.lwjgl.glfw.GLFW;

/** Held down ({@code Y}, free in vanilla and in this mod's other binds), the wand hand is out over the kerb. */
@NullMarked
public final class KnightBusKey {

    private static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "travel"));

    public static final KeyMapping HAIL = new KeyMapping(
            "key." + WizardsAndBeastsMod.MODID + ".hail_knight_bus",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, CATEGORY);

    private static boolean out;

    private KnightBusKey() {}

    public static void register(RegisterKeyMappingsEvent event) {
        event.register(HAIL);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            out = false;
            return;
        }
        boolean held = HAIL.isDown() && mc.screen == null;
        if (held != out) {
            out = held;
            ClientPacketDistributor.sendToServer(new BusHailC2SPayload(held));
        }
    }
}
