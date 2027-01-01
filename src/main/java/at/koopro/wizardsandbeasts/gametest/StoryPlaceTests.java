package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.artefact.portrait.Portraits;
import at.koopro.wizardsandbeasts.artefact.portrait.Sitter;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import at.koopro.wizardsandbeasts.network.story.OldTraceS2CPayload;
import at.koopro.wizardsandbeasts.registry.CanonItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import at.koopro.wizardsandbeasts.world.ShowcasePlacement;
import at.koopro.wizardsandbeasts.world.story.Memorial;
import at.koopro.wizardsandbeasts.world.story.OldTraces;
import at.koopro.wizardsandbeasts.world.story.StoryMarkBlock;
import at.koopro.wizardsandbeasts.world.story.StoryMarkBlockEntity;
import at.koopro.wizardsandbeasts.world.story.StoryMarks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** The places that tell a story, each built from its own template: what is hidden in them can be found, and works. */
@NullMarked
public final class StoryPlaceTests {

    private static final BlockPos CORNER = new BlockPos(0, 2, 0);

    private StoryPlaceTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        for (String place : List.of("full_moon_cottage", "shut_up_house", "hidden_room_farm", "zoologist_camp", "potter_cottage")) {
            tests.addAlone("story_" + place + "_is_whole",
                    "story places: " + place + " stands whichever way it is turned, with its trace, books and loot",
                    helper -> whole(helper, place), 300);
        }
        tests.addAlone("story_ink_on_a_wall_fades",
                "aparecium: shows ink in sight, not behind a wall, and it fades again", StoryPlaceTests::ink, 1400);
        tests.addAlone("story_ink_in_a_diary_stays",
                "aparecium: brings the hidden pages out in the book on the lectern looked at, once", StoryPlaceTests::diary);
        tests.addAlone("story_old_trace_is_sent",
                "appare vestigium: an old trace close by is sent to who stands there, one far off is not", StoryPlaceTests::trace);
        tests.addAlone("story_boggart_comes_out_once",
                "story places: the wardrobe lets a boggart out at the first touch and opens at the next", StoryPlaceTests::boggart);
        tests.addAlone("story_portrait_guards_the_room",
                "story places: the portrait hangs, and her password opens the room behind her", StoryPlaceTests::portrait, 200);
        tests.addAlone("story_memorial_takes_a_name",
                "potter cottage: the sign comes up for a visitor, takes their name once, and sinks when they go",
                StoryPlaceTests::memorial, 200);
    }

    private static StructureTemplate template(GameTestHelper helper, String place) {
        return helper.getLevel().getStructureManager().get(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
                "places/" + place + "/a")).orElseThrow(() -> helper.assertionException("no template for " + place));
    }

    /** Builds {@code place} and returns where its template's corner is. */
    private static BlockPos build(GameTestHelper helper, String place) {
        WizardTestSupport.forceChunks(helper, new BlockPos(-4, 0, -4), new BlockPos(30, 20, 34));
        BlockPos at = helper.absolutePos(CORNER);
        StructureTemplate template = template(helper, place);
        template.placeInWorld(helper.getLevel(), at, at, ShowcasePlacement.settings(), helper.getLevel().getRandom(), 2);
        takeDownAtEnd(helper, template.getBoundingBox(ShowcasePlacement.settings(), at));
        return at;
    }

    /** A house is wider than a plot: left standing, its marks would be found by the test on the next one. */
    private static void takeDownAtEnd(GameTestHelper helper, BoundingBox box) {
        ServerLevel level = helper.getLevel();
        WizardTestSupport.atEnd(helper, () -> {
            level.getEntities((Entity) null, AABB.of(box), entity -> !(entity instanceof ServerPlayer)).forEach(Entity::discard);
            int quietly = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS
                    | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), quietly);
            }
        });
    }

    private static List<StoryMarkBlockEntity> marks(ServerLevel level, AABB box) {
        List<StoryMarkBlockEntity> found = new ArrayList<>();
        BlockPos.betweenClosedStream(box.deflate(0.01)).forEach(pos -> {
            if (level.getBlockEntity(pos) instanceof StoryMarkBlockEntity mark) {
                found.add(mark);
            }
        });
        return found;
    }

    private static StoryMarkBlockEntity mark(GameTestHelper helper, StoryMarkBlockEntity.Kind kind) {
        BlockPos at = helper.absolutePos(CORNER);
        return marks(helper.getLevel(), new AABB(at).expandTowards(26, 18, 28)).stream().filter(one -> one.kind() == kind)
                .findFirst().orElseThrow(() -> helper.assertionException("no mark of kind " + kind));
    }

    private static ServerPlayer visitor(GameTestHelper helper, String name, Vec3 at) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, GameType.SURVIVAL);
        player.teleportTo(at.x, at.y, at.z);
        player.setNoGravity(true);
        WizardTestSupport.atEnd(helper, () -> WizardTestSupport.retire(helper, player));
        return player;
    }

    private static void whole(GameTestHelper helper, String place) {
        ServerLevel level = helper.getLevel();
        StructureTemplate template = template(helper, place);
        WizardTestSupport.forceChunks(helper, new BlockPos(-32, 0, -32), new BlockPos(64, 90, 64));
        int height = 0;
        for (Rotation rotation : Rotation.values()) {
            BlockPos at = helper.absolutePos(CORNER.above(height));
            height += template.getSize().getY() + 2;
            var settings = ShowcasePlacement.settings().setRotation(rotation);
            template.placeInWorld(level, at, at, settings, level.getRandom(), 2);
            var box = template.getBoundingBox(settings, at);
            takeDownAtEnd(helper, box);
            int traces = 0;
            int books = 0;
            int loot = 0;
            for (StoryMarkBlockEntity mark : marks(level, AABB.of(box))) {
                if (mark.kind() == StoryMarkBlockEntity.Kind.TRACE) {
                    traces++;
                    check(helper, OldTraces.get(mark.story()) != null, () -> place + ": no trace " + mark.story());
                    if (rotation == Rotation.CLOCKWISE_90) {
                        check(helper, mark.getBlockState().getValue(StoryMarkBlock.FACING) == Direction.WEST,
                                () -> place + ": the trace did not turn with the house");
                    }
                }
            }
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                var entity = level.getBlockEntity(pos);
                if (entity instanceof LecternBlockEntity lectern) {
                    books++;
                    check(helper, lectern.getBook().has(DataComponents.WRITTEN_BOOK_CONTENT) && lectern.getPage() == 0,
                            () -> place + ": the lectern's book did not load: " + lectern.getBook());
                } else if (entity instanceof RandomizableContainerBlockEntity chest && chest.getLootTable() != null) {
                    loot++;
                    check(helper, level.getServer().reloadableRegistries().getLootTable(chest.getLootTable())
                                    != net.minecraft.world.level.storage.loot.LootTable.EMPTY,
                            () -> place + ": no loot table " + chest.getLootTable());
                }
            }
            int booksFound = books;
            int lootFound = loot;
            int tracesFound = traces;
            check(helper, traces == 1, () -> place + ": wants one old trace, has " + tracesFound);
            check(helper, place.equals("potter_cottage") ? booksFound == 0 && lootFound == 0 : booksFound >= 1 && lootFound == 1,
                    () -> place + ": " + booksFound + " books and " + lootFound + " chests, turned " + rotation);
        }
        helper.succeed();
    }

    private static void ink(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WizardTestSupport.forceChunks(helper, new BlockPos(-8, 0, -8), new BlockPos(8, 8, 8));
        BlockPos seen = helper.absolutePos(new BlockPos(0, 3, 4));
        BlockPos walled = helper.absolutePos(new BlockPos(0, 3, -4));
        for (BlockPos pos : List.of(seen, walled)) {
            level.setBlock(pos, ModBlocks.STORY_MARK.get().defaultBlockState(), 2);
            ((StoryMarkBlockEntity) level.getBlockEntity(pos)).become(StoryMarkBlockEntity.Kind.WRITING, "full_moon_wall", "");
        }
        for (int x = -3; x <= 3; x++) {
            for (int y = 1; y <= 6; y++) {
                helper.setBlock(x, y, -2, Blocks.STONE);
            }
        }
        ServerPlayer reader = visitor(helper, "InkReader", Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 2, 0))));
        check(helper, StoryMarks.aparecium(level, reader, Spells.byId("aparecium")), () -> "nothing was shown");
        check(helper, level.getBlockState(seen).getValue(StoryMarkBlock.SHOWN), () -> "the ink in sight stays hidden");
        check(helper, !level.getBlockState(walled).getValue(StoryMarkBlock.SHOWN), () -> "ink behind a wall was shown");
        helper.runAfterDelay(StoryMarkBlock.READABLE_TICKS + 20, () -> {
            check(helper, !level.getBlockState(seen).getValue(StoryMarkBlock.SHOWN), () -> "the ink never faded");
            helper.succeed();
        });
    }

    private static void diary(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = build(helper, "full_moon_cottage");
        LecternBlockEntity lectern = BlockPos.betweenClosedStream(new AABB(corner).expandTowards(16, 16, 16).deflate(0.01))
                .map(level::getBlockEntity).filter(LecternBlockEntity.class::isInstance).map(LecternBlockEntity.class::cast)
                .findFirst().orElseThrow();
        int plain = lectern.getBook().get(DataComponents.WRITTEN_BOOK_CONTENT).pages().size();
        int hidden = lectern.getBook().get(ModDataComponents.HIDDEN_INK.get()).size();
        check(helper, hidden > 0, () -> "the diary hides nothing");
        Vec3 desk = Vec3.atCenterOf(lectern.getBlockPos());
        Direction front = lectern.getBlockState().getValue(LecternBlock.FACING);
        ServerPlayer reader = visitor(helper, "DiaryReader", desk.relative(front, 1.4).add(0, -0.5, 0));
        reader.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, desk);
        check(helper, StoryMarks.aparecium(level, reader, Spells.byId("aparecium")), () -> "the diary showed nothing");
        ItemStack read = lectern.getBook();
        check(helper, read.get(DataComponents.WRITTEN_BOOK_CONTENT).pages().size() == plain + hidden
                && !read.has(ModDataComponents.HIDDEN_INK.get()), () -> "the hidden pages are not in the book");
        check(helper, !StoryMarks.develop(read.copy()), () -> "the same pages came out twice");
        helper.succeed();
    }

    private static void trace(GameTestHelper helper) {
        build(helper, "zoologist_camp");
        ServerLevel level = helper.getLevel();
        StoryMarkBlockEntity mark = mark(helper, StoryMarkBlockEntity.Kind.TRACE);
        Vec3 at = Vec3.atBottomCenterOf(mark.getBlockPos());
        ServerPlayer caster = visitor(helper, "Newt", at.add(3, 0, 0));
        WizardTestSupport.drainClientboundPayloads(caster);
        check(helper, StoryMarks.showTraces(level, caster), () -> "no trace was found");
        long sent = WizardTestSupport.drainClientboundPayloads(caster).stream().filter(OldTraceS2CPayload.class::isInstance).count();
        check(helper, sent == 1, () -> "the caster was sent " + sent + " traces");
        caster.teleportTo(at.x + StoryMarks.TRACE_RADIUS + 2, at.y, at.z);
        check(helper, !StoryMarks.showTraces(level, caster), () -> "a trace out of reach was shown");
        helper.succeed();
    }

    private static void boggart(GameTestHelper helper) {
        build(helper, "shut_up_house");
        ServerLevel level = helper.getLevel();
        Runnable release = WizardTestSupport.leaseModule(at.koopro.wizardsandbeasts.module.Module.CREATURES);
        WizardTestSupport.atEnd(helper, release);
        StoryMarkBlockEntity mark = mark(helper, StoryMarkBlockEntity.Kind.BOGGART);
        BlockPos wardrobe = mark.getBlockPos().below(2);
        Direction front = mark.getBlockState().getValue(StoryMarkBlock.FACING);
        ServerPlayer player = visitor(helper, "Tilly", Vec3.atBottomCenterOf(wardrobe.relative(front, 2)));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(wardrobe.above()), front, wardrobe.above(), false);
        check(helper, CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, wardrobe.above(), hit).isCanceled(),
                () -> "the wardrobe just opened");
        AABB room = new AABB(wardrobe).inflate(5);
        List<GenericBeastEntity> out = level.getEntitiesOfClass(GenericBeastEntity.class, room);
        check(helper, out.size() == 1, () -> "out of the wardrobe came " + out);
        check(helper, !StoryMarks.boggartKept(level, wardrobe) && !StoryMarks.boggartKept(level, wardrobe.above()),
                () -> "there is another one in it");
        check(helper, !CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, wardrobe, hit).isCanceled(),
                () -> "the wardrobe cannot be opened afterwards");
        out.forEach(Entity::discard);
        helper.succeed();
    }

    private static void portrait(GameTestHelper helper) {
        BlockPos corner = build(helper, "hidden_room_farm");
        ServerLevel level = helper.getLevel();
        ServerPlayer player = visitor(helper, "Runaway", Vec3.atLowerCornerOf(corner).add(11.0, 1, 7.0));
        helper.runAfterDelay(10, () -> {
            List<Painting> hung = level.getEntitiesOfClass(Painting.class, new AABB(corner).expandTowards(23, 8, 17));
            check(helper, hung.size() == 1 && Sitter.of(hung.getFirst()) == Sitter.STERN_WITCH, () -> "on the wall: " + hung);
            check(helper, !Portraits.hear(player, "dittany"), () -> "the wrong word was taken");
            check(helper, Portraits.hear(player, "Gillyweed"), () -> "the right word was not");
            for (int z = 6; z <= 7; z++) {
                for (int y = 1; y <= 2; y++) {
                    BlockPos wall = corner.offset(14, y, z);
                    check(helper, level.getBlockState(wall).is(ModBlocks.PORTRAIT_HOLE), () -> "the wall is still shut at " + wall.subtract(corner));
                }
            }
            helper.succeed();
        });
    }

    private static void memorial(GameTestHelper helper) {
        build(helper, "potter_cottage");
        ServerLevel level = helper.getLevel();
        StoryMarkBlockEntity mark = mark(helper, StoryMarkBlockEntity.Kind.MEMORIAL);
        BlockPos at = mark.getBlockPos();
        Vec3 near = Vec3.atBottomCenterOf(at.south(2));
        ServerPlayer visitor = visitor(helper, "Hermione", near);
        helper.runAfterDelay(30, () -> {
            check(helper, level.getBlockState(at).getValue(StoryMarkBlock.SHOWN), () -> "the sign did not come up");
            ItemStack quill = new ItemStack(CanonItemRegistry.QUILL.get());
            visitor.setItemInHand(InteractionHand.MAIN_HAND, quill);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false);
            for (int i = 0; i < 2; i++) {
                level.getBlockState(at).useItemOn(quill, level, visitor, InteractionHand.MAIN_HAND, hit);
            }
            check(helper, mark.names().equals(List.of("Hermione")), () -> "on the sign: " + mark.names());
            visitor.teleportTo(near.x, near.y, near.z + 14);
        });
        helper.runAfterDelay(70, () -> {
            check(helper, !level.getBlockState(at).getValue(StoryMarkBlock.SHOWN), () -> "the sign stayed up for nobody");
            for (int i = 0; i < Memorial.MOST_NAMES + 2; i++) {
                mark.addName("Visitor " + i);
            }
            check(helper, mark.names().size() == Memorial.MOST_NAMES && !mark.names().contains("Hermione"),
                    () -> "the sign holds " + mark.names().size());
            helper.succeed();
        });
    }
}
