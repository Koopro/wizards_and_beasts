package at.koopro.wizardsandbeasts.integration.iris;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Asks Iris whether a shader pack is drawing the world.
 *
 * <p>Goes through Iris' published interface ({@code IrisApi}, which Iris keeps stable for other mods) by name, so the
 * mod neither needs Iris to build nor to run. Without Iris the answer is always no.
 */
@NullMarked
public final class ShaderPacks {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String API = "net.irisshaders.iris.api.v0.IrisApi";
    private static @Nullable MethodHandle inUse = find("isShaderPackInUse");
    private static @Nullable MethodHandle shadowPass = find("isRenderingShadowPass");

    private ShaderPacks() {}

    private static @Nullable MethodHandle find(String question) {
        if (!ModList.get().isLoaded("iris")) {
            return null;
        }
        try {
            Class<?> api = Class.forName(API);
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Object iris = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
            return lookup.findVirtual(api, question, MethodType.methodType(boolean.class)).bindTo(iris);
        } catch (Throwable e) {
            LOGGER.warn("Iris is installed, but its interface is not the one this mod knows", e);
            return null;
        }
    }

    /** Whether a shader pack is drawing the world right now. It can change while playing. */
    public static boolean inUse() {
        MethodHandle ask = inUse;
        if (ask == null) {
            return false;
        }
        try {
            return (boolean) ask.invokeExact();
        } catch (Throwable e) {
            LOGGER.warn("Iris does not answer any more", e);
            inUse = null;
            return false;
        }
    }

    /**
     * Whether what is being drawn now is the world as the sun sees it, for the shadows. Everything in it is drawn a
     * second time with other matrices, so nothing may be measured from them.
     */
    public static boolean drawingShadows() {
        MethodHandle ask = shadowPass;
        if (ask == null) {
            return false;
        }
        try {
            return (boolean) ask.invokeExact();
        } catch (Throwable e) {
            LOGGER.warn("Iris does not answer any more", e);
            shadowPass = null;
            return false;
        }
    }
}
