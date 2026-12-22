package at.koopro.wizardsandbeasts.client.gui.character.tab;

import at.koopro.wizardsandbeasts.bestiary.BestiaryEntry;
import at.koopro.wizardsandbeasts.bestiary.BestiaryEntryRegistry;
import at.koopro.wizardsandbeasts.bestiary.CreatureProfile;
import at.koopro.wizardsandbeasts.bestiary.DiscoveryTier;
import at.koopro.wizardsandbeasts.bestiary.EncounterRule;
import at.koopro.wizardsandbeasts.bestiary.data.PlayerBestiaryData;
import at.koopro.wizardsandbeasts.bestiary.journal.NextPage;
import at.koopro.wizardsandbeasts.client.bestiary.ClientBestiaryCache;
import at.koopro.wizardsandbeasts.client.bestiary.gui.BestiaryScreen;
import at.koopro.wizardsandbeasts.client.companion.ClientCompanionState;
import at.koopro.wizardsandbeasts.client.companion.gui.CompanionPortraits;
import at.koopro.wizardsandbeasts.client.companion.gui.CompanionText;
import at.koopro.wizardsandbeasts.client.companion.gui.MenagerieScreen;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.character.widget.SheetDraw;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.creature.companion.CompanionCommand;
import at.koopro.wizardsandbeasts.creature.companion.CompanionMemory;
import at.koopro.wizardsandbeasts.creature.companion.CompanionRoster;
import at.koopro.wizardsandbeasts.creature.companion.CompanionStage;
import at.koopro.wizardsandbeasts.creature.companion.PersonalityTrait;
import at.koopro.wizardsandbeasts.network.companion.CompanionActionC2SPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * The Creatures page: the companions and how each of them is, then the Field Journal and the pages nearest to their
 * next depth. A companion opens the board, where it is named and takes its orders; a journal line opens its page.
 *
 * <p>Reads {@link ClientCompanionState} and {@link ClientBestiaryCache}, both as the server last sent them; the page
 * asks for both again when it is opened.
 */
@NullMarked
public final class BeastsTab extends ScrollingTab {

    private static final UiSurface S = UiSurface.BOARD;
    private static final String KEY = "gui.wizards_and_beasts.character_sheet.beasts.";

    private static final int PORTRAIT = 30;
    private static final int ROW_H = 35;
    private static final int LINE = 12;
    private static final int SEGMENT_GAP = 4;
    private static final int NEARLY = 3;
    private static final int STORY_SHOWN = 4;
    /** Frames between looks at the journal: a few a second, for data that changes with a packet. */
    private static final int REBUILD_FRAMES = 20;

    /** One "Nearly there" line. */
    private record Nearly(Identifier entry, Component name, NextPage page) {}

    private final CompanionPortraits portraits = new CompanionPortraits();
    private List<Nearly> nearly = List.of();
    private int framesSinceBuild = REBUILD_FRAMES;

    @Override
    public String translationKey() {
        return "gui.wizards_and_beasts.character_sheet.tab.beasts";
    }

    @Override
    public void onShown() {
        resetScroll();
        framesSinceBuild = REBUILD_FRAMES;
        if (Minecraft.getInstance().getConnection() != null) {
            ClientPacketDistributor.sendToServer(new CompanionActionC2SPayload(new UUID(0, 0),
                    CompanionActionC2SPayload.Action.REFRESH, CompanionCommand.FOLLOW));
        }
    }

    @Override
    protected int drawContent(GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY) {
        if (++framesSinceBuild >= REBUILD_FRAMES) {
            framesSinceBuild = 0;
            nearly = nearlyThere();
        }
        y = companions(g, font, x, y, w, mouseX, mouseY);
        return journal(g, font, x, y + 2, w, mouseX, mouseY);
    }

    // ── companions ────────────────────────────────────────────────────────

    private int companions(GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY) {
        CompanionRoster roster = ClientCompanionState.get();
        int living = 0;
        int bonded = 0;
        for (CompanionRoster.Entry e : roster.entries().values()) {
            if (e.alive()) {
                living++;
                bonded += e.stage().atLeast(CompanionStage.BONDED) ? 1 : 0;
            }
        }
        if (hovered(x, y, w, SheetDraw.HEAD_H, mouseX, mouseY)) {
            tooltip(trust(roster));
        }
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "with_you"),
                living == 0 ? null : Component.translatable(KEY + "answer_you", bonded, living), S.ink2());
        if (roster.entries().isEmpty()) {
            UiText.drawFit(g, font, S, Component.translatable(KEY + "none"), x, y, w, S.ink());
            return UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "none_hint"),
                    x, y + LINE, w, 4) + 4;
        }
        for (Map.Entry<UUID, CompanionRoster.Entry> each : roster.entries().entrySet()) {
            companion(g, font, x, y, w, each.getKey(), each.getValue(), mouseX, mouseY);
            y += ROW_H;
        }
        return y;
    }

    private void companion(GuiGraphics g, Font font, int x, int y, int w, UUID id, CompanionRoster.Entry e,
                           int mouseX, int mouseY) {
        if (hovered(x, y, w, PORTRAIT, mouseX, mouseY)) {
            g.fill(x, y, x + w, y + PORTRAIT, S.hoverWash());
            tooltip(more(e));
        }
        clickable(x, y, w, PORTRAIT, () -> Minecraft.getInstance().setScreen(new MenagerieScreen(id)));
        portraits.draw(g, S, new Ui.Rect(x, y, PORTRAIT, PORTRAIT), e, mouseX, mouseY);

        int tx = x + PORTRAIT + 6;
        int tw = w - PORTRAIT - 6;
        boolean named = !e.name().isEmpty();
        Component species = CompanionText.species(e);
        Component unnamed = Component.translatable(CompanionText.KEY + "unnamed");
        if (named || font.width(unnamed) + 6 + font.width(species) <= tw) {
            pair(g, font, tx, y + 1, tw, named ? Component.literal(e.name()) : unnamed,
                    named && e.alive() ? S.ink() : S.ink3(), species, S.ink3());
        } else {
            // Without a name, what it is says more than that it has none.
            UiText.drawFit(g, font, S, species, tx, y + 1, tw, S.ink3());
        }
        boolean hurt = e.alive() && e.health() < e.maxHealth() * 0.5f;
        Component aside = !e.alive() ? Component.empty() : hurt ? Component.translatable(KEY + "hurt")
                : e.likes().isEmpty() ? Component.empty()
                : Component.translatable(KEY + "likes", CompanionText.likes(e, 1));
        Component doing = CompanionText.doing(e, Minecraft.getInstance().player);
        if (!hurt && !e.likes().isEmpty() && font.width(doing) + 6 + font.width(aside) > tw) {
            // The treat alone, or nothing: half its name says less than none. The hover card has it in full.
            aside = CompanionText.likes(e, 1);
            aside = font.width(doing) + 6 + font.width(aside) > tw ? Component.empty() : aside;
        }
        pair(g, font, tx, y + 12, tw, doing, S.ink2(),
                aside, hurt ? S.bad() : S.ink2());
        if (e.alive()) {
            SheetDraw.bar(g, tx, y + 24, tw, e.bond() / (float) Math.max(1, e.maxBond()), WizardsPalette.BOARD_BRASS);
        }
    }

    /** Two texts on one line. The left one, which says more, keeps its room; the right one gives way. */
    private static void pair(GuiGraphics g, Font font, int x, int y, int w, Component left, int leftInk,
                             Component right, int rightInk) {
        UiText.drawFit(g, font, S, left, x, y, w, leftInk);
        int room = w - font.width(left) - 6;
        if (room > 20) {
            String shown = UiText.fit(font, right.getString(), room);
            g.drawString(font, shown, x + w - font.width(shown), y, rightInk, false);
        }
    }

    /** The hover card: what the row has no room for. */
    private static List<Component> more(CompanionRoster.Entry e) {
        List<Component> out = new ArrayList<>();
        out.add(CompanionText.name(e));
        out.add(CompanionText.stage(e));
        if (!e.traits().isEmpty()) {
            out.add(line("personality", e.traits().stream().map(t -> Component.translatable(PersonalityTrait.key(t)).getString())
                    .toList()));
        }
        if (!e.likes().isEmpty()) {
            out.add(Component.translatable(KEY + "likes", CompanionText.likes(e, e.likes().size())));
        }
        if (!e.abilities().isEmpty()) {
            out.add(line("abilities", e.abilities().stream().map(a -> Component.translatable(a).getString()).toList()));
        }
        if (e.generation() > 0) {
            out.add(line("lineage", List.of(Component.translatable(KEY + "generation", e.generation(),
                    String.join(" & ", e.parents())).getString())));
        }
        List<CompanionMemory.HistoryEntry> story = e.history();
        for (int i = story.size() - 1; i >= Math.max(0, story.size() - STORY_SHOWN); i--) {
            CompanionMemory.HistoryEntry note = story.get(i);
            Component arg = note.key().endsWith(".stage") ? Component.translatable(stageKey(note.arg()))
                    : Component.literal(note.arg());
            out.add(Component.translatable(KEY + "day", note.day()).append(" · ")
                    .append(Component.translatable(note.key(), arg)));
        }
        out.add(Component.translatable(KEY + "open_board"));
        return out;
    }

    /** Whom the companions trust and fight, and how that is changed. */
    private static List<Component> trust(CompanionRoster roster) {
        List<Component> out = new ArrayList<>();
        out.add(Component.translatable(KEY + "companions"));
        out.add(line("trusted", roster.trusted().stream().map(id -> roster.names().getOrDefault(id, "?")).toList()));
        out.add(line("hostile", roster.hostile().stream().map(id -> roster.names().getOrDefault(id, "?")).toList()));
        out.add(Component.translatable(KEY + "trust_hint"));
        return out;
    }

    private static Component line(String key, List<String> items) {
        return Component.translatable(KEY + key).append(": ").append(items.isEmpty()
                ? Component.translatable(KEY + "nothing") : Component.literal(String.join(", ", items)));
    }

    private static String stageKey(String name) {
        try {
            return CompanionStage.valueOf(name).key();
        } catch (IllegalArgumentException e) {
            return name;
        }
    }

    // ── the Field Journal ─────────────────────────────────────────────────

    private int journal(GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY) {
        Map<DiscoveryTier, Integer> counts = new EnumMap<>(DiscoveryTier.class);
        for (DiscoveryTier tier : ClientBestiaryCache.get().tiers().values()) {
            if (tier != DiscoveryTier.UNKNOWN) {
                counts.merge(tier, 1, Integer::sum);
            }
        }
        int met = counts.values().stream().mapToInt(Integer::intValue).sum();
        int all = Math.max(met, BestiaryEntryRegistry.clientGetAll().size());
        int top = y;
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "journal"),
                Component.translatable(KEY + "journal.met", met, all), S.ink2());
        if (met == 0) {
            return UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "journal.none"),
                    x, y, w, 3) + 4;
        }
        segments(g, font, x, y, w, counts, met);
        y += 22;
        if (hovered(x, top, w, y - top, mouseX, mouseY)) {
            tooltip(List.of(Component.translatable(KEY + "journal"), Component.translatable(KEY + "journal.open")));
        }
        clickable(x, top, w, y - top, () -> Minecraft.getInstance().setScreen(new BestiaryScreen()));

        if (!nearly.isEmpty()) {
            g.drawString(font, Component.translatable(KEY + "nearly"), x, y, S.heading(), false);
            y += LINE;
            for (Nearly each : nearly) {
                if (hovered(x, y - 2, w, LINE, mouseX, mouseY)) {
                    g.fill(x, y - 2, x + w, y - 2 + LINE, S.hoverWash());
                }
                Component how = how(each.page());
                int howW = font.width(how);
                UiText.drawFit(g, font, S, each.name(), x, y, w - howW - 6, S.ink());
                g.drawString(font, how, x + w - howW, y, S.ink2(), false);
                clickable(x, y - 2, w, LINE, () -> Minecraft.getInstance().setScreen(BestiaryScreen.openAt(each.entry())));
                y += LINE;
            }
        }
        return y;
    }

    /** One bar in four inks, deepest first: each part as long as its share, but never shorter than its label. */
    private static void segments(GuiGraphics g, Font font, int x, int y, int w, Map<DiscoveryTier, Integer> counts, int met) {
        DiscoveryTier[] order = {DiscoveryTier.KNOWN, DiscoveryTier.STUDIED, DiscoveryTier.OBSERVED, DiscoveryTier.ENCOUNTERED};
        int[] inks = {WizardsPalette.BOARD_BRASS, S.good(), S.ink2(), S.ink3()};
        List<DiscoveryTier> shown = new ArrayList<>();
        int spare = w;
        for (DiscoveryTier tier : order) {
            if (counts.getOrDefault(tier, 0) > 0) {
                shown.add(tier);
                spare -= font.width(count(tier, counts)) + (shown.size() > 1 ? SEGMENT_GAP : 0);
            }
        }
        spare = Math.max(0, spare);
        for (DiscoveryTier tier : shown) {
            Component label = count(tier, counts);
            int width = font.width(label) + spare * counts.get(tier) / met;
            int ink = inks[List.of(order).indexOf(tier)];
            g.fill(x, y, x + width, y + 6, ink);
            g.drawString(font, label, x, y + 9, ink, false);
            x += width + SEGMENT_GAP;
        }
    }

    private static Component count(DiscoveryTier tier, Map<DiscoveryTier, Integer> counts) {
        return Component.translatable(KEY + "journal.count." + tier.name().toLowerCase(Locale.ROOT), counts.get(tier));
    }

    private static Component how(NextPage page) {
        Component next = page.next().displayName();
        String to = next.getString().toLowerCase(Locale.ROOT);
        return switch (page.need()) {
            case WATCH -> page.ticksLeft() <= 1200
                    ? Component.translatable(KEY + "nearly.seconds", (page.ticksLeft() + 19) / 20, to)
                    : Component.translatable(KEY + "nearly.minutes", (page.ticksLeft() + 1199) / 1200, to);
            case ACT -> Component.translatable(KEY + "nearly." + page.act().getSerializedName(), to);
            case SIGNATURE -> Component.translatable(KEY + "nearly.signature", to);
        };
    }

    private static List<Nearly> nearlyThere() {
        PlayerBestiaryData data = ClientBestiaryCache.get();
        List<Nearly> out = new ArrayList<>();
        data.tiers().forEach((id, tier) -> {
            BestiaryEntry entry = BestiaryEntryRegistry.clientGet(id);
            if (entry == null || !EncounterRule.automatic(entry.encounterTrigger())) {
                return;
            }
            CreatureProfile profile = entry.profile().orElse(null);
            NextPage.of(tier, data.observedTicks(id), profile == null ? List.of() : profile.study(),
                    profile != null && profile.hasSignature())
                    .ifPresent(page -> out.add(new Nearly(id, entry.displayName(), page)));
        });
        out.sort(Comparator.comparingDouble((Nearly n) -> -n.page().progress()).thenComparing(n -> n.entry().toString()));
        return List.copyOf(out.subList(0, Math.min(NEARLY, out.size())));
    }
}
