package at.koopro.wizardsandbeasts.settlement.street;

import at.koopro.wizardsandbeasts.diagon.DiagonAlley;
import at.koopro.wizardsandbeasts.entity.goblin.GoblinTellerEntity;
import at.koopro.wizardsandbeasts.entity.niffler.NifflerEntity;
import at.koopro.wizardsandbeasts.entity.niffler.ai.NifflerSeekShinyItemGoal;
import at.koopro.wizardsandbeasts.prophet.DailyProphet;
import at.koopro.wizardsandbeasts.prophet.ProphetNews;
import at.koopro.wizardsandbeasts.registry.CurrencyItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Random;

/**
 * Now and then a Niffler gets out of Gringotts. Goblins keep them to dig for treasure (Fantastic Beasts and Where to Find
 * Them, "Niffler"), and what one does in a street full of purses is known from New York (the film Fantastic Beasts,
 * 2016). It runs down Diagon Alley from one passer-by to the next with a goblin after it who is always a little too slow.
 * Whoever catches it gives the goblin time to come up, and is paid for it; left alone, the goblin has it in the end.
 *
 * <p>About one day in {@link #ONE_IN}, at an hour the day's own dice say, once a day at most ({@link NifflerData}), and
 * only with somebody in the alley. Neither of the two is ever saved: a restart ends the hunt.
 */
@NullMarked
public final class NifflerHunt {

    private static final int ONE_IN = 4;
    private static final int DICE = 30;
    /** The hours it can begin at, and how long after its hour it still does, in ticks of the day. */
    private static final int FIRST_HOUR = 1500;
    private static final int LAST_HOUR = 9000;
    private static final int STILL = 2000;
    /** Left alone, the goblin has it after this long. */
    private static final int LASTS = 2400;
    private static final int GOES_HOME = 800;
    /** Before the steps of Gringotts, in the template. */
    private static final BlockPos STEPS = new BlockPos(80, 7, 24);
    private static final double HEARD = 32.0;
    /** How long it gloats over what it took, which is when it can be had. */
    private static final int GLOATS = 50;
    private static final int REWARD = 5;
    private static final String KEY = "npc.wizards_and_beasts.niffler_hunt.";

    private static @Nullable NifflerHunt hunt;

    private final ServerLevel level;
    private final BlockPos steps;
    private final List<BoundingBox> walks;
    private final Runaway niffler;
    private final Goblin goblin;
    private final long began;
    private long over;

    private NifflerHunt(ServerLevel level, BlockPos steps, List<BoundingBox> walks) {
        this.level = level;
        this.steps = steps;
        this.walks = walks;
        this.niffler = new Runaway(level, this);
        this.goblin = new Goblin(level, this);
        this.began = level.getGameTime();
    }

    /** Whether a Niffler gets out in the shift {@code index}, and at what tick of the day; -1 for a quiet day. */
    static int hour(long seed, long index) {
        Random random = Shifts.random(seed, index, DICE);
        return Shifts.night(index) || random.nextInt(ONE_IN) != 0 ? -1 : FIRST_HOUR + random.nextInt(LAST_HOUR - FIRST_HOUR);
    }

    /** Looked at with the street, once a second while anybody is in the alley. */
    static void look(ServerLevel level, long now, boolean open) {
        NifflerHunt running = hunt;
        if (running != null) {
            if (!open || running.ended()) {
                running.close();
            }
            return;
        }
        if (!open || NifflerData.get(level.getServer()).done(now)) {
            return;
        }
        int hour = hour(level.getServer().overworld().getSeed(), now);
        int time = (int) Math.floorMod(level.getServer().overworld().getDayTime(), 24000L);
        if (hour < 0 || time < hour || time > hour + STILL) {
            return;
        }
        BlockPos steps = DiagonAlley.ORIGIN.offset(STEPS);
        if (!level.isPositionEntityTicking(steps) || StreetPeople.seen(level, steps.getCenter())) {
            return; // not out of thin air
        }
        begin(level, steps, Street.DIAGON_ALLEY.walks().stream().map(walk -> walk.moved(DiagonAlley.ORIGIN.getX(),
                DiagonAlley.ORIGIN.getY(), DiagonAlley.ORIGIN.getZ())).toList());
        NifflerData.get(level.getServer()).done(now, true);
    }

    /** Lets one out at {@code steps}, to run about on {@code walks}. Public for game tests, which cannot wait for the day. */
    public static NifflerHunt begin(ServerLevel level, BlockPos steps, List<BoundingBox> walks) {
        stop();
        NifflerHunt begun = new NifflerHunt(level, steps, walks);
        Vec3 at = Vec3.atBottomCenterOf(steps);
        begun.goblin.snapTo(at.x, at.y, at.z, 90.0f, 0.0f);
        begun.niffler.snapTo(at.x, at.y, at.z, 90.0f, 0.0f);
        level.addFreshEntity(begun.niffler);
        level.addFreshEntity(begun.goblin);
        hunt = begun;
        begun.call("loose");
        return begun;
    }

    /** Nobody is in the alley any more. */
    static void leftAlone() {
        if (hunt != null && hunt.level.dimension() == DiagonAlley.LEVEL) {
            hunt.close();
        }
    }

    public static void stop() {
        if (hunt != null) {
            hunt.close();
        }
    }

    public NifflerEntity niffler() {
        return niffler;
    }

    public GoblinTellerEntity goblin() {
        return goblin;
    }

    private void close() {
        spill();
        niffler.discard();
        goblin.discard();
        if (hunt == this) {
            hunt = null;
        }
    }

    /** Whether there is nothing left of it: the goblin is back at the bank, or nobody is there to see them any more. */
    private boolean ended() {
        long now = level.getGameTime();
        if (goblin.isRemoved() || over == 0 && niffler.isRemoved()) {
            return true;
        }
        if (over == 0) {
            if (now - began > LASTS) {
                caught(null);
            }
            return false;
        }
        boolean home = goblin.distanceToSqr(Vec3.atBottomCenterOf(steps)) < 9.0;
        return now - over > 60 && (home || now - over > GOES_HOME) && !StreetPeople.seen(level, goblin.getEyePosition())
                || now - over > GOES_HOME * 2;
    }

    /** Everything it picked up is real and goes back to whoever lost it, or as near as can be. */
    private void spill() {
        for (int i = 0; i < niffler.getPouch().getContainerSize(); i++) {
            ItemStack stack = niffler.getPouch().removeItemNoUpdate(i);
            if (!stack.isEmpty()) {
                level.addFreshEntity(new ItemEntity(level, niffler.getX(), niffler.getY() + 0.3, niffler.getZ(), stack));
            }
        }
    }

    /** Somebody has it by the scruff; null for the goblin himself. */
    private void caught(@Nullable ServerPlayer by) {
        over = level.getGameTime();
        Vec3 at = niffler.position();
        level.playSound(null, niffler.blockPosition(), ModSounds.NIFFLER_SQUIRM.get(), SoundSource.NEUTRAL, 1.0f, 1.0f);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(CurrencyItemRegistry.GALLEON.get())),
                at.x, at.y + 0.5, at.z, 24, 0.2, 0.2, 0.2, 0.08);
        spill();
        niffler.discard();
        if (by == null) {
            goblin.snapTo(at.x, at.y, at.z, goblin.getYRot(), 0.0f);
            call("goblin_has_it");
            return;
        }
        goblin.payTo(by);
        ProphetNews.get(level.getServer()).report(DailyProphet.day(level.getServer()), "prophet.wizards_and_beasts.story.niffler",
                by.getGameProfile().name());
    }

    private void call(String line) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(goblin) < HEARD * HEARD) {
                goblin.say(player, line);
            }
        }
    }

    /** The Niffler, which no world keeps and nobody's rules for tame ones apply to. */
    private static final class Runaway extends NifflerEntity {

        private final NifflerHunt hunt;
        private long gloatsUntil;

        private Runaway(ServerLevel level, NifflerHunt hunt) {
            super(ModEntities.NIFFLER.get(), level);
            this.hunt = hunt;
            setInvulnerable(true);
            markGrownFromBaby(); // comes alone: a wild one's litter would be saved with the street
            goalSelector.addGoal(1, new FloatGoal(this));
            goalSelector.addGoal(2, new Gloat());
            goalSelector.addGoal(3, new NifflerSeekShinyItemGoal(this));
            goalSelector.addGoal(4, new Rob());
        }

        @Override
        protected void registerGoals() {
            // Its own, once it knows whose hunt it is: none of a wild one's.
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }

        @Override
        public int pickUp(ItemEntity item) {
            int taken = super.pickUp(item);
            if (taken > 0) {
                gloat();
            }
            return taken;
        }

        private void gloat() {
            gloatsUntil = level().getGameTime() + GLOATS;
            getNavigation().stop();
            setHoarding(true);
        }

        private boolean gloating() {
            return level().getGameTime() < gloatsUntil;
        }

        @Override
        protected InteractionResult mobInteract(Player player, InteractionHand hand) {
            if (!(player instanceof ServerPlayer by) || isRemoved()) {
                return InteractionResult.SUCCESS;
            }
            // Running, it slips through the fingers; over its loot, or crept up on, it does not look up.
            if (gloating() || player.isShiftKeyDown() || getDeltaMovement().horizontalDistanceSqr() < 1.0e-4) {
                hunt.caught(by);
            } else {
                level().playSound(null, blockPosition(), ModSounds.NIFFLER_SQUIRM.get(), SoundSource.NEUTRAL, 1.0f, 1.3f);
                by.displayClientMessage(Component.translatable(KEY + "slips"), true);
                getNavigation().stop();
            }
            return InteractionResult.SUCCESS;
        }

        private final class Gloat extends Goal {

            private Gloat() {
                setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
            }

            @Override
            public boolean canUse() {
                return gloating();
            }

            @Override
            public void stop() {
                setHoarding(false);
            }
        }

        /** From one purse to the next, and between them anywhere away from the goblin. */
        private final class Rob extends Goal {

            private @Nullable SettlementNpcEntity purse;
            private @Nullable SettlementNpcEntity robbed;
            private long nextPurse;

            private Rob() {
                setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
            }

            @Override
            public boolean canUse() {
                return true;
            }

            @Override
            public boolean requiresUpdateEveryTick() {
                return true;
            }

            @Override
            public void tick() {
                long now = level().getGameTime();
                SettlementNpcEntity of = purse;
                if (of != null) {
                    if (of.isRemoved()) {
                        purse = null;
                    } else if (distanceToSqr(of) < 2.6) {
                        rob(of);
                        return;
                    }
                }
                if (!getNavigation().isDone() && !(of != null && tickCount % 20 == 0)) {
                    return;
                }
                if (purse == null && now >= nextPurse) {
                    nextPurse = now + 100;
                    purse = level().getEntitiesOfClass(SettlementNpcEntity.class, getBoundingBox().inflate(24.0, 4.0, 24.0),
                            npc -> npc.isVisitor() && npc != robbed).stream()
                            .min(java.util.Comparator.comparingDouble(Runaway.this::distanceToSqr)).orElse(null);
                }
                if (purse != null) {
                    getNavigation().moveTo(purse, 1.5);
                } else {
                    BoundingBox walk = hunt.walks.get(random.nextInt(hunt.walks.size()));
                    getNavigation().moveTo(walk.minX() + random.nextInt(walk.getXSpan()) + 0.5, walk.minY(),
                            walk.minZ() + random.nextInt(walk.getZSpan()) + 0.5, 1.5);
                }
            }

            private void rob(SettlementNpcEntity of) {
                purse = null;
                robbed = of;
                nextPurse = level().getGameTime() + GLOATS + 120;
                gloat();
                of.attend(Runaway.this, GLOATS);
                ((ServerLevel) level()).sendParticles(new ItemParticleOption(ParticleTypes.ITEM,
                        new ItemStack(CurrencyItemRegistry.SICKLE.get())), of.getX(), of.getY() + 0.9, of.getZ(), 8, 0.1, 0.1, 0.1, 0.05);
                level().playSound(null, blockPosition(), net.minecraft.sounds.SoundEvents.CHAIN_STEP, SoundSource.NEUTRAL, 0.8f, 1.8f);
                for (ServerPlayer player : ((ServerLevel) level()).players()) {
                    if (player.distanceToSqr(of) < 144.0) {
                        of.say(player, Component.translatable(KEY + "robbed." + random.nextInt(3)));
                    }
                }
            }
        }
    }

    /** The goblin who let it out, or will be said to have. */
    private static final class Goblin extends GoblinTellerEntity {

        private final NifflerHunt hunt;
        private @Nullable ServerPlayer owes;

        private Goblin(ServerLevel level, NifflerHunt hunt) {
            super(ModEntities.GOBLIN_TELLER.get(), level);
            this.hunt = hunt;
            setInvulnerable(true);
            goalSelector.addGoal(1, new FloatGoal(this));
            goalSelector.addGoal(2, new Chase());
            goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0f));
        }

        @Override
        protected void registerGoals() {
            // Its own, see the constructor.
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }

        /** Out here it has no counter: nobody gets at their vault in the street. */
        @Override
        protected InteractionResult mobInteract(Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer asks && hand == InteractionHand.MAIN_HAND) {
                say(asks, hunt.over == 0 ? "asks" : "after");
            }
            return InteractionResult.SUCCESS;
        }

        private void say(ServerPlayer player, String line) {
            player.sendSystemMessage(Component.translatable("npc.wizards_and_beasts.says", getDisplayName(),
                    Component.translatable(KEY + line)));
        }

        private void payTo(ServerPlayer player) {
            owes = player;
        }

        private final class Chase extends Goal {

            private Chase() {
                setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
            }

            @Override
            public boolean canUse() {
                return true;
            }

            @Override
            public void tick() {
                ServerPlayer to = owes;
                if (to != null) {
                    boolean gone = to.isRemoved() || to.level() != level();
                    if (gone || distanceToSqr(to) < 6.0 || level().getGameTime() - hunt.over > 300) {
                        owes = null;
                        getNavigation().stop();
                        if (!gone) {
                            say(to, "paid");
                            triggerAnim(ACTION_CONTROLLER, "bow");
                            ItemStack reward = new ItemStack(CurrencyItemRegistry.GALLEON.get(), REWARD);
                            to.getInventory().add(reward);
                            if (!reward.isEmpty()) { // what did not fit, all of it or some
                                to.drop(reward, false);
                            }
                        }
                    } else if (tickCount % 10 == 0) {
                        getNavigation().moveTo(to, 1.3);
                    }
                } else if (hunt.over == 0) {
                    getLookControl().setLookAt(hunt.niffler);
                    if (tickCount % 20 == 0) {
                        // Near enough to grab at it, never near enough to have it.
                        if (distanceToSqr(hunt.niffler) > 9.0) {
                            getNavigation().moveTo(hunt.niffler, 1.15);
                        } else {
                            getNavigation().stop();
                            hunt.niffler.gloatsUntil = 0;
                        }
                    }
                } else if (level().getGameTime() - hunt.over > 60 && getNavigation().isDone()) {
                    getNavigation().moveTo(hunt.steps.getX() + 0.5, hunt.steps.getY(), hunt.steps.getZ() + 0.5, 0.9);
                }
            }
        }
    }
}
