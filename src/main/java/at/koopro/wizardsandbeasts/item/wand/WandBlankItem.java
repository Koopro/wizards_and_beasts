package at.koopro.wizardsandbeasts.item.wand;

import org.jspecify.annotations.Nullable;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.registry.WandItemRegistry;
import at.koopro.wizardsandbeasts.wand.WandComponents;
import at.koopro.wizardsandbeasts.wand.WandLoreNames;
import at.koopro.wizardsandbeasts.wand.registry.WandDatapackRegistries;
import at.koopro.wizardsandbeasts.wand.registry.WandWoodDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/**
 * A wand blank, and the log it is shaped against.
 *
 * <p>Since 2026-12-26 (owner's choice) a blank is carved at the wandmaker's bench from a stripped log
 * ({@code BenchMaking.carve}) and always has its wood; nothing hands out a blank without one. The carving in the
 * world described below stays for blanks from before then, which would otherwise be dead stock.
 *
 * <h2>Shaping is a channel, not a click</h2>
 *
 * <p>Choosing the wood is the wandmaking beat of the mod — the one moment a player picks the thing
 * their wand will be — and it used to resolve in a single tick with one soft knock. It now takes
 * {@value #CARVE_TICKS} ticks of held right-click against the log, with the pose layer whittling the
 * blank and a chip of the log flying every stroke.
 *
 * <h2>The target is re-found every tick rather than remembered</h2>
 *
 * <p>{@code useOn} knows the clicked block, but {@code onUseTick} and {@code finishUsingItem} do not,
 * and the obvious fix — stash the {@code BlockPos} somewhere for the duration — buys a second problem
 * for free: state that has to be cleaned up on logout, on death, on dropping the blank mid-carve.
 *
 * <p>Re-picking instead is both simpler and a better mechanic. Looking away from the log cancels the
 * carve. Moving directly between two valid logs keeps progress and uses the wood under the
 * crosshair at completion.
 */
public class WandBlankItem extends Item {

    /** Two and a half seconds of whittling. Long enough to be a decision, short of being a chore. */
    public static final int CARVE_TICKS = 50;

    /**
     * One stroke of the knife. The pose layer runs the arm on this same period, so the sound and the
     * chip land with the arm at the bottom of its travel rather than on some unrelated beat.
     */
    public static final int STROKE_TICKS = 10;

    public WandBlankItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    /** A log this blank could be shaped from, and the wand wood it would yield. */
    private record CarveTarget(BlockPos pos, BlockState state, Identifier wood) {}

    /**
     * The log the player is looking at, or null if there is nothing to carve against.
     *
     * <p>Also the guard for a blank that already has a wood: a shaped blank passes through to
     * whatever else wants the click rather than being re-carved into a second species.
     */
    private static @Nullable CarveTarget targetUnderCrosshair(Level level, Player player, ItemStack stack) {
        if (WandComponents.getWood(stack) != null) {
            return null;
        }
        HitResult hit = player.pick(player.blockInteractionRange(), 0.0f, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        return targetAt(level, block.getBlockPos());
    }

    private static @Nullable CarveTarget targetAt(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Identifier wood = wandWoodFromLogBlock(state, level.registryAccess());
        return wood == null ? null : new CarveTarget(pos, state, wood);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        Player player = context.getPlayer();
        if (player == null || WandComponents.getWood(stack) != null) {
            return InteractionResult.PASS;
        }
        if (targetAt(context.getLevel(), context.getClickedPos()) == null) {
            if (!context.getLevel().isClientSide()) {
                PlayerFeedback.actionBar(player, Component.translatable(
                        "item.wizards_and_beasts.wand_blank.carve.invalid_target"));
            }
            return InteractionResult.PASS;
        }
        // Started on both sides: the client needs the use to begin for the pose and the held-item
        // animation, the server for everything else. CONSUME rather than SUCCESS because SUCCESS
        // swings the arm, and an arm that swings at the start of a carve reads as the carve having
        // already happened.
        player.startUsingItem(context.getHand());
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return CARVE_TICKS;
    }

    /**
     * {@link ItemUseAnimation#NONE}, because the pose belongs to {@code ItemUsePosePass}.
     *
     * <p>None of vanilla's five animations is a whittle — {@code EAT} and {@code DRINK} raise the
     * blank to the mouth, {@code BOW} and {@code BLOCK} hold it still — and the same reasoning the
     * wand already follows applies here: an approximate vanilla animation is worse than none, since
     * it has to be undone by the pose pass before the real pose can be written.
     */
    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingTicks) {
        if (!(entity instanceof Player player)) {
            return;
        }
        CarveTarget target = targetUnderCrosshair(level, player, stack);
        if (target == null) {
            // Looked away, or the log is gone. Stopping the use rather than letting it run out means
            // finishUsingItem never fires, so there is no second place that has to re-check this.
            if (!level.isClientSide()) {
                PlayerFeedback.actionBar(player, Component.translatable(
                        "item.wizards_and_beasts.wand_blank.carve.cancelled"));
            }
            entity.stopUsingItem();
            return;
        }
        int elapsed = CARVE_TICKS - remainingTicks;
        if (elapsed > 0 && elapsed % STROKE_TICKS == 0 && level instanceof ServerLevel server) {
            stroke(server, player, target);
        }
    }

    /**
     * Let go too early: say so. A single click starts the carve and ends it a tick later, and without a word that
     * looked exactly like a blank that takes no wood at all.
     */
    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTicks) {
        if (!level.isClientSide() && entity instanceof Player player) {
            PlayerFeedback.actionBar(player, Component.translatable(
                    "item.wizards_and_beasts.wand_blank.carve.let_go"));
        }
        return false;
    }

    /** One pass of the knife: a knock off the log and a chip of its own wood. */
    private static void stroke(ServerLevel level, Player player, CarveTarget target) {
        level.playSound(null, target.pos(), SoundEvents.BAMBOO_WOOD_HIT, SoundSource.PLAYERS,
                0.4f, 1.25f);
        Vec3 centre = Vec3.atCenterOf(target.pos());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, target.state()),
                centre.x, centre.y, centre.z, 6, 0.25, 0.25, 0.25, 0.0);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (level.isClientSide() || !(entity instanceof Player player)) {
            return stack;
        }
        CarveTarget target = targetUnderCrosshair(level, player, stack);
        if (target == null) {
            return stack;
        }
        stack.set(WandComponents.WAND_WOOD.get(), target.wood());
        player.setItemInHand(player.getUsedItemHand(), stack);
        level.playSound(null, target.pos(), SoundEvents.BAMBOO_WOOD_HIT, SoundSource.PLAYERS,
                0.5f, 1.35f);
        PlayerFeedback.actionBar(player, Component.translatable("item.wizards_and_beasts.wand_blank.carve.done",
                WandLoreNames.wood(level.registryAccess(), target.wood())));
        return stack;
    }

    /** A blank already carved from this wood. */
    public static ItemStack of(Identifier wood) {
        ItemStack blank = new ItemStack(WandItemRegistry.WAND_BLANK.get());
        blank.set(WandComponents.WAND_WOOD.get(), wood);
        return blank;
    }

    /** Whether this log has no bark left for an axe to take, so the bench can carve it. */
    public static boolean isStripped(ItemStack log) {
        return log.getItem() instanceof BlockItem block
                && AxeItem.getAxeStrippingState(block.getBlock().defaultBlockState()) == null;
    }

    /** The wand wood a log item would shape a blank into, or null for anything else (refinement uses it too). */
    public static @Nullable Identifier wandWoodOf(ItemStack stack, RegistryAccess registries) {
        return stack.getItem() instanceof BlockItem block
                ? wandWoodFromLogBlock(block.getBlock().defaultBlockState(), registries) : null;
    }

    /**
     * Maps a log block to a wand wood datapack id (see
     * {@code data/wizards_and_beasts/wizards_and_beasts/wand_woods}). Mod woods declare a block tag
     * in their definition; its entries decide which blocks can be shaped into that wood.
     *
     * <p>The vanilla families below stay as they are: they are the fallback that lets a player shape a
     * blank before finding a wandwood tree. Note their donor choices no longer line up with what the
     * regenerated textures made each species look like (vanilla dark oak yields yew, while the log
     * that now <em>looks</em> like dark oak is blackthorn) — deliberately left alone here, since
     * retuning them changes what existing worlds produce.
     */
    public static @Nullable Identifier wandWoodFromLogBlock(BlockState state, RegistryAccess registries) {
        Registry<WandWoodDefinition> woods = registries.lookupOrThrow(WandDatapackRegistries.WAND_WOOD_REGISTRY);
        Identifier chosen = null;
        for (var entry : woods.entrySet()) {
            var tag = entry.getValue().carvingBlockTag();
            if (tag.isPresent() && state.is(tag.get())) {
                Identifier candidate = entry.getKey().identifier();
                if (chosen == null || candidate.compareTo(chosen) < 0) chosen = candidate;
            }
        }
        if (chosen != null) return chosen;
        if (state.is(BlockTags.OAK_LOGS)) {
            return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "rowan");
        }
        if (state.is(BlockTags.PALE_OAK_LOGS)) {
            return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "rowan");
        }
        if (state.is(BlockTags.SPRUCE_LOGS)) {
            return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "holly");
        }
        if (state.is(BlockTags.BIRCH_LOGS)) {
            return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "hawthorn");
        }
        if (state.is(BlockTags.JUNGLE_LOGS)) {
            return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "walnut");
        }
        if (state.is(BlockTags.ACACIA_LOGS)) {
            return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "ash");
        }
        if (state.is(BlockTags.DARK_OAK_LOGS)) {
            return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "yew");
        }
        if (state.is(BlockTags.MANGROVE_LOGS)) {
            return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "willow");
        }
        if (state.is(BlockTags.CHERRY_LOGS)) {
            return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "blackthorn");
        }
        if (state.is(BlockTags.CRIMSON_STEMS)) {
            return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "elder");
        }
        if (state.is(BlockTags.WARPED_STEMS)) {
            return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "vine");
        }
        if (state.is(BlockTags.BAMBOO_BLOCKS)) {
            return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "vine");
        }
        return null;
    }

    /**
     * <p><b>The argument must be a {@code Component} or a primitive, not the raw id.</b> {@code TranslatableContents}
     * accepts only a {@code Component}, {@code Number}, {@code Boolean} or {@code String} as an argument,
     * and in a development runtime its constructor <em>throws</em> on anything else rather than falling
     * back to {@code toString()} the way a packaged build does. Passing the raw {@link Identifier} here
     * meant that the moment a blank was shaped, hovering it — in the inventory, or in JEI's wandmaking
     * entry, which builds a shaped blank of its own — threw out of the tooltip build and took the client
     * with it. The blank looked like it could not accept a wood type at all.
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag flag) {
        Identifier wood = WandComponents.getWood(stack);
        if (wood == null) {
            tooltipAdder.accept(Component.translatable("item.wizards_and_beasts.wand_blank.tooltip.no_wood"));
        } else {
            tooltipAdder.accept(Component.translatable("item.wizards_and_beasts.wand_blank.tooltip.wood",
                    WandLoreNames.wood(context.registries(), wood)));
        }
    }
}
