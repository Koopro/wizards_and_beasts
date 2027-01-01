package at.koopro.wizardsandbeasts.artefact.portrait;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSentences;
import at.koopro.wizardsandbeasts.diagon.DiagonAlley;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.ministry.building.MinistryBuilding;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The wizarding portraits, kept alive on the server. They are vanilla paintings of our variants, so every one that
 * already hangs in a world wakes up too; what they do and know is attached to the painting.
 *
 * <p>They see who goes by, sleep at night, grumble at a light, call on each other and pass on what they saw, and one
 * that was given a password guards the wall behind it. A portrait nobody is near does nothing at all.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class Portraits {

    private static final int BEAT = 10;
    private static final double WATCHED = 32.0;
    private static final double SEES = 7.0;
    private static final double HEARS = 6.0;
    private static final double CALLS_ON = 24.0;
    /** One in so many beats a sitter with company near sets out to call on another: every two minutes or so. */
    private static final int CALLS = 220;
    private static final int STAYS_OPEN = 80;
    private static final int ASKING = 600;
    private static final int LONGEST_WORD = 40;

    private static final Map<Level, Set<Painting>> HUNG = new WeakHashMap<>();
    /** Who has been asked for a new password, by which portrait and until when. */
    private static final Map<UUID, Asked> ASKED = new HashMap<>();

    private record Asked(UUID portrait, long until) {}

    private Portraits() {}

    public static PortraitLife life(Painting portrait) {
        return portrait.getExistingData(ModAttachments.PORTRAIT_LIFE).orElse(PortraitLife.STILL);
    }

    public static PortraitMind mind(Painting portrait) {
        return portrait.getExistingData(ModAttachments.PORTRAIT_MIND).orElse(PortraitMind.EMPTY);
    }

    static void live(Painting portrait, PortraitLife life) {
        portrait.setData(ModAttachments.PORTRAIT_LIFE, life);
    }

    static void think(Painting portrait, PortraitMind mind) {
        portrait.setData(ModAttachments.PORTRAIT_MIND, mind);
    }

    // -- the day on the wall ------------------------------------------------------------------------------------------

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Painting painting) {
            HUNG.computeIfAbsent(event.getLevel(), level -> new LinkedHashSet<>()).add(painting);
        }
    }

    @SubscribeEvent
    static void onLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Painting painting) {
            Set<Painting> hung = HUNG.get(event.getLevel());
            if (hung != null) {
                hung.remove(painting);
            }
        }
    }

    @SubscribeEvent
    static void onStopped(ServerStoppedEvent event) {
        HUNG.clear();
        ASKED.clear();
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % BEAT == 0 && !level.players().isEmpty()) {
            for (Painting portrait : List.copyOf(hung(level))) {
                Sitter sitter = Sitter.of(portrait);
                if (sitter != null && level.hasNearbyAlivePlayer(portrait.getX(), portrait.getY(), portrait.getZ(), WATCHED)) {
                    beat(level, portrait, sitter);
                }
            }
        }
    }

    private static Collection<Painting> hung(Level level) {
        return HUNG.getOrDefault(level, Set.of());
    }

    /** One beat of a portrait's life, public to the game tests. */
    public static void beat(ServerLevel level, Painting portrait, Sitter sitter) {
        long now = level.getGameTime();
        RandomSource random = level.getRandom();
        PortraitLife life = life(portrait);
        if (life.away().isPresent() && now > life.away().get().over()) {
            life = life.withAway(Optional.empty());
            live(portrait, life);
        }
        if (life.guest().isPresent() && now > life.guest().get().over()) {
            life = life.withGuest(Optional.empty());
            live(portrait, life);
        }
        if (life.isOpen()) {
            holdOpen(level, portrait, life);
            return;
        }
        if (!life.atHome(now)) {
            return;
        }
        if (life.asleep(now, level.getDayTime())) {
            if (!complainOfLight(level, portrait, sitter, life) && random.nextInt(26) == 0) {
                sound(portrait, ModSounds.PORTRAIT_SNORE.get(), sitter, 0.35f);
            }
            return;
        }
        watch(level, portrait, now);
        if (life.guest().isPresent() && life.guest().get().together(now)) {
            gossip(level, portrait, sitter, life.guest().get(), now, random);
        } else if (random.nextInt(CALLS) == 0) {
            callOnSomebody(level, portrait, sitter, random);
        }
    }

    /** Whoever is in sight is remembered: people by name, and anything that means harm by its kind. */
    private static void watch(ServerLevel level, Painting portrait, long now) {
        PortraitMind before = mind(portrait);
        PortraitMind mind = before;
        for (ServerPlayer player : level.players()) {
            if (sees(portrait, player)) {
                mind = mind.seen(new PortraitMind.Passer(player.getUUID(), player.getDisplayName().copy(), now, false));
            }
        }
        if (now % (BEAT * 4) == 0) {
            for (LivingEntity beast : level.getEntitiesOfClass(LivingEntity.class, portrait.getBoundingBox().inflate(SEES),
                    entity -> entity instanceof Enemy && sees(portrait, entity))) {
                UUID kind = UUID.nameUUIDFromBytes(beast.getType().getDescriptionId().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                mind = mind.seen(new PortraitMind.Passer(kind, beast.getType().getDescription(), now, false));
            }
        }
        if (mind != before) {
            think(portrait, mind);
        }
    }

    /** In front of the canvas, near, lit by no cloak, and with nothing in between. */
    public static boolean sees(Painting portrait, LivingEntity somebody) {
        Vec3 from = portrait.getBoundingBox().getCenter().add(portrait.getDirection().getUnitVec3().scale(0.1));
        Vec3 to = somebody.getEyePosition();
        return !somebody.isSpectator() && !somebody.isInvisible() && from.distanceToSqr(to) < SEES * SEES
                && to.subtract(from).dot(portrait.getDirection().getUnitVec3()) > 0
                && somebody.level().clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, portrait))
                .getType() == HitResult.Type.MISS;
    }

    private static boolean complainOfLight(ServerLevel level, Painting portrait, Sitter sitter, PortraitLife life) {
        for (ServerPlayer player : level.players()) {
            if (player.hasEffect(ModEffects.LUMOS_FIELD) && sees(portrait, player)) {
                live(portrait, life.talking(level.getGameTime() + 60).awake(level.getGameTime() + 600));
                say(portrait, sitter, player, line("light." + level.getRandom().nextInt(3)));
                sound(portrait, ModSounds.PORTRAIT_MURMUR.get(), sitter, 0.8f);
                return true;
            }
        }
        return false;
    }

    // -- calling on each other ----------------------------------------------------------------------------------------

    private static void callOnSomebody(ServerLevel level, Painting portrait, Sitter sitter, RandomSource random) {
        List<Painting> others = new ArrayList<>();
        for (Painting other : hung(level)) {
            if (canCall(portrait, other)) {
                others.add(other);
            }
        }
        if (!others.isEmpty()) {
            call(level, portrait, sitter, others.get(random.nextInt(others.size())), 320 + random.nextInt(360));
        }
    }

    /** Guards keep their post; anyone else may leave if the other is in, awake and without company. */
    public static boolean canCall(Painting portrait, Painting other) {
        Level level = portrait.level();
        long now = level.getGameTime();
        PortraitLife mine = life(portrait);
        PortraitLife theirs = life(other);
        return other != portrait && Sitter.of(other) != null && !other.isRemoved()
                && other.distanceToSqr(portrait) < CALLS_ON * CALLS_ON
                && mind(portrait).watchword().isEmpty() && mine.away().isEmpty() && mine.guest().isEmpty()
                && now > mine.talksUntil() && theirs.away().isEmpty() && theirs.guest().isEmpty() && !theirs.isOpen()
                && !theirs.asleep(now, level.getDayTime());
    }

    public static void call(ServerLevel level, Painting portrait, Sitter sitter, Painting host, int stay) {
        long leaves = level.getGameTime();
        long arrives = leaves + PortraitVisit.WALK + Math.min(160, (long) (Math.sqrt(host.distanceToSqr(portrait)) * 7));
        PortraitVisit visit = new PortraitVisit(sitter, portrait.getUUID(), host.getUUID(), leaves, arrives, arrives + stay,
                sideTowards(portrait, host), sideTowards(host, portrait));
        live(portrait, life(portrait).withAway(Optional.of(visit)));
        live(host, life(host).withGuest(Optional.of(visit)).awake(visit.over()));
    }

    /** On which side of {@code from}, as one sees it standing before it, {@code to} hangs: -1 left, 1 right. */
    private static int sideTowards(Painting from, Painting to) {
        Vec3 right = from.getDirection().getCounterClockWise().getUnitVec3();
        return to.position().subtract(from.position()).dot(right) >= 0 ? 1 : -1;
    }

    private static void gossip(ServerLevel level, Painting portrait, Sitter sitter, PortraitVisit visit, long now, RandomSource random) {
        if (now < visit.arrives() + PortraitVisit.WALK + BEAT && level.getEntity(visit.home()) instanceof Painting home) {
            PortraitMind mine = mind(portrait);
            PortraitMind theirs = mind(home);
            think(portrait, mine.hearing(theirs));
            think(home, theirs.hearing(mine));
        }
        if (random.nextInt(7) == 0) {
            sound(portrait, ModSounds.PORTRAIT_MURMUR.get(), random.nextBoolean() ? sitter : visit.sitter(), 0.3f);
        }
    }

    // -- talking to one -----------------------------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onUse(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Painting portrait) || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Sitter sitter = Sitter.of(portrait);
        if (sitter == null || event.getEntity().isSpectator()) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getEntity() instanceof ServerPlayer player) {
            speakTo(portrait, sitter, player);
        }
    }

    /** What happens when somebody turns to a portrait. */
    public static void speakTo(Painting portrait, Sitter sitter, ServerPlayer player) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        PortraitLife life = life(portrait);
        PortraitMind mind = mind(portrait);
        if (!life.atHome(now)) {
            player.displayClientMessage(Component.translatable("portrait.wizards_and_beasts.out", name(sitter)), true);
            return;
        }
        if (life.isOpen()) {
            return;
        }
        String key;
        Object[] with = {};
        if (player.isShiftKeyDown()) {
            key = askForWord(portrait, mind, player, now);
        } else if (life.asleep(now, level.getDayTime())) {
            key = "woken." + level.getRandom().nextInt(3);
        } else if (player.isInvisible()) {
            key = "nobody";
        } else if (mind.watchword().isPresent()) {
            key = "password";
        } else {
            Optional<PortraitMind.Passer> seen = level.getRandom().nextInt(5) < 3 ? news(mind, player, now) : Optional.empty();
            if (seen.isPresent()) {
                key = (seen.get().told() ? "told." : "seen.") + when(now - seen.get().at());
                with = new Object[] {seen.get().name()};
            } else {
                key = sitter.getSerializedName() + "." + level.getRandom().nextInt(4);
            }
        }
        live(portrait, life.talking(now + 50).awake(now + 400));
        say(portrait, sitter, player, line(key, with));
        sound(portrait, ModSounds.PORTRAIT_MURMUR.get(), sitter, 0.7f);
    }

    /** The last one by, other than who is asking. */
    private static Optional<PortraitMind.Passer> news(PortraitMind mind, Player asker, long now) {
        return mind.passers().stream().filter(p -> !p.who().equals(asker.getUUID()) && now - p.at() < 72_000L).findFirst();
    }

    private static String when(long ago) {
        return ago < 1_200 ? "now" : ago < 8_000 ? "while" : ago < 24_000 ? "today" : "before";
    }

    // -- passwords ----------------------------------------------------------------------------------------------------

    /** Crouching before a portrait, its owner gives it a password by saying it aloud. Returns what the portrait answers. */
    private static String askForWord(Painting portrait, PortraitMind mind, ServerPlayer player, long now) {
        if (mind.watchword().isPresent() && !mind.watchword().get().setter().equals(player.getUUID()) && !player.isCreative()) {
            return "password";
        }
        if (!mayRework(player, portrait.blockPosition())) {
            return "refuse";
        }
        if (PortraitHole.behind(portrait) == null) {
            return "wall";
        }
        ASKED.put(player.getUUID(), new Asked(portrait.getUUID(), now + ASKING));
        return mind.watchword().isPresent() ? "ask_new" : "ask";
    }

    /** The Ministry, the Alley and a prison cell keep their walls. */
    private static boolean mayRework(ServerPlayer player, BlockPos pos) {
        return player.isCreative() || player.mayBuild() && player.level().mayInteract(player, pos)
                && !player.level().dimension().equals(DiagonAlley.LEVEL)
                && !player.level().dimension().equals(MinistryBuilding.LEVEL) && !AzkabanSentences.inCustody(player);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onChat(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        if (player.level().getServer().isSameThread() && hear(player, event.getRawText())) {
            event.setCanceled(true);
        }
    }

    /**
     * A line said aloud: the new password a portrait is waiting for, or the one that opens a portrait close by. Either
     * is for the portrait and whoever stands near, not for the whole world.
     *
     * @return whether a portrait took it
     */
    public static boolean hear(ServerPlayer player, String said) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        Asked asked = ASKED.remove(player.getUUID());
        if (asked != null && now <= asked.until() && level.getEntity(asked.portrait()) instanceof Painting portrait
                && Sitter.of(portrait) instanceof Sitter sitter && portrait.distanceToSqr(player) < 100) {
            String word = said.strip();
            boolean none = PortraitMind.plain(word).isEmpty() || PortraitMind.plain(word).equals("none");
            think(portrait, mind(portrait).guarding(none ? Optional.empty()
                    : Optional.of(new PortraitMind.Watchword(word.substring(0, Math.min(word.length(), LONGEST_WORD)), player.getUUID()))));
            live(portrait, life(portrait).talking(now + 50));
            say(portrait, sitter, player, none ? line("word_off") : line("word_set", word));
            sound(portrait, ModSounds.PORTRAIT_MURMUR.get(), sitter, 0.7f);
            return true;
        }
        for (Painting portrait : hung(level)) {
            Sitter sitter = Sitter.of(portrait);
            if (sitter == null || portrait.distanceToSqr(player) > HEARS * HEARS) {
                continue;
            }
            Optional<PortraitMind.Watchword> word = mind(portrait).watchword();
            if (word.isPresent() && word.get().isSaidIn(said) && !life(portrait).isOpen() && open(level, portrait)) {
                say(portrait, sitter, player, line("open." + level.getRandom().nextInt(3)));
                Component overheard = Component.translatable("portrait.wizards_and_beasts.overheard", player.getDisplayName(), said);
                for (ServerPlayer near : level.players()) {
                    if (near.distanceToSqr(player) < 100) {
                        near.sendSystemMessage(overheard);
                    }
                }
                return true;
            }
        }
        return false;
    }

    /** From within nobody is asked for a password: a push at the wall behind the picture is enough. */
    @SubscribeEvent
    static void onPush(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND
                || !player.getMainHandItem().isEmpty() || player.isShiftKeyDown()) {
            return;
        }
        if (push(player, event.getPos())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    public static boolean push(ServerPlayer player, BlockPos wall) {
        ServerLevel level = player.level();
        for (Painting portrait : hung(level)) {
            if (portrait.distanceToSqr(Vec3.atCenterOf(wall)) > 36 || mind(portrait).watchword().isEmpty() || life(portrait).isOpen()) {
                continue;
            }
            Direction facing = portrait.getDirection();
            boolean behind = player.position().subtract(portrait.position()).dot(facing.getUnitVec3()) < 0;
            PortraitHole hole = behind ? PortraitHole.behind(portrait) : null;
            if (hole != null && hole.blocks().contains(wall)) {
                return open(level, portrait);
            }
        }
        return false;
    }

    /** Swings the portrait open and parts the wall behind it. */
    public static boolean open(ServerLevel level, Painting portrait) {
        PortraitHole hole = PortraitHole.behind(portrait);
        if (hole == null) {
            return false;
        }
        long now = level.getGameTime();
        live(portrait, life(portrait).opened(now));
        hole.open(level, now + STAYS_OPEN + PortraitLife.SWING);
        portrait.playSound(ModSounds.PORTRAIT_SWING.get(), 0.9f, 1.0f);
        return true;
    }

    private static void holdOpen(ServerLevel level, Painting portrait, PortraitLife life) {
        long now = level.getGameTime();
        PortraitHole hole = PortraitHole.behind(portrait);
        boolean due = now >= life.openedAt() + STAYS_OPEN;
        if (due && (hole == null || hole.isClear(level))) {
            live(portrait, life.closed(now));
            portrait.playSound(ModSounds.PORTRAIT_SWING.get(), 0.9f, 0.86f);
            if (hole != null) {
                hole.keepUntil(level, now + PortraitLife.SWING);
            }
        } else if (due) {
            hole.keepUntil(level, now + BEAT * 2);
        }
    }

    // -- voice --------------------------------------------------------------------------------------------------------

    private static Component line(String key, Object... with) {
        return Component.translatable("portrait.wizards_and_beasts." + key, with);
    }

    public static Component name(Sitter sitter) {
        return Component.translatable("painting.wizards_and_beasts." + sitter.variant() + ".title");
    }

    private static void say(Painting portrait, Sitter sitter, ServerPlayer player, Component line) {
        player.sendSystemMessage(Component.translatable("npc.wizards_and_beasts.says", name(sitter), line));
    }

    private static void sound(Painting portrait, SoundEvent sound, Sitter sitter, float volume) {
        portrait.level().playSound(null, portrait.getX(), portrait.getY(), portrait.getZ(), sound, SoundSource.NEUTRAL, volume,
                sitter.pitch() * (0.95f + portrait.level().getRandom().nextFloat() * 0.1f));
    }

}
