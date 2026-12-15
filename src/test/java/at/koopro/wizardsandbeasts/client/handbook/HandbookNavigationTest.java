package at.koopro.wizardsandbeasts.client.handbook;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HandbookNavigationTest {
    @Test
    void backRestoresSearchAndPartPosition() {
        var nav = new HandbookNavigation();
        var part = Identifier.parse("test:potions");
        var entry = Identifier.parse("test:tea");
        nav.searching = true;
        nav.query = "tea";
        nav.open(entry, part);
        nav.back();
        assertTrue(nav.searching);
        assertEquals("tea", nav.query);
        assertEquals(HandbookNavigation.View.CONTENTS, nav.view);
        nav.part(part);
        nav.partSpread = 3;
        nav.partView(true);
        nav.open(entry, part);
        nav.back();
        assertEquals(HandbookNavigation.View.MAP, nav.view);
        assertEquals(3, nav.partSpread);
        nav.partView(false);
        nav.back();
        assertEquals(HandbookNavigation.View.CONTENTS, nav.view);
    }
}
