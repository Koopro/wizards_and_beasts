package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * The harness's promise that an {@code addAlone} scenario is alone in space, not only in time ({@link ScenarioIsolation}).
 *
 * <p>Two scenarios, each in a batch of its own, do the same thing: first make sure the unicorn the other one left
 * behind is gone and nothing it does not own is within 32 blocks (a creature's senses) of where it was left, then leave
 * a unicorn of its own behind, alive and with its AI on, the way a failed {@code check} used to. Batch order is not
 * fixed, so whichever runs second is the one that checks a real leftover; the first checks a quiet world.
 */
final class HarnessIsolationTests {

    /** A creature's senses reach this far ({@code EcologySensing}). */
    private static final int SENSES = 32;

    private static @Nullable UUID leftover;
    private static @Nullable BlockPos leftAt;
    private static @Nullable String leftBy;

    private HarnessIsolationTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("harness_alone_scenario_meets_no_leftover_a",
                "harness: an alone scenario finds nothing an earlier scenario left, then leaves a unicorn with its AI on",
                helper -> leaveAndCheck(helper, "a"));
        tests.addAlone("harness_alone_scenario_meets_no_leftover_b",
                "harness: an alone scenario finds nothing an earlier scenario left, then leaves a unicorn with its AI on",
                helper -> leaveAndCheck(helper, "b"));
    }

    private static void leaveAndCheck(GameTestHelper helper, String name) {
        ServerLevel level = helper.getLevel();
        if (leftover != null && leftAt != null) {
            UUID id = leftover;
            BlockPos at = leftAt;
            // Bring the leftover's chunks back, as a scenario building there would: a leftover saved with an
            // unforced chunk is read back from disk now.
            WizardTestSupport.forceChunksAt(level, at.offset(-SENSES, 0, -SENSES), at.offset(SENSES, 0, SENSES));
            Entity left = level.getEntity(id);
            WizardTestSupport.check(helper, left == null || left.isRemoved(),
                    () -> "the unicorn scenario " + leftBy + " left with its AI on is still here at "
                            + left.blockPosition().toShortString());
            List<Entity> foreign = ScenarioIsolation.foreignTo(level, new AABB(at).inflate(SENSES));
            WizardTestSupport.check(helper, foreign.isEmpty(),
                    () -> foreign.size() + " entities this scenario did not spawn are within " + SENSES
                            + " blocks of where " + leftBy + " left its unicorn: " + foreign);
        }
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        List<Entity> near = ScenarioIsolation.foreignTo(level, new AABB(origin).inflate(SENSES));
        WizardTestSupport.check(helper, near.isEmpty(),
                () -> near.size() + " entities this scenario did not spawn are within " + SENSES + " blocks: " + near);

        Mob unicorn = (Mob) helper.spawn(BuiltInRegistries.ENTITY_TYPE.getValue(
                Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "unicorn")), new BlockPos(4, 2, 4)); // outside the bounds vanilla clears on success
        unicorn.setNoAi(false);
        leftover = unicorn.getUUID();
        leftAt = unicorn.blockPosition();
        leftBy = name;
        helper.succeed();
    }
}
