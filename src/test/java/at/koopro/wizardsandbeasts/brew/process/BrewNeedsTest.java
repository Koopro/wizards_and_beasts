package at.koopro.wizardsandbeasts.brew.process;

import at.koopro.wizardsandbeasts.brew.page.BrewNeeds;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The Brewing Log's tick boxes: what counts as having an ingredient. */
class BrewNeedsTest {

    private static BrewNeeds.Carried carrying(Map<String, Integer> stock) {
        return (item, prep) -> stock.getOrDefault(item + "|" + prep.getSerializedName(), 0);
    }

    @Test
    void additionsOfTheSameThingAreCountedTogether() {
        List<BrewNeeds.Need> needs = BrewNeeds.of(List.of(
                BrewStep.heat(HeatLevel.MEDIUM),
                BrewStep.add("a:nettle", PrepForm.RAW, 2),
                BrewStep.stir(StirDirection.CLOCKWISE, 1),
                BrewStep.add("a:fang", PrepForm.CRUSHED, 1),
                BrewStep.add("a:nettle", PrepForm.RAW, 1)));
        assertEquals(List.of(new BrewNeeds.Need("a:nettle", PrepForm.RAW, 3),
                new BrewNeeds.Need("a:fang", PrepForm.CRUSHED, 1)), needs);
        assertEquals(2, BrewNeeds.missing(needs, carrying(Map.of())));
        assertEquals(1, BrewNeeds.missing(needs, carrying(Map.of("a:nettle|raw", 2, "a:fang|crushed", 1))));
        assertEquals(0, BrewNeeds.missing(needs, carrying(Map.of("a:nettle|raw", 3, "a:fang|raw", 1))));
    }

    @Test
    void aRecipeNamesTheToolsStillMissing() {
        List<BrewStep> steps = List.of(BrewStep.add("a:bark", PrepForm.CHOPPED, 1), BrewStep.add("a:fang", PrepForm.CRUSHED, 1),
                BrewStep.stir(StirDirection.CLOCKWISE, 2));
        String ns = "wizards_and_beasts:";
        assertEquals(List.of(ns + "potion_knife", ns + "mortar_and_pestle", ns + "ladle"),
                BrewNeeds.tools(steps, carrying(Map.of())).stream().map(BrewNeeds.Need::item).toList());
        assertEquals(List.of(ns + "silver_dagger", ns + "ladle"),
                BrewNeeds.tools(steps, carrying(Map.of("a:bark|chopped", 1, ns + "silver_dagger|raw", 1))).stream()
                        .map(BrewNeeds.Need::item).toList(), "chopped bark in hand asks for no knife");
        assertEquals(List.of(), BrewNeeds.tools(List.of(BrewStep.add("a:nettle", PrepForm.RAW, 1)), carrying(Map.of())));
    }

    @Test
    void rawStockIsNotTickedTwice() {
        List<BrewNeeds.Need> needs = List.of(new BrewNeeds.Need("a:bark", PrepForm.CHOPPED, 1),
                new BrewNeeds.Need("a:bark", PrepForm.RAW, 1));
        assertEquals(List.of(false, true), BrewNeeds.met(needs, carrying(Map.of("a:bark|raw", 1))));
        assertEquals(List.of(true, true), BrewNeeds.met(needs, carrying(Map.of("a:bark|raw", 2))));
    }

    @Test
    void theWrongPreparationAndTheWrongNightDoNotCount() {
        List<BrewNeeds.Need> crushed = List.of(new BrewNeeds.Need("a:fang", PrepForm.CRUSHED, 1));
        assertEquals(1, BrewNeeds.missing(crushed, carrying(Map.of("a:fang|chopped", 5))));
        List<BrewNeeds.Need> moon = List.of(new BrewNeeds.Need("a:fluxweed", PrepForm.MOONPICKED, 1));
        assertEquals(1, BrewNeeds.missing(moon, carrying(Map.of("a:fluxweed|raw", 5))));
        assertEquals(0, BrewNeeds.missing(moon, carrying(Map.of("a:fluxweed|moonpicked", 1))));
    }
}
