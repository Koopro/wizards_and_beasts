package at.koopro.wizardsandbeasts.entity.beast;

import org.jspecify.annotations.NullMarked;

/**
 * The three heads of a Runespoor (Fantastic Beasts and Where to Find Them): the left one plans where to go and what
 * to do, the middle one dreams, lost in visions and imaginings, and the right one judges the other two with a continual
 * irritable hissing, and is extremely venomous. Left and right are those of someone facing the snake (so the Harry
 * Potter Wiki; the book does not say whose), so the planner is on the snake's own right.
 */
@NullMarked
public enum RunespoorHead {
    PLANNER("planner", -0.67, 0.24, 0.84),
    DREAMER("dreamer", 0.0, 0.51, 0.99),
    CRITIC("critic", 0.67, 0.24, 0.84);

    /** The order they bite in. The planner and the critic do the work; the dreamer notices late. */
    private static final RunespoorHead[] BITES = {CRITIC, PLANNER, CRITIC, PLANNER, DREAMER};

    private final String id;
    /** Where the rig carries this head, in blocks: to the snake's own left, forward, and up to its middle. */
    private final double left;
    private final double forward;
    private final double up;

    RunespoorHead(String id, double left, double forward, double up) {
        this.id = id;
        this.left = left;
        this.forward = forward;
        this.up = up;
    }

    public String id() {
        return id;
    }

    /** The rig's clip for its bite. */
    public String biteClip() {
        return "attack_" + id;
    }

    public double left() {
        return left;
    }

    public double forward() {
        return forward;
    }

    public double up() {
        return up;
    }

    /** Whose turn it is for the {@code n}th bite of a fight, from 0. */
    public static RunespoorHead biting(int n) {
        return BITES[Math.floorMod(n, BITES.length)];
    }
}
