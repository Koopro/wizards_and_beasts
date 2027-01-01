package at.koopro.wizardsandbeasts.settlement.post;

import at.koopro.wizardsandbeasts.settlement.hours.ShopRoom;
import at.koopro.wizardsandbeasts.settlement.hours.ShopHours;
import at.koopro.wizardsandbeasts.settlement.hours.ShopDoors;
import at.koopro.wizardsandbeasts.entity.wizard.WizardCasting;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import java.util.List;
import java.util.Set;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModBlockEntities;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.settlement.PostRef;
import at.koopro.wizardsandbeasts.settlement.SettlementData;
import at.koopro.wizardsandbeasts.settlement.VillageHearth;
import at.koopro.wizardsandbeasts.settlement.SettlementDiscovery;
import at.koopro.wizardsandbeasts.settlement.npc.NpcRole;
import at.koopro.wizardsandbeasts.settlement.npc.NpcRoles;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.diagon.PassageDoorBlock;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.UUID;

/**
 * A post's one job: see that its person is here. It looks once a second while its chunk ticks, and only acts on what
 * {@link PostRules} decides. The truth lives in {@link SettlementData}; this holds the role from the template and how
 * long it has gone without finding anyone.
 *
 * <p>People are spawned here and never stored in a template, so a generated hamlet cannot hold a stale copy, and a site
 * nobody has visited holds no entities at all.
 */
@NullMarked
public class SettlementPostBlockEntity extends BlockEntity {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final TagKey<Structure> SETTLEMENTS = TagKey.create(Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(at.koopro.wizardsandbeasts.WizardsAndBeastsMod.MODID, "settlement"));
    private static final int LOOK_TICKS = 20;
    /** Nobody has a door shut on them from this near. */
    private static final double IN_THE_DOOR = 1.0;
    /** From this near a player may be on the way in: they open a door from a few steps off. */
    private static final double AT_THE_DOOR = 4.0;
    private static final Identifier INNKEEPER = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "keeper");
    /** How close a player must be to see someone jump home, or to have reached the place. */
    private static final double WATCH_RANGE = 32.0;
    private static final double ARRIVAL_RANGE = 16.0;

    private String role = "";
    private @Nullable String site;
    private int looks;

    // ---- the shop, for a role that keeps hours

    /** How long after a knock somebody comes down, and how long they then stay for it. */
    private static final int COMES_DOWN_TICKS = 40;
    private static final int SERVES_TICKS = 1200;
    /** How long a customer at the counter keeps it open past closing, or past {@link #SERVES_TICKS}. */
    private static final int LAST_CUSTOMER_TICKS = 1200;
    private static final int LINGERS_TICKS = 400;
    private static final double AT_THE_COUNTER = 5.0;
    /** The keeper's pace on the way in and home. */
    private static final double PACE = 0.55;
    /** They turn the sign round, and a moment later they are gone. */
    private static final int LOCK_TICKS = 30;

    private ShopRoom room = ShopRoom.NONE;
    /** The doors of a house without hours, looked up once a night; null by day. */
    private @Nullable List<BlockPos> nightDoors;
    /** Whether the inn's hearth has been seen to since this was loaded. */
    private boolean hearthSeen;
    /** Whether the shop floor was last seen open; null before the first look. */
    private @Nullable Boolean shown;
    private boolean staffed;
    private boolean leaving;
    private long shutSince;
    private int locking;
    private int knocks;
    private long knockedAt;
    private long servesUntil;
    private @Nullable UUID knocker;
    /** What the client needs to hang the sign, saved too: a door is as shut after a restart as before. */
    private @Nullable BlockPos front;
    private List<BlockPos> doors = List.of();
    private boolean shut;

    public SettlementPostBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SETTLEMENT_POST.get(), pos, state);
    }

    public String role() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("role", role);
        if (front != null) {
            output.store("front", BlockPos.CODEC, front);
            output.store("doors", BlockPos.CODEC.listOf(), doors);
            output.putBoolean("shut", shut);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        role = input.getStringOr("role", "");
        front = input.read("front", BlockPos.CODEC).orElse(null);
        doors = input.read("doors", BlockPos.CODEC.listOf()).orElse(List.of());
        shut = input.getBooleanOr("shut", false);
        if (level != null) {
            ShopDoors.keep(level, this, doors);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null) {
            ShopDoors.keep(level, this, doors);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null) {
            ShopDoors.drop(level, this);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null) {
            ShopDoors.drop(level, this);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The shop as it was when it last opened or shut. */
    public ShopRoom room() {
        return room;
    }

    /** The lower half of the street door this shop hangs its sign on; null for none, or when a colleague's post does. */
    public @Nullable BlockPos signDoor() {
        return level != null && front != null && ShopDoors.at(level, front) == this ? front : null;
    }

    /** Whether the street door is locked. */
    public boolean shut() {
        return shut;
    }

    /** Whether somebody is at the counter and not about to leave it. */
    public boolean serves() {
        return staffed && !shut && !leaving;
    }

    /** Whether the shop is open only because somebody knocked: for them, and not for the street. */
    public boolean woken() {
        return level != null && level.getGameTime() < servesUntil;
    }

    /** Whoever keeps this post, while they are in the world. */
    public @Nullable Entity person() {
        if (!(level instanceof ServerLevel server) || site == null) {
            return null;
        }
        SettlementData.Post post = SettlementData.get(server).post(new PostRef(site, worldPosition.asLong()));
        return post == null ? null : post.npc().map(server::getEntity).orElse(null);
    }

    void serverTick(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            if (knockedAt != 0) {
                answer(server, pos);
            }
            if (locking > 0 && --locking == 0) {
                Entity person = person();
                if (person != null && leaving) {
                    WizardCasting.crack(server, person.position());
                    sendHome(server, pos, person);
                }
            }
        }
        if (level.getGameTime() % LOOK_TICKS == Math.floorMod(pos.hashCode(), LOOK_TICKS)
                && level instanceof ServerLevel server) {
            look(server, pos);
        }
    }

    /** One look. Public for game tests, which cannot wait out a day. */
    public void look(ServerLevel level, BlockPos pos) {
        if (!ModuleManager.isEnabled(Module.SETTLEMENTS)) {
            return;
        }
        if (!entitiesLoaded(level, pos)) {
            // What is not loaded cannot be judged. Starts the count again: lost means lost in plain view.
            looks = 0;
            return;
        }
        if (!hearthSeen && role.equals(VillageHearth.LANDLADY)) {
            hearthSeen = VillageHearth.look(level, pos);
        }
        lookLoaded(level, pos);
    }

    /** A look with everything around the post known to be loaded. A game test's plot forces only one chunk. */
    public void lookLoaded(ServerLevel level, BlockPos pos) {
        NpcRole definition = NpcRoles.get(role);
        if (definition == null) {
            return;
        }
        PostRef ref = reference(level, pos);
        SettlementData data = SettlementData.get(level);
        SettlementData.Post post = data.post(ref);
        if (post == null) {
            SettlementData.Site place = data.site(ref.site());
            long seed = place == null ? 0 : place.seed();
            // A second post of the same role is the next name on its list: Fred at one counter, George at the other.
            long colleagues = place == null ? 0
                    : place.posts().values().stream().filter(other -> other.role().equals(role)).count();
            post = SettlementData.Post.vacant(role,
                    (int) (Math.floorMod(java.util.Objects.hash(seed, role), 4096) + colleagues));
            data.setPost(ref, post);
        }
        Entity person = post.npc().map(level::getEntity).orElse(null);
        boolean watched = level.getNearestPlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, WATCH_RANGE, false) != null;
        looks = person != null ? 0 : looks + 1;
        double distance = person == null ? 0.0 : person.distanceToSqr(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
        if (definition.hours().isPresent() && keepHours(level, pos, ref, post, definition, definition.hours().get(), person, watched)) {
            arrivals(level, ref, pos);
            return;
        }
        if (definition.hours().isEmpty()) {
            shutForTheNight(level, pos, person);
            if (person != null && role.equals(INNKEEPER.toString())) {
                clearTheHouse(level, pos);
            }
        }
        switch (PostRules.decide(post.status(), person != null, distance, watched, looks,
                post.due(level.getGameTime(), level.getDayTime()))) {
            case SPAWN -> spawn(level, pos, ref, post, definition, pos.above());
            case RETURN -> person.teleportTo(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
            case NOTHING -> { }
        }
        arrivals(level, ref, pos);
    }

    /**
     * A house that never closes, like the inn, still keeps the night out: a door left standing open is pulled to once
     * nobody is in it or about to come through. It is not locked. Whoever sleeps upstairs would otherwise wake to what walked in.
     */
    private void shutForTheNight(ServerLevel level, BlockPos pos, @Nullable Entity person) {
        if (!level.isDarkOutside()) {
            nightDoors = null;
            return;
        }
        if (person == null) {
            return;
        }
        if (nightDoors == null) {
            nightDoors = ShopRoom.read(level, pos).doors();
        }
        for (BlockPos at : nightDoors) {
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof DoorBlock door && !(door instanceof PassageDoorBlock) && state.getValue(DoorBlock.OPEN)
                    && level.getEntitiesOfClass(LivingEntity.class, new AABB(at).inflate(IN_THE_DOOR)).isEmpty()
                    && level.getEntitiesOfClass(Player.class, new AABB(at).inflate(AT_THE_DOOR), EntitySelector.NO_SPECTATORS).isEmpty()) {
                door.setOpen(person, level, state, at, false);
            }
        }
    }

    /**
     * An innkeeper does not suffer monsters under their roof, whatever let them in: they are vanished where they stand.
     * Guests sleep upstairs and wake there with empty hands. Nothing drops, so there is nothing to farm, and a monster
     * somebody keeps or has named is left alone.
     */
    private static void clearTheHouse(ServerLevel level, BlockPos pos) {
        List<Mob> monsters = level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(ShopRoom.REACH), mob -> mob instanceof Enemy
                && mob.getType().getCategory() == MobCategory.MONSTER && !mob.isPersistenceRequired() && !mob.hasCustomName());
        if (monsters.isEmpty()) {
            return;
        }
        Set<BlockPos> house = ShopRoom.cells(level, pos);
        for (Mob monster : monsters) {
            if (house.contains(monster.blockPosition()) || house.contains(monster.blockPosition().above())) { // on a stair
                level.playSound(null, monster.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.NEUTRAL, 0.8f, 1.2f);
                level.sendParticles(ParticleTypes.POOF, monster.getX(), monster.getY() + 1.0, monster.getZ(), 16, 0.3, 0.5, 0.3, 0.02);
                monster.discard();
            }
        }
    }

    private static void arrivals(ServerLevel level, PostRef ref, BlockPos pos) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5) <= ARRIVAL_RANGE * ARRIVAL_RANGE) {
                SettlementDiscovery.arrive(player, ref.site(), pos);
            }
        }
    }

    // ---- opening hours

    /**
     * One look at a shop that keeps hours: opens it, shuts it, and sees its person in and out. What a player could see
     * happens before their eyes, through the street door; anything else is simply so.
     *
     * @return whether that was all; false when the shop is open and its person is to be looked after like any other
     */
    private boolean keepHours(ServerLevel level, BlockPos pos, PostRef ref, SettlementData.Post post, NpcRole definition,
                              ShopHours hours, @Nullable Entity person, boolean watched) {
        long now = level.getGameTime();
        boolean byTheClock = hours.open(level.getDayTime(), ShopHours.spread(role));
        if (!byTheClock && now < servesUntil && person != null && customer(level, person)) {
            servesUntil = Math.max(servesUntil, now + LINGERS_TICKS);
        }
        staffed = person != null;
        if (byTheClock || now < servesUntil) {
            shutSince = 0;
            if (leaving) {
                leaving = false; // called back from the door
                locking = 0;
                if (person instanceof SettlementNpcEntity npc) {
                    toTheirPlace(level, pos, npc, List.of(pos.above()));
                }
            }
            if (person != null) {
                turn(level, pos, true);
                return false;
            }
            if (post.status() != PostRules.Status.VACANT && !post.offDuty()) {
                turn(level, pos, post.status() == PostRules.Status.PRESENT); // struck, and not back before their time
                return false;
            }
            turn(level, pos, true);
            comeIn(level, pos, ref, post, definition, watched, !byTheClock);
            return true;
        }
        if (person == null) {
            if (post.status() == PostRules.Status.PRESENT && looks >= PostRules.LOST_AFTER_LOOKS) {
                SettlementData.get(level).setPost(ref, post.home());
            }
            turn(level, pos, false);
            return true;
        }
        if (!watched || !(person instanceof SettlementNpcEntity npc)) {
            sendHome(level, pos, person);
            return true;
        }
        if (shutSince == 0) {
            shutSince = now;
        }
        if (!leaving && customer(level, npc) && now - shutSince < LAST_CUSTOMER_TICKS) {
            if (shutSince == now && level.getNearestPlayer(npc, AT_THE_COUNTER) instanceof ServerPlayer last) {
                npc.say(last, Component.translatable("npc.wizards_and_beasts.shop.closing"));
            }
            return true;
        }
        if (!leaving) {
            leaving = true;
            BlockState door = room.front() == null ? null : level.getBlockState(room.front());
            List<BlockPos> way = door != null && door.getBlock() instanceof DoorBlock
                    ? List.of(ShopRoom.inside(room.front(), door), ShopRoom.outside(room.front(), door)) : List.of();
            npc.follow(way, PACE, there -> lockUp(level, pos, npc));
        }
        return true;
    }

    private static boolean customer(ServerLevel level, Entity person) {
        return level.getNearestPlayer(person, AT_THE_COUNTER) != null;
    }

    /** Opens the shop's day: in by the street door when somebody is there to see it, else at the counter already. */
    private void comeIn(ServerLevel level, BlockPos pos, PostRef ref, SettlementData.Post post, NpcRole definition,
                        boolean watched, boolean knocked) {
        BlockState door = room.front() == null ? null : level.getBlockState(room.front());
        boolean doored = door != null && door.getBlock() instanceof DoorBlock;
        BlockPos in = doored ? ShopRoom.inside(room.front(), door) : pos.above();
        BlockPos feet = watched && doored && !knocked ? ShopRoom.outside(room.front(), door) : pos.above();
        if (!(spawn(level, pos, ref, post, definition, feet) instanceof SettlementNpcEntity npc)) {
            return;
        }
        staffed = true;
        if (watched) {
            WizardCasting.crack(level, npc.position());
        }
        if (knocked && doored) {
            BlockPos at = room.front();
            npc.follow(List.of(in), PACE, there -> {
                if (level.getBlockState(at) instanceof BlockState state && state.getBlock() instanceof DoorBlock block) {
                    block.setOpen(npc, level, state, at, true);
                }
                if (knocker != null && level.getPlayerByUUID(knocker) instanceof ServerPlayer player) {
                    npc.attend(player, 60);
                    npc.say(player, Component.translatable("npc.wizards_and_beasts.shop.night."
                            + level.getRandom().nextInt(NIGHT_LINES)));
                }
                toTheirPlace(level, pos, npc, List.of(pos.above()));
            });
        } else if (!feet.equals(pos.above())) {
            toTheirPlace(level, pos, npc, List.of(in, pos.above()));
        }
    }

    /** Walks there, and Apparates the rest where the way is barred: Mr Borgin's counter runs from wall to wall. */
    public static void toTheirPlace(ServerLevel level, BlockPos pos, SettlementNpcEntity npc, List<BlockPos> way) {
        npc.follow(way, PACE, there -> {
            if (!there && npc.isAlive()) {
                WizardCasting.crack(level, npc.position());
                npc.snapTo(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                WizardCasting.crack(level, npc.position());
            }
        });
    }

    /** The ways somebody fetched out of bed has of saying so. */
    private static final int NIGHT_LINES = 3;

    /** Before the door: the lights are out, the sign is round, the key turns. */
    private void lockUp(ServerLevel level, BlockPos pos, SettlementNpcEntity npc) {
        if (!leaving) {
            return;
        }
        if (room.front() != null && level.getBlockState(room.front()).getBlock() instanceof DoorBlock) {
            BlockState door = level.getBlockState(room.front());
            ((DoorBlock) door.getBlock()).setOpen(npc, level, door, room.front(), false);
            npc.gaze(room.front().getCenter().add(0.0, 0.5, 0.0));
            level.playSound(null, room.front(), SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 0.6f, 1.6f);
        }
        turn(level, pos, false);
        locking = LOCK_TICKS;
    }

    private void sendHome(ServerLevel level, BlockPos pos, Entity person) {
        SettlementData data = SettlementData.get(level);
        PostRef ref = reference(level, pos);
        SettlementData.Post post = data.post(ref);
        if (post != null) {
            data.setPost(ref, post.home()); // before they go, so that a copy left in a region file is refused
        }
        person.discard();
        staffed = false;
        leaving = false;
        locking = 0;
        turn(level, pos, false);
    }

    /** Lights the shop floor and turns the sign, or puts it out and locks the door. */
    private void turn(ServerLevel level, BlockPos pos, boolean open) {
        if (shown != null && shown == open) {
            return;
        }
        shown = open;
        room = ShopRoom.read(level, pos);
        front = room.front();
        doors = room.doors();
        shut = !open;
        ShopDoors.keep(level, this, doors);
        if (front == null || ShopDoors.at(level, front) == this) { // one of two at the counters has the key
            room.light(level, open);
        }
        setChanged();
        level.sendBlockUpdated(pos, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Somebody is at the locked door. */
    public void knock(ServerPlayer player) {
        NpcRole definition = NpcRoles.get(role);
        if (knockedAt != 0 || definition == null || definition.hours().isEmpty() || level == null) {
            return;
        }
        knockedAt = level.getGameTime();
        knocks = 0;
        knocker = player.getUUID();
        player.displayClientMessage(Component.translatable("npc.wizards_and_beasts.shop.knock",
                ShopHours.clock(definition.hours().get().opens())), true);
    }

    private void answer(ServerLevel level, BlockPos pos) {
        long since = level.getGameTime() - knockedAt;
        if (front != null && knocks < 3 && since >= knocks * 6L) {
            knocks++;
            level.playSound(null, front.above(), SoundEvents.WOOD_HIT, SoundSource.PLAYERS, 1.2f, 0.7f);
        }
        if (since < COMES_DOWN_TICKS) {
            return;
        }
        knockedAt = 0;
        SettlementData.Post post = SettlementData.get(level).post(reference(level, pos));
        if (post != null && post.status() == PostRules.Status.AWAY && !post.offDuty()) {
            if (knocker != null && level.getPlayerByUUID(knocker) instanceof ServerPlayer player) {
                player.displayClientMessage(Component.translatable("npc.wizards_and_beasts.shop.nobody"), true);
            }
            return;
        }
        servesUntil = level.getGameTime() + SERVES_TICKS;
        lookLoaded(level, pos);
    }

    /** Whether every chunk their person could be standing in has its entities in memory. */
    private static boolean entitiesLoaded(ServerLevel level, BlockPos pos) {
        ChunkPos centre = new ChunkPos(pos);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (!level.areEntitiesLoaded(ChunkPos.asLong(centre.x + x, centre.z + z))) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * The post's place in its settlement, found once. A post outside any settlement structure (an operator's own, or a
     * test's) is a site of its own chunk.
     */
    private PostRef reference(ServerLevel level, BlockPos pos) {
        if (site == null) {
            StructureStart start = level.structureManager().getStructureWithPieceAt(pos, SETTLEMENTS);
            // Every shop of Diagon Alley is one place, though its posts stand in many chunks of the pocket.
            ChunkPos chunk = level.dimension() == at.koopro.wizardsandbeasts.diagon.DiagonAlley.LEVEL
                    ? new ChunkPos(at.koopro.wizardsandbeasts.diagon.DiagonAlley.ORIGIN)
                    : start.isValid() ? start.getChunkPos() : new ChunkPos(pos);
            site = SettlementData.siteKey(level, chunk);
            SettlementData.get(level).site(site, level.getSeed() ^ chunk.toLong() * 0x9E3779B97F4A7C15L);
        }
        return new PostRef(site, pos.asLong());
    }

    /** The record is written before the entity joins, so the join check sees the real one and nothing else. */
    private @Nullable Entity spawn(ServerLevel level, BlockPos pos, PostRef ref, SettlementData.Post post, NpcRole definition,
                                   BlockPos feet) {
        EntityType<?> type = definition.entity().isPresent()
                ? BuiltInRegistries.ENTITY_TYPE.getValue(definition.entity().get())
                : ModEntities.SETTLEMENT_NPC.get();
        Entity person = type.create(level, EntitySpawnReason.STRUCTURE);
        if (!(person instanceof Mob mob)) {
            LOGGER.error("[Settlement] Role {} names {}, which is not a mob", role, type);
            return null;
        }
        mob.snapTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, level.getRandom().nextFloat() * 360.0f, 0.0f);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        mob.setPersistenceRequired();
        mob.setHomeTo(pos, definition.hours().isPresent() || level.dimension() == at.koopro.wizardsandbeasts.diagon.DiagonAlley.LEVEL
                ? SettlementNpcEntity.COUNTER_RADIUS : SettlementNpcEntity.HOME_RADIUS);
        if (mob instanceof SettlementNpcEntity npc) {
            npc.setRoleId(role);
        }
        if (!definition.names().isEmpty()) {
            mob.setCustomName(Component.translatable(definition.names().get(post.name() % definition.names().size())));
        }
        mob.setData(ModAttachments.SETTLEMENT_POST.get(), ref);
        UUID id = mob.getUUID();
        SettlementData data = SettlementData.get(level);
        data.setPost(ref, post.present(id));
        if (!level.addFreshEntity(mob)) {
            data.setPost(ref, post);
            return null;
        }
        looks = 0;
        return mob;
    }
}
