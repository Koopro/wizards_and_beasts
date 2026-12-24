package at.koopro.wizardsandbeasts.snatcher.camp;

import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSentences;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity;
import at.koopro.wizardsandbeasts.entity.wizard.SnatcherEntity;
import at.koopro.wizardsandbeasts.entity.wizard.WizardNpcType;
import at.koopro.wizardsandbeasts.equipment.curios.CuriosEquipment;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryCasework;
import at.koopro.wizardsandbeasts.network.snatcher.CarriedOffS2CPayload;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import at.koopro.wizardsandbeasts.util.WandHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Being carried off. Snatchers are paid for people who are alive, so whoever a gang with a camp overpowers does not
 * die: they come to in its cage, their wands in the chief's box, and have to get out by themselves.
 *
 * <ul>
 *   <li><b>Taken.</b> Down beside a Snatcher for three seconds ({@link #press}), or struck by a blow that would have
 *       killed ({@link #spareFrom}). The screen goes black and {@link CaptureRules#BLACK_TICKS} later they wake.</li>
 *   <li><b>In the cage</b> nobody attacks them. Two bars at the back can be worked loose.</li>
 *   <li><b>Out of it</b> the gang lets them be until one of its people notices them, by eye or by the noise they made.
 *       </li>
 *   <li><b>Away.</b> Sixty-four blocks from the camp it is over, and that gang carries nobody off for a while.</li>
 * </ul>
 *
 * <p>Who is a prisoner is saved ({@link SnatcherCampData}). What happens within the few ticks of being taken is not: a
 * server that stops then leaves them where they stood, with everything they had.
 */
@NullMarked
public final class SnatcherCaptives {

    private static final String KEY = "snatcher.wizards_and_beasts.";
    private static final int LINES = 3;
    /** A wand struck from the hand lies about this near; its owner may have been thrown a good way since. */
    private static final double WAND_ON_THE_GROUND = 32.0;

    private record Taken(ResourceKey<Level> level, BlockPos camp, int wakes, Component speaker) {}

    private static final class Hold {
        int ticks;
        int last;
    }

    /** What the gang's spells and claws leave on somebody. */
    private static final List<Holder<MobEffect>> THEIRS = List.of(ModEffects.STUPEFY, ModEffects.PETRIFICUS_TOTALUS,
            ModEffects.IMPEDIMENTA, ModEffects.LANGLOCK, ModEffects.EXPELLIARMUS_DISARMED, MobEffects.SLOWNESS,
            MobEffects.WEAKNESS, MobEffects.MINING_FATIGUE);

    private static final Map<UUID, Hold> HOLDS = new HashMap<>();
    private static final Map<UUID, Taken> TAKEN = new HashMap<>();
    private static final Map<UUID, Integer> SAFE = new HashMap<>();

    private SnatcherCaptives() {}

    // ---- being taken

    /** Whether this Snatcher's gang could put this player into its cage now. */
    public static boolean mayTake(SnatcherEntity snatcher, ServerPlayer player) {
        BlockPos origin = snatcher.camp();
        if (origin == null || !player.gameMode.getGameModeForPlayer().isSurvival() || player.level() != snatcher.level()
                || TAKEN.containsKey(player.getUUID()) || AzkabanSentences.inCustody(player)
                || !(snatcher.level() instanceof ServerLevel level)) {
            return false;
        }
        SnatcherCampData data = SnatcherCampData.get(level);
        SnatcherCampData.Camp record = data.camp(origin);
        SnatcherCampData.Captive captive = data.captive(player.getUUID());
        boolean theirs = captive != null && captive.camp().equals(origin);
        if (record == null || !theirs && record.quietUntil() > level.getGameTime()) {
            return false;
        }
        SnatcherCamp camp = SnatcherCamp.of(level, origin);
        return camp != null && camp.cageHolds(level);
    }

    /** Called by a Snatcher every {@link CaptureRules#INTERVAL_TICKS} server ticks while they duel this player. */
    public static void press(SnatcherEntity snatcher, ServerPlayer player) {
        if (snatcher.incapacitated() || !MinistryCasework.downed(player)
                || snatcher.distanceToSqr(player) > CaptureRules.HOLD_RADIUS * CaptureRules.HOLD_RADIUS) {
            return;
        }
        int now = player.level().getServer().getTickCount();
        Hold hold = HOLDS.computeIfAbsent(player.getUUID(), id -> new Hold());
        if (hold.last == now) {
            return; // another of them has counted this moment already
        }
        hold.ticks = CaptureRules.held(hold.ticks, now - hold.last);
        hold.last = now;
        if (hold.ticks >= CaptureRules.HOLD_TICKS && mayTake(snatcher, player)) {
            take(snatcher, player);
        }
    }

    /** A blow of this Snatcher's would have killed the player: whether they are taken instead. */
    public static boolean spareFrom(SnatcherEntity snatcher, ServerPlayer player) {
        if (!mayTake(snatcher, player)) {
            return false;
        }
        player.setHealth(1.0f);
        take(snatcher, player);
        return true;
    }

    private static void take(SnatcherEntity snatcher, ServerPlayer player) {
        BlockPos camp = snatcher.camp();
        if (camp == null) {
            return;
        }
        HOLDS.remove(player.getUUID());
        TAKEN.put(player.getUUID(), new Taken(player.level().dimension(), camp,
                player.level().getServer().getTickCount() + CaptureRules.BLACK_TICKS, snatcher.getDisplayName()));
        player.closeContainer();
        player.stopRiding();
        CarriedOffS2CPayload.send(player, false);
        boolean again = SnatcherCampData.get(player.level()).captive(player.getUUID()) != null;
        say(player, snatcher.getDisplayName(), again ? "again" : "taken");
        standDown(player, camp);
    }

    static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        SAFE.values().removeIf(until -> until <= now);
        if (TAKEN.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, Taken> entry : List.copyOf(TAKEN.entrySet())) {
            if (entry.getValue().wakes() <= now) {
                TAKEN.remove(entry.getKey());
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                if (player != null && player.isAlive() && player.level().dimension() == entry.getValue().level()) {
                    wake(player, entry.getValue());
                }
            }
        }
    }

    private static void wake(ServerPlayer player, Taken taken) {
        ServerLevel level = player.level();
        SnatcherCamp camp = SnatcherCamp.of(level, taken.camp());
        CarriedOffS2CPayload.send(player, true);
        if (camp == null || !camp.cageHolds(level)) {
            return;
        }
        camp.mend(level);
        int wands = takeWands(player, camp.strongbox(level));
        THEIRS.forEach(player::removeEffect);
        player.clearFire();
        player.setTicksFrozen(0);
        player.stopRiding();
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0;
        player.setHealth(Math.min(player.getMaxHealth(), CaptureRules.WAKING_HEALTH));
        Vec3 at = camp.wakingPlace();
        player.teleportTo(level, at.x, at.y, at.z, Set.of(), camp.plan().prisoner().yaw(), 10.0f, true);
        SAFE.put(player.getUUID(), level.getServer().getTickCount() + CaptureRules.SAFE_TICKS);
        SnatcherCampData.get(level).hold(player.getUUID(), taken.camp(), false);
        standDown(player, taken.camp());

        say(player, taken.speaker(), "cage");
        player.connection.send(new ClientboundSetTitlesAnimationPacket(30, 100, 20));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(KEY + "waking")));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable(KEY + "waking.bars")));
        player.sendSystemMessage(Component.translatable(KEY + "waking.hint"));
        if (wands > 0) {
            player.sendSystemMessage(Component.translatable(KEY + "waking.wand"));
        }
        // The chest and the pockets it was filled from go to disk together, or a crash would double a wand or lose it.
        level.getServer().saveEverything(true, false, false);
    }

    /** Whoever of the gang was after them forgets it. */
    private static void standDown(ServerPlayer player, BlockPos camp) {
        for (DuellingWizardEntity one : gang(player.level(), camp, player.position(), 48.0)) {
            if (one.getTarget() == player) {
                one.setTarget(null);
            }
            if (one.getLastHurtByMob() == player) {
                one.setLastHurtByMob(null);
            }
        }
    }

    // ---- wands

    /**
     * Moves every wand of the player's into the box: pockets, both hands, what is worn, and one that was struck from
     * their hand and lies about. A wand the box has no room for stays where it is.
     *
     * @return how many were taken
     */
    static int takeWands(ServerPlayer player, @Nullable Container box) {
        if (box == null) {
            return 0;
        }
        int[] taken = {0};
        Inventory pockets = player.getInventory();
        for (int slot = 0; slot < pockets.getContainerSize(); slot++) {
            ItemStack stack = pockets.getItem(slot);
            if (WandHelper.isWand(stack) && store(box, stack)) {
                pockets.setItem(slot, ItemStack.EMPTY);
                taken[0]++;
            }
        }
        // Emptied exactly where the box had room for it.
        CuriosEquipment.removeIf(player, stack -> {
            boolean stored = WandHelper.isWand(stack) && store(box, stack);
            taken[0] += stored ? 1 : 0;
            return stored;
        });
        for (ItemEntity lying : player.level().getEntitiesOfClass(ItemEntity.class,
                player.getBoundingBox().inflate(WAND_ON_THE_GROUND), item -> item.isAlive() && WandHelper.isWand(item.getItem()))) {
            var struck = lying.getItem().get(ModDataComponents.EXPELLIARMUS_DROP.get());
            boolean theirs = struck != null ? struck.victimUuid().equals(player.getUUID()) : lying.getOwner() == player;
            if (theirs && store(box, lying.getItem())) {
                lying.discard();
                taken[0]++;
            }
        }
        player.inventoryMenu.broadcastChanges();
        return taken[0];
    }

    private static boolean store(Container box, ItemStack stack) {
        for (int slot = 0; slot < box.getContainerSize(); slot++) {
            if (box.getItem(slot).isEmpty()) {
                box.setItem(slot, stack.copy());
                box.setChanged();
                return true;
            }
        }
        return false;
    }

    // ---- being a prisoner

    /** Whether nothing may harm this player just now: on the way to the cage, or just awake in it. */
    public static boolean untouchable(ServerPlayer player) {
        Integer until = SAFE.get(player.getUUID());
        return TAKEN.containsKey(player.getUUID())
                || until != null && player.level().getServer().getTickCount() < until;
    }

    /** Whether this outlaw lets this one be, because they are, or are about to be, a prisoner. */
    public static boolean spares(DuellingWizardEntity outlaw, LivingEntity target) {
        if (!(target instanceof ServerPlayer player)
                || outlaw.side() != WizardNpcType.Side.SNATCHER && outlaw.side() != WizardNpcType.Side.POACHER) {
            return false;
        }
        if (untouchable(player)) {
            return true;
        }
        SnatcherCampData.Captive captive = SnatcherCampData.get(player.level()).captive(player.getUUID());
        if (captive == null) {
            return false;
        }
        return !captive.seen() || caged(player, captive);
    }

    private static boolean caged(ServerPlayer player, SnatcherCampData.Captive captive) {
        SnatcherCamp camp = SnatcherCamp.of(player.level(), captive.camp());
        return camp != null && camp.inCage(player.blockPosition());
    }

    /** A prisoner raised a hand against one of them: no use in creeping any more, unless there are bars between them. */
    public static void provoked(DuellingWizardEntity outlaw, LivingEntity attacker) {
        if (attacker instanceof ServerPlayer player && player.level() instanceof ServerLevel level) {
            SnatcherCampData data = SnatcherCampData.get(level);
            SnatcherCampData.Captive captive = data.captive(player.getUUID());
            if (captive != null && !captive.seen() && captive.camp().equals(outlaw.camp()) && !caged(player, captive)) {
                discovered(player, captive, outlaw);
            }
        }
    }

    /** Looks after one player, every {@link CaptureRules#INTERVAL_TICKS}. */
    static void look(ServerPlayer player) {
        ServerLevel level = player.level();
        SnatcherCampData data = SnatcherCampData.get(level);
        SnatcherCampData.Captive captive = data.captive(player.getUUID());
        if (captive == null || TAKEN.containsKey(player.getUUID())) {
            return;
        }
        SnatcherCamp camp = SnatcherCamp.of(level, captive.camp());
        if (camp == null || !player.gameMode.getGameModeForPlayer().isSurvival()) {
            data.release(player.getUUID());
            return;
        }
        if (player.position().distanceToSqr(camp.middle()) > CaptureRules.AWAY * CaptureRules.AWAY) {
            escaped(player, level);
            return;
        }
        if (camp.inCage(player.blockPosition())) {
            data.hold(player.getUUID(), captive.camp(), false);
            return;
        }
        if (captive.seen() || untouchable(player)) {
            return;
        }
        for (DuellingWizardEntity one : gang(level, captive.camp(), player.position(), CaptureRules.NOTICE)) {
            if (!one.incapacitated() && sees(one, player)) {
                discovered(player, captive, one);
                return;
            }
        }
    }

    private static boolean sees(DuellingWizardEntity one, ServerPlayer player) {
        Vec3 to = player.getEyePosition().subtract(one.getEyePosition());
        return CaptureRules.notices(to.length(), one.getViewVector(1.0f).dot(to.normalize()), player.isCrouching())
                && one.hasLineOfSight(player);
    }

    private static void discovered(ServerPlayer player, SnatcherCampData.Captive captive, DuellingWizardEntity by) {
        SnatcherCampData.get(player.level()).hold(player.getUUID(), captive.camp(), true);
        say(player, by.getDisplayName(), "discovered");
        if (by.canAttack(player)) {
            by.setTarget(player);
        }
    }

    /** Off the gang's ground, by whatever way: over for the prisoner, and the gang lies low. */
    static void escaped(ServerPlayer player, ServerLevel from) {
        SnatcherCampData data = SnatcherCampData.get(from);
        SnatcherCampData.Captive captive = data.release(player.getUUID());
        if (captive != null) {
            data.quiet(captive.camp(), from.getGameTime() + CaptureRules.QUIET_TICKS);
            player.displayClientMessage(Component.translatable(KEY + "away"), true);
        }
    }

    static void died(ServerPlayer player) {
        SnatcherCampData.get(player.level()).release(player.getUUID());
        SAFE.remove(player.getUUID());
    }

    static void clear() {
        HOLDS.clear();
        TAKEN.clear();
        SAFE.clear();
    }

    // ---- the gang

    /** The camp's people, Snatchers and poachers, within {@code radius} of a place. */
    public static List<DuellingWizardEntity> gang(ServerLevel level, BlockPos camp, Vec3 around, double radius) {
        return level.getEntitiesOfClass(DuellingWizardEntity.class, AABB.ofSize(around, 2 * radius, 2 * radius, 2 * radius),
                one -> one.isAlive() && camp.equals(one.camp()));
    }

    /** Whether anybody of the gang around a place is fighting this player. */
    public static boolean fighting(ServerPlayer player, Vec3 around) {
        return !player.level().getEntitiesOfClass(DuellingWizardEntity.class, AABB.ofSize(around, 64, 32, 64),
                one -> one.isAlive() && one.camp() != null && one.getTarget() == player).isEmpty();
    }

    /** Something rattled or broke here: the nearest of them within earshot turns to look. */
    static void noise(ServerLevel level, SnatcherCamp camp, BlockPos pos) {
        Vec3 at = Vec3.atCenterOf(pos);
        gang(level, camp.origin(), at, CaptureRules.EARSHOT).stream()
                .filter(one -> !one.incapacitated() && one.distanceToSqr(at) <= CaptureRules.EARSHOT * CaptureRules.EARSHOT)
                .min(java.util.Comparator.comparingDouble(one -> one.distanceToSqr(at)))
                .ifPresent(one -> one.listenTo(at));
        level.playSound(null, pos, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.BLOCKS, 0.35f, 1.3f);
    }

    private static void say(ServerPlayer to, Component speaker, String about) {
        to.sendSystemMessage(Component.translatable(KEY + "says", speaker,
                Component.translatable(KEY + about + "." + to.getRandom().nextInt(LINES))));
    }
}
