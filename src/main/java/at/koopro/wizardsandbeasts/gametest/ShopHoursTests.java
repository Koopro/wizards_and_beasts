package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.settlement.PostRef;
import at.koopro.wizardsandbeasts.settlement.SettlementData;
import at.koopro.wizardsandbeasts.settlement.hours.ShopDoors;
import at.koopro.wizardsandbeasts.settlement.hours.ShopHours;
import at.koopro.wizardsandbeasts.settlement.hours.ShopRoom;
import at.koopro.wizardsandbeasts.settlement.npc.NpcRole;
import at.koopro.wizardsandbeasts.settlement.npc.NpcRoles;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.post.SettlementPostBlockEntity;
import at.koopro.wizardsandbeasts.settlement.street.StreetPeople;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** The day of a shopping street, in the streets' own templates: who opens when, who leaves how, and who comes to buy. */
@NullMarked
final class ShopHoursTests {

    private static final int LONG = 2400;
    private static final int NOON = 6000;
    private static final int NIGHT = 17000;

    private ShopHoursTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("shop_hours_every_alley_shop_can_be_kept",
                "shop hours: in Diagon Alley every shop with hours has a door, lamps, and a way from the street to its counter and shelves",
                helper -> everyShop(helper, "diagon_alley/alley/a", 14), LONG);
        tests.addAlone("shop_hours_every_hogsmeade_shop_can_be_kept",
                "shop hours: the same in Hogsmeade",
                helper -> everyShop(helper, "hogsmeade/high_street/a", 5), LONG);
        tests.addAlone("shop_hours_a_day_at_honeydukes",
                "shop hours: at closing time the keeper leaves by the door, the lamps go out, a knock fetches them, morning brings them",
                ShopHoursTests::aDay, LONG);
        tests.addAlone("shop_hours_every_keeper_walks_to_their_place",
                "shop hours: from the street door every keeper in Hogsmeade walks to where they stand, and not onto the counter",
                ShopHoursTests::inByTheDoor, LONG);
        tests.addAlone("shop_hours_every_alley_keeper_walks_to_their_place",
                "shop hours: in Diagon Alley too, where Mr Borgin has to Apparate behind a counter without a gap",
                ShopHoursTests::behindEveryCounter, LONG);
        tests.addAlone("shop_hours_people_go_in_and_come_out",
                "shop hours: somebody strolling goes into an open shop, looks at the wares and comes out again",
                ShopHoursTests::customers, LONG * 2);
        tests.addAlone("shop_hours_a_street_changes_through_its_shops",
                "shop hours: with a player watching, somebody whose day is over goes home by way of a shop and another comes out of one",
                ShopHoursTests::changeOfPeople, LONG * 2);
        tests.addAlone("shop_hours_the_inn_shuts_its_door_at_night",
                "shop hours: the inn never closes, but a door left open is pulled to after dark, and stays open by day",
                ShopHoursTests::nightAtTheInn, LONG);
        tests.addAlone("shop_hours_the_innkeeper_suffers_no_monsters",
                "shop hours: a monster under the inn's roof is vanished; one in the street or with a name is not",
                ShopHoursTests::monstersAtTheInn, LONG);
        tests.addAlone("settlement_blasts_spare_the_inn",
                "settlements: no monster spawns in a spared place, a creeper's blast leaves its walls standing, and a player's does not",
                ShopHoursTests::blasts, LONG);
    }

    /** A street's template in the sky, its people unmade and its clock put back when the scenario ends. */
    private static Map<BlockPos, SettlementPostBlockEntity> street(GameTestHelper helper, String name) {
        return street(helper, name, true);
    }

    /** @param kept whether the posts that keep hours are wanted, or those that never close */
    private static Map<BlockPos, SettlementPostBlockEntity> street(GameTestHelper helper, String name, boolean kept) {
        WizardDuelTests.lease(helper, Module.SETTLEMENTS);
        ServerLevel level = helper.getLevel();
        long day = level.getDayTime();
        StructureTemplate template = level.getStructureManager()
                .getOrCreate(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, name));
        BlockPos origin = helper.absolutePos(new BlockPos(0, WizardDuelTests.Y - 60, 0));
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(Rotation.NONE);
        BoundingBox box = template.getBoundingBox(settings, origin);
        WizardTestSupport.forceChunksAt(level, new BlockPos(box.minX(), box.minY(), box.minZ()).offset(-16, 0, -16),
                new BlockPos(box.maxX(), box.maxY(), box.maxZ()).offset(16, 0, 16));
        Map<BlockPos, SettlementPostBlockEntity> posts = new HashMap<>();
        WizardTestSupport.atEnd(helper, () -> {
            level.setDayTime(day);
            posts.keySet().forEach(pos -> SettlementTests.takeDownPost(level, pos));
            BlockPos.betweenClosedStream(box).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16));
            level.getEntities((Entity) null, AABB.of(box).inflate(24.0), entity -> !(entity instanceof ServerPlayer))
                    .forEach(Entity::discard);
        });
        setClock(level, NOON);
        template.placeInWorld(level, origin, origin, settings, level.getRandom(), 2);
        BlockPos.betweenClosedStream(box).forEach(pos -> {
            if (level.getBlockEntity(pos) instanceof SettlementPostBlockEntity post && kept == (hours(post) != null)) {
                SettlementData.get(level).forget(SettlementData.siteKey(level, new ChunkPos(pos)));
                posts.put(pos.immutable(), post);
            }
        });
        return posts;
    }

    /** The clock at {@code hour} of the next day: time never runs backwards. */
    private static void setClock(ServerLevel level, int hour) {
        level.setDayTime((level.getDayTime() / ShopHours.DAY + 1) * ShopHours.DAY + hour);
    }

    private static @Nullable ShopHours hours(SettlementPostBlockEntity post) {
        NpcRole role = NpcRoles.get(post.role());
        return role == null ? null : role.hours().orElse(null);
    }

    private static void everyShop(GameTestHelper helper, String name, int fewest) {
        Map<BlockPos, SettlementPostBlockEntity> posts = street(helper, name);
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(5, () -> posts.forEach((pos, post) -> post.lookLoaded(level, pos)));
        helper.runAfterDelay(60, () -> {
            List<String> wrong = new ArrayList<>();
            posts.forEach((pos, post) -> faults(level, post).forEach(fault -> wrong.add(post.role() + " " + fault)));
            check(helper, posts.size() >= fewest, () -> "only " + posts.size() + " shops with hours in " + name);
            check(helper, wrong.isEmpty(), () -> String.join("; ", wrong));
            helper.succeed();
        });
    }

    private static void nightAtTheInn(GameTestHelper helper) {
        Map<BlockPos, SettlementPostBlockEntity> posts = street(helper, "diagon_alley/leaky_cauldron/a", false);
        ServerLevel level = helper.getLevel();
        check(helper, !posts.isEmpty(), () -> "nobody keeps the inn");
        List<BlockPos> doors = new ArrayList<>();
        ServerPlayer guest = WizardTestSupport.placeMockPlayer(helper, "late_guest");
        helper.runAfterDelay(5, () -> {
            posts.forEach((pos, post) -> {
                post.lookLoaded(level, pos);
                for (BlockPos door : ShopRoom.read(level, pos).doors()) {
                    if (level.getBlockState(door).is(Blocks.DARK_OAK_DOOR) && !doors.contains(door)) {
                        doors.add(door);
                    }
                }
            });
            check(helper, !doors.isEmpty(), () -> "the inn has no front door");
            doors.forEach(door -> open(level, door));
            posts.forEach((pos, post) -> post.lookLoaded(level, pos));
            check(helper, doors.stream().allMatch(door -> isOpen(level, door)), () -> "a door was shut by day");
            // at the door before dark: the post looks by itself once a second
            BlockPos front = doors.getFirst();
            guest.teleportTo(front.getX() + 0.5, front.getY(), front.getZ() + 3.5);
            setClock(level, NIGHT);
        });
        helper.runAfterDelay(20, () -> {
            BlockPos front = doors.getFirst();
            posts.forEach((pos, post) -> post.lookLoaded(level, pos));
            check(helper, isOpen(level, front), () -> "the door was shut in the face of a guest three steps away");
            guest.teleportTo(front.getX() + 0.5, front.getY() + 40.0, front.getZ() + 0.5);
            posts.forEach((pos, post) -> post.lookLoaded(level, pos));
            check(helper, doors.stream().noneMatch(door -> isOpen(level, door)), () -> "a door stands open at night");
            check(helper, posts.values().stream().noneMatch(SettlementPostBlockEntity::shut), () -> "the inn is locked");
            helper.succeed();
        });
    }

    private static void monstersAtTheInn(GameTestHelper helper) {
        Map<BlockPos, SettlementPostBlockEntity> posts = street(helper, "diagon_alley/leaky_cauldron/a", false);
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(5, () -> {
            posts.forEach((pos, post) -> post.lookLoaded(level, pos));
            BlockPos pos = posts.keySet().iterator().next();
            BlockPos front = ShopRoom.read(level, pos).front();
            check(helper, front != null, () -> "the inn has no front door");
            BlockState door = level.getBlockState(front);
            Zombie inside = monster(level, ShopRoom.inside(front, door));
            Zombie named = monster(level, ShopRoom.inside(front, door));
            named.setCustomName(Component.literal("Ghoul in the attic"));
            Zombie outside = monster(level, ShopRoom.outside(front, door).relative(door.getValue(DoorBlock.FACING).getOpposite()));
            posts.forEach((at, post) -> post.lookLoaded(level, at));
            check(helper, inside.isRemoved(), () -> "the innkeeper let a monster stay");
            check(helper, !named.isRemoved(), () -> "somebody's own monster was vanished");
            check(helper, !outside.isRemoved(), () -> "a monster in the street was vanished");
            helper.succeed();
        });
    }

    private static Zombie monster(ServerLevel level, BlockPos at) {
        Zombie zombie = new Zombie(level);
        zombie.setNoAi(true);
        zombie.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        level.addFreshEntity(zombie);
        return zombie;
    }

    /** One wall, half of it inside a place the tag spares. */
    private static void blasts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // the whole wall in one chunk, or the references would have to be in two
        BlockPos middle = new ChunkPos(helper.absolutePos(new BlockPos(8, 0, 8)))
                .getMiddleBlockPosition(helper.absolutePos(new BlockPos(0, WizardDuelTests.Y, 0)).getY());
        ChunkAccess chunk = level.getChunk(middle);
        Structure inn = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(
                ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "leaky_cauldron"))).value();
        BoundingBox wall = BoundingBox.fromCorners(middle.offset(-2, 0, 2), middle.offset(2, 1, 2));
        BoundingBox spared = BoundingBox.fromCorners(middle.offset(-2, 0, 2), middle.offset(0, 1, 2));
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "blaster");
        WizardTestSupport.atEnd(helper, () -> {
            chunk.setAllStarts(Map.of());
            chunk.setAllReferences(Map.of());
            BlockPos.betweenClosedStream(wall).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16));
        });
        StructurePiece piece = new StructurePiece(StructurePieceType.JIGSAW, 0, spared) {
            @Override
            protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {}

            @Override
            public void postProcess(WorldGenLevel world, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                    BoundingBox box, ChunkPos at, BlockPos pivot) {}
        };
        chunk.setStartForStructure(inn, new StructureStart(inn, chunk.getPos(), 0, new PiecesContainer(List.of(piece))));
        chunk.addReferenceForStructure(inn, chunk.getPos().toLong());
        BlockPos.betweenClosedStream(wall).forEach(pos -> level.setBlock(pos, Blocks.GLASS.defaultBlockState(), 2));

        ChunkGenerator generator = level.getChunkSource().getGenerator();
        check(helper, generator.getMobsAt(level.getBiome(middle), level.structureManager(), MobCategory.MONSTER, middle.offset(-1, 1, 2)).isEmpty(),
                () -> "monsters spawn under the inn's roof");

        Creeper creeper = new Creeper(EntityType.CREEPER, level);
        creeper.snapTo(middle.getX() + 0.5, middle.getY(), middle.getZ() + 0.5, 0.0f, 0.0f);
        level.explode(creeper, creeper.getX(), creeper.getY() + 0.5, creeper.getZ(), 3.0f, Level.ExplosionInteraction.MOB);
        check(helper, BlockPos.betweenClosedStream(spared).allMatch(pos -> level.getBlockState(pos).is(Blocks.GLASS)),
                () -> "a creeper broke the wall of the inn");
        check(helper, level.getBlockState(middle.offset(1, 0, 2)).isAir(), () -> "the blast broke nothing at all");

        level.explode(player, creeper.getX(), creeper.getY() + 0.5, creeper.getZ(), 3.0f, Level.ExplosionInteraction.TNT);
        check(helper, level.getBlockState(middle.offset(0, 0, 2)).isAir(), () -> "a player's blast spared the inn");
        helper.succeed();
    }

    private static void open(ServerLevel level, BlockPos door) {
        BlockState state = level.getBlockState(door);
        ((DoorBlock) state.getBlock()).setOpen(null, level, state, door, true);
    }

    private static boolean isOpen(ServerLevel level, BlockPos door) {
        return level.getBlockState(door).getValue(DoorBlock.OPEN);
    }

    private static List<String> faults(ServerLevel level, SettlementPostBlockEntity post) {
        List<String> faults = new ArrayList<>();
        ShopRoom room = post.room();
        if (!post.serves()) {
            faults.add("is not served at noon");
        }
        if (room.front() == null || !(level.getBlockState(room.front()).getBlock() instanceof DoorBlock)) {
            faults.add("has no street door");
            return faults;
        }
        if (room.lamps().isEmpty()) {
            faults.add("has no lamp");
        }
        if (room.spots().isEmpty()) {
            faults.add("has nothing to look at");
        }
        if (!(post.person() instanceof SettlementNpcEntity keeper)) {
            faults.add("has nobody");
            return faults;
        }
        BlockState door = level.getBlockState(room.front());
        keeper.snapTo(Vec3.atBottomCenterOf(ShopRoom.outside(room.front(), door)));
        keeper.setOnGround(true);
        keeper.getNavigation().setRequiredPathLength(SettlementNpcEntity.PATH_LENGTH); // as on any errand
        if (!reaches(keeper, post.getBlockPos().above())) {
            faults.add("cannot get from the street " + ShopRoom.outside(room.front(), door).toShortString() + " to the counter "
                    + post.getBlockPos().above().toShortString() + ", only " + end(keeper, post.getBlockPos().above()));
        }
        long near = room.spots().stream().filter(spot -> reaches(keeper, spot.feet())).count();
        if (near * 2 < room.spots().size()) {
            faults.add("has " + room.spots().size() + " places to look from, " + near + " of them in reach");
        }
        return faults;
    }

    private static String end(SettlementNpcEntity who, BlockPos to) {
        Path path = who.getNavigation().createPath(to, 0);
        return path == null || path.getEndNode() == null ? "nowhere" : "to " + path.getEndNode().asBlockPos().toShortString()
                + " in " + path.getNodeCount();
    }

    private static boolean reaches(SettlementNpcEntity who, BlockPos to) {
        Path path = who.getNavigation().createPath(to, 0);
        return path != null && path.canReach();
    }

    private static void aDay(GameTestHelper helper) {
        Map<BlockPos, SettlementPostBlockEntity> posts = street(helper, "hogsmeade/high_street/a");
        ServerLevel level = helper.getLevel();
        SettlementPostBlockEntity shop = honeydukes(helper, posts);
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "LateCustomer", UUID.randomUUID(), GameType.CREATIVE);
        WizardTestSupport.atEnd(helper, () -> WizardTestSupport.retire(helper, player));
        shop.lookLoaded(level, shop.getBlockPos());
        BlockPos[] door = new BlockPos[1];
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    door[0] = shop.room().front();
                    check(helper, door[0] != null && shop.serves(), () -> "setup: Honeydukes is not open at noon");
                    BlockState state = level.getBlockState(door[0]);
                    BlockPos street = door[0].relative(state.getValue(DoorBlock.FACING).getOpposite(), 4);
                    player.teleportTo(street.getX() + 0.5, street.getY(), street.getZ() + 0.5);
                    check(helper, lit(level, shop) > 0, () -> "no lamp burns in the open shop");
                })
                .thenExecuteAfter(10, () -> setClock(level, NIGHT))
                .thenExecuteAfter(25, () -> check(helper, shop.person() != null, () -> "the keeper vanished before a watching player"))
                .thenWaitUntil(() -> {
                    helper.assertTrue(shop.person() == null, "the keeper has not gone home");
                    helper.assertTrue(shop.shut(), "the shop is not shut");
                })
                .thenExecute(() -> {
                    check(helper, lit(level, shop) == 0, () -> lit(level, shop) + " lamps still burn in the shut shop");
                    check(helper, !level.getBlockState(door[0]).getValue(DoorBlock.OPEN), () -> "the door was left open");
                    // Someone still inside walks up against the shut door, which puts them just past the middle of its block.
                    Vec3 street = player.position();
                    Direction out = level.getBlockState(door[0]).getValue(DoorBlock.FACING).getOpposite();
                    Vec3 within = Vec3.atBottomCenterOf(door[0]).relative(out, 0.0125);
                    player.teleportTo(within.x, within.y, within.z);
                    use(player, level, door[0]);
                    check(helper, level.getBlockState(door[0]).getValue(DoorBlock.OPEN), () -> "a customer is locked in the shut shop");
                    use(player, level, door[0]);
                    player.teleportTo(street.x, street.y, street.z);
                    use(player, level, door[0]);
                    check(helper, !level.getBlockState(door[0]).getValue(DoorBlock.OPEN), () -> "a locked door opened to the first knock");
                    use(player, level, door[0]);
                    use(player, level, door[0]);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(shop.serves(), "nobody came down to the knocking");
                    helper.assertTrue(level.getBlockState(door[0]).getValue(DoorBlock.OPEN), "the door was not opened");
                })
                .thenExecute(() -> {
                    check(helper, !ShopDoors.open(level, door[0], 8.0).contains(shop), () -> "the whole street is let in for one knock");
                    SettlementData.Post record = SettlementData.get(level).post(
                            new PostRef(SettlementData.siteKey(level, new ChunkPos(shop.getBlockPos())), shop.getBlockPos().asLong()));
                    check(helper, record != null && !record.offDuty(), () -> "on duty by night, and the record says " + record);
                    setClock(level, NOON);
                })
                .thenWaitUntil(() -> helper.assertTrue(shop.person() != null
                        && shop.person().distanceToSqr(Vec3.atBottomCenterOf(shop.getBlockPos().above())) < 12.0, "not back at the counter, but at "
                        + (shop.person() == null ? null : shop.person().position().subtract(Vec3.atBottomCenterOf(shop.getBlockPos().above())))))
                .thenExecute(() -> check(helper, lit(level, shop) > 0, () -> "the lamps were not lit again"))
                .thenSucceed();
    }

    private static void inByTheDoor(GameTestHelper helper) {
        Map<BlockPos, SettlementPostBlockEntity> posts = street(helper, "hogsmeade/high_street/a");
        ServerLevel level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        int[] walking = {0, 0};
        helper.runAfterDelay(5, () -> posts.forEach((pos, post) -> post.lookLoaded(level, pos)));
        helper.startSequence()
                .thenExecuteAfter(60, () -> posts.forEach((pos, post) -> {
                    BlockPos front = post.room().front();
                    if (!(post.person() instanceof SettlementNpcEntity keeper) || front == null || !(level.getBlockState(front).getBlock() instanceof DoorBlock)) {
                        return;
                    }
                    BlockPos in = ShopRoom.inside(front, level.getBlockState(front));
                    keeper.snapTo(in.getX() + 0.5, in.getY(), in.getZ() + 0.5);
                    walking[0]++;
                    keeper.follow(List.of(pos.above()), 0.55, there -> {
                        walking[1]++;
                        if (!there) {
                            wrong.add(post.role() + " stuck at " + keeper.position().subtract(Vec3.atBottomCenterOf(pos.above())));
                        }
                    });
                }))
                .thenWaitUntil(() -> helper.assertTrue(walking[1] >= walking[0], walking[1] + " of " + walking[0] + " have arrived"))
                .thenExecute(() -> {
                    check(helper, walking[0] >= 4, () -> "only " + walking[0] + " keepers walked");
                    check(helper, wrong.isEmpty(), () -> String.join("; ", wrong));
                })
                .thenSucceed();
    }

    private static void behindEveryCounter(GameTestHelper helper) {
        Map<BlockPos, SettlementPostBlockEntity> posts = street(helper, "diagon_alley/alley/a");
        ServerLevel level = helper.getLevel();
        Map<BlockPos, SettlementNpcEntity> walking = new HashMap<>();
        helper.runAfterDelay(5, () -> posts.forEach((pos, post) -> post.lookLoaded(level, pos)));
        helper.startSequence()
                .thenExecuteAfter(60, () -> posts.forEach((pos, post) -> {
                    BlockPos front = post.room().front();
                    if (post.person() instanceof SettlementNpcEntity keeper && front != null
                            && level.getBlockState(front).getBlock() instanceof DoorBlock) {
                        BlockPos in = ShopRoom.inside(front, level.getBlockState(front));
                        keeper.snapTo(in.getX() + 0.5, in.getY(), in.getZ() + 0.5);
                        walking.put(pos, keeper);
                        SettlementPostBlockEntity.toTheirPlace(level, pos, keeper, List.of(pos.above()));
                    }
                }))
                .thenExecute(() -> check(helper, walking.size() >= 10, () -> "only " + walking.size() + " keepers walked"))
                .thenWaitUntil(() -> {
                    walking.entrySet().removeIf(entry -> entry.getValue().position().closerThan(
                            Vec3.atBottomCenterOf(entry.getKey().above()), 0.9));
                    helper.assertTrue(walking.isEmpty(), walking.size() + " keepers never got behind their counter");
                })
                .thenSucceed();
    }

    private static SettlementPostBlockEntity honeydukes(GameTestHelper helper, Map<BlockPos, SettlementPostBlockEntity> posts) {
        SettlementPostBlockEntity shop = posts.values().stream().filter(post -> post.role().endsWith(":honeydukes")).findFirst().orElse(null);
        check(helper, shop != null, () -> "setup: the high street has no Honeydukes");
        return shop;
    }

    private static int lit(ServerLevel level, SettlementPostBlockEntity shop) {
        return (int) shop.room().lamps().stream().filter(pos -> level.getBlockState(pos).getLightEmission(level, pos) > 0).count();
    }

    /** A right click as the server takes it from a client, so that the event every player's click goes through is fired. */
    private static void use(ServerPlayer player, ServerLevel level, BlockPos door) {
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(door), level.getBlockState(door).getValue(DoorBlock.FACING).getOpposite(), door, false));
    }

    private static void customers(GameTestHelper helper) {
        Map<BlockPos, SettlementPostBlockEntity> posts = street(helper, "hogsmeade/high_street/a");
        ServerLevel level = helper.getLevel();
        posts.forEach((pos, post) -> post.lookLoaded(level, pos));
        List<SettlementNpcEntity> people = new ArrayList<>();
        helper.runAfterDelay(5, () -> {
            SettlementPostBlockEntity shop = honeydukes(helper, posts);
            BlockPos door = shop.room().front();
            check(helper, door != null, () -> "setup: no door");
            BlockPos street = door.relative(level.getBlockState(door).getValue(DoorBlock.FACING).getOpposite(), 3);
            for (int i = 0; i < 3; i++) {
                SettlementNpcEntity one = SettlementNpcEntity.visitor(level, WizardsAndBeastsMod.MODID + ":street_shopping_witch", street, 0.0f,
                        BoundingBox.fromCorners(street.offset(-3, 0, -1), street.offset(3, 0, 1)));
                check(helper, one != null && level.addFreshEntity(one), () -> "setup: nobody to stroll");
                people.add(one);
            }
        });
        java.util.Set<UUID> inside = new java.util.HashSet<>();
        java.util.Set<String> seen = new java.util.TreeSet<>();
        helper.runAfterDelay(LONG * 2 - 10, () -> helper.fail("nobody went in and came out again; inside " + inside.size() + " of "
                + people.stream().map(one -> one.blockPosition().toShortString() + (one.isRemoved() ? " gone " : " ") + one.outing()).toList()
                + ", seen " + seen));
        helper.onEachTick(() -> {
            for (SettlementNpcEntity one : people) {
                if (one.outing() == null) {
                    continue;
                }
                SettlementPostBlockEntity in = one.outing().shop();
                if (in != null) {
                    seen.add(in.role());
                }
                if (in != null && in.room().spots().stream().anyMatch(spot -> spot.feet().equals(one.blockPosition()))) {
                    inside.add(one.getUUID());
                } else if (in == null && inside.contains(one.getUUID()) && !one.isRemoved() && level.canSeeSky(one.blockPosition().above())) {
                    helper.succeed();
                }
            }
        });
    }

    private static void changeOfPeople(GameTestHelper helper) {
        Map<BlockPos, SettlementPostBlockEntity> posts = street(helper, "hogsmeade/high_street/a");
        ServerLevel level = helper.getLevel();
        posts.forEach((pos, post) -> post.lookLoaded(level, pos));
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "Watcher", UUID.randomUUID(), GameType.CREATIVE);
        WizardTestSupport.atEnd(helper, () -> WizardTestSupport.retire(helper, player));
        StreetPeople people = new StreetPeople(level, null, 1).withShops();
        WizardTestSupport.atEnd(helper, people::close);
        BlockPos[] spot = new BlockPos[1];
        SettlementNpcEntity[] first = new SettlementNpcEntity[1];
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    BlockPos door = honeydukes(helper, posts).room().front();
                    BlockPos street = door.relative(level.getBlockState(door).getValue(DoorBlock.FACING).getOpposite(), 3);
                    player.teleportTo(street.getX() + 0.5, street.getY(), street.getZ() + 0.5);
                    spot[0] = street.east(2);
                })
                .thenWaitUntil(() -> {
                    people.settle(java.util.Arrays.asList(wanted("street_shopping_witch", spot[0])));
                    helper.assertTrue(!people.people().isEmpty(), "setup: nobody came");
                })
                .thenExecute(() -> first[0] = people.people().getFirst())
                .thenWaitUntil(() -> {
                    people.settle(java.util.Arrays.asList(wanted("street_busker", spot[0])));
                    if (first[0].isRemoved()) {
                        check(helper, !level.canSeeSky(first[0].blockPosition().above()), () -> "gone from the open street, before a player");
                    }
                    helper.assertTrue(first[0].isRemoved(), "the first is still about");
                })
                .thenWaitUntil(() -> {
                    people.settle(java.util.Arrays.asList(wanted("street_busker", spot[0])));
                    helper.assertTrue(!people.people().isEmpty(), "nobody came after the first");
                })
                .thenExecute(() -> check(helper, !level.canSeeSky(people.people().getFirst().blockPosition().above()),
                        () -> "stepped out of thin air"))
                .thenWaitUntil(() -> {
                    SettlementNpcEntity one = people.people().getFirst();
                    helper.assertTrue(one.outing() == null && one.distanceToSqr(Vec3.atBottomCenterOf(spot[0])) < 1.5,
                            "never reached " + spot[0].toShortString() + " but is at " + one.position() + ", " + one.outing());
                })
                .thenSucceed();
    }

    private static StreetPeople.Wanted wanted(String role, BlockPos feet) {
        return new StreetPeople.Wanted(role, feet, 0.0f, null);
    }
}
