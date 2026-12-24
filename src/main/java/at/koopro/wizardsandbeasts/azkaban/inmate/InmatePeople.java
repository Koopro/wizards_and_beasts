package at.koopro.wizardsandbeasts.azkaban.inmate;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.azkaban.data.AzkabanWorldData;
import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSentences;
import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSite;
import at.koopro.wizardsandbeasts.azkaban.prison.PrisonerState;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.street.Shifts;
import at.koopro.wizardsandbeasts.settlement.street.StreetPeople;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The prisoners of Azkaban in their cells. {@link Inmates} says who sits where; here they come into the world while a
 * player is about the island and leave it when nobody is. They are visitors ({@link StreetPeople}), never saved, so an
 * Azkaban built before there were any has them too, and a player's sentence comes first: a cell given to a player is
 * empty by the time they are in it.
 *
 * <p>Nothing harms them, so no Dementor feels them ({@code DementorAura.canFeedOn}), and no open door lets them out.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class InmatePeople {

    private static final int LOOK_TICKS = 10;
    /** Nobody within this of the island: the cells are empty until somebody comes. */
    private static final double ABOUT = 192.0;
    /** How near an old prisoner's cell somebody has to be locked up to hear them whisper. */
    static final double WHISPER = 12.0;

    /** Closer to the middle of her bars than this, and she can reach. */
    static final double GRASP = 1.5;
    /** From here she comes to the bars. */
    private static final double SEES = 4.0;
    private static final double ARM = 2.8;
    static final int GRAB_PAUSE = 200;
    private static final int GRAB_SLOW = 40;
    private static final float GRAB_HURT = 1.0f;
    /** About every minute and a half she laughs at nothing. */
    private static final int LAUGH_ONE_IN = 180;
    /** Heard sixteen blocks for every whole of volume: two galleries down, and no further. */
    private static final float LAUGH_VOLUME = 1.2f;

    private static final Map<Integer, StreetPeople> CELLS = new HashMap<>();
    /** Where each player stood when they last spoke to a prisoner; whoever has a board open has not moved from there. */
    private static final Map<UUID, Vec3> SPOKE = new HashMap<>();
    private static long lastGrab = Long.MIN_VALUE / 2;

    private InmatePeople() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        // On the test server a prison is a scenario's own; those about prisoners look for themselves.
        if (server.getTickCount() % LOOK_TICKS == 0 && !(server instanceof GameTestServer)) {
            look(server, Shifts.now(server));
        }
    }

    public static boolean open() {
        return ModuleManager.isEnabled(Module.AZKABAN) && ModuleManager.isEnabled(Module.SETTLEMENTS);
    }

    static long seed(MinecraftServer server, AzkabanSite site) {
        return server.overworld().getSeed() ^ site.origin().asLong();
    }

    /** One look at the whole prison. */
    public static void look(MinecraftServer server, long shift) {
        AzkabanSite site = open() ? AzkabanSite.built(server) : null;
        ServerLevel level = server.overworld();
        if (site == null || level.players().stream().noneMatch(player -> player.position().closerThan(site.shaft(), ABOUT))) {
            clear();
            return;
        }
        settle(level, site, shift);
        for (Map.Entry<Integer, StreetPeople> entry : CELLS.entrySet()) {
            for (SettlementNpcEntity npc : entry.getValue().people()) {
                AzkabanSite.Cell cell = site.cell(entry.getKey());
                if (!cell.holds(npc)) { // summoned, pushed or carried: the cell keeps them
                    npc.stopRiding();
                    npc.snapTo(Vec3.atBottomCenterOf(cell.feet()));
                    npc.getNavigation().stop();
                }
                switch (path(npc)) {
                    case Inmates.OLD -> whisper(level, site, entry.getKey(), npc);
                    case Inmates.MAD -> prowl(level, cell, npc);
                    default -> {
                    }
                }
            }
        }
    }

    private static void settle(ServerLevel level, AzkabanSite site, long shift) {
        AzkabanWorldData data = AzkabanWorldData.get(level);
        Map<Integer, String> who = who(level.getServer(), site);
        CELLS.entrySet().removeIf(entry -> {
            boolean gone = !who.containsKey(entry.getKey());
            if (gone) {
                entry.getValue().close();
            }
            return gone;
        });
        who.forEach((number, role) -> {
            AzkabanSite.Cell cell = site.cell(number);
            boolean empty = data.cellTaken(number) || data.pardoned(number, shift);
            StreetPeople people = CELLS.computeIfAbsent(number, any -> new StreetPeople(level, null, 1));
            boolean before = !people.people().isEmpty();
            people.settle(java.util.Collections.singletonList(empty ? null
                    : new StreetPeople.Wanted(role, cell.feet(), cell.yaw(), walk(cell))));
            if (!before && !people.people().isEmpty()) {
                AzkabanSentences.setDoor(level, cell, false);
            }
        });
    }

    /** Who sits in which cell of this prison, whether they are in the world now or not. */
    public static Map<Integer, String> who(MinecraftServer server, AzkabanSite site) {
        return Inmates.draw(seed(server, site), site.cells().stream().map(AzkabanSite.Cell::level).toList());
    }

    /** The cells with one of them in it this shift. */
    public static Set<Integer> held(MinecraftServer server, AzkabanSite site) {
        if (!open()) {
            return Set.of();
        }
        AzkabanWorldData data = AzkabanWorldData.get(server.overworld());
        Set<Integer> held = new HashSet<>(who(server, site).keySet());
        held.removeIf(cell -> data.pardoned(cell, Shifts.now(server)));
        return held;
    }

    /** The floor between the bed and the bars. */
    static BoundingBox walk(AzkabanSite.Cell cell) {
        BlockPos feet = cell.feet();
        BlockPos door = cell.door();
        int across = Integer.signum(door.getZ() - feet.getZ());
        int along = Integer.signum(door.getX() - feet.getX());
        BlockPos last = door.offset(-along, 0, -across);
        return BoundingBox.fromCorners(feet.offset(-across, 0, -along), last.offset(across, 0, along));
    }

    private static String path(SettlementNpcEntity npc) {
        return npc.roleId().substring(npc.roleId().indexOf(':') + 1);
    }

    /** Whether {@code npc} is a prisoner; asked on both sides. */
    public static boolean is(SettlementNpcEntity npc) {
        return Inmates.EVERYBODY.contains(path(npc));
    }

    /** The number of the cell {@code npc} sits in, or -1. */
    public static int cellOf(SettlementNpcEntity npc) {
        for (Map.Entry<Integer, StreetPeople> entry : CELLS.entrySet()) {
            if (entry.getValue().people().contains(npc)) {
                return entry.getKey();
            }
        }
        return -1;
    }

    /** Whoever sits in cell {@code number} now, or null. */
    public static @Nullable SettlementNpcEntity in(int number) {
        StreetPeople people = CELLS.get(number);
        return people == null || people.people().isEmpty() ? null : people.people().getFirst();
    }

    /** Everybody behind bars now. */
    public static List<SettlementNpcEntity> people() {
        return CELLS.values().stream().flatMap(cell -> cell.people().stream()).toList();
    }

    /** A player is put into cell {@code number} this moment: whoever is still in it is not. */
    public static void vacate(int number) {
        StreetPeople people = CELLS.remove(number);
        if (people != null) {
            people.close();
        }
    }

    public static void clear() {
        CELLS.values().forEach(StreetPeople::close);
        CELLS.clear();
        SPOKE.clear();
        lastGrab = Long.MIN_VALUE / 2;
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        clear();
    }

    // ---- through the bars

    /** Bars stop a hand but not a word: a hand put to a cell's bars or door is a word to whoever sits behind them. */
    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        SettlementNpcEntity npc = behind(event.getLevel(), event.getEntity(), event.getPos());
        if (npc != null) {
            if (event.getEntity() instanceof ServerPlayer player) {
                npc.interact(player, InteractionHand.MAIN_HAND);
            }
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    /** The prisoner behind the bars or the door at {@code pos}, for somebody on the other side of them. */
    public static @Nullable SettlementNpcEntity behind(Level level, Player player, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof IronBarsBlock) && !(state.getBlock() instanceof DoorBlock)) {
            return null;
        }
        if (level instanceof ServerLevel server) {
            AzkabanSite site = CELLS.isEmpty() ? null : AzkabanSite.built(server.getServer());
            for (Integer number : site == null ? List.<Integer>of() : List.copyOf(CELLS.keySet())) {
                AzkabanSite.Cell cell = site.cell(number);
                if (bars(cell).contains(Vec3.atCenterOf(pos)) && !cell.holds(player)) {
                    return in(number);
                }
            }
            return null;
        }
        // The client knows no cells. It only has to keep the hand still; the server says who answers.
        return level.getEntitiesOfClass(SettlementNpcEntity.class, new AABB(pos).inflate(6.0, 2.0, 6.0), InmatePeople::is)
                .stream().findFirst().orElse(null);
    }

    /** The barred front of a cell. */
    static AABB bars(AzkabanSite.Cell cell) {
        BlockPos door = cell.door();
        boolean alongX = door.getX() != cell.feet().getX();
        return new AABB(door).expandTowards(0.0, 3.0, 0.0).inflate(alongX ? 0.0 : 1.0, 0.0, alongX ? 1.0 : 0.0);
    }

    /** {@code player} has been given somebody's ear. */
    public static void spokenTo(ServerPlayer player) {
        SPOKE.put(player.getUUID(), player.position());
    }

    /** Struck, they have no wand to go anywhere with: they get as far from the bars as the wall lets them. */
    public static void shrink(SettlementNpcEntity npc, Player from) {
        AzkabanSite site = npc.level().getServer() == null ? null : AzkabanSite.built(npc.level().getServer());
        int number = cellOf(npc);
        if (site != null && number >= 0) {
            Vec3 back = Vec3.atBottomCenterOf(site.cell(number).feet());
            npc.getNavigation().moveTo(back.x, back.y, back.z, 1.2);
        }
        if (from instanceof ServerPlayer player && npc.tickCount % 2 == 0) {
            npc.say(player, Component.translatable(InmateTalk.KEY + "struck." + path(npc)));
        }
    }

    // ---- the old

    private static void whisper(ServerLevel level, AzkabanSite site, int number, SettlementNpcEntity npc) {
        for (ServerPlayer player : level.players()) {
            InmateRecord record = player.getData(ModAttachments.INMATES.get());
            boolean inside = AzkabanSentences.state(player).phase() == PrisonerState.Phase.CELL;
            if (inside && !record.whispered() && player.position().closerThan(npc.position(), WHISPER)) {
                player.setData(ModAttachments.INMATES.get(), record.withWhispered(true));
                npc.say(player, Component.translatable(InmateTalk.KEY + "whisper",
                        InmateTalk.truth(level.getServer(), site, number)));
            }
        }
    }

    // ---- the mad

    private static void prowl(ServerLevel level, AzkabanSite.Cell cell, SettlementNpcEntity npc) {
        AABB bars = bars(cell);
        ServerPlayer near = null;
        double nearest = SEES;
        for (ServerPlayer player : level.players()) {
            double off = Math.sqrt(bars.distanceToSqr(player.position()));
            if (off < nearest && !player.isSpectator() && !player.isCreative() && player.isAlive() && !cell.holds(player)) {
                near = player;
                nearest = off;
            }
        }
        if (near == null) {
            if (level.getRandom().nextInt(LAUGH_ONE_IN) == 0) {
                laugh(level, npc);
            }
            return;
        }
        npc.getNavigation().moveTo(near.getX(), npc.getY(), near.getZ(), 0.9);
        Vec3 spoke = SPOKE.get(near.getUUID());
        if (spoke != null && spoke.distanceToSqr(near.position()) > 0.01) {
            SPOKE.remove(near.getUUID());
            spoke = null;
        }
        long now = level.getGameTime();
        if (spoke == null && nearest + 0.5 < GRASP && now - lastGrab >= GRAB_PAUSE && npc.position().closerThan(near.position(), ARM)) {
            lastGrab = now;
            if (near.getHealth() > GRAB_HURT) { // she wants company, not a corpse
                near.hurtServer(level, level.damageSources().mobAttack(npc), GRAB_HURT);
            }
            near.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, GRAB_SLOW, 1));
            npc.swing(InteractionHand.MAIN_HAND);
            laugh(level, npc);
        }
    }

    private static void laugh(ServerLevel level, SettlementNpcEntity npc) {
        level.playSound(null, npc.getX(), npc.getEyeY(), npc.getZ(), SoundEvents.WITCH_CELEBRATE, SoundSource.NEUTRAL,
                LAUGH_VOLUME, 1.25f + level.getRandom().nextFloat() * 0.15f);
    }
}
