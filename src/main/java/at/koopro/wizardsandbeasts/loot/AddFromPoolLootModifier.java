package at.koopro.wizardsandbeasts.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * Adds a few draws from a weighted pool to matching loot: a store cupboard's worth of potion ingredients in a chest
 * (CS11: the student store cupboard of common ingredients). {@link AddItemLootModifier} adds one fixed item; this
 * picks {@code rolls} entries by weight.
 *
 * <pre>{@code
 * {"type": "wizards_and_beasts:add_from_pool", "conditions": [...], "chance": 0.6, "min_rolls": 1, "max_rolls": 3,
 *  "pool": [{"item": "wizards_and_beasts:dried_nettles", "weight": 6, "max_count": 4}, ...]}
 * }</pre>
 */
@NullMarked
public class AddFromPoolLootModifier extends LootModifier {

    public record Entry(Item item, int weight, int minCount, int maxCount) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(Entry::item),
                Codec.intRange(1, 1000).optionalFieldOf("weight", 1).forGetter(Entry::weight),
                Codec.intRange(1, 64).optionalFieldOf("min_count", 1).forGetter(Entry::minCount),
                Codec.intRange(1, 64).optionalFieldOf("max_count", 1).forGetter(Entry::maxCount)
        ).apply(i, Entry::new));
    }

    public static final MapCodec<AddFromPoolLootModifier> CODEC = RecordCodecBuilder.mapCodec(instance ->
            codecStart(instance).and(instance.group(
                    Entry.CODEC.listOf().fieldOf("pool").forGetter(m -> m.pool),
                    Codec.intRange(1, 16).optionalFieldOf("min_rolls", 1).forGetter(m -> m.minRolls),
                    Codec.intRange(1, 16).optionalFieldOf("max_rolls", 1).forGetter(m -> m.maxRolls),
                    Codec.floatRange(0f, 1f).optionalFieldOf("chance", 1.0f).forGetter(m -> m.chance)
            )).apply(instance, AddFromPoolLootModifier::new));

    private final List<Entry> pool;
    private final int minRolls;
    private final int maxRolls;
    private final float chance;
    private final int totalWeight;

    public AddFromPoolLootModifier(LootItemCondition[] conditions, List<Entry> pool, int minRolls, int maxRolls,
                                   float chance) {
        super(conditions);
        this.pool = List.copyOf(pool);
        this.minRolls = minRolls;
        this.maxRolls = Math.max(minRolls, maxRolls);
        this.chance = chance;
        this.totalWeight = this.pool.stream().mapToInt(Entry::weight).sum();
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        RandomSource random = context.getRandom();
        if (totalWeight <= 0 || (chance < 1f && random.nextFloat() >= chance)) return generatedLoot;
        int rolls = minRolls + (maxRolls > minRolls ? random.nextInt(maxRolls - minRolls + 1) : 0);
        for (int r = 0; r < rolls; r++) {
            Entry e = pick(random.nextInt(totalWeight));
            int max = Math.max(e.minCount(), e.maxCount());
            int count = e.minCount() + (max > e.minCount() ? random.nextInt(max - e.minCount() + 1) : 0);
            generatedLoot.add(new ItemStack(e.item(), count));
        }
        return generatedLoot;
    }

    private Entry pick(int roll) {
        int acc = 0;
        for (Entry e : pool) {
            acc += e.weight();
            if (roll < acc) return e;
        }
        return pool.get(pool.size() - 1);
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
