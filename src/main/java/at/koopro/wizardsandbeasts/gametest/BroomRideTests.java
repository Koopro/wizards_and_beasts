package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.entity.broom.BroomEntity;
import at.koopro.wizardsandbeasts.entity.broom.BroomSpeedGuard;
import at.koopro.wizardsandbeasts.registry.BroomItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Broom flight against a real server: where the rider ends up, what flying costs, and what a broom does
 * when nobody is on it.
 *
 * <p>Each of these shipped wrong while every unit test passed, because each is a composition a unit test
 * cannot see. The seat arithmetic was internally consistent and still put every rider 0.6 blocks inside the
 * broom, because {@code Entity.positionRider} subtracts the passenger's own vehicle attachment. The
 * durability catch-all was a reasonable rule applied to a motion the server only ever observes from
 * packets. So these assert the consequence — where the player actually is, what the durability actually
 * reads, how far the broom actually moved — never the field the code under test sets.
 */
public final class BroomRideTests {

    /** Where the broom starts: inside the air {@link #clearTheSite} opens up, off the stone floor. */
    private static final BlockPos BROOM_AT = new BlockPos(1, 2, 1);
    /** Ticks of packet-shaped position steps. The old catch-all billed every other one of them. */
    private static final int JITTER_TICKS = 40;
    /** How long a let-go broom is watched. */
    private static final int SETTLE_TICKS = 20;
    /**
     * How far the old unridden fall — {@code -0.04} a tick under {@code 0.95} drag — carried a broom in
     * {@link #SETTLE_TICKS}: {@code 0.8 * (20 - 19 * (1 - 0.95^20))}.
     */
    private static final double OLD_FALL_BLOCKS = 6.25;

    private BroomRideTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("broom_rider_stands_on_the_broom_facing_along_it",
                "broom: a mounted player's feet are on the broom's position, body turned with it, box grown to theirs",
                BroomRideTests::riderStandsOnTheBroom);
        tests.add("broom_packet_jitter_costs_no_durability",
                "broom: position steps the server only learns from packets are not billed as crashes",
                BroomRideTests::packetJitterCostsNoDurability);
        tests.add("broom_let_go_settles_rather_than_drops",
                "broom: with nobody riding it, a broom in mid-air sinks gently instead of falling",
                BroomRideTests::letGoBroomSettles);
        tests.add("broom_crash_report_reaches_the_server",
                "broom: the rider's first crash report costs durability, a second inside the interval does not",
                BroomRideTests::crashReportReachesTheServer);
        tests.add("broom_crash_feedback_is_paced",
                "broom: scraping a wall is told and heard once a second, not on every report",
                BroomRideTests::crashFeedbackIsPaced);
        tests.add("broom_rider_aims_past_the_broom",
                "broom: a rider's crosshair does not rest on their own broom, so a wand can be used from the saddle",
                BroomRideTests::riderAimsPastTheBroom);
        tests.add("broom_sneak_sinks_and_only_lands_near_the_ground",
                "broom: a rider holding sneak stays on the broom in the air and is set down near the ground",
                BroomRideTests::sneakLandsNearTheGround);
        // Both alone: one stalls the server thread on purpose, the other must not be judged on a server some other
        // batch is slowing down.
        tests.addAlone("broom_speed_guard_spares_an_honest_rider_on_a_lagging_server",
                "broom: a server 100 ms late every tick hands the guard two ticks of honest travel a tick; the rider "
                        + "stays on", helper -> speedGuard(helper, "BroomLagged", 100, false), 200);
        tests.addAlone("broom_speed_guard_sets_down_a_forged_speed",
                "broom: three times the server's ceiling, sustained, sets the rider down within seconds",
                helper -> speedGuard(helper, "BroomForger", 0, true), 200);
        tests.addAlone("broom_speed_guard_holds_an_unboosted_broom_to_its_cruise",
                "broom: a rider who is not boosting, held at the boosted speed the old ceiling let through, is set "
                        + "down", helper -> unboostedAtBoostSpeed(helper), 200);
        tests.addAlone("broom_speed_guard_catches_a_forged_climb",
                "broom: a broom forged to climb and drop half again faster than it can is set down",
                BroomRideTests::forgedClimb, 200);
        tests.addAlone("broom_speed_guard_puts_a_forger_back_and_bars_a_remount",
                "broom: a rider set down by the guard is put back where they last flew within the rules, falls "
                        + "slowly and may not mount again at once", BroomRideTests::forgerPutBack, 200);
    }

    // -- scenarios ---------------------------------------------------------------------------------

    /** The rider's eyes are inside the ridden broom's box; picked, it took every use key and nobody cast from it. */
    private static void riderAimsPastTheBroom(GameTestHelper helper) {
        clearTheSite(helper, 5);
        BroomEntity broom = helper.spawn(ModEntities.BROOM.get(), BROOM_AT);
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "BroomCaster");
        WizardTestSupport.check(helper, broom.isPickable(), () -> "nobody can mount a broom they cannot aim at");
        player.startRiding(broom);
        helper.runAfterDelay(2, () -> {
            try {
                Vec3 eye = player.getEyePosition();
                Vec3 reach = player.getViewVector(1.0f).scale(4.0);
                EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, eye.add(reach),
                        player.getBoundingBox().expandTowards(reach).inflate(1.0), EntitySelector.CAN_BE_PICKED, 16.0);
                WizardTestSupport.check(helper, hit == null, () -> "a rider's crosshair is on " + hit.getEntity()
                        + ": using a wand from the saddle would use that instead");
                player.stopRiding();
                WizardTestSupport.check(helper, broom.isPickable(), () -> "the broom stayed out of reach once left");
            } finally {
                WizardTestSupport.retire(helper, player);
            }
            helper.succeed();
        });
    }

    /** Sneak sinks a broom; vanilla also leaves the vehicle on it, which dropped riders from any height. */
    private static void sneakLandsNearTheGround(GameTestHelper helper) {
        clearTheSite(helper, 7);
        helper.setBlock(new BlockPos(BROOM_AT.getX(), 1, BROOM_AT.getZ()), Blocks.STONE);
        BroomEntity broom = helper.spawn(ModEntities.BROOM.get(), BROOM_AT);
        Vec3 aloft = helper.absoluteVec(new Vec3(BROOM_AT.getX() + 0.5, 5.0, BROOM_AT.getZ() + 0.5));
        broom.snapTo(aloft.x, aloft.y, aloft.z, 0.0f, 0.0f);
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "BroomSinker");
        player.startRiding(broom);
        player.setLastClientInput(new Input(false, false, false, false, false, true, false));
        player.setShiftKeyDown(true);
        helper.runAfterDelay(5, () -> {
            boolean stayed = player.getVehicle() == broom;
            if (!stayed) {
                WizardTestSupport.retire(helper, player);
            }
            WizardTestSupport.check(helper, stayed, () -> "sneak threw the rider off three blocks up");
            broom.absSnapTo(aloft.x, aloft.y - 2.5, aloft.z, 0.0f, 0.0f);
        });
        helper.runAfterDelay(10, () -> {
            try {
                WizardTestSupport.check(helper, !player.isPassenger(),
                        () -> "sneak does not set the rider down half a block above the ground");
                helper.succeed();
            } finally {
                WizardTestSupport.retire(helper, player);
                broom.discard();
            }
        });
    }

    private static void riderStandsOnTheBroom(GameTestHelper helper) {
        clearTheSite(helper, 5);
        BroomEntity broom = helper.spawn(ModEntities.BROOM.get(), BROOM_AT);
        broom.setYRot(90.0f);
        float parkedHeight = broom.getBbHeight();
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "BroomRider");
        player.startRiding(broom);

        helper.runAfterDelay(3, () -> {
            try {
                WizardTestSupport.check(helper, player.getVehicle() == broom,
                        () -> "startRiding did not seat the player on the broom; nothing below was measured");
                double feetOffset = player.getY() - broom.getY();
                WizardTestSupport.check(helper, Math.abs(feetOffset) < 1.0e-6,
                        () -> "the rider's feet are " + feetOffset + " blocks from the broom's position. The seat "
                                + "must cancel the rider's own vehicle attachment exactly, or the rider is drawn "
                                + "that far into, or above, the broom");
                WizardTestSupport.check(helper, sameAngle(player.yBodyRot, broom.getYRot()),
                        () -> "the rider's body is at " + player.yBodyRot + " on a broom facing "
                                + broom.getYRot() + "; legs posed astride the shaft point across it");
                WizardTestSupport.check(helper, near(broom.getBbHeight(), player.getBbHeight()),
                        () -> "a ridden broom's box is " + broom.getBbHeight() + " tall against a "
                                + player.getBbHeight() + "-tall rider; it must be the rider's box, or their "
                                + "head flies into ceilings");

                player.stopRiding();
                WizardTestSupport.check(helper, near(broom.getBbHeight(), parkedHeight),
                        () -> "after dismounting the broom kept a " + broom.getBbHeight()
                                + "-tall box; a parked broom is " + parkedHeight + " tall");
                helper.succeed();
            } finally {
                WizardTestSupport.retire(helper, player);
                broom.discard();
            }
        });
    }

    private static void packetJitterCostsNoDurability(GameTestHelper helper) {
        clearTheSite(helper, 5);
        BroomEntity broom = helper.spawn(ModEntities.BROOM.get(), BROOM_AT);
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "BroomJitter");
        player.startRiding(broom);
        int before = broom.getCurrentDurability();
        double homeX = broom.getX();

        for (int tick = 1; tick <= JITTER_TICKS; tick++) {
            boolean out = tick % 4 == 1;
            // One block out and straight back, then two still ticks. It is what a late packet and the doubled
            // one after it look like to a server that learns a ridden broom's position only from
            // ServerboundMoveVehiclePacket: the observed motion swings by a full block between ticks while the
            // broom goes nowhere, and never touches anything.
            helper.runAfterDelay(tick, () -> broom.absSnapTo(out ? homeX + 1.0 : homeX, broom.getY(),
                    broom.getZ(), broom.getYRot(), broom.getXRot()));
        }

        helper.runAfterDelay(JITTER_TICKS + 2, () -> {
            try {
                int after = broom.getCurrentDurability();
                WizardTestSupport.check(helper, broom.isAlive(),
                        () -> "the broom broke during " + JITTER_TICKS + " ticks of flying into nothing");
                WizardTestSupport.check(helper, after == before,
                        () -> JITTER_TICKS + " ticks of packet-shaped position steps cost " + (before - after)
                                + " durability. A broom that hit nothing must lose nothing.");
                helper.succeed();
            } finally {
                WizardTestSupport.retire(helper, player);
                broom.discard();
            }
        });
    }

    /**
     * The server half of a crash. A ridden broom's collisions are seen only by the rider's client, so every
     * crash consequence that is server state hangs off {@code acceptImpactReport}. Its rate limit once
     * started from {@code Long.MIN_VALUE}; {@code now - MIN_VALUE} overflowed negative and every report, the
     * first included, was dropped as too soon.
     */
    private static void crashReportReachesTheServer(GameTestHelper helper) {
        clearTheSite(helper, 5);
        BroomEntity broom = helper.spawn(ModEntities.BROOM.get(), BROOM_AT);
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "BroomCrash");
        player.startRiding(broom);
        int before = broom.getCurrentDurability();
        // Moderate on BroomTuning's scale: wears the broom without destroying it.
        float moderate = 0.8f;

        helper.runAfterDelay(2, () -> {
            try {
                broom.acceptImpactReport(false, moderate);
                int afterFirst = broom.getCurrentDurability();
                WizardTestSupport.check(helper, afterFirst < before,
                        () -> "a moderate crash report left durability at " + afterFirst + " (was " + before
                                + "); the server dropped the rider's first report");
                broom.acceptImpactReport(false, moderate);
                int afterSecond = broom.getCurrentDurability();
                WizardTestSupport.check(helper, afterSecond == afterFirst,
                        () -> "a second report in the same tick cost " + (afterFirst - afterSecond)
                                + " more durability; the per-broom rate limit is gone");
                helper.succeed();
            } finally {
                WizardTestSupport.retire(helper, player);
                broom.discard();
            }
        });
    }

    private static void crashFeedbackIsPaced(GameTestHelper helper) {
        clearTheSite(helper, 5);
        BroomEntity broom = helper.spawn(ModEntities.BROOM.get(), BROOM_AT);
        helper.runAfterDelay(1, () -> {
            WizardTestSupport.check(helper, broom.takeImpactFeedback(), () -> "the first crash of a broom was not told");
            WizardTestSupport.check(helper, !broom.takeImpactFeedback(),
                    () -> "a second crash in the same tick was told again");
        });
        helper.runAfterDelay(11, () -> WizardTestSupport.check(helper, !broom.takeImpactFeedback(),
                () -> "a crash half a second later was told again"));
        helper.runAfterDelay(22, () -> {
            try {
                WizardTestSupport.check(helper, broom.takeImpactFeedback(),
                        () -> "a crash more than a second later was not told");
                helper.succeed();
            } finally {
                broom.discard();
            }
        });
    }

    private static void letGoBroomSettles(GameTestHelper helper) {
        clearTheSite(helper, 11);
        // An unridden broom only moves if its chunk ticks entities. Nothing guaranteed that here: the scenario
        // passed while some neighbouring scenario's player happened to keep the chunk ticking, and measured
        // "moved 0.0 blocks" whenever the batch layout put no player nearby. Force it, and wait, as the other
        // entity-moving scenarios do.
        BlockPos siteMin = new BlockPos(0, 0, 0);
        BlockPos siteMax = new BlockPos(2, 11, 2);
        WizardTestSupport.forceChunks(helper, siteMin, siteMax);
        BroomEntity[] broom = new BroomEntity[1];
        double[] startY = new double[1];

        helper.startSequence()
                .thenWaitUntil(() -> WizardTestSupport.checkChunksTick(helper, siteMin, siteMax))
                .thenExecute(() -> {
                    broom[0] = helper.spawn(ModEntities.BROOM.get(), new BlockPos(1, 9, 1));
                    startY[0] = broom[0].getY();
                })
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    try {
                        double fell = startY[0] - broom[0].getY();
                        WizardTestSupport.check(helper, fell > 0.1,
                                () -> "a broom nobody is riding moved " + fell + " blocks in " + SETTLE_TICKS
                                        + " ticks; it must settle rather than hang in the air");
                        WizardTestSupport.check(helper, fell < OLD_FALL_BLOCKS * 0.6,
                                () -> "a let-go broom fell " + fell + " blocks in " + SETTLE_TICKS + " ticks, against "
                                        + OLD_FALL_BLOCKS + " for the old plank-like fall; it must drift down");
                    } finally {
                        broom[0].discard();
                    }
                })
                .thenSucceed();
    }

    /**
     * The boost counts only while the server knows it is firing. The old ceiling always allowed boost × 1.5, so a
     * forged client that never boosted could fly at one and a half boosts for as long as it liked. Here a Nimbus 2000
     * nobody boosts is moved at that old allowance, every tick, on a healthy server.
     */
    private static void unboostedAtBoostSpeed(GameTestHelper helper) {
        clearTheSite(helper, 5);
        BlockPos siteMin = new BlockPos(0, 0, 0);
        BlockPos siteMax = new BlockPos(24, 5, 2);
        WizardTestSupport.forceChunks(helper, siteMin, siteMax);
        BroomEntity broom = helper.spawn(ModEntities.BROOM.get(), BROOM_AT);
        broom.setBroomStack(BroomItemRegistry.NIMBUS_2000.get().getDefaultInstance());
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "BroomCruiser");
        player.startRiding(broom);
        double homeX = broom.getX();
        double step = BroomSpeedGuard.topSpeed(broom, player, true) * 1.5;
        float ceiling = BroomSpeedGuard.ceiling(broom, player);
        WizardTestSupport.check(helper, step > ceiling && step < ceiling * BroomSpeedGuard.GROSS,
                () -> "the step " + step + " must sit between the cruise ceiling " + ceiling + " and the gross limit");
        clearTheSite(helper, Math.min(siteMax.getX(), BROOM_AT.getX() + (int) Math.ceil(step) + 2), 5);
        int flightTicks = 100;
        int[] setDownAt = { -1 };
        for (int tick = 1; tick <= flightTicks; tick++) {
            boolean out = tick % 2 == 1;
            int t = tick;
            helper.runAfterDelay(tick, () -> {
                if (setDownAt[0] >= 0) return;
                if (player.getVehicle() != broom) {
                    setDownAt[0] = t;
                    return;
                }
                broom.absSnapTo(out ? homeX + step : homeX, broom.getY(), broom.getZ(), broom.getYRot(),
                        broom.getXRot());
            });
        }
        helper.runAfterDelay(flightTicks + 2, () -> {
            try {
                WizardTestSupport.check(helper, setDownAt[0] > 0,
                        () -> "an unboosted broom held at " + step + " blocks a tick (cruise ceiling " + ceiling
                                + ") for " + flightTicks + " ticks was never stopped");
                helper.succeed();
            } finally {
                WizardTestSupport.retire(helper, player);
                broom.discard();
            }
        });
    }

    /** Before, only horizontal travel was measured: a forged client could climb or drop at any speed. */
    private static void forgedClimb(GameTestHelper helper) {
        clearTheSite(helper, 5);
        WizardTestSupport.forceChunks(helper, new BlockPos(0, 0, 0), new BlockPos(2, 5, 2));
        BroomEntity broom = helper.spawn(ModEntities.BROOM.get(), BROOM_AT);
        broom.setBroomStack(BroomItemRegistry.NIMBUS_2000.get().getDefaultInstance());
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "BroomClimber");
        player.startRiding(broom);
        double homeY = broom.getY();
        float climb = BroomSpeedGuard.climbCeiling(broom, player, false);
        double step = climb * 1.5;
        int flightTicks = 100;
        int[] setDownAt = { -1 };
        for (int tick = 1; tick <= flightTicks; tick++) {
            boolean up = tick % 2 == 1;
            int t = tick;
            helper.runAfterDelay(tick, () -> {
                if (setDownAt[0] >= 0) return;
                if (player.getVehicle() != broom) {
                    setDownAt[0] = t;
                    return;
                }
                broom.absSnapTo(broom.getX(), up ? homeY + step : homeY, broom.getZ(), broom.getYRot(),
                        broom.getXRot());
            });
        }
        helper.runAfterDelay(flightTicks + 2, () -> {
            try {
                WizardTestSupport.check(helper, setDownAt[0] > 0,
                        () -> "a broom forged to climb and drop " + step + " blocks a tick (climb ceiling " + climb
                                + ") for " + flightTicks + " ticks was never stopped");
                helper.succeed();
            } finally {
                WizardTestSupport.retire(helper, player);
                broom.discard();
            }
        });
    }

    /**
     * What being caught costs: honest flight long enough to leave a clean position behind, then a forged dash. The
     * rider must end up back near the honest part of the flight, not out at the forged spot, with slow falling, and a
     * mount right after must be refused.
     */
    private static void forgerPutBack(GameTestHelper helper) {
        BlockPos siteMax = new BlockPos(24, 5, 2);
        WizardTestSupport.forceChunks(helper, new BlockPos(0, 0, 0), siteMax);
        BroomEntity broom = helper.spawn(ModEntities.BROOM.get(), BROOM_AT);
        broom.setBroomStack(BroomItemRegistry.NIMBUS_2000.get().getDefaultInstance());
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "BroomPutBack");
        player.startRiding(broom);
        double homeX = broom.getX();
        double honest = BroomSpeedGuard.topSpeed(broom, player, false) * 0.5;
        double forged = BroomSpeedGuard.ceiling(broom, player) * 3;
        clearTheSite(helper, Math.min(siteMax.getX(), BROOM_AT.getX() + (int) Math.ceil(forged) + 2), 5);
        int honestTicks = 40;
        int flightTicks = 100;
        int[] setDownAt = { -1 };
        boolean[] refusedAtOnce = { false };
        for (int tick = 1; tick <= flightTicks; tick++) {
            boolean out = tick % 2 == 1;
            double step = tick <= honestTicks ? honest : forged;
            int t = tick;
            helper.runAfterDelay(tick, () -> {
                if (setDownAt[0] >= 0) return;
                if (player.getVehicle() != broom) {
                    setDownAt[0] = t;
                    refusedAtOnce[0] = BroomSpeedGuard.refuseMount(player);
                    return;
                }
                broom.absSnapTo(out ? homeX + step : homeX, broom.getY(), broom.getZ(), broom.getYRot(),
                        broom.getXRot());
            });
        }
        helper.runAfterDelay(flightTicks + 2, () -> {
            try {
                WizardTestSupport.check(helper, setDownAt[0] > honestTicks,
                        () -> "the forged dash was " + (setDownAt[0] < 0 ? "never stopped"
                                : "stopped at tick " + setDownAt[0] + ", inside the honest part"));
                double fromHome = player.getX() - homeX;
                WizardTestSupport.check(helper, fromHome < honest + 0.5,
                        () -> "the rider was left " + fromHome + " blocks out; the forged steps were " + forged
                                + " and the honest ones " + honest + ": the forged ground was kept");
                WizardTestSupport.check(helper, player.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING),
                        () -> "a rider set down in the air must fall slowly");
                WizardTestSupport.check(helper, refusedAtOnce[0], () -> "a remount right after was not refused");
                helper.succeed();
            } finally {
                WizardTestSupport.retire(helper, player);
                broom.discard();
            }
        });
    }

    /**
     * The speed guard against real server time (stability pass F8). A boosted Nimbus 2000 is snapped out or back
     * each tick, the way {@code ServerboundMoveVehiclePacket} moves a ridden broom. Honest: the server thread first
     * sleeps {@code stallMillis}, so each tick really comes that late, and the broom covers what its rider's client
     * flew meanwhile at boosted top speed: two client ticks' worth for a 100 ms stall, past the per-tick ceiling,
     * which is what the guard used to set riders down for. Forged: three ceilings a tick on a healthy server.
     * Out and back keeps the broom inside the forced chunks while every tick still covers the full distance.
     */
    private static void speedGuard(GameTestHelper helper, String name, long stallMillis, boolean expectSetDown) {
        clearTheSite(helper, 5);
        BlockPos siteMin = new BlockPos(0, 0, 0);
        BlockPos siteMax = new BlockPos(24, 5, 2);
        WizardTestSupport.forceChunks(helper, siteMin, siteMax);
        BroomEntity broom = helper.spawn(ModEntities.BROOM.get(), BROOM_AT);
        broom.setBroomStack(BroomItemRegistry.NIMBUS_2000.get().getDefaultInstance());
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name);
        player.startRiding(broom);
        double homeX = broom.getX();
        float ceiling = BroomSpeedGuard.ceiling(broom, player);
        // nobody presses boost here, so the honest top is the cruise
        double honestTop = BroomSpeedGuard.topSpeed(broom, player, false);
        double step = expectSetDown ? 3 * ceiling : honestTop * stallMillis / 50.0;
        // The broom is put down step blocks along x every other tick: its whole path is the site, not just the start.
        clearTheSite(helper, Math.min(siteMax.getX(), BROOM_AT.getX() + (int) Math.ceil(step) + 2), 5);
        if (!expectSetDown) {
            WizardTestSupport.check(helper, step > ceiling, () -> "the lagged step " + step + " is under the per-tick "
                    + "ceiling " + ceiling + "; the scenario would not show the old fault");
        }
        int flightTicks = 100;
        int[] setDownAt = { -1 };
        for (int tick = 1; tick <= flightTicks; tick++) {
            boolean out = tick % 2 == 1;
            int t = tick;
            helper.runAfterDelay(tick, () -> {
                if (setDownAt[0] >= 0) return;
                if (player.getVehicle() != broom) {
                    setDownAt[0] = t;
                    return;
                }
                if (stallMillis > 0) {
                    try {
                        Thread.sleep(stallMillis);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
                broom.absSnapTo(out ? homeX + step : homeX, broom.getY(), broom.getZ(), broom.getYRot(),
                        broom.getXRot());
            });
        }
        helper.runAfterDelay(flightTicks + 2, () -> {
            try {
                WizardTestSupport.check(helper, step < 24, () -> "a step of " + step + " leaves the forced site");
                if (expectSetDown) {
                    WizardTestSupport.check(helper, setDownAt[0] > 0,
                            () -> "a broom forged to " + step + " blocks a tick for " + flightTicks
                                    + " ticks was never stopped");
                } else {
                    WizardTestSupport.check(helper, setDownAt[0] < 0 && player.getVehicle() == broom,
                            () -> "an honest rider on a server " + stallMillis + " ms late every tick was set down at "
                                    + "tick " + setDownAt[0] + " (" + step + " blocks a tick, all of it time the "
                                    + "server owed)");
                }
                helper.succeed();
            } finally {
                WizardTestSupport.retire(helper, player);
                broom.discard();
            }
        });
    }

    // -- helpers -----------------------------------------------------------------------------------

    /**
     * A stone floor with {@code height} blocks of air above it. Not tidiness: an empty structure is fenced in
     * barrier blocks, and a broom spawned inside them collides with every one.
     */
    private static void clearTheSite(GameTestHelper helper, int height) {
        clearTheSite(helper, 2, height);
    }

    /**
     * {@link #clearTheSite(GameTestHelper, int)} out to {@code toX}, for a broom flown along x. Batches reuse
     * coordinates, and whatever an earlier scenario left in the flight path is flown into: water a pond had leaked
     * there once set an honest rider down at the second tick (full suite 2026-12-09).
     */
    private static void clearTheSite(GameTestHelper helper, int toX, int height) {
        for (int x = 0; x <= toX; x++) {
            for (int z = 0; z <= 2; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                for (int y = 1; y <= height; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
    }

    private static boolean sameAngle(float a, float b) {
        return Math.abs(Mth.wrapDegrees(a - b)) < 1.0e-3f;
    }

    private static boolean near(float actual, float expected) {
        return Math.abs(actual - expected) < 1.0e-3f;
    }
}
