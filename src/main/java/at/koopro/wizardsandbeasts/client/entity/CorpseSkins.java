package at.koopro.wizardsandbeasts.client.entity;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.disguise.DisguiseRenderHandler;
import at.koopro.wizardsandbeasts.entity.inferius.CorpseSkin;
import at.koopro.wizardsandbeasts.entity.inferius.InferiusEntity;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The corpse texture of an Inferius, made from the dead player's own skin on this client.
 *
 * <p>The skin comes the way a disguise's does ({@link DisguiseRenderHandler#skinOf}): the server names a player, the
 * client looks them up. While that is under way the default skin stands in, and since results are kept per source
 * texture, the real one takes over by itself once it has arrived. A body that was never a player's wears the default
 * skin its own id falls on, so a cave full of them is not one man many times.
 *
 * <p>Render thread only. Everything made here is released when the player leaves the world.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class CorpseSkins {

    public record Corpse(Identifier texture, boolean slim) {}

    private static final Logger LOGGER = LogUtils.getLogger();

    /** By source skin; empty when it could not be read, so a broken one is tried once and not every frame. */
    private static final Map<Identifier, Optional<Corpse>> MADE = new HashMap<>();
    private static int counter;

    private CorpseSkins() {}

    /** @return the corpse of whoever this was, or {@code null} to draw the rig's own texture */
    static @Nullable Corpse of(InferiusEntity inferius) {
        UUID owner = inferius.corpseOf();
        PlayerSkin skin = owner == null ? DefaultPlayerSkin.get(inferius.getUUID())
                : DisguiseRenderHandler.skinOf(owner, inferius.corpseName());
        return MADE.computeIfAbsent(skin.body().texturePath(),
                source -> Optional.ofNullable(make(source, skin.model() == PlayerModelType.SLIM))).orElse(null);
    }

    private static @Nullable Corpse make(Identifier source, boolean slim) {
        int[] pixels = read(source);
        if (pixels == null) {
            return null;
        }
        int[] dead = CorpseSkin.corpse(pixels, slim);
        NativeImage image = new NativeImage(CorpseSkin.SIZE, CorpseSkin.SIZE, true);
        for (int i = 0; i < dead.length; i++) {
            image.setPixel(i % CorpseSkin.SIZE, i / CorpseSkin.SIZE, dead[i]);
        }
        Identifier id = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "dynamic/corpse/" + counter++);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "corpse of " + source, image));
        return new Corpse(id, slim);
    }

    /** A downloaded skin still holds its pixels; a built-in one is read back from the resources. */
    private static int @Nullable [] read(Identifier source) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getTextureManager().getTexture(source) instanceof DynamicTexture dynamic && dynamic.getPixels() != null) {
            return sheet(dynamic.getPixels());
        }
        try (InputStream in = mc.getResourceManager().open(source); NativeImage image = NativeImage.read(in)) {
            return sheet(image);
        } catch (IOException | RuntimeException unreadable) {
            LOGGER.debug("No corpse can be made of skin {}", source, unreadable);
            return null;
        }
    }

    /** The skin at 64x64; a resource pack may ship its default skins larger. */
    private static int[] sheet(NativeImage image) {
        int size = CorpseSkin.SIZE;
        int[] pixels = new int[size * size];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = image.getPixel(i % size * image.getWidth() / size, i / size * image.getHeight() / size);
        }
        return pixels;
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        MADE.values().forEach(made -> made.ifPresent(
                corpse -> Minecraft.getInstance().getTextureManager().release(corpse.texture())));
        MADE.clear();
    }
}
