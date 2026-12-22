package at.koopro.wizardsandbeasts.skill.vocation;

import at.koopro.wizardsandbeasts.skill.build.BuildProfile;
import at.koopro.wizardsandbeasts.skill.build.BuildTier;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Which vocation a wizard's web gives them. A vocation is not declared any more: it follows the path that leads.
 *
 * <ol>
 *   <li>A capstone settles it. Its build is the vocation until the capstone is given back.</li>
 *   <li>Otherwise the path needs a node past its early tier (the early nodes are what everyone passes through) and
 *       its O.W.L.; of those that qualify, the one walked furthest leads.</li>
 *   <li>A tie changes nothing: the vocation held keeps its place until another path is truly ahead.</li>
 * </ol>
 *
 * <p>Pure over its arguments, so the screen can ask the same question the server answers.
 */
@NullMarked
public final class VocationPath {

    private VocationPath() {}

    /**
     * @param profile what the web says ({@code Builds.profileOf}); its pathways come sorted by score, best first
     * @param current the vocation held now
     * @param open    whether a path's own gate (its O.W.L., its module) is met
     * @return the vocation to hold, or empty when no path qualifies
     */
    public static Optional<Identifier> leading(BuildProfile profile, Optional<Identifier> current,
                                               Predicate<Identifier> open) {
        if (profile.status() == BuildProfile.Status.MASTER && profile.current() != null) {
            return Optional.of(profile.current().id());
        }
        List<BuildProfile.PathwayProgress> able = profile.pathways().stream()
                .filter(VocationPath::pastEarly)
                .filter(path -> open.test(path.archetype().id()))
                .toList();
        if (able.isEmpty()) {
            return Optional.empty();
        }
        int best = able.stream().mapToInt(BuildProfile.PathwayProgress::score).max().orElse(0);
        List<Identifier> level = able.stream().filter(path -> path.score() == best)
                .map(path -> path.archetype().id()).toList();
        return current.filter(level::contains).or(() -> Optional.of(level.get(0)));
    }

    /** Whether the wizard has gone beyond the nodes every build shares: one middle or advanced node is enough. */
    public static boolean pastEarly(BuildProfile.PathwayProgress path) {
        return path.count(BuildTier.MID) + path.count(BuildTier.ADVANCED) > 0;
    }
}
