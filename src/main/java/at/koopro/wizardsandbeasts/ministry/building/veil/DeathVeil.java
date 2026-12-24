package at.koopro.wizardsandbeasts.ministry.building.veil;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * What passing through the veil does.
 *
 * <p>CANON (OotP ch. 35 and 36): whoever falls through is dead, at once and for good; nothing comes out on the other
 * side of the arch, no body is left, and nobody can be reached in there. So there is no world behind it to visit.
 * INTERPRETATION, for play: what a player carried stays behind on the side they came from. Whatever else goes through
 * (a creature, a thrown thing, an arrow) is gone.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class DeathVeil {

    public static final ResourceKey<DamageType> BEYOND = ResourceKey.create(Registries.DAMAGE_TYPE,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "beyond_the_veil"));

    /** How far before the cloth a player's things come to lie: on the dais, out of the veil's reach. */
    private static final double BEFORE = 1.6;

    private DeathVeil() {}

    static void pass(ServerLevel level, BlockPos pos, BlockState state, Entity entity) {
        if (entity.isRemoved() || entity.isSpectator() || entity instanceof SettlementNpcEntity) {
            return;
        }
        // Whoever rides goes; their mount or broom stays on this side with the rest of their things.
        ServerPlayer player = entity instanceof ServerPlayer self ? self : entity.getPassengers().stream()
                .filter(ServerPlayer.class::isInstance).map(ServerPlayer.class::cast).findFirst().orElse(null);
        if (player != null) {
            if (!player.isDeadOrDying() && !player.isSpectator() && !player.getAbilities().invulnerable) {
                take(level, pos, state, player);
            }
            return;
        }
        if (entity instanceof LivingEntity creature) {
            if (creature.isDeadOrDying()) {
                creature.discard();
                return;
            }
            flutter(level, pos, state, entity);
            creature.hurtServer(level, source(level), Float.MAX_VALUE);
            creature.discard();
            return;
        }
        flutter(level, pos, state, entity);
        entity.ejectPassengers();
        entity.discard();
    }

    private static void take(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
        Entity mount = player.getVehicle();
        Vec3 was = player.position();
        Vec3 back = before(pos, state, mount == null ? player : mount);
        if (mount != null) {
            player.stopRiding();
            mount.setDeltaMovement(Vec3.ZERO);
            mount.teleportTo(back.x, mount.getY(), back.z);
        }
        // Dying where they came from is what leaves their things there.
        player.setPos(back.x, was.y, back.z);
        player.hurtServer(level, source(level), Float.MAX_VALUE);
        if (player.isDeadOrDying()) {
            player.setInvisible(true);
            flutter(level, pos, state, was.subtract(back));
        } else {
            player.setPos(was);
        }
    }

    private static DamageSource source(ServerLevel level) {
        return level.damageSources().source(BEYOND);
    }

    /** The spot before the cloth on the side somebody comes from. */
    private static Vec3 before(BlockPos pos, BlockState state, Entity entity) {
        Direction.Axis through = through(state);
        double cloth = pos.get(through) + 0.5;
        double from = entity.oldPosition().get(through) - cloth;
        if (Math.abs(from) < 1.0E-4) {
            from = entity.position().get(through) - cloth;
        }
        double there = cloth + (from < 0 ? -BEFORE : BEFORE);
        return entity.position().with(through, there);
    }

    private static Direction.Axis through(BlockState state) {
        return state.getValue(DeathVeilBlock.AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
    }

    private static void flutter(ServerLevel level, BlockPos pos, BlockState state, Entity entity) {
        flutter(level, pos, state, entity.position().subtract(before(pos, state, entity)));
    }

    /** Lets everybody near see the cloth blow after whoever went. */
    private static void flutter(ServerLevel level, BlockPos pos, BlockState state, Vec3 way) {
        BlockPos main = main(level, pos, state);
        if (main != null) {
            level.blockEvent(main, state.getBlock(), DeathVeilBlockEntity.PASSED, way.get(through(state)) >= 0 ? 1 : 0);
            level.playSound(null, main.above(2), ModSounds.DEATH_VEIL_FLUTTER.get(), SoundSource.BLOCKS, 1f, 0.7f);
        }
    }

    /** The block that draws the cloth this block belongs to. */
    static @Nullable BlockPos main(ServerLevel level, BlockPos pos, BlockState state) {
        Direction along = state.getValue(DeathVeilBlock.AXIS) == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
        for (int down = 0; down <= 8; down++) {
            for (int side = -2; side <= 2; side++) {
                BlockPos there = pos.below(down).relative(along, side);
                BlockState other = level.getBlockState(there);
                if (other.is(state.getBlock()) && other.getValue(DeathVeilBlock.MAIN)) {
                    return there;
                }
            }
        }
        return null;
    }

    /** A creature leaves nothing; a player's things lie still where they fell. Last, after everybody who adds drops. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDrops(LivingDropsEvent event) {
        if (!event.getSource().is(BEYOND)) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            event.setCanceled(true);
            return;
        }
        for (ItemEntity thing : event.getDrops()) {
            thing.setPos(player.getX(), player.getY() + 0.3, player.getZ());
            thing.setDeltaMovement(Vec3.ZERO);
            thing.setExtendedLifetime();
        }
    }
}
