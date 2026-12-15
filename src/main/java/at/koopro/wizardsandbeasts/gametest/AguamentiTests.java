package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.block.brew.CauldronBlockEntity;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.spell.lib.AguamentiHelper;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.spell.cast.SpellCastService;
import at.koopro.wizardsandbeasts.spell.cast.SpellExecutor;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import at.koopro.wizardsandbeasts.spell.lib.ElementalReactions;
import at.koopro.wizardsandbeasts.spell.proficiency.SpellScalingProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;
import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.retire;
import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.spellData;

/**
 * Aguamenti puts water where the jet ends — into a brewing pot, into the soil under a crop, against a wall — and
 * never onto the wizard holding it.
 *
 * <p>Each scenario drives a real hold on a real wand, ticking the mock caster by hand the way
 * {@link LeviosaThrowTests} does, and asserts on the world: the pot's water, the soil's moisture, and every fluid
 * cell around the caster. A long hold is three source-placement windows and then some, which is how far the old aim
 * needed to walk its placements back into the caster's face.
 */
public final class AguamentiTests {

    private static final String SPELL_ID = "aguamenti";
    /** {@code aguamenti} declares a {@code knows} requirement on this. */
    private static final String PREREQUISITE_ID = "lumos";

    /** Caster's feet, facing +Z down the lane. A standing player's eyes are 1.62 above, in {@link #HEAD}. */
    private static final Vec3 CASTER = new Vec3(1.5, 1.0, 0.5);
    private static final double EYE_HEIGHT = 1.62;
    private static final BlockPos HEAD = new BlockPos(1, 2, 0);

    private static final int LONG_HOLD_TICKS = AguamentiHelper.AGUAMENTI_MIN_HOLD_FOR_SOURCE * 3 + 10;
    /** Top of the cleared column and of the search for stray water: past the jet's reach straight up. */
    private static final int SKY_TOP = 40;

    private AguamentiTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("aguamenti_mixed_cone", "a single cast can steam a wet target and burn a dry one",
                AguamentiTests::mixedCone);
        tests.addAlone("aguamenti_immersion", "standing in water triggers steam without a prior jet",
                AguamentiTests::immersion);
        tests.addAlone("aguamenti_full_pot", "a full pot takes no further practice or source water",
                AguamentiTests::fullPot);
        tests.addAlone("aguamenti_focus_and_steam", "a controlled jet soaks without shoving or flooding, then steam replaces fire",
                AguamentiTests::focusAndSteam);
        tests.addAlone("aguamenti_blocked", "a wall stops the pressure jet", AguamentiTests::blocked);
        tests.addAlone("aguamenti_frost", "only the first freeze consumes the water trace", AguamentiTests::frost);
        tests.addAlone("aguamenti_candle", "focused fire and water toggle a candle safely", AguamentiTests::candle);
        tests.add("aguamenti_fills_a_brewing_cauldron", "aguamenti: fills an empty brewing pot",
                AguamentiTests::fillsABrewingCauldron);
        tests.add("aguamenti_waters_farmland_under_a_crop", "aguamenti: waters the soil a crop stands in",
                AguamentiTests::watersFarmlandUnderACrop);
        tests.add("aguamenti_at_open_sky_pours_nothing", "aguamenti: a jet that hits nothing places nothing",
                AguamentiTests::atOpenSkyPoursNothing);
        tests.add("aguamenti_under_a_low_ceiling_spares_the_caster", "aguamenti: no source over the caster",
                AguamentiTests::underALowCeilingSparesTheCaster);
        tests.add("aguamenti_at_a_wall_places_one_source", "aguamenti: a long hold at a wall places one source",
                AguamentiTests::atAWallPlacesOneSource);
    }

    private static void cast(ServerPlayer caster, String name) {
        var spell = Spells.byId("wizards_and_beasts:" + name);
        var context = SpellCastService.contextFor(caster, spell, caster.level());
        SpellExecutor.executeGeneric(context.withScalingProfile(SpellScalingProfile.DEFAULT), caster.level());
    }

    private static void mixedCone(GameTestHelper helper) {
        clearTheLane(helper, 4);
        var wet = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(1, 1, 3));
        var dry = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(2, 1, 3));
        ServerPlayer caster = readyCaster(helper, "water-mixed", 10);
        try {
            ElementalReactions.soak(helper.getLevel(), wet, 100);
            cast(caster, "incendio");
            check(helper, wet.hasEffect(MobEffects.SLOWNESS) && !wet.isOnFire(), () -> "wet target burned");
            check(helper, dry.isOnFire() && !dry.hasEffect(MobEffects.SLOWNESS), () -> "steam affected a dry neighbour");
            helper.succeed();
        } finally {
            wet.discard();
            dry.discard();
            retire(helper, caster);
        }
    }

    private static void immersion(GameTestHelper helper) {
        clearTheLane(helper, 4);
        var feet = new BlockPos(1, 1, 2);
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, feet);
        ServerPlayer caster = readyCaster(helper, "water-natural", 10);
        try {
            // Fluid contact is cached by Entity.baseTick. Refresh it before the source can spread.
            helper.setBlock(feet, Blocks.WATER);
            cow.baseTick();
            check(helper, cow.isInWater(), () -> "target at " + cow.position() + " in " + helper.getBlockState(feet));
            cast(caster, "incendio");
            check(helper, cow.hasEffect(MobEffects.SLOWNESS) && !cow.isOnFire(), () -> "no natural steam");
            check(helper, ElementalReactions.consumeWater(cow), () -> "immersion should keep supplying water");
            helper.succeed();
        } finally {
            cow.discard();
            retire(helper, caster);
        }
    }

    private static void fullPot(GameTestHelper helper) {
        clearTheLane(helper, 4);
        var pot = new BlockPos(1, 2, 3);
        helper.setBlock(pot, Blocks.WATER_CAULDRON.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
        ServerPlayer caster = readyCaster(helper, "water-full", 0);
        helper.startSequence().thenExecute(() -> beginCast(helper, caster))
                .thenExecuteFor(60, caster::doTick)
                .thenExecute(() -> {
                    try {
                        checkStillHolding(helper, caster);
                        var id = spellData(caster).getActiveSpellId();
                        check(helper, spellData(caster).getSuccessfulHits(id) == 0,
                                () -> "the full cauldron granted practice");
                        check(helper, fluidCells(helper, false).isEmpty(), () -> "full cauldron flooded");
                        caster.releaseUsingItem();
                    } finally {
                        retire(helper, caster);
                    }
                }).thenSucceed();
    }

    private static void focusAndSteam(GameTestHelper helper) {
        clearTheLane(helper, 4);
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(1, 1, 3));
        helper.setBlock(new BlockPos(1, 2, 4), Blocks.STONE);
        ServerPlayer caster = readyCaster(helper, "water-focus", 10);
        caster.setShiftKeyDown(true);
        var start = cow.position();
        helper.startSequence()
                .thenExecute(() -> beginCast(helper, caster))
                .thenExecuteFor(50, caster::doTick)
                .thenExecute(() -> {
                    try {
                        checkStillHolding(helper, caster);
                        caster.releaseUsingItem();
                        check(helper, cow.position().distanceTo(start) < .15, () -> "controlled jet pushed its target");
                        check(helper, fluidCells(helper, false).isEmpty(), () -> "controlled jet flooded the lane");
                        check(helper, cow.hasData(ModAttachments.SOAKED_UNTIL.get()), () -> "jet never soaked the cow");
                        caster.setShiftKeyDown(false);
                        cast(caster, "incendio");
                        var slow = cow.getEffect(MobEffects.SLOWNESS);
                        check(helper, slow != null && slow.getAmplifier() == 1 && !cow.isOnFire(),
                                () -> "wet Incendio should produce steam and Slowness II");
                        check(helper, !ElementalReactions.consumeWater(cow), () -> "the same splash paid for two bursts");
                    } finally {
                        cow.discard();
                        retire(helper, caster);
                    }
                }).thenSucceed();
    }

    private static void blocked(GameTestHelper helper) {
        clearTheLane(helper, 4);
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(1, 1, 3));
        helper.setBlock(new BlockPos(1, 1, 2), Blocks.STONE);
        helper.setBlock(new BlockPos(1, 2, 2), Blocks.STONE);
        ServerPlayer caster = readyCaster(helper, "water-wall", 10);
        helper.startSequence().thenExecute(() -> beginCast(helper, caster))
                .thenExecuteFor(25, caster::doTick)
                .thenExecute(() -> {
                    try {
                        checkStillHolding(helper, caster);
                        caster.releaseUsingItem();
                        check(helper, !cow.hasData(ModAttachments.SOAKED_UNTIL.get()), () -> "jet soaked through stone");
                    } finally {
                        cow.discard();
                        retire(helper, caster);
                    }
                }).thenSucceed();
    }

    private static void frost(GameTestHelper helper) {
        clearTheLane(helper, 4);
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(1, 1, 2));
        ServerPlayer caster = readyCaster(helper, "water-frost", 10);
        try {
            ElementalReactions.soak(helper.getLevel(), cow, 100);
            cast(caster, "glacius");
            var ice = cow.getEffect(ModEffects.PETRIFICUS_TOTALUS);
            check(helper, ice != null && ice.getDuration() == 60, () -> "wet freeze duration " + ice);
            cow.removeEffect(ModEffects.PETRIFICUS_TOTALUS);
            cast(caster, "glacius");
            var dry = cow.getEffect(ModEffects.PETRIFICUS_TOTALUS);
            check(helper, dry != null && dry.getDuration() == 40, () -> "dry freeze duration " + dry);
            cow.setData(ModAttachments.SOAKED_UNTIL.get(), helper.getLevel().getGameTime());
            check(helper, !ElementalReactions.consumeWater(cow), () -> "an expired trace triggered a reaction");
            helper.succeed();
        } finally {
            cow.discard();
            retire(helper, caster);
        }
    }

    private static void candle(GameTestHelper helper) {
        clearTheLane(helper, 4);
        BlockPos candle = new BlockPos(1, 1, 3);
        helper.setBlock(candle, Blocks.CANDLE);
        ServerPlayer caster = readyCaster(helper, "water-candle", 23);
        caster.setShiftKeyDown(true);
        cast(caster, "incendio");
        check(helper, helper.getBlockState(candle).getValue(CandleBlock.LIT), () -> "focused fire missed candle");
        helper.startSequence().thenExecute(() -> beginCast(helper, caster))
                .thenExecuteFor(45, caster::doTick)
                .thenExecute(() -> {
                    try {
                        checkStillHolding(helper, caster);
                        caster.releaseUsingItem();
                        check(helper, !helper.getBlockState(candle).getValue(CandleBlock.LIT), () -> "candle stayed lit");
                        check(helper, fluidCells(helper, false).isEmpty(), () -> "dousing placed water");
                    } finally {
                        retire(helper, caster);
                    }
                }).thenSucceed();
    }

    // ── the brewing pot ─────────────────────────────────────────────────────────────────────────

    private static void fillsABrewingCauldron(GameTestHelper helper) {
        clearTheLane(helper, 4);
        BlockPos potPos = new BlockPos(1, 2, 2);
        helper.setBlock(potPos.below(), Blocks.STONE);
        helper.setBlock(potPos, ModBlocks.PEWTER_CAULDRON.get());
        CauldronBlockEntity pot = cauldronAt(helper, potPos);
        ServerPlayer caster = readyCaster(helper, "wandb-aguamenti-brewer", 0.0f);

        helper.startSequence()
                .thenExecute(() -> beginCast(helper, caster))
                .thenExecuteFor(LONG_HOLD_TICKS, caster::doTick)
                .thenExecute(() -> {
                    checkStillHolding(helper, caster);
                    var day = at.koopro.wizardsandbeasts.spell.proficiency.SpellPractice.day(helper.getLevel().getGameTime());
                    var id = spellData(caster).getActiveSpellId();
                    check(helper, spellData(caster).getPracticeToday(id, day) == 1, () -> "expected one practice for one fill");
                    check(helper, pot.isFilled(),
                            () -> "a " + LONG_HOLD_TICKS + "-tick jet into an empty brewing pot left it dry: "
                                    + describe(caster));
                    List<String> water = fluidCells(helper, false);
                    check(helper, water.isEmpty(),
                            () -> "filling the pot also placed water: " + water + " | " + describe(caster));
                    caster.releaseUsingItem();
                })
                .thenExecute(() -> retire(helper, caster))
                .thenSucceed();
    }

    // ── the field ───────────────────────────────────────────────────────────────────────────────

    private static void watersFarmlandUnderACrop(GameTestHelper helper) {
        clearTheLane(helper, 4);
        BlockPos soil = new BlockPos(1, 1, 2);
        BlockPos crop = soil.above();
        helper.setBlock(soil, Blocks.FARMLAND);
        helper.setBlock(crop, ((CropBlock) Blocks.WHEAT).getStateForAge(CropBlock.MAX_AGE));
        // Aimed through the crop at the middle of the soil's top face. A ripe crop's outline fills its cell, so an
        // outline ray stops on the wheat and never reaches the farmland; the beam's collider ray passes through.
        Vec3 soilTop = new Vec3(1.5, 1.0 + 15.0 / 16.0, 2.5);
        float pitch = (float) Math.toDegrees(Math.atan2(CASTER.y + EYE_HEIGHT - soilTop.y, soilTop.z - CASTER.z));
        ServerPlayer caster = readyCaster(helper, "wandb-aguamenti-farmer", pitch);

        helper.startSequence()
                .thenExecute(() -> beginCast(helper, caster))
                .thenExecuteFor(LONG_HOLD_TICKS, caster::doTick)
                .thenExecute(() -> {
                    // One more channel tick inside this server tick, so no random tick can dry the soil a step
                    // between the jet and the read.
                    caster.doTick();
                    checkStillHolding(helper, caster);
                    BlockState soilState = helper.getBlockState(soil);
                    check(helper, soilState.is(Blocks.FARMLAND)
                                    && soilState.getValue(FarmBlock.MOISTURE) == FarmBlock.MAX_MOISTURE,
                            () -> "the soil under the crop is " + soilState + " after the jet, expected fully wet "
                                    + "farmland: " + describe(caster));
                    check(helper, helper.getBlockState(crop).is(Blocks.WHEAT),
                            () -> "the crop is gone after the jet, the cell is now " + helper.getBlockState(crop)
                                    + ": " + describe(caster));
                    List<String> water = fluidCells(helper, false);
                    check(helper, water.isEmpty(),
                            () -> "watering the field placed water on it: " + water + " | " + describe(caster));
                    caster.releaseUsingItem();
                })
                .thenExecute(() -> retire(helper, caster))
                .thenSucceed();
    }

    // ── the caster stays dry ────────────────────────────────────────────────────────────────────

    /** The reported bug: nothing to hit, and the hold put a source one block from the caster's eyes. */
    private static void atOpenSkyPoursNothing(GameTestHelper helper) {
        clearTheLane(helper, SKY_TOP);
        ServerPlayer caster = readyCaster(helper, "wandb-aguamenti-skyward", -90.0f);
        holdThenCheckDry(helper, caster, "a jet straight up at open sky");
    }

    /** The near side of a low ceiling is the cell right over the caster's head. */
    private static void underALowCeilingSparesTheCaster(GameTestHelper helper) {
        clearTheLane(helper, 4);
        helper.setBlock(HEAD.above(2), Blocks.STONE);
        ServerPlayer caster = readyCaster(helper, "wandb-aguamenti-cellar", -90.0f);
        holdThenCheckDry(helper, caster, "a jet at the ceiling over the caster");
    }

    /**
     * One source, against the wall. The old aim saw water, so each source it placed became the next thing the jet
     * hit, and the one after went a block nearer — three windows reached the caster's head.
     */
    private static void atAWallPlacesOneSource(GameTestHelper helper) {
        clearTheLane(helper, 4);
        BlockPos wall = new BlockPos(1, 2, 3);
        helper.setBlock(wall, Blocks.STONE);
        ServerPlayer caster = readyCaster(helper, "wandb-aguamenti-mason", 0.0f);
        String expected = wall.north().toShortString();

        helper.startSequence()
                .thenExecute(() -> beginCast(helper, caster))
                .thenExecuteFor(LONG_HOLD_TICKS, caster::doTick)
                .thenExecute(() -> {
                    checkStillHolding(helper, caster);
                    List<String> sources = fluidCells(helper, true);
                    check(helper, sources.equals(List.of(expected)),
                            () -> "a " + LONG_HOLD_TICKS + "-tick hold at a wall should leave one source, at "
                                    + expected + "; found " + sources + " | " + describe(caster));
                    check(helper, helper.getLevel().getFluidState(helper.absolutePos(HEAD)).isEmpty(),
                            () -> "water reached the caster's head: " + describe(caster));
                    caster.releaseUsingItem();
                })
                .thenExecute(() -> retire(helper, caster))
                .thenSucceed();
    }

    private static void holdThenCheckDry(GameTestHelper helper, ServerPlayer caster, String what) {
        helper.startSequence()
                .thenExecute(() -> beginCast(helper, caster))
                .thenExecuteFor(LONG_HOLD_TICKS, caster::doTick)
                .thenExecute(() -> {
                    checkStillHolding(helper, caster);
                    List<String> water = fluidCells(helper, false);
                    check(helper, water.isEmpty(),
                            () -> what + ", held " + LONG_HOLD_TICKS + " ticks, placed water: " + water
                                    + " | " + describe(caster));
                    caster.releaseUsingItem();
                })
                .thenExecute(() -> retire(helper, caster))
                .thenSucceed();
    }

    // ── shared setup ────────────────────────────────────────────────────────────────────────────

    /**
     * Stone underfoot and air up to {@code top}, from the caster to past anything a scenario builds.
     *
     * <p>The empty structure is walled in barriers, which are colliders: left in place, the jet would hit one and
     * a long hold would place its source against the barrier instead of against what the scenario built.
     */
    private static void clearTheLane(GameTestHelper helper, int top) {
        for (int x = 0; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                for (int y = 1; y <= top; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
    }

    private static ServerPlayer readyCaster(GameTestHelper helper, String name, float pitch) {
        ServerPlayer caster = WizardTestSupport.placeMockPlayer(helper, name);
        WizardTestSupport.makeWandkind(caster);
        WizardTestSupport.giveBondedWand(caster);
        WizardTestSupport.learnAndSelect(helper, caster, SPELL_ID, PREREQUISITE_ID);
        Vec3 feet = helper.absoluteVec(CASTER);
        // Yaw 0 looks along +Z; pitch is positive looking down.
        caster.snapTo(feet.x, feet.y, feet.z, 0.0f, pitch);
        caster.setYHeadRot(0.0f);
        caster.setNoGravity(true);
        return caster;
    }

    /** The server's own entry for a use-item packet, so vanilla's preconditions stay in the path. */
    private static void beginCast(GameTestHelper helper, ServerPlayer caster) {
        caster.gameMode.useItem(caster, helper.getLevel(), caster.getMainHandItem(), InteractionHand.MAIN_HAND);
    }

    private static void checkStillHolding(GameTestHelper helper, ServerPlayer caster) {
        check(helper, caster.isUsingItem(),
                () -> "the hold ended before " + LONG_HOLD_TICKS + " ticks, so nothing here watched a live jet: "
                        + describe(caster));
    }

    private static CauldronBlockEntity cauldronAt(GameTestHelper helper, BlockPos pos) {
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        if (!(blockEntity instanceof CauldronBlockEntity pot)) {
            helper.fail("no CauldronBlockEntity at the placed pewter cauldron; found "
                    + (blockEntity == null ? "nothing" : blockEntity.getClass().getSimpleName()));
            throw new IllegalStateException("unreachable");
        }
        return pot;
    }

    /** Every fluid cell — or only the sources — in and around the lane, up to {@link #SKY_TOP}, as test-relative positions. */
    private static List<String> fluidCells(GameTestHelper helper, boolean sourcesOnly) {
        List<String> found = new ArrayList<>();
        for (int x = -1; x <= 3; x++) {
            for (int z = -1; z <= 5; z++) {
                for (int y = 0; y <= SKY_TOP; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    FluidState fluid = helper.getLevel().getFluidState(helper.absolutePos(pos));
                    if (!fluid.isEmpty() && (!sourcesOnly || fluid.isSource())) {
                        found.add(pos.toShortString());
                    }
                }
            }
        }
        return found;
    }

    private static String describe(ServerPlayer caster) {
        return "usingItem=" + caster.isUsingItem()
                + " activeSpell=" + spellData(caster).getActiveSpellId()
                + " aim=" + caster.getLookAngle()
                + " eye=" + caster.getEyePosition();
    }
}
