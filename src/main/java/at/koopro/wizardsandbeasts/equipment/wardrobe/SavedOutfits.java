package at.koopro.wizardsandbeasts.equipment.wardrobe;

import at.koopro.wizardsandbeasts.equipment.WardrobeLayout;
import at.koopro.wizardsandbeasts.util.TypedName;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;

/**
 * The outfits a player has put by on the wardrobe's rail: what hung in each wardrobe slot, and a name.
 *
 * <p>Only a note of the pieces, never the pieces themselves: putting an outfit on moves the real items between the
 * wardrobe and the inventory ({@code WardrobeMenu#wear}), and a piece the player no longer has stays missing.
 */
@NullMarked
public record SavedOutfits(List<Saved> outfits) {

    /** Places on the rail. */
    public static final int COUNT = 3;
    public static final int MAX_NAME_LENGTH = 16;

    /**
     * @param pieces one stack per wardrobe slot in {@link WardrobeLayout} order (worn, look, worn, look...), empty
     *               where nothing hung
     */
    public record Saved(String name, List<ItemStack> pieces) {
        public static final Saved NONE = new Saved("", List.of());

        static final Codec<Saved> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Saved::name),
                ItemStack.OPTIONAL_CODEC.listOf().fieldOf("pieces").forGetter(Saved::pieces)
        ).apply(i, Saved::new));

        static final StreamCodec<RegistryFriendlyByteBuf, Saved> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(64), Saved::name,
                ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(WardrobeLayout.WARDROBE_SLOTS)), Saved::pieces,
                Saved::new);

        public Saved {
            pieces = List.copyOf(pieces);
        }

        /** Nothing is put by here. */
        public boolean isEmpty() {
            return pieces.stream().allMatch(ItemStack::isEmpty);
        }

        /** What hung in a wardrobe slot; empty for a slot the wardrobe did not have yet. Not to be changed. */
        public ItemStack piece(int slot) {
            return slot < pieces.size() ? pieces.get(slot) : ItemStack.EMPTY;
        }
    }

    public static final SavedOutfits EMPTY = new SavedOutfits(List.of());

    public static final Codec<SavedOutfits> CODEC = Saved.CODEC.listOf().xmap(SavedOutfits::new, SavedOutfits::outfits);

    public static final StreamCodec<RegistryFriendlyByteBuf, SavedOutfits> STREAM_CODEC =
            Saved.STREAM_CODEC.apply(ByteBufCodecs.list(COUNT)).map(SavedOutfits::new, SavedOutfits::outfits);

    public SavedOutfits {
        List<Saved> all = new ArrayList<>(outfits.subList(0, Math.min(COUNT, outfits.size())));
        while (all.size() < COUNT) {
            all.add(Saved.NONE);
        }
        outfits = List.copyOf(all);
    }

    /** These outfits with place {@code index} holding {@code pieces}; nothing but empty stacks clears the place. */
    public SavedOutfits with(int index, String name, List<ItemStack> pieces) {
        Saved saved = new Saved(TypedName.clean(name, MAX_NAME_LENGTH), pieces);
        List<Saved> next = new ArrayList<>(outfits);
        next.set(index, saved.isEmpty() ? Saved.NONE : saved);
        return new SavedOutfits(next);
    }
}
