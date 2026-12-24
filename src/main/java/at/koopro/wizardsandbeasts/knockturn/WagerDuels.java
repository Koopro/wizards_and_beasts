package at.koopro.wizardsandbeasts.knockturn;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.currency.billing.GringottsBilling;
import at.koopro.wizardsandbeasts.currency.billing.MoneyFlow;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.entity.wizard.WagerWarlockEntity;
import at.koopro.wizardsandbeasts.entity.wizard.WizardCasting;
import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.street.StreetPeople;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A duel for money with the warlock in the lane. While it lasts he is another entity, one that can cast and be hurt; the
 * trader's place is kept and he is back on it afterwards.
 *
 * <p>Nobody dies of it: his spells stop short of killing, and he gives up instead of falling. The customer loses at two
 * hearts, on leaving the lane, on logging out, on dying of anything else and by using an Unforgivable Curse. The stake is
 * written on the player until the duel is settled, so a server that stops in the middle of one owes it back.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class WagerDuels {

    public static final Identifier KIND = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "knockturn_warlock");
    /** They bow first ("We bow to each other", <i>Chamber of Secrets</i> ch. 11). */
    static final int BOW_TICKS = 60;
    /** Undecided after this long, everybody keeps their money. */
    private static final int LIMIT_TICKS = 3 * 60 * 20;
    /** The customer is beaten at this much health. */
    public static final float BEATEN = 4.0f;
    /** How long somebody may be off the ground before it counts as walking away. */
    private static final int OUTSIDE_TICKS = 40;
    /** Ground of a duel with a warlock who belongs to no lane. */
    private static final int OPEN_GROUND = 12;
    private static final String KEY = "knockturn.wizards_and_beasts.duel.";

    /** How a duel ends, for the customer. */
    public enum Outcome { WON, LOST, DRAWN }

    private static final class Duel {
        private final UUID player;
        private final WagerWarlockEntity warlock;
        private final String role;
        private final BlockPos post;
        private final float facing;
        private final AABB ground;
        /** Whether a lane keeps his place; a warlock of no lane goes back to where he stood by himself. */
        private final boolean kept;
        private final long stake;
        private int ticks;
        private int outside;

        private Duel(UUID player, WagerWarlockEntity warlock, SettlementNpcEntity npc, AABB ground, boolean kept,
                     long stake) {
            this.player = player;
            this.warlock = warlock;
            this.role = npc.roleId();
            this.post = npc.blockPosition();
            this.facing = npc.facing();
            this.ground = ground;
            this.kept = kept;
            this.stake = stake;
        }
    }

    private static final Map<UUID, Duel> DUELS = new HashMap<>();

    private WagerDuels() {}

    public static boolean duelling(ServerPlayer player) {
        return DUELS.containsKey(player.getUUID());
    }

    /** The warlock {@code player} is duelling, or null. */
    public static @Nullable WagerWarlockEntity opponent(ServerPlayer player) {
        Duel duel = DUELS.get(player.getUUID());
        return duel == null ? null : duel.warlock;
    }

    /** Begins a duel; the stake has been charged. False when the warlock could not be brought on, and nothing changed. */
    static boolean begin(ServerPlayer player, SettlementNpcEntity npc, long stake) {
        if (!(npc.level() instanceof ServerLevel level) || duelling(player)) {
            return false;
        }
        WagerWarlockEntity warlock = ModEntities.WAGER_WARLOCK.get().create(level, EntitySpawnReason.TRIGGERED);
        if (warlock == null) {
            return false;
        }
        BoundingBox lane = StreetPeople.ground(npc);
        AABB ground = lane != null ? new AABB(lane.minX() - 1.5, lane.minY() - 2, lane.minZ() - 4, lane.maxX() + 2.5,
                lane.maxY() + 6, lane.maxZ() + 5) : AABB.ofSize(npc.position(), 2 * OPEN_GROUND, 12, 2 * OPEN_GROUND);
        warlock.become(KIND);
        warlock.snapTo(npc.getX(), npc.getY(), npc.getZ(), npc.getYRot(), 0.0f);
        warlock.setYHeadRot(npc.getYHeadRot());
        warlock.setYBodyRot(npc.getYRot());
        warlock.setHomeTo(npc.blockPosition(), OPEN_GROUND);
        warlock.takeOn(player.getUUID());
        if (!level.addFreshEntity(warlock)) {
            return false;
        }
        DUELS.put(player.getUUID(), new Duel(player.getUUID(), warlock, npc, ground, lane != null, stake));
        StreetPeople.stepOut(npc);
        npc.discard();
        player.setData(ModAttachments.KNOCKTURN.get(), player.getData(ModAttachments.KNOCKTURN.get())
                .duelling(InkWard.day(player), stake));
        say(player, warlock, "bow");
        return true;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (DUELS.isEmpty()) {
            return;
        }
        for (Duel duel : List.copyOf(DUELS.values())) {
            tick(event.getServer(), duel);
        }
    }

    private static void tick(MinecraftServer server, Duel duel) {
        ServerPlayer player = server.getPlayerList().getPlayer(duel.player);
        WagerWarlockEntity warlock = duel.warlock;
        duel.ticks++;
        if (player == null) {
            settle(null, duel, Outcome.LOST);
        } else if (!player.isAlive() || player.level() != warlock.level() && !warlock.isRemoved()) {
            settle(player, duel, Outcome.LOST);
        } else if (warlock.fouled()) {
            say(player, warlock, "foul");
            settle(player, duel, Outcome.LOST);
        } else if (warlock.yielded()) {
            settle(player, duel, Outcome.WON);
        } else if (warlock.isRemoved() || duel.ticks > LIMIT_TICKS) {
            settle(player, duel, Outcome.DRAWN);
        } else if (duel.ticks >= BOW_TICKS && player.getHealth() <= BEATEN) {
            settle(player, duel, Outcome.LOST);
        } else if (!duel.ground.contains(player.position())) {
            if (duel.outside++ == 0) {
                PlayerFeedback.actionBar(player, Component.translatable(KEY + "outside"));
            }
            if (duel.outside > OUTSIDE_TICKS) {
                say(player, warlock, "left");
                settle(player, duel, Outcome.LOST);
            }
        } else {
            duel.outside = 0;
            if (duel.ticks < BOW_TICKS) {
                warlock.getLookControl().setLookAt(player);
                if (duel.ticks % 20 == 0) {
                    PlayerFeedback.actionBar(player, Component.translatable(KEY + "count", (BOW_TICKS - duel.ticks) / 20));
                }
            } else if (warlock.getTarget() != player) {
                warlock.setTarget(player);
            }
        }
    }

    /** Ends {@code duel}, pays what it owes and puts the warlock back on his place. */
    private static void settle(@Nullable ServerPlayer player, Duel duel, Outcome outcome) {
        DUELS.remove(duel.player);
        if (player != null) {
            player.setData(ModAttachments.KNOCKTURN.get(), player.getData(ModAttachments.KNOCKTURN.get()).settled());
            switch (outcome) {
                case WON -> {
                    if (duel.stake > 0L && !GringottsBilling.credit(player, MoneyFlow.WAGER_WINNINGS, 2 * duel.stake)) {
                        // No room in the vault for the winnings: at least nothing is lost.
                        GringottsBilling.refund(player, MoneyFlow.WAGER_STAKE, duel.stake);
                    }
                    say(player, duel.warlock, "yield");
                    PlayerFeedback.toast(player, NoticeKind.SUCCESS, Component.translatable(KEY + "won"),
                            Component.literal(CurrencyHelper.formatFromKnuts(2 * duel.stake)));
                }
                case LOST -> PlayerFeedback.toast(player, NoticeKind.FAIL, Component.translatable(KEY + "lost"),
                        Component.translatable(KEY + "lost.body"));
                case DRAWN -> {
                    GringottsBilling.refund(player, MoneyFlow.WAGER_STAKE, duel.stake);
                    PlayerFeedback.toast(player, NoticeKind.WARN, Component.translatable(KEY + "drawn"),
                            Component.translatable(KEY + "drawn.body"));
                }
            }
        }
        if (!(duel.warlock.level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 left = duel.warlock.position();
        duel.warlock.discard();
        SettlementNpcEntity npc = SettlementNpcEntity.visitor(level, duel.role, duel.post, duel.facing, null);
        if (npc != null && (StreetPeople.stepBack(npc) || !duel.kept)) {
            level.addFreshEntity(npc);
            if (left.distanceTo(npc.position()) > 2.0) {
                WizardCasting.crack(level, left);
                WizardCasting.crack(level, npc.position());
            }
        }
    }

    private static void say(ServerPlayer player, WagerWarlockEntity warlock, String line) {
        player.sendSystemMessage(Component.translatable("npc.wizards_and_beasts.says", warlock.getDisplayName(),
                Component.translatable(KEY + line)));
    }

    /** His spells stop short of it, but a fall or a burn may be booked to him: he still kills nobody. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSource().getEntity() instanceof WagerWarlockEntity
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
            player.setHealth(1.0f);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Duel duel = DUELS.get(event.getEntity().getUUID());
        if (duel != null && event.getEntity() instanceof ServerPlayer player) {
            settle(player, duel, Outcome.LOST);
        }
    }

    /** A stake still written on somebody who comes in belongs to a duel the server did not live to see settled. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            KnockturnRecord record = player.getData(ModAttachments.KNOCKTURN.get());
            if (record.stake() > 0L && !duelling(player)) {
                GringottsBilling.refund(player, MoneyFlow.WAGER_STAKE, record.stake());
                player.setData(ModAttachments.KNOCKTURN.get(), record.settled());
            }
        }
    }

    /** Runs while everybody is still there, so the money is back before their data is written. */
    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        for (Duel duel : new ArrayList<>(DUELS.values())) {
            settle(event.getServer().getPlayerList().getPlayer(duel.player), duel, Outcome.DRAWN);
        }
    }
}
