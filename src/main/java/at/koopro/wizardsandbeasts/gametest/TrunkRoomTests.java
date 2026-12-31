package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.registry.ModDimensions;
import at.koopro.wizardsandbeasts.trunk.ExtensionCharmService;
import at.koopro.wizardsandbeasts.trunk.PocketArchetype;
import at.koopro.wizardsandbeasts.trunk.TrunkRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** The rooms inside a trunk, looked at as rooms. */
public final class TrunkRoomTests {

    private TrunkRoomTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("trunk_room_lamps_hang_from_something",
                "trunk: in the camp, the safehouse and Newt's sanctuary there are lamps, none of them hangs from the air and no ladder leans on it",
                TrunkRoomTests::lampsHangFromSomething);
    }

    private static void lampsHangFromSomething(GameTestHelper helper) {
        Runnable release = WizardTestSupport.leaseModule(Module.POCKET_DIMENSIONS);
        try {
            ServerLevel here = helper.getLevel();
            GameTestDimensions.open(here.getServer(), ModDimensions.EXTENSION_REALM);
            ServerLevel realm = here.getServer().getLevel(ModDimensions.EXTENSION_REALM);
            int column = 0;
            for (PocketArchetype room : new PocketArchetype[]{
                    PocketArchetype.FIELD_CAMP, PocketArchetype.SAFEHOUSE, PocketArchetype.SCAMANDER_SANCTUARY}) {
                BlockPos middle = new BlockPos(60_000 + 512 * column++, 64, 60_000);
                int radius = room == PocketArchetype.SCAMANDER_SANCTUARY ? 24 : 10;
                Entity visitor = helper.spawn(EntityType.ARMOR_STAND, 1, 2, 1);
                Entity inside = ExtensionCharmService.teleportCreatureIntoPocket(here, visitor,
                        TrunkRecord.create(UUID.randomUUID(), room, "", middle, radius));
                if (inside != null) {
                    inside.discard();
                }
                int lamps = 0;
                for (BlockPos at : BlockPos.betweenClosed(middle.offset(-radius, 0, -radius), middle.offset(radius, 9, radius))) {
                    BlockState state = realm.getBlockState(at);
                    if (state.getBlock() instanceof LadderBlock) {
                        check(helper, state.canSurvive(realm, at), () -> room + ": a ladder leans on nothing at " + at.subtract(middle));
                    }
                    if (state.getBlock() instanceof LanternBlock) {
                        lamps++;
                        check(helper, state.canSurvive(realm, at), () -> room + ": a lamp hangs from nothing at " + at.subtract(middle));
                    }
                }
                check(helper, lamps > 0, () -> room + " has no lamps");
            }
        } finally {
            release.run();
        }
        helper.succeed();
    }
}
