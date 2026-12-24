package at.koopro.wizardsandbeasts.settlement.road;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.currency.billing.GringottsBilling;
import at.koopro.wizardsandbeasts.currency.billing.MoneyFlow;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.entity.wizard.AurorEntity;
import at.koopro.wizardsandbeasts.entity.wizard.WizardCasting;
import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.location.LocationService;
import at.koopro.wizardsandbeasts.ministry.MinistryRecords;
import at.koopro.wizardsandbeasts.ministry.law.MagicalOffence;
import at.koopro.wizardsandbeasts.ministry.law.TraceService;
import at.koopro.wizardsandbeasts.ministry.licence.MinistryLicenceTags;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.road.Road.Cell;
import at.koopro.wizardsandbeasts.settlement.street.Shifts;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The man in a stolen cloak: one of the people on the road ({@link Road#ESCAPEE}), out of Azkaban and meaning to stay out.
 * He has no wand and fights nobody. He keeps his distance until he is shown food or somebody keeps still, and then he can
 * be helped or handed in; after either he is gone, and that player meets none for seven days.
 *
 * <p>He is not Sirius Black, who swam (Prisoner of Azkaban, ch. 19), and is guilty of something: he does not say of what.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class Escapee {

    static final String KEY = "traveller.wizards_and_beasts.escapee.";
    /** He is looked after this often, in ticks. */
    static final int LOOK_TICKS = 5;
    /** From here he takes notice of somebody, nearer than this he backs off, and this near he comes to somebody he trusts. */
    private static final double NOTICES = 14.0;
    private static final double SHY = 7.0;
    private static final double TRUSTS = 2.5;
    /** Somebody who has not moved for this long is no danger. */
    static final int STILL_TICKS = 40;
    /** Bound or stunned, he lies there this long until they come for him. */
    static final int HELD_TICKS = 60;
    /** What the Ministry pays: two Galleons, and up to a third. */
    static final long REWARD = 2 * CurrencyHelper.KNUTS_PER_GALLEON;
    static final long REWARD_MORE = CurrencyHelper.KNUTS_PER_GALLEON;
    /** How far an official's eyes reach. */
    private static final double EYES = 32.0;

    private record Stand(Vec3 where, int since) {}

    private static final Map<UUID, Stand> STILL = new HashMap<>();
    /** Those who are held, and since when. */
    private static final Map<SettlementNpcEntity, Integer> HELD = new HashMap<>();
    private static @Nullable UUID startled;

    private Escapee() {}

    /** Whether anybody can be out of Azkaban at all. */
    public static boolean about() {
        return ModuleManager.isEnabled(Module.AZKABAN) && ModuleManager.isEnabled(Module.MINISTRY);
    }

    public static boolean is(SettlementNpcEntity npc) {
        return npc.isVisitor() && npc.roleId().equals(WizardsAndBeastsMod.MODID + ":" + Road.ESCAPEE);
    }

    static long day(ServerPlayer player) {
        return player.level().getServer().overworld().getGameTime() / 24000L;
    }

    /** How many days until {@code player} may meet one again; 0 for now. */
    public static int wait(ServerPlayer player) {
        return player.getData(ModAttachments.TRAVELLER.get()).escapeeWait(day(player));
    }

    private static void met(ServerPlayer player) {
        player.setData(ModAttachments.TRAVELLER.get(), player.getData(ModAttachments.TRAVELLER.get()).met(day(player)));
    }

    // ---- how he carries himself

    /** One look at every escapee there is among {@code people}. */
    public static void look(ServerLevel level, List<SettlementNpcEntity> people) {
        int now = level.getServer().getTickCount();
        for (Iterator<Map.Entry<SettlementNpcEntity, Integer>> held = HELD.entrySet().iterator(); held.hasNext(); ) {
            Map.Entry<SettlementNpcEntity, Integer> one = held.next();
            if (one.getKey().isRemoved() || now - one.getValue() >= HELD_TICKS) {
                held.remove();
                if (!one.getKey().isRemoved()) { // they have come for him, and are gone again with him
                    Travellers.struck(level, one.getKey());
                    WizardCasting.crack(level, one.getKey().position());
                    one.getKey().discard();
                }
            }
        }
        for (SettlementNpcEntity npc : people) {
            if (!is(npc)) {
                continue;
            }
            if (HELD.containsKey(npc)) {
                npc.heed(LOOK_TICKS * 2);
                npc.getNavigation().stop();
                continue;
            }
            ServerPlayer near = null;
            for (ServerPlayer player : level.players()) {
                Stand stand = STILL.get(player.getUUID());
                if (stand == null || stand.where().distanceToSqr(player.position()) > 0.01) {
                    STILL.put(player.getUUID(), new Stand(player.position(), now));
                }
                if (!player.isSpectator() && player.distanceTo(npc) < NOTICES && (near == null || npc.distanceTo(player) < npc.distanceTo(near))) {
                    near = player;
                }
            }
            if (near != null) {
                mind(npc, near, now - STILL.get(near.getUUID()).since() >= STILL_TICKS);
            }
        }
    }

    private static void mind(SettlementNpcEntity npc, ServerPlayer player, boolean still) {
        if (!npc.getUUID().equals(startled)) {
            startled = npc.getUUID();
            npc.getJumpControl().jump();
            npc.say(player, Component.translatable(KEY + "startled"));
        }
        npc.heed(LOOK_TICKS * 2);
        npc.getLookControl().setLookAt(player);
        double off = npc.distanceTo(player);
        if (still || food(player.getMainHandItem()) || food(player.getOffhandItem())) {
            if (still && off > TRUSTS) { // he comes himself, to somebody who does not
                npc.getNavigation().moveTo(player, 0.7);
            } else {
                npc.getNavigation().stop();
            }
        } else if (off < SHY) {
            Vec3 away = npc.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
            away = away.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
            // Straight back; and past the player's shoulder when there is no ground behind him.
            for (float turn : new float[]{0.0f, 0.9f, -0.9f, 1.8f, -1.8f}) {
                Vec3 to = npc.position().add(away.yRot(turn).scale(SHY));
                if (npc.getNavigation().moveTo(to.x, to.y, to.z, 1.3)) {
                    break;
                }
            }
        } else {
            npc.getNavigation().stop();
        }
    }

    /** Whether somebody has him already. */
    static boolean held(SettlementNpcEntity npc) {
        return HELD.containsKey(npc);
    }

    static boolean food(ItemStack stack) {
        return stack.has(DataComponents.FOOD) && stack.getRarity() == Rarity.COMMON && !stack.isEnchanted();
    }

    // ---- handed in

    /** Struck by hand or steel he runs, and there is nothing to be had for it. */
    public static void runs(ServerLevel level, SettlementNpcEntity npc) {
        level.sendParticles(ParticleTypes.POOF, npc.getX(), npc.getY() + 0.8, npc.getZ(), 14, 0.3, 0.5, 0.3, 0.02);
        level.playSound(null, npc.blockPosition(), SoundEvents.GRASS_BREAK, SoundSource.NEUTRAL, 1.0f, 0.8f);
    }

    /** A stunning or a binding spell takes hold of him. */
    @SubscribeEvent
    static void onEffect(MobEffectEvent.Added event) {
        if (event.getEntity() instanceof SettlementNpcEntity npc && is(npc) && event.getEffectSource() instanceof ServerPlayer player
                && (event.getEffectInstance().is(ModEffects.STUPEFY) || event.getEffectInstance().is(ModEffects.PETRIFICUS_TOTALUS))) {
            taken(npc, player);
        }
    }

    /** {@code player} has him: stunned, bound or thrown down by a Disarming Charm. The Ministry comes and pays. */
    public static void taken(SettlementNpcEntity npc, ServerPlayer player) {
        ServerLevel level = player.level();
        if (npc.isRemoved() || HELD.putIfAbsent(npc, level.getServer().getTickCount()) != null) {
            return;
        }
        npc.getNavigation().stop();
        npc.say(player, Component.translatable(KEY + "taken"));
        if (wait(player) > 0 || !about()) {
            return;
        }
        met(player);
        Cell cell = Cell.of(npc.blockPosition());
        long pay = REWARD + Road.random(level.getServer().overworld().getSeed(), cell, Shifts.now(level.getServer()), 48)
                .nextLong(REWARD_MORE + 1);
        boolean paid = LocationService.Use.billed() && GringottsBilling.credit(player, MoneyFlow.MINISTRY_BOUNTY, pay);
        MinistryRecords.mutate(player, record -> record.withConductAdjusted(1));
        PlayerFeedback.toast(player, NoticeKind.SUCCESS, Component.translatable(KEY + "reward.title"),
                paid ? Component.translatable(KEY + "reward.paid", CurrencyHelper.formatFromKnuts(pay))
                        : Component.translatable(KEY + "reward.thanks"));
    }

    // ---- helped

    /** Whoever of the Ministry's sees {@code player} now, or null. */
    static @Nullable LivingEntity eyes(ServerPlayer player) {
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(EYES), one ->
                        one.isAlive() && !one.isSleeping() && official(one) && one.distanceTo(player) <= EYES && one.hasLineOfSight(player))
                .stream().findFirst().orElse(null);
    }

    private static boolean official(LivingEntity one) {
        return one instanceof AurorEntity || one.getType().is(MinistryLicenceTags.MINISTRY_OFFICIALS)
                || one instanceof SettlementNpcEntity npc && npc.roleId().startsWith(WizardsAndBeastsMod.MODID + ":ministry_");
    }

    /**
     * He has been helped, and goes. Seen by an official, what the player has from him goes on file as what it is: goods out
     * of a thief's hiding place.
     */
    static void helped(SettlementNpcEntity npc, ServerPlayer player) {
        met(player);
        LivingEntity seen = eyes(player);
        if (seen != null && TraceService.isActive()) {
            TraceService.report(player, MagicalOffence.HANDLING_STOLEN_GOODS);
            PlayerFeedback.toast(player, NoticeKind.FAIL, Component.translatable(KEY + "seen.title"),
                    Component.translatable(KEY + "seen.body", seen.getDisplayName()));
        }
        ServerLevel level = player.level();
        Travellers.struck(level, npc);
        runs(level, npc);
        npc.discard();
    }

    static void clear() {
        STILL.clear();
        HELD.clear();
        startled = null;
    }
}
