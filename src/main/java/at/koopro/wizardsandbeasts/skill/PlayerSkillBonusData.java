package at.koopro.wizardsandbeasts.skill;

import at.koopro.wizardsandbeasts.bestiary.BestiaryCategory;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.spell.core.SpellCategory;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.NonNull;

import java.util.Map;

public record PlayerSkillBonusData(
        Map<SpellCategory, Float> cooldownMultipliers,
        Map<SpellCategory, Float> damageMultipliers,
        Map<Identifier, Integer> spellGateOverrides,
        float broomSpeedBonus,
        Map<BestiaryCategory, Float> bestiaryXpMultipliers
) {
    public static final @NonNull PlayerSkillBonusData DEFAULT =
            new PlayerSkillBonusData(Map.of(), Map.of(), Map.of(), 0.0f, Map.of());

    private static final Codec<Map<SpellCategory, Float>> SPELL_CATEGORY_FLOAT_MAP_CODEC =
            Codec.unboundedMap(SpellCategory.CODEC, Codec.FLOAT);
    private static final Codec<Map<Identifier, Integer>> SPELL_GATE_MAP_CODEC =
            Codec.unboundedMap(Identifier.CODEC, Codec.INT);
    private static final Codec<Map<BestiaryCategory, Float>> BESTIARY_CATEGORY_FLOAT_MAP_CODEC =
            Codec.unboundedMap(BestiaryCategory.CODEC, Codec.FLOAT);

    public static final Codec<PlayerSkillBonusData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            SPELL_CATEGORY_FLOAT_MAP_CODEC.optionalFieldOf("cooldown_multipliers", Map.of()).forGetter(PlayerSkillBonusData::cooldownMultipliers),
            SPELL_CATEGORY_FLOAT_MAP_CODEC.optionalFieldOf("damage_multipliers", Map.of()).forGetter(PlayerSkillBonusData::damageMultipliers),
            SPELL_GATE_MAP_CODEC.optionalFieldOf("spell_gate_overrides", Map.of()).forGetter(PlayerSkillBonusData::spellGateOverrides),
            Codec.FLOAT.optionalFieldOf("broom_speed_bonus", 0.0f).forGetter(PlayerSkillBonusData::broomSpeedBonus),
            BESTIARY_CATEGORY_FLOAT_MAP_CODEC.optionalFieldOf("bestiary_xp_multipliers", Map.of()).forGetter(PlayerSkillBonusData::bestiaryXpMultipliers)
    ).apply(instance, PlayerSkillBonusData::new));

    /**
     * The local player's bonuses as the server last sent them ({@code SkillBonusSyncS2CPayload}). Kept here, not only
     * in the client cache, so that common code simulating on the client (broom flight) can read it without touching a
     * client class.
     */
    private static volatile @NonNull PlayerSkillBonusData localPlayer = DEFAULT;

    public static void setLocalPlayer(@NonNull PlayerSkillBonusData data) {
        localPlayer = data;
    }

    /**
     * The bonuses for a player on either side: the server's own record for a {@link ServerPlayer}, the synced copy for
     * the local player on a client. A client only ever simulates its own player, so that is the one it can ask about.
     */
    public static @NonNull PlayerSkillBonusData forEitherSide(Player player) {
        return player instanceof ServerPlayer serverPlayer ? forPlayer(serverPlayer) : localPlayer;
    }

    public static @NonNull PlayerSkillBonusData forPlayer(ServerPlayer player) {
        return player.getExistingData(ModAttachments.SKILL_BONUS_DATA.get()).orElse(DEFAULT);
    }
}
