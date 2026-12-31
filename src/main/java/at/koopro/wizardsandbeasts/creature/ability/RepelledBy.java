package at.koopro.wizardsandbeasts.creature.ability;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.creature.profile.CreatureActivity;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.wolf.WolfVariant;
import net.minecraft.world.entity.animal.wolf.WolfVariants;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * What a creature will not face: it breaks off whatever it is doing, attacking you included, and backs away. The Yeti
 * fears fire; a Nogtail runs from a pure white dog, which here is a snowy wolf (both Fantastic Beasts).
 *
 * @param fire     fire in somebody's hand ({@link #CARRIED_FIRE}) or burning on the ground
 * @param whiteDog a snowy wolf, tame or wild
 * @param radius   from how far
 */
public record RepelledBy(boolean fire, boolean whiteDog, double radius) implements CreatureAbility {

    public static final TagKey<Item> CARRIED_FIRE = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "carried_fire"));

    public static final MapCodec<RepelledBy> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("fire", false).forGetter(RepelledBy::fire),
            Codec.BOOL.optionalFieldOf("white_dog", false).forGetter(RepelledBy::whiteDog),
            Codec.DOUBLE.optionalFieldOf("radius", 8.0).forGetter(RepelledBy::radius)
    ).apply(instance, RepelledBy::new));

    @Override
    public CreatureAbility.Type type() {
        return CreatureAbility.Type.REPELLED_BY;
    }

    @Override
    public void registerGoals(@NonNull GenericBeastEntity entity, @NonNull GoalSelector goalSelector) {
        goalSelector.addGoal(1, new BackAwayGoal(entity, this));
    }

    /** Where what it fears is, or {@code null}: people first, then dogs, then fires on the ground. */
    public @Nullable Vec3 feared(@NonNull GenericBeastEntity entity) {
        if (fire) {
            for (Player player : AbilitySupport.nearbyPlayers(entity, radius)) {
                if (player.getMainHandItem().is(CARRIED_FIRE) || player.getOffhandItem().is(CARRIED_FIRE)) {
                    return player.position();
                }
            }
        }
        if (whiteDog) {
            List<Wolf> dogs = entity.level().getEntitiesOfClass(Wolf.class, entity.getBoundingBox().inflate(radius),
                    wolf -> wolf.isAlive() && isWhite(wolf));
            if (!dogs.isEmpty()) {
                return dogs.getFirst().position();
            }
        }
        return fire ? burningNear(entity) : null;
    }

    private static boolean isWhite(Wolf wolf) {
        Holder<WolfVariant> coat = wolf.get(DataComponents.WOLF_VARIANT);
        return coat != null && coat.is(WolfVariants.SNOWY);
    }

    /** A fire or a lit campfire a few steps off. */
    private static @Nullable Vec3 burningNear(GenericBeastEntity entity) {
        BlockPos feet = entity.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-FIRE_REACH, 0, -FIRE_REACH),
                feet.offset(FIRE_REACH, 1, FIRE_REACH))) {
            BlockState state = entity.level().getBlockState(pos);
            if (state.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(state)) {
                return Vec3.atBottomCenterOf(pos);
            }
        }
        return null;
    }

    private static final int FIRE_REACH = 4;

    static final class BackAwayGoal extends Goal {
        private static final int LOOK_INTERVAL = 10;

        private final GenericBeastEntity mob;
        private final RepelledBy fears;
        private @Nullable Vec3 from;
        private int nextLook;

        BackAwayGoal(GenericBeastEntity mob, RepelledBy fears) {
            this.mob = mob;
            this.fears = fears;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!ModuleManager.isEnabled(Module.CREATURES) || mob.tickCount < nextLook) {
                return false;
            }
            nextLook = mob.tickCount + LOOK_INTERVAL;
            from = fears.feared(mob);
            return from != null;
        }

        @Override
        public boolean canContinueToUse() {
            if (mob.tickCount >= nextLook) {
                nextLook = mob.tickCount + LOOK_INTERVAL;
                from = fears.feared(mob);
            }
            return from != null || !mob.getNavigation().isDone();
        }

        @Override
        public void start() {
            mob.setActivity(CreatureActivity.FLEE);
            mob.getNavigation().stop();
        }

        @Override
        public void tick() {
            mob.setTarget(null);
            if (from != null && mob.getNavigation().isDone()) {
                Vec3 away = DefaultRandomPos.getPosAway(mob, 12, 6, from);
                if (away != null) {
                    mob.getNavigation().moveTo(away.x, away.y, away.z, 1.35);
                }
            }
        }

        @Override
        public void stop() {
            from = null;
            mob.getNavigation().stop();
            mob.setActivity(CreatureActivity.IDLE);
        }
    }
}
