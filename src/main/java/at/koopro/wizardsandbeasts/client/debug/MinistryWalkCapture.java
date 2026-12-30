package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageAPI;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.ministry.building.DepartmentWings;
import at.koopro.wizardsandbeasts.client.ministry.gui.LiftScreen;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import at.koopro.wizardsandbeasts.ministry.building.MinistryBuilding;
import at.koopro.wizardsandbeasts.ministry.building.MinistryBuildingData;
import at.koopro.wizardsandbeasts.ministry.building.MinistryLifts;
import at.koopro.wizardsandbeasts.ministry.building.blueprint.MinistryBlueprint;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.ability.PlayerAbilityHelper;
import at.koopro.wizardsandbeasts.client.ministry.gui.BoxDepartureScreen;
import at.koopro.wizardsandbeasts.client.ministry.gui.MinistryDescentScreen;
import at.koopro.wizardsandbeasts.client.ministry.gui.TelephoneScreen;
import at.koopro.wizardsandbeasts.entity.beast.ThestralEntity;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import at.koopro.wizardsandbeasts.registry.FurnitureBlocks;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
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
 * Walks a real client through the Ministry of Magic in a fresh world: the telephone box where the world put it, the
 * number dialled, the Atrium, a ride in the lift, every office from its door, the Department of Mysteries and the
 * courtroom. Shots go to {@code screenshots/ministry_walk}; what is measured goes to the log as "Ministry walk".
 *
 * <p>Development only, inert unless {@code WB_MINISTRY_WALK} is set; {@code WB_MINISTRY_WALK_SEED} picks the world.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class MinistryWalkCapture {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean ENABLED = System.getenv("WB_MINISTRY_WALK") != null && !FMLEnvironment.isProduction();

    private record Step(String shot, int ticks, Consumer<ServerPlayer> server) {}

    private static final List<Step> SCRIPT = new ArrayList<>(script());
    private static boolean opened;
    private static boolean verifiedProbe;
    private static String lastPrompt = "";
    private static int stage;
    private static int wait;
    private static int step;
    private static boolean captureThisFrame;

    private MinistryWalkCapture() {}

    // Optional real-input court route. Camera-only inspections come after the walk.
    private static Vec3 target;
    private static int walkTicks;

    private static void walk(List<Step> steps, double x, double z) {
        steps.add(new Step("", 10, p -> Minecraft.getInstance().execute(() -> {
            target = new Vec3(x + .5, 0, z + .5);
            walkTicks = 0;
        })));
    }

    private static void face(List<Step> steps, String name, float yaw, float pitch) {
        steps.add(new Step("", 23, p -> Minecraft.getInstance().execute(() -> {
            var player = Minecraft.getInstance().player;
            player.setYRot(yaw);
            player.setXRot(pitch);
        })));
        steps.add(new Step(name, 3, p -> {}));
    }

    private static void click(BlockPos pos, Direction side) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).relative(side, .45), side, pos, false)));
    }

    private static List<Step> courtWalk() {
        List<Step> steps = new ArrayList<>();
        if ("study".equals(System.getenv("WB_MINISTRY_COURT"))) {
            steps.add(new Step("", 22, p -> {
                p.setGameMode(GameType.CREATIVE);
                chooseHeritage(p);
                Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.fov().set(70));
            }));
            look(steps, "door", 51.4, 17, 18.5, 90, -11, 90);
            look(steps, "aisle", 46.5, 17, 18.5, 90, -7, 42);
            look(steps, "rack", 45.4, 17.45, 16.65, 144, -5, 42);
            look(steps, "band", 46.48, 17.08, 15.65, 178, 8, 42);
            look(steps, "chair", 56.9, 3, 17.6, -29, 11, 50);
            look(steps, "hearing", 58.5, 3, 25.5, 180, 0, 40);
            look(steps, "desk", 61.5, 86, 16.4, 180, 9, 45);
            look(steps, "memo-detail", 62.55, 87.6, 14.85, 142, 41, 32);
            look(steps, "gallery", 46.5, 17, 18.5, 90, 0, 40);
            steps.add(new Step("", 25, p -> {
                p.setGameMode(GameType.SURVIVAL);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(
                        at.koopro.wizardsandbeasts.registry.FurnitureBlocks.MINISTRY_MEMO.get()));
            }));
            steps.add(new Step("held-first", 20, p -> {}));
            steps.add(new Step("", 12, p -> Minecraft.getInstance().execute(() ->
                    Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT))));
            steps.add(new Step("held-third", 20, p -> {}));
            steps.add(new Step("", 12, p -> Minecraft.getInstance().execute(() -> {
                var mc = Minecraft.getInstance();
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            })));
            steps.add(new Step("held-inventory", 18, p -> {}));
            steps.add(new Step("", 180, p -> {
                p.setGameMode(GameType.CREATIVE);
                Minecraft.getInstance().execute(() -> Minecraft.getInstance().reloadResourcePacks());
            }));
            look(steps, "rack-reloaded", 45.4, 17.45, 16.65, 144, -5, 42);
            look(steps, "chair-reloaded", 56.9, 3, 17.6, -29, 11, 40);
            look(steps, "memo-reloaded", 61.5, 86, 16.4, 180, 9, 35);
            return List.copyOf(steps);
        }
        if ("fountain".equals(System.getenv("WB_MINISTRY_COURT"))) {
            steps.add(new Step("", 22, p -> {
                p.setGameMode(GameType.CREATIVE);
                chooseHeritage(p);
            }));
            look(steps, "court_arrival", 9.5, 27, 19.5, -90, -10, 100);
            look(steps, "court_figures", 29.5, 28, 19.5, -90, -12, 60);
            look(steps, "court_mages", 34.5, 28, 17.5, -128, -14, 60);
            look(steps, "court_beings", 34.5, 28, 21.5, -55, -8, 60);
            look(steps, "court_pool", 36.5, 31, 29.5, -112, 22, 60);
            look(steps, "court_dome", 38.5, 27, 19.5, -90, -62, 60);
            look(steps, "court_back", 60.5, 29, 19.5, 90, -8, 60);
            return List.copyOf(steps);
        }
        if ("maps".equals(System.getenv("WB_MINISTRY_COURT"))) {
            steps.add(new Step("", 60, p -> {
                p.setGameMode(GameType.CREATIVE);
                chooseHeritage(p);
                p.teleportTo(p.level().getServer().getLevel(MinistryBuilding.LEVEL), 49.5, 27, 19.5, Set.of(), 0, 0, false);
            }));
            steps.add(new Step("", 10, MinistryWalkCapture::wallMaps));
            return List.copyOf(steps);
        }
        if (surveyOnly()) {
            steps.add(new Step("", 90, p -> {
                var world = p.level().getServer().getLevel(MinistryBuilding.LEVEL);
                p.teleportTo(world, 49.5, 27, 19.5, Set.of(), 0, 0, false);
            }));
        }
        boolean props = "props".equals(System.getenv("WB_MINISTRY_COURT"));
        if (!props) steps.add(new Step("", 40, MinistryWalkCapture::survey));
        if ("restart".equals(System.getenv("WB_MINISTRY_COURT")) && System.getenv("WB_MINISTRY_PROPS") != null) {
            steps.add(new Step("", 20, MinistryWalkCapture::propStudy));
            return List.copyOf(steps);
        }
        if ("rooms".equals(System.getenv("WB_MINISTRY_COURT"))) {
            steps.add(new Step("", 35, p -> {
                p.setGameMode(GameType.SURVIVAL);
                chooseHeritage(p);
                p.teleportTo(p.level().getServer().getLevel(MinistryBuilding.LEVEL), 49.5, 94, 30.5, Set.of(), 0, 0, false);
            }));
            addVisits(steps);
            return List.copyOf(steps);
        }
        if (surveyOnly()) {
            steps.add(new Step("", 40, MinistryWalkCapture::logStaff));
            return List.copyOf(steps);
        }
        steps.add(new Step("", 140, MinistryWalkCapture::findBox));
        steps.add(new Step("", 70, p -> atBox(p, 3, 0, 0)));
        steps.add(new Step("street", 5, p -> {}));
        steps.add(new Step("", 35, p -> click(box(p), MinistryBuildingData.get(p.level().getServer()).boxFacing())));
        steps.add(new Step("telephone", 3, p -> {}));
        steps.add(new Step("", 125, p -> Minecraft.getInstance().execute(MinistryWalkCapture::dial)));
        steps.add(new Step("", 30, p -> {
            logArrival(p);
            if (p.level().dimension() != MinistryBuilding.LEVEL) {
                LOGGER.error("Ministry walk: telephone failed");
                Minecraft.getInstance().execute(() -> Minecraft.getInstance().stop());
                return;
            }
            p.setGameMode(GameType.SURVIVAL);
        }));
        face(steps, "arrival", -90, -14);
        if (props) {
            steps.add(new Step("", 40, MinistryWalkCapture::survey));
            steps.add(new Step("", 20, MinistryWalkCapture::propStudy));
            returnFromStudy(steps);
            return List.copyOf(steps);
        }
        walk(steps, 16, 19);
        face(steps, "hearth", 184, -9);
        face(steps, "arch", -90, -19);
        walk(steps, 28, 19);
        face(steps, "court", -90, -12);
        face(steps, "wizard", -124, -13);
        face(steps, "centaur", -59, -10);
        walk(steps, 46, 19);
        face(steps, "tower", -137, -34);
        walk(steps, 65, 19);
        face(steps, "gate", -90, -7);
        walk(steps, 91, 19);
        face(steps, "landing", -90, 0);
        walk(steps, 96, 19);
        steps.add(new Step("", 24, p -> click(new BlockPos(96, 28, 18), Direction.SOUTH)));
        steps.add(new Step("panel", 5, p -> {}));
        steps.add(new Step("", 95, p -> Minecraft.getInstance().execute(() -> {
            if (Minecraft.getInstance().screen instanceof LiftScreen screen) {
                screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_2, 0, 0));
            } else LOGGER.error("Ministry walk: missing lift screen");
        })));
        steps.add(new Step("", 8, p -> LOGGER.info("Ministry walk: lift arrival {}", p.position())));
        walk(steps, 92, 19);
        walk(steps, 92, 24);
        walk(steps, 49, 24);
        face(steps, "gallery", 0, -6);
        walk(steps, 49, 30);
        face(steps, "branch", 90, -5);
        addVisits(steps);
        position(steps, 96, MinistryBlueprint.floor(7), 19, 90);
        steps.add(new Step("", 60, p -> LOGGER.info("Ministry walk: lift to nine {}", MinistryLifts.call(p, 9))));
        walk(steps, 92, 19);
        walk(steps, 92, 18);
        walk(steps, 85, 18);
        face(steps, "court_stairs", 0, 29);
        walk(steps, 85, 35);
        walk(steps, 58, 35);
        face(steps, "court_cells", 100, 0);
        walk(steps, 58, 31);
        steps.add(new Step("", 14, p -> click(new BlockPos(58, 3, 29), Direction.SOUTH)));
        walk(steps, 58, 26);
        face(steps, "court_ten", 180, -10);
        position(steps, 71, 17, 18, 90);
        steps.add(new Step("", 14, p -> click(new BlockPos(68, 17, 18), Direction.EAST)));
        walk(steps, 60, 18);
        face(steps, "black_doors", 112, -5);
        steps.add(new Step("", 8, p -> p.setGameMode(GameType.CREATIVE)));
        look(steps, "prophecies", 50.5, 17, 18.5, 90, -12, 28);
        look(steps, "time", 60.5, 17, 28.5, 0, -8, 28);
        look(steps, "veil", 28.5, 17, 18.5, 90, 6, 28);
        returnFromStudy(steps);
        return List.copyOf(steps);
    }

    /** Or the choice of a heritage opens again in every new dimension, over whatever is to be seen. */
    private static void chooseHeritage(ServerPlayer p) {
        if (!HeritageAPI.hasHeritageSelected(p)) {
            HeritageAPI.commit(p, Heritage.WIZARDKIND, HeritageVariant.HALF_BLOOD);
        }
    }

    private static void returnFromStudy(List<Step> steps) {
        steps.add(new Step("", 30, MinistryWalkCapture::logStaff));
        steps.add(new Step("", 40, MinistryWalkCapture::toTheBox));
        steps.add(new Step("", 90, p -> click(MinistryBuilding.pos(MinistryBuilding.blueprint().spot("box")), Direction.EAST)));
        steps.add(new Step("", 10, p -> LOGGER.info("Ministry walk: return {} {}, expected {}",
                p.level().dimension().identifier(), p.blockPosition(),
                box(p).relative(MinistryBuildingData.get(p.level().getServer()).boxFacing()))));
        steps.add(new Step("returned", 4, p -> {}));
    }

    private static void propStudy(ServerPlayer player) {
        ServerLevel level = player.level().getServer().getLevel(MinistryBuilding.LEVEL);
        List<Step> shots = new ArrayList<>();
        // Observe without altering the surveyed blocks, even when the window receives clicks.
        player.setGameMode(GameType.SPECTATOR);
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.fov().set(70));
        propView(shots, "sconce", 47.5, 104.8, 7.6, Direction.NORTH);
        propView(shots, "desk", 50, 103.02, 11.5, Direction.NORTH);
        propView(shots, "balance", 72.5, 28.5, 12.5, Direction.NORTH);
        for (var piece : DepartmentWings.plan(level, level.getSeed())) {
            if (!piece.room()) continue;
            var in = piece.inward();
            double[] local = switch (piece.name()) {
                case "decree_press" -> new double[]{3, 5, 1.0};
                case "evidence_vault" -> new double[]{-4, 5, 1.6};
                case "egg_nursery" -> new double[]{-.5, 10, 1.6};
                case "border_maps" -> new double[]{-4, 5, 1.1};
                case "broom_repairs" -> new double[]{-.5, 6, 1};
                case "trophy_store" -> new double[]{0, 10, 1.7};
                default -> null;
            };
            if (local == null) continue;
            var side = in.getCounterClockWise();
            var pos = piece.door().relative(in, (int)local[1]);
            double x = pos.getX() + .5 + local[0] * side.getStepX();
            double z = pos.getZ() + .5 + local[0] * side.getStepZ();
            propView(shots, piece.name(), x, MinistryBlueprint.floor(piece.level()) + local[2], z, in);
        }
        if ("props".equals(System.getenv("WB_MINISTRY_COURT"))) {
            shots.add(new Step("", 200, p -> Minecraft.getInstance().execute(() -> Minecraft.getInstance().reloadResourcePacks())));
            look(shots, "balance_reload", 72.5, 28, 14.3, 180, 31, 35);
            look(shots, "desk_reload", 50, 102.65, 14.4, 180, 22, 35);
            look(shots, "gallery_props", 46.5, 27, 18.5, 90, 0, 40);
            shots.add(new Step("", 25, p -> {
                p.setGameMode(GameType.SURVIVAL);
                var fixtures = List.of(FurnitureBlocks.MINISTRY_WAND_BALANCE, FurnitureBlocks.MINISTRY_LEAF_SCONCE,
                        FurnitureBlocks.MINISTRY_CLERK_DESK, FurnitureBlocks.MINISTRY_SEAL_PRESS,
                        FurnitureBlocks.MINISTRY_EVIDENCE_CASE, FurnitureBlocks.MINISTRY_INCUBATOR,
                        FurnitureBlocks.MINISTRY_MAP_STAND, FurnitureBlocks.MINISTRY_BROOM_BENCH,
                        FurnitureBlocks.MINISTRY_TROPHY_DISPLAY);
                for (int i = 0; i < fixtures.size(); i++) {
                    p.getInventory().setItem(i, new net.minecraft.world.item.ItemStack(fixtures.get(i).get()));
                }
                p.getInventory().setSelectedSlot(0);
            }));
            shots.add(new Step("held-first", 20, p -> {}));
            shots.add(new Step("", 15, p -> Minecraft.getInstance().execute(() ->
                    Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT))));
            shots.add(new Step("held-third", 20, p -> {}));
            shots.add(new Step("", 12, p -> Minecraft.getInstance().execute(() -> {
                var mc = Minecraft.getInstance();
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            })));
            shots.add(new Step("held-inventory", 18, p -> {}));
            shots.add(new Step("", 8, p -> p.setGameMode(GameType.CREATIVE)));
        }
        Minecraft.getInstance().execute(() -> SCRIPT.addAll(step + 1, shots));
    }

    private static void propView(List<Step> shots, String name, double x, double y, double z, Direction in) {
        var side = in.getClockWise();
        for (boolean detail : new boolean[]{false, true}) {
            double back = detail ? 1.55 : 3.65;
            double offset = detail ? .67 : -.4;
            double up = detail ? .85 : 1.2;
            look(shots, name + (detail ? "_close" : "_room"),
                    x - back * in.getStepX() + offset * side.getStepX(), y + up - 1.62,
                    z - back * in.getStepZ() + offset * side.getStepZ(),
                    in.toYRot() - (float)Math.toDegrees(Math.atan2(offset, back)),
                    (float)Math.toDegrees(Math.atan2(up, Math.hypot(back, offset))), detail ? 20 : 37);
        }
    }

    private static void addVisits(List<Step> steps) {
        // Insert exact room approaches after the server has resolved the disposable world's pools.
        steps.add(new Step("", 10, p -> {
            List<Step> visits = new ArrayList<>();
            var plan = DepartmentWings.plan(p.level(), p.level().getSeed());
            for (int floor : new int[]{2, 1, 3, 4, 5, 6, 7}) {
                int y = MinistryBlueprint.floor(floor);
                if (floor != 2) {
                    int x = DepartmentWings.gallery(p.level().getSeed(), floor) || floor % 2 == 1 ? 49 : 38;
                    position(visits, x, y, 28, 0);
                    face(visits, "hall_" + floor, 0, -5);
                }
                for (var piece : plan) {
                    if (!piece.room() || piece.level() != floor) continue;
                    var start = piece.door().relative(piece.inward().getOpposite(), 2);
                    var stop = piece.door().relative(piece.inward(), 1);
                    float yaw = piece.inward().toYRot();
                    position(visits, start.getX(), y, start.getZ(), yaw);
                    walk(visits, stop.getX(), stop.getZ());
                    face(visits, "room_" + floor + "_" + piece.name(), yaw, piece.bounds().getYSpan() > 8 ? -14 : -4);
                    if (piece.name().equals("habitat_maps") || piece.name().equals("broom_repairs")
                            || piece.name().equals("trophy_store") || piece.name().equals("portkey_routes")) {
                        var side = stop.relative(piece.inward().getClockWise(), 3);
                        visits.add(new Step("", 4, player -> player.setGameMode(GameType.CREATIVE)));
                        look(visits, "detail_" + piece.name(), side.getX() + .5, y + 2.45, side.getZ() + .5,
                                yaw - 25, 16, 22);
                        visits.add(new Step("", 6, player -> player.setGameMode(GameType.SURVIVAL)));
                    }
                    visits.add(new Step("", 3, player -> LOGGER.info("Ministry walk: inspected {} at {} in {}",
                            piece.name(), player.blockPosition(), piece.bounds())));
                }
            }
            Minecraft.getInstance().execute(() -> SCRIPT.addAll(step + 1, visits));
        }));
    }

    /** Every room with a painted wall map from its door, then each map from straight in front. */
    private static void wallMaps(ServerPlayer player) {
        List<Step> visits = new ArrayList<>();
        for (var piece : DepartmentWings.plan(player.level(), player.level().getSeed())) {
            if (!piece.room() || !List.of("border_maps", "habitat_maps", "portkey_routes").contains(piece.name())) continue;
            var stop = piece.door().relative(piece.inward(), 1);
            look(visits, piece.name() + "_door", stop.getX() + .5, MinistryBlueprint.floor(piece.level()), stop.getZ() + .5,
                    piece.inward().toYRot(), -4, 60);
            visits.add(new Step("", 10, p -> {
                List<Step> close = new ArrayList<>();
                for (var map : p.level().getEntitiesOfClass(net.minecraft.world.entity.decoration.painting.Painting.class,
                        AABB.of(piece.bounds()))) {
                    String variant = map.getVariant().unwrapKey().orElseThrow().identifier().getPath();
                    var eye = map.getBoundingBox().getCenter().add(map.getDirection().getUnitVec3().scale(3.2));
                    LOGGER.info("Ministry walk: {} in {} at {} facing {}, box {}", variant, piece.name(), map.blockPosition(),
                            map.getDirection(), map.getBoundingBox());
                    look(close, piece.name() + "_" + variant, eye.x, eye.y - 1.62, eye.z, map.getDirection().getOpposite().toYRot(), 0, 40);
                }
                Minecraft.getInstance().execute(() -> SCRIPT.addAll(step + 1, close));
            }));
        }
        Minecraft.getInstance().execute(() -> SCRIPT.addAll(step + 1, visits));
    }

    private static void position(List<Step> steps, int x, int y, int z, float yaw) {
        steps.add(new Step("", 18, p -> p.teleportTo(p.level(), x + 0.5, y, z + 0.5, Set.of(), yaw, 0, false)));
    }

    private static boolean surveyOnly() {
        String mode = System.getenv("WB_MINISTRY_COURT");
        return "survey".equals(mode) || "restart".equals(mode);
    }

    /** Export the installed floors, not the pre-placement diagram. */
    private static void survey(ServerPlayer p) {
        ServerLevel level = p.level().getServer().getLevel(MinistryBuilding.LEVEL);
        var directory = Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots/ministry_walk");
        var rows = new ArrayList<String>();
        if (System.getenv("WB_MINISTRY_PROPS") != null) {
            for (var fixed : List.of(new BlockPos(47,104,7), new BlockPos(53,104,7), new BlockPos(49,102,11),
                    new BlockPos(50,102,11), new BlockPos(72,28,12))) {
                rows.add("fixture " + fixed + " " + level.getBlockState(fixed));
            }
        }
        for (var piece : DepartmentWings.plan(level, level.getSeed())) {
            if (piece.room()) {
                BlockPos centre = piece.door();
                String actual = level.getBlockEntity(piece.plaque()) instanceof SignBlockEntity plaque
                        ? plaque.getFrontText().getMessage(1, false).getString() + "_" + plaque.getFrontText().getMessage(2, false).getString()
                        : "missing";
                LOGGER.info("Ministry walk: wing {} {} {} / {}", piece.level(), centre.getX(), piece.name(), actual);
                rows.add("room " + piece.level() + " " + centre + " " + actual + " " + piece.bounds());
            }
        }
        for (int i = 1; i <= 7; i++) {
            for (int x = 13; x <= 98; x++) {
                for (int z = 6; z <= 81; z++) {
                    var pos = new BlockPos(x, MinistryBlueprint.floor(i), z);
                    rows.add(i + " " + x + " " + z + " " + level.getBlockState(pos.below()) + " "
                            + level.getBlockState(pos) + " " + level.getBlockState(pos.above()));
                }
            }
        }
        try {
            Files.createDirectories(directory);
            boolean restart = "restart".equals(System.getenv("WB_MINISTRY_COURT"));
            Files.write(directory.resolve("floor-" + level.getSeed() + (restart ? "-restart" : "") + ".txt"), rows);
            if (!restart) {
                Path save = p.level().getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize();
                Files.writeString(save.resolve("ministry-probe.txt"), Long.toString(level.getSeed()));
                Files.writeString(directory.resolve("disposable.txt"), save.getFileName().toString());
            }
        } catch (IOException e) {
            LOGGER.error("Ministry walk: survey failed", e);
        }
    }

    private static int frameIndex;

    private static void move(Minecraft mc) {
        if (System.getenv("WB_MINISTRY_FRAMES") != null && walkTicks % 4 == 0 && frameIndex < 260) {
            Path frame = mc.gameDirectory.toPath().resolve("screenshots/ministry_walk/frames")
                    .resolve(String.format(java.util.Locale.ROOT, "%04d.png", frameIndex++));
            Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
                try (image) {
                    Files.createDirectories(frame.getParent());
                    image.writeToFile(frame);
                } catch (IOException e) {
                    LOGGER.error("Ministry walk: frame", e);
                }
            }));
        }
        double dx = target.x - mc.player.getX(), dz = target.z - mc.player.getZ();
        boolean moving = Math.hypot(dx, dz) > .27 && ++walkTicks < 600;
        mc.options.keyUp.setDown(moving);
        if (!moving) {
            LOGGER.info("Ministry walk: reached {} in {} ticks, client {}", target, walkTicks, mc.player.position());
            target = null;
            if (walkTicks >= 600) {
                LOGGER.error("Ministry walk: blocked");
                mc.stop();
            }
            return;
        }
        mc.player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
        mc.player.setXRot(0);
    }



    private static List<Step> script() {
        if (System.getenv("WB_MINISTRY_COURT") != null) return courtWalk();
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("", 160, MinistryWalkCapture::findBox));
        steps.add(new Step("", 60, p -> atBox(p, 8, 3, 2.5)));
        steps.add(new Step("street_corner", 10, p -> {}));
        steps.add(new Step("", 60, p -> atBox(p, 3, 0, 0)));
        steps.add(new Step("street_box", 10, p -> {}));
        steps.add(new Step("", 25, MinistryWalkCapture::liftReceiver));
        steps.add(new Step("dial", 5, p -> {}));
        steps.add(new Step("", 1, p -> Minecraft.getInstance().execute(MinistryWalkCapture::dial)));
        frames(steps, "ride_down", 28, 2);
        steps.add(new Step("", 60, p -> {}));
        steps.add(new Step("", 1, MinistryWalkCapture::logArrival));
        look(steps, "atrium", 9.5, 27, 19.5, -90, -8, 80);
        look(steps, "atrium_above", 14.5, 38, 26, -105, 14, 40);
        look(steps, "fountain", 28.5, 28, 17.5, -80, -4, 40);
        look(steps, "fires", 32.5, 27, 17, 165, -6, 40);
        look(steps, "cafe", 64.5, 27, 16.5, 175, -2, 40);
        look(steps, "gates", 64.5, 27, 19.5, -90, -6, 40);
        look(steps, "security_desk", 74.5, 27, 16.5, 165, 4, 40);
        look(steps, "lift_arch", 79.5, 27, 19.5, -90, -14, 40);
        look(steps, "lift_lobby", 90.8, 27, 21.5, -55, 0, 40);
        look(steps, "looking_back", 86.5, 34, 19.5, 90, 6, 40);
        steps.add(new Step("", 25, MinistryWalkCapture::openLift));
        steps.add(new Step("lift_panel", 5, p -> {}));
        steps.add(new Step("", 80, MinistryWalkCapture::ride));
        steps.add(new Step("", 1, p -> LOGGER.info("Ministry walk: the lift left the rider at {}", p.position())));
        look(steps, "level2_lift", 95.5, 94, 19.5, 90, 0, 40);
        String[] levels = {"level1", "level2", "level3", "level4", "level5", "level6", "level7"};
        for (int level = 1; level <= levels.length; level++) {
            look(steps, levels[level - 1] + "_corridor", 84.5, MinistryBlueprint.floor(level), 24.5, 95, 0, 40);
        }
        room(steps, "l1_minister", 1, 28.5, 19.5, 168);
        room(steps, "l1_secretary", 1, 51.5, 19.5, 172);
        room(steps, "l1_undersecretary", 1, 71.5, 19.5, 172);
        room(steps, "l2_aurors", 2, 19.5, 19.5, -140);
        room(steps, "l2_aurors_captain", 2, 27.5, 17.5, 168);
        room(steps, "l2_improper_use", 2, 64.5, 19.5, 172);
        room(steps, "l2_law_head", 2, 81.5, 19.5, 172);
        room(steps, "l3_obliviators", 3, 34.5, 19.5, 150);
        room(steps, "l3_excuses", 3, 66.5, 19.5, 160);
        room(steps, "l4_beasts", 4, 29.5, 19.5, 180);
        room(steps, "l4_werewolves", 4, 56.5, 19.5, 172);
        room(steps, "l4_disposal", 4, 78.5, 19.5, 190);
        room(steps, "l5_council", 5, 40.5, 19.5, 150);
        room(steps, "l5_trade", 5, 70.5, 19.5, 160);
        room(steps, "l6_floo", 6, 25.5, 19.5, 165);
        room(steps, "l6_brooms", 6, 43.5, 19.5, 165);
        room(steps, "l6_portkeys", 6, 61.5, 19.5, 165);
        room(steps, "l6_apparition", 6, 79.5, 19.5, 180);
        room(steps, "l7_games", 7, 36.5, 19.5, 165);
        room(steps, "l7_patents", 7, 73.5, 19.5, 165);
        look(steps, "l9_corridor", 87.5, 17, 18.5, 90, 0, 40);
        look(steps, "l9_round_room", 65.5, 17, 18.5, 90, -4, 40);
        look(steps, "l9_prophecies", 50.5, 17, 18.5, 90, -8, 40);
        look(steps, "l9_prophecies_row", 48.5, 17, 12.5, 90, -5, 40);
        look(steps, "l9_time", 60.5, 17, 28.0, 0, 0, 40);
        look(steps, "l9_veil", 28.5, 17, 18.5, 90, 14, 40);
        look(steps, "l9_veil_pit", 24.5, 13, 21.5, 118, -8, 40);
        look(steps, "l9_veil_front", 25.8, 14, 18.5, 90, -12, 40);
        look(steps, "l9_veil_side", 21.2, 14, 13.2, 25, -18, 40);
        look(steps, "l9_veil_behind", 13.5, 15, 17.5, -100, -8, 40);
        look(steps, "l9_veil_close", 21.8, 14, 18.5, 90, -14, 40);
        look(steps, "veil_still", 24.6, 14, 19.8, 104, -14, 40);
        frames(steps, "veil_sway", 8, 5);
        steps.add(new Step("", 1, MinistryWalkCapture::throwThroughVeil));
        frames(steps, "veil_flutter", 16, 3);
        steps.add(new Step("", 700, MinistryWalkCapture::listen));
        look(steps, "l9_steps_down", 85.5, 17, 18.5, 0, 22, 40);
        look(steps, "court_passage", 80.5, 3, 35.5, 90, 0, 40);
        look(steps, "court_from_door", 58.5, 3, 27.8, 180, -6, 40);
        look(steps, "court_above", 42.5, 9, 26.5, -140, 14, 40);
        look(steps, "court_bench", 58.5, 9, 10.5, 0, 25, 40);
        look(steps, "court_cells", 24.5, 3, 35.8, 165, 4, 40);
        steps.add(new Step("", 40, p -> board(p, "ministry_portkey_officer")));
        steps.add(new Step("board_portkeys", 5, p -> {}));
        steps.add(new Step("", 40, p -> board(p, "ministry_improper_use")));
        steps.add(new Step("board_improper_use", 5, p -> {}));
        steps.add(new Step("", 20, MinistryWalkCapture::logStaff));
        steps.add(new Step("", 20, MinistryWalkCapture::toTheBox));
        steps.add(new Step("", 1, MinistryWalkCapture::leave));
        frames(steps, "ride_up", 28, 2);
        steps.add(new Step("", 60, p -> {}));
        steps.add(new Step("", 1, p -> LOGGER.info("Ministry walk: the box led up to {} {}, box {}",
                p.level().dimension().identifier(), p.position(), box(p))));
        steps.add(new Step("back_in_the_street", 10, p -> {}));
        return List.copyOf(steps);
    }

    private static void frames(List<Step> steps, String shot, int count, int ticks) {
        for (int i = 0; i < count; i++) {
            steps.add(new Step("%s_%02d".formatted(shot, i), ticks, p -> {}));
        }
    }

    private static void room(List<Step> steps, String shot, int level, double x, double z, float yaw) {
        look(steps, shot, x, MinistryBlueprint.floor(level), z, yaw, 2, 40);
    }

    private static void look(List<Step> steps, String shot, double x, double y, double z, float yaw, float pitch, int ticks) {
        steps.add(new Step("", ticks, p -> {
            ServerLevel pocket = p.level().getServer().getLevel(MinistryBuilding.LEVEL);
            if (pocket != null) {
                hover(p);
                if (p.isSpectator() && System.getenv("WB_MINISTRY_PROPS") != null) studyAngles = new float[]{yaw, pitch};
                p.teleportTo(pocket, x, y, z, Set.of(), yaw, pitch, false);
            }
        }));
        steps.add(new Step(shot, 5, p -> {}));
    }

    private static void hover(ServerPlayer p) {
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
    }

    private static BlockPos box(ServerPlayer p) {
        var known = MinistryBuildingData.get(p.level().getServer()).box();
        return known == null ? BlockPos.ZERO : known.pos();
    }

    /** Goes where the letters say; loading the chunk makes the Ministry remember the box itself. */
    private static void findBox(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        ServerLevel level = server.overworld();
        p.setGameMode(GameType.CREATIVE);
        chooseHeritage(p);
        level.setDayTime(6000);
        BlockPos near = MinistryBuilding.locateBox(server);
        LOGGER.info("Ministry walk: letters say {}, module on {}", MinistryBuilding.directions(server).getString(),
                ModuleManager.isEnabled(Module.MINISTRY));
        if (near == null) {
            LOGGER.warn("Ministry walk: no telephone box in this world");
            return;
        }
        level.getChunk(near.getX() >> 4, near.getZ() >> 4);
        LOGGER.info("Ministry walk: box expected near {}, stands at {}, {} blocks from spawn", near, box(p),
                (int) Math.sqrt(near.distSqr(p.blockPosition())));
        hover(p);
        p.teleportTo(level, near.getX() + 0.5, level.getMaxY() - 100, near.getZ() + 0.5, Set.of(), 0f, 60f, false);
    }

    /** In the street, {@code away} blocks before the box, a bit aside and up, looking at it. */
    private static void atBox(ServerPlayer p, double away, double aside, double up) {
        ServerLevel level = p.level().getServer().overworld();
        BlockPos box = box(p);
        Direction front = MinistryBuildingData.get(level.getServer()).boxFacing();
        LOGGER.info("Ministry walk: box {} facing {}: {}", box, front, level.getBlockState(box));
        Vec3 at = Vec3.atBottomCenterOf(box);
        Vec3 feet = at.add(front.getUnitVec3().scale(away)).add(front.getClockWise().getUnitVec3().scale(aside)).add(0, up, 0);
        Vec3 way = at.add(0, 1.2, 0).subtract(feet.add(0, p.getEyeHeight(), 0));
        hover(p);
        p.teleportTo(level, feet.x, feet.y, feet.z, Set.of(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)),
                (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), false);
    }

    private static void use(ServerPlayer p, BlockPos at) {
        ServerLevel level = p.level();
        LOGGER.info("Ministry walk: using {} at {} -> {}", level.getBlockState(at), at, level.getBlockState(at)
                .useWithoutItem(level, p, new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false)));
    }

    private static void liftReceiver(ServerPlayer p) {
        use(p, box(p));
    }

    /** On the telephone's own keys, as a player would. */
    private static void dial() {
        if (Minecraft.getInstance().screen instanceof TelephoneScreen telephone) {
            MinistryBuilding.NUMBER.chars().forEach(digit -> telephone.keyPressed(new KeyEvent(GLFW.GLFW_KEY_0 + digit - '0', 0, 0)));
        } else {
            LOGGER.warn("Ministry walk: no telephone on the screen but {}", Minecraft.getInstance().screen);
        }
    }

    private static void throwThroughVeil(ServerPlayer p) {
        ItemEntity thrown = new ItemEntity(p.level(), 21.5, 15.6, 18.5, new ItemStack(Items.APPLE), -0.35, 0.1, 0);
        p.level().addFreshEntity(thrown);
    }

    /** From here on the walker has seen death: the log says what the veil whispers. */
    private static void listen(ServerPlayer p) {
        LOGGER.info("Ministry walk: the walker has now seen death");
        PlayerAbilityHelper.addAbilityFlag(p, ThestralEntity.WITNESSED_DEATH_FLAG);
        p.level().getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(19, 15, 18)).inflate(8))
                .forEach(thing -> LOGGER.warn("Ministry walk: {} came out of the veil", thing));
    }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        if (ENABLED && event.getName().startsWith("block.death_veil")) {
            LOGGER.info("Ministry walk: heard {}", event.getName());
        }
    }

    private static void logArrival(ServerPlayer p) {
        LOGGER.info("Ministry walk: 62442 led to {} {}, free {}", p.level().dimension().identifier(), p.position(),
                p.level().noCollision(p));
    }

    private static void openLift(ServerPlayer p) {
        ServerLevel pocket = p.level().getServer().getLevel(MinistryBuilding.LEVEL);
        MinistryBlueprint.Cage cage = MinistryBuilding.blueprint().cages().stream()
                .filter(c -> c.level() == 8 && c.lift() == 0).findFirst().orElseThrow();
        BlockPos at = MinistryBuilding.pos(cage.at());
        p.teleportTo(pocket, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.of(), 180f, 0f, false);
        use(p, at.offset(0, 1, -1));
    }

    private static void ride(ServerPlayer p) {
        LOGGER.info("Ministry walk: called the lift to level two: {}", MinistryLifts.call(p, 2));
    }

    private static void board(ServerPlayer p, String role) {
        ServerLevel pocket = p.level().getServer().getLevel(MinistryBuilding.LEVEL);
        MinistryBlueprint.Spot post = MinistryBuilding.blueprint().posts().stream().filter(o -> o.role().equals(role))
                .findFirst().orElseThrow().at();
        p.teleportTo(pocket, post.x() + 0.5, post.y(), post.z() + 3.5, Set.of(), 180f, 0f, false);
        pocket.getEntitiesOfClass(SettlementNpcEntity.class, new AABB(MinistryBuilding.pos(post)).inflate(6)).stream()
                .filter(npc -> npc.roleId().endsWith(":" + role)).findFirst()
                .ifPresentOrElse(npc -> LOGGER.info("Ministry walk: {} answers {}", role, p.interactOn(npc, InteractionHand.MAIN_HAND)),
                        () -> LOGGER.warn("Ministry walk: {} is not at their post", role));
    }

    private static void logStaff(ServerPlayer p) {
        ServerLevel pocket = p.level().getServer().getLevel(MinistryBuilding.LEVEL);
        int people = 0;
        for (var entity : pocket.getAllEntities()) {
            if (entity instanceof SettlementNpcEntity npc) {
                people++;
                LOGGER.info("Ministry walk: {} \"{}\" at {}, in a wall {}", npc.roleId(), npc.getName().getString(),
                        npc.position(), npc.isInWall());
            }
        }
        LOGGER.info("Ministry walk: {} people loaded, {} posts drawn; average tick {} ms", people,
                MinistryBuilding.blueprint().posts().size(),
                p.level().getServer().getAverageTickTimeNanos() / 1_000_000.0);
    }

    private static void toTheBox(ServerPlayer p) {
        ServerLevel pocket = p.level().getServer().getLevel(MinistryBuilding.LEVEL);
        BlockPos arrival = MinistryBuilding.pos(MinistryBuilding.blueprint().spot("arrival"));
        p.teleportTo(pocket, arrival.getX() + 0.5, arrival.getY(), arrival.getZ() + 0.5, Set.of(), 90f, 0f, false);
    }

    private static void leave(ServerPlayer p) {
        use(p, MinistryBuilding.pos(MinistryBuilding.blueprint().spot("box")));
    }

    // ---- the machinery

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!ENABLED || opened || !(event.getScreen() instanceof TitleScreen)) {
            return;
        }
        opened = true;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        GLFW.glfwSetWindowSize(mc.getWindow().handle(), 1280, 720);
        String name = "ministry_walk_" + Long.toHexString(System.currentTimeMillis());
        long seed = Long.parseLong(System.getenv().getOrDefault("WB_MINISTRY_WALK_SEED", "271828182"));
        var rules = new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures());
        stage = 1;
        wait = 200;
        if ("restart".equals(System.getenv("WB_MINISTRY_COURT"))) {
            try {
                Path dir = mc.gameDirectory.toPath();
                String probe = Files.readString(dir.resolve("screenshots/ministry_walk/disposable.txt"));
                if (!probe.matches("ministry_walk_[0-9a-f]+") || !Long.toString(seed).equals(
                        Files.readString(dir.resolve("saves").resolve(probe).resolve("ministry-probe.txt")))) {
                    throw new IllegalStateException("Expected a disposable Ministry survey from this seed");
                }
                verifiedProbe = true;
                mc.createWorldOpenFlows().openWorld(probe, mc::stop);
                return;
            } catch (IOException e) {
                throw new IllegalStateException("No disposable Ministry survey", e);
            }
        }
        mc.createWorldOpenFlows().createFreshLevel(name, new LevelSettings(name, GameType.CREATIVE, false,
                        Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                new WorldOptions(seed, true, false), WorldPresets::createNormalWorldDimensions, new TitleScreen());
    }

    @SubscribeEvent
    public static void protectStudy(ClientTickEvent.Pre event) {
        if (!ENABLED || stage != 2 || System.getenv("WB_MINISTRY_PROPS") == null) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !mc.player.isSpectator()) return;
        mc.options.keyAttack.setDown(false);
        while (mc.options.keyAttack.consumeClick()) { /* drain clicks while the survey owns the camera */ }
        if (studyAngles != null) {
            mc.player.setYRot(studyAngles[0]);
            mc.player.setXRot(studyAngles[1]);
        }
    }

    private static volatile float[] studyAngles;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!ENABLED || stage == 0 || stage == 3) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || server == null) {
            if (verifiedProbe && mc.screen != null && !(mc.screen instanceof TitleScreen)) {
                String prompt = mc.screen.getClass().getSimpleName() + " " + mc.screen.getTitle().getString();
                if (!prompt.equals(lastPrompt)) {
                    lastPrompt = prompt;
                    LOGGER.info("Ministry walk: reopening disposable survey, screen {}", prompt);
                }
                for (var child : List.copyOf(mc.screen.children())) {
                    if (child instanceof Button button && button.active
                            && mc.screen.getClass().getSimpleName().equals("BackupConfirmScreen")
                            && button.getMessage().getString().equalsIgnoreCase("Create Backup and Load")) {
                        LOGGER.info("Ministry walk: disposable survey prompt {}", button.getMessage().getString());
                        button.onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
                        break;
                    }
                }
            }
            return;
        }
        if (mc.screen instanceof PauseScreen) {
            mc.setScreen(null);
        }
        if (stage == 1 && mc.screen != null) {
            // A new character meets the heritage screen first.
            for (var child : List.copyOf(mc.screen.children())) {
                if (child instanceof Button button && button.getMessage().getString().matches("(?i).*(proceed|continue|yes|open).*")) {
                    button.onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
                    break;
                }
            }
            mc.setScreen(null);
        }
        if (target != null) {
            move(mc);
            return;
        }
        if (captureThisFrame || --wait > 0) {
            return;
        }
        if (stage == 1) {
            stage = 2;
            step = 0;
            begin(mc, server);
        } else if (!SCRIPT.get(step).shot().isEmpty()) {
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
        String shot = SCRIPT.get(step).shot();
        Path file = mc.gameDirectory.toPath().resolve(Path.of(Screenshot.SCREENSHOT_DIR, "ministry_walk")).resolve(shot + ".png");
        LOGGER.info("Ministry walk: shot {} in {} (screen {}), {} fps", shot,
                mc.level == null ? "none" : mc.level.dimension().identifier(),
                mc.screen == null ? "none" : mc.screen.getClass().getSimpleName(), mc.getFps());
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("Ministry walk: cannot write {}", file, e);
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
            stage = 3;
            LOGGER.info("Ministry walk: done");
            mc.stop();
            return;
        }
        begin(mc, server);
    }

    private static void begin(Minecraft mc, MinecraftServer server) {
        Step current = SCRIPT.get(step);
        wait = current.ticks();
        mc.options.hideGui = !current.shot().equals("held-first") && !current.shot().equals("held-inventory");
        if (!current.shot().isEmpty()) {
            return;
        }
        if (mc.screen != null && !(mc.screen instanceof MinistryDescentScreen) && !(mc.screen instanceof BoxDepartureScreen)
                && !(mc.screen instanceof TelephoneScreen) && !(mc.screen instanceof LiftScreen)) {
            mc.setScreen(null);
        }
        var uuid = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player != null) {
                current.server().accept(player);
            }
        });
    }
}
