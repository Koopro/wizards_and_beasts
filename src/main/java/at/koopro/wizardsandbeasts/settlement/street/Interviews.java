package at.koopro.wizardsandbeasts.settlement.street;

import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.prophet.DailyProphet;
import at.koopro.wizardsandbeasts.prophet.ProphetNews;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.standing.StandingAxis;
import at.koopro.wizardsandbeasts.standing.StandingService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The reporter in the street. Asked once a day, printed with the next shift: a modest answer reads well, a boast reads as
 * she likes. The acid green robes and the quill that writes by itself are Rita Skeeter's (Goblet of Fire ch. 18); this is a
 * colleague of hers.
 */
@NullMarked
public final class Interviews {

    static final int QUESTIONS = 3;
    static final float MODEST = 0.5f;
    static final float BOAST = 1.5f;
    private static final String KEY = "street.wizards_and_beasts.interview.";

    private Interviews() {}

    /** Which question she has for {@code player} on {@code day}. */
    static int question(ServerPlayer player, long day) {
        return Shifts.random(player.getUUID().getLeastSignificantBits(), day, 40).nextInt(QUESTIONS);
    }

    static Component answer(int question, boolean boast) {
        return Component.translatable(KEY + question + (boast ? ".boast" : ".modest"));
    }

    static Component asked(int question) {
        return Component.translatable(KEY + question + ".question");
    }

    /** Prints {@code player}'s interview once the shift it was given in is over. */
    static void print(ServerPlayer player, long shift) {
        StreetRecord record = player.getData(ModAttachments.STREET.get());
        StreetRecord.Article article = record.article().orElse(null);
        if (article == null || article.outcome() != StreetRecord.Outcome.UNPRINTED || article.shift() == shift) {
            return;
        }
        boolean kind = !article.boast()
                || Shifts.random(player.getUUID().getLeastSignificantBits(), article.shift(), 41).nextBoolean();
        StreetRecord.Article printed = article.printed(kind ? StreetRecord.Outcome.KIND : StreetRecord.Outcome.CRUEL);
        player.setData(ModAttachments.STREET.get(), record.printed(printed));
        if (kind) {
            fame(player, article.boast() ? BOAST : MODEST);
        } else {
            StandingService.adjust(player, StandingAxis.PUBLIC, -BOAST);
        }
        MinecraftServer server = player.level().getServer();
        ProphetNews.get(server).report(DailyProphet.day(server), "prophet.wizards_and_beasts.story.interview."
                + reading(printed), player.getGameProfile().name());
        PlayerFeedback.toast(player, kind ? NoticeKind.DISCOVERY : NoticeKind.WARN, Component.translatable(KEY + "printed"),
                Component.translatable(KEY + "printed." + reading(printed)));
    }

    /** Public standing the street gives, as far as today's share allows. */
    static void fame(ServerPlayer player, float wanted) {
        StreetRecord record = player.getData(ModAttachments.STREET.get());
        long day = day(player);
        float given = record.fameLeft(day, wanted);
        if (given > 0.0f) {
            player.setData(ModAttachments.STREET.get(), record.famed(day, given));
            StandingService.adjust(player, StandingAxis.PUBLIC, given);
        }
    }

    /** What the reporter says of the last interview once it is out, or null. */
    static @Nullable Component line(ServerPlayer player) {
        return player.getData(ModAttachments.STREET.get()).article()
                .filter(article -> article.outcome() != StreetRecord.Outcome.UNPRINTED)
                .<Component>map(article -> Component.translatable(KEY + article.question() + ".printed." + reading(article),
                        player.getGameProfile().name())).orElse(null);
    }

    private static String reading(StreetRecord.Article article) {
        return !article.boast() ? "modest" : article.outcome() == StreetRecord.Outcome.KIND ? "kind" : "cruel";
    }

    static long day(ServerPlayer player) {
        return Math.floorDiv(player.level().getGameTime(), 24000L);
    }
}
