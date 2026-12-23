package at.koopro.wizardsandbeasts.azkaban.prison;

import at.koopro.wizardsandbeasts.equipment.curios.CuriosEquipment.Placed;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.Optional;

/**
 * Where a prisoner of Azkaban stands. How much time is left is on the Ministry record ({@code sentenceTicks}); this is
 * everything the prison itself keeps.
 *
 * @param phase       where they are
 * @param cell        number of their cell in {@link AzkabanSite#cells()}
 * @param term        the term as last set, for showing how much of it is served
 * @param since       game time the phase began
 * @param doorStrokes work done on the hinge pin
 * @param chore       the chore on hand
 * @param choreStrokes work done on it
 * @param choreFrom   game time it can be begun
 * @param alarmUntil  game time until which the gate is sealed
 * @param home        where they were arrested, and where they are taken back to
 * @param belongings  what lies in the locker by the gate, by inventory slot
 * @param worn        the robes, hats and jewellery in there, by the place they were worn in
 */
@NullMarked
public record PrisonerState(Phase phase, int cell, int term, long since, int doorStrokes, Chore chore, int choreStrokes,
                            long choreFrom, long alarmUntil, Optional<GlobalPos> home,
                            List<ItemStackWithSlot> belongings, List<Placed> worn) {

    public enum Phase implements StringRepresentable {
        /** Not a prisoner. */
        FREE("free"),
        /** Sentenced, on the way there. */
        TAKEN("taken"),
        /** Locked up; the only phase in which time is served. */
        CELL("cell"),
        /** Out of the cell, still on the island. */
        LOOSE("loose"),
        /** Off the island with time left: a fugitive. */
        ESCAPED("escaped");

        static final Codec<Phase> CODEC = StringRepresentable.fromEnum(Phase::values);
        private final String name;

        Phase(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /** What a prisoner can do in a cell to make the time pass. */
    public enum Chore implements StringRepresentable {
        SCRUB("scrub"),
        STRAW("straw"),
        RUST("rust");

        static final Codec<Chore> CODEC = StringRepresentable.fromEnum(Chore::values);
        private final String name;

        Chore(String name) {
            this.name = name;
        }

        Chore next() {
            return values()[(ordinal() + 1) % values().length];
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private static final Codec<Placed> PLACED = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("slot").forGetter(Placed::slotId),
            Codec.INT.fieldOf("index").forGetter(Placed::index),
            Codec.BOOL.optionalFieldOf("look", false).forGetter(Placed::look),
            ItemStack.CODEC.fieldOf("item").forGetter(Placed::stack)
    ).apply(instance, Placed::new));

    public static final PrisonerState NONE = new PrisonerState(Phase.FREE, 0, 0, 0L, 0, Chore.SCRUB, 0, 0L, 0L,
            Optional.empty(), List.of(), List.of());

    public static final Codec<PrisonerState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Phase.CODEC.optionalFieldOf("phase", Phase.FREE).forGetter(PrisonerState::phase),
            Codec.INT.optionalFieldOf("cell", 0).forGetter(PrisonerState::cell),
            Codec.INT.optionalFieldOf("term", 0).forGetter(PrisonerState::term),
            Codec.LONG.optionalFieldOf("since", 0L).forGetter(PrisonerState::since),
            Codec.INT.optionalFieldOf("door_strokes", 0).forGetter(PrisonerState::doorStrokes),
            Chore.CODEC.optionalFieldOf("chore", Chore.SCRUB).forGetter(PrisonerState::chore),
            Codec.INT.optionalFieldOf("chore_strokes", 0).forGetter(PrisonerState::choreStrokes),
            Codec.LONG.optionalFieldOf("chore_from", 0L).forGetter(PrisonerState::choreFrom),
            Codec.LONG.optionalFieldOf("alarm_until", 0L).forGetter(PrisonerState::alarmUntil),
            GlobalPos.CODEC.optionalFieldOf("home").forGetter(PrisonerState::home),
            ItemStackWithSlot.CODEC.listOf().optionalFieldOf("belongings", List.of()).forGetter(PrisonerState::belongings),
            PLACED.listOf().optionalFieldOf("worn", List.of()).forGetter(PrisonerState::worn)
    ).apply(instance, PrisonerState::new));

    public PrisonerState {
        belongings = List.copyOf(belongings);
        worn = List.copyOf(worn);
    }

    /** Whether the locker by the gate holds anything of theirs. */
    public boolean hasBelongings() {
        return !belongings.isEmpty() || !worn.isEmpty();
    }

    /** Held or on the run inside: not yet off the island, and not free. */
    public boolean inCustody() {
        return phase == Phase.TAKEN || phase == Phase.CELL || phase == Phase.LOOSE;
    }

    public PrisonerState withPhase(Phase next, long now) {
        return new PrisonerState(next, cell, term, now, doorStrokes, chore, choreStrokes, choreFrom, alarmUntil, home,
                belongings, worn);
    }

    public PrisonerState withTerm(int ticks) {
        return new PrisonerState(phase, cell, ticks, since, doorStrokes, chore, choreStrokes, choreFrom, alarmUntil, home,
                belongings, worn);
    }

    public PrisonerState withCell(int number) {
        return new PrisonerState(phase, number, term, since, doorStrokes, chore, choreStrokes, choreFrom, alarmUntil,
                home, belongings, worn);
    }

    /** Locked up in {@code number}: the door is whole again and the first chore waits a moment. */
    public PrisonerState lockedUp(int number, long now) {
        return new PrisonerState(Phase.CELL, number, term, now, 0, chore, 0, now + 200L, 0L, home, belongings, worn);
    }

    public PrisonerState withDoorStrokes(int strokes) {
        return new PrisonerState(phase, cell, term, since, strokes, chore, choreStrokes, choreFrom, alarmUntil, home,
                belongings, worn);
    }

    public PrisonerState withChoreStrokes(int strokes) {
        return new PrisonerState(phase, cell, term, since, doorStrokes, chore, strokes, choreFrom, alarmUntil, home,
                belongings, worn);
    }

    public PrisonerState withNextChore(long from) {
        return new PrisonerState(phase, cell, term, since, doorStrokes, chore.next(), 0, from, alarmUntil, home,
                belongings, worn);
    }

    public PrisonerState withAlarmUntil(long tick) {
        return new PrisonerState(phase, cell, term, since, doorStrokes, chore, choreStrokes, choreFrom, tick, home,
                belongings, worn);
    }

    public PrisonerState withHome(GlobalPos pos) {
        return new PrisonerState(phase, cell, term, since, doorStrokes, chore, choreStrokes, choreFrom, alarmUntil,
                Optional.of(pos), belongings, worn);
    }

    public PrisonerState withBelongings(List<ItemStackWithSlot> stacks, List<Placed> clothes) {
        return new PrisonerState(phase, cell, term, since, doorStrokes, chore, choreStrokes, choreFrom, alarmUntil, home,
                stacks, clothes);
    }
}
