package at.koopro.wizardsandbeasts.skill.vocation;

import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.skill.SkillSystemAPI;
import at.koopro.wizardsandbeasts.skill.SkillTreeId;
import at.koopro.wizardsandbeasts.skill.build.BuildRules;
import at.koopro.wizardsandbeasts.skill.build.Builds;
import at.koopro.wizardsandbeasts.sync.PlayerStateSyncService;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Owns every change to a player's vocation. Pure queries live in {@link VocationHelper}, the rule in
 * {@link VocationPath}.
 *
 * <p>The vocation follows the leading path through the skill web: nobody declares one. What it carries is unchanged
 * ({@code commitmentEffects} and the {@code grantedAbilities} flags), and it still gates nothing.
 */
@NullMarked
public final class VocationManager {

    /** Outcome of setting a vocation by hand: every distinct refusal the command names. */
    public enum CommitResult {
        OK,
        MODULE_DISABLED,
        UNKNOWN_VOCATION,
        DARK_ARTS_DISABLED,
        /** The build's mechanics live in a module that is switched off. */
        BUILD_SEALED,
        /** The player holds another build's capstone; their vocation follows their mastery. */
        MASTERY_HELD,
        /** The vocation's O.W.L. is not held at the grade it asks (D2). */
        OWL_GRADE_SHORT
    }

    private static final String FOLLOW = "vocation.wizards_and_beasts.follow.";

    private VocationManager() {}

    /**
     * Sets the vocation by hand: the operator command and the tests. In play nobody declares one; it follows the web
     * ({@link #follow}), which also means the next change to the web decides again.
     */
    public static CommitResult commit(ServerPlayer player, Identifier vocationId) {
        if (!ModuleManager.isEnabled(Module.SKILL_TREES)) {
            return CommitResult.MODULE_DISABLED;
        }
        VocationDefinition vocation = VocationRegistry.get(vocationId);
        if (vocation == null) {
            return CommitResult.UNKNOWN_VOCATION;
        }
        if (vocation.tree() == SkillTreeId.DARK_ARTS && !ModuleManager.isEnabled(Module.DARK_ARTS)) {
            return CommitResult.DARK_ARTS_DISABLED;
        }
        if (vocation.archetype().filter(a -> !BuildRules.modulesOn(a, ModuleManager::isEnabled)).isPresent()) {
            return CommitResult.BUILD_SEALED;
        }
        // Identity follows mastery. A declaration used to be free to swap at will, which made a vocation's
        // label say nothing about the wizard wearing it. Once a capstone is held the declaration is that build's
        // until the capstone is unlearned.
        var held = BuildRules.heldCapstone(SkillSystemAPI.getSkillData(player).getUnlockedSkills(), Builds.all());
        if (held.isPresent() && !held.get().id().equals(vocationId)) {
            return CommitResult.MASTERY_HELD;
        }

        // O.W.L. gate (D2): one subject per vocation. A wizard already committed keeps what they hold.
        boolean alreadyHeld = VocationHelper.getPrimary(player).filter(vocationId::equals).isPresent();
        if (!alreadyHeld && !owlHeld(player, vocation)) {
            return CommitResult.OWL_GRADE_SHORT;
        }

        hold(player, Optional.of(vocationId));
        return CommitResult.OK;
    }

    /**
     * Brings the vocation in step with the web: the path that leads is the vocation ({@link VocationPath}). Called
     * wherever the answer can move — a node taken, forced or given back, an O.W.L. marked, a login — and quiet when
     * nothing moved, so calling it once too often costs a look and no packet.
     */
    public static void follow(ServerPlayer player) {
        if (!ModuleManager.isEnabled(Module.SKILL_TREES)) {
            return;
        }
        Optional<Identifier> current = VocationHelper.getPrimary(player);
        Optional<Identifier> leading = VocationPath.leading(Builds.profileOf(player), current,
                id -> pathOpen(player, id));
        if (leading.equals(current)) {
            return;
        }
        hold(player, leading);
        VocationDefinition now = leading.map(VocationRegistry::get).orElse(null);
        if (now != null) {
            PlayerFeedback.toast(player, NoticeKind.UNLOCK, now.displayName(), Component.translatable(FOLLOW + "now"));
        } else {
            PlayerFeedback.toast(player, NoticeKind.WARN, Component.translatable(FOLLOW + "none.title"),
                    Component.translatable(FOLLOW + "none.body"));
        }
    }

    /** Whether the path can name this wizard: its web is not switched off, and its O.W.L. is held or not asked. */
    private static boolean pathOpen(ServerPlayer player, Identifier vocationId) {
        VocationDefinition vocation = VocationRegistry.get(vocationId);
        return vocation != null && SkillSystemAPI.treeModuleOpen(vocation.tree()) && owlHeld(player, vocation);
    }

    /**
     * Whether the vocation's O.W.L. is held. With the O.W.L. module off there is no exam to sit, so the gate stands
     * open, like every other qualification gate ({@code education.QualificationGates}).
     */
    private static boolean owlHeld(ServerPlayer player, VocationDefinition vocation) {
        return vocation.owlGate().isEmpty() || !ModuleManager.isEnabled(Module.OWLS)
                || vocation.owlGate().get().metBy(player.getData(ModAttachments.OWL_DATA.get()).grades());
    }

    /** Stores the vocation and rebuilds everything derived from it. */
    private static void hold(ServerPlayer player, Optional<Identifier> vocationId) {
        player.setData(ModAttachments.VOCATION_DATA.get(), VocationHelper.getData(player).withPrimary(vocationId));
        // Rebuilt from scratch to stay idempotent. grantedAbilities flags are read live by VocationAbilityHooks.
        VocationEffectApplicator.removeAll(player);
        vocationId.map(VocationRegistry::get).ifPresent(v -> VocationEffectApplicator.apply(player, v));
        PlayerStateSyncService.syncVocations(player);
        PlayerStateSyncService.syncAbilityGrants(player); // a vocation adds and drops VOCATION-source grants
    }

    /** "Needs an O.W.L. in Charms at A or better.", for a refusal line. */
    public static Component owlShort(Identifier vocationId) {
        VocationDefinition vocation = VocationRegistry.get(vocationId);
        if (vocation == null || vocation.owlGate().isEmpty()) {
            return Component.translatable("vocation.wizards_and_beasts.commit.owl_short_any");
        }
        VocationDefinition.OwlGate gate = vocation.owlGate().get();
        return Component.translatable("vocation.wizards_and_beasts.commit.owl_short",
                Component.translatable(gate.subject().translationKey()), gate.grade().name());
    }

    /** Admin teardown: strip the profile, clear the vocation, resync. */
    public static void clear(ServerPlayer player) {
        VocationEffectApplicator.removeAll(player);
        player.setData(ModAttachments.VOCATION_DATA.get(), PlayerVocationData.EMPTY);
        PlayerStateSyncService.syncVocations(player);
        PlayerStateSyncService.syncAbilityGrants(player); // clear strips exactly the VOCATION-source grants
    }

    /** The vocation held (its definition), or null if none / undefined. */
    public static @Nullable VocationDefinition committed(ServerPlayer player) {
        return VocationHelper.getPrimary(player).map(VocationRegistry::get).orElse(null);
    }
}
