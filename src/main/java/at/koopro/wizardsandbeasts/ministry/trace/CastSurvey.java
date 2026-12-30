package at.koopro.wizardsandbeasts.ministry.trace;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.bestiary.BestiaryEntry;
import at.koopro.wizardsandbeasts.bestiary.BestiaryEntryRegistry;
import at.koopro.wizardsandbeasts.map.MapLandmarkTags;
import at.koopro.wizardsandbeasts.ministry.MinistryRecords;
import at.koopro.wizardsandbeasts.ministry.licence.MinistryArea;
import at.koopro.wizardsandbeasts.ministry.licence.MinistryLicenceTags;
import at.koopro.wizardsandbeasts.util.ImmediateDanger;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import at.koopro.wizardsandbeasts.creature.bond.BondableBeast;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Looks around a cast and writes down what the law could care about. The only place in the Trace that reads
 * the world; everything it produces is a plain {@link CastScene}.
 *
 * <p>A witness must be able to see the caster — line of sight, awake, close enough for magic that visible.
 */
@NullMarked
public final class CastSurvey {

    /** Entities whose sighting of magic is a breach of secrecy. Villagers and wandering traders ship in it. */
    public static final TagKey<EntityType<?>> MUGGLES = TagKey.create(Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "muggles"));

    /** Ministry classification at which a creature is dangerous: XXXX, "dangerous / requires specialist knowledge". */
    public static final int DANGEROUS_RATING = 4;

    private CastSurvey() {}

    public static CastScene survey(ServerPlayer caster, SpellLaw law, long now) {
        ServerLevel level = caster.level();
        long ticksPerYear = MinistryTrace.ticksPerYear();
        boolean underage = WizardingAge.isUnderage(MinistryRecords.get(caster).ageAt(now, ticksPerYear));
        boolean atHogwarts = MinistryArea.isInside(level, caster.blockPosition(), MapLandmarkTags.HOGWARTS);

        // A discreet caster is noticed from less far off — the Dark Arts web's discretion line, and the one
        // thing it may buy against the Ministry. It never empties a room: a Muggle at your elbow still sees.
        double radius = TraceRules.witnessRadius(law.visibility(),
                at.koopro.wizardsandbeasts.skill.SkillSystemAPI.getGameplayBonus(
                        caster, at.koopro.wizardsandbeasts.skill.GameplayStat.TRACE_DISCRETION));
        AABB box = caster.getBoundingBox().inflate(radius);
        List<LivingEntity> muggles = level.getEntitiesOfClass(LivingEntity.class, box,
                entity -> isMuggle(entity) && sees(entity, caster, radius));
        List<LivingEntity> officialsSeeing = level.getEntitiesOfClass(LivingEntity.class, box,
                entity -> entity.getType().is(MinistryLicenceTags.MINISTRY_OFFICIALS) && sees(entity, caster, radius));
        int officials = officialsSeeing.size();
        List<UUID> witnessEntities = new ArrayList<>(muggles.size() + officials);
        muggles.forEach(muggle -> witnessEntities.add(muggle.getUUID()));
        officialsSeeing.forEach(official -> witnessEntities.add(official.getUUID()));

        int adultsNearby = 0;
        List<UUID> wizardWitnesses = new ArrayList<>();
        double presence = TraceRules.WIZARD_PRESENCE_RADIUS * TraceRules.WIZARD_PRESENCE_RADIUS;
        for (ServerPlayer other : level.players()) {
            if (other == caster || !other.isAlive() || other.isSpectator()) {
                continue;
            }
            if (other.distanceToSqr(caster) <= presence
                    && !WizardingAge.isUnderage(MinistryRecords.get(other).ageAt(now, ticksPerYear))) {
                adultsNearby++;
            }
            if (sees(other, caster, radius)) {
                wizardWitnesses.add(other.getUUID());
            }
        }

        boolean creatureSeen = !muggles.isEmpty() && dangerousCreatureInView(caster, level, box, muggles);
        boolean licensed = at.koopro.wizardsandbeasts.ministry.licence.MinistryLicences.has(caster,
                at.koopro.wizardsandbeasts.ministry.licence.LicenseType.RESTRICTED_MAGIC);
        return new CastScene(underage, ImmediateDanger.test(caster), atHogwarts, muggles.size(), adultsNearby,
                officials, creatureSeen, wizardWitnesses, witnessEntities, licensed);
    }

    /** A Muggle by the tag, less the villagers who practise a wizarding trade. */
    public static boolean isMuggle(Entity entity) {
        if (!entity.getType().is(MUGGLES)) {
            return false;
        }
        // A villager in a wizarding trade (wandmaker, apothecary, Ministry clerk) is no Muggle.
        return !(entity instanceof Villager villager)
                || villager.getVillagerData().profession().unwrapKey()
                        .map(key -> !key.identifier().getNamespace().equals(at.koopro.wizardsandbeasts.WizardsAndBeastsMod.MODID))
                        .orElse(true);
    }

    private static boolean sees(LivingEntity witness, Entity subject, double radius) {
        return witness != subject
                && witness.isAlive()
                && !witness.isSleeping()
                && witness.distanceToSqr(subject) <= radius * radius
                && witness.hasLineOfSight(subject);
    }

    /**
     * Whether a Muggle sees a dangerous creature the caster answers for. A wild one that happens to be about is nobody's
     * breach of the Statute: a wizard who defends a village from it must not be tried for having brought it.
     */
    private static boolean dangerousCreatureInView(ServerPlayer caster, ServerLevel level, AABB box, List<LivingEntity> muggles) {
        for (LivingEntity creature : level.getEntitiesOfClass(LivingEntity.class, box,
                entity -> entity.isAlive() && !(entity instanceof Player) && answersFor(caster, entity)
                        && ratingOf(entity) >= DANGEROUS_RATING)) {
            for (LivingEntity muggle : muggles) {
                if (muggle.hasLineOfSight(creature)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether {@code creature} is there with the wizard: bonded or tamed, ridden, or on their lead. */
    public static boolean answersFor(ServerPlayer wizard, LivingEntity creature) {
        return creature instanceof BondableBeast beast && beast.bondState().isOwnedBy(wizard.getUUID())
                || creature instanceof OwnableEntity owned && owned.getOwnerReference() != null
                        && owned.getOwnerReference().getUUID().equals(wizard.getUUID())
                || creature.hasPassenger(wizard)
                || creature instanceof Leashable leashed && leashed.getLeashHolder() == wizard;
    }

    /** The Ministry classification (1–5) of a creature by its bestiary entry, or 0 when it has none. */
    public static int ratingOf(Entity entity) {
        Identifier type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        for (BestiaryEntry entry : BestiaryEntryRegistry.getAll()) {
            Optional<Identifier> entityType = entry.entityType();
            if (entityType.isPresent() && entityType.get().equals(type)) {
                return entry.mmRating().orElse(0);
            }
        }
        return 0;
    }
}
