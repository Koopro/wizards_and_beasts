package at.koopro.wizardsandbeasts.world.landscape;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.function.BiFunction;

/** The three places vanilla's noise router lets the landscape in: the rock, the rough surface height and the climate. */
public final class LandscapeFunctions {

    private LandscapeFunctions() {}

    /** One of vanilla's functions with the landscape laid over it. */
    sealed interface Wrapper extends DensityFunction {
        DensityFunction landscape();

        DensityFunction input();

        double apply(FunctionContext context, double value);

        Wrapper with(DensityFunction landscape, DensityFunction input);

        @Override
        default double compute(FunctionContext context) {
            return apply(context, input().compute(context));
        }

        @Override
        default void fillArray(double[] values, ContextProvider provider) {
            input().fillArray(values, provider);
            for (int i = 0; i < values.length; i++) {
                values[i] = apply(provider.forIndex(i), values[i]);
            }
        }

        @Override
        default DensityFunction mapAll(Visitor visitor) {
            return visitor.apply(with(landscape().mapAll(visitor), input().mapAll(visitor)));
        }
    }

    private static <T extends Wrapper> MapCodec<T> codecOf(BiFunction<DensityFunction, DensityFunction, T> factory) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("landscape").forGetter(Wrapper::landscape),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(Wrapper::input)
        ).apply(instance, factory));
    }

    /** Wraps {@code final_density}: runs per block, so walls stay sharp where vanilla's own cells would round them. */
    public static final class Terrain implements Wrapper {
        public static final MapCodec<Terrain> CODEC = codecOf(Terrain::new);
        private static final KeyDispatchDataCodec<Terrain> KEY_CODEC = KeyDispatchDataCodec.of(CODEC);

        private final DensityFunction landscapeFunction;
        private final DensityFunction input;
        /** Looked up on first use: while the data is being read the reference is still empty. */
        private @Nullable Landscape landscape;

        public Terrain(DensityFunction landscape, DensityFunction input) {
            this.landscapeFunction = landscape;
            this.input = input;
        }

        private Landscape resolved() {
            Landscape found = landscape;
            if (found == null) {
                found = Objects.requireNonNull(Landscape.of(landscapeFunction), "landscape");
                landscape = found;
            }
            return found;
        }

        @Override
        public DensityFunction landscape() {
            return landscapeFunction;
        }

        @Override
        public DensityFunction input() {
            return input;
        }

        @Override
        public double apply(FunctionContext context, double value) {
            CavernColumn cavern = resolved().cavern(context.blockX(), context.blockZ());
            CliffColumn column = resolved().column(context.blockX(), context.blockZ());
            if (cavern.share() >= 1 && column == CliffColumn.NONE) {
                return cavern.shape(context.blockY(), value);
            }
            CauldronColumn cauldron = resolved().cauldron(context.blockX(), context.blockZ());
            if (cauldron.share() >= 1) {
                return cauldron.shape(context.blockY(), value);
            }
            double shaped = column == CliffColumn.NONE ? value : column.shape(context.blockY(), value);
            shaped = resolved().glen(context.blockX(), context.blockZ()).shape(context.blockY(), shaped);
            shaped = resolved().forest(context.blockX(), context.blockZ()).shape(context.blockY(), shaped);
            shaped = cauldron.shape(context.blockY(), shaped);
            shaped = resolved().gorge(context.blockX(), context.blockZ()).shape(context.blockY(), shaped);
            shaped = resolved().isle(context.blockX(), context.blockZ()).shape(context.blockY(), shaped);
            return cavern.shape(context.blockY(), shaped);
        }

        @Override
        public Wrapper with(DensityFunction newLandscape, DensityFunction newInput) {
            return new Terrain(newLandscape, newInput);
        }

        @Override
        public double minValue() {
            return Math.min(input.minValue(), -0.4);
        }

        @Override
        public double maxValue() {
            return Math.max(input.maxValue(), 0.4);
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return KEY_CODEC;
        }
    }

    /**
     * Wraps {@code preliminary_surface_level}. Only ever lowers it: where land was cut away the open sea has to win over
     * underground water, and rock piled up on top is dry anyway.
     */
    public static final class SurfaceLevel implements Wrapper {
        public static final MapCodec<SurfaceLevel> CODEC = codecOf(SurfaceLevel::new);
        private static final KeyDispatchDataCodec<SurfaceLevel> KEY_CODEC = KeyDispatchDataCodec.of(CODEC);

        private final DensityFunction landscapeFunction;
        private final DensityFunction input;
        /** Looked up on first use: while the data is being read the reference is still empty. */
        private @Nullable Landscape landscape;

        public SurfaceLevel(DensityFunction landscape, DensityFunction input) {
            this.landscapeFunction = landscape;
            this.input = input;
        }

        private Landscape resolved() {
            Landscape found = landscape;
            if (found == null) {
                found = Objects.requireNonNull(Landscape.of(landscapeFunction), "landscape");
                landscape = found;
            }
            return found;
        }

        @Override
        public DensityFunction landscape() {
            return landscapeFunction;
        }

        @Override
        public DensityFunction input() {
            return input;
        }

        @Override
        public double apply(FunctionContext context, double value) {
            // Around the underground lake all water has the height of the sea, and no wall of the aquifer's stands in the hall.
            CavernColumn cavern = resolved().cavern(context.blockX(), context.blockZ());
            if (cavern != CavernColumn.NONE) {
                return Math.min(value, CliffColumn.SEA - 24);
            }
            CliffColumn column = resolved().column(context.blockX(), context.blockZ());
            if (column != CliffColumn.NONE) {
                return column.inland() > 0 ? value : Math.min(value, column.floor());
            }
            CauldronColumn cauldron = resolved().cauldron(context.blockX(), context.blockZ());
            if (cauldron != CauldronColumn.NONE) {
                return Math.min(value, cauldron.top());
            }
            GlenColumn glen = resolved().glen(context.blockX(), context.blockZ());
            if (glen != GlenColumn.NONE) {
                return Math.min(value, glen.top());
            }
            GorgeColumn gorge = resolved().gorge(context.blockX(), context.blockZ());
            if (gorge == GorgeColumn.NONE) {
                ForestColumn forest = resolved().forest(context.blockX(), context.blockZ());
                return forest == ForestColumn.NONE ? value : Math.min(value, forest.top());
            }
            return Math.min(value, Math.abs(gorge.river()) < GorgeColumn.WIDEST ? CliffColumn.SEA - 6 : gorge.top());
        }

        @Override
        public Wrapper with(DensityFunction newLandscape, DensityFunction newInput) {
            return new SurfaceLevel(newLandscape, newInput);
        }

        @Override
        public double minValue() {
            return Math.min(input.minValue(), 0);
        }

        @Override
        public double maxValue() {
            return input.maxValue();
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return KEY_CODEC;
        }
    }

    /** Wraps {@code continents} without changing it, so {@link LandscapeBiomeSource} can find the landscape there. */
    public static final class Climate implements Wrapper {
        public static final MapCodec<Climate> CODEC = codecOf(Climate::new);
        private static final KeyDispatchDataCodec<Climate> KEY_CODEC = KeyDispatchDataCodec.of(CODEC);

        private final DensityFunction landscape;
        private final DensityFunction input;

        public Climate(DensityFunction landscape, DensityFunction input) {
            this.landscape = landscape;
            this.input = input;
        }

        @Override
        public DensityFunction landscape() {
            return landscape;
        }

        @Override
        public DensityFunction input() {
            return input;
        }

        @Override
        public double apply(FunctionContext context, double value) {
            return value;
        }

        @Override
        public Wrapper with(DensityFunction newLandscape, DensityFunction newInput) {
            return new Climate(newLandscape, newInput);
        }

        @Override
        public double minValue() {
            return input.minValue();
        }

        @Override
        public double maxValue() {
            return input.maxValue();
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return KEY_CODEC;
        }
    }
}
