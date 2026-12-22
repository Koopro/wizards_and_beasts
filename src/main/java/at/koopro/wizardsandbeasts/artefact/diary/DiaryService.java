package at.koopro.wizardsandbeasts.artefact.diary;

import at.koopro.wizardsandbeasts.chamber.ChamberCharts;
import at.koopro.wizardsandbeasts.corruption.DarkCorruptionService;
import at.koopro.wizardsandbeasts.item.darkartefact.RiddlesDiaryItem;
import at.koopro.wizardsandbeasts.network.trinket.DiaryReplyS2CPayload;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import at.koopro.wizardsandbeasts.treasure.SiteSearch;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Server-side logic for Tom Riddle's Diary. He reads what is written ({@link DiaryTalk}), remembers it on the diary
 * ({@link DiaryMemory}) and answers it; each line deepens the writer's dark corruption, a true answer more than small
 * talk; and once corruption runs high enough the soul fragment seizes control (CoS ch. 13 and 17: Ginny "wrote and
 * wrote", and he grew strong on it).
 */
public final class DiaryService {

    /** Dark corruption gained per line written. */
    private static final float WRITE_GAIN = 9.0f;
    /** Corruption at/above which the next reply becomes a possession takeover. */
    public static final float POSSESS_THRESHOLD = 85.0f;
    /** How long (ticks) a possession holds the writer. */
    public static final int POSSESSION_TICKS = 160;

    /** What a true answer costs on top: he gives nothing away. */
    private static final float CHAMBER_PRICE = 12.0f;
    private static final float BASILISK_PRICE = 8.0f;
    /** Within how many blocks the Chamber counts as underfoot, and as near. */
    private static final double BELOW = 64.0;
    private static final double NEAR = 600.0;
    /** How many different things he says at each tier to a line that is about nothing he knows. */
    private static final int SMALL_TALK = 3;

    private static final String KEY = "diary.wizards_and_beasts.";

    /** What he answers, whether it was a real answer, and what it costs beyond the line itself. */
    private record Answer(Component line, boolean told, float price) {
        static Answer of(Component line) {
            return new Answer(line, true, 0.0f);
        }
    }

    private DiaryService() {}

    public static boolean isSoulIntact(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.SOUL_FRAGMENT_INTACT.get(), true);
    }

    /** Right-click open: bind the diary to the writer if unbound. Returns false if the soul is destroyed. */
    public static boolean tryOpen(ServerPlayer player, ItemStack stack) {
        if (!isSoulIntact(stack)) {
            player.displayClientMessage(Component.translatable(KEY + "ruined")
                    .withStyle(ChatFormatting.DARK_GRAY), true);
            return false;
        }
        Optional<UUID> bound = stack.getOrDefault(ModDataComponents.DIARY_POSSESSING.get(), Optional.empty());
        if (bound.isEmpty()) {
            stack.set(ModDataComponents.DIARY_POSSESSING.get(), Optional.of(player.getUUID()));
        }
        greet(player, stack);
        return true;
    }

    /** Opened again by someone he knows by name: he says so. It costs nothing but nerves. */
    private static void greet(ServerPlayer player, ItemStack diary) {
        DiaryMemory memory = diary.getOrDefault(ModDataComponents.DIARY_MEMORY.get(), DiaryMemory.NOBODY)
                .of(player.getUUID());
        if (!memory.name().isEmpty()) {
            PacketDistributor.sendToPlayer(player, new DiaryReplyS2CPayload(
                    Component.translatable(KEY + "back", memory.name()), tierFor(DarkCorruptionService.get(player)), false));
        }
    }

    /** A line was written. Reads it, answers it, deepens corruption, and may trigger possession. */
    public static void onWrite(ServerPlayer player, String text) {
        ItemStack diary = findDiary(player);
        if (diary.isEmpty() || !isSoulIntact(diary)) {
            return;
        }
        diary.set(ModDataComponents.DIARY_POSSESSING.get(), Optional.of(player.getUUID()));

        DiaryMemory memory = diary.getOrDefault(ModDataComponents.DIARY_MEMORY.get(), DiaryMemory.NOBODY)
                .of(player.getUUID());
        DiaryTalk.Reading reading = DiaryTalk.read(text, memory.last(), othersOnline(player));
        int tier = tierFor(DarkCorruptionService.get(player));
        Answer answer = answer(player, memory, reading, tier);
        diary.set(ModDataComponents.DIARY_MEMORY.get(), memory.after(reading, answer.told()));

        // Through the service, so the vocation's scaling holds here as for every other source.
        float corruption = DarkCorruptionService.accrue(player, WRITE_GAIN + answer.price());
        boolean possess = corruption >= POSSESS_THRESHOLD;
        // A real answer is never swallowed by the possession it brings on: he keeps his word, that time.
        Component line = possess && answer.price() == 0.0f
                ? Component.translatable(KEY + "other.3." + memory.lines() % SMALL_TALK) : answer.line();
        PacketDistributor.sendToPlayer(player, new DiaryReplyS2CPayload(line, tierFor(corruption), possess));

        if (possess) {
            beginPossession(player);
        }
    }

    private static Answer answer(ServerPlayer player, DiaryMemory memory, DiaryTalk.Reading reading, int tier) {
        DiaryTalk.Topic topic = reading.topic();
        Component who = memory.name().isEmpty() ? Component.translatable(KEY + "you") : Component.literal(memory.name());
        return switch (topic) {
            case NAME -> Answer.of(Component.translatable(KEY + (memory.lines() == 0 ? "name" : "name.later"),
                    reading.name()));
            case PERSON -> Answer.of(Component.translatable(KEY + "person." + memory.lines() % 2, reading.name(), who));
            case CHAMBER_WHERE -> tier == 0 ? refusal(topic, who) : whereIsTheChamber(player);
            case BASILISK -> tier < 2 ? refusal(topic, who)
                    : new Answer(Component.translatable(KEY + "basilisk", who), true, BASILISK_PRICE);
            case VOLDEMORT -> tier < 2 ? refusal(topic, who) : Answer.of(line(memory, topic, who));
            case QUESTION -> Answer.of(Component.translatable(KEY + "question." + tier, who));
            case OTHER -> Answer.of(Component.translatable(KEY + "other." + tier + "." + memory.lines() % SMALL_TALK, who));
            default -> Answer.of(line(memory, topic, who));
        };
    }

    private static Component line(DiaryMemory memory, DiaryTalk.Topic topic, Component who) {
        return Component.translatable(KEY + topic.id() + (memory.knows(topic) ? ".again" : ""), who);
    }

    private static Answer refusal(DiaryTalk.Topic topic, Component who) {
        return new Answer(Component.translatable(KEY + topic.id() + ".early", who), false, 0.0f);
    }

    /** The true way to the nearest Chamber whose basilisk lives, as the Serpent Chart finds it. */
    private static Answer whereIsTheChamber(ServerPlayer player) {
        SiteSearch.Site site = ChamberCharts.nearest(player);
        if (site == null) {
            return new Answer(Component.translatable(KEY + "chamber_where.none"), false, 0.0f);
        }
        double dx = site.locateX() - player.getX();
        double dz = site.locateZ() - player.getZ();
        double away = Math.sqrt(dx * dx + dz * dz);
        Component way = Component.translatable(KEY + "way." + DiaryTalk.compass(dx, dz));
        String key = away <= BELOW ? "chamber_where.below" : away <= NEAR ? "chamber_where.near" : "chamber_where.far";
        return new Answer(Component.translatable(KEY + key, way), true, CHAMBER_PRICE);
    }

    private static List<String> othersOnline(ServerPlayer player) {
        return player.level().getServer().getPlayerList().getPlayers().stream()
                .filter(other -> other != player)
                .map(other -> other.getGameProfile().name())
                .toList();
    }

    private static void beginPossession(ServerPlayer player) {
        int d = POSSESSION_TICKS;
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, d, 0, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, d, 1, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, d, 2, false, false, true));
        player.hurt(player.damageSources().magic(), 2.0f);
    }

    /** How plainly he speaks at this much corruption: 0 curious, 1 probing, 2 leaning on you, 3 in control. */
    public static int tierFor(float corruption) {
        if (corruption >= POSSESS_THRESHOLD) return 3;
        if (corruption >= 60f) return 2;
        if (corruption >= 30f) return 1;
        return 0;
    }

    private static ItemStack findDiary(ServerPlayer player) {
        ItemStack main = player.getItemInHand(InteractionHand.MAIN_HAND);
        if (main.getItem() instanceof RiddlesDiaryItem) {
            return main;
        }
        ItemStack off = player.getItemInHand(InteractionHand.OFF_HAND);
        if (off.getItem() instanceof RiddlesDiaryItem) {
            return off;
        }
        return ItemStack.EMPTY;
    }
}
