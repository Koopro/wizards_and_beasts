package at.koopro.wizardsandbeasts.client.trinket.gui;

/** Small ink pictures the basin shows, one for each kind of memory ({@code MemoryEntry.kind()}). */
final class PensievePictures {

    private static final String[] WAND = {
            "...........#..",
            "..........#.#.",
            ".........##...",
            ".......##..#..",
            ".....##.......",
            "...##.........",
            "..#...........",
            "##############",
            "#............#",
            "##############"};
    private static final String[] PAW = {
            "...##..##...",
            "...##..##...",
            ".##......##.",
            ".##.####.##.",
            "...######...",
            "..########..",
            "..########..",
            "...##..##..."};
    private static final String[] STAR = {
            ".....##.....",
            ".....##.....",
            "....####....",
            "############",
            "..########..",
            "...######...",
            "..###..###..",
            ".##......##."};
    private static final String[] MOON = {
            "...####.....",
            "..###.....#.",
            ".###.....###",
            ".###......#.",
            ".###........",
            ".####....#..",
            "..#######...",
            "....####...."};
    private static final String[] BOOK = {
            ".#####.#####.",
            "#.....#.....#",
            "#.###.#.###.#",
            "#.....#.....#",
            "#.###.#.###.#",
            "#.....#.....#",
            "#######.#####",
            "......#......"};
    private static final String[] HAT = {
            "......##....",
            ".....####...",
            "....###.....",
            "....####....",
            "...######...",
            "...##..##...",
            "..########..",
            "############"};
    private static final String[] HOOD = {
            "....####....",
            "..########..",
            "..##....##..",
            ".##......##.",
            ".##......##.",
            ".###....###.",
            ".##########.",
            "##.######.##",
            "#..#.##.#..#"};
    private static final String[] BOLT = {
            "......###...",
            ".....###....",
            "....###.....",
            "...######...",
            ".....###....",
            "....###.....",
            "...##.......",
            "..#........."};
    private static final String[] HEART = {
            "..##...##..",
            ".####.####.",
            "#####..####",
            "####.######",
            ".####..###.",
            "..###.###..",
            "...##.##...",
            ".....#....."};
    private static final String[] SMOKE = {
            "..####......",
            ".#....#.....",
            "......#.###.",
            "...###.#...#",
            "..#........#",
            "..#....###..",
            "...####....."};

    private PensievePictures() {}

    static String[] of(String kind) {
        return switch (kind) {
            case "wand_chosen" -> WAND;
            case "bestiary", "companion" -> PAW;
            case "levelup" -> STAR;
            case "sleep" -> MOON;
            case "skill_unlock" -> BOOK;
            case "sorted" -> HAT;
            case "dementor", "dementor_chill" -> HOOD;
            case "cruciatus" -> BOLT;
            case "near_death" -> HEART;
            default -> SMOKE;
        };
    }
}
