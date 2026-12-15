package at.koopro.wizardsandbeasts.client.handbook;

import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Book navigation survives screen resize. Search results retain their query when the reader goes back. */
final class HandbookNavigation {
    enum View { CONTENTS, PART, MAP, ENTRY }

    private static boolean preferMap;
    private boolean fromSearch;
    View view = View.CONTENTS;
    @Nullable Identifier partId;
    @Nullable Identifier entryId;
    int partSpread;
    int spread;
    String query = "";
    boolean searching;

    void contents() {
        view = View.CONTENTS;
        entryId = null;
        searching = false;
        fromSearch = false;
    }

    void part(Identifier id) {
        contents();
        partId = id;
        partSpread = 0;
        partView(preferMap);
    }

    void partView(boolean map) {
        preferMap = map;
        view = map ? View.MAP : View.PART;
    }

    void open(Identifier id, Identifier category) {
        if (view != View.ENTRY) fromSearch = view == View.CONTENTS && searching;
        if (!category.equals(partId)) partSpread = 0;
        entryId = id;
        partId = category;
        spread = 0;
        searching = false;
        view = View.ENTRY;
    }

    void back() {
        switch (view) {
            case ENTRY -> {
                entryId = null;
                if (fromSearch) {
                    contents();
                    searching = true;
                } else {
                    partView(preferMap);
                }
            }
            case PART, MAP -> contents();
            case CONTENTS -> {
                searching = false;
                query = "";
            }
        }
    }
}
