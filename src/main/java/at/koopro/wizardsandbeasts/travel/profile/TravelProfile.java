package at.koopro.wizardsandbeasts.travel.profile;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Everything about how a player gets about, worded on the server for the Character Sheet's Travel tab
 * ({@link TravelProfiles#build}): their brooms, their Apparition, their Floo address book, and the flying work in hand.
 *
 * <p>Lines may carry {@link Action}s — name or forget a destination, memorise this spot, sit the test, set a hearth's
 * toll. The client only echoes an action back ({@code TravelActionC2SPayload}); the server re-checks everything about
 * it, so a line is an offer, never a permission.
 *
 * @param sections lines per section, in {@link Section} order
 */
@NullMarked
public record TravelProfile(Map<Section, List<Line>> sections) {

    public static final TravelProfile EMPTY = new TravelProfile(Map.of());

    public enum Section {
        BROOMS, APPARITION, FLOO, ACTIVITIES;

        public String translationKey() {
            return "gui.wizards_and_beasts.travel_tab." + name().toLowerCase(Locale.ROOT);
        }
    }

    /** How a line reads at a glance. */
    public enum Tone { GOOD, BAD, MIXED, NEUTRAL }

    /** What clicking a line's button asks the server to do. */
    public enum ActionKind {
        NONE,
        /** Memorise where the player stands. The client's argument is what to call it; empty for its coordinates. */
        MARK_HERE,
        FORGET_POINT, SIT_TEST, CYCLE_TOLL,
        /** Give a memorised place another name; the argument is the old name and the new ({@link #renameArg}). */
        RENAME_POINT;

        /** Whether the client asks for a name before it sends this. */
        public boolean wantsName() {
            return this == MARK_HERE || this == RENAME_POINT;
        }

        public static ActionKind of(int ordinal) {
            ActionKind[] all = values();
            return ordinal >= 0 && ordinal < all.length ? all[ordinal] : NONE;
        }
    }

    /**
     * @param kind  what it does
     * @param arg   which thing it is about (a destination name, a hearth address); empty when none
     * @param label the button's text
     */
    public record Action(ActionKind kind, String arg, Component label) {}

    /** Between the old name and the new in a {@link ActionKind#RENAME_POINT}; no name holds a line break. */
    private static final char RENAME_SEPARATOR = '\n';

    public static String renameArg(String from, String to) {
        return from + RENAME_SEPARATOR + to;
    }

    /** The old and the new name out of a rename's argument, or null when it is not one. */
    public static String @Nullable [] renameOf(String arg) {
        int at = arg.indexOf(RENAME_SEPARATOR);
        return at <= 0 || at == arg.length() - 1 ? null : new String[] {arg.substring(0, at), arg.substring(at + 1)};
    }

    /**
     * One line of a section's card.
     *
     * @param text    what it is about; empty on the line that only heads the card
     * @param note    a few words at the right: a state, a distance, a toll
     * @param detail  a sentence under it, or empty
     * @param tone    how the note reads
     * @param bar     a fraction to draw as a bar, or -1
     * @param filled  counted squares inked, of {@code slots}; no squares when {@code slots} is 0
     * @param actions the line's buttons, left to right
     */
    public record Line(Component text, Component note, Component detail, Tone tone, float bar, int filled, int slots,
                       List<Action> actions) {

        public Line {
            actions = List.copyOf(actions);
        }

        public static Line of(Component text, Component note, Tone tone, Action... actions) {
            return new Line(text, note, Component.empty(), tone, -1.0f, 0, 0, List.of(actions));
        }

        /** The words beside the section's own name. */
        public static Line head(Component note, Tone tone) {
            return of(Component.empty(), note, tone);
        }

        public Line under(Component sentence) {
            return new Line(text, note, sentence, tone, bar, filled, slots, actions);
        }

        public Line gauge(float fraction, int inked, int squares) {
            return new Line(text, note, detail, tone, fraction, inked, squares, actions);
        }

        public boolean isHead() {
            return text.getString().isEmpty();
        }
    }

    public List<Line> section(Section section) {
        return sections.getOrDefault(section, List.of());
    }

    public boolean isEmpty() {
        return sections.values().stream().allMatch(List::isEmpty);
    }

    /** Collects lines by section. */
    public static final class Builder {
        private final Map<Section, List<Line>> sections = new EnumMap<>(Section.class);

        public Builder add(Section section, Line line) {
            sections.computeIfAbsent(section, s -> new ArrayList<>()).add(line);
            return this;
        }

        public TravelProfile build() {
            Map<Section, List<Line>> out = new EnumMap<>(Section.class);
            sections.forEach((k, v) -> out.put(k, List.copyOf(v)));
            return new TravelProfile(out);
        }
    }

    // -- the wire ---------------------------------------------------------------------------------------

    private static final StreamCodec<ByteBuf, Component> TEXT = ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC;
    /** A bound on lines per section, so a crafted or buggy profile cannot balloon a client. */
    public static final int MAX_LINES = 48;
    private static final int MAX_ACTIONS = 4;

    public static final StreamCodec<ByteBuf, TravelProfile> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TravelProfile decode(ByteBuf buf) {
            Map<Section, List<Line>> sections = new EnumMap<>(Section.class);
            int count = Math.min(buf.readByte(), Section.values().length);
            for (int i = 0; i < count; i++) {
                int ordinal = buf.readByte();
                int lines = Math.min(ByteBufCodecs.VAR_INT.decode(buf), MAX_LINES);
                List<Line> list = new ArrayList<>(lines);
                for (int l = 0; l < lines; l++) {
                    Component text = TEXT.decode(buf);
                    Component note = TEXT.decode(buf);
                    Component detail = TEXT.decode(buf);
                    int tone = buf.readByte();
                    float bar = buf.readFloat();
                    int filled = buf.readByte();
                    int slots = buf.readByte();
                    int size = Math.min(buf.readByte(), MAX_ACTIONS);
                    List<Action> actions = new ArrayList<>(Math.max(0, size));
                    for (int a = 0; a < size; a++) {
                        ActionKind kind = ActionKind.of(buf.readByte());
                        String arg = ByteBufCodecs.STRING_UTF8.decode(buf);
                        actions.add(new Action(kind, arg, TEXT.decode(buf)));
                    }
                    Tone[] tones = Tone.values();
                    list.add(new Line(text, note, detail, tone >= 0 && tone < tones.length ? tones[tone] : Tone.NEUTRAL,
                            bar, filled, slots, actions));
                }
                if (ordinal >= 0 && ordinal < Section.values().length) {
                    sections.put(Section.values()[ordinal], List.copyOf(list));
                }
            }
            return new TravelProfile(sections);
        }

        @Override
        public void encode(ByteBuf buf, TravelProfile profile) {
            buf.writeByte(profile.sections().size());
            for (Map.Entry<Section, List<Line>> entry : profile.sections().entrySet()) {
                buf.writeByte(entry.getKey().ordinal());
                List<Line> lines = entry.getValue().subList(0, Math.min(entry.getValue().size(), MAX_LINES));
                ByteBufCodecs.VAR_INT.encode(buf, lines.size());
                for (Line line : lines) {
                    TEXT.encode(buf, line.text());
                    TEXT.encode(buf, line.note());
                    TEXT.encode(buf, line.detail());
                    buf.writeByte(line.tone().ordinal());
                    buf.writeFloat(line.bar());
                    buf.writeByte(line.filled());
                    buf.writeByte(line.slots());
                    List<Action> actions = line.actions().subList(0, Math.min(line.actions().size(), MAX_ACTIONS));
                    buf.writeByte(actions.size());
                    for (Action action : actions) {
                        buf.writeByte(action.kind().ordinal());
                        ByteBufCodecs.STRING_UTF8.encode(buf, action.arg());
                        TEXT.encode(buf, action.label());
                    }
                }
            }
        }
    };
}
