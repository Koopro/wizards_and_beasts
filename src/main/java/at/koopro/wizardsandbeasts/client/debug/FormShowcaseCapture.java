package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.ability.AnimagusTransformService;
import at.koopro.wizardsandbeasts.ability.PlayerAbilityHelper;
import at.koopro.wizardsandbeasts.animagus.AnimagusFormBinding;
import at.koopro.wizardsandbeasts.form.control.FormController;
import at.koopro.wizardsandbeasts.form.state.FormState;
import at.koopro.wizardsandbeasts.heritage.ConditionOrigin;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageAPI;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import com.mojang.logging.LogUtils;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Photographs an Animagus form through the real transformation, the way {@link EntityShowcaseCapture}
 * photographs a mob: transform, stand, walk, sprint, jump, take a hit, turn back, and die.
 *
 * <p>A form cannot be summoned onto a stage like a creature. It is the player, and what it draws
 * depends on the synced form state, the movement vanilla computes from real input, and the damage
 * and death the server applies. So this drives the local player: the transformation goes through
 * {@code AnimagusTransformService}, movement through the key bindings, damage through the server.
 * A client-only camera follows alongside, since a third-person camera can only look along the
 * player's own facing.
 *
 * <p>Development only, and inert unless asked for. {@code WB_FORM_SHOWCASE} lists Animagus form ids,
 * comma-separated ({@code animagus_stag,animagus_hawk}); {@code WB_FORM_SHOWCASE_WORLD} names a
 * disposable save that must already exist (default: the entity showcase's {@code wb_entity_showcase})
 * and {@code WB_FORM_SHOWCASE_OUT} the folder under {@code screenshots/}. Shots are
 * {@code <form>__<step>.png}. The client quits after the last one.
 *
 * <p>The {@code death_side} shot shows the human: the transformation ends at the moment of death
 * ({@code AnimagusEvents.onDeath}), so no form is ever drawn dying.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class FormShowcaseCapture {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int LOAD_TICKS = 80;
    private static final int STAGE_Y = 200;
    /** Walks run east along the stage, from here. */
    private static final double START_X = -24.5;
    /** A three-deep pool at the far end of the runway, for the swim shot. */
    private static final double POOL_X = 26.5;

    private enum Stage { IDLE, OPENING, LOADING, RUNNING, DONE }

    /** Where the follow camera sits relative to the player's facing east (+X). */
    private enum Cam { SIDE, FRONT, QUARTER, EYES, BEHIND, FACE }

    /**
     * One beat of the script: what to do, how long to let it play, and whether to shoot at the end.
     *
     * @param client run on the client thread when the step starts
     * @param server run on the server thread when the step starts
     */
    private record Step(String name, int ticks, boolean shoot, Cam cam,
                        Consumer<LocalPlayer> client, Consumer<ServerPlayer> server) {}

    private static final List<String> FORMS = forms();
    private static final List<Step> SCRIPT = new ArrayList<>();
    private static Stage stage = Stage.IDLE;
    private static int wait;
    private static int step;
    private static int form;
    private static boolean opened;
    private static boolean captureThisFrame;
    private static ArmorStand camera;

    private FormShowcaseCapture() {}

    private static List<String> forms() {
        String list = System.getenv("WB_FORM_SHOWCASE");
        if (list == null || FMLEnvironment.isProduction()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String id : list.split(",")) {
            if (!id.isBlank()) {
                out.add(id.strip());
            }
        }
        return out;
    }

    private static Path out() {
        return Path.of(Screenshot.SCREENSHOT_DIR,
                System.getenv().getOrDefault("WB_FORM_SHOWCASE_OUT", "form_showcase"));
    }

    private static boolean forward;
    private static boolean sprint;
    private static boolean jump;

    /**
     * What the player is doing, applied every tick in {@link #onClientTickPre}.
     *
     * <p>Key bindings alone do nothing here: {@code LocalPlayer} only reads its input while it is the
     * camera entity, and the follow camera is not. So the impulses are set on the player directly,
     * the same fields its own input would have written.
     */
    private static boolean sneak;

    private static void sneak(boolean on) {
        sneak = on;
        Minecraft.getInstance().options.keyShift.setDown(on);
    }

    private static void keys(boolean forward, boolean sprint, boolean jump) {
        FormShowcaseCapture.forward = forward;
        FormShowcaseCapture.sprint = sprint;
        FormShowcaseCapture.jump = jump;
        // Held as well, so vanilla's own "still pressing forward?" sprint check agrees.
        Minecraft mc = Minecraft.getInstance();
        mc.options.keyUp.setDown(forward);
        mc.options.keySprint.setDown(sprint);
        mc.options.keyJump.setDown(jump);
    }

    @SubscribeEvent
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (FORMS.isEmpty() || stage != Stage.RUNNING || player == null || !player.isAlive()) {
            return;
        }
        // Facing east throughout, head and body, so the side camera sees a flank.
        player.setYRot(-90.0F);
        player.setYHeadRot(-90.0F);
        player.setYBodyRot(-90.0F);
        player.setXRot(0.0F);
        player.zza = forward ? 1.0F : 0.0F;
        player.xxa = 0.0F;
        player.setSprinting(forward && sprint);
        player.setJumping(jump);
        player.setShiftKeyDown(sneak);
    }

    private static final Consumer<LocalPlayer> NONE = p -> {};
    private static final Consumer<ServerPlayer> NOTHING = p -> {};

    /** The script, the same for every form. */
    private static void buildScript(String formId) {
        SCRIPT.clear();
        if (formId.startsWith(HERITAGE_PREFIX)) {
            buildHeritageScript(formId.substring(HERITAGE_PREFIX.length()));
            return;
        }
        if (formId.startsWith(PEOPLE_PREFIX)) {
            buildPeopleScript(formId.substring(PEOPLE_PREFIX.length()));
            return;
        }
        if (formId.startsWith(RITUAL_PREFIX)) {
            buildRitualScript(formId.substring(RITUAL_PREFIX.length()));
            return;
        }
        // Human first, reset to the start line: the before of the transformation.
        SCRIPT.add(new Step("human", 30, true, Cam.QUARTER, p -> keys(false, false, false), p -> {
            reset(p);
            if (PlayerAbilityHelper.isCurrentlyTransformed(p)) {
                AnimagusTransformService.revert(p);
            }
            Identifier key = AnimagusFormBinding.toFormKey(formId).orElseThrow();
            PlayerAbilityHelper.setAnimagusUnlocked(p, true);
            PlayerAbilityHelper.setAnimagusFormId(p, AnimagusFormBinding.toStoredId(key));
        }));
        SCRIPT.add(new Step("transform", 50, false, Cam.QUARTER, NONE, AnimagusTransformService::toggleTransform));
        SCRIPT.add(new Step("idle_quarter", 30, true, Cam.QUARTER, NONE, NOTHING));
        SCRIPT.add(new Step("idle_side", 4, true, Cam.SIDE, NONE, NOTHING));
        SCRIPT.add(new Step("idle_front", 4, true, Cam.FRONT, NONE, NOTHING));
        SCRIPT.add(new Step("walk_side", 22, true, Cam.SIDE, p -> keys(true, false, false), NOTHING));
        SCRIPT.add(new Step("walk_quarter", 7, true, Cam.QUARTER, NONE, NOTHING));
        SCRIPT.add(new Step("sprint_side", 16, true, Cam.SIDE, p -> keys(true, true, false), NOTHING));
        SCRIPT.add(new Step("sprint_quarter", 5, true, Cam.QUARTER, NONE, NOTHING));
        SCRIPT.add(new Step("jump_side", 5, true, Cam.SIDE, p -> keys(true, true, true), NOTHING));
        SCRIPT.add(new Step("land", 20, false, Cam.SIDE, p -> keys(false, false, false), NOTHING));
        SCRIPT.add(new Step("hurt_side", 3, true, Cam.SIDE, NONE,
                p -> p.hurtServer(p.level(), p.damageSources().generic(), 1.0F)));
        SCRIPT.add(new Step("recover", 20, false, Cam.SIDE, NONE, NOTHING));
        SCRIPT.add(new Step("transform_back", 50, true, Cam.QUARTER, NONE, AnimagusTransformService::toggleTransform));
        SCRIPT.add(new Step("retransform", 50, true, Cam.QUARTER, NONE, AnimagusTransformService::toggleTransform));
        SCRIPT.add(new Step("death_side", 8, true, Cam.SIDE, NONE,
                p -> p.hurtServer(p.level(), p.damageSources().generic(), 1000.0F)));
        SCRIPT.add(new Step("respawn", 30, false, Cam.QUARTER, p -> {
            Minecraft.getInstance().setScreen(null);
            p.respawn();
        }, NOTHING));
        SCRIPT.add(new Step("after_respawn", 20, true, Cam.QUARTER, NONE, NOTHING));
    }

    /**
     * {@code ritual:vision} / {@code ritual:fear}: the Animagus draught drunk, the vision, the first change (heritage
     * remake P5b). Eyes shots keep the GUI, so the titles and the Darkness show; {@code fear} steps away once the
     * animal is named.
     */
    private static final String RITUAL_PREFIX = "ritual:";

    private static void buildRitualScript(String which) {
        if (which.equals("gate")) {
            buildGateLook();
            return;
        }
        if (which.equals("hud")) {
            buildHudLook();
            return;
        }
        if (which.equals("mishap")) {
            brighten();
            for (String beast : at.koopro.wizardsandbeasts.ability.AnimagusForms.BEAST_KEYS) {
                SCRIPT.add(new Step("mishap_" + beast + "_quarter", 12, true, Cam.QUARTER, p -> keys(false, false, false), p -> {
                    reset(p);
                    p.removeAllEffects();
                    at.koopro.wizardsandbeasts.animagus.mishap.AnimagusMishap.befall(p, "animagus_" + beast, "");
                    p.removeAllEffects();
                    p.setHealth(p.getMaxHealth());
                }));
                SCRIPT.add(new Step("mishap_" + beast + "_side", 4, true, Cam.SIDE, NONE, NOTHING));
                SCRIPT.add(new Step("mishap_" + beast + "_behind", 4, true, Cam.BEHIND, NONE, NOTHING));
            }
            SCRIPT.add(new Step("cleanup", 5, false, Cam.QUARTER, NONE,
                    at.koopro.wizardsandbeasts.animagus.mishap.AnimagusMishap::cure));
            return;
        }
        if (which.startsWith("look")) {
            buildMarkingLook(which.startsWith("look:") ? which.substring("look:".length()) : "cat");
            return;
        }
        boolean fear = which.equals("fear");
        SCRIPT.add(new Step("human", 30, true, Cam.QUARTER, p -> keys(false, false, false), p -> {
            reset(p);
            FormController.force(p, null, FormState.Cause.ADMIN);
            PlayerAbilityHelper.setAnimagusUnlocked(p, false);
            PlayerAbilityHelper.setAnimagusFormId(p, null);
            p.setData(at.koopro.wizardsandbeasts.registry.ModAttachments.ANIMAGUS_MASTERY.get(),
                    at.koopro.wizardsandbeasts.animagus.ritual.AnimagusMastery.NONE);
            at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitualService.set(p,
                    at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitual.NONE.withLeaf(0).poured());
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,
                    new net.minecraft.world.item.ItemStack(at.koopro.wizardsandbeasts.registry.WandItemRegistry.WAND.get()));
        }));
        SCRIPT.add(new Step("pain", 20, true, Cam.EYES, NONE, p -> {
            var draught = at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitualService.draughtFor(p, false);
            at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitualService.drink(p, draught, false);
            LOGGER.info("Ritual showcase: drawn {}", PlayerAbilityHelper.getAnimagusFormId(p));
        }));
        SCRIPT.add(new Step("animal", 26, true, Cam.EYES, NONE, NOTHING));
        if (fear) {
            SCRIPT.add(new Step("fear", 12, true, Cam.EYES, NONE,
                    p -> p.teleportTo(p.level(), p.getX() + 2.0, p.getY(), p.getZ(), Set.of(), -90.0F, 0.0F, true)));
            SCRIPT.add(new Step("before_change", 40, true, Cam.EYES, NONE, NOTHING));
        } else {
            SCRIPT.add(new Step("no_fear", 30, true, Cam.EYES, NONE, NOTHING));
            SCRIPT.add(new Step("before_change", 22, true, Cam.EYES, NONE, NOTHING));
        }
        SCRIPT.add(new Step("change", 12, true, Cam.QUARTER, NONE, NOTHING));
        SCRIPT.add(new Step("in_form", 40, true, Cam.QUARTER, NONE, NOTHING));
        SCRIPT.add(new Step("wand_left_behind", 4, true, Cam.SIDE, NONE, NOTHING));
        SCRIPT.add(new Step("way_back_refused", 6, true, Cam.EYES, NONE,
                p -> FormController.leave(p, FormState.Cause.WILL).refusal()
                        .ifPresent(why -> p.displayClientMessage(why, true))));
        SCRIPT.add(new Step("toast", 10, true, Cam.EYES, NONE, NOTHING));
        SCRIPT.add(new Step("cleanup", 5, false, Cam.QUARTER, NONE,
                p -> FormController.force(p, null, FormState.Cause.ADMIN)));
    }

    /**
     * {@code ritual:gate}: the heritage gate's preview on each kind of body (owner 2026-12-04): a rigged people, a full
     * Veela and her fury, a vampire and the bat, a bitten wizard and the werewolf.
     */
    private static void buildGateLook() {
        gateShot("goblin", at.koopro.wizardsandbeasts.heritage.Heritage.GOBLIN, null, null, 0);
        gateShot("veela_everyday", at.koopro.wizardsandbeasts.heritage.Heritage.VEELA,
                at.koopro.wizardsandbeasts.heritage.HeritageVariant.VEELA_FULL, null, 0);
        gateShot("veela_fury", at.koopro.wizardsandbeasts.heritage.Heritage.VEELA,
                at.koopro.wizardsandbeasts.heritage.HeritageVariant.VEELA_FULL, null, 1);
        gateShot("vampire_bat", at.koopro.wizardsandbeasts.heritage.Heritage.VAMPIRE,
                at.koopro.wizardsandbeasts.heritage.HeritageVariant.VAMPIRE_BORN, null, 1);
        gateShot("werewolf", at.koopro.wizardsandbeasts.heritage.Heritage.WIZARDKIND,
                at.koopro.wizardsandbeasts.heritage.HeritageVariant.HALF_BLOOD, ConditionOrigin.BITTEN, 1);
        SCRIPT.add(new Step("close", 5, false, Cam.QUARTER, p -> Minecraft.getInstance().setScreen(null), NOTHING));
    }

    private static void gateShot(String name, at.koopro.wizardsandbeasts.heritage.Heritage heritage,
                                 at.koopro.wizardsandbeasts.heritage.@org.jspecify.annotations.Nullable HeritageVariant variant,
                                 @org.jspecify.annotations.Nullable ConditionOrigin condition, int form) {
        SCRIPT.add(new Step("screen_gate_" + name, 20, true, Cam.EYES, p -> {
            var screen = new at.koopro.wizardsandbeasts.client.heritage.gui.HeritageSelectionScreen();
            Minecraft.getInstance().setScreen(screen);
            try {
                var c = screen.getClass();
                var h = c.getDeclaredMethod("selectHeritage", at.koopro.wizardsandbeasts.heritage.Heritage.class);
                h.setAccessible(true);
                h.invoke(screen, heritage);
                if (variant != null) {
                    var v = c.getDeclaredMethod("selectVariant", at.koopro.wizardsandbeasts.heritage.HeritageVariant.class);
                    v.setAccessible(true);
                    v.invoke(screen, variant);
                }
                if (condition != null) {
                    var f = c.getDeclaredField("selectedCondition");
                    f.setAccessible(true);
                    f.set(screen, java.util.Optional.of(condition));
                }
                var pf = c.getDeclaredField("previewForm");
                pf.setAccessible(true);
                pf.setInt(screen, form);
            } catch (ReflectiveOperationException e) {
                LOGGER.error("Gate look: cannot set up {}", name, e);
            }
        }, NOTHING));
    }

    /**
     * {@code ritual:hud}: the P6 look. The Animagus chip at each ritual stage and in the animal, the Identity page with
     * the Animagus record, and the heritage gate with the half-giant selected (its true height).
     */
    private static void buildHudLook() {
        Identifier cat = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "animagus_cat");
        var ritual = at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitual.NONE;
        SCRIPT.add(new Step("hud_leaf", 40, true, Cam.EYES, p -> keys(false, false, false), p -> {
            reset(p);
            FormController.force(p, null, FormState.Cause.ADMIN);
            long day = p.level().getServer().overworld().getDayTime() / 24000L;
            at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitualService.set(p, ritual.withLeaf(day));
        }));
        SCRIPT.add(new Step("hud_recite", 40, true, Cam.EYES, NONE, p -> {
            long day = p.level().getServer().overworld().getDayTime() / 24000L;
            var spot = p.blockPosition().offset(0, -1, 3);
            p.level().setBlockAndUpdate(spot.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            p.level().setBlockAndUpdate(spot, at.koopro.wizardsandbeasts.animagus.ritual.RitualItems.RITUAL_PHIAL.get()
                    .defaultBlockState());
            var r = ritual.withLeaf(0).sealed(net.minecraft.core.GlobalPos.of(p.level().dimension(), spot), day)
                    .withHair().withDew().withChrysalis().recited(1).recited(2).recited(3);
            at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitualService.set(p, r);
        }));
        SCRIPT.add(new Step("hud_in_animal", 60, true, Cam.EYES, NONE, p -> {
            at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitualService.set(p, ritual);
            PlayerAbilityHelper.setAnimagusUnlocked(p, true);
            PlayerAbilityHelper.setAnimagusFormId(p, "animagus_cat");
            PlayerAbilityHelper.setAnimagusRegistered(p, false);
            p.setData(at.koopro.wizardsandbeasts.registry.ModAttachments.ANIMAGUS_MASTERY.get(),
                    at.koopro.wizardsandbeasts.animagus.ritual.AnimagusMastery.NONE.withCoat("silver_tabby_spectacles"));
            FormController.enter(p, cat, FormState.Cause.WILL);
        }));
        SCRIPT.add(new Step("screen_identity_page", 30, true, Cam.EYES,
                p -> Minecraft.getInstance().setScreen(
                        at.koopro.wizardsandbeasts.client.gui.character.CharacterSheetScreen.onTab(
                                at.koopro.wizardsandbeasts.client.gui.character.SheetTab.IDENTITY)),
                p -> FormController.force(p, null, FormState.Cause.ADMIN)));
        SCRIPT.add(new Step("screen_heritage_gate_half_giant", 20, true, Cam.EYES, p -> {
            var screen = new at.koopro.wizardsandbeasts.client.heritage.gui.HeritageSelectionScreen();
            Minecraft.getInstance().setScreen(screen);
            try {
                var h = screen.getClass().getDeclaredMethod("selectHeritage", at.koopro.wizardsandbeasts.heritage.Heritage.class);
                h.setAccessible(true);
                h.invoke(screen, at.koopro.wizardsandbeasts.heritage.Heritage.GIANT);
                var v = screen.getClass().getDeclaredMethod("selectVariant", at.koopro.wizardsandbeasts.heritage.HeritageVariant.class);
                v.setAccessible(true);
                v.invoke(screen, at.koopro.wizardsandbeasts.heritage.HeritageVariant.GIANT_HALF);
            } catch (ReflectiveOperationException e) {
                LOGGER.error("HUD look: cannot select the half-giant", e);
            }
        }, NOTHING));
        SCRIPT.add(new Step("close", 5, false, Cam.QUARTER, p -> Minecraft.getInstance().setScreen(null), NOTHING));
    }

    /**
     * {@code ritual:look}: the P5c look sheet. Spectacles on the person, then the cat in every coat, plain and with the
     * spectacle rings, face on and from the quarter.
     */
    private static void buildMarkingLook(String animal) {
        brighten();
        Identifier cat = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "animagus_" + animal);
        SCRIPT.add(new Step("spectacles_front", 30, true, Cam.FRONT, p -> keys(false, false, false), p -> {
            reset(p);
            FormController.force(p, null, FormState.Cause.ADMIN);
            at.koopro.wizardsandbeasts.equipment.EquipmentAPI.tryEquip(p, new net.minecraft.world.item.ItemStack(
                    at.koopro.wizardsandbeasts.registry.ArmorItemRegistry.SPECTACLES.get()));
        }));
        SCRIPT.add(new Step("spectacles_quarter", 6, true, Cam.QUARTER, NONE, NOTHING));
        SCRIPT.add(new Step("spectacles_side", 6, true, Cam.SIDE, NONE, NOTHING));
        SCRIPT.add(new Step("into_cat", 40, false, Cam.QUARTER, NONE, p -> {
            PlayerAbilityHelper.setAnimagusUnlocked(p, true);
            PlayerAbilityHelper.setAnimagusFormId(p, "animagus_" + animal);
            FormController.force(p, cat, FormState.Cause.ADMIN);
        }));
        var def = at.koopro.wizardsandbeasts.form.def.FormDefinitions.clientGet(cat);
        for (String coat : def == null ? java.util.List.<String>of() : def.rig().variants()) {
            SCRIPT.add(new Step(animal + "_" + coat + "_front", 6, true, Cam.FRONT, NONE, p -> FormController.restyle(p, coat)));
            SCRIPT.add(new Step(animal + "_" + coat + "_quarter", 4, true, Cam.QUARTER, NONE, NOTHING));
        }
        SCRIPT.add(new Step("cleanup", 5, false, Cam.QUARTER, NONE,
                p -> FormController.force(p, null, FormState.Cause.ADMIN)));
    }

    /** {@code people:metamorph} / {@code people:half_giant}: a people's own body, no change of form. */
    private static final String PEOPLE_PREFIX = "people:";

    private static void buildPeopleScript(String who) {
        brighten();
        SCRIPT.add(new Step("wizard", 30, true, Cam.QUARTER, p -> keys(false, false, false), p -> {
            reset(p);
            FormController.force(p, null, FormState.Cause.ADMIN);
            HeritageAPI.clear(p, false);
            HeritageAPI.commit(p, Heritage.WIZARDKIND, HeritageVariant.HALF_BLOOD);
            at.koopro.wizardsandbeasts.heritage.identity.Metamorphmagus.grant(p, false);
        }));
        if (who.equals("goblin") || who.equals("house_elf") || who.equals("centaur")) {
            // A rigged people's everyday body (heritage remake P7: PeopleBody + PeopleBodyRenderer).
            Heritage people = Heritage.valueOf(who.toUpperCase(java.util.Locale.ROOT));
            SCRIPT.add(new Step("settle", 40, false, Cam.QUARTER, NONE, p -> {
                HeritageAPI.clear(p, false);
                HeritageAPI.commit(p, people, people.getSubtypes().get(0));
                reset(p);
            }));
            SCRIPT.add(new Step(who + "_quarter", 10, true, Cam.QUARTER, NONE,
                    p -> LOGGER.info("Form showcase: {} box {} x {}", who, p.getBbWidth(), p.getBbHeight())));
            SCRIPT.add(new Step(who + "_side", 6, true, Cam.SIDE, NONE, NOTHING));
            SCRIPT.add(new Step(who + "_walk", 20, true, Cam.SIDE, p -> keys(true, false, false), NOTHING));
            SCRIPT.add(new Step("end", 4, false, Cam.SIDE, p -> keys(false, false, false), NOTHING));
            return;
        }
        if (who.equals("half_giant")) {
            SCRIPT.add(new Step("settle", 40, false, Cam.QUARTER, NONE, p -> {
                HeritageAPI.clear(p, false);
                HeritageAPI.commit(p, Heritage.GIANT, HeritageVariant.GIANT_HALF);
                // A size reference beside the start line: a 2-block and a 3-block pillar.
                var level = p.level();
                for (int y = 0; y < 3; y++) {
                    level.setBlockAndUpdate(new BlockPos((int) Math.floor(START_X), STAGE_Y + y, 2),
                            y < 2 ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.GOLD_BLOCK.defaultBlockState());
                }
                reset(p);
            }));
            SCRIPT.add(new Step("half_giant_quarter", 10, true, Cam.QUARTER, NONE, NOTHING));
            SCRIPT.add(new Step("half_giant_side", 6, true, Cam.SIDE, NONE,
                    p -> LOGGER.info("Form showcase: half-giant box {} x {}", p.getBbWidth(), p.getBbHeight())));
            SCRIPT.add(new Step("half_giant_walk", 20, true, Cam.SIDE, p -> keys(true, false, false), NOTHING));
            SCRIPT.add(new Step("end", 4, false, Cam.SIDE, p -> keys(false, false, false), NOTHING));
            return;
        }
        SCRIPT.add(new Step("metamorph_granted", 10, false, Cam.QUARTER, NONE,
                p -> at.koopro.wizardsandbeasts.heritage.identity.Metamorphmagus.grant(p, true)));
        for (int i = 0; i < at.koopro.wizardsandbeasts.heritage.identity.Metamorphmagus.PALETTE.size(); i++) {
            SCRIPT.add(new Step("hair_" + i, 8, true, i % 2 == 0 ? Cam.QUARTER : Cam.FRONT, NONE,
                    at.koopro.wizardsandbeasts.heritage.identity.Metamorphmagus::cycle));
        }
        SCRIPT.add(new Step("hair_back_side", 6, true, Cam.SIDE, NONE, NOTHING));
        SCRIPT.add(new Step("grief_low_health", 30, true, Cam.QUARTER, NONE,
                p -> {
                    p.getFoodData().setFoodLevel(2);
                    p.setHealth(3.0F);
                }));
        SCRIPT.add(new Step("grief_check", 2, false, Cam.QUARTER,
                p -> LOGGER.info("Form showcase: client health {} / {}", p.getHealth(), p.getMaxHealth()), NOTHING));
        SCRIPT.add(new Step("natural_again", 10, true, Cam.QUARTER, NONE, p -> {
            p.setHealth(p.getMaxHealth());
            at.koopro.wizardsandbeasts.heritage.identity.Metamorphmagus.cycle(p);
        }));
    }

    /** {@code WB_FORM_SHOWCASE=heritage:werewolf,...} runs a {@code heritage_form} through FormController. */
    private static final String HERITAGE_PREFIX = "heritage:";

    /**
     * A FormController form: set the player up as its owner would, shift in with shots before and after the
     * crossfade, move, hurt, shift out, die, respawn. Same cameras and beats as the Animagus script.
     */
    private static void buildHeritageScript(String path) {
        brighten();
        Identifier form = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
        FormState.Cause cause = switch (path) {
            case "werewolf" -> FormState.Cause.MOON;
            case "obscurus" -> FormState.Cause.EMOTION;
            default -> FormState.Cause.WILL;
        };
        Consumer<ServerPlayer> enter = p -> {
            var outcome = FormController.enter(p, form, cause);
            LOGGER.info("Form showcase: enter {} -> {}", form, outcome);
        };
        Consumer<ServerPlayer> leave = p -> {
            var outcome = FormController.leave(p, cause);
            LOGGER.info("Form showcase: leave {} -> {}", form, outcome);
        };
        SCRIPT.add(new Step("human", 30, true, Cam.QUARTER, p -> keys(false, false, false), p -> {
            reset(p);
            FormController.force(p, null, FormState.Cause.ADMIN);
            HeritageAPI.clear(p, false);
            switch (path) {
                case "werewolf" -> {
                    HeritageAPI.commit(p, Heritage.WIZARDKIND, HeritageVariant.HALF_BLOOD);
                    HeritageAPI.afflict(p, ConditionOrigin.BITTEN);
                    p.level().setDayTime(18000L); // midnight of day 0: moon phase 0, full
                }
                case "obscurus" -> {
                    HeritageAPI.commit(p, Heritage.WIZARDKIND, HeritageVariant.HALF_BLOOD);
                    HeritageAPI.afflict(p, ConditionOrigin.UNLEASHED);
                }
                case "veela_harpy" -> HeritageAPI.commit(p, Heritage.VEELA, HeritageVariant.VEELA_FULL);
                case "vampire_bat" -> {
                    HeritageAPI.commit(p, Heritage.VAMPIRE, HeritageVariant.VAMPIRE_BORN);
                    p.level().setDayTime(18000L); // night: daylight would burn the bat
                }
                default -> {
                    if (path.startsWith("animagus_")) {
                        HeritageAPI.commit(p, Heritage.WIZARDKIND, HeritageVariant.HALF_BLOOD);
                        PlayerAbilityHelper.setAnimagusUnlocked(p, true);
                        PlayerAbilityHelper.setAnimagusFormId(p, path);
                    }
                }
            }
        }));
        // Shots spread across the definition's shift (the werewolf's 5 s: throes, crossfade at 60 %, emerge, howl).
        var def = at.koopro.wizardsandbeasts.form.def.FormDefinitions.get(form);
        int in = def == null ? 20 : def.shift().map(sh -> sh.in().ticks()).orElse(1);
        int out = def == null ? 20 : def.shift().map(sh -> sh.out().ticks()).orElse(1);
        int[] inShots = {Math.round(in * 0.12f), Math.round(in * 0.3f), Math.round(in * 0.55f), Math.round(in * 0.66f),
                Math.round(in * 0.8f), Math.round(in * 0.9f)};
        String[] inNames = {"shift_a_rigid", "shift_b_shaking", "shift_c_doubled", "shift_d_emerge",
                "shift_e_straighten", "shift_f_howl"};
        int last = 0;
        for (int i = 0; i < inShots.length; i++) {
            int wait = Math.max(1, inShots[i] - last);
            SCRIPT.add(new Step(inNames[i], wait, true, Cam.QUARTER, NONE, i == 0 ? enter : NOTHING));
            last = inShots[i];
        }
        SCRIPT.add(new Step("idle_quarter", Math.max(1, in - last) + 25, true, Cam.QUARTER, NONE, NOTHING));
        SCRIPT.add(new Step("idle_side", 4, true, Cam.SIDE, NONE, NOTHING));
        SCRIPT.add(new Step("idle_front", 4, true, Cam.FRONT, NONE, NOTHING));
        // Alternative placements a capture can compare (wb.form_arm); the shipped one is FormArmsRenderer.PLACEMENT.
        String[] arms = System.getenv().getOrDefault("WB_FORM_ARM_TRIES", "").isBlank()
                ? new String[0] : System.getenv("WB_FORM_ARM_TRIES").split(";");
        for (int i = 0; i < arms.length; i++) {
            String arm = arms[i];
            SCRIPT.add(new Step("first_person_" + (char) ('a' + i), 6, true, Cam.EYES,
                    p -> System.setProperty("wb.form_arm", arm), NOTHING));
        }
        SCRIPT.add(new Step("first_person", 4, true, Cam.EYES, p -> System.clearProperty("wb.form_arm"), NOTHING));
        SCRIPT.add(new Step("first_person_swing", 3, true, Cam.EYES, p -> p.swing(net.minecraft.world.InteractionHand.MAIN_HAND), NOTHING));
        for (String coat : def == null ? java.util.List.<String>of() : def.rig().variants()) {
            SCRIPT.add(new Step("coat_" + coat, 6, true, Cam.SIDE, NONE, p -> FormController.restyle(p, coat)));
        }
        if (def != null && def.flight().isPresent()) {
            // Wings (owner 2026-12-04): climb on held jump, then glide forward; the height is logged both times.
            SCRIPT.add(new Step("fly_ground", 4, false, Cam.SIDE, p -> keys(false, false, false),
                    p -> LOGGER.info("Form showcase: {} flight start y={}", path, p.getY())));
            SCRIPT.add(new Step("fly_climb", 30, true, Cam.SIDE, p -> keys(true, false, true),
                    p -> LOGGER.info("Form showcase: {} climbing from y={}", path, p.getY())));
            SCRIPT.add(new Step("fly_glide", 20, true, Cam.SIDE, p -> {
                keys(true, false, false);
                var st = at.koopro.wizardsandbeasts.client.form.state.ClientFormStates.get(p.getUUID());
                LOGGER.info("Form showcase: client y={} onGround={} state={} clientFlight={}", p.getY(), p.onGround(),
                        st.phase(), st.form().map(at.koopro.wizardsandbeasts.form.def.FormDefinitions::clientGet)
                                .map(d -> d.flight().isPresent()).orElse(null));
            },
                    p -> LOGGER.info("Form showcase: {} top of climb y={}", path, p.getY())));
            SCRIPT.add(new Step("fly_landed", 40, true, Cam.SIDE, p -> keys(false, false, false),
                    p -> LOGGER.info("Form showcase: {} gliding y={}", path, p.getY())));
            SCRIPT.add(new Step("fly_reset", 4, false, Cam.SIDE, NONE, p -> {
                LOGGER.info("Form showcase: {} landed y={}", path, p.getY());
                reset(p);
            }));
        }
        SCRIPT.add(new Step("walk_side", 22, true, Cam.SIDE, p -> keys(true, false, false), NOTHING));
        SCRIPT.add(new Step("sprint_side", 16, true, Cam.SIDE, p -> keys(true, true, false), NOTHING));
        SCRIPT.add(new Step("sprint_face", 14, true, Cam.FACE, p -> keys(true, true, false), NOTHING));
        SCRIPT.add(new Step("jump_side", 5, true, Cam.SIDE, p -> keys(true, true, true), NOTHING));
        SCRIPT.add(new Step("land", 20, false, Cam.SIDE, p -> keys(false, false, false), NOTHING));
        SCRIPT.add(new Step("sneak_face", 20, true, Cam.FACE, p -> {
            sneak(true);
            keys(true, false, false);
        }, NOTHING));
        SCRIPT.add(new Step("sneak_end", 4, false, Cam.FACE, p -> {
            sneak(false);
            keys(false, false, false);
        }, NOTHING));
        SCRIPT.add(new Step("swim_face", 30, true, Cam.FACE, p -> keys(true, false, false), p -> {
            p.teleportTo(p.level(), POOL_X, STAGE_Y - 2.0, 0.5, Set.of(), -90.0F, 0.0F, true);
        }));
        SCRIPT.add(new Step("swim_out", 10, false, Cam.SIDE, p -> keys(false, false, false), p -> reset(p)));
        SCRIPT.add(new Step("attack_side", 4, true, Cam.SIDE, p -> p.swing(net.minecraft.world.InteractionHand.MAIN_HAND), NOTHING));
        SCRIPT.add(new Step("hurt_side", 3, true, Cam.SIDE, NONE,
                p -> p.hurtServer(p.level(), p.damageSources().generic(), 1.0F)));
        SCRIPT.add(new Step("recover", 20, false, Cam.SIDE, NONE, NOTHING));
        SCRIPT.add(new Step("shift_out_recede", Math.max(1, Math.round(out * 0.25f)), true, Cam.QUARTER, NONE, leave));
        SCRIPT.add(new Step("shift_out_human", Math.max(1, Math.round(out * 0.5f)), true, Cam.QUARTER, NONE, NOTHING));
        SCRIPT.add(new Step("after_shift_out", out + 20, true, Cam.QUARTER, NONE, NOTHING));
        SCRIPT.add(new Step("death_side", 8, true, Cam.SIDE, NONE,
                p -> p.hurtServer(p.level(), p.damageSources().generic(), 1000.0F)));
        SCRIPT.add(new Step("respawn", 30, false, Cam.QUARTER, p -> {
            Minecraft.getInstance().setScreen(null);
            p.respawn();
        }, NOTHING));
        SCRIPT.add(new Step("after_respawn", 20, true, Cam.QUARTER, NONE, NOTHING));
    }

    private static void reset(ServerPlayer player) {
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.teleportTo(player.level(), START_X, STAGE_Y, 0.5, Set.of(), -90.0F, 0.0F, true);
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (FORMS.isEmpty() || opened || !(event.getScreen() instanceof TitleScreen)) {
            return;
        }
        opened = true;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        mc.options.bobView().set(false);
        mc.options.hideGui = true;
        GLFW.glfwSetWindowSize(mc.getWindow().handle(), 1600, 900);
        stage = Stage.OPENING;
        String world = System.getenv().getOrDefault("WB_FORM_SHOWCASE_WORLD", "wb_entity_showcase");
        LOGGER.info("Form showcase: {} into {}", FORMS, out());
        mc.createWorldOpenFlows().openWorld(world, () -> stage = Stage.DONE);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (FORMS.isEmpty() || stage == Stage.IDLE || stage == Stage.DONE) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PauseScreen) {
            mc.setScreen(null);
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || mc.level == null || server == null) {
            return;
        }
        if (stage == Stage.OPENING) {
            stage = Stage.LOADING;
            wait = LOAD_TICKS;
            server.execute(() -> buildStage(server));
            return;
        }
        if (stage == Stage.RUNNING) {
            follow(mc.player, SCRIPT.get(step).cam());
        }
        if (captureThisFrame || --wait > 0) {
            return;
        }
        if (stage == Stage.LOADING) {
            stage = Stage.RUNNING;
            form = 0;
            step = 0;
            buildScript(FORMS.getFirst());
            begin(mc, server);
            return;
        }
        if (SCRIPT.get(step).shoot()) {
            mc.gui.getChat().clearMessages(false);
            mc.getToastManager().clear();
            // A "screen_" step photographs the screen it opened; every other shot is of the world.
            if (mc.screen != null && !SCRIPT.get(step).name().startsWith("screen_")) {
                mc.setScreen(null);
            }
            captureThisFrame = true;
        } else {
            advance(mc, server);
        }
    }

    @SubscribeEvent
    public static void onRenderFrame(RenderFrameEvent.Post event) {
        if (!captureThisFrame) {
            return;
        }
        captureThisFrame = false;
        Minecraft mc = Minecraft.getInstance();
        String name = FORMS.get(form).replace(':', '_') + "__" + SCRIPT.get(step).name() + ".png";
        Path file = mc.gameDirectory.toPath().resolve(out()).resolve(name);
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("Form showcase: cannot write {}", file, e);
            }
        }));
        MinecraftServer server = mc.getSingleplayerServer();
        if (server != null) {
            advance(mc, server);
        }
    }

    private static void advance(Minecraft mc, MinecraftServer server) {
        step++;
        if (step >= SCRIPT.size()) {
            step = 0;
            form++;
            if (form >= FORMS.size()) {
                stage = Stage.DONE;
                keys(false, false, false);
                LOGGER.info("Form showcase: done");
                mc.stop();
                return;
            }
            buildScript(FORMS.get(form));
        }
        begin(mc, server);
    }

    private static void begin(Minecraft mc, MinecraftServer server) {
        Step current = SCRIPT.get(step);
        wait = current.ticks();
        if (mc.player != null) {
            current.client().accept(mc.player);
        }
        var uuid = mc.player != null ? mc.player.getUUID() : null;
        server.execute(() -> {
            ServerPlayer player = uuid != null ? server.getPlayerList().getPlayer(uuid) : null;
            if (player != null) {
                current.server().accept(player);
            }
        });
    }

    /**
     * Keeps the client-only camera beside the player. Both are interpolated by the same partial tick,
     * so the old position is carried into {@code xo} before the new one is set.
     */
    private static void follow(LocalPlayer player, Cam cam) {
        Minecraft mc = Minecraft.getInstance();
        // hideGui also hides the first-person hand, so the eyes shots keep the GUI (the hotbar shows).
        mc.options.hideGui = cam != Cam.EYES;
        if (cam == Cam.EYES || cam == Cam.BEHIND || cam == Cam.FACE) {
            // The player as the camera: its own input counts again (sprint, sneak, swim), which it does not under
            // the follow camera.
            mc.options.setCameraType(cam == Cam.EYES ? CameraType.FIRST_PERSON
                    : cam == Cam.BEHIND ? CameraType.THIRD_PERSON_BACK : CameraType.THIRD_PERSON_FRONT);
            if (mc.getCameraEntity() != player) {
                mc.setCameraEntity(player);
            }
            return;
        }
        if (camera == null || camera.level() != mc.level) {
            camera = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
            camera.setInvisible(true);
        }
        // The live box: right for the legacy Animagus profiles and the heritage_form bodies alike.
        float height = Math.max(0.5F, player.getBbHeight());
        double distance = height * 2.2 + 1.6;
        double angle = switch (cam) {
            case SIDE -> 0.0;       // south of an east-facing player: its left flank
            case FRONT -> 90.0;     // east, ahead of it
            case QUARTER, EYES, BEHIND, FACE -> 40.0;
        };
        double rad = Math.toRadians(angle);
        double camX = player.getX() + Math.sin(rad) * distance;
        double camZ = player.getZ() + Math.cos(rad) * distance;
        double lookY = player.getY() + height * 0.5;
        double camY = lookY + height * 0.25 + 0.3;
        double dx = player.getX() - camX;
        double dz = player.getZ() - camZ;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(lookY - camY, Math.sqrt(dx * dx + dz * dz)));
        camera.xo = camera.getX();
        camera.yo = camera.getY();
        camera.zo = camera.getZ();
        camera.yRotO = camera.getYRot();
        camera.xRotO = camera.getXRot();
        camera.setPos(camX, camY - camera.getEyeHeight(), camZ);
        camera.setYRot(yaw);
        camera.setXRot(Mth.clamp(pitch, -89.0F, 89.0F));
        camera.setYHeadRot(yaw);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (mc.getCameraEntity() != camera) {
            mc.setCameraEntity(camera);
            camera.xo = camX;
            camera.yo = camY - camera.getEyeHeight();
            camera.zo = camZ;
        }
    }

    /** A long stone runway in clear sky, day, survival, full health. */
    /** Night shots are unreadable at default gamma; the showcase runs at full brightness. */
    private static void brighten() {
        Minecraft.getInstance().options.gamma().set(1.0);
    }

    private static void buildStage(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        ServerLevel level = player.level();
        server.setDifficulty(Difficulty.PEACEFUL, true);
        level.setWeatherParameters(24000, 0, false, false);
        level.setDayTime(6000);
        player.setGameMode(GameType.SURVIVAL);
        for (int x = -30; x <= 30; x++) {
            for (int z = -6; z <= 6; z++) {
                level.setBlockAndUpdate(new BlockPos(x, STAGE_Y - 1, z), Blocks.SMOOTH_STONE.defaultBlockState());
                for (int y = 0; y < 6; y++) {
                    level.setBlockAndUpdate(new BlockPos(x, STAGE_Y + y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        for (int x = 22; x <= 30; x++) {
            for (int z = -6; z <= 6; z++) {
                level.setBlockAndUpdate(new BlockPos(x, STAGE_Y - 4, z), Blocks.SMOOTH_STONE.defaultBlockState());
                for (int y = 1; y <= 3; y++) {
                    level.setBlockAndUpdate(new BlockPos(x, STAGE_Y - y, z), Blocks.WATER.defaultBlockState());
                }
            }
        }
        reset(player);
    }
}
