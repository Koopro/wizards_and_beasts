package at.koopro.wizardsandbeasts.brew.polyjuice;

import at.koopro.wizardsandbeasts.item.brew.BrewItem;
import at.koopro.wizardsandbeasts.registry.ConsumableItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The colour a Polyjuice bottle turns when a hair goes in (CS12), and the promise that it is one colour everywhere.
 *
 * <p>The tint source itself is client-only. Everything it decides is in {@link PolyjuiceEssence}, so this pins
 * that, plus the three data files that have to agree on the mud.
 */
class PolyjuiceEssenceTest {

    private static final String AMORTENTIA = "wizards_and_beasts:amortentia";
    private static final UUID DONOR = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final Path DATA = Path.of("src/main/resources/data/wizards_and_beasts");
    private static final Path ASSETS = Path.of("src/main/resources/assets/wizards_and_beasts");

    private static int mud() throws IOException {
        JsonObject brew = JsonParser.parseString(Files.readString(DATA.resolve("brews/polyjuice_potion.json")))
                .getAsJsonObject();
        return brew.get("color").getAsInt() & 0xFFFFFF;
    }

    private static PolyjuiceSample sample(UUID id, String name) {
        return new PolyjuiceSample(Optional.of(id), name);
    }

    // -- canon ----------------------------------------------------------------------------------

    @Test
    void canonDonorsGetTheirBookColourHoweverTheNameIsSpelled() {
        for (String name : new String[]{"HarryPotter", "Harry_Potter", "harry potter", "HARRYPOTTER"}) {
            assertEquals(0xFFD23C, PolyjuiceEssence.colourOf(UUID.randomUUID(), name), name);
        }
        assertEquals(0x8F8A3E, PolyjuiceEssence.colourOf(DONOR, "Goyle"));
        assertEquals(0x8F8A3E, PolyjuiceEssence.colourOf(DONOR, "Gregory_Goyle"));
        assertEquals(0x4E3A22, PolyjuiceEssence.colourOf(DONOR, "Crabbe"));
        assertEquals(0xDF73FF, PolyjuiceEssence.colourOf(DONOR, "Mafalda_Hopkirk"));
    }

    @Test
    void everyCanonShadeSaysWhereItIsWritten() {
        PolyjuiceEssence.CANON.forEach((name, shade) -> {
            assertTrue(shade.source().startsWith("CS") || shade.source().startsWith("DH"),
                    name + " must cite its book and chapter, got: " + shade.source());
            assertEquals(name, PolyjuiceEssence.normalise(name), "canon keys are stored normalised: " + name);
        });
    }

    @Test
    void crabbeIsAProvisionalDecisionNotSettledCanon() {
        // Sources disagree (fan-site quote: murky brown; HP Lexicon: sickly yellow). Owner 2026-12-05: keep brown,
        // but never treat it as settled. Everything else in the table has one undisputed source.
        PolyjuiceEssence.CANON.forEach((name, shade) -> {
            boolean crabbe = name.contains("crabbe");
            assertEquals(!crabbe, shade.settled(), name + " settled flag");
            if (!shade.settled()) {
                assertTrue(shade.source().contains("Provisional"), name + " must say it is provisional");
            }
        });
    }

    @Test
    void aNameThatOnlyContainsACanonNameIsNotCanon() {
        // "HarryPotterFan" is somebody else. Only the whole name counts.
        assertNotEquals(0xFFD23C, PolyjuiceEssence.colourOf(DONOR, "HarryPotterFan"));
    }

    // -- everybody else -------------------------------------------------------------------------

    @Test
    void anUnknownDonorAlwaysGetsTheSameShade() {
        int first = PolyjuiceEssence.colourOf(DONOR, "Somebody");
        assertEquals(first, PolyjuiceEssence.colourOf(DONOR, "Somebody"));
        // The person decides, not their current name: a renamed account keeps its shade.
        assertEquals(first, PolyjuiceEssence.colourOf(DONOR, "RenamedLater"));
        assertTrue(PolyjuiceEssence.PALETTE.contains(first));
    }

    @Test
    void theShadeForAGivenPersonIsPinned() {
        // If the hash ever changes, every bottle in every save changes colour at once. Change these numbers only
        // on purpose.
        assertEquals(1, PolyjuiceEssence.paletteIndex(DONOR, 12));
        assertEquals(9, PolyjuiceEssence.paletteIndex(UUID.fromString("00000000-0000-0000-0000-000000000001"), 12));
        assertEquals(9, PolyjuiceEssence.paletteIndex(UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5"), 12));
    }

    @Test
    void thePaletteIsUsedEvenlyEnough() {
        Random random = new Random(20261205L);
        int[] hits = new int[PolyjuiceEssence.PALETTE.size()];
        for (int i = 0; i < 1200; i++) {
            hits[PolyjuiceEssence.paletteIndex(new UUID(random.nextLong(), random.nextLong()), hits.length)]++;
        }
        for (int i = 0; i < hits.length; i++) {
            assertTrue(hits[i] > 50 && hits[i] < 150, "shade " + i + " got " + hits[i] + " of 1200");
        }
        // Offline-mode servers: UUIDs derived from names, which differ in only a few bits.
        Set<Integer> offline = new HashSet<>();
        for (int i = 0; i < 60; i++) {
            offline.add(PolyjuiceEssence.paletteIndex(UUIDUtil.createOfflinePlayerUUID("Player" + i), hits.length));
        }
        assertTrue(offline.size() >= 10, "offline UUIDs reach only " + offline.size() + " shades");
    }

    @Test
    void theShadesAreDistinctAndNeverTheMudOrACanonColour() throws IOException {
        int mud = mud();
        Set<Integer> canon = new HashSet<>();
        PolyjuiceEssence.CANON.values().forEach(shade -> canon.add(shade.rgb()));
        assertFalse(canon.contains(mud), "a canon donor would look like an empty bottle");
        assertEquals(PolyjuiceEssence.PALETTE.size(), new HashSet<>(PolyjuiceEssence.PALETTE).size(), "duplicates");
        for (int rgb : PolyjuiceEssence.PALETTE) {
            assertTrue(rgb >= 0 && rgb <= 0xFFFFFF, "24-bit RGB: " + Integer.toHexString(rgb));
            assertNotEquals(mud, rgb, "a bottle with a hair must look changed");
            assertFalse(canon.contains(rgb), "gold stays Harry's: " + Integer.toHexString(rgb));
        }
    }

    // -- which bottles change -------------------------------------------------------------------

    @Test
    void onlyPolyjuiceWithAHairTakesTheDonorColour() throws IOException {
        int mud = mud();
        int essence = PolyjuiceEssence.colourOf(DONOR, "Somebody");
        assertEquals(essence, PolyjuiceEssence.liquidColour(BrewItem.POLYJUICE, sample(DONOR, "Somebody"), mud));
        assertEquals(mud, PolyjuiceEssence.liquidColour(BrewItem.POLYJUICE, PolyjuiceSample.NONE, mud),
                "no hair yet: still mud");
        // Amortentia reuses the sample to mean "aimed at", and keeps its own colour.
        assertEquals(0xE4A7C7, PolyjuiceEssence.liquidColour(AMORTENTIA, sample(DONOR, "Somebody"), 0xE4A7C7));
        assertEquals(0x123456, PolyjuiceEssence.liquidColour(null, sample(DONOR, "Somebody"), 0x123456));
        assertEquals(0x7A6B3A, PolyjuiceEssence.liquidColour(BrewItem.POLYJUICE, PolyjuiceSample.NONE, 0xFF7A6B3A),
                "the alpha byte of a brew colour is dropped");
    }

    @Test
    void aBottleFromAnOldSaveTakesItsDonorColour() {
        // The component's stored form is unchanged: "<uuid> <name>", exactly as every earlier build wrote it.
        ItemStack old = new ItemStack(ConsumableItemRegistry.BREW.get());
        old.set(ModDataComponents.BREW_ID.get(), BrewItem.POLYJUICE);
        old.set(ModDataComponents.POLYJUICE_TARGET.get(), DONOR + " Somebody");
        assertEquals(PolyjuiceEssence.colourOf(DONOR, "Somebody"),
                PolyjuiceEssence.liquidColour(old, BrewItem.POLYJUICE, 0x7A6B3A));

        ItemStack broken = old.copy();
        broken.set(ModDataComponents.POLYJUICE_TARGET.get(), "not-a-uuid Somebody");
        assertEquals(0x7A6B3A, PolyjuiceEssence.liquidColour(broken, BrewItem.POLYJUICE, 0x7A6B3A),
                "a damaged sample is mud, not a crash");
    }

    // -- one mud everywhere ---------------------------------------------------------------------

    @Test
    void theMudIsOneColourInTheBottleTheSlotAndThePot() throws IOException {
        int mud = mud();

        // The pot: the colour the last step leaves is what a finished Polyjuice looks like in the cauldron.
        JsonArray steps = JsonParser.parseString(Files.readString(DATA.resolve("brew_procedures/polyjuice_potion.json")))
                .getAsJsonObject().getAsJsonArray("steps");
        String last = null;
        for (var step : steps) {
            if (step.getAsJsonObject().has("colour")) {
                last = step.getAsJsonObject().get("colour").getAsString();
            }
        }
        assertEquals(mud, Integer.parseInt(last.substring(1), 16), "pot's finished colour vs bottle");

        // The slot icon's tint fallback, for a client that has not had the brew data yet.
        String items = Files.readString(ASSETS.resolve("items/brew.json"));
        JsonObject slot = JsonParser.parseString(items).getAsJsonObject().getAsJsonObject("model")
                .getAsJsonArray("cases").get(0).getAsJsonObject().getAsJsonObject("model");
        JsonObject polyjuice = null;
        for (var c : slot.getAsJsonArray("cases")) {
            if (BrewItem.POLYJUICE.equals(c.getAsJsonObject().get("when").getAsString())) {
                polyjuice = c.getAsJsonObject().getAsJsonObject("model");
            }
        }
        assertEquals(mud, polyjuice.getAsJsonArray("tints").get(1).getAsJsonObject().get("default").getAsInt(),
                "slot tint fallback vs bottle");
    }
}
