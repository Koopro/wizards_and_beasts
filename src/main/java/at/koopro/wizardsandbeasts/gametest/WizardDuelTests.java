package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.entity.spell.ProtegoShieldEntity;
import at.koopro.wizardsandbeasts.entity.spell.SpellClashEntity;
import at.koopro.wizardsandbeasts.entity.spell.SpellProjectileEntity;
import at.koopro.wizardsandbeasts.entity.wizard.AurorEntity;
import at.koopro.wizardsandbeasts.entity.wizard.DarkWizardEntity;
import at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity;
import at.koopro.wizardsandbeasts.ministry.trace.AurorSquads;
import at.koopro.wizardsandbeasts.ministry.trace.CaseStage;
import at.koopro.wizardsandbeasts.ministry.trace.Exposure;
import at.koopro.wizardsandbeasts.ministry.trace.Incident;
import at.koopro.wizardsandbeasts.ministry.trace.LegalClass;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryCaseData;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace;
import at.koopro.wizardsandbeasts.ministry.trace.OpenCase;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.spell.expelliarmus.ExpelliarmusDisarmHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/**
 * Wizards who are not players: Aurors and Dark wizards duel with the mod's own spells, and the Aurors a search sends
 * take their wizard alive, accept a surrender, or lose them.
 */
public final class WizardDuelTests {

    /** Height above the test cell. The cells lie at -59 and the world ends at 319, so walls and floor must stay under 378. */
    static final int Y = 370;
    private static final int SIZE = 24;
    private static final int LONG = 900;

    private WizardDuelTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("wizard_duel_auror_and_dark_wizard_trade_spells",
                "duelling wizards: an Auror and a Dark wizard find each other and both cast",
                WizardDuelTests::theyDuel, LONG);
        tests.addAlone("wizard_duel_disarmed_npc_gets_the_wand_back",
                "duelling wizards: Expelliarmus takes the wand, nobody can pick it up, and it comes back",
                WizardDuelTests::disarmed, LONG);
        tests.addAlone("wizard_duel_casts_again_after_disarm_and_stun",
                "duelling wizards: a Dark wizard can return fire after a disarm and a stun wear off",
                WizardDuelTests::castsAgain, LONG);
        tests.addAlone("wizard_duel_aurors_kill_nobody_and_do_not_die",
                "duelling wizards: an Auror's spell leaves its victim alive; a beaten Auror Disapparates",
                WizardDuelTests::takenAlive, LONG);
        tests.addAlone("wizard_duel_shield_turns_a_bolt",
                "duelling wizards: a kind that always shields raises a Shield Charm at a bolt",
                WizardDuelTests::shields, LONG);
        tests.addAlone("wizard_duel_locked_wands_let_go",
                "duelling wizards: two equals whose bolts meet hold still, cast nothing else, and are free again in time",
                WizardDuelTests::lockedWands, LONG);
        tests.addAlone("wizard_duel_squad_arrests_a_downed_wizard",
                "Aurors: a search brings a squad, and the wizard it brings down is heard as caught",
                WizardDuelTests::squadArrests, LONG);
        tests.addAlone("wizard_duel_squad_accepts_surrender",
                "Aurors: an empty hand on one of them answers the case, and the squad leaves",
                WizardDuelTests::squadAcceptsSurrender, LONG);
        tests.addAlone("wizard_duel_squad_loses_a_wizard_who_gets_away",
                "Aurors: out of reach is a search that found nobody; the case stays open",
                WizardDuelTests::squadLosesThem, LONG);
        tests.addAlone("wizard_duel_culprit_comes_with_an_escort",
                "Dark wizards: a culprit is the kind its case names, and the escort leaves with the leader",
                WizardDuelTests::escort, LONG);
    }

    private static void theyDuel(GameTestHelper helper) {
        stage(helper);
        lease(helper, Module.WANDS_AND_SPELLS, Module.DARK_ARTS);
        AurorEntity auror = auror(helper, "auror", 6, 12);
        DarkWizardEntity dark = dark(helper, "death_eater_masked", 16, 12);
        check(helper, auror.armed() && dark.armed() && !auror.worn().isEmpty() && !dark.worn().isEmpty(),
                () -> "a duellist came without a wand or without clothes: " + auror.worn() + dark.worn());
        // A random first disarm followed by repeated stuns can deny the other wizard every turn.
        // Seed only these two mobs so both can finish a windup. Their AI still has to choose a target and cast.
        auror.getRandom().setSeed(0L);
        dark.getRandom().setSeed(1L);
        boolean[] cast = new boolean[2];
        helper.onEachTick(() -> {
            for (SpellProjectileEntity bolt : around(helper, SpellProjectileEntity.class)) {
                cast[0] |= bolt.getOwner() == auror && auror.getTarget() == dark;
                cast[1] |= bolt.getOwner() == dark && dark.getTarget() == auror;
            }
        });
        helper.succeedWhen(() -> check(helper, cast[0] && cast[1],
                () -> "cast so far: Auror " + cast[0] + ", Dark wizard " + cast[1]));
    }

    private static void disarmed(GameTestHelper helper) {
        stage(helper);
        lease(helper, Module.WANDS_AND_SPELLS);
        ServerPlayer player = player(helper, "wandb-duel-disarmer", 6, 12, GameType.CREATIVE);
        DarkWizardEntity dark = dark(helper, "dark_recruit", 10, 12);
        dark.setNoAi(false);
        ExpelliarmusDisarmHandler.apply(helper.getLevel(), dark, player, 1.0f);
        check(helper, dark.getMainHandItem().isEmpty(), () -> "the wand stayed in the hand");
        List<ItemEntity> wands = around(helper, ItemEntity.class);
        check(helper, wands.size() == 1 && wands.getFirst().hasPickUpDelay(),
                () -> "the wand should lie there as something nobody can take: " + wands);
        helper.succeedWhen(() -> {
            check(helper, dark.armed(), () -> "the wand has not come back");
            check(helper, around(helper, ItemEntity.class).isEmpty(), () -> "the knocked-away wand is still lying there");
        });
    }

    private static void castsAgain(GameTestHelper helper) {
        stage(helper);
        lease(helper, Module.WANDS_AND_SPELLS, Module.DARK_ARTS);
        AurorEntity auror = auror(helper, "auror", 6, 12);
        auror.setNoAi(true); // A single interruption, with no follow-up spell to renew it.
        DarkWizardEntity dark = dark(helper, "death_eater_masked", 16, 12);
        dark.disarm(helper.getLevel(), auror.getLookAngle());
        dark.addEffect(new MobEffectInstance(ModEffects.STUPEFY, 100));
        check(helper, !dark.armed() && dark.incapacitated(), () -> "the opening disarm and stun did not take");
        helper.succeedWhen(() -> {
            check(helper, dark.armed() && !dark.silenced(), () -> "the wizard has not recovered");
            check(helper, dark.getTarget() == auror && around(helper, SpellProjectileEntity.class).stream()
                            .anyMatch(bolt -> bolt.getOwner() == dark),
                    () -> "the recovered wizard has not cast at the Auror");
        });
    }

    private static void takenAlive(GameTestHelper helper) {
        stage(helper);
        AurorEntity auror = auror(helper, "auror_veteran", 6, 12);
        auror.setNoAi(true);
        var victim = helper.spawn(EntityType.VILLAGER, new BlockPos(10, Y, 12));
        victim.setNoAi(true);
        check(helper, auror.temper(victim, 1000.0f) < victim.getHealth(), () -> "an Auror's spell would kill");
        victim.setHealth(2.0f);
        check(helper, auror.temper(victim, 5.0f) == 0.0f, () -> "an Auror's spell still hurts somebody at the end");
        DarkWizardEntity dark = dark(helper, "death_eater_masked", 14, 12);
        dark.setNoAi(true);
        check(helper, dark.temper(victim, 5.0f) == 5.0f, () -> "a Dark wizard spared somebody");
        ServerLevel level = helper.getLevel();
        auror.hurtServer(level, level.damageSources().indirectMagic(dark, dark), 1000.0f);
        check(helper, auror.isRemoved(), () -> "a beaten Auror should Disapparate");
        dark.hurtServer(level, level.damageSources().magic(), 1000.0f);
        check(helper, dark.isDeadOrDying(), () -> "a Dark wizard can be killed");
        helper.succeed();
    }

    private static void shields(GameTestHelper helper) {
        stage(helper);
        lease(helper, Module.WANDS_AND_SPELLS);
        ServerPlayer player = player(helper, "wandb-duel-caster", 4, 12, GameType.CREATIVE);
        // 0.7 is the highest any kind has, so it is given a few bolts to answer.
        AurorEntity auror = auror(helper, "auror_veteran", 14, 12);
        boolean[] shielded = new boolean[1];
        helper.onEachTick(() -> {
            auror.setTarget(player);
            auror.setHealth(auror.getMaxHealth());
            auror.removeAllEffects();
            if (helper.getTick() % 15 == 0) {
                SpellProjectileEntity bolt = new SpellProjectileEntity(helper.getLevel(), player,
                        WizardsAndBeastsMod.MODID + ":flipendo");
                var aim = auror.getBoundingBox().getCenter().subtract(bolt.position());
                bolt.shoot(aim.x, aim.y, aim.z, 1.0f, 0.0f);
                helper.getLevel().addFreshEntity(bolt);
            }
            shielded[0] |= around(helper, ProtegoShieldEntity.class).stream()
                    .anyMatch(shield -> auror.getUUID().equals(shield.getCasterUuid()) && shield.findCaster() == auror);
        });
        helper.succeedWhen(() -> check(helper, shielded[0], () -> "no Shield Charm yet"));
    }

    private static void lockedWands(GameTestHelper helper) {
        stage(helper);
        lease(helper, Module.WANDS_AND_SPELLS);
        ServerLevel level = helper.getLevel();
        AurorEntity auror = auror(helper, "auror", 6, 12);
        DarkWizardEntity dark = dark(helper, "death_eater_masked", 16, 12);
        SpellProjectileEntity one = new SpellProjectileEntity(level, auror, WizardsAndBeastsMod.MODID + ":flipendo");
        SpellProjectileEntity two = new SpellProjectileEntity(level, dark, WizardsAndBeastsMod.MODID + ":flipendo");
        check(helper, SpellClashEntity.spawn(level, one.position().lerp(two.position(), 0.5), one, two),
                () -> "the bolts did not lock");
        check(helper, auror.inClash() && dark.inClash(), () -> "a wizard does not know of the clash they are in");
        long began = helper.getTick();
        boolean[] free = new boolean[1];
        helper.onEachTick(() -> {
            boolean locked = auror.inClash() || dark.inClash();
            free[0] |= !locked;
            check(helper, free[0] || helper.getTick() - began <= DuellingWizardEntity.CLASH_HOLD_MAX + 5,
                    () -> "the wands are still locked");
            if (locked && auror.holdsClash() && dark.holdsClash()) {
                check(helper, around(helper, SpellProjectileEntity.class).isEmpty(),
                        () -> "a spell was cast out of a clash");
            }
        });
        helper.succeedWhen(() -> check(helper, free[0], () -> "still locked"));
    }

    // ── squads ──

    private static void squadArrests(GameTestHelper helper) {
        ServerPlayer wizard = sought(helper, "wandb-duel-caught");
        helper.onEachTick(() -> {
            // Held down, so the arrest does not wait on the luck of the duel.
            wizard.addEffect(new MobEffectInstance(ModEffects.PETRIFICUS_TOTALUS, 40));
            keep(Module.MINISTRY);
        });
        helper.succeedWhen(() -> {
            check(helper, data(helper).dossier(wizard.getUUID()).openCase().isEmpty(), () -> "not arrested yet");
            check(helper, data(helper).dossier(wizard.getUUID()).lastCase().isPresent(), () -> "no hearing was held");
            check(helper, around(helper, AurorEntity.class).isEmpty(), () -> "the squad stayed after the arrest");
            check(helper, wizard.isAlive(), () -> "the wizard was brought in dead");
        });
    }

    private static void squadAcceptsSurrender(GameTestHelper helper) {
        ServerPlayer wizard = sought(helper, "wandb-duel-surrender");
        AurorEntity auror = around(helper, AurorEntity.class).getFirst();
        check(helper, wizard.getUUID().equals(auror.quarry()) && !auror.shouldBeSaved(),
                () -> "the Auror was not sent after this wizard, or would be saved");
        wizard.setItemInHand(InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        auror.interact(wizard, InteractionHand.MAIN_HAND);
        check(helper, data(helper).dossier(wizard.getUUID()).openCase().isEmpty(),
                () -> "giving up did not answer the case");
        helper.succeedWhen(() -> check(helper, around(helper, AurorEntity.class).isEmpty()
                && !AurorSquads.pursues(wizard.getUUID()), () -> "the squad stayed after a surrender"));
    }

    private static void squadLosesThem(GameTestHelper helper) {
        ServerPlayer wizard = sought(helper, "wandb-duel-escaped");
        wizard.teleportTo(wizard.getX() + 200.0, wizard.getY(), wizard.getZ());
        helper.succeedWhen(() -> {
            Optional<OpenCase> open = data(helper).dossier(wizard.getUUID()).openCase();
            check(helper, !AurorSquads.pursues(wizard.getUUID()), () -> "the squad is still after them");
            check(helper, open.isPresent() && open.get().searches() == 1 && open.get().nextSearch() > 0L,
                    () -> "getting away should be one fruitless search: " + open);
            check(helper, around(helper, AurorEntity.class).isEmpty(), () -> "the squad did not leave");
        });
    }

    private static void escort(GameTestHelper helper) {
        stage(helper);
        DarkWizardEntity leader = helper.spawn(ModEntities.DARK_WIZARD.get(), new BlockPos(12, Y, 12));
        leader.becomeCulprit(helper.getLevel(), Optional.of(id("death_eater_leader")),
                List.of(id("death_eater_masked_1"), id("death_eater_masked_4")));
        check(helper, leader.kindId().equals(id("death_eater_leader").toString()), () -> "it is " + leader.kindId());
        check(helper, around(helper, DarkWizardEntity.class).size() == 3,
                () -> "the captain should come with two: " + around(helper, DarkWizardEntity.class));
        leader.discard();
        helper.succeedWhen(() -> check(helper, around(helper, DarkWizardEntity.class).isEmpty(),
                () -> "the escort stayed without its leader"));
    }

    // ── shared ──

    /** A survival wizard with Aurors assigned to their case, and the squad the search has just sent. */
    private static ServerPlayer sought(GameTestHelper helper, String name) {
        stage(helper);
        lease(helper, Module.WANDS_AND_SPELLS, Module.MINISTRY);
        ServerPlayer wizard = player(helper, name, 12, 12, GameType.SURVIVAL);
        MinistryCaseData data = data(helper);
        long now = MinistryTrace.now(helper.getLevel().getServer());
        Incident incident = new Incident(data.allocateId(), wizard.getUUID(), name, "crucio",
                helper.getLevel().dimension().identifier(), wizard.blockPosition(), now, LegalClass.DARK,
                Exposure.LOW, false, false, 0, List.of(), Optional.empty(), true);
        data.putIncident(incident);
        OpenCase open = new OpenCase(CaseStage.AURORS_ASSIGNED, List.of(incident.id()), now, 0L, incident.dimension(),
                incident.pos(), now, 0, false).withCaseId(data.allocateId());
        data.putDossier(wizard.getUUID(), data.dossier(wizard.getUUID()).withOpenCase(Optional.of(open)));
        UUID id = wizard.getUUID();
        MinistryTrace.process(helper.getLevel().getServer(), now, id::equals);
        check(helper, AurorSquads.pursues(id) && !around(helper, AurorEntity.class).isEmpty(),
                () -> "the search sent nobody: " + data.dossier(id));
        check(helper, data.dossier(id).openCase().isPresent(), () -> "the case was closed before anybody arrived");
        return wizard;
    }

    static void lease(GameTestHelper helper, Module... modules) {
        for (Module module : modules) {
            WizardTestSupport.atEnd(helper, WizardTestSupport.leaseModule(module));
            helper.onEachTick(() -> keep(module));
        }
    }

    private static void keep(Module module) {
        WizardTestSupport.keepLeased(module);
    }

    static AurorEntity auror(GameTestHelper helper, String kind, int x, int z) {
        return become(helper.spawn(ModEntities.AUROR.get(), new BlockPos(x, Y, z)), kind);
    }

    static DarkWizardEntity dark(GameTestHelper helper, String kind, int x, int z) {
        return become(helper.spawn(ModEntities.DARK_WIZARD.get(), new BlockPos(x, Y, z)), kind);
    }

    static <T extends DuellingWizardEntity> T become(T wizard, String kind) {
        wizard.become(id(kind));
        return wizard;
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
    }

    static ServerPlayer player(GameTestHelper helper, String name, int x, int z, GameType mode) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, mode);
        WizardTestSupport.atEnd(helper, () -> WizardTestSupport.retire(helper, player));
        BlockPos at = helper.absolutePos(new BlockPos(x, Y, z));
        player.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        player.setNoGravity(true);
        return player;
    }

    static <T extends net.minecraft.world.entity.Entity> List<T> around(GameTestHelper helper, Class<T> type) {
        BlockPos min = helper.absolutePos(new BlockPos(-8, Y - 6, -8));
        BlockPos max = helper.absolutePos(new BlockPos(SIZE + 8, Y + 12, SIZE + 8));
        return helper.getLevel().getEntitiesOfClass(type, AABB.encapsulatingFullBlocks(min, max),
                net.minecraft.world.entity.Entity::isAlive);
    }

    /** A walled floor high up, chunks forced: room for a duel, and nothing for anybody to fall off. */
    static void stage(GameTestHelper helper) {
        WizardTestSupport.forceChunks(helper, new BlockPos(-8, Y, -8), new BlockPos(SIZE + 8, Y, SIZE + 8));
        WizardTestSupport.atEnd(helper, () -> clearStage(helper));
        for (int x = 0; x <= SIZE; x++) {
            for (int z = 0; z <= SIZE; z++) {
                boolean wall = x == 0 || z == 0 || x == SIZE || z == SIZE;
                helper.setBlock(new BlockPos(x, Y - 1, z), Blocks.STONE);
                for (int dy = 0; dy <= 3; dy++) {
                    helper.setBlock(new BlockPos(x, Y + dy, z), wall ? Blocks.STONE : Blocks.AIR);
                }
            }
        }
    }

    /**
     * Takes the stage down again, with whoever still stands on it. The stage is wider than a test's plot, so one left
     * up is floor under the next scenario at this height: a person sent across a closed counter walked round it.
     */
    private static void clearStage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos low = helper.absolutePos(new BlockPos(0, Y - 1, 0));
        BlockPos high = helper.absolutePos(new BlockPos(SIZE, Y + 3, SIZE));
        level.getEntities((Entity) null, AABB.encapsulatingFullBlocks(low, high).inflate(8),
                entity -> !(entity instanceof ServerPlayer)).forEach(Entity::discard);
        BlockPos.betweenClosed(low, high)
                .forEach(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
    }

    private static MinistryCaseData data(GameTestHelper helper) {
        return MinistryCaseData.get(helper.getLevel().getServer());
    }
}
