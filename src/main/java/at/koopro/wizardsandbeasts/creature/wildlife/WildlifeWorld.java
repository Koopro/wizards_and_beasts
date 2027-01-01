package at.koopro.wizardsandbeasts.creature.wildlife;

import at.koopro.wizardsandbeasts.ability.PlayerAbilityHelper;
import at.koopro.wizardsandbeasts.bestiary.BestiaryDataHelper;
import at.koopro.wizardsandbeasts.bestiary.BestiaryEntry;
import at.koopro.wizardsandbeasts.bestiary.DiscoveryTier;
import at.koopro.wizardsandbeasts.heritage.HeritageAPI;
import at.koopro.wizardsandbeasts.skill.GameplayStat;
import at.koopro.wizardsandbeasts.skill.SkillSystemAPI;
import at.koopro.wizardsandbeasts.corruption.DarkCorruptionService;
import at.koopro.wizardsandbeasts.event.bestiary.BestiaryDiscoveryHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ServerLevelData;
import org.jspecify.annotations.NullMarked;

/**
 * Reads the world facts {@link WildlifeRules} decides on: what a player knows about a species, whether they have
 * killed one, how dark their soul is. The one place those lookups live, so the unicorn's goal, its grooming and the
 * game tests all ask the same question.
 */
@NullMarked
public final class WildlifeWorld {

    private WildlifeWorld() {}

    /** The deepest tier this player holds on any page describing {@code species}. */
    public static DiscoveryTier tierFor(Player player, EntityType<?> species) {
        DiscoveryTier best = DiscoveryTier.UNKNOWN;
        for (BestiaryEntry entry : BestiaryDiscoveryHandler.entriesFor(species)) {
            DiscoveryTier tier = BestiaryDataHelper.getTier(player, entry.id());
            if (tier.ordinal() > best.ordinal()) {
                best = tier;
            }
        }
        return best;
    }

    /**
     * Whether a wary creature of {@code species} lets this player near right now.
     *
     * <p>{@link GameplayStat#CREATURE_TRUST} counts as further study: a trained handler is met as though they
     * had watched this species longer than they have. It cannot make a slayer welcome — that check is its own.
     */
    public static boolean letsNear(Player player, EntityType<?> species, boolean puritySensitive, String slayerFlag) {
        boolean researched = at.koopro.wizardsandbeasts.bestiary.BestiaryDataHelper.researchComplete(player, species);
        return WildlifeRules.letsNear(trusted(player, species, tierFor(player, species)), player.isShiftKeyDown(),
                player.getMainHandItem().isEmpty(), puritySensitive, isSlayer(player, slayerFlag),
                DarkCorruptionService.get(player), researched);
    }

    /** Whether a purity-sensitive creature flees this player from further off. */
    public static boolean shuns(Player player, String slayerFlag) {
        return WildlifeRules.shuns(isSlayer(player, slayerFlag), DarkCorruptionService.get(player));
    }

    /**
     * {@code tier}, raised by however many tiers of handling the player has trained — and by one more for someone of
     * {@code creature_kinship}: a Squib, whom canon has keeping Kneazles and seeing what wizards walk past. Beasts
     * treat them as if they had watched a while longer; it opens the same doors study does, one step sooner, and
     * nothing that study could not.
     */
    private static DiscoveryTier trusted(Player player, EntityType<?> species, DiscoveryTier tier) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer server)) {
            return tier;
        }
        int kinship = HeritageAPI.getData(server).hasTrait(CREATURE_KINSHIP) ? 1 : 0;
        return WildlifeRules.trustedTier(tier, kinship + Math.round(
                SkillSystemAPI.getGameplayBonus(server, GameplayStat.CREATURE_TRUST)));
    }

    /** The lineage trait beasts answer to (Squibs). */
    public static final String CREATURE_KINSHIP = "creature_kinship";

    public static boolean isSlayer(Player player, String slayerFlag) {
        return !slayerFlag.isBlank() && PlayerAbilityHelper.hasAbilityFlag(player, slayerFlag);
    }

    /**
     * Whether rain is on its way to this level ({@link SignatureRules#rainComing}), read off the server's weather
     * clock. The Augurey cries on it and a Centaur reads it in the sky.
     */
    public static boolean rainComing(ServerLevel level) {
        return rainWithin(level, SignatureRules.AUGUREY_FORECAST_TICKS);
    }

    /** The same for whoever knows of it only {@code ticks} ahead. */
    public static boolean rainWithin(ServerLevel level, int ticks) {
        if (!(level.getLevelData() instanceof ServerLevelData data)) {
            return false;
        }
        boolean cycles = level.canHaveWeather() && level.getGameRules().get(GameRules.ADVANCE_WEATHER);
        return SignatureRules.rainWithin(ticks, cycles, level.isRaining(), data.getClearWeatherTime(), data.getRainTime());
    }
}
