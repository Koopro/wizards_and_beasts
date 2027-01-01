package at.koopro.wizardsandbeasts.client.wand;

import at.koopro.wizardsandbeasts.integration.iris.ShaderPacks;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.beam.WandTipTracker;
import at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity;
import at.koopro.wizardsandbeasts.item.wand.WandItem;
import at.koopro.wizardsandbeasts.client.spell.protego.ClientProtegoChargeState;
import at.koopro.wizardsandbeasts.spell.protego.ProtegoTier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import at.koopro.wizardsandbeasts.wand.WandAppearance;
import at.koopro.wizardsandbeasts.wand.WandComponents;
import at.koopro.wizardsandbeasts.wand.customization.WandConfiguration;
import at.koopro.wizardsandbeasts.wand.customization.WandModule;
import at.koopro.wizardsandbeasts.wand.customization.WandModuleRegistry;
import at.koopro.wizardsandbeasts.wand.customization.WandSlot;
import at.koopro.wizardsandbeasts.wand.visual.WandBondLook;
import at.koopro.wizardsandbeasts.wand.visual.WandCrystal;
import at.koopro.wizardsandbeasts.wand.visual.WandLook;
import at.koopro.wizardsandbeasts.wand.visual.WandMetal;
import at.koopro.wizardsandbeasts.wand.visual.WandStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.constant.dataticket.DataTicket;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.base.BoneSnapshots;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.base.RenderPassInfo;

import java.util.Set;
import java.util.UUID;

/**
 * Draws every wand: the modular rig ({@code tools/wand_model.py}) dressed in its {@link WandLook}, or the
 * Elder Wand's own model.
 *
 * <p>A look is resolved once per make ({@link WandLookCache}) and applied in three places, none of which
 * builds geometry: the main pass picks the wood's grain sheet and colours it through the wood's palette; bone
 * snapshots show the selected handle/shaft/ornament and lengthen, thin, bow and turn the shaft (the tip and the
 * spell attachment ride on it); {@link WandOverlayLayer}s draw the metal and the stones (each through its palette,
 * armour-trim style), the parts with a colour of their own, and the core's light.
 * See {@code documentation/design/magic/WAND_MODEL.md}, "Looks".
 */
public class WandRenderer extends GeoItemRenderer<WandItem> {

    /** DataTicket carrying the per-stack WandConfiguration through the render pipeline. */
    public static final DataTicket<WandConfiguration> WAND_CONFIG =
            DataTicket.create("wand_configuration", WandConfiguration.class);

    public static final DataTicket<Boolean> IS_ELDER_WAND =
            DataTicket.create("is_elder_wand", Boolean.class);

    /**
     * Entity id of whoever holds this wand; absent when nobody does (inventory icon, item frame,
     * dropped item).
     *
     * <p>The beam anchor has to know whose tip it just saw, for every caster on screen and not only
     * our own. GeckoLib's {@code SpecialModelWrapper} mixin passes vanilla's item owner through to
     * {@link GeoItemRenderer.RenderData}, and vanilla sets that owner to the holding entity for
     * third-person and first-person hands alike.
     */
    public static final DataTicket<Integer> HOLDER_ID =
            DataTicket.create("wand_holder_id", Integer.class);

    /**
     * 0..1: how far a cast turns the wand to lie along its arm (the cast pose's {@code Wrist#along}; past 1 dips the point). Vanilla hangs a held item
     * at a right angle to the arm, so an arm thrown out to point at a target holds its wand straight up; during a
     * strike or a channel the wand is turned onto the arm's line instead. Third-person hands only.
     */
    private static final DataTicket<Float> CAST_TILT = DataTicket.create("wand_cast_tilt", Float.class);
    /** Degrees a cast swings the point sideways ({@code CastPoseConstants.Wrist#turn}), signed for the holding hand. */
    private static final DataTicket<Float> CAST_TURN = DataTicket.create("wand_cast_turn", Float.class);
    /** Degrees the wand is turned about its length by an inspect (GesturePosePass.wandRoll). */
    private static final DataTicket<Float> INSPECT_ROLL = DataTicket.create("wand_inspect_roll", Float.class);

    /** The wand's resolved look; absent only for a draw that was never captured, which gets the base wand. */
    public static final DataTicket<WandLook> WAND_LOOK = DataTicket.create("wand_look", WandLook.class);

    /** Whether this draw is a slot, frame, shelf or the ground, where the wand is shown whole rather than gripped. */
    private static final DataTicket<Boolean> CENTRED = DataTicket.create("wand_centred", Boolean.class);
    private static final DataTicket<Identifier> TRIM_SHEET = DataTicket.create("wand_trim_sheet", Identifier.class);
    private static final DataTicket<Integer> TRIM_COLOUR = DataTicket.create("wand_trim_colour", Integer.class);
    /** The metal and the stones, coloured through their palettes ({@link WandPaletteTextures}). */
    private static final DataTicket<Identifier> METAL_SHEET = DataTicket.create("wand_metal_sheet", Identifier.class);
    private static final DataTicket<Identifier> CRYSTAL_SHEET = DataTicket.create("wand_crystal_sheet", Identifier.class);
    private static final DataTicket<Identifier> GLINT_SHEET = DataTicket.create("wand_glint_sheet", Identifier.class);
    private static final DataTicket<Integer> GLINT_COLOUR = DataTicket.create("wand_glint_colour", Integer.class);

    private static final Identifier WAND_TEXTURE = texture("wand");
    private static final Identifier ELDER_TEXTURE = texture("elder_wand");
    /** Parts that keep their own colour whatever the wand: bone, leather, pearl, horn, house enamel. */
    private static final Identifier TRIM_TEXTURE = texture("wand_trim");
    /** Key-grey sheets, coloured through a palette (armour-trim style, {@link WandPaletteTextures}). */
    private static final Identifier METAL_KEYS = texture("wand_metal");
    private static final Identifier METAL_FIT_KEYS = texture("wand_metal_fit");
    private static final Identifier CRYSTAL_KEYS = texture("wand_crystal");
    private static final Identifier GLINT_TEXTURE = texture("wand_glint");
    private static final Identifier GLINT_BONDED_TEXTURE = texture("wand_glint_bonded");
    private static final Identifier ELDER_GLINT_TEXTURE = texture("elder_wand_glint");
    private static final Identifier ELDER_GLINT_BONDED_TEXTURE = texture("elder_wand_glint_bonded");

    /**
     * Where a slot icon's core light sits in its rhythm. A slot icon is drawn into the GUI's item atlas
     * and not redrawn every frame, so it shows the light at one fixed moment rather than whichever
     * instant it happened to be cached at.
     */
    private static final float STILL_SECONDS = 0.0f;

    public WandRenderer() {
        super(new WandModel());
        withRenderLayer(new WandOverlayLayer(this, WandOverlayLayer.Kind.TRIM, TRIM_SHEET, TRIM_COLOUR));
        withRenderLayer(new WandOverlayLayer(this, WandOverlayLayer.Kind.TRIM, METAL_SHEET, TRIM_COLOUR));
        withRenderLayer(new WandOverlayLayer(this, WandOverlayLayer.Kind.TRIM, CRYSTAL_SHEET, TRIM_COLOUR));
        withRenderLayer(new WandOverlayLayer(this, WandOverlayLayer.Kind.GLINT, GLINT_SHEET, GLINT_COLOUR));
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/item/" + name + ".png");
    }

    // ── State extraction (main-thread safe) ──────────────────────────────────

    @Override
    public void captureDefaultRenderState(WandItem animatable,
                                          GeoItemRenderer.RenderData renderData,
                                          GeoRenderState renderState,
                                          float partialTick) {
        super.captureDefaultRenderState(animatable, renderData, renderState, partialTick);
        ItemStack stack = renderData.itemStack();
        WandLook look = WandLookCache.look(registries(renderData), stack);
        ItemDisplayContext perspective = renderData.renderPerspective();
        renderState.addGeckolibData(WAND_LOOK, look);
        renderState.addGeckolibData(WAND_CONFIG, look.configuration());
        renderState.addGeckolibData(IS_ELDER_WAND, look.elder());
        renderState.addGeckolibData(CENTRED, centred(perspective));
        LivingEntity holder = renderData.itemOwner() == null ? null : renderData.itemOwner().asLivingEntity();
        captureOverlays(renderState, stack, look, holder, perspective);
        if (holder != null) {
            renderState.addGeckolibData(HOLDER_ID, holder.getId());
            // Only a wand drawn in a hand says whether it is being held for a cast. The same stack
            // is drawn again in the hotbar, and a slot copy must not tell the controller the hold
            // ended -- WandItem's controller leaves its clip alone when the ticket is absent.
            if (inHand(perspective)) {
                renderState.addGeckolibData(WandItem.HOLDING_CAST,
                        WandItem.isUsingWand(holder) && holder.getUseItem() == stack);
            }
            if (perspective == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                    || perspective == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
                HumanoidArm arm = perspective == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                        ? HumanoidArm.RIGHT : HumanoidArm.LEFT;
                long now = at.koopro.wizardsandbeasts.client.pose.ClientCastAnimationState.clientTick();
                var cast = at.koopro.wizardsandbeasts.client.pose.ClientCastAnimationState
                        .resolve(holder.getId(), now, now + partialTick);
                // At rest the ready hold asks for a little tilt, so the point lies level instead of jutting at the sky. A
                // cast takes the wrist over by its own share, so the wand turns and lets go with the arm.
                float readyTilt = at.koopro.wizardsandbeasts.client.pose.WandReadyPass.READY_WAND_TILT
                        * at.koopro.wizardsandbeasts.client.pose.WandReadyPass.shown(holder.getId(), arm);
                // A duelling wizard has no cast pose; their arm rises with the stance, and the wand comes onto its line with it.
                float duelTilt = holder instanceof DuellingWizardEntity wizard ? wizard.armRaise(partialTick) : 0f;
                float tilt = Math.max(duelTilt, readyTilt);
                // Two wands, one spell: only the hand that casts turns its wand.
                if (cast != null && cast.arm(holder.getMainArm()) == arm) {
                    var wrist = cast.pose().wrist();
                    tilt = Mth.lerp(cast.weight(), tilt, wrist.along() / CAST_TILT_DEGREES);
                    float turn = wrist.turn() * cast.weight();
                    if (turn != 0f) {
                        renderState.addGeckolibData(CAST_TURN, arm == HumanoidArm.RIGHT ? turn : -turn);
                    }
                }
                if (tilt > 0f) {
                    renderState.addGeckolibData(CAST_TILT, tilt);
                }
                float roll = at.koopro.wizardsandbeasts.client.pose.GesturePosePass.wandRoll(holder.getId(), now,
                        now + partialTick);
                if (roll != 0f) {
                    renderState.addGeckolibData(INSPECT_ROLL, roll);
                }
            }
        }
    }

    /**
     * The trim and the core's light, as sheets and colours for the two overlay layers. The trim's sheet
     * is the wand's metal ({@link at.koopro.wizardsandbeasts.wand.visual.WandMetal}).
     *
     * <p>The light's brightness is the wand's bond with whoever holds it -- in an inventory, the player
     * the game draws it for, so a won or stolen wand looks sullen in a bag it does not answer to
     * ({@link WandBondLook}).
     */
    private static void captureOverlays(GeoRenderState renderState, ItemStack stack, WandLook look,
                                        @org.jspecify.annotations.Nullable LivingEntity holder,
                                        ItemDisplayContext perspective) {
        if (!look.elder()) {
            renderState.addGeckolibData(TRIM_SHEET, TRIM_TEXTURE);
            renderState.addGeckolibData(TRIM_COLOUR, 0xFFFFFFFF);
            // The client thread is also the render thread, so a sheet not built yet is built here, once.
            WandMetal metal = look.metal();
            renderState.addGeckolibData(METAL_SHEET, WandPaletteTextures.strip(
                    metal.castsFittings() ? METAL_FIT_KEYS : METAL_KEYS, metal.palette()));
            WandCrystal crystal = stack.getOrDefault(WandComponents.WAND_STYLE.get(), WandStyle.NONE)
                    .crystal().orElse(WandCrystal.DEFAULT);
            renderState.addGeckolibData(CRYSTAL_SHEET, WandPaletteTextures.strip(CRYSTAL_KEYS, crystal.palette()));
        }
        UUID holderId = holder == null ? null : holder.getUUID();
        WandBondLook bond = WandBondLook.of(WandComponents.getMaster(stack),
                WandComponents.getAllegianceScore(stack), holderId);
        float seconds = perspective == ItemDisplayContext.GUI ? STILL_SECONDS : Util.getMillis() / 1000.0f;
        renderState.addGeckolibData(GLINT_COLOUR, look.glintArgb(bond, seconds));
        renderState.addGeckolibData(GLINT_SHEET, look.elder()
                ? (bond.reachesPommel() ? ELDER_GLINT_BONDED_TEXTURE : ELDER_GLINT_TEXTURE)
                : (bond.reachesPommel() ? GLINT_BONDED_TEXTURE : GLINT_TEXTURE));
    }

    /** Displays that show the wand whole rather than in a grip: it is centred on its own length there. */
    private static boolean centred(ItemDisplayContext perspective) {
        return perspective == ItemDisplayContext.GUI || perspective == ItemDisplayContext.FIXED
                || perspective == ItemDisplayContext.GROUND || perspective == ItemDisplayContext.ON_SHELF;
    }

    private static boolean inHand(ItemDisplayContext perspective) {
        return perspective.firstPerson()
                || perspective == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || perspective == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
    }

    /**
     * The client's copy of the synced registries, where the wand woods and cores (and so their colours,
     * grains, silhouettes and lights) live. Null only before a world is joined -- a wand drawn then gets
     * the base look.
     */
    private static HolderLookup.@org.jspecify.annotations.Nullable Provider registries(GeoItemRenderer.RenderData renderData) {
        if (renderData.level() != null) {
            return renderData.level().registryAccess();
        }
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? null : mc.level.registryAccess();
    }

    /**
     * Multiplies the wood tint (with this wand's slight variation, {@link WandLook#tint()}) into the
     * grain sheet.
     *
     * <p>This is what makes two wands distinguishable in an inventory at all. Before it, ten woods
     * and three cores shared one texture and the only way to tell two wands apart was to hover both
     * and compare tooltips.
     */
    @Override
    public int getRenderColor(WandItem animatable, GeoItemRenderer.RenderData renderData,
                              float partialTick) {
        // The wood's colour is in the texture now (its palette, WandModel#getTextureResource), not a multiply.
        int base = super.getRenderColor(animatable, renderData, partialTick);
        return applyProtegoCharge(base, renderData.renderPerspective());
    }

    /**
     * A wand gathering a Shield Charm takes on the colour of the shape it is gathering, deepening as
     * the hold climbs.
     *
     * <p>Held perspectives only: this is the local player's own wand in their own hand telling them
     * what a release would buy, and tinting the same item in an inventory slot or on the ground would
     * describe a state that item does not have.
     */
    private static int applyProtegoCharge(int base, ItemDisplayContext perspective) {
        if (!inHand(perspective) || !ClientProtegoChargeState.isCharging()) {
            return base;
        }
        ProtegoTier tier = ClientProtegoChargeState.tier();
        float climb = (tier.index() + (ClientProtegoChargeState.isCapped()
                ? 1.0f : ClientProtegoChargeState.progress())) / ProtegoTier.values().length;
        float strength = Mth.clamp(0.25f + 0.75f * climb, 0.0f, 1.0f);
        // Lerp towards the tier colour rather than multiplying by it: a multiply on dark wandwood
        // darkens the wand instead of lighting it up, which is the opposite of a charge.
        return net.minecraft.util.ARGB.srgbLerp(strength, base, tier.colour());
    }

    // ── Bone visibility and proportions (render thread) ──────────────────────

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<GeoRenderState> info, BoneSnapshots bones) {
        super.adjustModelBonesForRender(info, bones);
        WandConfiguration config = info.getOrDefaultGeckolibData(WAND_CONFIG, WandConfiguration.DEFAULT);
        applyBoneVisibility(bones, config);
        WandLook look = info.getGeckolibData(WAND_LOOK);
        if (look != null && !look.elder()) {
            applyProportions(bones, look, Boolean.TRUE.equals(info.getGeckolibData(CENTRED)));
        }
        Float tilt = info.getGeckolibData(CAST_TILT);
        Float roll = info.getGeckolibData(INSPECT_ROLL);
        Float turn = info.getGeckolibData(CAST_TURN);
        if ((tilt != null && tilt > 0f) || (roll != null && roll != 0f) || turn != null) {
            float z = tilt == null ? 0f : CAST_TILT_DEGREES * tilt * Mth.DEG_TO_RAD;
            float y = roll == null ? 0f : roll * Mth.DEG_TO_RAD;
            bones.ifPresent("wand_root", root -> {
                root.setRotZ(z);
                // The inspect turns the wand about its own length; the shaft runs along the bone's Y.
                root.setRotY(y);
                if (turn != null) {
                    root.setRotX(turn * Mth.DEG_TO_RAD);
                }
            });
        }
    }

    /** The full turn a strike gives the wand: from vanilla's right angle onto the arm's line. */
    private static final float CAST_TILT_DEGREES = 90.0f;

    /**
     * Grips that bend away from the axis. Every ornament is a sleeve or band on the straight grip, so on these it
     * would float beside the wood; the ornament is not drawn (the wand keeps it, a straight grip shows it again).
     */
    private static final Set<String> BENT_HANDLES = Set.of("handle_bellatrix");

    /**
     * Shows the one selected variant per slot and hides every other.
     *
     * <p>Variant bones are children of their slot's container bone (handle_briar under handle,
     * tip_hook under tip) and may carry child bones of their own (a curl is a chain of bones);
     * skipChildrenRender takes those along. Addressing variants by name works regardless of that
     * hierarchy, which is why this loop does not walk it: the registry is the only thing that knows
     * every variant bone name. Slot containers and the spell attachment are never touched.
     */
    private static void applyBoneVisibility(BoneSnapshots bones, WandConfiguration config) {
        boolean bentGrip = config.getModule(WandSlot.HANDLE)
                .flatMap(WandModuleRegistry::get)
                .map(m -> BENT_HANDLES.contains(m.boneName()))
                .orElse(false);
        for (WandSlot slot : WandSlot.renderOrder()) {
            String selectedBoneName = config.getModule(slot)
                    .flatMap(WandModuleRegistry::get)
                    .map(WandModule::boneName)
                    .orElse(null); // null = hide all (optional slot with nothing set)
            if (bentGrip && slot == WandSlot.ORNAMENT) {
                selectedBoneName = null;
            }

            for (WandModule module : WandModuleRegistry.getAllForSlot(slot)) {
                String boneName = module.boneName();
                boolean visible = boneName.equals(selectedBoneName);
                bones.ifPresent(boneName, snap -> {
                    snap.skipRender(!visible);
                    snap.skipChildrenRender(!visible);
                });
            }
        }
    }

    /**
     * Length, girth, bow and turn, as transforms on the modular rig's slot bones.
     *
     * <p>The rig hangs the tip off the shaft and the spell attachment off the tip (the "length chain",
     * {@code tools/wand_model.py}), so scaling the shaft carries the point and the place a spell leaves
     * with it, and the beam anchor stays on the drawn point; the tip undoes the shaft's lengthening so
     * only the shaft grows. The bow bends once at the grip and once more at the tip, which reads as a
     * curve on a rig with no joints in between.
     *
     * <p>Held, the grip stays in the hand and a long wand reaches further. Shown whole, the wand is
     * re-centred on its own length so the display transforms (fitted to the model's length) still frame
     * it: the longest wand the resolver allows still fits a slot corner to corner.
     */
    private static void applyProportions(BoneSnapshots bones, WandLook look, boolean centred) {
        float length = look.lengthScale();
        float bow = look.bowDegrees() * Mth.DEG_TO_RAD;
        bones.ifPresent("shaft", shaft -> shaft
                .setScale(look.girth(), length, look.girth())
                .setRotation(0.0f, look.twistDegrees() * Mth.DEG_TO_RAD, bow));
        bones.ifPresent("tip", tip -> tip
                .setScale(1.0f, 1.0f / length, 1.0f)
                .setRotZ(bow));
        if (centred) {
            float offset = (WandLook.MODEL_LENGTH - look.drawnLength()) / 2.0f;
            bones.ifPresent("wand_root", root -> root.setTranslateY(offset));
        }
    }

    // ── Tip position capture ─────────────────────────────────────────────────

    /**
     * Where a spell leaves the wand: one bone in every wand model (the modular wand and the Elder
     * Wand alike) that no variant owns, so it sits at the point whatever handle, shaft and tip are
     * showing -- and, on the modular wand, however long or bowed the look makes the shaft.
     */
    public static final String SPELL_ATTACHMENT_BONE = "wand_spell_attachment";

    @Override
    public void preRenderPass(RenderPassInfo<GeoRenderState> info, SubmitNodeCollector collector) {
        super.preRenderPass(info, collector);
        GeoRenderState state = info.renderState();
        Integer holderId = state.getGeckolibData(HOLDER_ID);
        ItemDisplayContext perspective = state.getGeckolibData(DataTickets.ITEM_RENDER_PERSPECTIVE);
        // Only a wand in a hand anchors a beam. Icons, item frames and dropped wands have no holder or
        // no hand context and stop here.
        if (holderId == null || perspective == null || !(perspective.firstPerson()
                || perspective == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || perspective == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)) {
            return;
        }
        boolean firstPerson = perspective.firstPerson();
        HumanoidArm arm = perspective == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || perspective == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND ? HumanoidArm.RIGHT : HumanoidArm.LEFT;

        RenderPassInfo.BonePositionListener anchor = (worldPos, modelPos, localPos) -> {
            if (localPos != null) {
                captureBeamAnchor(holderId, arm, firstPerson, info.getPreRenderMatrixState(), localPos,
                        state.getPartialTick());
            }
        };
        info.addBonePositionListener(SPELL_ATTACHMENT_BONE, anchor);
    }

    /**
     * Books a drawn tip onto its holder in the beam system's anchor cache. Built from
     * {@code localPos}, not the listener's {@code worldPos}: GeckoLib leaves that null for items —
     * see {@link WandTipTracker}. A first-person hand is drawn under its own projection, so it takes
     * its own capture path.
     */
    private static void captureBeamAnchor(int holderId, HumanoidArm arm, boolean firstPerson,
                                          Matrix4fc preRenderPose, Vec3 localPos, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (ShaderPacks.drawingShadows() || mc.level == null
                || !(mc.level.getEntity(holderId) instanceof LivingEntity holder)
                || WandTipTracker.castingArm(holder) != arm) {
            return;
        }
        if (firstPerson) {
            WandTipTracker.captureFirstPerson(holder, preRenderPose, localPos);
        } else {
            WandTipTracker.capture(holder, preRenderPose, localPos, partialTick);
        }
    }

    // ── GeoModel ──────────────────────────────────────────────────────────────

    private static final class WandModel extends GeoModel<WandItem> {
        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            boolean elder = Boolean.TRUE.equals(renderState.getGeckolibData(IS_ELDER_WAND));
            return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
                    elder ? "item/elder_wand" : "item/wand");
        }

        /**
         * The Elder Wand's own art; else the wood's grain sheet (or the plain one) in key greys, coloured through the
         * palette built from the wood's colour.
         */
        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            if (Boolean.TRUE.equals(renderState.getGeckolibData(IS_ELDER_WAND))) {
                return ELDER_TEXTURE;
            }
            WandLook look = renderState.getGeckolibData(WAND_LOOK);
            Identifier grain = look == null ? null : WandLookCache.grainSheet(look.grain());
            Identifier sheet = grain == null ? WAND_TEXTURE : grain;
            int tint = look == null || look.tint() == WandAppearance.UNTINTED ? WandAppearance.NO_WOOD_TINT : look.tint();
            return WandPaletteTextures.wood(sheet, tint);
        }

        @Override
        public Identifier getAnimationResource(WandItem animatable) {
            // WandItem registers a (STOP-state) controller, so a real — if empty — animation file
            // must exist: a null here NPEs inside GeckoLib the moment any animation is triggered.
            // Short form like getModelResource; GeckoLib expands to geckolib/animations/item/wand.animation.json.
            return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "item/wand");
        }
    }
}
