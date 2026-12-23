package at.koopro.wizardsandbeasts.item.pet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * Which animal a carrier holds: a kind, and its coat where the buyer chose one. No animal exists until it is let out,
 * so a carrier in a chest costs nothing and nothing in it can starve.
 *
 * @param entity the entity type
 * @param coat   a coat id of its {@code creatures/<id>.json}, or {@code base}; empty to be born with any
 */
@NullMarked
public record PetChoice(Identifier entity, Optional<String> coat) {

    public static final Codec<PetChoice> CODEC = RecordCodecBuilder.create(i -> i.group(
            Identifier.CODEC.fieldOf("entity").forGetter(PetChoice::entity),
            Codec.STRING.optionalFieldOf("coat").forGetter(PetChoice::coat)
    ).apply(i, PetChoice::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, PetChoice> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, PetChoice::entity,
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), PetChoice::coat,
            PetChoice::new);

    /** "Tawny Owl" for a chosen coat, the creature's own name otherwise. */
    public Component name() {
        return coat.<Component>map(id -> Component.translatable(coatKey(id)))
                .orElseGet(() -> BuiltInRegistries.ENTITY_TYPE.getOptional(entity)
                        .map(type -> type.getDescription()).orElseGet(Component::empty));
    }

    public String coatKey(String id) {
        return "pet." + entity.getNamespace() + "." + entity.getPath() + "." + id;
    }
}
