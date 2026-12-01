package at.koopro.wizardsandbeasts.brew.process;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Something that happened to a pot, at a game time. The pot's whole state is the list of these (see
 * {@link PotEvaluator}); the block entity only appends.
 */
public sealed interface PotEvent permits PotEvent.Heat, PotEvent.Add, PotEvent.Stir, PotEvent.Bottle {

    long time();

    /** The heat under the pot changed (burner dial, a campfire lit or put out, the pot moved). */
    record Heat(long time, HeatLevel level) implements PotEvent {
    }

    /**
     * Something went in.
     *
     * @param tags        the item's tags, {@code namespace:path}, for steps that ask for a tag
     * @param prepQuality how well it was prepared, 0-100; -1 for raw or not prepared by a hand
     */
    record Add(long time, String item, Set<String> tags, PrepForm prep, int prepQuality) implements PotEvent {
        public Add {
            tags = Set.copyOf(tags);
        }
    }

    /** One stir. */
    record Stir(long time, StirDirection dir) implements PotEvent {
    }

    /** Somebody took a bottle to it: the brew is judged as it stands. */
    record Bottle(long time) implements PotEvent {
    }

    /** Flat save form: {@code {"t": 120, "heat": "low"}}, {@code {"t": 140, "add": "...", "prep": "...", "q": 80}} … */
    Codec<PotEvent> CODEC = Flat.CODEC.flatXmap(Flat::toEvent, e -> DataResult.success(Flat.of(e)));

    record Flat(long t, Optional<HeatLevel> heat, Optional<String> add, List<String> tags, PrepForm prep, int q,
                Optional<StirDirection> stir, boolean bottle) {
        static final Codec<Flat> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("t").forGetter(Flat::t),
                HeatLevel.CODEC.optionalFieldOf("heat").forGetter(Flat::heat),
                Codec.STRING.optionalFieldOf("add").forGetter(Flat::add),
                Codec.STRING.listOf().optionalFieldOf("tags", List.of()).forGetter(Flat::tags),
                PrepForm.CODEC.optionalFieldOf("prep", PrepForm.RAW).forGetter(Flat::prep),
                Codec.INT.optionalFieldOf("q", -1).forGetter(Flat::q),
                StirDirection.CODEC.optionalFieldOf("stir").forGetter(Flat::stir),
                Codec.BOOL.optionalFieldOf("bottle", false).forGetter(Flat::bottle)
        ).apply(i, Flat::new));

        static Flat of(PotEvent e) {
            return switch (e) {
                case Heat h -> new Flat(h.time(), Optional.of(h.level()), Optional.empty(), List.of(), PrepForm.RAW, -1,
                        Optional.empty(), false);
                case Add a -> new Flat(a.time(), Optional.empty(), Optional.of(a.item()), List.copyOf(a.tags()),
                        a.prep(), a.prepQuality(), Optional.empty(), false);
                case Stir s -> new Flat(s.time(), Optional.empty(), Optional.empty(), List.of(), PrepForm.RAW, -1,
                        Optional.of(s.dir()), false);
                case Bottle b -> new Flat(b.time(), Optional.empty(), Optional.empty(), List.of(), PrepForm.RAW, -1,
                        Optional.empty(), true);
            };
        }

        DataResult<PotEvent> toEvent() {
            if (heat.isPresent()) return DataResult.success(new Heat(t, heat.get()));
            if (add.isPresent()) return DataResult.success(new Add(t, add.get(), Set.copyOf(tags), prep, q));
            if (stir.isPresent()) return DataResult.success(new Stir(t, stir.get()));
            if (bottle) return DataResult.success(new Bottle(t));
            return DataResult.error(() -> "pot event with no kind at t=" + t);
        }
    }
}
