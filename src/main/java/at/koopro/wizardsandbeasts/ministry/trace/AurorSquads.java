package at.koopro.wizardsandbeasts.ministry.trace;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.entity.wizard.AurorEntity;
import at.koopro.wizardsandbeasts.entity.wizard.WizardCasting;
import at.koopro.wizardsandbeasts.entity.wizard.WizardNpcType;
import at.koopro.wizardsandbeasts.entity.wizard.WizardNpcTypes;
import at.koopro.wizardsandbeasts.ministry.MinistryRecords;
import at.koopro.wizardsandbeasts.ministry.data.PlayerMinistryRecord;
import at.koopro.wizardsandbeasts.ministry.law.WantedLevel;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The Aurors who come in person. A search that finds the wizard sends a squad to them instead of a verdict: they
 * Apparate in, give the wizard a moment to lay down their wand, and then duel to take them alive.
 *
 * <ul>
 *   <li><b>Taken.</b> Stunned, petrified or badly hurt with an Auror beside them for {@link #ARREST_TICKS}, the wizard
 *       is brought before the court as caught.</li>
 *   <li><b>Surrender.</b> Using an empty hand on one of them answers the case, as answering the summons would.</li>
 *   <li><b>Got away.</b> Out of reach, or the whole squad driven off, or {@link #STAY_TICKS} gone: a search that found
 *       nobody, and they look again later.</li>
 * </ul>
 *
 * <p>How many come is the wanted level's {@link WantedLevel#aurorsPerDispatch}, never fewer than one: they come
 * because a case is open, the level only decides in what strength. Squads are not saved. A restart sends the Aurors
 * home, and the case, which is saved, sends them out again.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class AurorSquads {

    /** From arrival to the first spell: time to surrender, or to run. */
    public static final int WARNING_TICKS = 60;
    /** How long the wizard must be down beside an Auror. */
    public static final int ARREST_TICKS = 60;
    /** How long a squad stays on somebody it cannot take. */
    public static final int STAY_TICKS = 2400;
    public static final double ARREST_RADIUS = 5.0;
    /** Farther than this from every Auror, the wizard has got away. */
    public static final double LOSE_RADIUS = 48.0;
    private static final int MAX_SQUAD = 4;
    private static final int INTERVAL_TICKS = 5;

    private static final String KEY = "ministry.wizards_and_beasts.aurors.";

    private static final class Squad {
        final ServerLevel level;
        final List<UUID> aurors;
        final long arrived;
        int downTicks;

        Squad(ServerLevel level, List<UUID> aurors, long arrived) {
            this.level = level;
            this.aurors = aurors;
            this.arrived = arrived;
        }

        List<AurorEntity> standing() {
            List<AurorEntity> standing = new ArrayList<>();
            for (UUID id : aurors) {
                if (level.getEntity(id) instanceof AurorEntity auror && auror.isAlive()) {
                    standing.add(auror);
                }
            }
            return standing;
        }
    }

    private static final Map<UUID, Squad> SQUADS = new HashMap<>();

    private AurorSquads() {}

    /** Whether Aurors are with this wizard right now. */
    public static boolean pursues(UUID wizard) {
        return SQUADS.containsKey(wizard);
    }

    /** How many are sent. A wizard who ignored a summons gets one more. */
    public static int size(WantedLevel wanted, boolean failedToAppear) {
        return Math.min(MAX_SQUAD, Math.max(1, wanted.aurorsPerDispatch()) + (failedToAppear ? 1 : 0));
    }

    /**
     * Sends a squad to a wizard a search has found.
     *
     * @return whether anybody arrived; false when there is nowhere for them to stand
     */
    static boolean dispatch(ServerPlayer wizard, OpenCase open) {
        if (pursues(wizard.getUUID())) {
            return true;
        }
        ServerLevel level = wizard.level();
        PlayerMinistryRecord record = MinistryRecords.get(wizard);
        WantedLevel wanted = WantedLevel.forNotoriety(record.notoriety());
        List<UUID> sent = new ArrayList<>();
        AurorEntity first = null;
        for (int i = size(wanted, open.failedToAppear()); i > 0; i--) {
            AurorEntity auror = apparate(level, wizard, wanted);
            if (auror != null) {
                sent.add(auror.getUUID());
                first = first == null ? auror : first;
            }
        }
        if (first == null) {
            return false;
        }
        SQUADS.put(wizard.getUUID(), new Squad(level, sent, MinistryTrace.now(level.getServer())));
        wizard.sendSystemMessage(Component.translatable(KEY + "arrive", first.getDisplayName()));
        wizard.sendSystemMessage(Component.translatable(KEY + "arrive.hint"));
        return true;
    }

    private static @Nullable AurorEntity apparate(ServerLevel level, ServerPlayer wizard, WantedLevel wanted) {
        AurorEntity auror = ModEntities.AUROR.get().create(level, EntitySpawnReason.EVENT);
        if (auror == null) {
            return null;
        }
        Vec3 at = WizardCasting.standingSpot(level, wizard.position(), 7.0, 12.0, auror);
        if (at == null) {
            // A cellar or a tunnel: right beside them, then.
            at = WizardCasting.standingSpot(level, wizard.position(), 1.0, 5.0, auror);
        }
        if (at == null) {
            return null;
        }
        auror.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        auror.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, wizard.getEyePosition());
        Identifier kind = WizardNpcTypes.draw(level.getRandom(), WizardNpcType.Side.AUROR, wanted.ordinal());
        if (kind != null) {
            auror.become(kind);
        }
        auror.finalizeSpawn(level, level.getCurrentDifficultyAt(auror.blockPosition()), EntitySpawnReason.EVENT, null);
        auror.sendAfter(wizard.getUUID());
        if (!level.addFreshEntity(auror)) {
            return null;
        }
        WizardCasting.crack(level, at);
        return auror;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!SQUADS.isEmpty() && event.getServer().getTickCount() % INTERVAL_TICKS == 0) {
            tick(event.getServer(), MinistryTrace.now(event.getServer()));
        }
    }

    private static void tick(MinecraftServer server, long now) {
        // A copy: an arrest closes the case and takes the squad off the list.
        for (Map.Entry<UUID, Squad> entry : List.copyOf(SQUADS.entrySet())) {
            step(server, entry.getKey(), entry.getValue(), now);
        }
    }

    private static void step(MinecraftServer server, UUID id, Squad squad, long now) {
        MinistryCaseData data = MinistryCaseData.get(server);
        Optional<OpenCase> open = data.dossier(id).openCase()
                .filter(theirs -> theirs.stage() == CaseStage.AURORS_ASSIGNED);
        List<AurorEntity> aurors = squad.standing();
        if (open.isEmpty()) {
            // Heard, settled, or struck off: nothing left to come for.
            withdraw(id, squad, aurors);
            return;
        }
        ServerPlayer wizard = server.getPlayerList().getPlayer(id);
        if (aurors.isEmpty() || wizard == null || !wizard.isAlive() || wizard.level() != squad.level
                || now - squad.arrived > STAY_TICKS || !near(aurors, wizard, LOSE_RADIUS)) {
            withdraw(id, squad, aurors);
            data.putDossier(id, data.dossier(id).withOpenCase(
                    Optional.of(CaseRules.afterFruitlessSearch(open.get(), now))));
            if (wizard != null) {
                wizard.sendSystemMessage(Component.translatable(KEY + (aurors.isEmpty() ? "driven_off" : "lost")));
            }
            return;
        }
        boolean warned = now - squad.arrived >= WARNING_TICKS;
        for (AurorEntity auror : aurors) {
            // A stunned Auror forgets whom they were after; the squad does not.
            if (auror.getTarget() == null && warned && !auror.incapacitated() && wizard.canBeSeenAsEnemy()) {
                auror.setTarget(wizard);
            } else if (!warned) {
                auror.getLookControl().setLookAt(wizard);
            }
        }
        boolean held = MinistryCasework.downed(wizard)
                && aurors.stream().anyMatch(auror -> !auror.incapacitated()
                        && auror.distanceToSqr(wizard) <= ARREST_RADIUS * ARREST_RADIUS);
        squad.downTicks = held ? squad.downTicks + INTERVAL_TICKS : 0;
        if (squad.downTicks >= ARREST_TICKS) {
            withdraw(id, squad, aurors);
            MinistryTrace.arrest(server, data, wizard, now);
        }
    }

    private static boolean near(List<AurorEntity> aurors, ServerPlayer wizard, double radius) {
        return aurors.stream().anyMatch(auror -> auror.distanceToSqr(wizard) <= radius * radius);
    }

    private static void withdraw(UUID id, Squad squad, List<AurorEntity> aurors) {
        SQUADS.remove(id);
        for (AurorEntity auror : aurors) {
            auror.leave(squad.level);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SQUADS.clear();
    }
}
