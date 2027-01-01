package at.koopro.wizardsandbeasts.settlement.street;

import at.koopro.wizardsandbeasts.settlement.npc.NpcRole;
import at.koopro.wizardsandbeasts.settlement.npc.NpcRoles;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * One street as it lies in the world: where its template's corner came to stand and which way it was turned.
 *
 * @param seed the world's, and for one of many the site's own
 */
@NullMarked
public record StreetPlan(Street street, BlockPos origin, Rotation rotation, long seed) {

    /** How far up from the template's street the ground is looked for: the piece is rigid, but players dig and build. */
    private static final int REACH = 3;

    /** Everybody whose role names a street. */
    static List<StreetShifts.Somebody> everybody(Map<Identifier, NpcRole> roles) {
        return roles.entrySet().stream().filter(entry -> !entry.getValue().streets().isEmpty())
                .map(entry -> new StreetShifts.Somebody(entry.getKey().getPath(), !entry.getValue().faces().isEmpty(),
                        !entry.getValue().bystander(), entry.getValue().streets())).toList();
    }

    /** Who is in this street in shift {@code index}. Whoever is in Diagon Alley then is not in Hogsmeade. */
    public List<StreetShifts.Visitor> visitors(long worldSeed, long index) {
        List<StreetShifts.Somebody> everybody = everybody(NpcRoles.all());
        Set<String> common = everybody.stream().filter(StreetShifts.Somebody::common).map(StreetShifts.Somebody::role)
                .collect(Collectors.toSet());
        Set<String> elsewhere = street == Street.DIAGON_ALLEY ? Set.of()
                : StreetShifts.draw(worldSeed, index, Street.DIAGON_ALLEY, everybody, Set.of()).stream()
                        .map(StreetShifts.Visitor::role).filter(role -> !common.contains(role)).collect(Collectors.toSet());
        return StreetShifts.draw(seed, index, street, everybody, elsewhere);
    }

    /** The same, as {@link StreetPeople} wants them: on the ground as it is now. */
    public List<StreetPeople.@Nullable Wanted> wanted(ServerLevel level, List<StreetShifts.Visitor> visitors, long index,
                                                      boolean rain) {
        List<StreetPeople.@Nullable Wanted> wanted = new ArrayList<>();
        int strollers = 0;
        for (int i = 0; i < StreetShifts.outside(visitors.size(), rain); i++) {
            StreetShifts.Visitor one = visitors.get(i);
            if (one.place() == StreetShifts.STROLLS) {
                BoundingBox walk = street.walks().get(strollers++ % street.walks().size());
                Random random = Shifts.random(seed, index, 20 + i);
                BlockPos feet = new BlockPos(walk.minX() + random.nextInt(walk.getXSpan()), walk.minY(),
                        walk.minZ() + random.nextInt(walk.getZSpan()));
                wanted.add(new StreetPeople.Wanted(one.role(), ground(level, feet), 0.0f,
                        BoundingBox.fromCorners(at(new BlockPos(walk.minX(), walk.minY(), walk.minZ())),
                                at(new BlockPos(walk.maxX(), walk.maxY(), walk.maxZ())))));
            } else {
                Street.Place place = one.place() == StreetShifts.AT_THE_WINDOW ? Street.WINDOW
                        : street.places().get(one.place());
                wanted.add(new StreetPeople.Wanted(one.role(), ground(level, place.feet()),
                        rotation.rotate(net.minecraft.core.Direction.fromYRot(place.yaw())).toYRot(), null));
            }
        }
        return wanted;
    }

    /** A cell of the template, in the world. */
    public BlockPos at(BlockPos cell) {
        return origin.offset(StructureTemplate.transform(cell, Mirror.NONE, rotation, BlockPos.ZERO));
    }

    /** Where somebody can stand at {@code cell}, read from the world, or null when it is dug away, built over or unloaded. */
    private @Nullable BlockPos ground(ServerLevel level, BlockPos cell) {
        BlockPos feet = at(cell);
        if (!level.isLoaded(feet)) {
            return null;
        }
        for (int up = 0; up <= REACH; up++) {
            BlockPos pos = feet.above(up);
            if (free(level, pos) && free(level, pos.above()) && !free(level, pos.below())) {
                return pos;
            }
        }
        return null;
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
    }
}
