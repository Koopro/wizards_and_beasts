package at.koopro.wizardsandbeasts.creature.wildlife;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModCreatures;
import at.koopro.wizardsandbeasts.spell.proficiency.SpellProficiencyTracker;
import at.koopro.wizardsandbeasts.util.PlayerScopedState;
import at.koopro.wizardsandbeasts.world.story.StoryMarks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Where a Boggart comes from: a chest or a cupboard left standing in the dark. "Boggarts like dark, enclosed spaces —
 * wardrobes, the gap beneath beds, the cupboards under sinks", Lupin says (Prisoner of Azkaban, ch. 7), and the one he
 * teaches with had moved into the staff-room wardrobe the afternoon before.
 *
 * <p>Some of them, on some days: {@link SignatureRules#boggartHides} settles it from the place and the day, so opening
 * the same chest again and again finds nothing new, and a chest that was empty yesterday may not be today. A lit or
 * open-air chest never has one, which is how a player keeps theirs clean. At most one a day comes out at any one
 * wizard. The chest stays shut that once; the creature is in the way.
 *
 * <p>Before this no Boggart ever appeared by itself, and they are the only thing that trains WILLPOWER without another
 * player casting at you.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class BoggartHaunts {

    /** Things with a door or a lid that a Boggart moves into. */
    public static final TagKey<Block> HAUNTS = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "boggart_haunts"));

    /** The day each wizard last had one come out at them. */
    private static final PlayerScopedState<Long> LAST_FOUND = PlayerScopedState.create("boggart_haunts");

    private BoggartHaunts() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getLevel() instanceof ServerLevel level)
                || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // A sneaking click places what is held; it does not open anything.
        boolean opens = !player.isSecondaryUseActive() || event.getItemStack().isEmpty();
        if (!opens || !player.gameMode().isSurvival() || level.getDifficulty() == Difficulty.PEACEFUL
                || !ModuleManager.isEnabled(Module.CREATURES)) {
            return;
        }
        // One that was always here (an abandoned house, world.story) comes out whatever the day, and only once.
        if (StoryMarks.boggartKept(level, event.getPos())) {
            if (comeOut(player, level, event.getPos(), event.getFace() == null ? Direction.UP : event.getFace()) != null) {
                StoryMarks.boggartLeft(level, event.getPos());
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
            return;
        }
        if (!level.getBlockState(event.getPos()).is(HAUNTS) || !suits(level, event.getPos())
                || !SignatureRules.boggartHides(level.getSeed(), event.getPos().asLong(), SpellProficiencyTracker.today(player))) {
            return;
        }
        Direction face = event.getFace() == null ? Direction.UP : event.getFace();
        if (burstOut(player, level, event.getPos(), face) != null) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Dark and roofed over, read just above the lid: the block itself lets no light in. */
    private static boolean suits(ServerLevel level, BlockPos pos) {
        BlockPos lid = pos.above();
        return SignatureRules.boggartSettled(level.getMaxLocalRawBrightness(lid), !level.canSeeSky(lid));
    }

    /**
     * Lets the Boggart in this chest out at {@code player}, unless one has already come at them today or there is no
     * room for it in front of the chest or on top.
     *
     * @return the Boggart, or null when nothing came out
     */
    public static @Nullable GenericBeastEntity burstOut(ServerPlayer player, ServerLevel level, BlockPos pos, Direction face) {
        long today = SpellProficiencyTracker.today(player);
        Long last = LAST_FOUND.get(player);
        if (last != null && last == today) {
            return null;
        }
        return comeOut(player, level, pos, face);
    }

    private static @Nullable GenericBeastEntity comeOut(ServerPlayer player, ServerLevel level, BlockPos pos, Direction face) {
        var type = ModCreatures.ENTITIES.get("boggart");
        GenericBeastEntity boggart = type == null ? null : type.get().create(level, EntitySpawnReason.TRIGGERED);
        if (boggart == null) {
            return null;
        }
        for (BlockPos spot : new BlockPos[] {pos.relative(face), pos.above()}) {
            boggart.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, player.getYRot() + 180.0f, 0.0f);
            if (!level.noCollision(boggart)) {
                continue;
            }
            boggart.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), EntitySpawnReason.TRIGGERED, null);
            if (!level.addFreshEntity(boggart)) {
                return null;
            }
            LAST_FOUND.put(player, SpellProficiencyTracker.today(player));
            level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 1.0f, 0.6f);
            PlayerFeedback.actionBar(player, Component.translatable("creature.wizards_and_beasts.boggart.from_chest"));
            return boggart;
        }
        return null;
    }
}
