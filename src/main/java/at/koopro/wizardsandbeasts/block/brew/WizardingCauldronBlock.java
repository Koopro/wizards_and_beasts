package at.koopro.wizardsandbeasts.block.brew;

import at.koopro.wizardsandbeasts.brew.Brew;
import at.koopro.wizardsandbeasts.brew.Brews;
import at.koopro.wizardsandbeasts.brew.CauldronVisual;
import at.koopro.wizardsandbeasts.brew.knowledge.BrewKnowledge;
import at.koopro.wizardsandbeasts.brew.page.BrewStepText;
import at.koopro.wizardsandbeasts.brew.process.BrewStep;
import at.koopro.wizardsandbeasts.brew.process.HeatLevel;
import at.koopro.wizardsandbeasts.brew.process.CauldronMetal;
import at.koopro.wizardsandbeasts.brew.process.Cue;
import at.koopro.wizardsandbeasts.brew.process.PotReading;
import at.koopro.wizardsandbeasts.brew.process.PotState;
import at.koopro.wizardsandbeasts.brew.process.StirDirection;
import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.item.brew.BrewItem;
import at.koopro.wizardsandbeasts.registry.BrewIngredientRegistry;
import at.koopro.wizardsandbeasts.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A brewing cauldron (brewing remake P3). One block class for every pot; what it is made of is a constructor
 * argument and changes how it brews ({@link CauldronMetal}).
 *
 * <h2>What a hand does</h2>
 * <table border="1">
 *   <tr><th>In hand</th><th>Does</th></tr>
 *   <tr><td>water bucket</td><td>fill an empty pot (Aguamenti does too)</td></tr>
 *   <tr><td>ladle</td><td>stir clockwise; sneaking, anticlockwise</td></tr>
 *   <tr><td>glass bottle or crystal phial</td><td>bottle a finished brew; sneaking, bottle it now whatever
 *       state it is in; on a ruined pot, bottle the sludge</td></tr>
 *   <tr><td>empty bucket</td><td>take the water back out of a pot with nothing else in it</td></tr>
 *   <tr><td>a potions textbook or recipe page</td><td>open the brewing page beside the pot</td></tr>
 *   <tr><td>anything that stacks</td><td>it goes in (one at a time)</td></tr>
 *   <tr><td>empty hand</td><td>read the pot; on a ruined one, pour it away; sneaking at an empty collapsible pot,
 *       fold it up into the hand</td></tr>
 * </table>
 * Tools, weapons, wands and potions do not go in: nothing that does not stack is an ingredient.
 *
 * <p>Raw Occamy eggshell is the exception handled by its own item: it refines a silver brew rather than going in.
 */
public class WizardingCauldronBlock extends BaseEntityBlock {

    /** Minimum ticks between two interactions with one pot: a held right-click must not empty a stack into it. */
    private static final int INTERACT_GAP_TICKS = 4;
    /** The ruined brew a bottle of sludge holds. Read by exam sittings, which refuse it as a practical. */
    public static final String RUINED_BREW_ID = CauldronBlockEntity.RUINED_BREW_ID;
    private static final String KEY = "brew.wizards_and_beasts.cauldron.";

    private final CauldronMetal metal;
    private final int idleTint;

    public WizardingCauldronBlock(BlockBehaviour.Properties properties, CauldronMetal metal, int idleTint) {
        super(properties);
        this.metal = metal;
        this.idleTint = idleTint;
        registerDefaultState(getStateDefinition().any().setValue(CauldronVisual.PROPERTY, CauldronVisual.EMPTY));
    }

    @Override
    protected void createBlockStateDefinition(
            net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CauldronVisual.PROPERTY);
    }

    public CauldronMetal metal() {
        return metal;
    }

    public int idleTint() {
        return idleTint;
    }

    /** Whether {@code block} is one of the mod's brewing cauldrons. */
    public static boolean isCauldron(Block block) {
        return block instanceof WizardingCauldronBlock;
    }

    public static final MapCodec<WizardingCauldronBlock> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    propertiesCodec(),
                    CauldronMetal.CODEC.fieldOf("metal").forGetter(WizardingCauldronBlock::metal),
                    com.mojang.serialization.Codec.INT.fieldOf("idle_tint").forGetter(b -> b.idleTint)
            ).apply(instance, WizardingCauldronBlock::new));

    @Override
    protected @NonNull MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NonNull BlockPos pos, @NonNull BlockState state) {
        return new CauldronBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            @NonNull Level level, @NonNull BlockState state, @NonNull BlockEntityType<T> type) {
        // Client: the pot's look every tick, as a campfire smokes. animateTick reaches a block about one tick in fifty,
        // far too seldom for a vapour that is the recipe's cue.
        if (level.isClientSide()) return createTickerHelper(type, ModBlockEntities.CAULDRON.get(), WizardingCauldronBlock::clientTick);
        return createTickerHelper(type, ModBlockEntities.CAULDRON.get(), CauldronBlockEntity::serverTick);
    }

    /** Drawn by its GeckoLib rig; the JSON model is the item's and the break particles'. */
    @Override
    protected @NonNull RenderShape getRenderShape(@NonNull BlockState state) {
        return RenderShape.INVISIBLE;
    }

    // -- interaction -----------------------------------------------------------------------------

    @Override
    protected @NonNull InteractionResult useItemOn(@NonNull ItemStack stack, @NonNull BlockState state,
                                                   @NonNull Level level, @NonNull BlockPos pos,
                                                   @NonNull Player player, @NonNull InteractionHand hand,
                                                   @NonNull BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof CauldronBlockEntity pot) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        // Empty hand falls through to useWithoutItem BEFORE the anti-spam guard: vanilla calls both on one tick,
        // and a guard consulted twice refused its own second call (the old station's silent-start bug).
        if (stack.isEmpty()) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (!pot.acceptInteraction(level.getGameTime(), INTERACT_GAP_TICKS)) return InteractionResult.SUCCESS;

        if (stack.is(Items.WATER_BUCKET)) return fill(level, pos, pot, sp, stack);
        if (stack.is(Items.BUCKET)) return bucketOut(level, pos, pot, sp, stack);
        if (stack.is(Items.GLASS_BOTTLE) || stack.is(BrewIngredientRegistry.CRYSTAL_PHIAL.get())) {
            return bottle(level, pos, pot, sp, stack);
        }
        if (stack.is(BrewIngredientRegistry.LADLE.get())) {
            return stir(level, pos, pot, sp, sp.isShiftKeyDown() ? StirDirection.ANTICLOCKWISE : StirDirection.CLOCKWISE);
        }
        // Raw Occamy eggshell on a silver brew refines the batch (SilverRefining); otherwise (Felix wants it crushed)
        // it is an ingredient like any other.
        if (stack.getItem() instanceof at.koopro.wizardsandbeasts.item.consumable.OccamyEggshellItem
                && at.koopro.wizardsandbeasts.brew.prep.PrepStacks.form(stack) == at.koopro.wizardsandbeasts.brew.process.PrepForm.RAW
                && at.koopro.wizardsandbeasts.brew.SilverRefining.variantOf(pot.brewing() == null ? null
                : Brews.byId(pot.brewing())) != null) {
            at.koopro.wizardsandbeasts.brew.SilverRefining.Result refined = at.koopro.wizardsandbeasts.brew.SilverRefining.refine(level, pos);
            PlayerFeedback.actionBar(sp, refined.message().copy()
                    .withStyle(refined.refined() ? ChatFormatting.AQUA : ChatFormatting.GRAY));
            if (refined.refined() && !sp.getAbilities().instabuild) stack.shrink(1);
            return InteractionResult.SUCCESS;
        }
        // A potions textbook (or the Prince's copy, or a recipe page) opens the brewing page beside the pot.
        if (at.koopro.wizardsandbeasts.brew.page.BrewPage.isBook(stack)) {
            at.koopro.wizardsandbeasts.brew.page.BrewPage.open(sp, pos, hand);
            return InteractionResult.SUCCESS;
        }
        if (!isIngredient(stack)) {
            say(sp, "wont_go_in");
            return InteractionResult.SUCCESS;
        }
        return add(level, pos, pot, sp, stack);
    }

    /** Whether {@code stack} can go into a pot: it stacks, and it is not a potion or a tool. */
    public static boolean isIngredient(ItemStack stack) {
        return !stack.isEmpty() && stack.getMaxStackSize() > 1 && !stack.isDamageableItem()
                && !(stack.getItem() instanceof BrewItem);
    }

    @Override
    protected @NonNull InteractionResult useWithoutItem(@NonNull BlockState state, @NonNull Level level,
                                                        @NonNull BlockPos pos, @NonNull Player player,
                                                        @NonNull BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof CauldronBlockEntity pot) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        if (!pot.acceptInteraction(level.getGameTime(), INTERACT_GAP_TICKS)) return InteractionResult.SUCCESS;
        if (metal == CauldronMetal.COLLAPSIBLE && sp.isShiftKeyDown()) return fold(level, pos, pot, sp);
        if (pot.isSpoiled()) {
            pot.empty();
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6f, 0.8f);
            say(sp, "poured_away");
            return InteractionResult.SUCCESS;
        }
        PlayerFeedback.actionBar(sp, status(pot));
        return InteractionResult.SUCCESS;
    }

    /** A collapsible pot (PS5 sign) folds flat into the hand, but only empty: nothing spills into a pocket. */
    private InteractionResult fold(Level level, BlockPos pos, CauldronBlockEntity pot, ServerPlayer player) {
        if (pot.isFilled()) {
            say(player, "fold_not_empty");
            return InteractionResult.SUCCESS;
        }
        level.removeBlock(pos, false);
        level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 1.2f);
        give(level, pos, player, new ItemStack(this));
        say(player, "folded");
        return InteractionResult.SUCCESS;
    }

    private InteractionResult fill(Level level, BlockPos pos, CauldronBlockEntity pot, ServerPlayer player,
                                   ItemStack bucket) {
        if (pot.isFilled()) {
            say(player, "already_filled");
            return InteractionResult.SUCCESS;
        }
        if (!pot.fill()) {
            say(player, "brewing_disabled");
            return InteractionResult.SUCCESS;
        }
        if (!player.getAbilities().instabuild) player.setItemInHand(player.getUsedItemHand(), new ItemStack(Items.BUCKET));
        level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0f, 1.0f);
        say(player, "filled");
        return InteractionResult.SUCCESS;
    }

    private InteractionResult bucketOut(Level level, BlockPos pos, CauldronBlockEntity pot, ServerPlayer player,
                                        ItemStack bucket) {
        if (!pot.isFilled() || PotReading.touched(pot.events()) || pot.dosesLeft() > 0) {
            say(player, pot.isFilled() ? "mid_brew" : "empty");
            return InteractionResult.SUCCESS;
        }
        pot.empty();
        if (!player.getAbilities().instabuild) {
            bucket.shrink(1);
            give(level, pos, player, new ItemStack(Items.WATER_BUCKET));
        }
        level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0f, 1.0f);
        return InteractionResult.SUCCESS;
    }

    private InteractionResult add(Level level, BlockPos pos, CauldronBlockEntity pot, ServerPlayer player,
                                  ItemStack stack) {
        CauldronBlockEntity.AddResult result = pot.add(stack, player);
        switch (result) {
            case ADDED -> {
                Component name = stack.getHoverName();
                if (!player.getAbilities().instabuild) stack.shrink(1);
                at.koopro.wizardsandbeasts.pose.PlayerGestures.play(player,
                        at.koopro.wizardsandbeasts.pose.PlayerGesture.TOSS);
                level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4f, 1.4f);
                if (level instanceof ServerLevel server) {
                    server.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                            6, 0.2, 0.05, 0.2, 0.0);
                }
                PlayerFeedback.actionBar(player, Component.translatable(KEY + "went_in", name)
                        .append(Component.literal("  ")).append(status(pot)).withStyle(ChatFormatting.GRAY));
            }
            case NOT_FILLED -> say(player, "needs_water");
            case FINISHED -> say(player, "needs_bottle");
            case SPOILED -> say(player, "spoiled");
            case FULL -> say(player, "full");
        }
        return InteractionResult.SUCCESS;
    }

    private InteractionResult stir(Level level, BlockPos pos, CauldronBlockEntity pot, ServerPlayer player,
                                   StirDirection dir) {
        CauldronBlockEntity.AddResult result = pot.stir(dir, player);
        switch (result) {
            case ADDED -> {
                at.koopro.wizardsandbeasts.pose.PlayerGestures.play(player,
                        at.koopro.wizardsandbeasts.pose.PlayerGesture.STIR);
                level.playSound(null, pos, SoundEvents.BOAT_PADDLE_WATER, SoundSource.BLOCKS, 0.5f,
                        dir == StirDirection.CLOCKWISE ? 1.3f : 1.0f);
                if (level instanceof ServerLevel server) swirl(server, pos, pot.cueColour(), dir);
                PlayerFeedback.actionBar(player, Component.translatable(KEY + "stirred." + dir.getSerializedName())
                        .append(Component.literal("  ")).append(status(pot)).withStyle(ChatFormatting.GRAY));
            }
            case NOT_FILLED -> say(player, "needs_water");
            case FINISHED -> say(player, "needs_bottle");
            case SPOILED -> say(player, "spoiled");
            case FULL -> say(player, "full");
        }
        return InteractionResult.SUCCESS;
    }

    private InteractionResult bottle(Level level, BlockPos pos, CauldronBlockEntity pot, ServerPlayer player,
                                     ItemStack bottle) {
        CauldronBlockEntity.BottleResult result = pot.bottle(player, player.isShiftKeyDown());
        switch (result.kind()) {
            case BOTTLED -> {
                if (!player.getAbilities().instabuild) bottle.shrink(1);
                ItemStack filled = result.bottle();
                // named before it moves: the inventory takes the stack's contents and leaves it empty ("Air")
                Component name = filled.getHoverName();
                give(level, pos, player, filled);
                level.playSound(null, pos, at.koopro.wizardsandbeasts.registry.ModSounds.BREW_BOTTLE.get(),
                        SoundSource.BLOCKS, 0.8f, 1.0f);
                PlayerFeedback.toast(player, NoticeKind.SUCCESS, Component.translatable(KEY + "bottled"), name);
                if (result.unschooled() != null) {
                    PlayerFeedback.actionBar(player, Component.translatable(KEY + "unschooled",
                            at.koopro.wizardsandbeasts.education.QualificationGates.describe(result.unschooled())));
                }
            }
            case RUINED -> {
                Brew sludge = Brews.byId(RUINED_BREW_ID);
                if (sludge != null) {
                    if (!player.getAbilities().instabuild) bottle.shrink(1);
                    give(level, pos, player, BrewItem.of(sludge));
                    say(player, "bottled_ruined");
                } else {
                    say(player, "poured_away");
                }
                if (level.getBlockEntity(pos) instanceof CauldronBlockEntity still) still.empty();
            }
            case NOT_FINISHED -> PlayerFeedback.actionBar(player, Component.translatable(KEY + "not_finished")
                    .append(Component.literal("  ")).append(status(pot)).withStyle(ChatFormatting.GRAY));
            case NOTHING -> say(player, pot.isFilled() ? "nothing_brewing" : "needs_water");
            case DISABLED -> say(player, "brew_disabled");
        }
        return InteractionResult.SUCCESS;
    }

    /** "Draught of Peace · step 3 of 6 · simmering, 42 s" — or what an experiment looks like so far. */
    public static Component status(CauldronBlockEntity pot) {
        if (!pot.isFilled()) return Component.translatable(KEY + "status.empty");
        if (pot.dosesLeft() > 0 && pot.bottledBrew() != null) {
            Brew brew = Brews.byId(pot.bottledBrew());
            return Component.translatable(KEY + "status.doses", brew == null ? Component.literal("?")
                    : Component.translatable(brew.displayName()), pot.dosesLeft());
        }
        PotReading r = pot.reading();
        if (r.muddled()) return Component.translatable(KEY + "status.muddled");
        if (r.procedure() == null || r.state() == null) {
            return Component.translatable(pot.heat().isOn() ? KEY + "status.water_hot" : KEY + "status.water");
        }
        Component name = pot.lockedRecipe() != null ? BrewKnowledge.name(r.procedure().id())
                : Component.translatable(KEY + "status.unknown", r.candidates());
        PotState s = r.state();
        return switch (s.status()) {
            case READY, BOTTLED -> Component.translatable(KEY + "status.ready", name);
            case RUINED, MELTED -> Component.translatable(KEY + "status.ruined", name);
            case BREWING -> {
                BrewStep step = r.procedure().steps().get(Math.min(s.step(), s.steps() - 1));
                Component doing = s.waitTicks() > 0
                        ? Component.translatable(KEY + "status.wait." + step.kind().name().toLowerCase(java.util.Locale.ROOT),
                        seconds(s.waitTicks()))
                        : step.kind() == BrewStep.Kind.HEAT && pot.lockedRecipe() != null ? heatStep(step)
                        : Component.translatable(KEY + "status.next." + step.kind().name().toLowerCase(java.util.Locale.ROOT));
                yield Component.translatable(KEY + "status.brewing", name, s.step() + 1, s.steps(), doing);
            }
        };
    }

    /** Which heat comes next: "set the heat" alone leaves a brewer guessing between up, down and off. An experiment still has to. */
    private static Component heatStep(BrewStep step) {
        HeatLevel heat = step.heat().orElse(HeatLevel.MEDIUM);
        return heat == HeatLevel.OFF ? Component.translatable(KEY + "status.next.heat_off")
                : Component.translatable(KEY + "status.next.heat_to", BrewStepText.heatName(heat));
    }

    private static String seconds(long ticks) {
        if (ticks >= 24000) return String.format(java.util.Locale.ROOT, "%.1f d", ticks / 24000.0);
        if (ticks >= 1200) return (ticks / 1200) + " min";
        return (ticks / 20) + " s";
    }

    private static void give(Level level, BlockPos pos, ServerPlayer player, ItemStack stack) {
        player.getInventory().add(stack);
        if (!stack.isEmpty()) Block.popResource(level, pos.above(), stack);
    }

    private static void say(ServerPlayer player, String key) {
        PlayerFeedback.actionBar(player, Component.translatable(KEY + key));
    }

    // -- looks -----------------------------------------------------------------------------------

    /**
     * The pot read from across the room (brewing remake P4; vapour as particles, owner 2026-12-01). The brew's own
     * colour is on the liquid (CauldronRenderer); here it boils harder the hotter it is, and gives off what its last
     * step left it giving off ({@link Cue.Vapour}): steam, a coloured rise, Peace's silver vapour (OP12), Amortentia's
     * spiral (HBP9), Felix's leaping drops (HBP9), smoke.
     */
    static void clientTick(Level level, BlockPos pos, BlockState state, CauldronBlockEntity pot) {
        RandomSource random = level.getRandom();
        CauldronVisual visual = state.getValue(CauldronVisual.PROPERTY);
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.84;
        double cz = pos.getZ() + 0.5;
        int colour = pot.cueColour() & 0xFFFFFF;
        switch (visual) {
            case BREWING -> {
                int heat = pot.heat().ordinal();                    // 1 low .. 3 high
                if (random.nextInt(10) < 2 * heat) {
                    level.addParticle(ParticleTypes.BUBBLE_POP, cx + (random.nextDouble() - 0.5) * 0.6, cy,
                            cz + (random.nextDouble() - 0.5) * 0.6, 0, 0.02, 0);
                }
                if (heat >= 3 && random.nextInt(15) == 0) {
                    level.addParticle(ParticleTypes.SPLASH, cx + (random.nextDouble() - 0.5) * 0.5, cy + 0.05,
                            cz + (random.nextDouble() - 0.5) * 0.5, 0, 0.05, 0);
                }
                if (random.nextInt(Math.max(20, 120 - 30 * heat)) == 0) {
                    level.playLocalSound(cx, cy, cz, at.koopro.wizardsandbeasts.registry.ModSounds.BREW_BUBBLE.get(),
                            SoundSource.BLOCKS, 0.3f + 0.1f * heat, 0.8f + 0.1f * heat + random.nextFloat() * 0.1f, false);
                }
                vapour(level, pot.cueVapour(), colour, cx, cy, cz, random, 1);
            }
            case DONE -> vapour(level, pot.cueVapour(), colour, cx, cy, cz, random, 3);
            case SPOILED -> {
                if (random.nextInt(10) == 0) {
                    level.addParticle(ParticleTypes.SMOKE, cx + (random.nextDouble() - 0.5) * 0.4, cy,
                            cz + (random.nextDouble() - 0.5) * 0.4, 0, 0.02, 0);
                }
            }
            case WATER, INGREDIENTS -> {
                if (pot.heat().isOn() && random.nextInt(20) == 0) {
                    level.addParticle(ParticleTypes.BUBBLE_POP, cx + (random.nextDouble() - 0.5) * 0.5, cy - 0.06,
                            cz + (random.nextDouble() - 0.5) * 0.5, 0, 0.01, 0);
                }
            }
            case EMPTY -> {
            }
        }
    }

    /** What rises off the pot; {@code sparse} thins it out (a finished brew only breathes). */
    static void vapour(Level level, Cue.Vapour vapour, int colour, double cx, double cy, double cz,
                       RandomSource random, int sparse) {
        double rx = cx + (random.nextDouble() - 0.5) * 0.5;
        double rz = cz + (random.nextDouble() - 0.5) * 0.5;
        switch (vapour) {
            case NONE -> {
            }
            case STEAM -> {
                if (random.nextInt(4 * sparse) == 0) level.addParticle(ParticleTypes.WHITE_SMOKE, rx, cy + 0.1, rz, 0, 0.03, 0);
            }
            case RISE -> {
                if (random.nextInt(3 * sparse) == 0) level.addParticle(mote(Cue.blend(colour, 0xFFFFFF, 0.25f)),
                        rx, cy + 0.1, rz, 0, 0.04, 0);
            }
            case SILVER -> {
                if (random.nextInt(3 * sparse) == 0) level.addParticle(at.koopro.wizardsandbeasts.particle.MagicMotes.silver(),
                        rx, cy + 0.1, rz, 0, 0.03, 0);
            }
            case SPIRAL -> {
                if (level.getGameTime() % (2L * sparse) == 0) {     // a steady helix, two strands
                    double a = (level.getGameTime() % 360) * 0.35;
                    for (int i = 0; i < 2; i++) {
                        double b = a + i * Math.PI;
                        level.addParticle(mote(Cue.blend(colour, 0xFFFFFF, 0.5f)), cx + Math.cos(b) * 0.22, cy + 0.1,
                                cz + Math.sin(b) * 0.22, -Math.sin(b) * 0.02, 0.035, Math.cos(b) * 0.02);
                    }
                }
            }
            case LEAP -> {
                if (random.nextInt(12 * sparse) == 0) {
                    level.addParticle(mote(colour), rx, cy + 0.05, rz, (random.nextDouble() - 0.5) * 0.04, 0.16, (random.nextDouble() - 0.5) * 0.04);
                }
            }
            case SMOKE -> {
                if (random.nextInt(4 * sparse) == 0) level.addParticle(ParticleTypes.SMOKE, rx, cy + 0.1, rz, 0, 0.03, 0);
            }
        }
    }

    private static net.minecraft.core.particles.ParticleOptions mote(int rgb) {
        return new at.koopro.wizardsandbeasts.particle.SpellTintParticleOptions(
                at.koopro.wizardsandbeasts.registry.ModParticles.ARCANE_MOTE.get(), 0xFF000000 | rgb);
    }

    /** A stir sets the brew turning: a ring of its own colour swept round the way the ladle went. */
    static void swirl(ServerLevel level, BlockPos pos, int colour, StirDirection dir) {
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.86;
        double cz = pos.getZ() + 0.5;
        double sign = dir == StirDirection.CLOCKWISE ? 1 : -1;
        var mote = mote(Cue.blend(colour & 0xFFFFFF, 0xFFFFFF, 0.2f));
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            // count 0: the offsets are the particle's velocity, a tangent to the ring
            level.sendParticles(mote, cx + Math.cos(a) * 0.28, cy, cz + Math.sin(a) * 0.28, 0,
                    -Math.sin(a) * sign, 0, Math.cos(a) * sign, 0.06);
        }
    }
}
