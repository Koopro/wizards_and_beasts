package at.koopro.wizardsandbeasts.snatcher.camp;

import at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity;
import at.koopro.wizardsandbeasts.entity.wizard.WizardNpcType;
import at.koopro.wizardsandbeasts.snatcher.camp.blueprint.CampBlueprint;
import at.koopro.wizardsandbeasts.standing.deed.DeedService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/** The caught beasts in a camp's pens, and letting them out. */
@NullMarked
final class CampPens {

    /** Saved with the beast; whoever still has it is somebody's goods. */
    static final String PENNED = "wizards_and_beasts.penned";
    private static final double WITNESS = 24.0;
    /** How far a freed beast makes for the trees, and how fast. */
    private static final int RUN = 14;
    private static final double RUN_SPEED = 1.5;

    private CampPens() {}

    static void lockUp(Mob beast) {
        beast.setPersistenceRequired();
        beast.addTag(PENNED);
    }

    /**
     * A player opens the gate of a pen, or breaks it.
     *
     * @return whether a beast was let out by it
     */
    static boolean open(ServerPlayer player, BlockPos pos, boolean broken) {
        ServerLevel level = player.level();
        if (!(level.getBlockState(pos).getBlock() instanceof FenceGateBlock)) {
            return false;
        }
        SnatcherCamp camp = SnatcherCamp.around(level, pos);
        if (camp == null) {
            return false;
        }
        for (CampBlueprint.Pen pen : camp.plan().pens()) {
            BlockPos gate = camp.at(pen.gate());
            if (!pos.equals(gate) && !pos.equals(gate.above())) {
                continue;
            }
            List<Mob> caught = level.getEntitiesOfClass(Mob.class, new AABB(camp.at(pen.beast())).inflate(1.0),
                    beast -> beast.isAlive() && beast.getTags().contains(PENNED));
            if (caught.isEmpty()) {
                return false;
            }
            for (BlockPos half : List.of(gate, gate.above())) {
                BlockState state = level.getBlockState(half);
                if (state.getBlock() instanceof FenceGateBlock leaf && !(broken && half.equals(pos))) {
                    level.setBlock(half, state.setValue(FenceGateBlock.OPEN, true), Block.UPDATE_ALL);
                    level.playSound(null, half, leaf.openSound, SoundSource.BLOCKS, 1.0f, 1.0f);
                }
            }
            caught.forEach(beast -> free(player, beast, pen));
            witnesses(player, camp);
            return true;
        }
        return false;
    }

    private static void free(ServerPlayer player, Mob beast, CampBlueprint.Pen pen) {
        beast.removeTag(PENNED);
        int dx = Integer.signum(pen.gate().x() - pen.beast().x());
        int dz = Integer.signum(pen.gate().z() - pen.beast().z());
        FreedBeasts.run(beast, beast.blockPosition().offset(dx * RUN, 0, dz * RUN), RUN_SPEED);
        DeedService.onBeastFreed(player, BuiltInRegistries.ENTITY_TYPE.getKey(beast.getType()));
    }

    /** It is the poachers' living: one who sees it does not wait for anybody to come nearer. */
    private static void witnesses(ServerPlayer player, SnatcherCamp camp) {
        for (DuellingWizardEntity one : SnatcherCaptives.gang(player.level(), camp.origin(), player.position(), WITNESS)) {
            if (one.side() == WizardNpcType.Side.POACHER && !one.incapacitated() && one.hasLineOfSight(player)
                    && one.canAttack(player)) {
                one.setTarget(player);
            }
        }
    }
}
