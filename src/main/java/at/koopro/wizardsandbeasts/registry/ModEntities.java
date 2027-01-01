package at.koopro.wizardsandbeasts.registry;

import at.koopro.wizardsandbeasts.creature.spawn.WildCategory;
import at.koopro.wizardsandbeasts.entity.frog.ChocolateFrogEntity;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.beam.BeamEntity;
import at.koopro.wizardsandbeasts.entity.azkaban.DementorEntity;
import at.koopro.wizardsandbeasts.entity.beast.AugureyEntity;
import at.koopro.wizardsandbeasts.entity.beast.BowtruckleEntity;
import at.koopro.wizardsandbeasts.entity.beast.CornishPixieEntity;
import at.koopro.wizardsandbeasts.entity.beast.HidebehindEntity;
import at.koopro.wizardsandbeasts.entity.beast.MooncalfEntity;
import at.koopro.wizardsandbeasts.entity.beast.PhoenixEntity;
import at.koopro.wizardsandbeasts.entity.beast.RunespoorEntity;
import at.koopro.wizardsandbeasts.entity.beast.StreelerEntity;
import at.koopro.wizardsandbeasts.entity.beast.ThestralEntity;
import at.koopro.wizardsandbeasts.entity.broom.BroomEntity;
import at.koopro.wizardsandbeasts.entity.dummy.DuellingDummyEntity;
import at.koopro.wizardsandbeasts.entity.creature.BeastHexProjectile;
import at.koopro.wizardsandbeasts.entity.goblin.GoblinTellerEntity;
import at.koopro.wizardsandbeasts.entity.inferius.InferiusEntity;
import at.koopro.wizardsandbeasts.entity.niffler.BabyNifflerEntity;
import at.koopro.wizardsandbeasts.entity.niffler.NifflerEntity;
import at.koopro.wizardsandbeasts.entity.spell.PatronusEntity;
import at.koopro.wizardsandbeasts.entity.spell.ProtegoShieldEntity;
import at.koopro.wizardsandbeasts.entity.spell.SpellClashEntity;
import at.koopro.wizardsandbeasts.entity.spell.SpellProjectileEntity;
import at.koopro.wizardsandbeasts.entity.spell.WizardingThrownEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, WizardsAndBeastsMod.MODID);

    private ModEntities() {}

    public static final DeferredHolder<EntityType<?>, EntityType<BroomEntity>> BROOM =
            // A hovering broom on its own. A ridden one takes its rider's box: BroomEntity#getDimensions.
            EntityHelper.registerMisc(ENTITY_TYPES, "broom", BroomEntity::new, 0.8f, 1.0f);

    public static final DeferredHolder<EntityType<?>, EntityType<SpellProjectileEntity>> SPELL_PROJECTILE =
            EntityHelper.register(ENTITY_TYPES, "spell_projectile", SpellProjectileEntity::new, MobCategory.MISC, 0.25f, 0.25f, 8, 2);

    public static final DeferredHolder<EntityType<?>, EntityType<BeastHexProjectile>> BEAST_HEX_PROJECTILE =
            EntityHelper.register(ENTITY_TYPES, "beast_hex_projectile", BeastHexProjectile::new, MobCategory.MISC, 0.25f, 0.25f, 8, 2);

    /** A giant's rock. One class with {@link #CREATURE_SPIT}; the type decides weight and look. */
    public static final DeferredHolder<EntityType<?>, EntityType<at.koopro.wizardsandbeasts.entity.creature.CreatureMissile>> THROWN_BOULDER =
            EntityHelper.register(ENTITY_TYPES, "thrown_boulder",
                    at.koopro.wizardsandbeasts.entity.creature.CreatureMissile::new, MobCategory.MISC, 0.7f, 0.7f, 8, 2);

    public static final DeferredHolder<EntityType<?>, EntityType<at.koopro.wizardsandbeasts.entity.creature.CreatureMissile>> CREATURE_SPIT =
            EntityHelper.register(ENTITY_TYPES, "creature_spit",
                    at.koopro.wizardsandbeasts.entity.creature.CreatureMissile::new, MobCategory.MISC, 0.25f, 0.25f, 8, 2);

    /**
     * Two spells locked together where their bolts met. Short-lived and purely visual, but spawned
     * by the server so every duellist sees the same lock — see {@link SpellClashEntity}.
     */
    public static final DeferredHolder<EntityType<?>, EntityType<SpellClashEntity>> SPELL_CLASH =
            EntityHelper.registerMisc(ENTITY_TYPES, "spell_clash", SpellClashEntity::new, 0.6f, 0.6f, 32, 2);

    /** The Knight Bus: comes, stands and goes, never saved. Moves every tick, so it is told every tick. */
    public static final DeferredHolder<EntityType<?>, EntityType<at.koopro.wizardsandbeasts.travel.knightbus.KnightBusEntity>> KNIGHT_BUS =
            EntityHelper.registerMisc(ENTITY_TYPES, "knight_bus", at.koopro.wizardsandbeasts.travel.knightbus.KnightBusEntity::new,
                    2.7f, 6.5f, 10, 1);

    /** Fiendfyre's roaming fire (B3): short-lived, never saved, drawn by server particles. */
    public static final DeferredHolder<EntityType<?>, EntityType<at.koopro.wizardsandbeasts.entity.spell.FiendfyreEntity>> FIENDFYRE =
            EntityHelper.registerMisc(ENTITY_TYPES, "fiendfyre", at.koopro.wizardsandbeasts.entity.spell.FiendfyreEntity::new,
                    1.0f, 1.0f, 64, 2);

    public static final DeferredHolder<EntityType<?>, EntityType<PatronusEntity>> PATRONUS =
            EntityHelper.register(ENTITY_TYPES, "patronus", PatronusEntity::new, MobCategory.MISC, 0.6f, 1.2f, 8, 2);
    static { EntityAttributeBindings.queue(PATRONUS, PatronusEntity::createAttributes); }

    public static final DeferredHolder<EntityType<?>, EntityType<ProtegoShieldEntity>> PROTEGO_SHIELD =
            EntityHelper.register(ENTITY_TYPES, "protego_shield", ProtegoShieldEntity::new,
                    MobCategory.MISC, 0.5f, 0.5f, 16, 2);

    public static final DeferredHolder<EntityType<?>, EntityType<GoblinTellerEntity>> GOBLIN_TELLER =
            EntityHelper.register(ENTITY_TYPES, "goblin_teller", GoblinTellerEntity::new, MobCategory.CREATURE, 0.6f, 1.5f);
    static { EntityAttributeBindings.queue(GOBLIN_TELLER, GoblinTellerEntity::createAttributes); }

    /** One entity for every settlement role; MISC, as a villager is, so no hamlet counts against a mob cap. */
    public static final DeferredHolder<EntityType<?>, EntityType<at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity>>
            SETTLEMENT_NPC = EntityHelper.register(ENTITY_TYPES, "settlement_npc",
                    at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity::new, MobCategory.MISC, 0.6f, 1.8f);
    /** The Accidental Magic Reversal Squad's Obliviator (C2): never saved, gone within seconds. */
    public static final DeferredHolder<EntityType<?>, EntityType<at.koopro.wizardsandbeasts.ministry.trace.ObliviatorEntity>>
            OBLIVIATOR = EntityHelper.register(ENTITY_TYPES, "obliviator",
                    at.koopro.wizardsandbeasts.ministry.trace.ObliviatorEntity::new, MobCategory.MISC, 0.6f, 1.8f);
    static {
        EntityAttributeBindings.queue(OBLIVIATOR, at.koopro.wizardsandbeasts.ministry.trace.ObliviatorEntity::createAttributes);
    }
    static {
        EntityAttributeBindings.queue(SETTLEMENT_NPC,
                at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity::createAttributes);
    }

    /** Aurors, every kind of them; {@code wizard_npcs/} says which. MISC: they are sent, never spawned by a biome. */
    public static final DeferredHolder<EntityType<?>, EntityType<at.koopro.wizardsandbeasts.entity.wizard.AurorEntity>>
            AUROR = EntityHelper.register(ENTITY_TYPES, "auror",
                    at.koopro.wizardsandbeasts.entity.wizard.AurorEntity::new, MobCategory.MISC, 0.6f, 1.8f);
    /** Death Eaters and other Dark wizards. */
    public static final DeferredHolder<EntityType<?>, EntityType<at.koopro.wizardsandbeasts.entity.wizard.DarkWizardEntity>>
            DARK_WIZARD = EntityHelper.register(ENTITY_TYPES, "dark_wizard",
                    at.koopro.wizardsandbeasts.entity.wizard.DarkWizardEntity::new, MobCategory.MONSTER, 0.6f, 1.8f);
    /** Bounty hunters. No spawn of their own. */
    public static final DeferredHolder<EntityType<?>, EntityType<at.koopro.wizardsandbeasts.entity.wizard.SnatcherEntity>>
            SNATCHER = EntityHelper.register(ENTITY_TYPES, "snatcher",
                    at.koopro.wizardsandbeasts.entity.wizard.SnatcherEntity::new, MobCategory.MONSTER, 0.6f, 1.8f);
    /** People who take creatures, eggs and what can be cut off them. No spawn of their own. */
    public static final DeferredHolder<EntityType<?>, EntityType<at.koopro.wizardsandbeasts.entity.wizard.PoacherEntity>>
            POACHER = EntityHelper.register(ENTITY_TYPES, "poacher",
                    at.koopro.wizardsandbeasts.entity.wizard.PoacherEntity::new, MobCategory.MONSTER, 0.6f, 1.8f);
    /** Knockturn Alley's warlock while he duels for money; at any other time he is a settlement NPC. */
    public static final DeferredHolder<EntityType<?>, EntityType<at.koopro.wizardsandbeasts.entity.wizard.WagerWarlockEntity>>
            WAGER_WARLOCK = EntityHelper.register(ENTITY_TYPES, "wager_warlock",
                    at.koopro.wizardsandbeasts.entity.wizard.WagerWarlockEntity::new, MobCategory.MISC, 0.6f, 1.8f);
    static {
        EntityAttributeBindings.queue(AUROR,
                at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity::createAttributes);
        EntityAttributeBindings.queue(DARK_WIZARD,
                at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity::createAttributes);
        EntityAttributeBindings.queue(SNATCHER,
                at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity::createAttributes);
        EntityAttributeBindings.queue(POACHER,
                at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity::createAttributes);
        EntityAttributeBindings.queue(WAGER_WARLOCK,
                at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity::createAttributes);
    }

    public static final DeferredHolder<EntityType<?>, EntityType<NifflerEntity>> NIFFLER =
            EntityHelper.register(ENTITY_TYPES, "niffler", NifflerEntity::new, WildCategory.WILD, 0.6f, 0.6f);
    static { EntityAttributeBindings.queue(NIFFLER, NifflerEntity::createAttributes); }

    public static final DeferredHolder<EntityType<?>, EntityType<BabyNifflerEntity>> BABY_NIFFLER =
            EntityHelper.register(ENTITY_TYPES, "baby_niffler", BabyNifflerEntity::new, WildCategory.WILD, 0.36f, 0.4f);
    static { EntityAttributeBindings.queue(BABY_NIFFLER, BabyNifflerEntity::createAttributes); }

    /** A Chocolate Frog that got away. An ItemEntity, so catching it is just picking it up. */
    public static final DeferredHolder<EntityType<?>, EntityType<ChocolateFrogEntity>> CHOCOLATE_FROG =
            EntityHelper.registerMisc(ENTITY_TYPES, "chocolate_frog",
                    ChocolateFrogEntity::new, 0.3f, 0.3f);


    /** An enchanted book that flits about the spot it was let go at. */
    public static final DeferredHolder<EntityType<?>, EntityType<at.koopro.wizardsandbeasts.block.furniture.FlyingBookEntity>> FLYING_BOOK =
            EntityHelper.register(ENTITY_TYPES, "flying_book", at.koopro.wizardsandbeasts.block.furniture.FlyingBookEntity::new,
                    MobCategory.MISC, 0.6f, 0.35f, 4, 3);

    /** A flight of stairs while it turns; holds its blocks (artefact.staircase). */
    public static final DeferredHolder<EntityType<?>, EntityType<at.koopro.wizardsandbeasts.artefact.staircase.TurningStaircase>> TURNING_STAIRCASE =
            EntityHelper.register(ENTITY_TYPES, "turning_staircase", at.koopro.wizardsandbeasts.artefact.staircase.TurningStaircase::new,
                    MobCategory.MISC, 0.5f, 0.5f, 10, 20);

    /** What a player rides while sitting on a chair, bench or armchair (furniture). Invisible, never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<at.koopro.wizardsandbeasts.block.furniture.SeatEntity>> SEAT =
            EntityHelper.register(ENTITY_TYPES, "seat", at.koopro.wizardsandbeasts.block.furniture.SeatEntity::new,
                    MobCategory.MISC, 0.2f, 0.2f, 10, 20);

    /**
     * Duelling dummy. Player-sized on purpose - it wears the same armour on the same bones, so the
     * damage it reports is the damage a wizard in that robe would take. See {@link DuellingDummyEntity}.
     */
    public static final DeferredHolder<EntityType<?>, EntityType<DuellingDummyEntity>> DUELLING_DUMMY =
            EntityHelper.register(ENTITY_TYPES, "duelling_dummy", DuellingDummyEntity::new,
                    MobCategory.MISC, 0.6f, 1.95f);
    static { EntityAttributeBindings.queue(DUELLING_DUMMY, DuellingDummyEntity::createAttributes); }

    public static final DeferredHolder<EntityType<?>, EntityType<WizardingThrownEntity>> WIZARDING_THROWN =
            EntityHelper.register(ENTITY_TYPES, "wizarding_thrown", WizardingThrownEntity::new, MobCategory.MISC, 0.25f, 0.25f, 8, 2);

    public static final DeferredHolder<EntityType<?>, EntityType<DementorEntity>> DEMENTOR =
            EntityHelper.register(ENTITY_TYPES, "dementor", DementorEntity::new, MobCategory.MONSTER, 0.9f, 3.2f, 10, 3);
    static { EntityAttributeBindings.queue(DEMENTOR, DementorEntity::createAttributes); }

    /** Bespoke: the body of a dead player, drawn with their skin; see {@link InferiusEntity}. */
    public static final DeferredHolder<EntityType<?>, EntityType<InferiusEntity>> INFERIUS =
            EntityHelper.register(ENTITY_TYPES, "inferius", InferiusEntity::new, MobCategory.MONSTER, 0.6f, 1.8f);
    static { EntityAttributeBindings.queue(INFERIUS, InferiusEntity::createAttributes); }

    public static final DeferredHolder<EntityType<?>, EntityType<BowtruckleEntity>> BOWTRUCKLE =
            EntityHelper.register(ENTITY_TYPES, "bowtruckle", BowtruckleEntity::new, WildCategory.WILD, 0.3f, 0.6f);
    static { EntityAttributeBindings.queue(BOWTRUCKLE, BowtruckleEntity::createAttributes); }

    public static final DeferredHolder<EntityType<?>, EntityType<CornishPixieEntity>> CORNISH_PIXIE =
            EntityHelper.register(ENTITY_TYPES, "cornish_pixie", CornishPixieEntity::new, WildCategory.WILD, 0.4f, 0.6f);
    static { EntityAttributeBindings.queue(CORNISH_PIXIE, CornishPixieEntity::createAttributes); }

    public static final DeferredHolder<EntityType<?>, EntityType<ThestralEntity>> THESTRAL =
            EntityHelper.register(ENTITY_TYPES, "thestral", ThestralEntity::new, WildCategory.WILD, 1.4f, 1.8f);
    static { EntityAttributeBindings.queue(THESTRAL, ThestralEntity::createAttributes); }

    /** Bespoke — not part of the generic {@code CreatureDefinition} pipeline; see {@link RunespoorEntity}. */
    public static final DeferredHolder<EntityType<?>, EntityType<RunespoorEntity>> RUNESPOOR =
            EntityHelper.register(ENTITY_TYPES, "runespoor", RunespoorEntity::new, WildCategory.WILD, 0.95f, 1.25f);
    static { EntityAttributeBindings.queue(RUNESPOOR, RunespoorEntity::createAttributes); }

    /** Bespoke — not part of the generic {@code CreatureDefinition} pipeline; see {@link HidebehindEntity}. */
    public static final DeferredHolder<EntityType<?>, EntityType<HidebehindEntity>> HIDEBEHIND =
            EntityHelper.register(ENTITY_TYPES, "hidebehind", HidebehindEntity::new, WildCategory.WILD, 0.9f, 1.9f);
    static { EntityAttributeBindings.queue(HIDEBEHIND, HidebehindEntity::createAttributes); }

    public static final DeferredHolder<EntityType<?>, EntityType<PhoenixEntity>> PHOENIX =
            EntityHelper.register(ENTITY_TYPES, "phoenix", PhoenixEntity::new, WildCategory.WILD, 0.7f, 1.0f);
    static { EntityAttributeBindings.queue(PHOENIX, PhoenixEntity::createAttributes); }

    public static final DeferredHolder<EntityType<?>, EntityType<AugureyEntity>> AUGUREY =
            EntityHelper.register(ENTITY_TYPES, "augurey", AugureyEntity::new, WildCategory.WILD, 0.5f, 0.7f);
    static { EntityAttributeBindings.queue(AUGUREY, AugureyEntity::createAttributes); }

    public static final DeferredHolder<EntityType<?>, EntityType<MooncalfEntity>> MOONCALF =
            EntityHelper.register(ENTITY_TYPES, "mooncalf", MooncalfEntity::new, WildCategory.WILD, 0.7f, 1.2f);
    static { EntityAttributeBindings.queue(MOONCALF, MooncalfEntity::createAttributes); }

    public static final DeferredHolder<EntityType<?>, EntityType<StreelerEntity>> STREELER =
            EntityHelper.register(ENTITY_TYPES, "streeler", StreelerEntity::new, WildCategory.WILD, 0.7f, 0.7f);
    static { EntityAttributeBindings.queue(STREELER, StreelerEntity::createAttributes); }

    /**
     * Client-only beam carrier — never spawned or synced by the server, hence tracking range 0 and
     * a tracking interval that effectively never fires. The type is registered on both sides only
     * because the entity renderer needs something to key off.
     */
    public static final DeferredHolder<EntityType<?>, EntityType<BeamEntity>> BEAM =
            EntityHelper.registerMisc(ENTITY_TYPES, "beam", BeamEntity::new, 0.1f, 0.1f,
                    0, Integer.MAX_VALUE);
}
