package at.koopro.wizardsandbeasts.client.keys;

import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Which keys have to move because two mods picked the same one. Plain data, so it can be tested without a window;
 * {@link SharedKeys} reads the real bindings and carries the plan out.
 */
@NullMarked
public final class SharedKeyPlan {

    /**
     * One binding.
     *
     * @param name      its translation key, which is also how {@code options.txt} knows it
     * @param key       the key, as {@code key.keyboard.k}
     * @param ours      whether this mod may move it
     * @param untouched whether it still sits where its mod put it, with no modifier
     */
    public record Binding(String name, String key, boolean ours, boolean untouched) {}

    /** {@code mine} moves from {@code key} to Alt and {@code key}, since {@code other} wants it too. */
    public record Move(String mine, String other, String key) {
        /** How a finished move is remembered. */
        public String memory() {
            return mine + " " + other;
        }
    }

    private SharedKeyPlan() {}

    /**
     * @param bindings every binding that can fire while playing
     * @param settled  {@link Move#memory()} of moves made before. They are not made again: a player who has put a key
     *                 back wants it there
     * @param altTaken keys that already do something together with Alt
     */
    public static List<Move> of(Collection<Binding> bindings, Set<String> settled, Set<String> altTaken) {
        List<Move> moves = new ArrayList<>();
        Set<String> taken = new HashSet<>(altTaken);
        for (Binding mine : bindings) {
            if (!mine.ours() || !mine.untouched()) {
                continue;
            }
            for (Binding other : bindings) {
                if (other.ours() || !other.untouched() || !other.key().equals(mine.key())) {
                    continue;
                }
                Move move = new Move(mine.name(), other.name(), mine.key());
                if (!settled.contains(move.memory()) && taken.add(mine.key())) {
                    moves.add(move);
                    break;
                }
            }
        }
        return moves;
    }
}
