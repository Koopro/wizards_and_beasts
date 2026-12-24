package at.koopro.wizardsandbeasts.item.pet;

import at.koopro.wizardsandbeasts.creature.bond.BondProfile;
import at.koopro.wizardsandbeasts.creature.bond.BondableBeast;
import at.koopro.wizardsandbeasts.creature.companion.Companions;
import at.koopro.wizardsandbeasts.creature.variant.VariantHolder;
import at.koopro.wizardsandbeasts.diagon.DiagonAlley;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * An owl in its cage or a cat in its basket, as Eeylops and the Magical Menagerie sell them ({@link PetChoice}). Used
 * on the ground it lets the animal out, already belonging to whoever carried it home: a creature with a bond profile
 * starts at the bond from which it follows, a vanilla cat is tamed, and a toad simply never despawns.
 *
 * <p>Not in Diagon Alley: the alley is a pocket nobody lives in, and an animal let out there would be left behind.
 */
@NullMarked
public class PetCarrierItem extends Item {

    public PetCarrierItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        PetChoice pet = stack.get(ModDataComponents.PET.get());
        return pet == null ? super.getName(stack) : Component.translatable(getDescriptionId() + ".holding", pet.name());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        if (stack.has(ModDataComponents.PET.get())) {
            tooltipAdder.accept(Component.translatable("item.wizards_and_beasts.pet_carrier.use")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        PetChoice pet = context.getItemInHand().get(ModDataComponents.PET.get());
        if (pet == null) {
            return InteractionResult.PASS;
        }
        if (!(context.getLevel() instanceof ServerLevel level) || !(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        if (!ModuleManager.isEnabled(Module.CREATURES)) {
            return refuse(player, "closed");
        }
        if (level.dimension() == DiagonAlley.LEVEL
                || level.dimension() == at.koopro.wizardsandbeasts.ministry.building.MinistryBuilding.LEVEL) {
            return refuse(player, "not_here");
        }
        BlockPos at = context.getClickedPos().relative(context.getClickedFace());
        Mob mob = release(level, player, pet, at);
        if (mob == null) {
            return refuse(player, "no_room");
        }
        context.getItemInHand().consume(1, player);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static InteractionResult refuse(ServerPlayer player, String why) {
        player.displayClientMessage(Component.translatable("item.wizards_and_beasts.pet_carrier." + why), true);
        return InteractionResult.FAIL;
    }

    /** The animal, let out at {@code at} and {@code owner}'s; null when it does not fit there. */
    public static @Nullable Mob release(ServerLevel level, ServerPlayer owner, PetChoice pet, BlockPos at) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(pet.entity()).orElse(null);
        if (type == null || !(type.create(level, EntitySpawnReason.MOB_SUMMONED) instanceof Mob mob)) {
            return null;
        }
        mob.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, owner.getYRot() + 180.0f, 0.0f);
        if (!level.noCollision(mob)) {
            return null;
        }
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.MOB_SUMMONED, null);
        if (mob instanceof VariantHolder holder) {
            pet.coat().ifPresent(holder::applyVariant);
        }
        mob.setPersistenceRequired();
        if (!level.addFreshEntity(mob)) {
            return null;
        }
        if (mob instanceof TamableAnimal animal) {
            animal.tame(owner);
        } else if (mob instanceof BondableBeast beast) {
            BondProfile profile = beast.bondProfile();
            if (profile != null) {
                beast.bondState().setOwner(owner.getUUID());
                beast.setSyncedBondLevel(beast.bondState().setLevel(profile.followThreshold(), profile.maxBond()));
                Companions.onClaimed(beast, owner);
                Companions.afterChange(beast);
            }
        }
        return mob;
    }
}
