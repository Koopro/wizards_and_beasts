package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.azkaban.inmate.InmatePeople;
import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSentences;
import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSite;
import at.koopro.wizardsandbeasts.azkaban.prison.SentenceRules;
import at.koopro.wizardsandbeasts.ministry.MinistryRecords;
import at.koopro.wizardsandbeasts.ministry.law.MagicalOffence;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.module.ModuleState;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import at.koopro.wizardsandbeasts.location.LocationPresence;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.azkaban.data.AzkabanWorldData;
import at.koopro.wizardsandbeasts.azkaban.structure.AzkabanPiece;
import at.koopro.wizardsandbeasts.azkaban.structure.AzkabanStructures;
import at.koopro.wizardsandbeasts.azkaban.structure.OnePerWorldPlacement;
import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.AzkabanBlueprint;
import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas;
import at.koopro.wizardsandbeasts.entity.azkaban.DementorEntity;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Takes a real client to a naturally generated Azkaban: generates it with the admin command, holds it against its
 * drawing, and photographs the landing, the tower's rooms and the old fortress. Shots go to
 * {@code screenshots/azkaban_walk}.
 *
 * <p>Development only, inert unless {@code WB_AZKABAN_WALK} is set. {@code walk} makes a fresh world (the config has to
 * switch the AZKABAN module on), {@code reload} opens that world again and follows its Dementors, {@code off} makes a
 * fresh world with the module off and looks whether anything stands where Azkaban would, {@code prison} serves a
 * sentence there: cell, work, breakout, flight, surrender and release, each step logged. {@code rooms} takes only a cell,
 * a high-security cell, a guardroom and the laboratory. {@code warden} watches the gate desk for a minute and speaks to
 * whoever keeps it. {@code people} looks at the prisoners through their bars.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class AzkabanWalkCapture {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String MODE = System.getenv().getOrDefault("WB_AZKABAN_WALK", "");
    private static final boolean ENABLED = !MODE.isEmpty() && !FMLEnvironment.isProduction();
    private static final String WORLD = "azkaban_walk";

    private record Step(String shot, int ticks, Consumer<ServerPlayer> server) {}

    private static final List<Step> script = new ArrayList<>();
    private static BlockPos origin = BlockPos.ZERO;
    private static boolean opened;
    private static int stage;
    private static int wait;
    private static int step;
    private static boolean captureThisFrame;

    private AzkabanWalkCapture() {}

    // ── scripts ──────────────────────────────────────────────────────────────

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
        level.setDayTime(6000);
        level.setWeatherParameters(100000, 0, false, false);
        switch (MODE) {
            case "off" -> act(20, AzkabanWalkCapture::generate);
            case "reload" -> {
                act(100, AzkabanWalkCapture::arrive);
                for (int i = 0; i < 12; i++) {
                    act(100, AzkabanWalkCapture::follow);
                }
                shot("reload_shaft_up", 26, 8, 26, 12, 70, 12);
                shot("reload_shaft_down", 20, 80, 20, 26, 6, 26);
            }
            case "rooms" -> {
                act(20, AzkabanWalkCapture::generate);
                act(200, AzkabanWalkCapture::arrive);
                act(5, AzkabanWalkCapture::rooms);
            }
            case "warden" -> {
                act(20, AzkabanWalkCapture::generate);
                act(200, AzkabanWalkCapture::arrive);
                act(5, AzkabanWalkCapture::warden);
            }
            case "people" -> {
                act(20, AzkabanWalkCapture::generate);
                act(200, AzkabanWalkCapture::arrive);
                act(5, AzkabanWalkCapture::people);
            }
            case "prison" -> {
                act(20, AzkabanWalkCapture::generate);
                act(200, AzkabanWalkCapture::arrive);
                act(5, AzkabanWalkCapture::prison);
            }
            default -> {
                act(20, AzkabanWalkCapture::generate);
                act(200, AzkabanWalkCapture::arrive);
                act(20, AzkabanWalkCapture::compare);
                act(5, AzkabanWalkCapture::pictures);
            }
        }
    }

    private static void pictures(ServerPlayer p) {
        AzkabanPiece piece = piece(p.level().getServer().overworld());
        if (piece == null) {
            return;
        }
        AzkabanBlueprint drawing = piece.blueprint();
        act(100, q -> look(q, 125, 22, 95, 27, 38, 27));
        shot("sea_day", 125, 22, 95, 27, 38, 27);
        shot("sea_back", -60, 30, -60, 25, 40, 25);
        shot("sea_side", -50, 20, 100, 20, 38, 27);
        shot("pier", 70, -7, 52, 29, 30, 29);
        shot("pier_side", 60, -4, 70, 45, -6, 48);
        shot("steps", 42.5, 1.6, 42.5, 29, 13, 29);
        shot("graves", 55, 0, 17, 38, -3, 36);
        shot("gate_inside", 30, 8.6, 29, 14, 13, 14);
        shot("shaft_up", 26, 8, 26, 12, 70, 12);
        shot("shaft_down", 22, 84, 22, 27, 6, 27);
        shot("roof", 60, 118, 60, 15, 88, 15);
        shot("wand_desk", 27, 9, 25, 35, 8, 15);
        shot("old_stair_top", 28, 12, 26, 17, 2, 17);
        shot("gallery_5", 13, 39, 30, 13, 40, 14);
        shot("gallery_end", 34, 39, 12.5, 48, 40, 11);
        shot("corner_4", 13, 39, 13, 5, 40, 5);
        Set<String> seen = new HashSet<>();
        for (int level = 0; level < drawing.levels().size(); level++) {
            for (int slot = 0; slot < drawing.levels().get(level).size(); slot++) {
                String kind = drawing.levels().get(level).get(slot);
                if (level > 0 && seen.add(kind)) {
                    room("room_" + kind, slot, level, 4.5, 11.5, 4.5, 2.2, 2);
                    switch (kind) {
                        case "cells" -> room("room_" + kind + "_in", slot, level, 2.6, 6.5, 2.2, 2.2, 1);
                        case "broken_cell" -> room("room_" + kind + "_in", slot, level, 6.6, 6.5, 6.0, 3.0, 0);
                        case "stairs" -> room("room_" + kind + "_in", slot, level, 1.4, 6.6, 7, 6, 4);
                        default -> room("room_" + kind + "_in", slot, level, 5.6, 5.4, 3.4, 2.0, 1);
                    }
                }
            }
        }
        int next = 0;
        for (int gx = 0; gx < 4; gx++) {
            for (int gz = 0; gx + gz < 4; gz++) {
                String kind = "below_" + next + "_" + drawing.below().get(next++);
                int x = 4 + 9 * gx;
                int z = 4 + 9 * gz;
                shot(kind + "_a", x + 5, -4, z + 8.2, x + 4.4, -3, z + 1);
                shot(kind + "_b", x + 5, -4, z + 1.8, x + 4.4, -3, z + 9);
            }
        }
        act(100, q -> {
            ServerLevel level = q.level().getServer().overworld();
            level.setDayTime(13100);
            level.setWeatherParameters(0, 100000, true, false);
            look(q, 125, 22, 95, 27, 38, 27);
        });
        act(60, q -> {});
        shot("sea_dusk_rain", 125, 22, 95, 27, 38, 27);
        shot("pier_dusk_rain", 70, -7, 52, 29, 30, 29);
        act(5, AzkabanWalkCapture::follow);
    }

    /** Light and furniture where people stay: one of each room, from the bars and from inside, with its shelves counted. */
    private static void rooms(ServerPlayer p) {
        AzkabanPiece piece = piece(p.level().getServer().overworld());
        if (piece == null) {
            return;
        }
        AzkabanBlueprint drawing = piece.blueprint();
        for (String kind : new String[] {"cells", "high_security", "guardroom"}) {
            search:
            for (int level = 0; level < drawing.levels().size(); level++) {
                for (int slot = 0; slot < drawing.levels().get(level).size(); slot++) {
                    if (drawing.levels().get(level).get(slot).equals(kind)) {
                        room("rooms_" + kind, slot, level, 4.5, 11.5, 4.5, 2.2, 2);
                        if (kind.equals("cells")) {
                            room("rooms_" + kind + "_in", slot, level, 2.6, 6.5, 2.2, 2.2, 1);
                        } else {
                            room("rooms_" + kind + "_in", slot, level, 5.6, 5.4, 3.4, 2.0, 1);
                        }
                        break search;
                    }
                }
            }
        }
        int next = 0;
        for (int gx = 0; gx < 4; gx++) {
            for (int gz = 0; gx + gz < 4; gz++) {
                if (drawing.below().get(next++).equals("laboratory")) {
                    int x = 4 + 9 * gx;
                    int z = 4 + 9 * gz;
                    shot("rooms_laboratory", x + 7.5, -4, z + 5.5, x + 1.5, -3, z + 3);
                }
            }
        }
        act(1, q -> {
            int shelves = 0;
            int shown = 0;
            int kept = 0;
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(0, -10, 0), origin.offset(60, 100, 60))) {
                if (q.level().getBlockEntity(pos)
                        instanceof net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity shelf) {
                    shelves++;
                    kept += shelf.count();
                    for (var slot : net.minecraft.world.level.block.ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES) {
                        shown += q.level().getBlockState(pos).getValue(slot) ? 1 : 0;
                    }
                }
            }
            LOGGER.info("Azkaban walk: {} bookshelves show {} books and hold {}", shelves, shown, kept);
        });
    }

    /** The gate desk: one warden, still there after a minute, left alone by the Dementors, and to be spoken to. */
    private static void warden(ServerPlayer p) {
        int[] desk = AzkabanBlueprint.WARDEN;
        shot("warden_gate", 26.5, desk[1], 23.5, desk[0] + 0.5, desk[1] + 1.4, desk[2] + 0.5);
        for (int look = 0; look <= 6; look++) {
            int seconds = look * 10;
            act(200, q -> logWarden(seconds, q));
        }
        shot("warden_desk", 28.5, desk[1], 19.5, desk[0] + 0.5, desk[1] + 1.4, desk[2] + 0.5);
        act(20, q -> {
            SettlementNpcEntity warden = wardens(q).stream().findFirst().orElse(null);
            if (warden == null) {
                return;
            }
            q.setGameMode(GameType.SURVIVAL);
            for (int z = 16; z <= 20; z++) {
                look(q, 30.5, desk[1], z + 0.5, warden.getX() - origin.getX(), warden.getEyeY() - origin.getY(),
                        warden.getZ() - origin.getZ());
                boolean near = q.isWithinEntityInteractionRange(warden, 0.0);
                boolean seen = q.hasLineOfSight(warden);
                LOGGER.info("Azkaban walk: before the desk at z {}: in reach {}, in sight {}, answers {}, keeps {}", z, near, seen,
                        near && seen ? q.interactOn(warden, InteractionHand.MAIN_HAND) : "-", LocationPresence.hostedBy(warden));
            }
        });
        script.add(new Step("warden_board", 1, q -> {}));
        act(5, q -> logWarden(-1, q));
    }

    /** Every kind of prisoner from the gallery, and their boards. */
    private static void people(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        AzkabanSite site = AzkabanSite.of(server);
        if (site == null) {
            LOGGER.error("Azkaban walk: the prison does not find its cells");
            return;
        }
        p.setGameMode(GameType.CREATIVE);
        p.getData(ModAttachments.VAULT_DATA.get()).depositGalleons(5);
        Set<String> seen = new HashSet<>();
        InmatePeople.who(server, site).forEach((number, role) -> {
            if (!seen.add(role)) {
                return;
            }
            AzkabanSite.Cell cell = site.cell(number);
            Vec3 door = Vec3.atBottomCenterOf(cell.door());
            Vec3 back = Vec3.atBottomCenterOf(cell.outside()).subtract(door);
            Vec3 stand = door.add(back.normalize().scale(1.4));
            act(80, q -> aim(q, stand, door.add(0, 1.2, 0)));
            act(60, q -> {
                SettlementNpcEntity npc = InmatePeople.in(number);
                LOGGER.info("Azkaban walk: {} in cell {}: {}", role, number, npc == null ? "nobody" : npc.position());
                if (npc != null) { // held still before the bars beside the door, and seen from close enough to look past those
                    Vec3 out = back.normalize();
                    Vec3 beside = door.add(out.yRot(Mth.HALF_PI));
                    Vec3 stood = beside.subtract(out.scale(1.7));
                    npc.setNoAi(true);
                    npc.snapTo(stood.x, npc.getY(), stood.z, (float) (Mth.atan2(out.z, out.x) * Mth.RAD_TO_DEG) - 90f, 0f);
                    npc.setYHeadRot(npc.getYRot());
                    npc.setYBodyRot(npc.getYRot());
                    Vec3 eye = beside.add(out.scale(0.85)).add(out.yRot(Mth.HALF_PI).scale(0.15));
                    aim(q, new Vec3(eye.x, cell.outside().getY(), eye.z), npc.getEyePosition().subtract(0, 0.35, 0));
                }
            });
            script.add(new Step("people_" + role, 5, q -> {}));
            act(30, q -> {
                SettlementNpcEntity npc = InmatePeople.in(number);
                if (npc != null) {
                    npc.interact(q, InteractionHand.MAIN_HAND);
                }
            });
            script.add(new Step("people_" + role + "_board", 5, q -> {}));
        });
    }

    private static List<SettlementNpcEntity> wardens(ServerPlayer p) {
        List<SettlementNpcEntity> found = new ArrayList<>();
        for (var entity : p.level().getServer().overworld().getAllEntities()) {
            if (entity instanceof SettlementNpcEntity npc && npc.roleId().endsWith(":azkaban_warden")) {
                found.add(npc);
            }
        }
        return found;
    }

    private static void logWarden(int seconds, ServerPlayer p) {
        List<SettlementNpcEntity> found = wardens(p);
        LOGGER.info("Azkaban walk: warden after {} s: {} in the world", seconds, found.size());
        for (SettlementNpcEntity warden : found) {
            List<DementorEntity> dementors = p.level().getEntitiesOfClass(DementorEntity.class,
                    warden.getBoundingBox().inflate(80));
            LOGGER.info("Azkaban walk: warden \"{}\" at {}, health {}, {} Dementors loaded, {} within 12, {} want the warden",
                    warden.getName().getString(), warden.position().subtract(Vec3.atLowerCornerOf(origin)), warden.getHealth(),
                    dementors.size(), dementors.stream().filter(d -> d.distanceTo(warden) < 12).count(),
                    dementors.stream().filter(d -> d.getTarget() == warden).count());
        }
    }

    /** The locker clicked as a player clicks it, from beside the warden: what the crosshair meets first, block or person. */
    private static void clickLocker(ServerPlayer p) {
        for (double[] at : new double[][] {{33.5, 19.5}, {33.5, 17.5}, {32.5, 18.5}, {32.5, 17.5}}) {
            look(p, at[0], AzkabanBlueprint.LOCKER_FROM[1], at[1], 34.5, AzkabanBlueprint.LOCKER_FROM[1] + 1.5, 18.5);
            Vec3 eye = p.getEyePosition();
            Vec3 end = Vec3.atCenterOf(origin.offset(34, AzkabanBlueprint.LOCKER_FROM[1] + 1, 18));
            Vec3 reach = eye.add(end.subtract(eye).normalize().scale(p.blockInteractionRange()));
            BlockHitResult hit = p.level().clip(new ClipContext(eye, reach, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
            boolean person = wardens(p).stream().anyMatch(w -> w.getBoundingBox().inflate(w.getPickRadius())
                    .clip(eye, hit.getLocation()).isPresent());
            LOGGER.info("Azkaban walk: locker from {}, {}: free {}, meets {}, warden in the way {}", at[0], at[1],
                    p.level().noCollision(p), p.level().getBlockState(hit.getBlockPos()), person);
            if (!person && p.level().noCollision(p) && AzkabanSentences.state(p).hasBelongings()) {
                LOGGER.info("Azkaban walk: locker clicked: {}", p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(),
                        InteractionHand.MAIN_HAND, hit));
                LOGGER.info("Azkaban walk: belongings back {}", !AzkabanSentences.state(p).hasBelongings());
            }
        }
    }

    /** A sentence from the arrest to the release, at the hands of the real prison in the real world. */
    private static void prison(ServerPlayer p) {
        AzkabanSite site = AzkabanSite.of(p.level().getServer());
        if (site == null) {
            LOGGER.error("Azkaban walk: the prison does not find its cells");
            return;
        }
        act(20, q -> {
            for (Module module : new Module[] {Module.MINISTRY, Module.AZKABAN}) {
                ModuleManager.overrideCached(module, ModuleState.ENABLED);
            }
            look(q, AzkabanBlueprint.PIER_X + 0.5, AzkabanBlueprint.PIER_Y, AzkabanBlueprint.PIER_Z + 0.5, 29, 30, 29);
            q.setGameMode(GameType.SURVIVAL);
            q.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 5));
            q.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            MinistryRecords.mutate(q, record -> record.withOffence(MagicalOffence.CRUCIO, 10.0f));
            AzkabanSentences.sentence(q, MagicalOffence.CRUCIO);
            tell("sentenced", q);
        });
        script.add(new Step("prison_taken", 1, q -> {}));
        act(320, q -> tell("on the way", q));
        script.add(new Step("prison_cell", 1, q -> {}));
        act(20, q -> {
            tell("in the cell", q);
            BlockPos feet = cell(q).feet();
            aim(q, Vec3.atBottomCenterOf(feet), Vec3.atCenterOf(corner(q)));
        });
        for (int stroke = 0; stroke < SentenceRules.CHORE_STROKES; stroke++) {
            if (stroke == 5) {
                script.add(new Step("prison_work", 1, q -> {}));
            }
            act(10, q -> {
                if (!AzkabanSentences.use(q, corner(q))) {
                    LOGGER.error("Azkaban walk: the cauldron is no work at {}", corner(q));
                }
            });
        }
        act(20, q -> tell("worked", q));
        act(20, q -> {
            BlockPos door = cell(q).door();
            aim(q, Vec3.atBottomCenterOf(cell(q).feet()), Vec3.atCenterOf(door));
            q.setData(ModAttachments.PRISONER_STATE.get(),
                    AzkabanSentences.state(q).withDoorStrokes(SentenceRules.DOOR_STROKES - 1));
            // Whoever stands guard there would hear it; what is tried here is the door.
            q.level().getEntitiesOfClass(DementorEntity.class, new AABB(door).inflate(40)).forEach(DementorEntity::discard);
            AzkabanSentences.use(q, door);
            tell("door", q);
        });
        script.add(new Step("prison_door", 1, q -> {}));
        act(30, q -> {
            Vec3 bars = Vec3.atCenterOf(cell(q).door());
            Vec3 stand = Vec3.atBottomCenterOf(cell(q).outside());
            Vec3 away = new Vec3(stand.x - bars.x, 0, stand.z - bars.z).normalize();
            aim(q, stand.add(away), stand.add(away.scale(20)).add(0, 1.5, 0));
        });
        script.add(new Step("prison_alarm", 1, q -> {}));
        act(4, q -> look(q, 28.5, 7, 28.5, 34, 9, 34));
        act(20, q -> tell("at the gate", q));
        script.add(new Step("prison_gate", 1, q -> {}));
        act(20, q -> {
            BlockPos locker = origin.offset(AzkabanBlueprint.LOCKER_FROM[0], AzkabanBlueprint.LOCKER_FROM[1],
                    AzkabanBlueprint.LOCKER_FROM[2]);
            LOGGER.info("Azkaban walk: locker is {}", q.level().getBlockState(locker));
            clickLocker(q);
            tell("at the locker", q);
        });
        script.add(new Step("prison_locker", 1, q -> {}));
        BlockPos mouth = site.caveMouth();
        Vec3 sea = Vec3.atBottomCenterOf(mouth);
        Vec3 shaft = site.shaft();
        Vec3 inland = new Vec3(shaft.x - sea.x, 0, shaft.z - sea.z).normalize();
        // Straight in along the passage: it runs along one axis.
        Vec3 along = Math.abs(inland.x) > Math.abs(inland.z) ? new Vec3(Math.signum(inland.x), 0, 0)
                : new Vec3(0, 0, Math.signum(inland.z));
        act(60, q -> {
            q.setNoGravity(true);
            q.setGameMode(GameType.SPECTATOR);
            aim(q, sea.add(along.scale(9)).add(0, 0.2, 0), sea.add(0, 1, 0));
        });
        script.add(new Step("prison_cave", 1, q -> {}));
        act(30, q -> {
            tell("in the cave", q);
            LOGGER.info("Azkaban walk: boats {}", q.level().getEntitiesOfClass(VehicleEntity.class,
                    new AABB(mouth).inflate(16)).stream().map(boat -> boat.position().toString()).toList());
            aim(q, sea.subtract(along.scale(9)).add(0, 2, 0), sea.add(along.scale(6)));
        });
        script.add(new Step("prison_mouth", 1, q -> {}));
        // The stairs down to it, up from the water: eyes just under the roof of the cave, a few blocks before the first.
        // No light hangs there, so this one picture is taken with night vision.
        act(30, q -> {
            int foot = 1;
            while (foot < 64 && !(q.level().getBlockState(BlockPos.containing(sea.add(along.scale(foot)).add(0, -1, 0)))
                    .getBlock() instanceof StairBlock)) {
                foot++;
            }
            LOGGER.info("Azkaban walk: stairs {} blocks in from the mouth", foot);
            q.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false));
            aim(q, sea.add(along.scale(foot - 4)).add(0, 0.2, 0), sea.add(along.scale(foot + 3)).add(0, 2.5, 0));
        });
        script.add(new Step("prison_stairs", 1, q -> {}));
        act(30, q -> {
            q.removeEffect(MobEffects.NIGHT_VISION);
            Vec3 out = sea.subtract(along.scale(90));
            aim(q, out, sea.add(0, 40, 0));
        });
        script.add(new Step("prison_escaped", 1, q -> {}));
        act(200, q -> {
            tell("escaped", q);
            q.setNoGravity(false);
            q.setGameMode(GameType.SURVIVAL);
            LOGGER.info("Azkaban walk: surrender {}", MinistryTrace.answerSummons(q));
            tell("surrendered", q);
        });
        act(20, q -> {
            tell("back in a cell", q);
            MinistryRecords.mutate(q, record -> record.withSentenceTicks(30));
        });
        act(60, q -> {});
        script.add(new Step("prison_served", 1, q -> {}));
        act(5, q -> tell("served", q));
    }

    private static AzkabanSite.Cell cell(ServerPlayer p) {
        return java.util.Objects.requireNonNull(AzkabanSite.of(p.level().getServer())).cell(AzkabanSentences.state(p).cell());
    }

    /** The cauldron of the prisoner's own cell. */
    private static BlockPos corner(ServerPlayer p) {
        AABB inside = cell(p).inside();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(inside.getMinPosition()),
                BlockPos.containing(inside.getMaxPosition()))) {
            if (p.level().getBlockState(pos).is(Blocks.CAULDRON)) {
                return pos.immutable();
            }
        }
        return cell(p).feet();
    }

    private static void aim(ServerPlayer p, Vec3 from, Vec3 at) {
        look(p, from.x - origin.getX(), from.y - origin.getY(), from.z - origin.getZ(), at.x - origin.getX(),
                at.y - origin.getY(), at.z - origin.getZ());
    }

    private static void tell(String when, ServerPlayer p) {
        var record = MinistryRecords.get(p);
        LOGGER.info("Azkaban walk: {}: {} at {}, left {}, fugitive {}, health {}, carries {} + {}", when,
                AzkabanSentences.state(p), p.position().subtract(Vec3.atLowerCornerOf(origin)), record.sentenceTicks(),
                record.fugitive(), p.getHealth(), p.getInventory().getItem(3), p.getItemBySlot(EquipmentSlot.HEAD));
    }

    /** A look into a room slot: u along the wall, w from the outer wall to the gallery and beyond, v over the floor. */
    private static void room(String name, int slot, int level, double u, double w, double tu, double tv, double tw) {
        int offset = 14 + 9 * (slot % 3);
        int y = 7 + 8 * level;
        if (slot < 3) {
            shot(name, offset + u, y, 3 + w, offset + tu, y - 1 + tv, 3 + tw);
        } else {
            shot(name, 3 + w, y, offset + u, 3 + tw, y - 1 + tv, offset + tu);
        }
    }

    // ── what the server does ─────────────────────────────────────────────────

    private static ChunkPos target(ServerLevel level) {
        var holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                .getOrThrow(AzkabanStructures.AZKABAN_FORTRESS_KEY);
        var state = level.getChunkSource().getGeneratorState();
        for (var placement : state.getPlacementsForStructure(holder)) {
            if (placement instanceof OnePerWorldPlacement once) {
                return once.target(state);
            }
        }
        throw new IllegalStateException("Azkaban has no placement");
    }

    private static AzkabanPiece piece(ServerLevel level) {
        ChunkPos chunk = target(level);
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                .getOrThrow(AzkabanStructures.AZKABAN_FORTRESS_KEY).value();
        var start = level.getChunk(chunk.x, chunk.z).getStartForStructure(structure);
        if (start != null) {
            for (StructurePiece piece : start.getPieces()) {
                if (piece instanceof AzkabanPiece azkaban) {
                    return azkaban;
                }
            }
        }
        LOGGER.info("Azkaban walk: no Azkaban in chunk {}", chunk);
        return null;
    }

    /** The chunks the island spans, first through the command, then by hand, which also times them with the module off. */
    private static void generate(ServerPlayer p) {
        ServerLevel level = p.level().getServer().overworld();
        long began = System.nanoTime();
        ChunkPos chunk = target(level);
        LOGGER.info("Azkaban walk: target chunk {} found in {} ms", chunk, (System.nanoTime() - began) / 1_000_000);
        for (String command : new String[] {"wandb world azkaban locate", "wandb world azkaban force_generate",
                "wandb world azkaban teleport"}) {
            began = System.nanoTime();
            level.getServer().getCommands().performPrefixedCommand(
                    p.createCommandSourceStack().withSource(new net.minecraft.commands.CommandSource() {
                        @Override
                        public void sendSystemMessage(net.minecraft.network.chat.Component message) {
                            LOGGER.info("Azkaban walk: \"{}\" says {}", command, message.getString());
                        }

                        @Override
                        public boolean acceptsSuccess() {
                            return true;
                        }

                        @Override
                        public boolean acceptsFailure() {
                            return true;
                        }

                        @Override
                        public boolean shouldInformAdmins() {
                            return false;
                        }
                    }), command);
            LOGGER.info("Azkaban walk: \"{}\" took {} ms, the player is at {}", command,
                    (System.nanoTime() - began) / 1_000_000, p.position());
        }
        began = System.nanoTime();
        for (int dx = -5; dx <= 6; dx++) {
            for (int dz = -5; dz <= 6; dz++) {
                level.getChunk(chunk.x + dx, chunk.z + dz);
            }
        }
        LOGGER.info("Azkaban walk: the same 144 chunks by hand took {} ms more", (System.nanoTime() - began) / 1_000_000);
        if (piece(level) == null) {
            Map<String, Integer> above = new TreeMap<>();
            for (BlockPos pos : BlockPos.betweenClosed(chunk.getMinBlockX() - 80, level.getSeaLevel(), chunk.getMinBlockZ() - 80,
                    chunk.getMaxBlockX() + 80, level.getSeaLevel() + 120, chunk.getMaxBlockZ() + 80)) {
                if (!level.getBlockState(pos).isAir()) {
                    above.merge(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString(), 1, Integer::sum);
                }
            }
            LOGGER.info("Azkaban walk: blocks above the sea there: {}; recorded centre {}", above,
                    AzkabanWorldData.get(level).getCenter());
        }
    }

    private static void arrive(ServerPlayer p) {
        ServerLevel level = p.level().getServer().overworld();
        AzkabanPiece piece = piece(level);
        LOGGER.info("Azkaban walk: recorded centre {}", AzkabanWorldData.get(level).getCenter());
        if (piece != null) {
            origin = piece.origin();
            LOGGER.info("Azkaban walk: origin {}, levels {}, below {}", origin, piece.blueprint().levels(),
                    piece.blueprint().below());
            look(p, 23, 30, 23, 12, 30, 12);
        }
    }

    /** Holds the world against the drawing: whatever a later step put over it shows up here. */
    private static void compare(ServerPlayer p) {
        ServerLevel level = p.level().getServer().overworld();
        AzkabanPiece piece = piece(level);
        if (piece == null) {
            return;
        }
        Canvas canvas = piece.blueprint().canvas();
        Map<String, Integer> other = new TreeMap<>();
        Map<String, String> where = new TreeMap<>();
        int same = 0;
        for (int x = Canvas.MIN; x <= Canvas.MAX; x++) {
            for (int z = Canvas.MIN; z <= Canvas.MAX; z++) {
                for (int y = Canvas.MIN_Y; y <= Canvas.MAX_Y; y++) {
                    String drawn = canvas.state(x, y, z);
                    if (drawn.isEmpty()) {
                        continue;
                    }
                    String name = drawn.contains("[") ? drawn.substring(0, drawn.indexOf('[')) : drawn;
                    var state = level.getBlockState(origin.offset(x, y, z));
                    String found = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
                    if (found.equals(name)) {
                        same++;
                    } else {
                        other.merge(name + " -> " + found, 1, Integer::sum);
                        where.putIfAbsent(name + " -> " + found, x + " " + y + " " + z);
                    }
                }
            }
        }
        LOGGER.info("Azkaban walk: {} blocks as drawn, others {} first at {}", same, other, where);
    }

    /** Where every Dementor is, in local coordinates, and whether it is stuck in something. */
    private static void follow(ServerPlayer p) {
        ServerLevel level = p.level().getServer().overworld();
        List<DementorEntity> all = level.getEntitiesOfClass(DementorEntity.class, new AABB(origin).inflate(250));
        StringBuilder text = new StringBuilder();
        for (DementorEntity d : all) {
            text.append(String.format(java.util.Locale.ROOT, " #%d %.1f/%.1f/%.1f%s", d.getId(), d.getX() - origin.getX(),
                    d.getY() - origin.getY(), d.getZ() - origin.getZ(), level.noCollision(d) ? "" : " IN A WALL"));
        }
        LOGGER.info("Azkaban walk: {} Dementors:{}", all.size(), text);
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
        act(5, AzkabanWalkCapture::start);
        if (MODE.equals("reload")) {
            mc.createWorldOpenFlows().openWorld(WORLD, () -> stage = 3);
            return;
        }
        long seed = Long.parseLong(System.getenv().getOrDefault("WB_AZKABAN_WALK_SEED", "271828182"));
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
                    LOGGER.info("Azkaban walk: pressing {}", button.getMessage().getString());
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
        if (stage == 2 && step > 0 && script.get(step - 1).shot().endsWith("_board")
                && mc.screen instanceof at.koopro.wizardsandbeasts.client.location.LocationScreen) {
            mc.setScreen(null);
        }
        if (mc.screen != null && !(mc.screen instanceof at.koopro.wizardsandbeasts.client.location.LocationScreen)) {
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
        Path file = mc.gameDirectory.toPath().resolve(Path.of(Screenshot.SCREENSHOT_DIR, "azkaban_walk", name + ".png"));
        LOGGER.info("Azkaban walk: shot {} at light {}", name,
                mc.level == null ? -1 : mc.level.getMaxLocalRawBrightness(mc.player.blockPosition()));
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("Azkaban walk: cannot write {}", file, e);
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
            LOGGER.info("Azkaban walk: done");
            mc.stop();
            return;
        }
        begin(mc, server);
    }

    /** Runs a step on the server and counts its ticks from when it is done: a step may add further ones. */
    private static void begin(Minecraft mc, MinecraftServer server) {
        Step current = script.get(step);
        mc.options.hideGui = !MODE.equals("prison");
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
                LOGGER.error("Azkaban walk: step {} failed", step, e);
            }
            mc.execute(() -> wait = current.ticks());
        });
    }
}
