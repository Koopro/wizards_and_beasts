package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.gametest.WizardTestSupport;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import com.mojang.logging.LogUtils;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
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
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Casts spells for real and photographs them, so a spell's look is judged in the world: the cast at the wand,
 * the bolt or beam in flight, the hit on a duelling dummy and what is left a second later.
 *
 * <p>Every cast goes through the gameplay path — the use key held and let go on the client, so the server's cast
 * session, release funnel, projectile, beam channel and impact packets all run as they do for a player. The stage
 * is a stone lane in clear sky: the caster at its west end facing east, a dummy ten blocks out, and behind it a
 * wall of four materials (stone brick, oak, iron, glass) with a pool in front, rebuilt before every spell so a
 * blasting curse or a flood cannot spoil the next one.
 *
 * <p>Development only, inert unless {@code WB_SPELL_SHOWCASE} is set: {@code 1} or {@code all} for every
 * implemented spell, or a comma list of ids. Use {@code elements} for both water combinations in a fresh world. {@code WB_SPELL_SHOWCASE_WORLD} names a save that must already exist
 * (default {@code wb_entity_showcase}). Shots go to {@code screenshots/spell_showcase/<spell>__<shot>.png}; one
 * log line per spell says whether the server took the cast.
 */
@EventBusSubscriber(modid = at.koopro.wizardsandbeasts.WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class SpellShowcaseCapture {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String MODE = System.getenv("WB_SPELL_SHOWCASE");
    private static final boolean ENABLED = MODE != null && !FMLEnvironment.isProduction();

    /** A short real-cast sequence in a disposable world. No player save or prepared lane required. */
    private static final boolean ELEMENTS = "elements".equalsIgnoreCase(MODE);
    private static boolean focus;
    private static final int LOAD_TICKS = 80;
    private static final int STAGE_Y = 200;
    /** The caster's feet, the dummy's and the wall's x; the lane runs east along z = 0.5. */
    private static final double CASTER_X = 0.5;
    private static final double DUMMY_X = ELEMENTS ? 3.5 : 10.5;
    private static final int WALL_X = 16;

    /** WIDE sees the whole lane from the south; SHOULDER sits behind the caster; TARGET looks at the dummy. */
    private enum Cam { HAND, WIDE, SHOULDER, TARGET, CLOSE, CASTER, WALL }

    private record Step(String shot, int ticks, Cam cam, Consumer<LocalPlayer> client, Consumer<ServerPlayer> server) {
        boolean shoots() {
            return !shot.isEmpty();
        }
    }

    private static final Consumer<LocalPlayer> NONE = p -> {};
    private static final Consumer<ServerPlayer> NOTHING = p -> {};

    private enum Stage { IDLE, LOADING, RUNNING, DONE }

    private static Stage stage = Stage.IDLE;
    private static boolean opened;
    private static int wait;
    private static int step;
    private static int spellIndex;
    private static boolean captureThisFrame;
    private static boolean holding;
    private static List<String> spells = List.of();
    private static final List<Step> SCRIPT = new ArrayList<>();
    private static ArmorStand camera;
    private static Cam lastCam;

    private SpellShowcaseCapture() {}

    /** The particle scenes a lone caster cannot cause by casting at a dummy (WB_SPELL_SHOWCASE=fx). */
    private static final List<String> FX_SCENES = List.of("fx:breach", "fx:flash", "fx:clash", "fx:ward", "fx:duel", "fx:surfaces", "fx:obscurus");

    private static List<String> chooseSpells() {
        if (ELEMENTS) return List.of("wizards_and_beasts:glacius", "wizards_and_beasts:incendio");
        if ("fx".equalsIgnoreCase(MODE)) {
            return FX_SCENES;
        }
        if (!"1".equals(MODE) && !"all".equalsIgnoreCase(MODE)) {
            List<String> ids = new ArrayList<>();
            for (String raw : MODE.split(",")) {
                if (FX_SCENES.contains(raw.trim())) {
                    ids.add(raw.trim());
                    continue;
                }
                Spell spell = Spells.byId(raw.trim());
                if (spell == null) {
                    LOGGER.warn("Spell showcase: no spell '{}'", raw.trim());
                } else {
                    ids.add(spell.getId());
                }
            }
            return ids;
        }
        return Spells.all().stream()
                .filter(Spell::isImplemented)
                .sorted(Comparator.comparing(s -> s.getProperties().getCastType().name() + "/" + s.getId()))
                .map(Spell::getId)
                .toList();
    }

    private static String shotName(String spellId) {
        String id = spellId.contains(":") ? spellId.substring(spellId.indexOf(':') + 1) : spellId;
        return id.toLowerCase(Locale.ROOT);
    }

    /**
     * One spell's script. A beam is held while it channels and photographed in the hold; anything else is a quick
     * hold and release, photographed as it leaves the wand, in flight and on the hit.
     */
    private static void buildScript(String spellId) {
        SCRIPT.clear();
        if (ELEMENTS) {
            elementalPair(spellId);
            return;
        }
        if (spellId.startsWith("fx:")) {
            buildFxScript(spellId);
            return;
        }
        Spell spell = Spells.byId(spellId);
        boolean beam = spell != null && spell.getProperties().getCastType().name().startsWith("BEAM");
        SCRIPT.add(new Step("", 24, Cam.WIDE, p -> {
            setUse(false);
            // Embers and smoke of the spell before must not stand in this one's shots; nor its scorch or frost.
            Minecraft.getInstance().particleEngine.clearParticles();
            at.koopro.wizardsandbeasts.client.vfx.VfxQuads.clear();
            at.koopro.wizardsandbeasts.client.vfx.VfxEmitters.clear();
        }, p -> prepare(p, spellId)));
        SCRIPT.add(new Step("", 6, Cam.WIDE, p -> setUse(true), NOTHING));
        if (beam) {
            SCRIPT.add(new Step("hold_wide", 6, Cam.WIDE, NONE, NOTHING));
            SCRIPT.add(new Step("hold_shoulder", 4, Cam.SHOULDER, NONE, NOTHING));
            SCRIPT.add(new Step("hold_target", 4, Cam.TARGET, NONE, NOTHING));
            SCRIPT.add(new Step("hold_target_late", 24, Cam.TARGET, NONE, NOTHING));
            SCRIPT.add(new Step("", 1, Cam.WIDE, p -> setUse(false), NOTHING));
            SCRIPT.add(new Step("after_wide", 10, Cam.WIDE, NONE, p -> report(p, spellId)));
            return;
        }
        SCRIPT.add(new Step("hold_wide", 1, Cam.WIDE, NONE, NOTHING));
        SCRIPT.add(new Step("hold_caster", 4, Cam.CASTER, NONE, NOTHING));
        SCRIPT.add(new Step("", 1, Cam.CASTER, p -> setUse(false), NOTHING));
        if (spell != null && spell.getProperties().getCastType() == at.koopro.wizardsandbeasts.spell.core.CastType.SELF) {
            // A self charm happens on the caster: watch the caster through it (spell VFX renaissance, 2026-11-15).
            SCRIPT.add(new Step("release_caster", 1, Cam.CASTER, NONE, NOTHING));
            SCRIPT.add(new Step("self_early", 6, Cam.CASTER, NONE, NOTHING));
            SCRIPT.add(new Step("self_mid", 8, Cam.CASTER, NONE, NOTHING));
            SCRIPT.add(new Step("self_late", 10, Cam.CASTER, NONE, NOTHING));
            SCRIPT.add(new Step("after_wide", 10, Cam.WIDE, NONE, p -> report(p, spellId)));
            return;
        }
        SCRIPT.add(new Step("release_caster", 1, Cam.CASTER, NONE, NOTHING));
        SCRIPT.add(new Step("release_shoulder", 2, Cam.SHOULDER, NONE, NOTHING));
        SCRIPT.add(new Step("flight_wide", 1, Cam.WIDE, NONE, NOTHING));
        SCRIPT.add(new Step("flight_close", 2, Cam.CLOSE, NONE, NOTHING));
        SCRIPT.add(new Step("arrive_wide", 3, Cam.WIDE, NONE, NOTHING));
        SCRIPT.add(new Step("hit_target", 3, Cam.TARGET, NONE, NOTHING));
        SCRIPT.add(new Step("after_wide", 20, Cam.WIDE, NONE, p -> report(p, spellId)));
        // What a hit leaves behind (a scorch, residue), two seconds on.
        SCRIPT.add(new Step("linger_target", 40, Cam.TARGET, NONE, NOTHING));
    }

    /**
     * A breached ward (a real Protego, then the breach a hostile spell would cause), the Killing Curse's flash
     * where it passes a shield, and the sparks of two jets meeting: the three particles that had no provider until
     * 2026-11-12, shown in the world.
     */
    private static void buildFxScript(String scene) {
        switch (scene) {
            case "fx:breach" -> {
                String protego = Spells.PROTEGO.getId();
                SCRIPT.add(new Step("", 24, Cam.CASTER, p -> {
                    setUse(false);
                    Minecraft.getInstance().particleEngine.clearParticles();
                }, p -> prepare(p, protego)));
                SCRIPT.add(new Step("", 6, Cam.CASTER, p -> setUse(true), NOTHING));
                SCRIPT.add(new Step("", 12, Cam.CASTER, p -> setUse(false), NOTHING));
                SCRIPT.add(new Step("shield", 1, Cam.CASTER, NONE, NOTHING));
                SCRIPT.add(new Step("", 1, Cam.CASTER, NONE, p -> {
                    var shields = p.level().getEntitiesOfClass(
                            at.koopro.wizardsandbeasts.entity.spell.ProtegoShieldEntity.class,
                            p.getBoundingBox().inflate(6));
                    LOGGER.info("Spell showcase: fx breach on {} shield(s)", shields.size());
                    shields.forEach(shield -> at.koopro.wizardsandbeasts.spell.protego.ProtegoFeedback.breach(p.level(), shield));
                }));
                SCRIPT.add(new Step("breach_1", 2, Cam.CASTER, NONE, NOTHING));
                SCRIPT.add(new Step("breach_2", 4, Cam.CASTER, NONE, NOTHING));
            }
            case "fx:ward" -> {
                String protego = Spells.PROTEGO.getId();
                SCRIPT.add(new Step("", 24, Cam.CASTER, p -> {
                    setUse(false);
                    Minecraft.getInstance().particleEngine.clearParticles();
                }, p -> prepare(p, protego)));
                SCRIPT.add(new Step("", 6, Cam.CASTER, p -> setUse(true), NOTHING));
                SCRIPT.add(new Step("", 12, Cam.CASTER, p -> setUse(false), NOTHING));
                // The feedback a blocked spell gets, struck on the ward's front (east, where the dummy stands).
                SCRIPT.add(new Step("", 1, Cam.CASTER, NONE, p -> p.level().getEntitiesOfClass(
                        at.koopro.wizardsandbeasts.entity.spell.ProtegoShieldEntity.class,
                        p.getBoundingBox().inflate(6)).forEach(shield -> {
                            var hit = shield.centre().add(1.0 * shield.tier().radius() * 0.9, 0.0, 0.0);
                            at.koopro.wizardsandbeasts.spell.protego.ProtegoFeedback.spellImpact(p.level(), shield, hit, false);
                        })));
                SCRIPT.add(new Step("ward_hit_1", 2, Cam.CASTER, NONE, NOTHING));
                SCRIPT.add(new Step("ward_hit_2", 4, Cam.CASTER, NONE, NOTHING));
            }
            case "fx:duel" -> {
                // A real lock: the caster's Stupefy and an Expelliarmus sent back by the dummy, head-on along
                // the lane in the same tick, so the bolts meet mid-way and SpellClashEntity takes over.
                String stupefy = Spells.byId("stupefy").getId();
                SCRIPT.add(new Step("", 24, Cam.WIDE, p -> {
                    setUse(false);
                    Minecraft.getInstance().particleEngine.clearParticles();
                }, p -> prepare(p, stupefy)));
                SCRIPT.add(new Step("", 1, Cam.WIDE, NONE, SpellShowcaseCapture::duel));
                SCRIPT.add(new Step("duel_flight", 3, Cam.WIDE, NONE, NOTHING));
                SCRIPT.add(new Step("duel_lock_wide", 4, Cam.WIDE, NONE, NOTHING));
                SCRIPT.add(new Step("duel_lock_close", 6, Cam.CLOSE, NONE, NOTHING));
                SCRIPT.add(new Step("duel_lock_late", 12, Cam.CLOSE, NONE, p -> LOGGER.info(
                        "Spell showcase: duel clash entities {}", p.level().getEntitiesOfClass(
                                at.koopro.wizardsandbeasts.entity.spell.SpellClashEntity.class,
                                p.getBoundingBox().inflate(20)).size())));
                SCRIPT.add(new Step("duel_end_wide", 30, Cam.WIDE, NONE, p ->
                        at.koopro.wizardsandbeasts.spell.clash.SpellClashLocks.pinHold(p.getUUID(), false)));
            }
            case "fx:surfaces" -> {
                // One Stupefy into each wall material: what the surface itself does when a bolt strikes it.
                String stupefy = Spells.byId("stupefy").getId();
                SCRIPT.add(new Step("", 24, Cam.WALL, p -> {
                    setUse(false);
                    Minecraft.getInstance().particleEngine.clearParticles();
                }, p -> {
                    prepare(p, stupefy);
                    p.level().getEntitiesOfClass(at.koopro.wizardsandbeasts.entity.dummy.DuellingDummyEntity.class,
                            p.getBoundingBox().inflate(16)).forEach(net.minecraft.world.entity.Entity::discard);
                }));
                String[] names = {"stone", "oak", "iron", "glass"};
                double[] zs = {-4.5, -1.5, 1.5, 4.5};
                for (int i = 0; i < names.length; i++) {
                    double z = zs[i];
                    SCRIPT.add(new Step("", 1, Cam.WALL, NONE, p -> boltAt(p, z)));
                    SCRIPT.add(new Step("surface_" + names[i], 9, Cam.WALL, NONE, NOTHING));
                    SCRIPT.add(new Step("surface_" + names[i] + "_late", 6, Cam.WALL, NONE, NOTHING));
                }
            }
            case "fx:obscurus" -> {
                // The Obscurus spells need the Obscurial condition to cast; their look is the client's alone, so it
                // is played straight through the director (spell VFX renaissance, 2026-11-15).
                SCRIPT.add(new Step("", 10, Cam.CASTER, p -> Minecraft.getInstance().particleEngine.clearParticles(),
                        NOTHING));
                SCRIPT.add(new Step("", 1, Cam.CASTER, p -> at.koopro.wizardsandbeasts.client.vfx.SpellVfxDirector
                        .release("obscurus_surge", p), NOTHING));
                SCRIPT.add(new Step("surge_1", 4, Cam.CASTER, NONE, NOTHING));
                SCRIPT.add(new Step("surge_2", 14, Cam.CASTER, NONE, NOTHING));
                SCRIPT.add(new Step("", 30, Cam.WIDE, p -> Minecraft.getInstance().particleEngine.clearParticles(),
                        NOTHING));
                SCRIPT.add(new Step("", 1, Cam.WIDE, p -> {
                    var eye = p.getEyePosition();
                    var far = new net.minecraft.world.phys.Vec3(DUMMY_X, STAGE_Y + 1.0, 0.5);
                    at.koopro.wizardsandbeasts.client.vfx.SpellVfxDirector.cue("obscurus_grasp",
                            at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.Stage.LINE, eye,
                            far.subtract(eye), 1f, 0, -1);
                }, NOTHING));
                SCRIPT.add(new Step("grasp_1", 4, Cam.WIDE, NONE, NOTHING));
                SCRIPT.add(new Step("grasp_2", 8, Cam.TARGET, NONE, NOTHING));
            }
            case "fx:flash" -> {
                SCRIPT.add(new Step("", 10, Cam.CASTER, p -> Minecraft.getInstance().particleEngine.clearParticles(), NOTHING));
                SCRIPT.add(new Step("", 1, Cam.CASTER, NONE, p -> p.level().sendParticles(
                        at.koopro.wizardsandbeasts.registry.ModParticles.AK_BYPASS_FLASH.get(),
                        CASTER_X + 2.5, STAGE_Y + 1.4, 0.5, 8, 0.12, 0.12, 0.12, 0.01)));
                SCRIPT.add(new Step("flash_1", 2, Cam.CASTER, NONE, NOTHING));
                SCRIPT.add(new Step("flash_2", 3, Cam.CASTER, NONE, NOTHING));
            }
            default -> {
                SCRIPT.add(new Step("", 10, Cam.CLOSE, p -> Minecraft.getInstance().particleEngine.clearParticles(), NOTHING));
                SCRIPT.add(new Step("", 1, Cam.CLOSE, NONE, p -> {
                    var type = at.koopro.wizardsandbeasts.registry.ModParticles.SPELL_CLASH.get();
                    double x = (CASTER_X + DUMMY_X) / 2.0;
                    p.level().sendParticles(new at.koopro.wizardsandbeasts.particle.SpellTintParticleOptions(type,
                            0xFFE8262E), x, STAGE_Y + 1.4, 0.5, 20, 0.3, 0.3, 0.3, 0.1);
                    p.level().sendParticles(new at.koopro.wizardsandbeasts.particle.SpellTintParticleOptions(type,
                            0xFF3CFF6A), x, STAGE_Y + 1.4, 0.5, 20, 0.3, 0.3, 0.3, 0.1);
                }));
                SCRIPT.add(new Step("clash_1", 2, Cam.CLOSE, NONE, NOTHING));
                SCRIPT.add(new Step("clash_2", 4, Cam.CLOSE, NONE, NOTHING));
            }
        }
    }

    /** A Stupefy from the caster's eye to the wall at {@code z}, at chest height. */
    private static void boltAt(ServerPlayer p, double z) {
        Spell stupefy = Spells.byId("stupefy");
        if (stupefy == null) {
            return;
        }
        var bolt = new at.koopro.wizardsandbeasts.entity.spell.SpellProjectileEntity(p.level(), p, stupefy.getId());
        net.minecraft.world.phys.Vec3 from = new net.minecraft.world.phys.Vec3(p.getX() + 1.0, p.getEyeY() - 0.2, p.getZ());
        net.minecraft.world.phys.Vec3 to = new net.minecraft.world.phys.Vec3(WALL_X, STAGE_Y + 1.4, z);
        net.minecraft.world.phys.Vec3 dir = to.subtract(from).normalize();
        bolt.setPos(from.x, from.y, from.z);
        bolt.shoot(dir.x, dir.y, dir.z, 2.0F, 0.0F);
        p.level().addFreshEntity(bolt);
    }

    /** Both bolts of the duel, fired in one tick: the caster's from the eye eastwards, the dummy's back west. */
    private static void duel(ServerPlayer p) {
        ServerLevel level = p.level();
        var dummies = level.getEntitiesOfClass(at.koopro.wizardsandbeasts.entity.dummy.DuellingDummyEntity.class,
                p.getBoundingBox().inflate(16));
        if (dummies.isEmpty()) {
            LOGGER.warn("Spell showcase: duel has no dummy");
            return;
        }
        var dummy = dummies.getFirst();
        p.teleportTo(level, CASTER_X, STAGE_Y, 0.5, Set.of(), -90.0F, 0.0F, true);
        Spell stupefy = Spells.byId("stupefy");
        Spell expelliarmus = Spells.byId("expelliarmus");
        if (stupefy == null || expelliarmus == null) {
            return;
        }
        float speed = 1.6F;
        var mine = new at.koopro.wizardsandbeasts.entity.spell.SpellProjectileEntity(level, p, stupefy.getId());
        mine.setPos(p.getX(), p.getEyeY() - 0.1, p.getZ());
        mine.shoot(1.0, 0.0, 0.0, speed, 0.0F);
        var theirs = new at.koopro.wizardsandbeasts.entity.spell.SpellProjectileEntity(level, dummy, expelliarmus.getId());
        theirs.setPos(dummy.getX(), p.getEyeY() - 0.1, dummy.getZ());
        theirs.shoot(-1.0, 0.0, 0.0, speed, 0.0F);
        // Held for the caster, as the admin command does, so both streams stand in the lock and not only the dummy's.
        at.koopro.wizardsandbeasts.spell.clash.SpellClashLocks.pinHold(p.getUUID(), true);
        level.addFreshEntity(mine);
        level.addFreshEntity(theirs);
        LOGGER.info("Spell showcase: duel bolts away");
    }

    /** Hold a focused jet, release it, switch spells and cast at the same dummy before it dries. */
    private static void elementalPair(String followUp) {
        String water = "wizards_and_beasts:aguamenti";
        SCRIPT.add(new Step("", 28, Cam.CLOSE, p -> {
            focus = true;
            setUse(false);
        }, p -> {
            prepare(p, water);
            var data = p.getData(ModAttachments.SPELL_DATA.get());
            data.setSuccessfulHits("wizards_and_beasts:flipendo", 100);
            data.setCooldown(followUp, 0);
        }));
        SCRIPT.add(new Step("", 10, Cam.CLOSE, p -> setUse(true), NOTHING));
        SCRIPT.add(new Step("water", 4, Cam.CLOSE, NONE, NOTHING));
        SCRIPT.add(new Step("jet", 9, Cam.HAND, NONE, NOTHING));
        SCRIPT.add(new Step("", 14, Cam.CLOSE, p -> setUse(false), NOTHING));
        SCRIPT.add(new Step("", 10, Cam.CLOSE, p -> focus = false, p -> {
            var data = p.getData(ModAttachments.SPELL_DATA.get());
            data.setLoadoutSpell(0, followUp);
            castsBefore = data.getCastCount(followUp);
        }));
        SCRIPT.add(new Step("", 10, Cam.CLOSE, p -> setUse(true), NOTHING));
        SCRIPT.add(new Step("gather", 4, Cam.HAND, NONE, NOTHING));
        SCRIPT.add(new Step("", 1, Cam.CLOSE, p -> setUse(false), NOTHING));
        SCRIPT.add(new Step("strike", 3, Cam.CLOSE, NONE, NOTHING));
        SCRIPT.add(new Step("reaction", 4, Cam.CLOSE, NONE, p -> report(p, followUp)));
        SCRIPT.add(new Step("detail", 3, Cam.TARGET, NONE, p -> {
            for (var target : p.level().getEntitiesOfClass(at.koopro.wizardsandbeasts.entity.dummy.DuellingDummyEntity.class,
                    p.getBoundingBox().inflate(6))) {
                LOGGER.info("Spell showcase: {} effects {} burning {}", followUp, target.getActiveEffects(), target.isOnFire());
            }
        }));
        SCRIPT.add(new Step("", 36, Cam.TARGET, NONE, NOTHING));
    }

    private static void setUse(boolean down) {
        holding = down;
        Minecraft.getInstance().options.keyUse.setDown(down);
    }

    // ------------------------------------------------------------------ server side

    /** Rebuilds the lane, clears it of everything but the caster, stands a fresh dummy and readies the spell. */
    private static void prepare(ServerPlayer p, String spellId) {
        ServerLevel level = p.level();
        // The Unforgivables draw their beam with the module off but do nothing; the capture needs them to act.
        at.koopro.wizardsandbeasts.module.ModuleManager.overrideCached(
                at.koopro.wizardsandbeasts.module.Module.DARK_ARTS, at.koopro.wizardsandbeasts.module.ModuleState.ENABLED);
        buildLane(level);
        AABB lane = new AABB(-8, STAGE_Y - 4, -12, WALL_X + 8, STAGE_Y + 16, 12);
        for (Entity e : level.getEntities((Entity) null, lane, e -> !(e instanceof Player))) {
            e.discard();
        }
        var dummy = ModEntities.DUELLING_DUMMY.get().create(level, EntitySpawnReason.COMMAND);
        if (dummy != null) {
            dummy.snapTo(DUMMY_X, STAGE_Y, 0.5, 90.0F, 0.0F);
            level.addFreshEntity(dummy);
        }
        p.setGameMode(GameType.SURVIVAL);
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        p.setDeltaMovement(0, 0, 0);
        p.teleportTo(level, CASTER_X, STAGE_Y, 0.5, Set.of(), -90.0F, AIM_PITCH, true);
        if (!(p.getMainHandItem().getItem() instanceof at.koopro.wizardsandbeasts.item.wand.WandItem)) {
            WizardTestSupport.giveBondedWand(p);
        }
        WizardTestSupport.settleAllegiance(p);
        var data = p.getData(ModAttachments.SPELL_DATA.get());
        data.setLoadoutSpell(0, spellId);
        data.setActiveSlot(0);
        data.setCooldown(spellId, 0L);
        data.setGlobalCooldownEndTick(0L);
        castsBefore = data.getCastCount(spellId);
    }

    /** The spell's cast count when it was readied, so the report can tell whether the server took the cast. */
    private static int castsBefore;

    /** The caster looks just above the dummy's chest from eye height, ten blocks off. */
    private static final float AIM_PITCH = 3.0F;

    private static void report(ServerPlayer p, String spellId) {
        var data = p.getData(ModAttachments.SPELL_DATA.get());
        // The cast counter, not the cooldown: a short cooldown has run out by the time the aftermath is shot.
        boolean cast = data.getCastCount(spellId) > castsBefore || data.isOnCooldown(spellId, p.level().getGameTime());
        Spell spell = Spells.byId(spellId);
        LOGGER.info("Spell showcase: {} [{}] {}", spellId,
                spell == null ? "?" : spell.getProperties().getCastType(), cast ? "CAST" : "NOT CAST");
    }

    /** A stone lane, open sky above, a four-material wall at its end and a pool in front of the wall. */
    private static void buildLane(ServerLevel level) {
        for (int x = -8; x <= WALL_X + 6; x++) {
            for (int z = -10; z <= 10; z++) {
                level.setBlock(new BlockPos(x, STAGE_Y - 1, z), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(x, STAGE_Y - 2, z), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = 0; y <= 10; y++) {
                    level.setBlock(new BlockPos(x, STAGE_Y + y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        Block[] materials = {Blocks.STONE_BRICKS, Blocks.OAK_PLANKS, Blocks.IRON_BLOCK, Blocks.GLASS};
        for (int z = -6; z <= 6; z++) {
            Block material = materials[Math.floorMod(z + 6, 13) * materials.length / 13];
            for (int y = 0; y <= 5; y++) {
                level.setBlock(new BlockPos(WALL_X, STAGE_Y + y, z), material.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (int x = WALL_X - 3; x <= WALL_X - 1; x++) {
            for (int z = 2; z <= 6; z++) {
                level.setBlock(new BlockPos(x, STAGE_Y - 1, z), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static void buildStage(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        ServerLevel level = player.level();
        server.setDifficulty(Difficulty.PEACEFUL, true);
        level.setWeatherParameters(24000, 0, false, false);
        level.setDayTime(6000);
        buildLane(level);
        player.teleportTo(level, CASTER_X, STAGE_Y, 0.5, Set.of(), -90.0F, AIM_PITCH, true);
        WizardTestSupport.makeWandkind(player);
        WizardTestSupport.grantNewts(player);
        WizardTestSupport.giveBondedWand(player);
        WizardTestSupport.settleAllegiance(player);
        var data = player.getData(ModAttachments.SPELL_DATA.get());
        for (Spell spell : Spells.all()) {
            data.learnSpell(spell.getId());
        }
    }

    // ------------------------------------------------------------------ client side

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!ENABLED || opened || !(event.getScreen() instanceof TitleScreen)) {
            return;
        }
        opened = true;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        mc.options.bobView().set(false);
        // Spell particles are the subject: every one of them, not the capped few other harnesses keep.
        // WB_SPELL_SHOWCASE_PARTICLES=decreased|minimal photographs the reduced settings (VFX budget check).
        String particles = System.getenv().getOrDefault("WB_SPELL_SHOWCASE_PARTICLES", "all");
        mc.options.particles().set(switch (particles.toLowerCase(Locale.ROOT)) {
            case "minimal" -> net.minecraft.server.level.ParticleStatus.MINIMAL;
            case "decreased" -> net.minecraft.server.level.ParticleStatus.DECREASED;
            default -> net.minecraft.server.level.ParticleStatus.ALL;
        });
        mc.debugEntries.setStatus(net.minecraft.client.gui.components.debug.DebugScreenEntries.ENTITY_HITBOXES,
                net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.NEVER);
        GLFW.glfwSetWindowSize(mc.getWindow().handle(), 1280, 720);
        stage = Stage.LOADING;
        wait = -1;
        if (ELEMENTS) {
            String name = "elements_" + Long.toHexString(System.currentTimeMillis());
            var config = net.minecraft.world.level.WorldDataConfiguration.DEFAULT;
            var rules = new net.minecraft.world.level.gamerules.GameRules(config.enabledFeatures());
            mc.createWorldOpenFlows().createFreshLevel(name, new net.minecraft.world.level.LevelSettings(name,
                            GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, config),
                    new net.minecraft.world.level.levelgen.WorldOptions(271828182, true, false),
                    net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions, new TitleScreen());
            return;
        }
        String world = System.getenv().getOrDefault("WB_SPELL_SHOWCASE_WORLD", "wb_entity_showcase");
        mc.createWorldOpenFlows().openWorld(world, () -> stage = Stage.DONE);
    }

    @SubscribeEvent
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!ENABLED || stage != Stage.RUNNING || player == null) {
            return;
        }
        player.setYRot(-90.0F);
        player.setYHeadRot(-90.0F);
        player.setYBodyRot(-90.0F);
        player.setXRot(AIM_PITCH);
        // Vanilla lets go of a use whose key is not down; keep it down for the whole hold.
        Minecraft.getInstance().options.keyUse.setDown(holding);
        if (ELEMENTS) Minecraft.getInstance().options.keyShift.setDown(focus);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!ENABLED || stage == Stage.IDLE || stage == Stage.DONE) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || server == null) {
            return;
        }
        if (mc.screen instanceof PauseScreen || (ELEMENTS && mc.screen instanceof at.koopro.wizardsandbeasts.client.heritage.gui.HeritageSelectionScreen)) {
            mc.setScreen(null);
        }
        if (stage == Stage.LOADING && wait < 0) {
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
            spells = chooseSpells();
            LOGGER.info("Spell showcase: {} spells into {}", spells.size(), out());
            if (spells.isEmpty()) {
                stage = Stage.DONE;
                mc.stop();
                return;
            }
            stage = Stage.RUNNING;
            spellIndex = 0;
            step = 0;
            buildScript(spells.getFirst());
            begin(mc, server);
            return;
        }
        if (SCRIPT.get(step).shoots()) {
            mc.gui.getChat().clearMessages(false);
            mc.getToastManager().clear();
            if (!ELEMENTS) mc.options.hideGui = true;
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
        String name = shotName(spells.get(spellIndex)) + "__" + SCRIPT.get(step).shot() + ".png";
        Path file = mc.gameDirectory.toPath().resolve(out()).resolve(name);
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("Spell showcase: cannot write {}", file, e);
            }
        }));
        MinecraftServer server = mc.getSingleplayerServer();
        if (server != null) {
            advance(mc, server);
        }
    }

    private static Path out() {
        return Path.of(Screenshot.SCREENSHOT_DIR, "spell_showcase");
    }

    private static void advance(Minecraft mc, MinecraftServer server) {
        step++;
        if (step >= SCRIPT.size()) {
            step = 0;
            spellIndex++;
            if (spellIndex >= spells.size()) {
                stage = Stage.DONE;
                setUse(false);
                LOGGER.info("Spell showcase: done");
                mc.stop();
                return;
            }
            buildScript(spells.get(spellIndex));
        }
        begin(mc, server);
    }

    private static void begin(Minecraft mc, MinecraftServer server) {
        Step current = SCRIPT.get(step);
        // Change the HUD before the camera settles. Otherwise its first frame has no drawn wand
        // tip to anchor the beam and the screenshot catches the shoulder fallback.
        if (ELEMENTS) mc.options.hideGui = current.cam() != Cam.HAND;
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

    /** Puts the client's view on an invisible stand placed for the step's camera. */
    private static void follow(LocalPlayer player, Cam cam) {
        Minecraft mc = Minecraft.getInstance();
        if (cam == Cam.HAND) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (mc.getCameraEntity() != player) mc.setCameraEntity(player);
            lastCam = cam;
            return;
        }
        if (camera == null || camera.level() != mc.level) {
            camera = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
            camera.setInvisible(true);
        }
        double y = STAGE_Y;
        double camX;
        double camY;
        double camZ;
        double lookX;
        double lookY;
        double lookZ;
        switch (cam) {
            case SHOULDER -> {
                camX = CASTER_X - 2.6;
                camY = y + 2.3;
                camZ = 1.6;
                lookX = DUMMY_X;
                lookY = y + 1.2;
                lookZ = 0.5;
            }
            case WALL -> {
                camX = WALL_X - 4.0;
                camY = y + 2.0;
                camZ = 6.5;
                lookX = WALL_X;
                lookY = y + 1.4;
                lookZ = 0.0;
            }
            case CASTER -> {
                camX = CASTER_X + 2.0;
                camY = y + 1.8;
                camZ = 4.5;
                lookX = CASTER_X + 1.5;
                lookY = y + 1.3;
                lookZ = 0.5;
            }
            case CLOSE -> {
                camX = (CASTER_X + DUMMY_X) / 2.0;
                camY = y + 1.9;
                camZ = 4.0;
                lookX = camX;
                lookY = y + 1.4;
                lookZ = 0.5;
            }
            case TARGET -> {
                camX = DUMMY_X - 2.5;
                camY = y + 1.8;
                camZ = 4.2;
                lookX = DUMMY_X;
                lookY = y + 1.1;
                lookZ = 0.5;
            }
            default -> {
                camX = (CASTER_X + DUMMY_X) / 2.0;
                camY = y + 2.2;
                camZ = 9.0;
                lookX = camX;
                lookY = y + 1.2;
                lookZ = 0.5;
            }
        }
        double dx = lookX - camX;
        double dy = lookY - camY;
        double dz = lookZ - camZ;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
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
        // A new camera position is a cut, not a pan: without the snap a shot one tick after a switch caught the
        // stand halfway between the two places.
        if (mc.getCameraEntity() != camera || cam != lastCam) {
            lastCam = cam;
            mc.setCameraEntity(camera);
            camera.xo = camX;
            camera.yo = camY - camera.getEyeHeight();
            camera.zo = camZ;
            camera.yRotO = yaw;
            camera.xRotO = camera.getXRot();
        }
    }
}
