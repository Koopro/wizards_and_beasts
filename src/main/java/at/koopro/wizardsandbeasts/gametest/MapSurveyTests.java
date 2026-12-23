package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.map.MapAtlas;
import at.koopro.wizardsandbeasts.map.MapRoomSurveyor;
import at.koopro.wizardsandbeasts.map.MapSurfaceSurveyor;
import at.koopro.wizardsandbeasts.map.chart.MapGlyph;
import at.koopro.wizardsandbeasts.map.chart.MapSheet;
import at.koopro.wizardsandbeasts.map.chart.MapSheetBook;
import at.koopro.wizardsandbeasts.map.chart.MapStorey;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.UUID;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;
import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.retire;

/** What the Marauder's Map draws when it is carried somewhere: real blocks, a real holder, the real surveyors. */
@NullMarked
final class MapSurveyTests {

    private MapSurveyTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("map_draws_the_room_the_holder_is_in",
                "map: a room is drawn with walls, counter and door, named by the sign outside, and ends at the door",
                MapSurveyTests::room);
        tests.addAlone("map_draws_water_and_roofs_from_above",
                "map: from above a pond is water and a house is a roof, and nothing under the roof is given away",
                MapSurveyTests::surface);
        tests.addAlone("map_tells_the_hill_from_the_cave",
                "map: a sheep on a hill is above ground, one in a cave under it is below, one on a roof is upstairs",
                MapSurveyTests::storeys);
    }

    private static byte plan(GameTestHelper helper, MapAtlas atlas, Identifier dimension, MapStorey storey, BlockPos at) {
        BlockPos pos = helper.absolutePos(at);
        return atlas.sheets(dimension).open(MapSheetBook.key(pos.getX() >> 4, pos.getZ() >> 4))
                .plan(storey, pos.getX(), pos.getZ());
    }

    private static void room(GameTestHelper helper) {
        WizardTestSupport.forceChunks(helper, new BlockPos(-4, 0, -4), new BlockPos(12, 8, 12));
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 4; z++) {
                boolean wall = x == 0 || x == 6 || z == 0 || z == 4;
                helper.setBlock(new BlockPos(x, 0, z), Blocks.OAK_PLANKS);
                helper.setBlock(new BlockPos(x, 4, z), Blocks.OAK_PLANKS);
                for (int y = 1; y <= 3; y++) {
                    helper.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE_BRICKS : Blocks.AIR);
                }
            }
            helper.setBlock(new BlockPos(x, 0, 5), Blocks.OAK_PLANKS);
            helper.setBlock(new BlockPos(x, 0, 6), Blocks.OAK_PLANKS);
        }
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.BARREL);
        helper.setBlock(new BlockPos(3, 1, 4), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        helper.setBlock(new BlockPos(3, 2, 4), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockPos signAt = new BlockPos(3, 3, 5);
        helper.setBlock(signAt, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        check(helper, level.getBlockEntity(helper.absolutePos(signAt)) instanceof SignBlockEntity,
                () -> "no sign over the door");
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(helper.absolutePos(signAt));
        sign.setText(sign.getFrontText().setMessage(0, Component.literal("Ollivanders")), true);

        ServerPlayer holder = WizardTestSupport.placeMockPlayer(helper, "MapHolder");
        BlockPos inside = helper.absolutePos(new BlockPos(3, 1, 2));
        holder.teleportTo(inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5);
        holder.setOnGround(true);
        MapAtlas atlas = new MapAtlas();
        Identifier dimension = level.dimension().identifier();
        try {
            boolean drew = MapRoomSurveyor.survey(holder, level, atlas, UUID.randomUUID(), dimension);
            check(helper, drew, () -> "nothing was drawn");
            MapStorey storey = MapStorey.of(inside.getY(), MapRoomSurveyor.groundY(holder, level));
            expect(helper, atlas, dimension, storey, new BlockPos(3, 1, 2), MapGlyph.FLOOR);
            expect(helper, atlas, dimension, storey, new BlockPos(5, 1, 3), MapGlyph.FLOOR);
            expect(helper, atlas, dimension, storey, new BlockPos(1, 1, 1), MapGlyph.FURNITURE);
            expect(helper, atlas, dimension, storey, new BlockPos(3, 1, 4), MapGlyph.DOOR);
            expect(helper, atlas, dimension, storey, new BlockPos(0, 1, 2), MapGlyph.WALL);
            expect(helper, atlas, dimension, storey, new BlockPos(6, 1, 4), MapGlyph.WALL);
            expect(helper, atlas, dimension, storey, new BlockPos(3, 1, 6), MapGlyph.UNKNOWN);
            List<String> names = atlas.sheets(dimension).all().values().stream().map(MapSheet::unpack)
                    .flatMap(sheet -> sheet.labels().stream()).map(MapSheet.Label::text).toList();
            check(helper, names.equals(List.of("Ollivanders")), () -> "the room is named " + names);
        } finally {
            retire(helper, holder);
        }
        helper.succeed();
    }

    private static void expect(GameTestHelper helper, MapAtlas atlas, Identifier dimension, MapStorey storey,
                               BlockPos at, byte glyph) {
        byte drawn = plan(helper, atlas, dimension, storey, at);
        check(helper, drawn == glyph, () -> "at " + at.toShortString() + " the map shows " + drawn + ", not " + glyph);
    }

    private static void surface(GameTestHelper helper) {
        WizardTestSupport.forceChunks(helper, new BlockPos(-4, 0, -4), new BlockPos(20, 20, 20));
        ServerLevel level = helper.getLevel();
        // Built in one whole chunk. An earlier scenario may have left a building here, and its roof is what a look
        // from above would find, so the chunk is cleared to the sky first.
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        BlockPos corner = new BlockPos(origin.getX() & ~15, origin.getY() + 6, origin.getZ() & ~15);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                BlockPos column = corner.offset(x, 0, z);
                for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, column.getX(), column.getZ()); y >= corner.getY(); y--) {
                    level.setBlock(column.atY(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                boolean pond = x >= 1 && x <= 5 && z >= 1 && z <= 5;
                boolean house = x >= 8 && x <= 13 && z >= 8 && z <= 13;
                level.setBlockAndUpdate(corner.offset(x, 0, z), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(corner.offset(x, 1, z),
                        (pond ? Blocks.WATER : Blocks.GRASS_BLOCK).defaultBlockState());
                if (house) {
                    level.setBlockAndUpdate(corner.offset(x, 6, z), Blocks.OAK_PLANKS.defaultBlockState());
                    if (x == 8 || x == 13 || z == 8 || z == 13) {
                        for (int y = 2; y < 6; y++) {
                            level.setBlockAndUpdate(corner.offset(x, y, z), Blocks.OAK_PLANKS.defaultBlockState());
                        }
                    }
                }
            }
        }
        ServerPlayer holder = WizardTestSupport.placeMockPlayer(helper, "MapWalker");
        holder.teleportTo(corner.getX() + 7.5, corner.getY() + 2, corner.getZ() + 6.5);
        holder.setOnGround(true);
        MapAtlas atlas = new MapAtlas();
        Identifier dimension = level.dimension().identifier();
        try {
            // One offset, the holder's own chunk.
            MapSurfaceSurveyor.survey(holder, level, atlas, UUID.randomUUID(), dimension, new int[]{0});
            MapSheet sheet = atlas.sheets(dimension).open(MapSheetBook.key(corner.getX() >> 4, corner.getZ() >> 4));
            check(helper, sheet.hasSurface(), () -> "the holder's own chunk was not drawn");
            check(helper, sheet.surface(3, 3) == MapGlyph.WATER, () -> "the pond is " + sheet.surface(3, 3));
            check(helper, sheet.surface(10, 10) == MapGlyph.BUILDING, () -> "the roof is " + sheet.surface(10, 10));
            check(helper, sheet.surface(1, 12) == MapGlyph.GROUND, () -> "the grass is " + sheet.surface(1, 12));
            check(helper, !sheet.hasPlan(MapStorey.GROUND) && !sheet.hasPlan(MapStorey.UPPER)
                    && !sheet.hasPlan(MapStorey.BELOW), () -> "a room was drawn that nobody has been in");
        } finally {
            retire(helper, holder);
        }
        helper.succeed();
    }

    private static void storeys(GameTestHelper helper) {
        WizardTestSupport.forceChunks(helper, new BlockPos(-20, 0, -20), new BlockPos(32, 24, 32));
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        // High over everything the other tests build, with ground all round as far as the reference height is taken:
        // twelve blocks from each sheep, and the ones at the house stand five from the middle.
        BlockPos hill = new BlockPos(origin.getX(), level.getMaxY() - 24, origin.getZ());
        for (BlockPos at : BlockPos.betweenClosed(hill.offset(-18, 0, -18), hill.offset(18, 0, 18))) {
            level.setBlock(at, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (BlockPos at : BlockPos.betweenClosed(hill.offset(4, 8, 4), hill.offset(6, 8, 6))) {
            level.setBlock(at, Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        try {
            check(helper, storeyAt(helper, hill.above()) == MapStorey.GROUND, () -> "the hill is not above ground");
            check(helper, storeyAt(helper, hill.below(12)) == MapStorey.BELOW, () -> "the cave is not below");
            check(helper, storeyAt(helper, hill.offset(5, 9, 5)) == MapStorey.UPPER, () -> "the roof is not upstairs");
            check(helper, storeyAt(helper, hill.offset(5, 1, 5)) == MapStorey.GROUND,
                    () -> "the room under the roof is not on the ground floor");
            check(helper, storeyAt(helper, hill.offset(-5, 12, -5)) == MapStorey.GROUND,
                    () -> "whoever flies over the hill is not above ground");
        } finally {
            for (BlockPos at : BlockPos.betweenClosed(hill.offset(-18, 0, -18), hill.offset(18, 8, 18))) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        helper.succeed();
    }

    private static MapStorey storeyAt(GameTestHelper helper, BlockPos at) {
        Sheep sheep = new Sheep(EntityType.SHEEP, helper.getLevel());
        sheep.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        return MapRoomSurveyor.storeyOf(helper.getLevel(), sheep);
    }
}
