package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity;
import at.koopro.wizardsandbeasts.entity.wizard.SnatcherEntity;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.item.wand.WandItem;
import at.koopro.wizardsandbeasts.wand.stat.WandCore;
import at.koopro.wizardsandbeasts.wand.stat.WandFlexibility;
import at.koopro.wizardsandbeasts.wand.stat.WandLength;
import at.koopro.wizardsandbeasts.wand.stat.WandWood;
import at.koopro.wizardsandbeasts.snatcher.camp.SnatcherCamp;
import at.koopro.wizardsandbeasts.snatcher.camp.SnatcherCampData;
import at.koopro.wizardsandbeasts.snatcher.camp.SnatcherCamps;
import at.koopro.wizardsandbeasts.snatcher.camp.SnatcherCaptives;
import at.koopro.wizardsandbeasts.snatcher.camp.blueprint.CampBlueprint;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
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
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Takes a real client to naturally generated Snatcher camps: finds a few, holds each against its drawing, looks for
 * trunks with nothing under them, photographs the first by day and by night, and is carried off to its cage.
 * Shots go to {@code screenshots/camp_walk}. Development only, inert unless {@code WB_CAMP_WALK} is set.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class CampWalkCapture {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String MODE = System.getenv().getOrDefault("WB_CAMP_WALK", "");
    private static final boolean ENABLED = !MODE.isEmpty() && !FMLEnvironment.isProduction();
    private static final String WORLD = "camp_walk";
    /** Where to look for a camp from: far enough apart for different woods. */
    private static final int[][] FROM = {{0, 0}, {6000, 0}, {0, 6000}, {-6000, -6000}};

    private record Step(String shot, int ticks, Consumer<ServerPlayer> server) {}

    private static final List<Step> script = new ArrayList<>();
    private static BlockPos origin = BlockPos.ZERO;
    private static BlockPos near = BlockPos.ZERO;
    private static boolean opened;
    private static int stage;
    private static int wait;
    private static int step;
    private static boolean captureThisFrame;

    private CampWalkCapture() {}

    private static void act(int ticks, Consumer<ServerPlayer> server) {
        script.add(new Step("", ticks, server));
    }

    /** Stands at local feet, looks at a local point, and takes a picture once the chunks are drawn. */
    private static void shot(String name, double x, double y, double z, double tx, double ty, double tz) {
        act(30, p -> look(p, x, y, z, tx, ty, tz));
        script.add(new Step(name, 10, p -> {}));
    }

    private static void start(ServerPlayer p) {
        p.setGameMode(GameType.SPECTATOR);
        ServerLevel level = p.level().getServer().overworld();
        level.setWeatherParameters(100000, 0, false, false);
        time(6000);
        for (int i = FROM.length - 1; i >= 0; i--) {
            int at = i;
            act(60, q -> find(q, FROM[at][0], FROM[at][1]));
            act(5, CampWalkCapture::arrive);
            act(240, q -> look(q, 17, 30, -14, 17, 0, 17));
            act(20, q -> compare(q, at));
            shot("camp" + i + "_north", 17, 26, -12, 17, 0, 18);
            shot("camp" + i + "_south", 40, 18, 44, 17, 0, 17);
            shot("camp" + i + "_edge", 1.5, 3, 34, 18, 1, 14);
        }
        // The first camp in detail; the loop above ends with it.
        details("day_");
        time(18000);
        act(60, q -> {});
        shot("night_above", 40, 18, 44, 17, 0, 17);
        details("night_");
        time(6000);
        capture();
    }

    private static void time(int of) {
        act(5, p -> p.level().getServer().overworld().setDayTime(of));
    }

    private static void details(String when) {
        shot(when + "fire", 11, 2.2, 22, 18, 1, 13);
        shot(when + "tent_front", 17, 1.4, 14, 17, 2, 6);
        shot(when + "tent_inside", 17.5, 1, 9, 17.5, 1.4, 4);
        shot(when + "cage_outside", 19.5, 1.6, 17, 26, 2, 22);
        shot(when + "cage_back", 32.5, 1.2, 26, 27, 1.6, 22);
        shot(when + "cage_inside", 25.6, 1, 21.6, 29, 1.6, 23.6);
        shot(when + "pens", 21, 2, 13, 27, 1.5, 7);
        shot(when + "smuggler", 25.6, 1, 16, 29.5, 1.6, 15.5);
        shot(when + "patron", 14.5, 1, 22.4, 14.5, 1.6, 28);
    }

    private static void capture() {
        act(40, p -> {
            look(p, 17.5, 1, 14, 17, 1.5, 9);
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().setItem(0, WandItem.createWand(WandWood.HOLLY, WandCore.PHOENIX_FEATHER, WandLength.STANDARD, WandFlexibility.PLIANT));
        });
        script.add(new Step("hud_duel", 30, p -> {}));
        act(4, p -> {
            boolean taken = p.level().getEntitiesOfClass(SnatcherEntity.class, p.getBoundingBox().inflate(24.0)).stream()
                    .anyMatch(one -> SnatcherCaptives.spareFrom(one, p));
            LOGGER.info("Camp walk: carried off {} (or already on the way)", taken);
        });
        script.add(new Step("hud_black", 6, p -> {}));
        script.add(new Step("hud_opening", 30, p -> {}));
        script.add(new Step("hud_waking", 34, p -> {}));
        act(10, p -> {
            SnatcherCamp camp = SnatcherCamp.of(p.level(), origin);
            LOGGER.info("Camp walk: woke at {} with {} hearts, captive {}, in the chest {}", p.blockPosition().subtract(origin),
                    p.getHealth() / 2, SnatcherCampData.get(p.level()).captive(p.getUUID()),
                    camp == null || camp.strongbox(p.level()) == null ? "?" : camp.strongbox(p.level()).getItem(0));
        });
    }

    private static void find(ServerPlayer p, int x, int z) {
        ServerLevel level = p.level().getServer().overworld();
        long began = System.nanoTime();
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(SnatcherCamps.CAMP_KEY);
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(structure),
                new BlockPos(x, 70, z), 60, false);
        LOGGER.info("Camp walk: nearest to {} {} is {} after {} ms", x, z, found == null ? null : found.getFirst(),
                (System.nanoTime() - began) / 1_000_000);
        if (found == null) {
            return;
        }
        BlockPos at = found.getFirst();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                level.getChunk((at.getX() >> 4) + dx, (at.getZ() >> 4) + dz);
            }
        }
        near = at;
    }

    /** A little later: generation tells the level's record through the server's queue. */
    private static void arrive(ServerPlayer p) {
        ServerLevel level = p.level().getServer().overworld();
        BlockPos at = near;
        SnatcherCampData.get(level).camps().stream()
                .min(java.util.Comparator.comparingDouble(camp -> camp.origin().distSqr(new BlockPos(at.getX(), camp.origin().getY(), at.getZ()))))
                .ifPresentOrElse(camp -> {
                    origin = camp.origin();
                    LOGGER.info("Camp walk: camp at {} in {}", origin, level.getBiome(origin.offset(17, 1, 17)).getRegisteredName());
                }, () -> LOGGER.error("Camp walk: no camp in the level's record"));
    }

    /** Every block against the drawing, trunks with nothing under them, and who is there. */
    private static void compare(ServerPlayer p, int number) {
        ServerLevel level = p.level().getServer().overworld();
        SnatcherCamp camp = SnatcherCamp.of(level, origin);
        if (camp == null) {
            return;
        }
        Map<String, Integer> other = new TreeMap<>();
        Map<String, String> where = new TreeMap<>();
        for (int x = 0; x < CampBlueprint.SIZE; x++) {
            for (int z = 0; z < CampBlueprint.SIZE; z++) {
                for (int y = 0; y < CampBlueprint.HEIGHT; y++) {
                    String drawn = camp.plan().state(x, y, z);
                    if (drawn.isEmpty()) {
                        continue;
                    }
                    String name = drawn.contains("[") ? drawn.substring(0, drawn.indexOf('[')) : drawn;
                    String found = BuiltInRegistries.BLOCK.getKey(level.getBlockState(origin.offset(x, y, z)).getBlock()).toString();
                    if (!found.equals(name)) {
                        other.merge(name + " -> " + found, 1, Integer::sum);
                        where.putIfAbsent(name + " -> " + found, x + " " + y + " " + z);
                    }
                }
            }
        }
        List<BlockPos> hanging = new ArrayList<>();
        int crowns = 0;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-6, 1, -6), origin.offset(CampBlueprint.SIZE + 5, 40, CampBlueprint.SIZE + 5))) {
            BlockState state = level.getBlockState(pos);
            boolean over = camp.plan().state(pos.getX() - origin.getX(), 1, pos.getZ() - origin.getZ()).isEmpty();
            if (state.is(BlockTags.LOGS) && pos.getY() > origin.getY() + CampBlueprint.HEIGHT && !over) {
                hanging.add(pos.subtract(origin).immutable());
            }
            if (state.is(BlockTags.LEAVES) && state.getValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE) >= 7) {
                crowns++;
            }
        }
        LOGGER.info("Camp walk: camp {} differs {} first at {}; trunks above it {}; leaves nobody holds {}", number, other, where,
                hanging, crowns);
        StringBuilder who = new StringBuilder();
        for (Entity one : level.getEntities((Entity) null, new AABB(origin).expandTowards(CampBlueprint.SIZE, 12, CampBlueprint.SIZE)
                .inflate(6), entity -> entity instanceof Mob)) {
            String name = one instanceof DuellingWizardEntity wizard && wizard.kind() != null ? "" + wizard.getDisplayName().getString()
                    : one instanceof SettlementNpcEntity npc ? npc.getDisplayName().getString() : one.getType().toShortString();
            who.append(' ').append(name).append('@').append(one.blockPosition().subtract(origin).toShortString().replace(" ", ""));
        }
        LOGGER.info("Camp walk: there are{}", who);
    }

    private static void look(ServerPlayer p, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x;
        double dy = ty - (y + 1.62);
        double dz = tz - z;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
        float pitch = (float) -(Mth.atan2(dy, Math.hypot(dx, dz)) * Mth.RAD_TO_DEG);
        p.teleportTo(p.level().getServer().overworld(), origin.getX() + x, origin.getY() + y, origin.getZ() + z, Set.of(),
                yaw, pitch, false);
    }

    // ── the client's side ────────────────────────────────────────────────────

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!ENABLED || opened || !(event.getScreen() instanceof TitleScreen)) {
            return;
        }
        opened = true;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        GLFW.glfwSetWindowSize(mc.getWindow().handle(), 1280, 720);
        stage = 1;
        wait = 200;
        act(5, CampWalkCapture::start);
        long seed = Long.parseLong(System.getenv().getOrDefault("WB_CAMP_WALK_SEED", "271828182"));
        var rules = new net.minecraft.world.level.gamerules.GameRules(
                net.minecraft.world.level.WorldDataConfiguration.DEFAULT.enabledFeatures());
        mc.createWorldOpenFlows().createFreshLevel(WORLD, new net.minecraft.world.level.LevelSettings(WORLD,
                        GameType.CREATIVE, false, net.minecraft.world.Difficulty.NORMAL, true, rules,
                        net.minecraft.world.level.WorldDataConfiguration.DEFAULT),
                new net.minecraft.world.level.levelgen.WorldOptions(seed, true, false),
                net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions, new TitleScreen());
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!ENABLED || stage == 0 || stage == 3) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        // A saved world may ask before it opens, and a new character meets the heritage choice.
        if (mc.screen != null && !(mc.screen instanceof PauseScreen) && !(mc.screen instanceof TitleScreen)) {
            for (var child : mc.screen.children()) {
                if (child instanceof net.minecraft.client.gui.components.Button button
                        && button.getMessage().getString().matches("(?i).*(proceed|continue|yes|open|know what).*")) {
                    LOGGER.info("Camp walk: pressing {}", button.getMessage().getString());
                    button.onPress(new net.minecraft.client.input.KeyEvent(
                            com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
                    break;
                }
            }
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || server == null) {
            return;
        }
        if (mc.screen != null && !(mc.screen instanceof at.koopro.wizardsandbeasts.client.location.LocationScreen)
                && !(mc.screen instanceof at.koopro.wizardsandbeasts.client.snatcher.CarriedOffScreen)) {
            mc.setScreen(null);
        }
        if (captureThisFrame || --wait > 0) {
            return;
        }
        if (stage == 1) {
            stage = 2;
            begin(mc, server);
        } else if (!script.get(step).shot().isEmpty()) {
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
        String name = script.get(step).shot();
        Path file = mc.gameDirectory.toPath().resolve(Path.of(Screenshot.SCREENSHOT_DIR, "camp_walk", name + ".png"));
        LOGGER.info("Camp walk: shot {} at light {}", name,
                mc.level == null ? -1 : mc.level.getMaxLocalRawBrightness(mc.player.blockPosition()));
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("Camp walk: cannot write {}", file, e);
            }
        }));
        MinecraftServer server = mc.getSingleplayerServer();
        if (server != null) {
            advance(mc, server);
        }
    }

    private static void advance(Minecraft mc, MinecraftServer server) {
        step++;
        if (step >= script.size()) {
            stage = 3;
            LOGGER.info("Camp walk: done");
            mc.stop();
            return;
        }
        begin(mc, server);
    }

    /** Runs a step on the server and counts its ticks from when it is done: a step may add further ones. */
    private static void begin(Minecraft mc, MinecraftServer server) {
        Step current = script.get(step);
        mc.options.hideGui = !current.shot().startsWith("hud_");
        if (!current.shot().isEmpty()) {
            wait = current.ticks();
            return;
        }
        wait = Integer.MAX_VALUE;
        var uuid = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            try {
                if (player != null) {
                    current.server().accept(player);
                }
            } catch (RuntimeException e) {
                LOGGER.error("Camp walk: step {} failed", step, e);
            }
            mc.execute(() -> wait = current.ticks());
        });
    }
}
