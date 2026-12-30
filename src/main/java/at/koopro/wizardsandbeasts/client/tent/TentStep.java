package at.koopro.wizardsandbeasts.client.tent;

import at.koopro.wizardsandbeasts.Config;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.registry.ModDimensions;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionTransitionScreenEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The moment of stepping through. The game needs a few ticks to have the other place on the screen and shows its loading
 * screen meanwhile; here the last picture from before the step stays up instead, which already showed the other side.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class TentStep {

    private static final Identifier FRAME = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "dynamic/tent_step");
    /** The game's own way to draw a picture leaves out what has no opacity, and the world on the screen has none. */
    private static final RenderPipeline PIPELINE = RenderPipelines.GUI_OPAQUE_TEXTURED_BACKGROUND.toBuilder()
            .withLocation(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "pipeline/tent_step"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "core/tent_step"))
            .build();
    /** How old the kept picture may be to be taken for the last one. */
    private static final long FRESH_MS = 1000L;
    /** How long to wait for the country outside to be there, at most. */
    private static final long PATIENCE_MS = 1500L;

    private static @Nullable Kept kept;
    private static long keptAt;

    private TentStep() {}

    @SubscribeEvent
    public static void onRegisterPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
    }

    @SubscribeEvent
    public static void onRegisterScreens(RegisterDimensionTransitionScreenEvent event) {
        event.registerIncomingEffect(ModDimensions.EXTENSION_REALM, TentStep::screen);
        event.registerOutgoingEffect(ModDimensions.EXTENSION_REALM, TentStep::screen);
    }

    private static LevelLoadingScreen screen(LevelLoadTracker tracker, LevelLoadingScreen.Reason reason) {
        return Config.showTentInterior && kept != null && Util.getMillis() - keptAt < FRESH_MS
                ? new Screen(tracker, reason) : new LevelLoadingScreen(tracker, reason);
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen instanceof LevelLoadingScreen || !Config.showTentInterior
                || !TentViews.atDoor(mc.level, mc.gameRenderer.getMainCamera().position())) {
            return;
        }
        RenderTarget main = mc.getMainRenderTarget();
        if (kept == null) {
            kept = new Kept();
            mc.getTextureManager().register(FRAME, kept);
        }
        kept.take(main);
        keptAt = Util.getMillis();
    }

    private static final class Kept extends AbstractTexture {
        private @Nullable RenderTarget target;

        void take(RenderTarget main) {
            if (target == null) {
                target = new TextureTarget("Tent step", main.width, main.height, false);
            } else if (target.width != main.width || target.height != main.height) {
                target.resize(main.width, main.height);
            }
            texture = target.getColorTexture();
            textureView = target.getColorTextureView();
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
            RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
                    main.getColorTexture(), target.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height);
        }

        @Override
        public void close() {
            // The target owns the texture.
            texture = null;
            textureView = null;
            if (target != null) {
                target.destroyBuffers();
                target = null;
            }
        }
    }

    private static final class Screen extends LevelLoadingScreen {
        private final long since = Util.getMillis();
        private LevelLoadTracker tracker;

        Screen(LevelLoadTracker tracker, Reason reason) {
            super(tracker, reason);
            this.tracker = tracker;
        }

        @Override
        public void update(LevelLoadTracker tracker, Reason reason) {
            super.update(tracker, reason);
            this.tracker = tracker;
        }

        @Override
        public void tick() {
            if (tracker.isLevelReady() && (Util.getMillis() - since > PATIENCE_MS || aheadIsThere())) {
                onClose();
            }
        }

        /** Whether what the player looks at outside is there; the room is a single section and always is. */
        private boolean aheadIsThere() {
            if (minecraft.level == null || minecraft.player == null
                    || minecraft.level.dimension().equals(ModDimensions.EXTENSION_REALM)) {
                return true;
            }
            Vec3 ahead = Vec3.directionFromRotation(0.0f, minecraft.player.getYRot());
            for (int step = 0; step <= 32; step += 8) {
                BlockPos at = BlockPos.containing(minecraft.player.position().add(ahead.scale(step)));
                if (!minecraft.levelRenderer.isSectionCompiledAndVisible(at)
                        || !minecraft.levelRenderer.isSectionCompiledAndVisible(at.below())) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
            // the picture alone, no text
        }

        @Override
        public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
            if (kept != null) {
                graphics.blit(PIPELINE, FRAME, 0, 0, 0.0f, 1.0f, width, height, 1, -1, 1, 1);
            }
        }
    }
}
