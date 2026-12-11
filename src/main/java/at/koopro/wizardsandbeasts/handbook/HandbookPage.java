package at.koopro.wizardsandbeasts.handbook;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;

import java.util.Optional;

/**
 * A single page of a {@link HandbookEntry}. Sealed interface with a dispatch codec on the
 * {@code "type"} field, mirroring {@code SkillNodeEffect} / {@code SpellEffectComponent}.
 *
 * <p>Every string a page carries is a lang key, never prose (guarded by {@code HandbookCodecTest}).
 * A {@code margin} key, where a page takes one, is a note in a second hand: practical advice in the
 * margin of the Ministry's prose, after the annotated textbook of <i>Half-Blood Prince</i> ch. 9.
 */
public sealed interface HandbookPage permits
        HandbookPage.Text,
        HandbookPage.Recipe,
        HandbookPage.Image,
        HandbookPage.CrossRef,
        HandbookPage.Construction,
        HandbookPage.Spotlight,
        HandbookPage.Link {

    Codec<HandbookPage> CODEC = HandbookPage.Type.CODEC.dispatch(HandbookPage::type, HandbookPage.Type::codec);

    Type type();

    enum Type implements StringRepresentable {
        TEXT("text", Text.CODEC),
        RECIPE("recipe", Recipe.CODEC),
        IMAGE("image", Image.CODEC),
        CROSS_REF("cross_ref", CrossRef.CODEC),
        CONSTRUCTION("construction", Construction.CODEC),
        SPOTLIGHT("spotlight", Spotlight.CODEC),
        LINK("link", Link.CODEC);

        public static final Codec<Type> CODEC = StringRepresentable.fromValues(Type::values);

        private final String serializedName;
        private final MapCodec<? extends HandbookPage> codec;

        Type(String serializedName, MapCodec<? extends HandbookPage> codec) {
            this.serializedName = serializedName;
            this.codec = codec;
        }

        @Override
        public String getSerializedName() {
            return serializedName;
        }

        public MapCodec<? extends HandbookPage> codec() {
            return codec;
        }
    }

    /** Plain narrative page. {@code heading} and {@code margin} are optional; {@code body} is the wrapped text. */
    record Text(Optional<String> heading, String body, Optional<String> margin) implements HandbookPage {
        public static final MapCodec<Text> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.optionalFieldOf("heading").forGetter(Text::heading),
                Codec.STRING.fieldOf("body").forGetter(Text::body),
                Codec.STRING.optionalFieldOf("margin").forGetter(Text::margin)
        ).apply(instance, Text::new));

        public Text(Optional<String> heading, String body) {
            this(heading, body, Optional.empty());
        }

        @Override
        public Type type() {
            return Type.TEXT;
        }
    }

    /** Renders a crafting recipe inline, looked up by id from the recipe manager. */
    record Recipe(Identifier recipeId) implements HandbookPage {
        public static final MapCodec<Recipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Identifier.CODEC.fieldOf("recipe_id").forGetter(Recipe::recipeId)
        ).apply(instance, Recipe::new));

        @Override
        public Type type() {
            return Type.RECIPE;
        }
    }

    /** Full-page image with an optional caption. */
    record Image(Identifier texture, Optional<String> caption) implements HandbookPage {
        public static final MapCodec<Image> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Identifier.CODEC.fieldOf("texture").forGetter(Image::texture),
                Codec.STRING.optionalFieldOf("caption").forGetter(Image::caption)
        ).apply(instance, Image::new));

        @Override
        public Type type() {
            return Type.IMAGE;
        }
    }

    /** Styled link-out to another subsystem (currently only {@code "bestiary"}). No inline embed. */
    record CrossRef(String targetType, Identifier entryId) implements HandbookPage {
        public static final MapCodec<CrossRef> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("target_type").forGetter(CrossRef::targetType),
                Identifier.CODEC.fieldOf("entry_id").forGetter(CrossRef::entryId)
        ).apply(instance, CrossRef::new));

        @Override
        public Type type() {
            return Type.CROSS_REF;
        }
    }

    /**
     * A build guide, step by step like Create's Ponder scenes: the right page shows the build in 3D, turnable, one layer
     * at a time; the left page says what the current layer needs. {@code structure} names a Floo hearth style
     * ({@code floo_hearth/<id>.json}), the same file the grate checks a build against, so the guide cannot drift from
     * what the game accepts (Floo remake P6, 2026-11-26).
     */
    record Construction(Identifier structure, Optional<String> heading, Optional<String> body) implements HandbookPage {
        public static final MapCodec<Construction> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Identifier.CODEC.fieldOf("structure").forGetter(Construction::structure),
                Codec.STRING.optionalFieldOf("heading").forGetter(Construction::heading),
                Codec.STRING.optionalFieldOf("body").forGetter(Construction::body)
        ).apply(instance, Construction::new));

        @Override
        public Type type() {
            return Type.CONSTRUCTION;
        }
    }

    /**
     * One thing shown large in a frame, after Patchouli's spotlight page: the item the entry is about, named under the
     * frame, with the page's text below it.
     */
    record Spotlight(Identifier item, Optional<String> caption, Optional<String> body, Optional<String> margin)
            implements HandbookPage {
        public static final MapCodec<Spotlight> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Identifier.CODEC.fieldOf("item").forGetter(Spotlight::item),
                Codec.STRING.optionalFieldOf("caption").forGetter(Spotlight::caption),
                Codec.STRING.optionalFieldOf("body").forGetter(Spotlight::body),
                Codec.STRING.optionalFieldOf("margin").forGetter(Spotlight::margin)
        ).apply(instance, Spotlight::new));

        @Override
        public Type type() {
            return Type.SPOTLIGHT;
        }
    }

    /**
     * "See also": a pressable reference to another entry of the handbook. {@code body} is optional words above it.
     * A link to an entry the reader has not unlocked shows, but redacted, and does not open.
     */
    record Link(Identifier entry, Optional<String> body) implements HandbookPage {
        public static final MapCodec<Link> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Identifier.CODEC.fieldOf("entry").forGetter(Link::entry),
                Codec.STRING.optionalFieldOf("body").forGetter(Link::body)
        ).apply(instance, Link::new));

        @Override
        public Type type() {
            return Type.LINK;
        }
    }
}
