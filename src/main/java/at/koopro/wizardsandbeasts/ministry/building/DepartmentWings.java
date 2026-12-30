package at.koopro.wizardsandbeasts.ministry.building;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.ministry.building.blueprint.MinistryBlueprint;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.JigsawBlockInfo;

/**
 * Bounded, rigid jigsaw assembly. The first joint is a surveyed corridor socket. After
 * that, the outgoing pool, target and actual NBT port determine each child. Vanilla
 * free expansion could rotate a wing across a lift or through the floor above it.
 */
public final class DepartmentWings {
    private static final List<String> FLOORS = List.of("admin", "law", "accidents", "creatures",
            "cooperation", "transport", "games");
    private static final java.util.Map<ServerLevel, List<BoundingBox>> INSTALLED = new java.util.WeakHashMap<>();

    /** A painted wall map: the block its middle hangs in, counted in the room's own template, where it faces north. */
    private record WallMap(BlockPos at, String variant) {}

    private static final java.util.Map<String, List<WallMap>> MAPS = java.util.Map.of(
            "habitat_maps", List.of(new WallMap(new BlockPos(10, 3, 12), "ministry_map_habitats")),
            "border_maps", List.of(new WallMap(new BlockPos(8, 3, 9), "ministry_map_europe"),
                    new WallMap(new BlockPos(12, 3, 13), "ministry_map_isles"),
                    new WallMap(new BlockPos(11, 3, 18), "ministry_map_portkeys")),
            "portkey_routes", List.of(new WallMap(new BlockPos(7, 3, 18), "ministry_map_portkeys")));

    private DepartmentWings() {}

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "ministry/" + path);
    }

    // One high hall and one short floor can change type. Never vary the high/low reservations.
    public static boolean gallery(long seed, int level) {
        long selection = seed ^ (seed >>> 32);
        if (level % 2 == 1) return level == 3 + 2 * Math.floorMod(selection, 4);
        return level != 4 + 2 * Math.floorMod(selection >> 2, 3);
    }

    // Retain the old safety boundary in already-built test pockets. Never expand them in place.
    static boolean legacySocket(BlockPos pos) {
        if (pos.getZ() < 27 || pos.getZ() > 39) return false;
        int x = pos.getX();
        if (Math.abs(x - 25) >= 8 && Math.abs(x - 49) >= 8 && Math.abs(x - 73) >= 8) return false;
        for (int level = 1; level <= FLOORS.size(); level++) {
            int dy = pos.getY() - MinistryBlueprint.floor(level);
            if (dy >= 0 && dy <= 5) return true;
        }
        return false;
    }

    /** The first layout with these wings. Later ones kept their plan, so worlds saved since then have the same rooms. */
    public static final int FIRST_WINGS = 3;

    /** Whether somebody stands in a wing of the building as this world has it, which need not be the current layout. */
    public static boolean contains(ServerLevel pocket, BlockPos feet) {
        int layout = MinistryBuildingData.get(pocket.getServer()).built();
        if (layout == 2) return legacySocket(feet);
        if (layout < FIRST_WINGS) return false;
        List<BoundingBox> boxes = INSTALLED.computeIfAbsent(pocket, world ->
                plan(world, world.getSeed()).stream().map(Piece::bounds).toList());
        for (BoundingBox box : boxes) if (box.isInside(feet)) return true;
        return false;
    }

    public record Piece(SinglePoolElement template, BlockPos origin, BoundingBox bounds, int level,
                        Rotation rotation, BlockPos door, Direction inward, boolean room) {
        public String name() {
            String path = template.getTemplateLocation().getPath();
            return path.substring(path.lastIndexOf('/') + 1);
        }

        public BlockPos plaque() {
            return door.relative(inward.getClockWise(), 2).relative(inward.getOpposite()).above();
        }

        private void install(ServerLevel pocket) {
            if (!template.place(pocket.getStructureManager(), pocket, pocket.structureManager(),
                    pocket.getChunkSource().getGenerator(), origin, origin, rotation, bounds,
                    RandomSource.create(pocket.getSeed() ^ origin.asLong()), LiquidSettings.IGNORE_WATERLOGGING, false)) {
                throw new IllegalStateException("Could not place Ministry piece " + name() + " at " + origin);
            }
            if (room) {
                BlockPos plaque = plaque();
                pocket.setBlock(plaque, Blocks.DARK_OAK_WALL_SIGN.defaultBlockState()
                        .setValue(WallSignBlock.FACING, inward.getOpposite()), 2);
                if (pocket.getBlockEntity(plaque) instanceof SignBlockEntity sign) {
                    var lines = name().split("_", 2);
                    var text = sign.getFrontText().setColor(DyeColor.YELLOW).setHasGlowingText(true)
                            .setMessage(0, Component.literal("— " + level + " —"));
                    for (int i = 0; i < lines.length; i++) {
                        text = text.setMessage(i + 1, Component.literal(lines[i].toUpperCase(Locale.ROOT)));
                    }
                    sign.setText(text, true);
                    sign.setWaxed(true);
                }
            }
        }
    }

    private record Socket(StructureTemplatePool pool, Identifier root, JigsawBlockInfo parent,
                          BlockPos position, Direction inward) {}

    private static Rotation facing(Direction into) {
        return switch (into) {
            case SOUTH -> Rotation.NONE;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            case WEST -> Rotation.CLOCKWISE_90;
            default -> throw new IllegalStateException("Unexpected Ministry wing direction " + into);
        };
    }

    private static Piece resolve(ServerLevel world, int level, Socket socket, RandomSource random) {
        var manager = world.getStructureManager();
        Rotation rotation = facing(socket.inward);
        for (var candidate : socket.pool.getShuffledTemplates(random)) {
            if (!(candidate instanceof SinglePoolElement template)
                    || template.getProjection() != StructureTemplatePool.Projection.RIGID) {
                throw new IllegalStateException("Expected a rigid Ministry structure");
            }
            for (var input : template.getShuffledJigsawBlocks(manager, BlockPos.ZERO, rotation, random)) {
                if (JigsawBlock.getFrontFacing(input.info().state()) != socket.inward.getOpposite()) continue;
                if (socket.parent == null ? !input.name().equals(socket.root)
                        : !JigsawBlock.canAttach(socket.parent, input)) continue;
                BlockPos origin = socket.position.subtract(input.info().pos());
                var bounds = template.getBoundingBox(manager, origin, rotation);
                boolean room = input.name().getPath().startsWith("ministry/room/");
                return new Piece(template, origin, bounds, level, rotation, socket.position, socket.inward, room);
            }
        }
        throw new IllegalStateException("No matching Ministry joint at " + socket.position);
    }

    static boolean reserved(BoundingBox b, int level) {
        int base = MinistryBlueprint.floor(level) - 1;
        return b.minX() >= 14 && b.maxX() <= 88 && b.minZ() >= 27 && b.maxZ() <= 81
                && b.minY() == base && b.maxY() <= 114
                && (b.minZ() >= 55 && level % 2 == 1 ? b.maxY() <= base + 14
                        : b.maxY() == base + 7 && (level % 2 == 1 || b.maxZ() <= 54));
    }

    /** Resolve and validate all joints before writing the first block. */
    public static List<Piece> plan(ServerLevel world, long seed) {
        var pools = world.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
        var manager = world.getStructureManager();
        var result = new ArrayList<Piece>();
        for (int level = 1; level <= FLOORS.size(); level++) {
            var random = RandomSource.create(seed ^ level * 0x9E3779B97F4A7C15L);
            String base = "departments/" + FLOORS.get(level - 1) + "/";
            var entrance = pools.getValueOrThrow(ResourceKey.create(Registries.TEMPLATE_POOL, id(base + "entrance")));
            var open = new java.util.ArrayDeque<Socket>();
            boolean gallery = gallery(seed, level);
            boolean pair = !gallery && level % 2 == 0;
            int y = MinistryBlueprint.floor(level);
            open.add(new Socket(entrance, id(gallery ? "entry/gallery" : "entry/0"), null,
                    new BlockPos(pair ? 38 : 49, y, 27), Direction.SOUTH));
            if (pair) open.add(new Socket(entrance, id("entry/1"), null, new BlockPos(66, y, 27), Direction.SOUTH));
            var rooms = new HashSet<String>();
            int count = 0;
            while (!open.isEmpty()) {
                var socket = open.remove();
                Piece piece = resolve(world, level, socket, random);
                if (!reserved(piece.bounds, level) || ++count > 8
                        || result.stream().anyMatch(prev -> prev.bounds.intersects(piece.bounds))) {
                    throw new IllegalStateException("Outside Ministry reservation or overlap: " + piece);
                }
                if (piece.room && !rooms.add(piece.name())) throw new IllegalStateException("Duplicate " + piece.name());
                result.add(piece);
                var ports = piece.template.getShuffledJigsawBlocks(manager, piece.origin, piece.rotation, random);
                for (var port : ports) {
                    if (port.info().pos().equals(piece.door)) continue;
                    Direction out = JigsawBlock.getFrontFacing(port.info().state());
                    BlockPos next = port.info().pos().relative(out);
                    if (piece.room || piece.bounds.isInside(next) || next.getY() != y) {
                        throw new IllegalStateException("Invalid Ministry port at " + next);
                    }
                    open.add(new Socket(pools.getValueOrThrow(port.pool()), null, port, next, out));
                }
            }
            if (rooms.size() != 3 || count != (gallery ? 8 : pair ? 7 : 4)) {
                throw new IllegalStateException("Incomplete Ministry floor " + level);
            }
        }
        return List.copyOf(result);
    }

    static void install(ServerLevel pocket, List<Piece> plan) {
        for (Piece piece : plan) piece.install(pocket);
        INSTALLED.put(pocket, plan.stream().map(Piece::bounds).toList());
    }

    /**
     * Hangs the wall maps. They are entities, so they carry the staff's tag of their layout and leave with it when the
     * building is drawn anew. Not saved in the templates: a painting there keeps its anchor in template coordinates.
     */
    static void hangMaps(ServerLevel pocket, List<Piece> plan, String tag) {
        var variants = pocket.registryAccess().lookupOrThrow(Registries.PAINTING_VARIANT);
        for (Piece piece : plan) {
            for (WallMap map : MAPS.getOrDefault(piece.name(), List.of())) {
                BlockPos at = StructureTemplate.transform(map.at(), Mirror.NONE, piece.rotation(), BlockPos.ZERO).offset(piece.origin());
                var variant = variants.getOrThrow(ResourceKey.create(Registries.PAINTING_VARIANT,
                        Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, map.variant())));
                Painting painting = new Painting(pocket, at, piece.rotation().rotate(Direction.NORTH), variant);
                painting.addTag(tag);
                pocket.addFreshEntity(painting);
            }
        }
    }
}
