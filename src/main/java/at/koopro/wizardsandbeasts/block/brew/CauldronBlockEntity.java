package at.koopro.wizardsandbeasts.block.brew;

import at.koopro.wizardsandbeasts.brew.Brew;
import at.koopro.wizardsandbeasts.brew.BrewMishap;
import at.koopro.wizardsandbeasts.brew.BrewQuality;
import at.koopro.wizardsandbeasts.brew.Brews;
import at.koopro.wizardsandbeasts.brew.CauldronVisual;
import at.koopro.wizardsandbeasts.brew.knowledge.BrewKnowledge;
import at.koopro.wizardsandbeasts.brew.prep.PrepStacks;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedure;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedures;
import at.koopro.wizardsandbeasts.brew.process.CauldronMetal;
import at.koopro.wizardsandbeasts.brew.process.Cue;
import at.koopro.wizardsandbeasts.brew.process.HeatLevel;
import at.koopro.wizardsandbeasts.brew.process.PotEvent;
import at.koopro.wizardsandbeasts.brew.process.PotReading;
import at.koopro.wizardsandbeasts.brew.process.PotState;
import at.koopro.wizardsandbeasts.brew.process.StirDirection;
import at.koopro.wizardsandbeasts.brew.tuning.BrewTuning;
import at.koopro.wizardsandbeasts.brew.tuning.BrewTuningService;
import at.koopro.wizardsandbeasts.career.ProfessionEligibility.Requirement;
import at.koopro.wizardsandbeasts.education.QualificationGates;
import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModBlockEntities;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A pot that brews by steps (brewing remake P3, plan {@code tasks/todo_brewing_remake_2026_12_01.md}).
 *
 * <h2>What it holds</h2>
 * <p>Water, and a log of what happened to it since it was filled ({@link PotEvent}: heat changes, things added,
 * stirs, a bottle taken to it), each with its game time. That log is the pot's whole state: where it stands is
 * {@link PotReading#read read} from it against the live procedures every time it is asked, so a restart, an
 * unloaded chunk catching up, or a reloaded recipe all give the same answer as watching it live. Ingredients are not
 * kept: they went into the brew.
 *
 * <h2>Which recipe</h2>
 * <p>Until the brewing page lets a brewer choose one (P5), every pot starts as an experiment: it is whichever recipes
 * its events still fit without a slip. When exactly one fits, the pot <em>recognises</em> it and locks on, and from
 * then on a mistake is a slip against that recipe rather than a muddle. If nothing fits before it is recognised, the
 * pot is a muddle and gives only sludge.
 *
 * <h2>Bottling</h2>
 * <p>The first bottle judges the batch (a {@link PotEvent.Bottle} on the log): good, it fixes the brew, its quality
 * (the brewer's own times the pot's accuracy) and how many doses it holds, and later bottles take the same; ruined,
 * the batch goes the recipe's own way wrong. A bottle taken to an unfinished pot only judges it when the brewer means
 * it (sneaking): otherwise it is told where the brew stands.
 *
 * <h2>Old saves</h2>
 * <p>A pot saved before the remake (a {@code phase} and ingredient slots, no event log) is reset to empty and its
 * old ingredients are handed back on its first tick (owner 2026-12-01: mid-brew pots may reset).
 */
public class CauldronBlockEntity extends BlockEntity implements GeoBlockEntity {

    /** Events a pot holds. Far past any recipe; it stops a pot being fed forever. */
    public static final int MAX_EVENTS = 256;
    public static final int HEAT_CHECK_TICKS = 10;
    public static final int READ_TICKS = 20;
    public static final String RUINED_BREW_ID = "wizards_and_beasts:ruined_potion";
    private static final String KEY = "brew.wizards_and_beasts.cauldron.";

    private boolean filled;
    private final List<PotEvent> events = new ArrayList<>();
    private @Nullable String locked;
    private boolean chosenByBrewer;
    private long seed;
    private @Nullable UUID brewerId;
    private HeatLevel heat = HeatLevel.OFF;
    private @Nullable String refinedTo;
    private @Nullable String bottledBrew;
    private int bottledQuality;
    private int dosesLeft;
    private boolean spoilNoticed;
    private final List<ItemStack> legacyReturns = new ArrayList<>();
    /** What the pot shows, kept for the client (P4 tints the liquid with it). */
    private int cueColour = Cue.WATER.colour();
    private Cue.Vapour cueVapour = Cue.Vapour.NONE;

    /** Last status seen, to chime once when a brew comes good. Not saved: a reload does not chime. */
    private PotState.@Nullable Status lastStatus;

    private static final long NEVER_INTERACTED = Long.MIN_VALUE;
    private long lastInteractGameTime = NEVER_INTERACTED;

    private @Nullable PotReading cached;
    private long cachedSecond = Long.MIN_VALUE;
    private int cachedEvents = -1;

    private final AnimatableInstanceCache animatableCache = GeckoLibUtil.createInstanceCache(this);

    public CauldronBlockEntity(@NonNull BlockPos pos, @NonNull BlockState state) {
        super(ModBlockEntities.CAULDRON.get(), pos, state);
    }

    // -- rendering -------------------------------------------------------------------------------

    /** No clips: CauldronRenderer poses the liquid and the stirrer per frame from the synced pot. */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public @NonNull AnimatableInstanceCache getAnimatableInstanceCache() {
        return animatableCache;
    }

    /**
     * Development captures only (client/debug/BlockShowcaseCapture): shows a brew colour and vapour in a pot with no
     * brew behind it. Nothing in play calls this; the next change to the pot re-reads it from its log.
     */
    public void showcase(int colour, Cue.Vapour vapour) {
        filled = true;
        cueColour = colour & 0xFFFFFF;
        cueVapour = vapour;
        setChanged();
        if (level != null) level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
    }

    // -- reading ---------------------------------------------------------------------------------

    public CauldronMetal metal() {
        return getBlockState().getBlock() instanceof WizardingCauldronBlock pot ? pot.metal() : CauldronMetal.PEWTER;
    }

    public boolean isFilled() {
        return filled;
    }

    public List<PotEvent> events() {
        return List.copyOf(events);
    }

    public HeatLevel heat() {
        return heat;
    }

    public @Nullable String lockedRecipe() {
        return locked;
    }

    public Optional<UUID> brewerId() {
        return Optional.ofNullable(brewerId);
    }

    /** Doses left in a bottled batch; 0 while it is still brewing. */
    public int dosesLeft() {
        return dosesLeft;
    }

    public @Nullable String bottledBrew() {
        return bottledBrew;
    }

    public int cueColour() {
        return cueColour;
    }

    public Cue.Vapour cueVapour() {
        return cueVapour;
    }

    private long now() {
        return level == null ? 0L : level.getGameTime();
    }

    /** Where the pot stands now. */
    public PotReading reading() {
        return reading(now());
    }

    public PotReading reading(long now) {
        long second = now / READ_TICKS;
        if (cached != null && cachedEvents == events.size() && cachedSecond == second) return cached;
        List<BrewProcedure> live = BrewProcedures.all().stream().map(BrewTuningService::forBrewing).toList();
        cached = PotReading.read(live, metal(), events, now, seed, locked);
        cachedEvents = events.size();
        cachedSecond = second;
        return cached;
    }

    /** Where the pot stands against {@code all} (the client's synced recipes: the brewing page). Not cached. */
    public PotReading reading(java.util.Collection<BrewProcedure> all, long now) {
        return PotReading.read(all, metal(), events, now, seed, locked);
    }

    public enum ChooseResult { CHOSEN, FINISHED, SPOILED, OTHER_RECIPE, UNKNOWN }

    /**
     * The brewer opens the book at {@code procedureId} (the brewing page): the pot is held to that recipe from now on,
     * so a wrong act is a slip rather than a new experiment, and bottling it teaches nothing new (it was read, not
     * found). Refused once the pot has settled on another recipe. An empty pot takes the choice and keeps it when it is
     * filled.
     */
    public ChooseResult choose(String procedureId, @Nullable ServerPlayer by) {
        if (dosesLeft > 0) return ChooseResult.FINISHED;
        if (isSpoiled()) return ChooseResult.SPOILED;
        if (BrewProcedures.byId(procedureId) == null) return ChooseResult.UNKNOWN;
        if (locked != null && !locked.equals(procedureId)) return ChooseResult.OTHER_RECIPE;
        locked = procedureId;
        chosenByBrewer = true;
        if (by != null && brewerId == null) brewerId = by.getUUID();
        afterChange();
        return ChooseResult.CHOSEN;
    }

    private void invalidate() {
        cached = null;
    }

    /** Whether the batch is ruined (or melted): pour it away. */
    public boolean isSpoiled() {
        PotReading r = reading();
        return filled && dosesLeft == 0 && (r.muddled() ? false : r.state() != null && r.state().status().spoiled());
    }

    // -- acts ------------------------------------------------------------------------------------

    /** Fills the pot with fresh water and starts a new log. Refused while brewing is switched off. */
    public boolean fill() {
        if (filled || !BrewTuningService.brewingEnabled()) return false;
        filled = true;
        events.clear();
        heat = level == null ? HeatLevel.OFF : BrewTuningService.heatUnder(level, getBlockPos());
        events.add(new PotEvent.Heat(now(), heat));
        seed = level == null ? 0L : level.getRandom().nextLong();
        // A recipe chosen on the page while the pot stood empty is kept: the book is opened before the water goes in.
        if (!chosenByBrewer) {
            locked = null;
            brewerId = null;
        }
        refinedTo = null;
        bottledBrew = null;
        dosesLeft = 0;
        spoilNoticed = false;
        afterChange();
        return true;
    }

    /** Old name, kept for callers that only want water in it (Aguamenti, tests). */
    public void setFilled(boolean value) {
        if (value) fill();
        else empty();
    }

    /** Tips everything out. */
    public void empty() {
        filled = false;
        events.clear();
        locked = null;
        chosenByBrewer = false;
        brewerId = null;
        refinedTo = null;
        bottledBrew = null;
        dosesLeft = 0;
        spoilNoticed = false;
        afterChange();
    }

    public enum AddResult { ADDED, NOT_FILLED, FINISHED, SPOILED, FULL }

    /** One of {@code stack}'s item goes in. Consumes nothing itself: the caller takes the item. */
    public AddResult add(ItemStack stack, @Nullable ServerPlayer by) {
        AddResult refused = refusal();
        if (refused != null) return refused;
        String item = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        Set<String> tags = stack.getTags().map(t -> t.location().toString()).collect(Collectors.toSet());
        events.add(new PotEvent.Add(now(), item, tags, PrepStacks.form(stack), PrepStacks.quality(stack)));
        if (brewerId == null && by != null) brewerId = by.getUUID();
        afterChange();
        return AddResult.ADDED;
    }

    /** One stir. */
    public AddResult stir(StirDirection dir, @Nullable ServerPlayer by) {
        AddResult refused = refusal();
        if (refused != null) return refused;
        events.add(new PotEvent.Stir(now(), dir));
        if (brewerId == null && by != null) brewerId = by.getUUID();
        afterChange();
        return AddResult.ADDED;
    }

    private @Nullable AddResult refusal() {
        if (!filled) return AddResult.NOT_FILLED;
        if (dosesLeft > 0) return AddResult.FINISHED;
        if (isSpoiled()) return AddResult.SPOILED;
        if (events.size() >= MAX_EVENTS) return AddResult.FULL;
        return null;
    }

    public enum BottleKind { BOTTLED, NOT_FINISHED, NOTHING, RUINED, DISABLED }

    /**
     * @param bottle     the filled bottle to hand over, or empty
     * @param unschooled the grade the brewer lacked, said once as the batch is judged; {@code null} otherwise
     */
    public record BottleResult(BottleKind kind, ItemStack bottle, @Nullable Requirement unschooled) {
        public BottleResult(BottleKind kind, ItemStack bottle) {
            this(kind, bottle, null);
        }
    }

    /**
     * Takes a bottle to the pot. A batch already judged gives its next dose; otherwise this judges it.
     *
     * @param deliberate the brewer means to bottle it now even if it is not finished (sneaking)
     */
    public BottleResult bottle(@Nullable ServerPlayer by, boolean deliberate) {
        if (dosesLeft > 0 && bottledBrew != null) return nextDose();
        if (!filled) return new BottleResult(BottleKind.NOTHING, ItemStack.EMPTY);
        PotReading r = reading();
        if (r.muddled() || (r.state() != null && r.state().status().spoiled())) {
            return new BottleResult(BottleKind.RUINED, ItemStack.EMPTY);
        }
        if (r.procedure() == null || r.state() == null) return new BottleResult(BottleKind.NOTHING, ItemStack.EMPTY);
        if (r.state().status() == PotState.Status.BREWING && !deliberate) {
            return new BottleResult(BottleKind.NOT_FINISHED, ItemStack.EMPTY);
        }
        String brewId = r.procedure().brew();
        if (!BrewTuning.enabled(brewId)) return new BottleResult(BottleKind.DISABLED, ItemStack.EMPTY);
        events.add(new PotEvent.Bottle(now()));
        invalidate();
        PotReading judged = reading();
        PotState s = judged.state();
        if (s == null || s.status() != PotState.Status.BOTTLED) {
            afterChange();
            return new BottleResult(BottleKind.RUINED, ItemStack.EMPTY);
        }
        ServerPlayer brewer = brewer();
        // An advanced brew asks for a grade (education.QualificationGates). Without it the potion still comes out,
        // only weaker: the brewer's work, so the brewer's grade, whoever holds the bottle.
        Requirement unschooled = brewer == null ? null
                : QualificationGates.firstUnmet(brewer, QualificationGates.Kind.BREW, brewId);
        int own = brewer != null ? BrewQuality.schooled(BrewQuality.of(brewer), unschooled == null) : BrewQuality.PLAIN;
        bottledQuality = BrewQuality.forBottle(own, BrewTuningService.scaledAccuracy(s.accuracy()));
        bottledBrew = refinedTo != null ? refinedTo : brewId;
        dosesLeft = Math.max(1, s.doses());
        if (brewer != null) reward(brewer, judged);
        BottleResult first = nextDose();
        return new BottleResult(first.kind(), first.bottle(), unschooled);
    }

    private BottleResult nextDose() {
        Brew brew = bottledBrew == null ? null : Brews.byId(bottledBrew);
        if (brew == null) {
            empty();
            return new BottleResult(BottleKind.NOTHING, ItemStack.EMPTY);
        }
        ItemStack out = BrewQuality.stamp(at.koopro.wizardsandbeasts.item.brew.BrewItem.of(brew), bottledQuality);
        dosesLeft--;
        if (dosesLeft <= 0) empty();
        else afterChange();
        return new BottleResult(BottleKind.BOTTLED, out);
    }

    /** The brewer learns a recipe they brewed without being taught it, earns study points, and is paid as a brewer. */
    private void reward(ServerPlayer brewer, PotReading judged) {
        BrewProcedure p = judged.procedure();
        if (p == null) return;
        if (!chosenByBrewer && !BrewKnowledge.knows(brewer, p.id())
                && !BrewKnowledge.learn(brewer, List.of(p.id())).isEmpty()) {
            PlayerFeedback.toast(brewer, NoticeKind.SUCCESS,
                    Component.translatable("brew.wizards_and_beasts.experiment.learned.title"),
                    Component.translatable("brew.wizards_and_beasts.experiment.learned.body", BrewKnowledge.name(p.id())));
        }
        BrewKnowledge.countBatch(brewer);
        int points = 1 + p.grade() / 2;
        brewer.getData(ModAttachments.SKILL_DATA.get()).addPotionBrewPoints(
                at.koopro.wizardsandbeasts.consumable.HogwartsComfort.scaleStudy(brewer, points));
        at.koopro.wizardsandbeasts.career.CareerWork.record(brewer,
                at.koopro.wizardsandbeasts.career.CareerWork.Kind.BREWING);
        at.koopro.wizardsandbeasts.career.track.CareerProgression.record(brewer,
                at.koopro.wizardsandbeasts.career.track.ActivityType.BREW_FINISHED, net.minecraft.resources.Identifier.tryParse(p.brew()));
    }

    private @Nullable ServerPlayer brewer() {
        if (brewerId == null || !(level instanceof ServerLevel server)) return null;
        return server.getServer().getPlayerList().getPlayer(brewerId);
    }

    /**
     * An Occamy eggshell dropped into a working silver-based brew refines the batch (FB: pure silver). Only while it is
     * still brewing or waiting for its bottle, never once bottled.
     */
    public boolean refineInto(String variant) {
        if (!filled || dosesLeft > 0 || isSpoiled()) return false;
        PotReading r = reading();
        if (r.procedure() == null) return false;
        refinedTo = variant;
        afterChange();
        return true;
    }

    /** The brew this pot is making, if it is making one: what silver refining and tooltips ask. */
    public @Nullable String brewing() {
        if (bottledBrew != null && dosesLeft > 0) return bottledBrew;
        PotReading r = reading();
        if (r.procedure() == null || r.state() == null || r.state().status().spoiled()) return null;
        return refinedTo != null ? refinedTo : r.procedure().brew();
    }

    /**
     * Moves everything in the pot's log {@code ticks} into the past: the same as having waited that long, because the
     * pot is judged from its log. For GameTests and the debug command; a real pot only ever waits.
     */
    public void ageBy(long ticks) {
        if (ticks <= 0 || events.isEmpty()) return;
        List<PotEvent> shifted = new ArrayList<>();
        for (PotEvent e : events) {
            shifted.add(switch (e) {
                case PotEvent.Heat h -> new PotEvent.Heat(h.time() - ticks, h.level());
                case PotEvent.Add a -> new PotEvent.Add(a.time() - ticks, a.item(), a.tags(), a.prep(), a.prepQuality());
                case PotEvent.Stir st -> new PotEvent.Stir(st.time() - ticks, st.dir());
                case PotEvent.Bottle b -> new PotEvent.Bottle(b.time() - ticks);
            });
        }
        events.clear();
        events.addAll(shifted);
        afterChange();
    }

    // -- anti-spam -------------------------------------------------------------------------------

    /**
     * Whether this interaction is far enough from the last one to act on. Unchanged from the old station: the
     * never-interacted sentinel is checked before any arithmetic, because subtracting it overflowed and every pot in
     * the world refused every item for good (2026-10).
     */
    public boolean acceptInteraction(long gameTime, int minimumGap) {
        if (lastInteractGameTime != NEVER_INTERACTED) {
            long since = gameTime - lastInteractGameTime;
            if (since >= 0 && since < minimumGap) return false;
        }
        lastInteractGameTime = gameTime;
        return true;
    }

    // -- the clock -------------------------------------------------------------------------------

    public static void serverTick(@NonNull Level level, @NonNull BlockPos pos, @NonNull BlockState state,
                                  @NonNull CauldronBlockEntity pot) {
        if (!(level instanceof ServerLevel server)) return;
        if (!pot.legacyReturns.isEmpty()) {
            for (ItemStack s : pot.legacyReturns) Block.popResource(server, pos.above(), s);
            pot.legacyReturns.clear();
            pot.setChanged();
        }
        long t = level.getGameTime();
        if (!pot.filled) return;
        if (t % HEAT_CHECK_TICKS == 0) {
            HeatLevel now = BrewTuningService.heatUnder(level, pos);
            if (now != pot.heat) {
                pot.heat = now;
                PotEvent last = pot.events.isEmpty() ? null : pot.events.get(pot.events.size() - 1);
                // heat flickering while nothing else happens is one change, not a growing log
                if (last instanceof PotEvent.Heat && !PotReading.touched(pot.events)) {
                    pot.events.set(pot.events.size() - 1, new PotEvent.Heat(t, now));
                } else if (pot.events.size() < MAX_EVENTS) {
                    pot.events.add(new PotEvent.Heat(t, now));
                }
                pot.afterChange();
                return;
            }
        }
        if (t % READ_TICKS == 0 && PotReading.touched(pot.events) && pot.dosesLeft == 0) {
            pot.afterChange();
        }
        if (t % SCENT_TICKS == 0) pot.amortentiaScent(server, t);
    }

    /** Re-reads the pot after anything happened: locks on a recognised recipe, plays a ruin once, refreshes the look. */
    private void afterChange() {
        invalidate();
        if (level instanceof ServerLevel server && filled && dosesLeft == 0) {
            PotReading r = reading();
            if (locked == null && r.procedure() != null && r.candidates() == 1 && !r.muddled()) {
                locked = r.procedure().id();
                invalidate();
                r = reading();
            }
            PotState s = r.state();
            boolean spoiled = r.muddled() ? false : s != null && s.status().spoiled();
            if (spoiled && !spoilNoticed) {
                spoilNoticed = true;
                if (ruin(server, r)) return;
            }
            PotState.Status now = s == null ? null : s.status();
            if (now == PotState.Status.READY && lastStatus == PotState.Status.BREWING) {
                // the moment it comes good: worth hearing from across the room
                server.playSound(null, getBlockPos(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8f, 1.2f);
                server.sendParticles(at.koopro.wizardsandbeasts.particle.MagicMotes.silver(), getBlockPos().getX() + 0.5,
                        getBlockPos().getY() + 1.0, getBlockPos().getZ() + 0.5, 10, 0.2, 0.15, 0.2, 0.01);
            }
            lastStatus = now;
            Cue cue = s != null ? s.cue() : Cue.WATER;
            cueColour = cue.colour();
            cueVapour = cue.vapour();
        } else if (!filled) {
            cueColour = Cue.WATER.colour();
            cueVapour = Cue.Vapour.NONE;
        }
        setChangedAndSync();
    }

    /** The batch went wrong. Returns whether the pot itself is gone (melted). */
    private boolean ruin(ServerLevel server, PotReading r) {
        BrewProcedure p = r.procedure();
        PotState s = r.state();
        int colour = 0xFF000000 | (p == null ? 0x6A6A6A : p.failure().colour());
        BrewMishap.Kind kind;
        if (s != null && s.status() == PotState.Status.MELTED) {
            kind = BrewMishap.Kind.MELT;
        } else if (p != null && (p.failure().kind() == BrewProcedure.FailureKind.BOIL_OVER
                || p.failure().kind() == BrewProcedure.FailureKind.MELT)) {
            // a recipe that "melts" melts only a pot that can melt (the log says MELTED); in any other it boils over
            kind = BrewMishap.Kind.BOIL_OVER;
        } else if (p != null && p.failure().kind() == BrewProcedure.FailureKind.CONGEAL) {
            kind = BrewMishap.Kind.CONGEAL;
        } else {
            kind = BrewMishap.Kind.SMOKE;
        }
        ServerPlayer brewer = brewer();
        if (brewer != null) {
            PlayerFeedback.toast(brewer, NoticeKind.FAIL, Component.translatable(KEY + "ruined.title"),
                    Component.translatable(KEY + "ruined." + kind.name().toLowerCase(java.util.Locale.ROOT)));
        }
        setChanged();
        return BrewMishap.happen(server, getBlockPos(), kind, colour, p == null ? null : p.failure().splash().orElse(null));
    }

    /** How often a pot of Amortentia breathes on whoever stands over it. */
    private static final int SCENT_TICKS = 100;
    private static final double SCENT_RANGE = 3.0;

    /**
     * Amortentia, once it has its mother-of-pearl sheen and spiralling steam, smells to each person over the pot of what
     * draws them (HBP9: Hermione smells freshly mown grass, new parchment and spearmint toothpaste from across the
     * dungeon). Each wizard smells their own three scents ({@code Amortentia#scents}), one at a time.
     */
    private void amortentiaScent(ServerLevel server, long t) {
        boolean ready = dosesLeft > 0 || cueVapour == Cue.Vapour.SPIRAL;
        if (!ready || !at.koopro.wizardsandbeasts.brew.amortentia.Amortentia.is(brewing())) return;
        net.minecraft.world.phys.Vec3 centre = getBlockPos().getCenter();
        for (ServerPlayer player : server.players()) {
            if (player.isSpectator() || player.distanceToSqr(centre) > SCENT_RANGE * SCENT_RANGE) continue;
            List<at.koopro.wizardsandbeasts.brew.amortentia.Amortentia.Scent> scents =
                    at.koopro.wizardsandbeasts.brew.amortentia.Amortentia.scents(player.getUUID(),
                            at.koopro.wizardsandbeasts.house.HouseService.houseOf(player));
            if (scents.isEmpty()) continue;
            var scent = scents.get((int) ((t / SCENT_TICKS) % scents.size()));
            PlayerFeedback.actionBar(player, Component.translatable(KEY + "amortentia_scent",
                    Component.translatable(scent.key())).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
        }
    }

    // -- persistence -----------------------------------------------------------------------------

    @Override
    protected void saveAdditional(@NonNull ValueOutput output) {
        super.saveAdditional(output);
        output.store("filled", Codec.BOOL, filled);
        output.store("events", PotEvent.CODEC.listOf(), List.copyOf(events));
        if (locked != null) output.store("locked", Codec.STRING, locked);
        output.store("chosen", Codec.BOOL, chosenByBrewer);
        output.store("seed", Codec.LONG, seed);
        if (brewerId != null) output.store("brewer", UUIDUtil.CODEC, brewerId);
        output.store("heat", HeatLevel.CODEC, heat);
        if (refinedTo != null) output.store("refinedTo", Codec.STRING, refinedTo);
        if (bottledBrew != null) output.store("bottledBrew", Codec.STRING, bottledBrew);
        output.store("bottledQuality", Codec.INT, bottledQuality);
        output.store("doses", Codec.INT, dosesLeft);
        output.store("spoilNoticed", Codec.BOOL, spoilNoticed);
        output.store("cue", Codec.INT, cueColour);
        output.store("vapour", Cue.Vapour.CODEC, cueVapour);
    }

    @Override
    protected void loadAdditional(@NonNull ValueInput input) {
        super.loadAdditional(input);
        events.clear();
        legacyReturns.clear();
        if (input.read("events", PotEvent.CODEC.listOf()).isEmpty() && input.read("phase", Codec.STRING).isPresent()) {
            // A pot from before the remake: reset it, and hand its ingredients back on the first tick.
            for (int i = 0; i < 6; i++) input.read("item" + i, ItemStack.CODEC).ifPresent(legacyReturns::add);
            filled = false;
            locked = null;
            bottledBrew = null;
            dosesLeft = 0;
            invalidate();
            return;
        }
        filled = input.read("filled", Codec.BOOL).orElse(false);
        events.addAll(input.read("events", PotEvent.CODEC.listOf()).orElse(List.of()));
        locked = input.read("locked", Codec.STRING).orElse(null);
        chosenByBrewer = input.read("chosen", Codec.BOOL).orElse(false);
        seed = input.read("seed", Codec.LONG).orElse(0L);
        brewerId = input.read("brewer", UUIDUtil.CODEC).orElse(null);
        heat = input.read("heat", HeatLevel.CODEC).orElse(HeatLevel.OFF);
        refinedTo = input.read("refinedTo", Codec.STRING).orElse(null);
        bottledBrew = input.read("bottledBrew", Codec.STRING).orElse(null);
        bottledQuality = input.read("bottledQuality", Codec.INT).orElse(BrewQuality.PLAIN);
        dosesLeft = input.read("doses", Codec.INT).orElse(0);
        spoilNoticed = input.read("spoilNoticed", Codec.BOOL).orElse(false);
        cueColour = input.read("cue", Codec.INT).orElse(Cue.WATER.colour());
        cueVapour = input.read("vapour", Cue.Vapour.CODEC).orElse(Cue.Vapour.NONE);
        invalidate();
    }

    /** Old pot contents waiting to be handed back (a save from before the remake). For tests. */
    public List<ItemStack> legacyReturns() {
        return List.copyOf(legacyReturns);
    }

    // -- client sync -----------------------------------------------------------------------------

    @Override
    public @NonNull CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void setChangedAndSync() {
        setChanged();
        if (level == null || level.isClientSide()) return;
        refreshVisual();
        level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
    }

    /** What the pot looks like from across the room, written into the blockstate. */
    public CauldronVisual visual() {
        if (!filled) return CauldronVisual.EMPTY;
        if (dosesLeft > 0) return CauldronVisual.DONE;
        PotReading r = reading();
        if (r.muddled()) return heat.isOn() ? CauldronVisual.BREWING : CauldronVisual.INGREDIENTS;
        if (r.state() == null) return CauldronVisual.WATER;
        return switch (r.state().status()) {
            case RUINED, MELTED -> CauldronVisual.SPOILED;
            case READY, BOTTLED -> CauldronVisual.DONE;
            case BREWING -> heat.isOn() ? CauldronVisual.BREWING : CauldronVisual.INGREDIENTS;
        };
    }

    private void refreshVisual() {
        if (level == null) return;
        BlockState current = getBlockState();
        if (!current.hasProperty(CauldronVisual.PROPERTY)) return;
        CauldronVisual wanted = visual();
        if (current.getValue(CauldronVisual.PROPERTY) != wanted) {
            level.setBlock(getBlockPos(), current.setValue(CauldronVisual.PROPERTY, wanted), 3);
        }
    }
}
