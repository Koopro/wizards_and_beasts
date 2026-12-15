package at.koopro.wizardsandbeasts.wand.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import at.koopro.wizardsandbeasts.wand.making.WoodMaking;

/**
 * @param spellModifiers keyed by magical school ({@code healing}, {@code divination}, …). Read by
 *                       nothing: those schools have no {@link at.koopro.wizardsandbeasts.spell.core.SpellCategory}
 *                       counterpart, and choosing the mapping is a balance decision that has not
 *                       been made. Kept as authored so it is ready when that lands.
 * @param castModifiers  what the wood actually contributes to a cast. Absent means neutral.
 * @param temperament    how the wood behaves toward its wielder — see {@link WandTemperament}. Absent means neutral.
 * @param appearance     the wand's colour and silhouette — see {@link WandWoodAppearance}. Absent means
 *                       a derived colour and the base wand's shape.
 * @param making         how hard the wood is to work and the lengths it is turned to — see
 *                       {@link at.koopro.wizardsandbeasts.wand.making.WoodMaking}. Absent means the stand-in for its
 *                       rarity, so a datapack wood pairs with every core without authoring anything.
 * @param carvingBlockTag block tag whose members can be used to shape a blank into this wood. Absent for
 *                        woods that are obtained through another route.
 */
public record WandWoodDefinition(
        Component displayName,
        List<String> affinityTags,
        Map<String, Float> spellModifiers,
        List<String> personalityAffinity,
        String rarity,
        float refuseThreshold,
        WandCastModifiers castModifiers,
        WandTemperament temperament,
        WandWoodAppearance appearance,
        Optional<WoodMaking> making,
        Optional<TagKey<Block>> carvingBlockTag) {
    public static final Codec<WandWoodDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("display_name").forGetter(WandWoodDefinition::displayName),
            Codec.STRING.listOf().fieldOf("affinity_tags").forGetter(WandWoodDefinition::affinityTags),
            Codec.unboundedMap(Codec.STRING, Codec.FLOAT).fieldOf("spell_modifiers").forGetter(WandWoodDefinition::spellModifiers),
            Codec.STRING.listOf().fieldOf("personality_affinity").forGetter(WandWoodDefinition::personalityAffinity),
            Codec.STRING.fieldOf("rarity").forGetter(WandWoodDefinition::rarity),
            Codec.FLOAT.optionalFieldOf("refuse_threshold", 0.2f).forGetter(WandWoodDefinition::refuseThreshold),
            WandCastModifiers.CODEC.optionalFieldOf("cast_modifiers", WandCastModifiers.NEUTRAL)
                    .forGetter(WandWoodDefinition::castModifiers),
            WandTemperament.CODEC.optionalFieldOf("temperament", WandTemperament.NEUTRAL)
                    .forGetter(WandWoodDefinition::temperament),
            WandWoodAppearance.CODEC.optionalFieldOf("appearance", WandWoodAppearance.NONE)
                    .forGetter(WandWoodDefinition::appearance),
            WoodMaking.CODEC.optionalFieldOf("making").forGetter(WandWoodDefinition::making),
            TagKey.codec(Registries.BLOCK).optionalFieldOf("carving_block_tag")
                    .forGetter(WandWoodDefinition::carvingBlockTag)
    ).apply(instance, WandWoodDefinition::new));

    public WandWoodDefinition(Component displayName, List<String> affinityTags, Map<String, Float> spellModifiers,
                              List<String> personalityAffinity, String rarity, float refuseThreshold,
                              WandCastModifiers castModifiers, WandTemperament temperament,
                              WandWoodAppearance appearance, Optional<WoodMaking> making) {
        this(displayName, affinityTags, spellModifiers, personalityAffinity, rarity, refuseThreshold, castModifiers,
                temperament, appearance, making, Optional.empty());
    }

    /** A wood with no {@code making} block: it is made at the stand-in for its rarity. */
    public WandWoodDefinition(Component displayName, List<String> affinityTags, Map<String, Float> spellModifiers,
                              List<String> personalityAffinity, String rarity, float refuseThreshold,
                              WandCastModifiers castModifiers, WandTemperament temperament,
                              WandWoodAppearance appearance) {
        this(displayName, affinityTags, spellModifiers, personalityAffinity, rarity, refuseThreshold, castModifiers,
                temperament, appearance, Optional.empty(), Optional.empty());
    }
}
