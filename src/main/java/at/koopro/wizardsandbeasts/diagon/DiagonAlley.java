package at.koopro.wizardsandbeasts.diagon;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.logging.LogUtils;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

import java.util.Optional;
import java.util.Set;

/**
 * Diagon Alley: the Leaky Cauldron in the overworld, everything behind it in a pocket dimension of its own.
 *
 * <p>The pocket ({@code data/wizards_and_beasts/dimension/diagon_alley.json}) is a void with no spawns. The alley is
 * built into it once from its templates, at a fixed place, the first time the server starts with it missing or out of
 * date. Normal player tickets load the street while it is in use. Nothing
 * of it exists in the overworld, so nobody can walk, fly or dig their way in, or see it from outside.
 *
 * <p>The way in is the pub's back door ({@link PassageDoorBlock}); the way out is the yard's door, back to the bar.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class DiagonAlley {

    private static final Logger LOGGER = LogUtils.getLogger();

    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "diagon_alley"));
    /** The alley's template: the yard, the wall, the street and its shops, and Gringotts at the end. */
    public static final Identifier ALLEY = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "diagon_alley/alley/a");
    /** London round it: a ring of roofs and chimneys, so from the street there is never an edge or a void. */
    public static final Identifier BACKDROP = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "diagon_alley/backdrop/a");
    /** How far the backdrop's corner stands out from the alley's, on both horizontal axes. */
    static final int BACKDROP_MARGIN = 14;
    /** Bumped whenever the templates change, so a saved world rebuilds its pocket. */
    public static final int LAYOUT = 14;
    /** Where the template's corner stands: its street level (layer 6) lands at y 64. */
    public static final BlockPos ORIGIN = new BlockPos(0, 58, 0);
    /** The yard's door back into the pub, lower half, in template coordinates; it faces into the yard (east). */
    static final BlockPos YARD_DOOR = new BlockPos(0, 7, 17);
    static final Direction YARD_FACING = Direction.EAST;
    /** The brick of the yard's archway that a wand taps, in template coordinates. */
    static final BlockPos ARCH_KEY = new BlockPos(11, 9, 17);

    private DiagonAlley() {}

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        ServerLevel pocket = event.getServer().getLevel(LEVEL);
        if (pocket != null) {
            ensureBuilt(pocket);
        }
    }

    /** Builds the alley into its pocket if it was never built, or was built from an older layout. */
    static boolean ensureBuilt(ServerLevel pocket) {
        DiagonAlleyData data = DiagonAlleyData.get(pocket.getServer());
        if (data.built() >= LAYOUT) {
            return true;
        }
        StructureTemplate street = pocket.getStructureManager().get(ALLEY).orElse(null);
        StructureTemplate backdrop = pocket.getStructureManager().get(BACKDROP).orElse(null);
        if (street == null || backdrop == null || !validTemplates(street, backdrop)) {
            LOGGER.warn("Diagon Alley: missing or invalid templates, leaving layout {} untouched", data.built());
            return false;
        }
        Vec3i size = street.getSize();
        if (data.built() > 0 && !clearOld(pocket, size)) {
            return false;
        }
        BlockPos corner = ORIGIN.offset(-BACKDROP_MARGIN, 0, -BACKDROP_MARGIN);
        if (!backdrop.placeInWorld(pocket, corner, corner, new StructurePlaceSettings(), pocket.getRandom(), Block.UPDATE_CLIENTS)
                || !street.placeInWorld(pocket, ORIGIN, ORIGIN, new StructurePlaceSettings(), pocket.getRandom(), Block.UPDATE_CLIENTS)
                || !pocket.getBlockState(ORIGIN.offset(YARD_DOOR)).is(ModBlocks.LEAKY_CAULDRON_DOOR.get())
                || !safeLanding(pocket, arrival())) {
            LOGGER.error("Diagon Alley: layout {} failed placement or landing checks", LAYOUT);
            return false;
        }
        data.markBuilt(LAYOUT);
        LOGGER.info("Diagon Alley: built layout {} at {} ({})", LAYOUT, ORIGIN, size);
        return true;
    }

    private static boolean validTemplates(StructureTemplate street, StructureTemplate backdrop) {
        Vec3i size = backdrop.getSize();
        return size.getX() > 0 && size.getY() > 0 && size.getZ() > 0
                && street.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), ModBlocks.LEAKY_CAULDRON_DOOR.get())
                        .stream().anyMatch(info -> info.pos().equals(YARD_DOOR));
    }

    private static BlockPos arrival() {
        return ORIGIN.offset(YARD_DOOR).relative(YARD_FACING);
    }

    static boolean safeLanding(ServerLevel level, BlockPos feet) {
        return level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                && level.getFluidState(feet).isEmpty() && level.getFluidState(feet.above()).isEmpty();
    }

    /** How far past the new backdrop an older layout's blocks are swept away: an older alley may have been larger. */
    private static final int SWEEP = 24;
    /** How high above the template's corner an older layout may have reached (Gringotts' pediment and chimneys). */
    private static final int SWEEP_HEIGHT = 64;

    /**
     * Empties the ground an older layout stood on, so a street that moved or shrank leaves nothing of its old self
     * behind. No drops and no block-entity side effects: the old shops' chests and shelves simply go.
     */
    private static boolean clearOld(ServerLevel pocket, Vec3i size) {
        int margin = BACKDROP_MARGIN + SWEEP;
        BlockPos from = ORIGIN.offset(-margin, 0, -margin);
        BlockPos to = ORIGIN.offset(size.getX() + margin, SWEEP_HEIGHT, size.getZ() + margin);
        // Check before changing any blocks. Do not generate loot in unopened template chests.
        for (int x = from.getX() >> 4; x <= to.getX() >> 4; x++) {
            for (int z = from.getZ() >> 4; z <= to.getZ() >> 4; z++) {
                for (BlockPos pos : pocket.getChunk(x, z).getBlockEntitiesPos()) {
                    if (pos.getX() < from.getX() || pos.getX() > to.getX() || pos.getZ() < from.getZ()
                            || pos.getZ() > to.getZ() || pos.getY() < from.getY() || pos.getY() > to.getY()) continue;
                    var entity = pocket.getBlockEntity(pos);
                    if (entity instanceof RandomizableContainerBlockEntity loot && loot.getLootTable() != null) continue;
                    if (entity instanceof Container inventory && !inventory.isEmpty()) {
                        LOGGER.warn("Diagon Alley: layout upgrade paused for occupied container at {}", pos);
                        return false;
                    }
                }
            }
        }
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS
                | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
        int cleared = 0;
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            if (!pocket.getBlockState(pos).isAir()) {
                pocket.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), flags);
                cleared++;
            }
        }
        // The old shops' people go with them: their posts are gone, so their records are, and the new posts staff
        // themselves. A copy still in a region file is refused on joining (SettlementEvents.onJoin).
        // Every site in the pocket, not only today's: posts of older layouts were filed under their own chunks.
        int sites = at.koopro.wizardsandbeasts.settlement.SettlementData.get(pocket).forgetDimension(LEVEL);
        // Collected first: a discarded entity leaves the map that getAllEntities walks.
        java.util.List<net.minecraft.world.entity.Entity> staff = new java.util.ArrayList<>();
        for (net.minecraft.world.entity.Entity entity : pocket.getAllEntities()) {
            if (entity.hasData(at.koopro.wizardsandbeasts.registry.ModAttachments.SETTLEMENT_POST.get())
                    || entity instanceof at.koopro.wizardsandbeasts.block.furniture.FlyingBookEntity) {
                staff.add(entity);
            }
        }
        staff.forEach(net.minecraft.world.entity.Entity::discard);
        LOGGER.info("Diagon Alley: cleared {} blocks of the old layout, forgot {} sites, sent {} staff away", cleared,
                sites, staff.size());
        return true;
    }

    /**
     * Where the Leaky Cauldron stands, as the middle of its chunk at sea level, or {@code null} if the world has none.
     * Loading that chunk, which a caller may do, puts the pub's hearth on the Floo Network ({@link DiagonAlleyEvents}).
     */
    public static @org.jspecify.annotations.Nullable BlockPos locatePub(ServerLevel overworld) {
        var sets = overworld.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
        var set = sets.getOptional(ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE_SET,
                Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "leaky_cauldron")));
        if (set.isEmpty() || !(set.get().placement()
                instanceof at.koopro.wizardsandbeasts.azkaban.structure.OnePerWorldPlacement placement)) {
            return null;
        }
        net.minecraft.world.level.ChunkPos chunk = placement.target(overworld.getChunkSource().getGeneratorState());
        return new BlockPos(chunk.getMiddleBlockX(), overworld.getSeaLevel(), chunk.getMiddleBlockZ());
    }

    /** From the bar, through the back door, into the yard. Remembers the door so the way out leads back to it. */
    static void enter(ServerPlayer player, BlockPos pubDoor, Direction pubFacing) {
        MinecraftServer server = player.level().getServer();
        ServerLevel pocket = server.getLevel(LEVEL);
        BlockPos arrival = arrival();
        if (pocket == null || !ensureBuilt(pocket) || !safeLanding(pocket, arrival)
                || !pocket.getBlockState(ORIGIN.offset(YARD_DOOR)).is(ModBlocks.LEAKY_CAULDRON_DOOR.get())
                || !pocket.noCollision(player, player.getBoundingBox().move(Vec3.atBottomCenterOf(arrival).subtract(player.position())))) {
            player.displayClientMessage(Component.translatable("diagon.wizards_and_beasts.passage_closed"), true);
            return;
        }
        DiagonAlleyData.get(server).rememberPubDoor(pubDoor, pubFacing);
        travel(player, pocket, arrival, YARD_FACING);
        if (!DiagonArchwayBlock.carriesWand(player)) {
            // Nobody buys a first wand with a wand: Tom sees them through, and a knock calls him back if it shuts first.
            DiagonArchwayBlock.openFor(pocket, ORIGIN.offset(ARCH_KEY));
            player.sendSystemMessage(Component.translatable("diagon.wizards_and_beasts.tom_sees_you_through"));
        }
    }

    /** From the yard, through the door, back to the bar; to the world's spawn if the pub was never walked through. */
    static void leave(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        ServerLevel overworld = server.overworld();
        DiagonAlleyData data = DiagonAlleyData.get(server);
        BlockPos door = data.pubDoor();
        Direction facing = data.pubFacing();
        if (door == null || facing == null) {
            travel(player, overworld, overworld.getRespawnData().pos(), player.getDirection());
            return;
        }
        // Each passage door faces the room it serves: the pub's faces into the bar, the yard's into the yard.
        travel(player, overworld, door.relative(facing), facing);
    }

    private static void travel(ServerPlayer player, ServerLevel level, BlockPos feet, Direction facing) {
        if (!player.getPassengers().isEmpty()) {
            player.ejectPassengers();
        }
        player.stopRiding();
        player.teleport(new TeleportTransition(level, Vec3.atBottomCenterOf(feet), Vec3.ZERO, facing.toYRot(),
                player.getXRot(), Set.<Relative>of(), TeleportTransition.DO_NOTHING));
    }
}
