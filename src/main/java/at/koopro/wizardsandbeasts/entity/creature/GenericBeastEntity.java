package at.koopro.wizardsandbeasts.entity.creature;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.creature.profile.CombatProfile;
import at.koopro.wizardsandbeasts.creature.profile.CreatureBehaviour;
import at.koopro.wizardsandbeasts.creature.profile.CreatureReaction;
import at.koopro.wizardsandbeasts.creature.profile.IdleProfile;
import at.koopro.wizardsandbeasts.creature.profile.SoundProfile;
import at.koopro.wizardsandbeasts.creature.CreatureDefinition;
import at.koopro.wizardsandbeasts.creature.CreatureDefinitionRegistry;
import at.koopro.wizardsandbeasts.creature.Temperament;
import at.koopro.wizardsandbeasts.creature.Trait;
import at.koopro.wizardsandbeasts.creature.ability.CreatureAbility;
import at.koopro.wizardsandbeasts.creature.ability.FireAffinity;
import at.koopro.wizardsandbeasts.creature.bond.BondProfile;
import at.koopro.wizardsandbeasts.creature.bond.BondState;
import at.koopro.wizardsandbeasts.creature.bond.BondableBeast;
import at.koopro.wizardsandbeasts.creature.bond.FollowBondedOwnerGoal;
import at.koopro.wizardsandbeasts.creature.schedule.AiCadence;
import at.koopro.wizardsandbeasts.entity.GeoEntityBase;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.util.AnimHelper;
import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.object.PlayState;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Shared base for data-configured GeckoLib creatures. The concrete {@code EntityType} is registered
 * per creature ({@code ModCreatures}); this class learns which creature it is at runtime from its
 * {@code EntityType} registry key, then drives attributes, goals and on-hit effects from its
 * {@link CreatureDefinition} ({@link Temperament} + {@link Trait} vocabulary). No bespoke per-creature
 * subclass exists — only the four locomotion subclasses, which supply movement goals + animation.
 */
public abstract class GenericBeastEntity extends GeoEntityBase implements BondableBeast,
        at.koopro.wizardsandbeasts.creature.variant.VariantHolder,
        at.koopro.wizardsandbeasts.creature.profile.HasActivity {

    /**
     * Controller for one-shot reaction clips. Named distinctly from {@code dragon_action},
     * {@code thestral_action} and {@code goblin_action} so a subclass that adds its own action
     * controller does not collide with this one.
     */
    public static final String BEAST_ACTION_CONTROLLER = "beast_action";

    /**
     * Clip names tried, in order, when this creature lands a melee hit.
     *
     * <p>A list rather than the single {@code "attack"} this used to be, because the built rigs did not
     * agree on the name: the basilisk's melee clip is {@code strike}, a dragon's is {@code bite}. Those
     * clips were on disk and unreachable — {@code attack} was the only name asked for, so the animator's
     * work simply never played. The first name the creature declares wins.
     */
    private static final List<String> CLIPS_ATTACK = List.of("attack", "strike", "bite", "lunge");

    /** Clip fired on taking damage, when the creature declares it. */
    private static final List<String> CLIPS_HIT = List.of("hit", "flinch");
    /**
     * Death. No rig declares one of these yet, which is the point: the hook exists so that adding a
     * {@code death} clip to a rig is the only step needed, with no Java change per creature.
     */
    private static final List<String> CLIPS_DEATH = List.of("death", "die", "collapse");
    /** A guard against a blow: crouch, ears back, spines out. Played instead of a flinch, see {@link #DEFEND_CHANCE}. */
    private static final List<String> CLIPS_DEFEND = List.of("defend");
    /** Springing clear after its own blow. */
    private static final List<String> CLIPS_EVADE = List.of("evade");

    /**
     * Clip played with the creature's ambient noise: the ghoul's groan, the basilisk's hiss, the
     * werewolf's howl. Same problem as {@link #CLIPS_ATTACK} — all three were animated and none of them
     * had a caller.
     */
    private static final List<String> CLIPS_AMBIENT = List.of("groan", "hiss", "howl", "call", "song");

    /** Niffler-grade theft: stacks lifted from players, carried until the beast dies. */
    private static final int MAX_CARRIED = 8;
    private final List<ItemStack> carried = new ArrayList<>();

    @Nullable
    private Set<Trait> cachedTraits;

    /**
     * {@link #definition()} and {@link #hasFireImmuneAbility()}, remembered against the registry map they were read
     * from. Vanilla asks {@code fireImmune()} many times per tick, and each answer was an entity-type registry
     * lookup, a definitions-map lookup and a walk of the ability list — about 1% of the server thread in the perf
     * scenario. A reload swaps the registry's map, so comparing identities is an exact staleness test: nothing
     * here can outlive the definitions it came from (documentation/audits/2026-09_PERFORMANCE_AUDIT.md).
     */
    @Nullable
    private Map<Identifier, CreatureDefinition> definitionSource;
    @Nullable
    private CreatureDefinition cachedDefinition;
    @Nullable
    private CreatureDefinition fireImmunitySource;
    private boolean cachedFireImmuneAbility;

    /**
     * Per-entity scratch counters for the ability layer. {@code fireDryTicks}/{@code waterDryTicks} are the
     * {@link FireAffinity}/{@code WaterAffinity} dry-out timers. Cooldown-gated abilities each own a private
     * string key into {@link #abilityCooldowns} (blink, camouflage reveal, signature bursts) so multiple
     * cooldown abilities on one beast never collide. Persisted via save data (mirroring {@code CarriedLoot});
     * abilities own the read/write, the entity owns storage.
     */
    private int fireDryTicks;
    private int waterDryTicks;
    private final Map<String, Integer> abilityCooldowns = new HashMap<>();

    /** Codec for the keyed cooldown map's save form ({@code {key:ticks}}). */
    private static final Codec<Map<String, Integer>> COOLDOWNS_CODEC =
            Codec.unboundedMap(Codec.STRING, Codec.INT);

    /**
     * The one modifier every size ability writes, so two of them can never each think they own the
     * creature's size. Transient: it is recomputed within a few ticks of loading anyway, and a
     * persisted copy would fight a datapack that later changes the range.
     */
    private static final Identifier SIZE_SCALE_ID =
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "creature_size");

    /**
     * Render-only ARGB tint, synced to the client for {@code Tint}-style colour abilities (obscurus smoke,
     * ashwinder ember-pulse). Default {@code 0xFFFFFFFF} (opaque white) = no tint; multiplied into the model
     * colour by the renderer through render-state, never read live at render time.
     */
    private static final EntityDataAccessor<Integer> DATA_TINT =
            SynchedEntityData.defineId(GenericBeastEntity.class, EntityDataSerializers.INT);

    /**
     * Render-only disguise flag, synced to the client, for {@code LureDisguise}-style abilities (the
     * Kelpie's tame-horse guise). Default {@code false} = true form. Also gates {@link #mobInteract} —
     * while disguised and riderless, interacting mounts the player, matching a normal rideable mob.
     */
    private static final EntityDataAccessor<Boolean> DATA_DISGUISED =
            SynchedEntityData.defineId(GenericBeastEntity.class, EntityDataSerializers.BOOLEAN);

    /**
     * Bond level, synced for the client, defined once here for all ninety-six data-driven creatures.
     *
     * <p>Declaring it on the shared base rather than per creature is what makes the relationship
     * layer cost no Java at all: a data-driven creature opts in by shipping
     * {@code data/wizards_and_beasts/creature_bonds/<id>.json} and nothing else. The Hippogriff is
     * the first to do it.
     */
    private static final EntityDataAccessor<Integer> DATA_BOND_LEVEL =
            SynchedEntityData.defineId(GenericBeastEntity.class, EntityDataSerializers.INT);

    /**
     * The shape this creature is wearing ({@link Guise#encode}), or {@code ""} for its own. Synced so the renderer can
     * draw the borrowed model and the movement controller play its clips; set server-side by shapeshifting abilities
     * (the Boggart's). Not saved: a shapeshifter decides its shape from who is looking, every time.
     */
    private static final EntityDataAccessor<String> DATA_GUISE =
            SynchedEntityData.defineId(GenericBeastEntity.class, EntityDataSerializers.STRING);

    /**
     * What it is visibly doing ({@link at.koopro.wizardsandbeasts.creature.profile.CreatureActivity}), written by the
     * ecology goal on the server and read by the movement controller on the client. Not saved.
     */
    /** Client only: ticks since the last footfall (CreatureFx). */
    private int fxStrideClock;

    /** Which of its definition's coats (Coats) this creature wears; 0 = the base coat. Rolled once, at spawn. */
    private static final EntityDataAccessor<Integer> DATA_COAT =
            SynchedEntityData.defineId(GenericBeastEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_ACTIVITY =
            SynchedEntityData.defineId(GenericBeastEntity.class, EntityDataSerializers.BYTE);

    private final BondState bond = new BondState();

    protected GenericBeastEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        if (!level.isClientSide()) {
            applyDefinition();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TINT, 0xFFFFFFFF);
        builder.define(DATA_DISGUISED, false);
        builder.define(DATA_BOND_LEVEL, 0);
        builder.define(DATA_GUISE, "");
        builder.define(DATA_ACTIVITY, at.koopro.wizardsandbeasts.creature.profile.CreatureActivity.IDLE.id());
        builder.define(DATA_COAT, 0);
    }

    // ── coats (cosmetic variants from the definition JSON) ─────────────────────

    private java.util.List<at.koopro.wizardsandbeasts.creature.variant.Coats.DataCoat> coats() {
        return at.koopro.wizardsandbeasts.creature.variant.Coats.of(creatureId().getPath());
    }

    /** The coat's texture sub-path under {@code textures/entity/} ({@code kneazle/smoke}), or null for the base coat. */
    public @Nullable String coatTexture() {
        int index = entityData.get(DATA_COAT);
        if (index <= 0) {
            return null;
        }
        var all = coats();
        return index < all.size() ? all.get(index).texture() : null;
    }

    /**
     * The coat as a variant. Creatures with a Java coat enum (Hippogriff, Kelpie) override this; for the rest it is
     * the data coat, or a base placeholder when the definition declares none.
     */
    @Override
    public at.koopro.wizardsandbeasts.creature.variant.CreatureVariant variant() {
        var all = coats();
        int index = entityData.get(DATA_COAT);
        return all.isEmpty() ? new at.koopro.wizardsandbeasts.creature.variant.Coats.DataCoat("base", 0, 100, null)
                : all.get(Math.max(0, Math.min(index, all.size() - 1)));
    }

    @Override
    public boolean applyVariant(String variantId) {
        for (var coat : coats()) {
            if (coat.variantId().equals(variantId)) {
                entityData.set(DATA_COAT, coat.index());
                return true;
            }
        }
        return false;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level, DifficultyInstance difficulty,
            EntitySpawnReason reason, @Nullable SpawnGroupData data) {
        // Rolled once, here and not in the constructor (which also runs on every chunk load), under the server's
        // creature rules: a disabled coat is never rolled, an overridden weight replaces the authored one.
        var all = coats();
        if (!all.isEmpty()) {
            var coat = at.koopro.wizardsandbeasts.creature.variant.CreatureVariants.roll(creatureId().getPath(),
                    all.toArray(new at.koopro.wizardsandbeasts.creature.variant.Coats.DataCoat[0]), getRandom());
            entityData.set(DATA_COAT, coat.index());
        }
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    @Override
    public at.koopro.wizardsandbeasts.creature.profile.CreatureActivity activity() {
        return at.koopro.wizardsandbeasts.creature.profile.CreatureActivity.byId(entityData.get(DATA_ACTIVITY));
    }

    @Override
    public void setActivity(at.koopro.wizardsandbeasts.creature.profile.CreatureActivity activity) {
        entityData.set(DATA_ACTIVITY, activity.id());
    }

    // ── bond layer ────────────────────────────────────────────────────────────

    @Override
    public BondState bondState() {
        return bond;
    }

    @Override
    public void setSyncedBondLevel(int level) {
        this.entityData.set(DATA_BOND_LEVEL, level);
    }

    @Override
    public int getSyncedBondLevel() {
        return this.entityData.get(DATA_BOND_LEVEL);
    }

    /**
     * The size a size ability has asked for ({@code 1.0} = the creature's declared body).
     *
     * <p>Read back from the modifier rather than from {@link #getScale()}, which is the composed
     * total — a juvenile's base scale, this, and any {@code Engorgio} on top of both. An ability
     * easing its own value has to see its own value.
     */
    public float getSizeScale() {
        AttributeInstance instance = getAttribute(Attributes.SCALE);
        if (instance == null) {
            return 1.0f;
        }
        AttributeModifier modifier = instance.getModifier(SIZE_SCALE_ID);
        return modifier == null ? 1.0f : (float) (1.0 + modifier.amount());
    }

    /**
     * Resize this creature — hitbox and model both.
     *
     * <p>{@code Attributes.SCALE} is the whole of it: the bounding box is
     * {@code getDefaultDimensions(pose).scale(getScale())}, and GeckoLib multiplies the rendered model
     * by the same number. Nothing else has to be told.
     *
     * <p>{@code ADD_MULTIPLIED_BASE} rather than a base-value write, so this composes with the base a
     * juvenile's {@code BondBreeding} sets instead of overwriting it — a half-grown Occamy that
     * swells still ends up half-grown.
     *
     * <p>The explicit {@link #refreshDimensions()} is <b>not</b> redundant, which a game test had to
     * prove. Vanilla does call it on a {@code SCALE} change, but from {@code refreshDirtyAttributes()}
     * during the entity's own tick — so between the write and the next tick the entity reports the new
     * scale and the <em>old</em> box, and every collision, attack reach and suffocation check in that
     * window uses a body the creature no longer has. {@code SizeSystemAPI.applyProfile} refreshes by
     * hand for the same reason.
     */
    public void applySizeScale(float scale) {
        AttributeInstance instance = getAttribute(Attributes.SCALE);
        if (instance == null) {
            return;
        }
        instance.removeModifier(SIZE_SCALE_ID);
        if (scale != 1.0f) {
            instance.addTransientModifier(new AttributeModifier(
                    SIZE_SCALE_ID, scale - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        refreshDimensions();
    }

    /** Render-only ARGB tint (0xFFFFFFFF = none). Set server-side by colour abilities, read on the renderer. */
    public int getTint() {
        return this.entityData.get(DATA_TINT);
    }

    public void setTint(int argb) {
        this.entityData.set(DATA_TINT, argb);
    }

    /** The shape it wears ({@link Guise#encode}), {@code ""} for its own. */
    public String getGuise() {
        return this.entityData.get(DATA_GUISE);
    }

    public void setGuise(String guise) {
        this.entityData.set(DATA_GUISE, guise);
    }

    /** True while a {@code LureDisguise} ability has this beast hiding as something harmless. */
    public boolean isDisguised() {
        return this.entityData.get(DATA_DISGUISED);
    }

    public void setDisguised(boolean disguised) {
        this.entityData.set(DATA_DISGUISED, disguised);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (isDisguised() && getPassengers().isEmpty() && !level().isClientSide()) {
            player.startRiding(this);
            return InteractionResult.SUCCESS;
        }
        // Abilities first: a unicorn that lets itself be groomed, a demiguise caught.
        if (!level().isClientSide() && ModuleManager.isEnabled(Module.CREATURES)) {
            for (CreatureAbility ability : abilities()) {
                InteractionResult answered = ability.onInteract(this, player, hand);
                if (answered != InteractionResult.PASS) {
                    return answered;
                }
            }
        }
        // Only creatures with a bond profile get past this; every other item and every other
        // creature falls straight through to the default interaction.
        InteractionResult fed = offerBondFood(player, hand);
        return fed != InteractionResult.PASS ? fed : super.mobInteract(player, hand);
    }

    /** The creature id == this entity type's registry key (e.g. {@code wizards_and_beasts:unicorn}). */
    public Identifier creatureId() {
        return BuiltInRegistries.ENTITY_TYPE.getKey(getType());
    }

    /** Short path used for the animation/model/texture name convention (e.g. {@code unicorn}). */
    protected String assetName() {
        return creatureId().getPath();
    }

    @Nullable
    protected CreatureDefinition definition() {
        Map<Identifier, CreatureDefinition> current = CreatureDefinitionRegistry.snapshot();
        if (current != definitionSource) {
            cachedDefinition = current.get(creatureId());
            definitionSource = current;
        }
        return cachedDefinition;
    }

    protected Temperament temperament() {
        CreatureDefinition def = definition();
        return def != null ? def.temperament() : Temperament.NEUTRAL;
    }

    protected Set<Trait> traits() {
        if (cachedTraits == null) {
            CreatureDefinition def = definition();
            cachedTraits = (def == null || def.traits().isEmpty())
                    ? EnumSet.noneOf(Trait.class)
                    : EnumSet.copyOf(def.traits());
        }
        return cachedTraits;
    }

    public boolean has(Trait trait) {
        return traits().contains(trait);
    }

    // ── ability layer ─────────────────────────────────────────────────────────

    /** This creature's datapack-declared abilities (empty when the definition is missing or omits them). */
    /** Whether this creature's definition gives it an ability of {@code type}. */
    public boolean hasAbility(CreatureAbility.Type type) {
        for (CreatureAbility ability : abilities()) {
            if (ability.type() == type) {
                return true;
            }
        }
        return false;
    }

    /** This creature's first ability of the given class, or {@code null}. */
    public <A extends CreatureAbility> @Nullable A abilityOf(Class<A> kind) {
        for (CreatureAbility ability : abilities()) {
            if (kind.isInstance(ability)) {
                return kind.cast(ability);
            }
        }
        return null;
    }

    /** Whether this creature hunts people unprovoked ({@code HOSTILE} temperament). */
    public boolean isNaturallyHostile() {
        return temperament() == Temperament.HOSTILE;
    }

    protected List<CreatureAbility> abilities() {
        CreatureDefinition def = definition();
        return def != null ? def.abilities() : List.of();
    }

    /** {@link FireAffinity} dry-out counter accessor — owned here, mutated by the ability. */
    public int getFireDryTicks() {
        return fireDryTicks;
    }

    public void setFireDryTicks(int ticks) {
        this.fireDryTicks = ticks;
    }

    /** {@code WaterAffinity} dry-out counter accessor. */
    public int getWaterDryTicks() {
        return waterDryTicks;
    }

    public void setWaterDryTicks(int ticks) {
        this.waterDryTicks = ticks;
    }

    /**
     * Remaining ticks on the named ability cooldown ({@code 0} when absent). Each cooldown-gated ability
     * owns a private key so abilities on the same beast never share a timer. Decremented each server tick.
     */
    public int getCooldown(String key) {
        return abilityCooldowns.getOrDefault(key, 0);
    }

    /** Arm (or clear, when {@code ticks <= 0}) the named ability cooldown. */
    public void setCooldown(String key, int ticks) {
        if (ticks > 0) {
            abilityCooldowns.put(key, ticks);
        } else {
            abilityCooldowns.remove(key);
        }
    }

    // ── attributes ──────────────────────────────────────────────────────────

    /** Override the registered baseline attributes with this creature's definition values (server-side). */
    protected void applyDefinition() {
        CreatureDefinition def = definition();
        if (def == null) {
            return;
        }
        setBase(Attributes.MAX_HEALTH, def.maxHealth());
        setBase(Attributes.MOVEMENT_SPEED, def.movementSpeed());
        setBase(Attributes.FOLLOW_RANGE, def.followRange());
        if (def.flyingSpeed() > 0) {
            setBase(Attributes.FLYING_SPEED, def.flyingSpeed());
        }
        if (def.attackDamage() > 0) {
            setBase(Attributes.ATTACK_DAMAGE, def.attackDamage());
        }
        applyBodyScale(def.scale());
        setHealth(getMaxHealth());
    }

    private void setBase(Holder<Attribute> attribute, double value) {
        AttributeInstance instance = getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    // ── behaviour profiles ────────────────────────────────────────────────────

    /**
     * The declared body size of this species, as opposed to a size an ability is currently imposing.
     *
     * <p>A separate modifier id from {@code SIZE_SCALE_ID} on purpose: that one belongs to the
     * abilities — the Occamy's choranaptyxis eases it every tick — and sharing an id would mean a
     * growing Occamy erasing its own species scale, or a datapack edit erasing the Occamy's growth.
     * Two ids compose, which is what {@link #applySizeScale}'s own javadoc already describes as the
     * intended stack: a species body, an ability on top of it, an Engorgio on top of both.
     */
    private static final Identifier BODY_SCALE_ID =
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "creature_body_scale");

    protected void applyBodyScale(float scale) {
        AttributeInstance instance = getAttribute(Attributes.SCALE);
        if (instance == null) {
            return;
        }
        instance.removeModifier(BODY_SCALE_ID);
        if (scale != 1.0f) {
            instance.addTransientModifier(new AttributeModifier(
                    BODY_SCALE_ID, scale - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        refreshDimensions();
    }

    /** This creature's behaviour block, or an empty one. Never null, so callers need no branch. */
    public CreatureBehaviour behaviour() {
        CreatureDefinition def = definition();
        return def == null ? CreatureBehaviour.EMPTY : def.behaviour();
    }

    /** What this creature does when nothing is happening. Falls back to its body plan's profile. */
    public IdleProfile idleProfile() {
        CreatureDefinition def = definition();
        return def == null
                ? IdleProfile.NONE
                : def.behaviour().idleOrDefault(def.bodyPlan());
    }

    /** Its rhythm in a fight. {@code CombatProfile.DEFAULT} is exactly the old shared behaviour. */
    public CombatProfile combatProfile() {
        return behaviour().combatOrDefault();
    }

    /** Its voice, or {@code SoundProfile.SILENT}. Silence is a choice, not a missing value. */
    public SoundProfile soundProfile() {
        return behaviour().sounds().orElse(SoundProfile.SILENT);
    }

    /**
     * How this creature answers a stimulus, or {@code IGNORE} when it has declared no opinion.
     *
     * <p>The reaction framework's single entry point. Nothing raises most stimuli yet — that is
     * deliberate, the framework lands before the events do — so this is the seam a later pass wires
     * the cast pipeline and the death broadcast into, rather than a second behaviour system.
     */
    public CreatureReaction.Response reactionTo(CreatureReaction.Stimulus stimulus) {
        for (CreatureReaction reaction : behaviour().reactions()) {
            if (reaction.stimulus() == stimulus) {
                return reaction.response();
            }
        }
        return CreatureReaction.Response.IGNORE;
    }

    /** The radius at which this creature notices {@code stimulus}, or 0 when it does not. */
    public double reactionRadius(CreatureReaction.Stimulus stimulus) {
        for (CreatureReaction reaction : behaviour().reactions()) {
            if (reaction.stimulus() == stimulus) {
                return reaction.radius();
            }
        }
        return 0.0;
    }

    /** Public view of the declared clip list, for goals that must filter before they start. */
    public List<String> declaredClipNames() {
        return declaredClips();
    }

    // ── goals ───────────────────────────────────────────────────────────────

    @Override
    protected final void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        addMovementGoals();
        wireBehaviourGoals();
        // Below the wander and every combat goal, above only the look goals: idle punctuation must
        // lose to anything that matters. Self-gates on having a playable clip, so a creature whose
        // rig declares none never starts it.
        goalSelector.addGoal(8, new at.koopro.wizardsandbeasts.entity.creature.ai.CreatureIdleGoal(this));
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 7.0f));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        // Always registered, never conditional on a profile existing right now: goals are wired once
        // at construction, and a datapack reload that adds a bond profile must reach creatures that
        // are already in the world. The goal self-gates instead — it does nothing without a profile.
        goalSelector.addGoal(6, new FollowBondedOwnerGoal<>(this));
        // Companion modes (stay, rest, patrol, defend): live-gated on the companion profile, inert without one.
        at.koopro.wizardsandbeasts.creature.companion.CompanionGoals.register(this, goalSelector, targetSelector);
        // Ecology: predator, prey, herd, territory, night (creature_ecology/<id>.json). Always registered and
        // reading the profile live, like the bond goal above; a creature with no ecology file never starts it.
        goalSelector.addGoal(3, new at.koopro.wizardsandbeasts.creature.ecology.EcologyGoal(this, java.util.Set.of()));
        // Ability-contributed goals. Always registered; each goal self-gates on Module.CREATURES at canUse().
        for (CreatureAbility ability : abilities()) {
            ability.registerGoals(this, goalSelector);
        }
    }

    /** Subclass hook: add the locomotion-specific wander goal (stroll / fly / swim). */
    protected abstract void addMovementGoals();

    private void wireBehaviourGoals() {
        Temperament temperament = temperament();
        boolean canMelee = definition() != null && definition().attackDamage() > 0;
        boolean charge = has(Trait.CHARGE);

        if (temperament == Temperament.PASSIVE || has(Trait.FEARFUL)) {
            goalSelector.addGoal(1, new PanicGoal(this, 1.4));
        }
        if (has(Trait.FEARFUL)) {
            goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, 8.0f, 1.0, 1.3));
        }
        if (has(Trait.FIRE_BREATH)) {
            goalSelector.addGoal(3, new at.koopro.wizardsandbeasts.entity.creature.ai.BreatheFireGoal(this));
        }
        if (has(Trait.DEATH_GAZE)) {
            goalSelector.addGoal(3, new at.koopro.wizardsandbeasts.entity.creature.ai.DeathGazeGoal(this));
        }
        if (has(Trait.COCKCROW_WEAKNESS)) {
            goalSelector.addGoal(3, new at.koopro.wizardsandbeasts.entity.creature.ai.RoosterCrowWeaknessGoal(this));
        }
        if (canMelee && temperament != Temperament.PASSIVE) {
            // Approach speed comes from the combat profile, whose default is exactly the old figure,
            // so a creature that declares no profile closes at precisely the speed it always did.
            // CHARGE still wins, because it is a trait thirteen creatures already rely on.
            CombatProfile combat = combatProfile();
            if (combat.isDefault()) {
                double approach = charge ? 1.45 : combat.approachSpeed();
                MeleeAttackGoal melee = new MeleeAttackGoal(this, approach, true);
                // The body only, like CreatureCombatGoal. Vanilla's melee also claims the gaze, and the ranged and
                // breath goals above it hold the gaze whenever their target is in range, which locked melee out
                // for as long as the creature could shoot: a merperson or snallygaster never closed.
                melee.setFlags(java.util.EnumSet.of(net.minecraft.world.entity.ai.goal.Goal.Flag.MOVE));
                goalSelector.addGoal(4, melee);
            } else {
                // A declared profile is fought as declared: windup, recovery, range and retreat (BR-4).
                goalSelector.addGoal(4, new at.koopro.wizardsandbeasts.entity.creature.ai.CreatureCombatGoal(
                        this, combat, charge ? 1.45 : 0.0));
            }
            HurtByTargetGoal retaliate = new HurtByTargetGoal(this);
            if (has(Trait.PACK)) {
                retaliate.setAlertOthers();
            }
            targetSelector.addGoal(1, retaliate);
            if (temperament == Temperament.HOSTILE) {
                // A hostile beast that has come to trust someone stops hunting them (it still answers a blow through
                // the retaliation goal above). Without this a bond profile on a hostile species would leave it
                // stalking the very person feeding it.
                targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true,
                        (target, level) -> !sparesAsBonded(target)));
            }
        }
    }

    /**
     * Whether this creature's bond spares {@code target} from its unprovoked hunting: the bond owner, once the bond has
     * reached the profile's first milestone (its first step of trust; the follow threshold when it lists none). Pure
     * data: no number of its own.
     */
    public boolean sparesAsBonded(net.minecraft.world.entity.LivingEntity target) {
        BondProfile profile = bondProfile();
        java.util.UUID owner = bondOwner();
        if (profile == null || owner == null || !owner.equals(target.getUUID())) {
            return false;
        }
        int trust = profile.milestones().isEmpty() ? profile.followThreshold() : profile.milestones().get(0);
        return bondLevel() >= trust;
    }

    // ── combat / trait effects ────────────────────────────────────────────────

    @Override
    public boolean fireImmune() {
        return has(Trait.FIRE_IMMUNE) || hasFireImmuneAbility() || super.fireImmune();
    }

    /** True if any {@link FireAffinity} ability declares fire immunity (so fire/lava damage is ignored). */
    private boolean hasFireImmuneAbility() {
        CreatureDefinition def = definition();
        if (def == null) {
            return false;
        }
        if (def != fireImmunitySource) {
            boolean immune = false;
            for (CreatureAbility ability : def.abilities()) {
                if (ability instanceof FireAffinity fire && fire.fireImmune()) {
                    immune = true;
                    break;
                }
            }
            cachedFireImmuneAbility = immune;
            fireImmunitySource = def;
        }
        return cachedFireImmuneAbility;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        boolean shown = blowAlreadyShown();
        if (hit && target instanceof LivingEntity victim) {
            if (!shown) {
                triggerFirstDeclared(CLIPS_ATTACK);
            }
            applyHitTraits(victim);
            if (ModuleManager.isEnabled(Module.CREATURES)) {
                for (CreatureAbility ability : abilities()) {
                    ability.onMeleeContact(this, victim);
                }
            }
        }
        return hit;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && isAlive()) {
            boolean guards = getHealth() > getMaxHealth() * 0.5f && getRandom().nextFloat() < DEFEND_CHANCE
                    && !variantsOf(declaredClips(), CLIPS_DEFEND).isEmpty();
            triggerFirstDeclared(guards ? CLIPS_DEFEND : CLIPS_HIT);
        }
        if (hurt && ModuleManager.isEnabled(Module.CREATURES)) {
            onBondedHurt(source);
            for (CreatureAbility ability : abilities()) {
                ability.onHurt(this, source, amount);
            }
        }
        return hurt;
    }

    private void applyHitTraits(LivingEntity victim) {
        if (has(Trait.FIRE_ATTACK)) {
            victim.igniteForSeconds(5);
        }
        if (has(Trait.POISON_ATTACK)) {
            victim.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 0));
        }
        if (has(Trait.PETRIFY)) {
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 120, 4));
            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
        }
        if (has(Trait.CHARGE) || has(Trait.KNOCKBACK)) {
            double strength = has(Trait.CHARGE) ? 1.4 : 0.7;
            victim.knockback(strength, this.getX() - victim.getX(), this.getZ() - victim.getZ());
        }
        if (has(Trait.THIEF) && victim instanceof Player player) {
            stealFrom(player);
        }
    }

    private void stealFrom(Player player) {
        List<Integer> filled = new ArrayList<>();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (!player.getInventory().getItem(i).isEmpty()) {
                filled.add(i);
            }
        }
        if (filled.isEmpty()) {
            return;
        }
        int slot = filled.get(this.getRandom().nextInt(filled.size()));
        ItemStack stolen = player.getInventory().removeItem(slot, 1);
        if (stolen.isEmpty()) {
            return;
        }
        // Niffler-grade: pocket the loot and bolt; overflow falls to the ground.
        if (carried.size() < MAX_CARRIED) {
            carried.add(stolen);
        } else {
            player.drop(stolen, false, false);
        }
        addEffect(new MobEffectInstance(MobEffects.SPEED, 100, 1));
        setTarget(null);
    }

    private void dropCarried() {
        if (carried.isEmpty() || !(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        for (ItemStack stack : carried) {
            if (!stack.isEmpty()) {
                spawnAtLocation(serverLevel, stack);
            }
        }
        carried.clear();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (!carried.isEmpty()) {
            output.store("CarriedLoot", ItemStack.CODEC.listOf(), List.copyOf(carried));
        }
        if (fireDryTicks > 0) {
            output.putInt("FireDryTicks", fireDryTicks);
        }
        if (waterDryTicks > 0) {
            output.putInt("WaterDryTicks", waterDryTicks);
        }
        if (!abilityCooldowns.isEmpty()) {
            output.store("AbilityCooldowns", COOLDOWNS_CODEC, Map.copyOf(abilityCooldowns));
        }
        saveBond(output);
        if (entityData.get(DATA_COAT) > 0) {
            output.putString("CoatVariant", variant().variantId());   // by id; own key: Hippogriff and Kelpie save "Coat"
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        carried.clear();
        carried.addAll(input.read("CarriedLoot", ItemStack.CODEC.listOf()).orElse(List.of()));
        fireDryTicks = input.getIntOr("FireDryTicks", 0);
        waterDryTicks = input.getIntOr("WaterDryTicks", 0);
        abilityCooldowns.clear();
        abilityCooldowns.putAll(input.read("AbilityCooldowns", COOLDOWNS_CODEC).orElse(Map.of()));
        // Back-compat: fold a legacy single-counter save into a generic key so old worlds don't desync.
        int legacy = input.getIntOr("AbilityCooldown", 0);
        if (legacy > 0) {
            abilityCooldowns.put("legacy", legacy);
        }
        loadBond(input);
        input.getString("CoatVariant").ifPresent(this::applyVariant);
        reapplyDefinitionBases();
    }

    /**
     * The definition's stats over what the save remembered. Vanilla restores saved attribute base values after the
     * constructor applied the definition, so a datapack retune never reached a creature that already existed (Beast
     * Renaissance D21). Nothing else writes these five bases on a generic creature; size stays the SCALE attribute's.
     * Health keeps its share of the new maximum.
     */
    private void reapplyDefinitionBases() {
        CreatureDefinition def = definition();
        if (def == null || level().isClientSide()) {
            return;
        }
        float share = getHealth() / Math.max(1.0f, getMaxHealth());
        setBase(Attributes.MAX_HEALTH, def.maxHealth());
        setBase(Attributes.MOVEMENT_SPEED, def.movementSpeed());
        setBase(Attributes.FOLLOW_RANGE, def.followRange());
        if (def.flyingSpeed() > 0) {
            setBase(Attributes.FLYING_SPEED, def.flyingSpeed());
        }
        if (def.attackDamage() > 0) {
            setBase(Attributes.ATTACK_DAMAGE, def.attackDamage());
        }
        if (getHealth() > 0.0f) {
            setHealth(Math.max(0.5f, share * getMaxHealth()));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            CreatureDefinition def = definition();
            if (def != null && !def.fx().isEmpty()) {
                fxStrideClock = def.fx().tick(this, activity(), fxStrideClock);   // footfall dust, embers, smoke
            }
        }
        tickBond();
        if (evadeAt >= 0 && tickCount >= evadeAt && !level().isClientSide()) {
            evadeAt = -1;
            if (isAlive()) {
                triggerFirstDeclared(CLIPS_EVADE);
            }
        }
        if (!level().isClientSide() && has(Trait.REGEN) && AiCadence.every(this, 40)
                && getHealth() < getMaxHealth() && isAlive()) {
            heal(1.0f);
        }
        // Datapack-driven ability dispatch (server-side, gated on Module.CREATURES — access not registration).
        if (!level().isClientSide() && isAlive() && ModuleManager.isEnabled(Module.CREATURES)) {
            if (!abilityCooldowns.isEmpty()) {
                Iterator<Map.Entry<String, Integer>> it = abilityCooldowns.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<String, Integer> e = it.next();
                    int next = e.getValue() - 1;
                    if (next > 0) {
                        e.setValue(next);
                    } else {
                        it.remove();
                    }
                }
            }
            for (CreatureAbility ability : abilities()) {
                ability.tick(this);
            }
        }
    }

    @Override
    public void die(DamageSource cause) {
        if (!level().isClientSide()) {
            dropCarried();
            if (has(Trait.EXPLODE_ON_DEATH)) {
                level().explode(this, getX(), getY(), getZ(), 2.0f, Level.ExplosionInteraction.MOB);
            }
            if (ModuleManager.isEnabled(Module.CREATURES)) {
                for (CreatureAbility ability : abilities()) {
                    ability.onDeath(this);
                }
            }
            // Fired here, before super.die, because triggerAnim syncs from a live entity and vanilla's
            // death sequence is what removes it. Gated by triggerFirstDeclared, so the fact that no rig
            // ships a death clip today makes this a no-op rather than a crash — the hook lands first and
            // the clips arrive per rig afterwards. die() is called once by vanilla, so no guard against
            // repeats is needed beyond the isDeadOrDying check the caller already made.
            triggerFirstDeclared(CLIPS_DEATH);
        }
        super.die(cause);
    }

    // ── voice ─────────────────────────────────────────────────────────────────

    /**
     * Ambient, hurt and death voices, read from the creature's own data.
     *
     * <p>Returning null for an undeclared sound is the whole design: vanilla treats null as "make no
     * noise", so a creature with no sound profile is silent exactly as it was before this existed,
     * and a Lethifold can stay silent on purpose. No creature id appears in here — the engine reads
     * the profile and the profile comes from the creature's own file.
     */
    @Override
    protected @org.jspecify.annotations.Nullable SoundEvent getAmbientSound() {
        return soundProfile().ambientSound();
    }

    @Override
    protected @org.jspecify.annotations.Nullable SoundEvent getHurtSound(DamageSource source) {
        return soundProfile().hurtSound();
    }

    @Override
    protected @org.jspecify.annotations.Nullable SoundEvent getDeathSound() {
        return soundProfile().deathSound();
    }

    // ── reaction clips ────────────────────────────────────────────────────────

    /** The one-shot clips this creature's animation file declares, e.g. {@code ["attack", "hit"]}. */
    protected List<String> declaredClips() {
        CreatureDefinition def = definition();
        return def != null ? def.clips() : List.of();
    }

    /**
     * Fire a reaction clip, but only when this creature actually declares it.
     *
     * <p>The gate is the whole point. Around sixty creatures share these entity classes and almost
     * none of them have an {@code attack} clip on disk; GeckoLib does not degrade when asked for a
     * clip its file does not define, it throws inside the render pass. So the clip set is declared
     * per creature in the datapack and nothing is ever triggered on faith.
     */
    public void triggerDeclared(String clip) {
        // A borrowed shape plays the borrowed creature's clips; its own one-shots are not in that file.
        if (!getGuise().isEmpty()) {
            return;
        }
        if (declaredClips().contains(clip)) {
            triggerAnim(BEAST_ACTION_CONTROLLER, clip);
        }
    }

    /**
     * The start of a windup: the creature shows the blow that is coming. Its attack clip starts now, not when the
     * blow lands: every rig's attack is a raise followed by a swing, and each profile's windup is about as long as
     * its raise, so the swing comes down as the damage is dealt. (Seen in a client 2026-11-11: started on the hit,
     * a troll's club went up after its target had already flashed red.) It also gives voice, lower than its call.
     */
    public void telegraphBlow() {
        triggerFirstDeclared(CLIPS_ATTACK);
        blowShownAt = tickCount;
        net.minecraft.sounds.SoundEvent voice = getAmbientSound();
        if (voice != null && !isSilent()) {
            playSound(voice, getSoundVolume(), getVoicePitch() * 0.75f);
        }
    }

    /** A blow that met nothing. The clip plays unless a windup already started it, so a dodge is seen as a dodge. */
    public void swingAtNothing() {
        if (!blowAlreadyShown()) {
            triggerFirstDeclared(CLIPS_ATTACK);
        }
    }

    /** True once for a blow whose clip {@link #telegraphBlow} started within the longest windup a profile allows. */
    private boolean blowAlreadyShown() {
        boolean shown = blowShownAt >= 0 && tickCount - blowShownAt <= 105;
        blowShownAt = -1;
        return shown;
    }

    private int blowShownAt = -1;

    /**
     * Fire the first clip in {@code preference} that this creature declares, or nothing.
     *
     * <p>Lets one call site serve rigs that name the same beat differently ({@code attack} /
     * {@code strike} / {@code bite}) without the entity having to know which creature it is.
     */
    protected void triggerFirstDeclared(List<String> preference) {
        if (!getGuise().isEmpty()) {
            return;
        }
        List<String> variants = variantsOf(declaredClips(), preference);
        if (variants.isEmpty()) {
            return;
        }
        String clip = pickVariant(variants, lastVariant.get(variants.get(0)), getRandom().nextInt(variants.size()));
        lastVariant.put(variants.get(0), clip);
        triggerAnim(BEAST_ACTION_CONTROLLER, clip);
    }

    /** The variant each beat played last, so the same swing is not shown twice running. */
    private final Map<String, String> lastVariant = new java.util.HashMap<>();

    /**
     * The clips that can play for one beat: the first name in {@code preference} the creature declares, plus every
     * declared clip named after it with a suffix ({@code lunge}, {@code lunge_swipe}, {@code lunge_bite}). A rig adds
     * a variant by declaring it; no Java change per creature. The base name comes first.
     */
    public static List<String> variantsOf(List<String> declared, List<String> preference) {
        for (String base : preference) {
            if (declared.contains(base)) {
                List<String> out = new ArrayList<>();
                out.add(base);
                for (String clip : declared) {
                    if (clip.startsWith(base + "_")) {
                        out.add(clip);
                    }
                }
                return out;
            }
        }
        return List.of();
    }

    /**
     * One variant, never the one played last time when there is another: {@code roll} is a uniform index into
     * {@code variants}, and a repeat steps on to the next.
     */
    public static String pickVariant(List<String> variants, @Nullable String last, int roll) {
        String pick = variants.get(Math.floorMod(roll, variants.size()));
        if (variants.size() > 1 && pick.equals(last)) {
            pick = variants.get(Math.floorMod(roll + 1, variants.size()));
        }
        return pick;
    }

    /** Chance that a blow taken while healthy is met with a guard instead of a flinch, when the rig declares one. */
    public static final float DEFEND_CHANCE = 0.35f;
    /** Ticks after its own blow before a harrier is seen springing clear, so the swing is not cut short. */
    public static final int EVADE_DELAY = 8;
    private int evadeAt = -1;

    /** The creature broke off after a blow (harrier, skirmisher): show it springing clear once the swing is done. */
    public void scheduleEvade() {
        if (variantsOf(declaredClips(), CLIPS_EVADE).isEmpty()) {
            return;
        }
        evadeAt = tickCount + EVADE_DELAY;
    }

    /**
     * Vanilla's ambient-noise beat, borrowed as the cue for a creature's signature clip.
     *
     * <p>Server-side only: {@code triggerAnim} is GeckoLib's synced trigger, so calling it on the
     * client would play the clip for one viewer and no one else.
     */
    @Override
    public void playAmbientSound() {
        // Asleep, it neither calls nor plays its call clip: the ambient beat used to lift a sleeping
        // Demiguise's head out of its curl to look over its shoulder (seen in the 2026-11-06 capture).
        if (activity() == at.koopro.wizardsandbeasts.creature.profile.CreatureActivity.SLEEP) {
            return;
        }
        super.playAmbientSound();
        if (level() instanceof ServerLevel) {
            triggerFirstDeclared(CLIPS_AMBIENT);
        }
    }

    /**
     * The locomotion loop first, then a triggerable for each declared clip.
     *
     * <p>The order is the whole reason this method is not left to subclasses. GeckoLib applies
     * controllers in registration order and a non-additive controller overwrites every bone its
     * current clip keys, so whichever controller comes last owns the shared bones. With the
     * movement loop registered after the action controller — as it was — the idle or walk cycle
     * rewrote the head, legs and tail of every attack, hit and ambient clip on every frame, and a
     * creature's one-shots only moved the bones its idle happened not to touch. The one-shot
     * layer has to be the later one: it is silent until triggered, and while it plays it wins.
     */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        addMovementController(controllers);
        List<String> clips = declaredClips();
        if (clips.isEmpty()) {
            return;
        }
        AnimationController<GenericBeastEntity> action =
                new AnimationController<>(BEAST_ACTION_CONTROLLER, 0, state -> PlayState.STOP);
        String name = assetName();
        for (String clip : clips) {
            action.triggerableAnim(clip, AnimHelper.playOnce(name, clip));
        }
        controllers.add(action);
    }

    /**
     * The looping locomotion controller ({@code idle} plus {@code walk}/{@code fly}/{@code swim}).
     * Each locomotion class supplies its own; called before the one-shot layer is registered.
     */
    protected void addMovementController(AnimatableManager.ControllerRegistrar controllers) {
    }
}
