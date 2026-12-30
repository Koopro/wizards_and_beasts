package at.koopro.wizardsandbeasts.ministry.building.blueprint;

import java.util.List;

// Generated together with the multipart meshes by tools/ministry/reliefs.cjs.
public final class CourtReliefs {
    public static final int COUNT = 61;
    public static final int FIGURES = 45;
    /** Where the jets meet the water: the part that keeps each, and the spot from that block's corner. */
    public static final List<Splash> SPLASHES = List.of(
            new Splash(8, 1.70, -1.05, 0.80),
            new Splash(2, 0.25, -1.05, 1.40),
            new Splash(10, 1.40, -1.05, 0.15),
            new Splash(14, 0.15, -1.05, -0.50),
            new Splash(10, 0.25, -1.05, 1.40),
            new Splash(12, -0.30, -1.05, -0.20));

    public record Splash(int part, double x, double y, double z) {}

    private CourtReliefs() {}

    private static void part(Board board, int x, int y, int z, int id) {
        board.put(x, y, z, "wb:ministry_relief[part=" + id + "]");
    }

    static void figures(Board board, int y) {
        part(board, 39, y + 5, 5, 0);
        part(board, 39, y + 8, 5, 1);
        part(board, 39, y + 2, 8, 2);
        part(board, 39, y + 5, 8, 3);
        part(board, 39, y + 8, 8, 4);
        part(board, 39, y + 2, 11, 5);
        part(board, 39, y + 5, 11, 6);
        part(board, 39, y + 8, 11, 7);
        part(board, 39, y + 2, 14, 8);
        part(board, 39, y + 5, 14, 9);
        part(board, 39, y + 2, 24, 10);
        part(board, 39, y + 5, 24, 11);
        part(board, 39, y + 2, 27, 12);
        part(board, 39, y + 5, 27, 13);
        part(board, 39, y + 2, 30, 14);
        part(board, 39, y + 5, 30, 15);
        part(board, 39, y + 8, 30, 16);
        part(board, 42, y + 5, 5, 17);
        part(board, 42, y + 2, 8, 18);
        part(board, 42, y + 5, 8, 19);
        part(board, 42, y + 8, 8, 20);
        part(board, 42, y + 2, 11, 21);
        part(board, 42, y + 5, 11, 22);
        part(board, 42, y + 8, 11, 23);
        part(board, 42, y + 11, 11, 24);
        part(board, 42, y + 2, 14, 25);
        part(board, 42, y + 5, 14, 26);
        part(board, 42, y + 8, 14, 27);
        part(board, 42, y + 11, 14, 28);
        part(board, 42, y + 5, 21, 29);
        part(board, 42, y + 8, 21, 30);
        part(board, 42, y + 2, 24, 31);
        part(board, 42, y + 5, 24, 32);
        part(board, 42, y + 8, 24, 33);
        part(board, 42, y + 2, 27, 34);
        part(board, 42, y + 5, 27, 35);
        part(board, 42, y + 8, 27, 36);
        part(board, 42, y + 2, 30, 37);
        part(board, 42, y + 5, 30, 38);
        part(board, 45, y + 8, 11, 39);
        part(board, 45, y + 8, 14, 40);
        part(board, 45, y + 2, 27, 41);
        part(board, 45, y + 5, 27, 42);
        part(board, 45, y + 2, 30, 43);
        part(board, 45, y + 5, 30, 44);
    }

    static void grille(Board board, int x, int y, int z, int in) {
        if (in == 1) part(board, x - 3, y + 1, z + in, 45);
        if (in == 1) part(board, x - 3, y + 4, z + in, 46);
        if (in == 1) part(board, x - 3, y + 7, z + in, 47);
        if (in == 1) part(board, x, y + 4, z + in, 48);
        if (in == 1) part(board, x, y + 7, z + in, 49);
        if (in == 1) part(board, x + 3, y + 1, z + in, 50);
        if (in == 1) part(board, x + 3, y + 4, z + in, 51);
        if (in == 1) part(board, x + 3, y + 7, z + in, 52);
        if (in == -1) part(board, x - 3, y + 1, z + in, 53);
        if (in == -1) part(board, x - 3, y + 4, z + in, 54);
        if (in == -1) part(board, x - 3, y + 7, z + in, 55);
        if (in == -1) part(board, x, y + 4, z + in, 56);
        if (in == -1) part(board, x, y + 7, z + in, 57);
        if (in == -1) part(board, x + 3, y + 1, z + in, 58);
        if (in == -1) part(board, x + 3, y + 4, z + in, 59);
        if (in == -1) part(board, x + 3, y + 7, z + in, 60);
    }
}
