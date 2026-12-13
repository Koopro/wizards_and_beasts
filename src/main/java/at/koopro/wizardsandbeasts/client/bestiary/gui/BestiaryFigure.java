package at.koopro.wizardsandbeasts.client.bestiary.gui;

import at.koopro.wizardsandbeasts.bestiary.DiscoveryTier;
import at.koopro.wizardsandbeasts.client.admin.viewer.PreviewEntity;
import at.koopro.wizardsandbeasts.creature.variant.CreatureVariant;
import at.koopro.wizardsandbeasts.creature.variant.CreatureVariants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * The creature on an open Bestiary plate: the real entity, made on the client only to be drawn (a
 * {@link PreviewEntity}, never part of the world), and what the reader has done to it — turned, tilted, zoomed, set
 * to a clip or a coat.
 *
 * <p>How much the reader may do follows how well they know the animal. Met but not watched: a black shape that
 * turns and breathes. Watched: the creature in colour, doing what it does by its own controllers. Studied: any clip
 * its animation file holds. Known: its coats as well.
 */
@NullMarked
final class BestiaryFigure {

    private static final float MIN_ZOOM = 0.5f;
    private static final float MAX_ZOOM = 3.0f;

    private final Identifier type;
    private final @Nullable PreviewEntity preview;
    private final List<String> clips;
    private final List<String> coats;
    private float yaw = 35.0f;
    private float pitch = -8.0f;
    private float zoom = 1.0f;
    /** -1 is the creature's own controllers; otherwise an index into {@link #clips}. */
    private int clip = -1;
    private int coat;

    private BestiaryFigure(Identifier type, @Nullable PreviewEntity preview) {
        this.type = type;
        this.preview = preview;
        this.clips = preview == null ? List.of() : preview.animations();
        List<String> ids = CreatureVariants.of(type.getPath()).stream().map(CreatureVariant::variantId).toList();
        this.coats = ids;
        String current = preview == null ? null : preview.variantId();
        this.coat = current == null ? 0 : Math.max(0, ids.indexOf(current));
    }

    static BestiaryFigure of(Identifier type) {
        return new BestiaryFigure(type, PreviewEntity.create(type));
    }

    Identifier type() {
        return type;
    }

    boolean present() {
        return preview != null;
    }

    /** One client tick: animation time moves on. */
    void tick() {
        if (preview != null) {
            preview.tick();
        }
    }

    // ── what the reader may do ──

    static boolean silhouette(DiscoveryTier tier) {
        return !tier.atLeast(DiscoveryTier.OBSERVED);
    }

    boolean clipsOpen(DiscoveryTier tier) {
        return tier.atLeast(DiscoveryTier.STUDIED) && !clips.isEmpty();
    }

    boolean coatsOpen(DiscoveryTier tier) {
        return tier.atLeast(DiscoveryTier.KNOWN) && coats.size() > 1;
    }

    // ── the controls ──

    void turn(double dxDesign, double dyDesign) {
        yaw = Mth.wrapDegrees(yaw + (float) dxDesign * 1.6f);
        pitch = Mth.clamp(pitch - (float) dyDesign * 0.8f, -35.0f, 35.0f);
    }

    void zoom(double steps) {
        zoom = Mth.clamp(zoom * (float) Math.pow(1.15, steps), MIN_ZOOM, MAX_ZOOM);
    }

    /** Steps through the clips; past the last, back to the creature's own animation. */
    void stepClip(int delta) {
        if (preview == null || clips.isEmpty()) {
            return;
        }
        int n = clips.size() + 1;
        clip = Math.floorMod(clip + 1 + delta, n) - 1;
        preview.play(clip < 0 ? null : clips.get(clip), true);
    }

    void stepCoat(int delta) {
        if (preview == null || coats.size() < 2) {
            return;
        }
        coat = Math.floorMod(coat + delta, coats.size());
        preview.applyVariant(coats.get(coat));
    }

    Component clipLabel() {
        if (clip < 0) {
            return Component.translatable("gui.wizards_and_beasts.bestiary.own_animation");
        }
        // "animation.niffler.dig" reads as "dig": the prefix is the same for every clip in a file
        String name = clips.get(clip);
        int dot = name.lastIndexOf('.');
        return Component.literal(words(dot >= 0 ? name.substring(dot + 1) : name));
    }

    Component coatLabel() {
        return coats.isEmpty() ? Component.empty() : Component.literal(words(coats.get(coat)));
    }

    private static String words(String id) {
        String text = id.replace('_', ' ').trim();
        return text.isEmpty() ? text : text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
    }

    // ── drawing ──

    /**
     * Submits the creature into the screen-space rectangle given. Called outside the book's scaled transform, since a
     * picture-in-picture is placed in real screen pixels.
     */
    void draw(GuiGraphics g, int x0, int y0, int x1, int y1, float partialTick, boolean silhouette) {
        if (preview == null) {
            return;
        }
        EntityRenderState state = preview.extract(partialTick);
        state.lightCoords = 0xF000F0;
        state.shadowPieces.clear();
        state.outlineColor = 0;
        float boxW = preview.entity().getBbWidth();
        float boxH = preview.entity().getBbHeight();
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 180.0f + yaw;
            living.yRot = 0.0f;
            living.xRot = 0.0f;
            living.boundingBoxWidth = living.boundingBoxWidth / living.scale;
            living.boundingBoxHeight = living.boundingBoxHeight / living.scale;
            living.scale = 1.0f;
            boxW = living.boundingBoxWidth;
            boxH = living.boundingBoxHeight;
        }
        // fit the larger of height and width into the plate, so long beasts fit as well as tall ones; the margins are
        // wide because wings, tails and necks reach well past the hit box (a dragon's wingspan is several boxes wide)
        float reach = Math.max(boxW, boxH);
        float fit = Math.min((y1 - y0) * 0.55f / Math.max(0.3f, boxH),
                (x1 - x0) * (reach > 2.0f ? 0.3f : 0.45f) / Math.max(0.3f, reach));
        Quaternionf pitchQ = new Quaternionf().rotateX(pitch * Mth.DEG_TO_RAD);
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).mul(pitchQ);
        Vector3f translation = new Vector3f(0.0f, boxH / 2.0f, 0.0f);
        g.submitPictureInPictureRenderState(new FigureRenderState(state, translation, rotation, pitchQ, silhouette,
                x0, y0, x1, y1, fit * zoom, null));
    }
}
