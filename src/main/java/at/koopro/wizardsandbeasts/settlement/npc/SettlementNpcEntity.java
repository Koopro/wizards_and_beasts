package at.koopro.wizardsandbeasts.settlement.npc;

import net.minecraft.world.entity.Entity;
import at.koopro.wizardsandbeasts.settlement.street.Outing;
import java.util.function.Consumer;
import java.util.Deque;
import java.util.ArrayDeque;
import at.koopro.wizardsandbeasts.azkaban.prison.WardenWatch;
import at.koopro.wizardsandbeasts.artefact.erised.ErisedService;
import at.koopro.wizardsandbeasts.azkaban.inmate.InmatePeople;
import at.koopro.wizardsandbeasts.entity.wizard.WizardCasting;
import at.koopro.wizardsandbeasts.entity.wizard.WizardNpcType;
import at.koopro.wizardsandbeasts.location.LocationProgression;
import at.koopro.wizardsandbeasts.location.RoleHost;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.settlement.SettlementNames;
import at.koopro.wizardsandbeasts.settlement.road.Escapee;
import at.koopro.wizardsandbeasts.settlement.road.Travellers;
import at.koopro.wizardsandbeasts.settlement.street.StreetTalk;
import at.koopro.wizardsandbeasts.snatcher.camp.SnatcherCaptives;
import at.koopro.wizardsandbeasts.travel.courier.CourierService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

/**
 * One of a settlement's people. A single entity for every profession, as {@code GoblinTellerEntity} is for its four
 * roles: what differs is {@code npc_roles/<id>.json}, a skin and what they wear, and a role is not worth an {@code
 * EntityType}.
 *
 * <p>Who they are is the post's record ({@code SettlementData}), not this object: this is one copy of them, which a
 * chunk can unload and a post can replace. They never drop anything and do not die: {@code SettlementEvents} has them
 * Apparate away from a lethal blow, and their post brings them back.
 *
 * <p>Implements {@link Npc}, so the Ministry counts them as a person. They are in neither the {@code muggles} tag nor
 * {@code ministry_officials}, so a wizard's cast in a hamlet is seen by no Muggle and reported by nobody.
 */
public class SettlementNpcEntity extends PathfinderMob implements Npc, RoleHost {

    /** How far from their post someone wanders. */
    public static final int HOME_RADIUS = 10;
    /** The same in Diagon Alley and in every shop that keeps hours: a step to each side. Its counters are open at one end, and beyond it is the shop. */
    public static final int COUNTER_RADIUS = 2;
    /** How long they stand and listen after being spoken to. */
    private static final int LISTEN_TICKS = 200;
    /** How often somebody under a roof thinks again before a stroll that would lead off the floor. */
    private static final int STROLL_TRIES = 6;
    /** The same for somebody who was only passing. */
    private static final int BYSTANDER_TICKS = 60;

    /** The role's id. Synced because the client picks the skin from it. */
    private static final EntityDataAccessor<String> DATA_ROLE =
            SynchedEntityData.defineId(SettlementNpcEntity.class, EntityDataSerializers.STRING);

    /** A common face, for a role that names some; empty for a person with a skin of their own. */
    private static final EntityDataAccessor<String> DATA_FACE =
            SynchedEntityData.defineId(SettlementNpcEntity.class, EntityDataSerializers.STRING);

    /** The role's outfit. Synced because roles are server data; not saved, the role's file says it. */
    private static final List<EntityDataAccessor<ItemStack>> DATA_WORN = List.of(
            SynchedEntityData.defineId(SettlementNpcEntity.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(SettlementNpcEntity.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(SettlementNpcEntity.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(SettlementNpcEntity.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(SettlementNpcEntity.class, EntityDataSerializers.ITEM_STACK));

    private long listeningUntil;
    /** Here for a while and never saved ({@link #visitor}); a visitor with a walk strolls over it, any other stands still. */
    private boolean visitor;
    private @Nullable BoundingBox walk;
    private float facing;
    /** What a strolling visitor came for; null for everybody else. */
    private @Nullable Outing outing;
    /** Where they are going on purpose, the next place first, and what comes of it. */
    private final Deque<BlockPos> way = new ArrayDeque<>();
    private double pace;
    private int wayTicks;
    private @Nullable Consumer<Boolean> arrival;
    /** What holds their eye while they stand, a place or somebody. */
    private @Nullable Vec3 gaze;
    private @Nullable Entity gazeAt;
    private long attendUntil;
    private long nodUntil;
    /** From the street round the shelves and the counter's end is further than the 16 blocks a mob looks by itself. */
    public static final float PATH_LENGTH = 40.0f;
    private static final float STROLL_LENGTH = 16.0f;

    public SettlementNpcEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        if (getNavigation() instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
        }
    }

    /**
     * Somebody who keeps a place without a settlement post, for a structure that places its own people (Azkaban's gate
     * desk). Not yet in the world. With no post to bring them back they cannot be hurt, and they stay within a step or
     * two of {@code feet}.
     *
     * @param role the role's id, with its namespace
     */
    public static @Nullable SettlementNpcEntity keeper(ServerLevelAccessor level, String role, BlockPos feet, float yaw) {
        return keeper(level, role, feet, yaw, 0);
    }

    /** The same, as the {@code person}-th of the people the role names; beyond the last name it starts over. */
    public static @Nullable SettlementNpcEntity keeper(ServerLevelAccessor level, String role, BlockPos feet, float yaw,
                                                       int person) {
        SettlementNpcEntity npc = ModEntities.SETTLEMENT_NPC.get().create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (npc == null) {
            return null;
        }
        npc.snapTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, yaw, 0.0f);
        npc.setYHeadRot(yaw);
        npc.setYBodyRot(yaw);
        npc.setHomeTo(feet, 1);
        npc.setInvulnerable(true);
        npc.setRoleId(role);
        NpcRole definition = npc.role();
        if (definition != null && !definition.names().isEmpty()) {
            npc.setCustomName(Component.translatable(definition.names().get(person % definition.names().size())));
        }
        return npc;
    }

    /**
     * Somebody who is only here for a while: placed by whoever keeps count of them and never saved, so no reload can bring
     * one twice. They stand on {@code feet} looking along {@code yaw}, or, given a {@code walk}, stroll over that ground.
     */
    public static @Nullable SettlementNpcEntity visitor(ServerLevelAccessor level, String role, BlockPos feet, float yaw,
                                                        @Nullable BoundingBox walk) {
        SettlementNpcEntity npc = keeper(level, role, feet, yaw);
        if (npc != null) {
            npc.visitor = true;
            npc.walk = walk;
            npc.facing = yaw;
            if (walk != null) {
                npc.clearHome();
                npc.outing = new Outing(npc);
            } else {
                npc.doors(false);
            }
        }
        return npc;
    }

    public boolean isVisitor() {
        return visitor;
    }

    /** Sends them home by way of a shop, or gone with a crack where none is open. They are discarded when nobody sees it. */
    public void leave() {
        if (!(level() instanceof ServerLevel server) || leaving()) {
            return;
        }
        if (outing == null) {
            outing = new Outing(this);
        }
        doors(true);
        clearHome();
        outing.leave(server);
    }

    public boolean leaving() {
        return outing != null && outing.leaving();
    }

    /** Lets them come into the street out of {@code shop}, from {@code corner} of it, and to {@code place} if they stand. */
    public void arriveFrom(at.koopro.wizardsandbeasts.settlement.post.SettlementPostBlockEntity shop, BlockPos corner, BlockPos place) {
        snapTo(corner.getX() + 0.5, corner.getY(), corner.getZ() + 0.5);
        if (outing == null) {
            outing = new Outing(this);
        }
        doors(true);
        outing.arrive((ServerLevel) level(), shop, walk == null ? place : null);
    }

    /** They have reached the place they keep. */
    public void keepPlace() {
        outing = null;
        doors(false);
    }

    private void doors(boolean open) {
        if (getNavigation() instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(open);
        }
    }

    /** What they came into the street for, or null for somebody who does not stroll. */
    public @Nullable Outing outing() {
        return outing;
    }

    // ---- going somewhere on purpose

    /** The longest anybody is under way to one place. */
    private static final int WAY_TICKS = 300;

    /**
     * Goes from one place to the next and then calls {@code then}, with whether they got there. A newer errand replaces an
     * older one, whose {@code then} is never called. Being spoken to only holds them up.
     */
    public void follow(List<BlockPos> places, double speed, Consumer<Boolean> then) {
        way.clear();
        way.addAll(places);
        pace = speed;
        wayTicks = 0;
        arrival = then;
        gaze = null;
        gazeAt = null;
        getNavigation().stop();
        getNavigation().setRequiredPathLength(PATH_LENGTH);
    }

    /** Whether they are on their way somewhere. */
    public boolean underWay() {
        return arrival != null;
    }

    /** Stops where they are, and forgets where they were going. */
    public void halt() {
        way.clear();
        arrival = null;
        getNavigation().stop();
        getNavigation().setRequiredPathLength(STROLL_LENGTH);
    }

    private void arrive(boolean there) {
        Consumer<Boolean> then = arrival;
        halt();
        if (then != null) {
            then.accept(there);
        }
    }

    /** Looks at a place until told otherwise; null for wherever they like. */
    public void gaze(@Nullable Vec3 at) {
        gaze = at;
        gazeAt = null;
    }

    public void gazeAt(Entity somebody) {
        gazeAt = somebody;
        gaze = null;
    }

    /** Turns to a customer for so many ticks and stands still. */
    public void attend(Entity customer, int ticks) {
        gazeAt(customer);
        attendUntil = level().getGameTime() + ticks;
        heed(ticks);
    }

    /** A nod, in talk. */
    public void nod() {
        nodUntil = level().getGameTime() + 8;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (attendUntil != 0 && level.getGameTime() >= attendUntil) {
            attendUntil = 0;
            gazeAt = null;
        }
        if (outing != null && (tickCount + getId()) % Outing.LOOK_TICKS == 0 && level.getGameTime() >= listeningUntil) {
            outing.look(level);
        }
    }

    /** The way they look when nobody holds their eye. */
    public float facing() {
        return facing;
    }

    @Override
    public boolean shouldBeSaved() {
        return !visitor && super.shouldBeSaved();
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new ShopkeeperNavigation(this, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ROLE, "");
        builder.define(DATA_FACE, "");
        DATA_WORN.forEach(piece -> builder.define(piece, ItemStack.EMPTY));
    }

    public String roleId() {
        return this.entityData.get(DATA_ROLE);
    }

    public void setRoleId(String id) {
        this.entityData.set(DATA_ROLE, id);
        NpcRole role = level().isClientSide() ? null : role();
        if (role != null) {
            for (int i = 0; i < DATA_WORN.size(); i++) {
                this.entityData.set(DATA_WORN.get(i),
                        i < role.outfit().size() ? role.outfit().get(i).stack() : ItemStack.EMPTY);
            }
            if (!role.faces().contains(face())) {
                this.entityData.set(DATA_FACE, role.faces().isEmpty() ? "" : Util.getRandom(role.faces(), getRandom()));
            }
            AttributeInstance scale = getAttribute(Attributes.SCALE);
            if (scale != null) {
                scale.setBaseValue(role.scale());
            }
            hold(EquipmentSlot.MAINHAND, role.holds().main());
            hold(EquipmentSlot.OFFHAND, role.holds().off());
        }
    }

    private void hold(EquipmentSlot hand, Optional<WizardNpcType.Piece> piece) {
        setItemSlot(hand, piece.map(WizardNpcType.Piece::stack).orElse(ItemStack.EMPTY));
        setDropChance(hand, 0.0f);
    }

    /** The common face they were given, or empty. */
    public String face() {
        return this.entityData.get(DATA_FACE);
    }

    /** What they wear over their skin, in the order it is drawn. */
    public List<ItemStack> worn() {
        List<ItemStack> worn = new ArrayList<>(DATA_WORN.size());
        for (EntityDataAccessor<ItemStack> piece : DATA_WORN) {
            ItemStack stack = this.entityData.get(piece);
            if (!stack.isEmpty()) {
                worn.add(stack);
            }
        }
        return worn;
    }

    /** The role's definition, on the server; null when its file has gone from the datapack. */
    public @Nullable NpcRole role() {
        return NpcRoles.get(roleId());
    }

    @Override
    public String hostRole() {
        return roleId();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Role", roleId());
        if (!face().isEmpty()) {
            output.putString("Face", face());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.getString("Face").ifPresent(face -> this.entityData.set(DATA_FACE, face));
        input.getString("Role").ifPresent(this::setRoleId);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new ListenGoal());
        goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        WardenWatch watch = new WardenWatch(this);
        goalSelector.addGoal(2, watch.rounds());
        goalSelector.addGoal(2, new WayGoal());
        goalSelector.addGoal(2, new GazeGoal());
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 0.6));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.5) {
            @Override
            public boolean canUse() {
                return !visitor && super.canUse();
            }

            @Override
            protected @Nullable Vec3 getPosition() {
                Vec3 to = super.getPosition();
                for (int i = 1; i < STROLL_TRIES && to != null && leavesTheFloor(to); i++) {
                    to = super.getPosition();
                }
                return to;
            }

            @Override
            public void start() {
                super.start();
                if (leavesTheFloor(getNavigation().getPath())) {
                    getNavigation().stop();
                }
            }
        });
        goalSelector.addGoal(4, new WalkGoal());
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return (!visitor || walk != null) && super.canUse();
            }
        });
        goalSelector.addGoal(7, new FaceOutGoal());
        goalSelector.addGoal(0, watch); // last, so that whoever it looks at is looked at
    }

    /**
     * Whether a stroll would take somebody who keeps a room upstairs, where no customer finds them, or by way of a seat
     * onto the counter. Out of doors a step up is only a hill.
     */
    private boolean leavesTheFloor(@Nullable Path path) {
        if (path == null || !hasHome() || !homeIsRoofed()) {
            return false;
        }
        int floor = floor();
        for (int i = 0; i < path.getNodeCount(); i++) {
            if (path.getNode(i).y > floor) {
                return true;
            }
        }
        return false;
    }

    private boolean leavesTheFloor(Vec3 to) {
        return hasHome() && homeIsRoofed()
                && (to.y >= floor() + 1 || leavesTheFloor(getNavigation().createPath(to.x, to.y, to.z, 1)));
    }

    private int floor() {
        return Math.max(getHomePosition().getY() + 1, getBlockY());
    }

    /** Goes by the blocks, not by the light: a room that has only just loaded or been built is still lit like the open. */
    private boolean homeIsRoofed() {
        BlockPos home = getHomePosition();
        return level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, home.getX(), home.getZ()) > home.getY() + 1;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (level().isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS_SERVER;
        }
        NpcRole role = role();
        if (role != null && role.shady() && SnatcherCaptives.fighting(serverPlayer, position())) {
            serverPlayer.sendSystemMessage(Component.translatable("npc.wizards_and_beasts.shady.busy", getDisplayName()));
            return InteractionResult.SUCCESS;
        }
        if (role != null && role.bystander()) {
            listeningUntil = level().getGameTime() + BYSTANDER_TICKS;
            getNavigation().stop();
            getLookControl().setLookAt(serverPlayer);
            Component news = StreetTalk.news(this, serverPlayer, getRandom().nextLong());
            NpcRole.Line line = news != null ? null
                    : NpcTalk.greet(role, ErisedService.gazer(serverPlayer), getRandom().nextLong());
            if (news != null || line != null) {
                say(serverPlayer, news != null ? news : Component.translatable(line.text()));
            }
            return InteractionResult.SUCCESS;
        }
        listeningUntil = level().getGameTime() + LISTEN_TICKS;
        getNavigation().stop();
        if (InmatePeople.is(this)) {
            InmatePeople.spokenTo(serverPlayer);
        }
        if (ModuleManager.isEnabled(Module.SETTLEMENTS)) {
            CourierService.deliverAt(serverPlayer, this);
            if (LocationProgression.openAtHost(serverPlayer, this)) {
                return InteractionResult.SUCCESS;
            }
        }
        // Their shop's module is off: they are still a person, and still say so.
        serverPlayer.sendSystemMessage(Component.translatable("npc.wizards_and_beasts.closed", getDisplayName(),
                SettlementNames.of(serverPlayer, this)));
        return InteractionResult.SUCCESS;
    }

    /** Minds somebody for so many ticks, instead of strolling on. */
    public void heed(int ticks) {
        listeningUntil = Math.max(listeningUntil, level().getGameTime() + ticks);
    }

    /** Says something to one player, in the chat, under their own name. */
    public void say(ServerPlayer player, Component line) {
        player.sendSystemMessage(Component.translatable("npc.wizards_and_beasts.says", getDisplayName(), line));
    }

    /**
     * Whoever deals in the woods or walks the open road does not duel: struck by somebody, they are gone, and their goods
     * with them.
     */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (InmatePeople.is(this) && amount > 0.0f && source.getEntity() instanceof Player player) {
            InmatePeople.shrink(this, player);
            return false;
        }
        NpcRole role = role();
        boolean traveller = Travellers.is(this);
        if (role != null && (role.shady() || traveller) && amount > 0.0f && source.getEntity() instanceof Player && !isRemoved()) {
            if (traveller) {
                Travellers.struck(level, this);
            }
            if (Escapee.is(this)) { // he has no wand to be gone with
                Escapee.runs(level, this);
            } else {
                WizardCasting.crack(level, position());
            }
            discard();
            return true;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    /** From one place of {@link #way} to the next. */
    private final class WayGoal extends Goal {

        private WayGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return arrival != null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            BlockPos next = way.peekFirst();
            if (next == null) {
                arrive(true);
                return;
            }
            double x = next.getX() + 0.5 - getX();
            double z = next.getZ() + 0.5 - getZ();
            if (x * x + z * z < 0.36 && Math.abs(next.getY() - getY()) < 1.1) {
                way.removeFirst();
                wayTicks = 0;
                getNavigation().stop();
            } else if (++wayTicks > WAY_TICKS) {
                arrive(false);
            } else if (getNavigation().isDone() && wayTicks % 10 == 1) {
                // To the block itself, not next to it: a door is passed in the middle.
                getNavigation().moveTo(getNavigation().createPath(next, 0), pace);
            }
        }
    }

    /** Looks at whatever holds their eye, and nods to somebody they talk with. */
    private final class GazeGoal extends Goal {

        private GazeGoal() {
            setFlags(EnumSet.of(Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return !underWay() && (gaze != null || gazeAt != null && !gazeAt.isRemoved());
        }

        @Override
        public void tick() {
            Vec3 at = gazeAt != null ? gazeAt.getEyePosition() : gaze;
            if (at != null) {
                boolean down = nodUntil > level().getGameTime();
                getLookControl().setLookAt(at.x, at.y - (down ? 0.7 : 0.0), at.z, 20.0f, 20.0f);
            }
        }
    }

    /** Up and down a stretch of ground, with a stop now and then. */
    private final class WalkGoal extends Goal {

        private int pause;

        private WalkGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return walk != null && (outing == null || !outing.busy()) && --pause <= 0;
        }

        @Override
        public boolean canContinueToUse() {
            return !getNavigation().isDone();
        }

        @Override
        public void start() {
            BoundingBox ground = walk;
            if (ground != null) {
                int x = ground.minX() + getRandom().nextInt(ground.getXSpan());
                int z = ground.minZ() + getRandom().nextInt(ground.getZSpan());
                int y = ground.minY();
                if (ground.getYSpan() > 1) { // open country, which is not as flat as a street
                    y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    if (y < ground.minY() || y > ground.maxY() || !level().getFluidState(new BlockPos(x, y - 1, z)).isEmpty()) {
                        return;
                    }
                }
                getNavigation().moveTo(x + 0.5, y, z + 0.5, 0.5);
            }
        }

        @Override
        public void stop() {
            pause = 20 + getRandom().nextInt(80);
        }
    }

    /** Somebody who stands still looks across the lane again when nobody holds their eye. */
    private final class FaceOutGoal extends Goal {

        private FaceOutGoal() {
            setFlags(EnumSet.of(Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return visitor && walk == null;
        }

        @Override
        public void tick() {
            Vec3 out = Vec3.directionFromRotation(0.0f, facing).scale(4.0).add(getEyePosition());
            getLookControl().setLookAt(out.x, out.y, out.z);
        }
    }

    /** Stands still and faces whoever spoke, rather than strolling out of reach of their own counter. */
    private final class ListenGoal extends Goal {

        private ListenGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return level().getGameTime() < listeningUntil;
        }

        @Override
        public void start() {
            getNavigation().stop();
        }
    }
}
