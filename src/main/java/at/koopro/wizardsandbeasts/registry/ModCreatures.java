package at.koopro.wizardsandbeasts.registry;

import at.koopro.wizardsandbeasts.creature.spawn.WildCategory;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.creature.Locomotion;
import at.koopro.wizardsandbeasts.entity.creature.DragonEntity;
import at.koopro.wizardsandbeasts.entity.creature.GenericAquaticBeastEntity;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import at.koopro.wizardsandbeasts.entity.creature.GenericFlyingBeastEntity;
import at.koopro.wizardsandbeasts.entity.creature.GenericGroundBeastEntity;
import at.koopro.wizardsandbeasts.entity.creature.GenericSessileBeastEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Data-configured generic creature roster. Mirrors the per-creature {@code CreatureDefinition} JSON
 * with the registration-time facts Minecraft requires up front (id, locomotion class, hitbox size).
 * Registers one {@code EntityType} (generic class by locomotion) + one spawn egg + a baseline
 * attribute supplier per creature. Runtime attributes come from the JSON definition on spawn.
 */
public final class ModCreatures {

    /** Registration-time spec for one generic creature. */
    public record Spec(String id, Locomotion loco, float width, float height) {}

    public static final List<Spec> MANIFEST = List.of(
            new Spec("abraxan", Locomotion.FLYING, 2.7f, 2.9f),
            new Spec("acromantula", Locomotion.GROUND, 2.2f, 1.6f),
            new Spec("aethonan", Locomotion.FLYING, 1.7f, 1.9f),
            new Spec("antipodean_opaleye", Locomotion.FLYING, 2.7f, 2.9f),
            new Spec("ashwinder", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("basilisk", Locomotion.GROUND, 1.05f, 2.2f),
            new Spec("toad", Locomotion.GROUND, 0.45f, 0.45f),
            new Spec("billywig", Locomotion.FLYING, 0.45f, 0.45f),
            new Spec("blast_ended_skrewt", Locomotion.GROUND, 1.7f, 1.9f),
            new Spec("boggart", Locomotion.GROUND, 0.95f, 1.25f),
            new Spec("centaur", Locomotion.GROUND, 1.7f, 1.9f),
            new Spec("chimaera", Locomotion.GROUND, 1.7f, 1.9f),
            new Spec("chinese_fireball", Locomotion.FLYING, 2.7f, 2.9f),
            new Spec("clabbert", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("common_welsh_green", Locomotion.FLYING, 2.7f, 2.9f),
            new Spec("crup", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("demiguise", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("diricawl", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("doxy", Locomotion.FLYING, 0.45f, 0.45f),
            new Spec("erumpent", Locomotion.GROUND, 1.7f, 1.9f),
            new Spec("flobberworm", Locomotion.GROUND, 0.45f, 0.45f),
            new Spec("fwooper", Locomotion.FLYING, 0.65f, 0.75f),
            new Spec("ghost", Locomotion.FLYING, 0.6f, 1.9f),
            new Spec("giant", Locomotion.GROUND, 2.7f, 2.9f),
            new Spec("giant_squid", Locomotion.AQUATIC, 2.4f, 1.8f),
            new Spec("graphorn", Locomotion.GROUND, 1.7f, 1.9f),
            new Spec("grindylow", Locomotion.AQUATIC, 0.65f, 0.75f),
            new Spec("hebridean_black", Locomotion.FLYING, 2.7f, 2.9f),
            new Spec("hippogriff", Locomotion.FLYING, 1.7f, 1.9f),
            new Spec("hungarian_horntail", Locomotion.FLYING, 2.7f, 2.9f),
            new Spec("jobberknoll", Locomotion.FLYING, 0.45f, 0.45f),
            new Spec("kelpie", Locomotion.AQUATIC, 1.4f, 1.7f),
            new Spec("kneazle", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("lethifold", Locomotion.GROUND, 0.95f, 1.25f),
            new Spec("maledictus", Locomotion.GROUND, 0.95f, 1.25f),
            new Spec("manticore", Locomotion.GROUND, 1.7f, 1.9f),
            new Spec("merperson", Locomotion.AQUATIC, 0.95f, 1.25f),
            new Spec("norwegian_ridgeback", Locomotion.FLYING, 2.7f, 2.9f),
            new Spec("nundu", Locomotion.GROUND, 2.7f, 2.9f),
            new Spec("obscurus", Locomotion.FLYING, 0.95f, 1.25f),
            new Spec("occamy", Locomotion.GROUND, 1.7f, 1.9f),
            new Spec("peruvian_vipertooth", Locomotion.FLYING, 1.7f, 1.9f),
            new Spec("owl", Locomotion.FLYING, 0.45f, 0.85f),
            new Spec("peeves", Locomotion.FLYING, 0.8f, 2.3f),
            new Spec("plimpy", Locomotion.AQUATIC, 0.65f, 0.75f),
            new Spec("qilin", Locomotion.GROUND, 0.95f, 1.25f),
            new Spec("reem", Locomotion.GROUND, 2.7f, 2.9f),
            new Spec("romanian_longhorn", Locomotion.FLYING, 2.7f, 2.9f),
            new Spec("sphinx", Locomotion.GROUND, 1.7f, 1.9f),
            new Spec("swedish_short_snout", Locomotion.FLYING, 2.7f, 2.9f),
            new Spec("swooping_evil", Locomotion.FLYING, 0.95f, 1.25f),
            new Spec("thunderbird", Locomotion.FLYING, 1.7f, 1.9f),
            new Spec("troll", Locomotion.GROUND, 2.7f, 2.9f),
            new Spec("ukrainian_ironbelly", Locomotion.FLYING, 2.7f, 2.9f),
            // A vanilla horse's box, because a unicorn is a horse. The 0.95 x 1.25 it had was one
            // of the five bulk buckets every generic creature was sized from, and the real animal
            // does not fit it: drawn at true proportion the rig is 2.0 blocks nose to tail, so the
            // old box ended around its shoulder and half the creature could not be hit.
            new Spec("unicorn", Locomotion.GROUND, 1.4f, 1.6f),
            new Spec("werewolf", Locomotion.GROUND, 1.7f, 1.9f),
            new Spec("zouwu", Locomotion.GROUND, 2.7f, 2.9f),
            // --- canonical sweep batch 2 (new bestiary entries) ---
            new Spec("knarl", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("griffin", Locomotion.FLYING, 1.7f, 1.9f),
            new Spec("fairy", Locomotion.FLYING, 0.45f, 0.45f),
            new Spec("puffskein", Locomotion.GROUND, 0.45f, 0.45f),
            new Spec("pygmy_puff", Locomotion.GROUND, 0.45f, 0.45f),
            new Spec("chizpurfle", Locomotion.GROUND, 0.45f, 0.45f),
            new Spec("horklump", Locomotion.SESSILE, 0.65f, 0.75f),
            new Spec("red_cap", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("erkling", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("leprechaun", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("wampus_cat", Locomotion.GROUND, 1.7f, 1.9f),
            new Spec("salamander", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("murtlap", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("moke", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("jarvey", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("kappa", Locomotion.AQUATIC, 0.95f, 1.25f),
            new Spec("gnome", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("hippocampus", Locomotion.AQUATIC, 1.7f, 1.9f),
            new Spec("sea_serpent", Locomotion.AQUATIC, 2.7f, 2.9f),
            new Spec("fire_crab", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("imp", Locomotion.GROUND, 0.45f, 0.45f),
            new Spec("porlock", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("nogtail", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("dugbog", Locomotion.GROUND, 0.95f, 1.25f),
            new Spec("mackled_malaclaw", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("ramora", Locomotion.AQUATIC, 0.95f, 1.25f),
            new Spec("shrake", Locomotion.AQUATIC, 0.95f, 1.25f),
            new Spec("tebo", Locomotion.GROUND, 1.7f, 1.9f),
            new Spec("three_headed_dog", Locomotion.GROUND, 2.9f, 3.4f),
            new Spec("hodag", Locomotion.GROUND, 0.95f, 1.25f),
            new Spec("snallygaster", Locomotion.FLYING, 1.7f, 1.9f),
            new Spec("glumbumble", Locomotion.FLYING, 0.45f, 0.45f),
            new Spec("pogrebin", Locomotion.GROUND, 0.65f, 0.75f),
            new Spec("quintaped", Locomotion.GROUND, 0.95f, 1.25f),
            // --- Phase 3: lore cross-reference additions ---
            new Spec("ghoul", Locomotion.GROUND, 0.7f, 1.9f),
            new Spec("golden_snidget", Locomotion.FLYING, 0.35f, 0.35f),
            new Spec("granian", Locomotion.FLYING, 1.7f, 1.9f),
            new Spec("horned_serpent", Locomotion.AQUATIC, 1.5f, 1.3f),
            new Spec("household_elf", Locomotion.GROUND, 0.6f, 1.35f),
            new Spec("pukwudgie", Locomotion.GROUND, 0.5f, 1.0f),
            new Spec("yeti", Locomotion.GROUND, 1.7f, 2.3f),
            new Spec("rougarou", Locomotion.GROUND, 1.2f, 1.9f),
            new Spec("matagot", Locomotion.GROUND, 0.6f, 0.7f),
            new Spec("bundimun", Locomotion.GROUND, 0.5f, 0.4f),
            new Spec("lobalug", Locomotion.AQUATIC, 0.7f, 0.7f)
    );

    /**
     * The ten canonical dragon breeds. These bind to {@link DragonEntity} (shared fire/venom kit) instead
     * of the plain {@link GenericFlyingBeastEntity}; they read their breath/venom tuning from the nested
     * {@code dragon} block in their {@code CreatureDefinition}. Also drives the client renderer choice.
     */
    public static final Set<String> DRAGON_IDS = Set.of(
            "antipodean_opaleye", "chinese_fireball", "common_welsh_green", "hebridean_black",
            "hungarian_horntail", "norwegian_ridgeback", "peruvian_vipertooth", "romanian_longhorn",
            "swedish_short_snout", "ukrainian_ironbelly");

    /**
     * The creatures that have their own hand-written entity class instead of a {@link Spec} in
     * {@link #MANIFEST}. Registered in {@code ModEntities}, not here, but they are part of the same
     * roster as far as a player is concerned, so anything asking "is this id a beast of ours?" has to
     * count them.
     *
     * <p>{@code goblin_teller} is deliberately absent: it is a Gringotts shopkeeper that happens to be
     * tagged into {@code Module.CREATURES}, not a beast in the bestiary sense. {@code baby_niffler} is
     * absent for the same reason — it is a niffler's child, not a separate creature.
     */
    public static final Set<String> BESPOKE_IDS = Set.of(
            "niffler", "bowtruckle", "cornish_pixie", "thestral", "phoenix", "runespoor",
            "hidebehind", "augurey", "mooncalf", "streeler", "inferius");

    /** Every creature id the mod ships a beast for: {@link #MANIFEST} plus {@link #BESPOKE_IDS}. */
    public static final Set<String> ROSTER = java.util.stream.Stream.concat(
                    MANIFEST.stream().map(Spec::id), BESPOKE_IDS.stream())
            .collect(java.util.stream.Collectors.toUnmodifiableSet());

    public static final Map<String, DeferredHolder<EntityType<?>, EntityType<GenericBeastEntity>>> ENTITIES =
            new LinkedHashMap<>();
    public static final Map<String, DeferredItem<SpawnEggItem>> SPAWN_EGGS = new LinkedHashMap<>();

    private ModCreatures() {}

    /** Register every creature's {@code EntityType} + baseline attributes. Call during mod construction. */
    public static void register() {
        for (Spec spec : MANIFEST) {
            DeferredHolder<EntityType<?>, EntityType<GenericBeastEntity>> holder =
                    ModEntities.ENTITY_TYPES.register(spec.id(), () -> EntityType.Builder.of(factory(spec), WildCategory.WILD)
                            .sized(spec.width(), spec.height())
                            .clientTrackingRange(10)
                            .updateInterval(3)
                            .build(key(spec.id())));
            ENTITIES.put(spec.id(), holder);
            EntityAttributeBindings.queue(holder, () -> baseline(spec.loco()));
        }
    }

    /** Register one spawn egg per creature. Call during mod construction (after {@code ModItems}). */
    public static void registerSpawnEggs() {
        for (Spec spec : MANIFEST) {
            SPAWN_EGGS.put(spec.id(), ModItems.ITEMS.registerItem(spec.id() + "_spawn_egg",
                    props -> new SpawnEggItem(props.spawnEgg(ENTITIES.get(spec.id()).get()))));
        }
    }

    private static EntityType.EntityFactory<GenericBeastEntity> factory(Spec spec) {
        if (DRAGON_IDS.contains(spec.id())) {
            return DragonEntity::new;
        }
        if ("hippogriff".equals(spec.id())) {
            return at.koopro.wizardsandbeasts.entity.creature.HippogriffEntity::new;
        }
        if ("acromantula".equals(spec.id())) {
            return at.koopro.wizardsandbeasts.entity.creature.AcromantulaEntity::new;
        }
        if ("kelpie".equals(spec.id())) {
            return at.koopro.wizardsandbeasts.entity.creature.KelpieEntity::new;
        }
        if ("basilisk".equals(spec.id())) {
            return at.koopro.wizardsandbeasts.entity.creature.BasiliskEntity::new;
        }
        return switch (spec.loco()) {
            case FLYING -> GenericFlyingBeastEntity::new;
            case AQUATIC -> GenericAquaticBeastEntity::new;
            case SESSILE -> GenericSessileBeastEntity::new;
            case GROUND -> GenericGroundBeastEntity::new;
        };
    }

    private static AttributeSupplier.Builder baseline(Locomotion loco) {
        AttributeSupplier.Builder builder = Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 16.0)
                // ATTACK_DAMAGE is not part of createMobAttributes(); generic creatures need it so the
                // trait-driven melee/combat layer can set a real value per CreatureDefinition on spawn.
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.ATTACK_KNOCKBACK, 0.0);
        if (loco == Locomotion.FLYING) {
            builder.add(Attributes.FLYING_SPEED, 0.5);
        }
        return builder;
    }

    private static ResourceKey<EntityType<?>> key(String name) {
        return ResourceKey.create(Registries.ENTITY_TYPE,
                Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, name));
    }
}
