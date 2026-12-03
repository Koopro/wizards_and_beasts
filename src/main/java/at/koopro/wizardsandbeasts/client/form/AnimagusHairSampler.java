package at.koopro.wizardsandbeasts.client.form;

import at.koopro.wizardsandbeasts.animagus.ritual.AnimagusCoat;
import at.koopro.wizardsandbeasts.network.animagus.AnimagusHairPayloads;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

import java.io.InputStream;

/**
 * Answers the server's question at the Animagus drink: what colour is this player's hair? Read from the top of the
 * head of their own skin (P5c). A downloaded skin lives in a {@link DynamicTexture} that keeps its pixels; a built-in
 * one is read back from the resources. Anything else answers -1, and the server picks a coat on its own.
 */
@NullMarked
public final class AnimagusHairSampler {

    private static final Logger LOGGER = LogUtils.getLogger();

    private AnimagusHairSampler() {}

    public static void answer() {
        LocalPlayer player = Minecraft.getInstance().player;
        int rgb = player == null ? -1 : sample(player.getSkin().body().texturePath());
        ClientPacketDistributor.sendToServer(new AnimagusHairPayloads.Answer(rgb));
    }

    static int sample(Identifier texture) {
        Minecraft mc = Minecraft.getInstance();
        AbstractTexture loaded = mc.getTextureManager().getTexture(texture);
        if (loaded instanceof DynamicTexture dynamic && dynamic.getPixels() != null) {
            NativeImage img = dynamic.getPixels();
            return AnimagusCoat.hairOf(img::getPixel, img.getWidth());
        }
        try (InputStream in = mc.getResourceManager().open(texture); NativeImage img = NativeImage.read(in)) {
            return AnimagusCoat.hairOf(img::getPixel, img.getWidth());
        } catch (Exception e) {
            LOGGER.debug("Animagus hair: could not read skin {}", texture, e);
            return -1;
        }
    }
}
