package at.koopro.wizardsandbeasts.azkaban.prison;

import at.koopro.wizardsandbeasts.Config;
import at.koopro.wizardsandbeasts.azkaban.data.AzkabanWorldData;
import at.koopro.wizardsandbeasts.azkaban.inmate.InmatePeople;
import at.koopro.wizardsandbeasts.entity.azkaban.DementorEntity;
import at.koopro.wizardsandbeasts.equipment.curios.CuriosEquipment;
import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.form.control.FormController;
import at.koopro.wizardsandbeasts.form.def.FormDefinition;
import at.koopro.wizardsandbeasts.form.def.FormDefinitions;
import at.koopro.wizardsandbeasts.form.def.FormKind;
import at.koopro.wizardsandbeasts.ministry.MinistryRecords;
import at.koopro.wizardsandbeasts.ministry.law.MagicalOffence;
import at.koopro.wizardsandbeasts.ministry.law.TraceService;
import at.koopro.wizardsandbeasts.ministry.trace.CaseRules;
import at.koopro.wizardsandbeasts.ministry.trace.CaseStage;
import at.koopro.wizardsandbeasts.ministry.trace.Dossier;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryCaseData;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace;
import at.koopro.wizardsandbeasts.ministry.trace.OpenCase;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.ministry.post.MinistryLetter;
import at.koopro.wizardsandbeasts.network.azkaban.AzkabanCellSyncPayload;
import at.koopro.wizardsandbeasts.network.azkaban.AzkabanTrespasserSyncPayload;
import at.koopro.wizardsandbeasts.util.InventoryHandover;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.util.PlayerScopedState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Serving a sentence in Azkaban, from the hearing to the way out.
 *
 * <p>The Wizengamot refers somebody here ({@link #sentence}); a moment later they stand in a cell, their belongings in
 * the locker by the gate. Time runs only there and only while they play. Chores shorten it. The door can be worked
 * loose, but Dementors hear that, and an Animagus walks out between the bars as Sirius Black did; past the door the
 * gate is sealed, and what is left is the way of Ekrizdis' sailors under the old fortress. A Dementor that catches a
 * prisoner on the way brings them back. Off the island they are a fugitive with an open case, and the Aurors do the rest:
 * {@link #recommit}.
 *
 * <p>The clock is the Ministry record's {@code sentenceTicks}; the rest is {@link PrisonerState}.
 */
@NullMarked
public final class AzkabanSentences {

    /** How often a prisoner is looked at. */
    static final int INTERVAL = 5;

    private static final String KEY = "azkaban.wizards_and_beasts.sentence.";
    /** The journey takes at least this long, and at most this long waiting for the island to load. */
    private static final int JOURNEY_TICKS = 60;
    private static final int LONGEST_JOURNEY_TICKS = 1200;
    /** Prison food: enough not to starve on, not enough to heal. */
    private static final int PRISON_FOOD = 8;
    private static final int BOAT_NEAR = 14;
    private static final int HEARD_AGAIN = 100;

    private static final PlayerScopedState<ServerBossEvent> BARS = PlayerScopedState.create("azkaban-sentence-bar");
    private static final PlayerScopedState<Long> STROKES = PlayerScopedState.create("azkaban-strokes");
    private static final PlayerScopedState<Long> WARNED = PlayerScopedState.create("azkaban-warned");
    private static final PlayerScopedState<Long> HEARD = PlayerScopedState.create("azkaban-heard");

    /** Why a sentence ended. */
    public enum Release {
        SERVED("served"),
        PARDONED("pardoned"),
        OVERTURNED("overturned");

        private final String key;

        Release(String key) {
            this.key = key;
        }
    }

    private AzkabanSentences() {}

    // ── reading ──

    public static PrisonerState state(Player player) {
        return player.getData(ModAttachments.PRISONER_STATE.get());
    }

    /** Whether sentences are served on this server at all. */
    public static boolean active() {
        return Config.azkabanSentenceMinutes > 0 && ModuleManager.isEnabled(Module.MINISTRY)
                && ModuleManager.isEnabled(Module.AZKABAN);
    }

    /** Whether the player is a prisoner who has not got off the island. */
    public static boolean inCustody(Player player) {
        return state(player).inCustody();
    }

    /** Behind a locked door, or on the way there: no concern of a Dementor's beyond the cold. */
    public static boolean lockedUp(Player player) {
        PrisonerState.Phase phase = state(player).phase();
        return phase == PrisonerState.Phase.CELL || phase == PrisonerState.Phase.TAKEN;
    }

    /** From how far a Dementor feels this player: nothing special unless they are a prisoner on the run inside. */
    public static double feltFrom(Player player) {
        return state(player).phase() == PrisonerState.Phase.LOOSE
                ? SentenceRules.feltFrom(isAnimal(player), player.isCrouching()) : Double.MAX_VALUE;
    }

    static boolean isAnimal(Player player) {
        return FormController.state(player).form().map(id -> {
            FormDefinition form = FormDefinitions.get(id);
            return form != null && form.kind() == FormKind.ANIMAGUS;
        }).orElse(false);
    }

    private static void set(ServerPlayer player, PrisonerState state) {
        PrisonerState before = state(player);
        player.setData(ModAttachments.PRISONER_STATE.get(), state);
        if (before.phase() != state.phase() || before.cell() != state.cell()) {
            AzkabanCellSyncPayload.syncToPlayer(player);
        }
    }

    /** The door a prisoner is locked behind, or null for everybody else. */
    public static @Nullable BlockPos lockedDoor(ServerPlayer player) {
        PrisonerState state = state(player);
        AzkabanSite site = state.phase() == PrisonerState.Phase.CELL ? AzkabanSite.of(player.level().getServer()) : null;
        return site == null || site.cells().isEmpty() ? null : site.cell(state.cell()).door();
    }

    private static int left(ServerPlayer player) {
        return MinistryRecords.get(player).sentenceTicks();
    }

    private static void setLeft(ServerPlayer player, int ticks) {
        MinistryRecords.mutate(player, record -> record.withSentenceTicks(Math.max(0, ticks)));
    }

    // ── going in ──

    /** The Wizengamot has filed {@code offence} and referred the wizard to Azkaban. */
    public static void sentence(ServerPlayer player, MagicalOffence offence) {
        int priors = MinistryRecords.get(player).offenceCount(offence) - 1;
        begin(player, offence, SentenceRules.term(offence, priors, Config.azkabanSentenceMinutes));
    }

    /**
     * Has a player taken to a cell for {@code ticks}. A fugitive goes back with what they had left on top.
     *
     * @return false when nothing happens: sentences are off, the player is already inside, or there is no Azkaban
     */
    public static boolean begin(ServerPlayer player, MagicalOffence offence, int ticks) {
        if (!active() || ticks <= 0 || inCustody(player)) {
            return false;
        }
        MinecraftServer server = player.level().getServer();
        AzkabanSite site = AzkabanSite.of(server);
        if (site == null || site.cells().isEmpty()) {
            return false;
        }
        PrisonerState before = state(player);
        int term = ticks;
        if (before.phase() == PrisonerState.Phase.ESCAPED) {
            term += left(player) + SentenceRules.BREAKOUT_PENALTY;
        } else {
            before = PrisonerState.NONE.withHome(GlobalPos.of(player.level().dimension(), player.blockPosition()));
        }
        take(player, before, site, SentenceRules.unforgivable(offence), term);
        return true;
    }

    private static void take(ServerPlayer player, PrisonerState before, AzkabanSite site, boolean high, int term) {
        MinecraftServer server = player.level().getServer();
        int cell = freeCell(server, player, site, high);
        AzkabanWorldData.get(server.overworld()).assignCell(player.getUUID(), cell);
        MinistryRecords.mutate(player, record -> record.withSentenceTicks(term).withFugitive(false));
        set(player, before.withPhase(PrisonerState.Phase.TAKEN, MinistryTrace.now(server)).withTerm(term)
                .withCell(cell));
        player.setData(ModAttachments.INMATES.get(), player.getData(ModAttachments.INMATES.get()).withWhispered(false));
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, JOURNEY_TICKS + 40, 0, false, false));
        PlayerFeedback.toast(player, NoticeKind.WARN, Component.translatable(KEY + "taken.title"),
                Component.translatable(KEY + "taken.body", SentenceRules.clock(term)));
    }

    /**
     * A cell nobody else has, on the right levels if one is left there. Where somebody of the prison's own sits, they make
     * room only when no empty cell is left. With every cell taken, prisoners share.
     */
    private static int freeCell(MinecraftServer server, ServerPlayer player, AzkabanSite site, boolean high) {
        AzkabanWorldData data = AzkabanWorldData.get(server.overworld());
        java.util.Set<Integer> held = InmatePeople.held(server, site);
        List<Integer> best = new ArrayList<>();
        int worst = Integer.MAX_VALUE;
        for (int i = 0; i < site.cells().size(); i++) {
            if (data.cellTakenByAnother(player.getUUID(), i)) {
                continue;
            }
            int against = (held.contains(i) ? 2 : 0) + (SentenceRules.suits(high, site.cells().get(i).level()) ? 0 : 1);
            if (against < worst) {
                worst = against;
                best.clear();
            }
            if (against == worst) {
                best.add(i);
            }
        }
        return best.isEmpty() ? player.getRandom().nextInt(site.cells().size())
                : best.get(player.getRandom().nextInt(best.size()));
    }

    private static void lockUp(ServerPlayer player, PrisonerState state, AzkabanSite site) {
        ServerLevel level = player.level().getServer().overworld();
        AzkabanSite.Cell cell = site.cell(state.cell());
        InmatePeople.vacate(state.cell());
        // With the chunk there, the door shuts behind them; without it, the tick shuts it as soon as it can.
        setDoor(level, cell, false);
        player.closeContainer();
        PrisonerState next = state.lockedUp(state.cell(), MinistryTrace.now(level.getServer()));
        List<ItemStackWithSlot> stored = new ArrayList<>(state.belongings());
        stored.addAll(takeBelongings(player));
        List<CuriosEquipment.Placed> worn = new ArrayList<>(state.worn());
        worn.addAll(CuriosEquipment.takeAll(player));
        set(player, next.withBelongings(stored, worn));
        moveTo(player, level, Vec3.atBottomCenterOf(cell.feet()), cell.yaw());
        clearTrespass(player);
        play(player, SoundEvents.IRON_DOOR_CLOSE, 1.0f, 0.7f);
        // The one thing left lying on the bunk: what the days here are made of.
        InventoryHandover.giveOrDrop(player, rules());
    }

    private static ItemStack rules() {
        return MinistryLetter.write(Component.translatable(KEY + "rules.subject"),
                List.of(Component.translatable(KEY + "rules.work"), Component.translatable(KEY + "rules.door"),
                        Component.translatable(KEY + "rules.appeal").append("\n\n").append(MinistryLetter.reply(
                                Component.translatable("ministry.wizards_and_beasts.hearing.appeal.reply"),
                                "/wandb ministry appeal"))));
    }

    /** Everything in the inventory, armour included, leaves with the slot it was in. */
    private static List<ItemStackWithSlot> takeBelongings(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        List<ItemStackWithSlot> taken = new ArrayList<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            boolean rules = ItemStack.isSameItemSameComponents(stack, rules());
            if (MinistryLetter.isLetter(stack) && !rules) {
                continue; // the ruling stays with whom it is about: it says why they are here, and how to appeal
            }
            inventory.removeItemNoUpdate(slot);
            // The prison's own sheet is no belonging: whoever is brought back finds a fresh one.
            if (!stack.isEmpty() && !rules) {
                taken.add(new ItemStackWithSlot(slot, stack));
            }
        }
        inventory.setChanged();
        return taken;
    }

    private static void giveBelongings(ServerPlayer player) {
        PrisonerState state = state(player);
        Inventory inventory = player.getInventory();
        set(player, state.withBelongings(List.of(), List.of()));
        for (ItemStackWithSlot kept : state.belongings()) {
            ItemStack stack = kept.stack().copy();
            if (kept.slot() < inventory.getContainerSize() && inventory.getItem(kept.slot()).isEmpty()) {
                inventory.setItem(kept.slot(), stack);
            } else {
                inventory.placeItemBackInInventory(stack);
            }
        }
        for (CuriosEquipment.Placed kept : state.worn()) {
            if (!CuriosEquipment.putBack(player, kept)) {
                inventory.placeItemBackInInventory(kept.stack().copy());
            }
        }
    }

    // ── time ──

    /** Looks after one player every {@link #INTERVAL} ticks. */
    public static void tick(ServerPlayer player) {
        PrisonerState state = state(player);
        if (state.phase() == PrisonerState.Phase.FREE || !player.isAlive()) {
            return;
        }
        boolean fugitive = MinistryRecords.get(player).fugitive();
        // A pardon, or a server that switched sentences off, opens the door without asking this class.
        if (!active() || left(player) <= 0 && !fugitive) {
            release(player, Release.PARDONED);
            return;
        }
        MinecraftServer server = player.level().getServer();
        AzkabanSite site = AzkabanSite.of(server);
        if (site == null || site.cells().isEmpty()) {
            release(player, Release.PARDONED);
            return;
        }
        long now = MinistryTrace.now(server);
        switch (state.phase()) {
            case TAKEN -> travel(player, state, site, now);
            case CELL -> serve(player, state, site, now);
            case LOOSE -> run(player, state, site, now);
            default -> {
            }
        }
        updateBar(player, now);
    }

    private static void travel(ServerPlayer player, PrisonerState state, AzkabanSite site, long now) {
        ServerLevel level = player.level().getServer().overworld();
        ChunkPos chunk = new ChunkPos(site.cell(state.cell()).feet());
        level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, chunk, 2);
        long underway = now - state.since();
        boolean there = level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null;
        if (underway < 0 || underway >= LONGEST_JOURNEY_TICKS || underway >= JOURNEY_TICKS && there) {
            lockUp(player, state, site);
        }
    }

    private static void serve(ServerPlayer player, PrisonerState state, AzkabanSite site, long now) {
        AzkabanSite.Cell cell = site.cell(state.cell());
        if (!at(player, cell)) {
            breakOut(player, state, now);
            return;
        }
        if (player.getFoodData().getFoodLevel() < PRISON_FOOD) {
            player.getFoodData().setFoodLevel(PRISON_FOOD);
        }
        if (player.tickCount % 20 == 0) {
            if (state.doorStrokes() < SentenceRules.DOOR_STROKES) {
                setDoor(player.level(), cell, false);
            }
            shorten(player, 20);
        }
    }

    /** Takes {@code ticks} off the sentence and lets the prisoner go when none are left. */
    private static void shorten(ServerPlayer player, int ticks) {
        int left = left(player) - ticks;
        if (left > 0) {
            setLeft(player, left);
        } else {
            release(player, Release.SERVED);
        }
    }

    private static boolean at(ServerPlayer player, AzkabanSite.Cell cell) {
        return player.level() == player.level().getServer().overworld() && cell.holds(player);
    }

    private static void updateBar(ServerPlayer player, long now) {
        PrisonerState state = state(player);
        if (state.phase() != PrisonerState.Phase.CELL && state.phase() != PrisonerState.Phase.LOOSE) {
            dropBar(player);
            return;
        }
        ServerBossEvent bar = BARS.computeIfAbsent(player.getUUID(), id -> new ServerBossEvent(Component.empty(),
                BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS));
        if (!bar.getPlayers().contains(player)) {
            bar.removeAllPlayers();
            bar.addPlayer(player);
        }
        int left = left(player);
        if (state.phase() == PrisonerState.Phase.CELL) {
            Component chore = now < state.choreFrom() ? Component.translatable(KEY + "chore.none")
                    : Component.translatable(KEY + "chore." + state.chore().getSerializedName(), state.choreStrokes(),
                            SentenceRules.CHORE_STROKES);
            bar.setColor(BossEvent.BossBarColor.WHITE);
            AzkabanSite site = AzkabanSite.of(player.level().getServer());
            boolean near = site != null && !site.cells().isEmpty()
                    && dementorNear(player.level().getServer().overworld(), site.cell(state.cell()));
            // While the door is being worked on, how far that has got matters more than the next chore.
            Component doing = near ? Component.translatable(KEY + "bar.near")
                    : state.doorStrokes() > 0 && state.choreStrokes() == 0 ? Component.translatable(KEY + "door.progress",
                            state.doorStrokes() * 100 / SentenceRules.DOOR_STROKES) : chore;
            bar.setName(Component.translatable(KEY + "bar.cell", SentenceRules.clock(left), doing));
            bar.setProgress(fraction(left, state.term()));
        } else if (now < state.alarmUntil()) {
            int alarm = (int) (state.alarmUntil() - now);
            bar.setColor(BossEvent.BossBarColor.GREEN);
            bar.setName(Component.translatable(KEY + "bar.alarm", SentenceRules.clock(alarm)));
            bar.setProgress(fraction(alarm, SentenceRules.ALARM_TICKS));
        } else {
            bar.setColor(BossEvent.BossBarColor.BLUE);
            bar.setName(Component.translatable(KEY + "bar.loose"));
            bar.setProgress(1.0f);
        }
    }

    private static float fraction(int part, int whole) {
        return whole <= 0 ? 0.0f : Math.clamp((float) part / whole, 0.0f, 1.0f);
    }

    private static void dropBar(ServerPlayer player) {
        ServerBossEvent bar = BARS.remove(player);
        if (bar != null) {
            bar.removeAllPlayers();
        }
    }

    // ── work ──

    /**
     * A prisoner puts a hand to something.
     *
     * @return whether the prison answered it, so the block itself should not
     */
    public static boolean use(ServerPlayer player, BlockPos pos) {
        PrisonerState state = state(player);
        if (state.phase() == PrisonerState.Phase.FREE || player.level() != player.level().getServer().overworld()) {
            return false;
        }
        AzkabanSite site = AzkabanSite.of(player.level().getServer());
        if (site == null || site.cells().isEmpty()) {
            return false;
        }
        if (site.isLocker(pos) && state.hasBelongings()
                && (state.phase() == PrisonerState.Phase.LOOSE || state.phase() == PrisonerState.Phase.ESCAPED)) {
            giveBelongings(player);
            play(player, SoundEvents.BARREL_OPEN, 0.6f, 0.9f);
            PlayerFeedback.toast(player, NoticeKind.SUCCESS, Component.translatable(KEY + "belongings.title"),
                    Component.translatable(KEY + "belongings.body"));
            return true;
        }
        AzkabanSite.Cell cell = site.cell(state.cell());
        if (state.phase() != PrisonerState.Phase.CELL || !at(player, cell)) {
            return false;
        }
        if (pos.equals(cell.door()) || pos.equals(cell.door().above())) {
            workDoor(player, state, cell);
            return true;
        }
        BlockState block = player.level().getBlockState(pos);
        if (!cell.inside().inflate(0.5).contains(Vec3.atCenterOf(pos)) || !suits(state.chore(), block.getBlock())) {
            return false;
        }
        workChore(player, state, block);
        return true;
    }

    private static boolean suits(PrisonerState.Chore chore, Block block) {
        return switch (chore) {
            case SCRUB -> block instanceof AbstractCauldronBlock;
            case STRAW -> block instanceof SlabBlock;
            case RUST -> block instanceof IronBarsBlock;
        };
    }

    private static boolean tooSoon(ServerPlayer player) {
        return !PlayerScopedState.throttle(STROKES, player, player.level().getGameTime(), SentenceRules.STROKE_TICKS);
    }

    private static void workChore(ServerPlayer player, PrisonerState state, BlockState block) {
        long now = MinistryTrace.now(player.level().getServer());
        if (now < state.choreFrom()) {
            PlayerFeedback.actionBar(player, Component.translatable(KEY + "chore.none"));
            return;
        }
        if (tooSoon(player)) {
            return;
        }
        play(player, block.getSoundType().getHitSound(), 0.7f, 0.8f + player.getRandom().nextFloat() * 0.3f);
        int strokes = state.choreStrokes() + 1;
        if (strokes < SentenceRules.CHORE_STROKES) {
            set(player, state.withChoreStrokes(strokes));
            updateBar(player, now);
            return;
        }
        set(player, state.withNextChore(now + SentenceRules.CHORE_REST));
        PlayerFeedback.actionBar(player, Component.translatable(KEY + "chore.done",
                SentenceRules.clock(SentenceRules.CHORE_WORTH)));
        shorten(player, SentenceRules.CHORE_WORTH);
        updateBar(player, now);
    }

    private static void workDoor(ServerPlayer player, PrisonerState state, AzkabanSite.Cell cell) {
        if (isAnimal(player)) {
            // How Sirius Black got out: as a dog, thin enough to slip past (Prisoner of Azkaban ch. 19).
            moveTo(player, player.level(), Vec3.atBottomCenterOf(cell.outside()), cell.yaw());
            return;
        }
        if (state.doorStrokes() >= SentenceRules.DOOR_STROKES || tooSoon(player)) {
            return;
        }
        if (dementorNear(player.level(), cell)) {
            heard(player, state);
            return;
        }
        WARNED.remove(player);
        int strokes = state.doorStrokes() + 1;
        set(player, state.withDoorStrokes(strokes));
        play(player, SoundEvents.CHAIN_HIT, 0.5f, 0.6f + player.getRandom().nextFloat() * 0.3f);
        if (strokes < SentenceRules.DOOR_STROKES) {
            PlayerFeedback.actionBar(player, Component.translatable(KEY + "door.progress",
                    strokes * 100 / SentenceRules.DOOR_STROKES));
            return;
        }
        setDoor(player.level(), cell, true);
        play(player, SoundEvents.IRON_DOOR_OPEN, 0.8f, 0.6f);
        PlayerFeedback.toast(player, NoticeKind.DISCOVERY, Component.translatable(KEY + "door.open.title"),
                Component.translatable(KEY + "door.open.body"));
    }

    private static boolean dementorNear(ServerLevel level, AzkabanSite.Cell cell) {
        return !level.getEntitiesOfClass(DementorEntity.class, new AABB(cell.door()).inflate(SentenceRules.HEARING),
                dementor -> dementor.isAlive() && !dementor.isDissipating()).isEmpty();
    }

    /**
     * A Dementor at the door. The first stroke it could hear only warns: whoever stops there and waits until it has
     * drifted on loses nothing but time. Whoever scrapes on is heard. The work already half undone is not undone again
     * while it stands there.
     */
    private static void heard(ServerPlayer player, PrisonerState state) {
        long tick = player.level().getGameTime();
        Long warned = WARNED.get(player);
        if (warned == null || tick - warned > SentenceRules.WARNING_LASTS) {
            WARNED.put(player, tick);
            play(player, SoundEvents.SOUL_ESCAPE.value(), 0.8f, 0.5f);
            PlayerFeedback.actionBar(player, Component.translatable(KEY + "door.near"));
            return;
        }
        if (tick - warned < SentenceRules.WARNING_GRACE) {
            return;
        }
        PlayerFeedback.actionBar(player, Component.translatable(KEY + "door.heard",
                SentenceRules.clock(SentenceRules.HEARD_PENALTY)));
        if (state.doorStrokes() == 0
                || !PlayerScopedState.throttle(HEARD, player, player.level().getGameTime(), HEARD_AGAIN)) {
            return;
        }
        set(player, state.withDoorStrokes(state.doorStrokes() / 2));
        lengthen(player, SentenceRules.HEARD_PENALTY);
    }

    private static void lengthen(ServerPlayer player, int ticks) {
        int left = left(player) + ticks;
        setLeft(player, left);
        PrisonerState state = state(player);
        set(player, state.withTerm(Math.max(state.term(), left)));
    }

    public static void setDoor(ServerLevel level, AzkabanSite.Cell cell, boolean open) {
        BlockPos pos = cell.door();
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof DoorBlock door && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
            door.setOpen(null, level, state, pos, open);
        }
    }

    // ── out ──

    private static void breakOut(ServerPlayer player, PrisonerState state, long now) {
        boolean unnoticed = isAnimal(player);
        PrisonerState next = state.withPhase(PrisonerState.Phase.LOOSE, now);
        if (unnoticed) {
            set(player, next);
            PlayerFeedback.toast(player, NoticeKind.DISCOVERY, Component.translatable(KEY + "slipped.title"),
                    Component.translatable(KEY + "slipped.body"));
            return;
        }
        set(player, next.withAlarmUntil(now + SentenceRules.ALARM_TICKS));
        play(player, SoundEvents.BELL_RESONATE, 1.0f, 0.5f);
        play(player, SoundEvents.BELL_BLOCK, 1.0f, 0.5f);
        PlayerFeedback.toast(player, NoticeKind.WARN, Component.translatable(KEY + "alarm.title"),
                Component.translatable(KEY + "alarm.body"));
    }

    private static void run(ServerPlayer player, PrisonerState state, AzkabanSite site, long now) {
        ServerLevel level = player.level();
        if (level != level.getServer().overworld() || site.left(player.position())) {
            escape(player, state, now);
            return;
        }
        if (now < state.alarmUntil()) {
            Vec3 back = site.thrownBack(player.position());
            if (back != null) {
                player.stopRiding();
                player.teleportTo(back.x, back.y, back.z);
                play(player, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 0.7f, 0.7f);
                PlayerFeedback.actionBar(player, Component.translatable(KEY + "gate.sealed",
                        SentenceRules.clock((int) (state.alarmUntil() - now))));
            }
            if (player.tickCount % 100 == 0) {
                Vec3 shaft = site.shaft();
                level.playSound(null, shaft.x, shaft.y, shaft.z, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3.0f, 0.5f);
            }
        }
        leaveBoat(player, site);
    }

    /** The sailors' boat still lies where the passage meets the sea, for whoever gets that far. */
    private static void leaveBoat(ServerPlayer player, AzkabanSite site) {
        if (player.isPassenger() || player.tickCount % 20 != 0
                || !player.blockPosition().closerThan(site.caveMouth(), BOAT_NEAR)) {
            return;
        }
        ServerLevel level = player.level();
        Vec3 at = Vec3.atBottomCenterOf(site.caveMouth());
        if (!level.getEntitiesOfClass(VehicleEntity.class, new AABB(site.caveMouth()).inflate(BOAT_NEAR)).isEmpty()) {
            return;
        }
        var boat = EntityType.DARK_OAK_BOAT.create(level, EntitySpawnReason.EVENT);
        if (boat != null) {
            boat.setInitialPos(at.x, at.y, at.z);
            level.addFreshEntity(boat);
        }
    }

    private static void escape(ServerPlayer player, PrisonerState state, long now) {
        MinecraftServer server = player.level().getServer();
        set(player, state.withPhase(PrisonerState.Phase.ESCAPED, now).withAlarmUntil(0L));
        AzkabanWorldData.get(server.overworld()).freeCell(player.getUUID());
        TraceService.file(player, MagicalOffence.AZKABAN_BREAKOUT, 100);
        MinistryRecords.mutate(player, record -> record.withFugitive(true));

        // The case that sends the Aurors. An escape is not tried: whoever is brought back goes straight to a cell.
        MinistryCaseData data = MinistryCaseData.get(server);
        Dossier dossier = data.dossier(player.getUUID());
        List<Long> incidents = dossier.openCase().map(OpenCase::incidents).orElse(List.of());
        long number = dossier.openCase().map(OpenCase::caseId).filter(id -> id != 0L).orElseGet(data::allocateId);
        data.putDossier(player.getUUID(), dossier.withOpenCase(Optional.of(new OpenCase(CaseStage.AURORS_ASSIGNED,
                incidents, now, 0L, player.level().dimension().identifier(), player.blockPosition(),
                now + CaseRules.AUROR_RESPONSE_TICKS, 0, false, number, false, Optional.empty(), 0L))));

        dropBar(player);
        clearTrespass(player);
        PlayerFeedback.toast(player, NoticeKind.DISCOVERY, Component.translatable(KEY + "escaped.title"),
                Component.translatable(KEY + "escaped.body"));
    }

    // ── back in ──

    /** A Dementor has reached a prisoner on the run. It does not take the soul; it takes them back. */
    public static boolean recapture(ServerPlayer player) {
        return recapture(player, "caught.body");
    }

    /** Whether the warden has reason to stop this player: a prisoner out of the cell, or a fugitive who came back. */
    static boolean wanted(ServerPlayer player) {
        PrisonerState.Phase phase = state(player).phase();
        return (phase == PrisonerState.Phase.LOOSE || phase == PrisonerState.Phase.ESCAPED) && player.isAlive()
                && !player.isSpectator() && active();
    }

    /** The warden has them: back to the cell, or, for whoever had got off the island, before the court first. */
    static void wardenTakes(ServerPlayer player) {
        if (!recapture(player, "caught.warden.body") && isFugitive(player)) {
            MinistryTrace.caughtOnSight(player);
        }
    }

    private static boolean recapture(ServerPlayer player, String how) {
        PrisonerState state = state(player);
        if (state.phase() != PrisonerState.Phase.LOOSE) {
            return false;
        }
        AzkabanSite site = AzkabanSite.of(player.level().getServer());
        if (site == null || site.cells().isEmpty()) {
            return false;
        }
        // Not killed by what it did to them on the way.
        player.setHealth(Math.max(player.getHealth(), player.getMaxHealth() * 0.5f));
        lengthen(player, SentenceRules.CAUGHT_PENALTY);
        lockUp(player, state(player), site);
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false));
        PlayerFeedback.toast(player, NoticeKind.FAIL, Component.translatable(KEY + "caught.title"),
                Component.translatable(KEY + how, SentenceRules.clock(SentenceRules.CAUGHT_PENALTY)));
        return true;
    }

    /** Whether the player broke out and has not been brought back. */
    public static boolean isFugitive(Player player) {
        return state(player).phase() == PrisonerState.Phase.ESCAPED;
    }

    /**
     * A fugitive stands before the Aurors, brought or come. They serve what was left, and some more; less of it if they
     * came by themselves.
     */
    public static void recommit(ServerPlayer player, boolean cameThemselves) {
        PrisonerState state = state(player);
        if (state.phase() != PrisonerState.Phase.ESCAPED) {
            return;
        }
        AzkabanSite site = active() ? AzkabanSite.of(player.level().getServer()) : null;
        if (site == null || site.cells().isEmpty()) {
            release(player, Release.PARDONED);
            return;
        }
        boolean high = site.cell(state.cell()).level() >= SentenceRules.HIGH_LEVEL;
        take(player, state, site, high, left(player)
                + (cameThemselves ? SentenceRules.CAUGHT_PENALTY : SentenceRules.BREAKOUT_PENALTY));
    }

    /** A prisoner who died wakes up in the cell; on the run, that counts as caught. */
    public static void onRespawn(ServerPlayer player) {
        PrisonerState state = state(player);
        if (state.phase() == PrisonerState.Phase.LOOSE) {
            recapture(player);
        } else if (state.phase() == PrisonerState.Phase.CELL) {
            AzkabanSite site = AzkabanSite.of(player.level().getServer());
            if (site != null && !site.cells().isEmpty()) {
                lockUp(player, state, site);
            }
        }
    }

    // ── free ──

    /**
     * Ends a sentence: the clock, the hunt if there is one, and the way home with everything they came with.
     *
     * @return whether the player was a prisoner or a fugitive from one
     */
    public static boolean release(ServerPlayer player, Release why) {
        PrisonerState state = state(player);
        if (state.phase() == PrisonerState.Phase.FREE) {
            return false;
        }
        MinecraftServer server = player.level().getServer();
        MinistryRecords.mutate(player, record -> record.withSentenceTicks(0).withFugitive(false));
        AzkabanWorldData.get(server.overworld()).freeCell(player.getUUID());
        if (state.phase() == PrisonerState.Phase.ESCAPED) {
            // Nobody is left to hunt for the escape alone.
            MinistryCaseData data = MinistryCaseData.get(server);
            Dossier dossier = data.dossier(player.getUUID());
            if (dossier.openCase().filter(open -> open.incidents().isEmpty()).isPresent()) {
                data.putDossier(player.getUUID(), dossier.withOpenCase(Optional.empty()));
            }
        }
        if (state.phase() == PrisonerState.Phase.CELL || state.phase() == PrisonerState.Phase.LOOSE) {
            goHome(player, server, state);
        }
        giveBelongings(player);
        set(player, PrisonerState.NONE);
        clearTrespass(player);
        dropBar(player);
        PlayerFeedback.toast(player, NoticeKind.SUCCESS, Component.translatable(KEY + why.key + ".title"),
                Component.translatable(KEY + why.key + ".body"));
        return true;
    }

    private static void goHome(ServerPlayer player, MinecraftServer server, PrisonerState state) {
        ServerLevel level = state.home().map(home -> server.getLevel(home.dimension())).orElse(null);
        BlockPos pos = state.home().map(GlobalPos::pos).orElse(BlockPos.ZERO);
        if (level == null) {
            level = server.overworld();
            pos = level.getRespawnData().pos();
        }
        moveTo(player, level, Vec3.atBottomCenterOf(pos), player.getYRot());
    }

    private static void moveTo(ServerPlayer player, ServerLevel level, Vec3 at, float yaw) {
        player.stopRiding();
        if (player.isSleeping()) {
            player.stopSleepInBed(true, true);
        }
        player.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), yaw, 0.0f, true);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
    }

    private static void clearTrespass(ServerPlayer player) {
        var tag = player.getData(ModAttachments.AZKABAN_TRESPASSER_TAG.get());
        if (tag.tagged()) {
            player.setData(ModAttachments.AZKABAN_TRESPASSER_TAG.get(), tag.withTagged(false));
            AzkabanTrespasserSyncPayload.syncToPlayer(player);
        }
    }

    private static void play(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.BLOCKS, volume,
                pitch);
    }
}
