package at.koopro.wizardsandbeasts.spell.learning;

import at.koopro.wizardsandbeasts.corruption.DarkCorruptionService;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.ministry.trace.LegalClass;
import at.koopro.wizardsandbeasts.ministry.trace.SpellLaw;
import at.koopro.wizardsandbeasts.ministry.trace.SpellLawRegistry;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.skill.SkillTrees;
import at.koopro.wizardsandbeasts.skill.data.PlayerSkillData;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.util.PlayerScopedState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;

/**
 * What dark magic asks of the one who learns it, and what it does for the one who studied it.
 *
 * <p>A book teaches anybody who can read it. Harry had Sectumsempra out of the margin of a schoolbook and cast it
 * without knowing what it was for (<i>Half-Blood Prince</i> ch. 21, 24). What no book gives is the strength behind a
 * curse: his Cruciatus only knocked Bellatrix off her feet, because "you need to <i>mean</i> them" (<i>Order of the
 * Phoenix</i> ch. 36), and Moody doubted a whole class of Killing Curses would give him more than a nosebleed
 * (<i>Goblet of Fire</i> ch. 14). So the Dark Arts web is no longer in front of the book, it is behind the wand:
 *
 * <ul>
 *   <li>{@link LegalClass#UNRESTRICTED} and {@link LegalClass#RESTRICTED}: nothing. Restricted means the Ministry
 *       minds how Stupefy is <em>used</em>.</li>
 *   <li>{@link LegalClass#DARK}: at {@link #UNSTUDIED_POWER} until the caster has begun the Dark Arts.</li>
 *   <li>{@link LegalClass#UNFORGIVABLE}: the same until they have learned to hold a curse steady.</li>
 * </ul>
 *
 * <p>Nothing here is a second morality system. The classification is the existing datapack's, the study
 * is the existing skill web's, and the stain is the existing {@link DarkCorruptionService} — the same
 * one the web's own {@code dark_study} nodes pay into.
 */
@NullMarked
public final class DarkStudy {

    /**
     * Having begun the Dark Arts at all: the entry node of that web, and the cheapest thing in it.
     *
     * <p>Named rather than derived from a node count, because "you have started studying this" is a
     * sentence a player can be told, and "you have three nodes somewhere in this tree" is not.
     */
    public static final String STUDY_DARK_ARTS = "dark_knowledge";

    /**
     * Having learned to hold a curse steady.
     */
    public static final String STUDY_CURSE_CONTROL = "curse_control";

    /**
     * What reading a dark book costs, over and above what casting will.
     *
     * <p>Kept well under the skill web's own prices — {@code dark_knowledge} charges 2 corruption and
     * {@code avada_kedavra_unlock} charges 12 — because a book is a shortcut past the study, not a
     * replacement for it, and because the Ministry's real interest is in use rather than possession.
     * The point is that knowing changes you a little; casting changes you a lot.
     */
    private static final float STAIN_DARK = 1.0f;
    private static final float STAIN_UNFORGIVABLE = 4.0f;

    /** How strong dark magic is in the hands of somebody who only read about it. */
    public static final float UNSTUDIED_POWER = 0.5f;

    /** What a Killing Curse without the study behind it does: it hurts, and it does not kill a healthy man. */
    public static final float UNSTUDIED_KILLING_CURSE_DAMAGE = 6.0f;

    private static final long EXPLAIN_TICKS = 1200L;
    private static final PlayerScopedState<Long> EXPLAINED = PlayerScopedState.create("dark_study_explained");

    private DarkStudy() {}

    /** The law's reading of this spell, authored or derived from its category. Never null. */
    public static SpellLaw lawFor(Spell spell) {
        return SpellLawRegistry.lawFor(spell.getId(), spell.getCategory());
    }

    /** Whether this caster has the study behind {@code spell} that it asks for; true for ordinary magic. */
    public static boolean studied(ServerPlayer player, Spell spell) {
        return switch (lawFor(spell).legalClass()) {
            case UNRESTRICTED, RESTRICTED -> true;
            case DARK -> hasStudied(player, STUDY_DARK_ARTS);
            case UNFORGIVABLE -> hasStudied(player, STUDY_CURSE_CONTROL);
        };
    }

    /** What the caster's study leaves of the spell's damage and duration: 1, or {@link #UNSTUDIED_POWER}. */
    public static float power(ServerPlayer player, Spell spell) {
        return studied(player, spell) ? 1.0f : UNSTUDIED_POWER;
    }

    /** Tells a caster why their curse was so feeble; at most once a minute. */
    public static void explainWeakness(ServerPlayer player, Spell spell) {
        if (!studied(player, spell)
                && PlayerScopedState.throttle(EXPLAINED, player, player.level().getGameTime(), EXPLAIN_TICKS)) {
            PlayerFeedback.actionBar(player, Component.translatable("spell.wizards_and_beasts.unstudied"));
        }
    }

    /**
     * Marks a student who has just read something they should not have.
     *
     * <p>Called from the moment the spell is actually learned, never from the preview. Learning files
     * no Ministry incident and is not meant to: the Trace answers magic that was performed, and a
     * wizard who has read about a curse has not cast one. What it does is stain them, which is the
     * consequence the mod already models and which creatures, the Patronus and the wand all read.
     *
     * @return the corruption charged, for callers that want to report it
     */
    public static float stainForLearning(ServerPlayer player, Spell spell) {
        float stain = switch (lawFor(spell).legalClass()) {
            case UNRESTRICTED, RESTRICTED -> 0.0f;
            case DARK -> STAIN_DARK;
            case UNFORGIVABLE -> STAIN_UNFORGIVABLE;
        };
        if (stain > 0.0f) {
            DarkCorruptionService.accrue(player, stain);
        }
        return stain;
    }

    /**
     * Whether the player has taken a named node.
     *
     * <p>Fails open when the node is not in the loaded datapack at all: a pack that strips the Dark
     * Arts web should not leave dark spells weak for want of something that no longer exists.
     */
    private static boolean hasStudied(ServerPlayer player, String skillId) {
        if (SkillTrees.byId(skillId) == null) {
            return true;
        }
        PlayerSkillData skills = player.getData(ModAttachments.SKILL_DATA.get());
        return skills.hasSkill(skillId);
    }
}
