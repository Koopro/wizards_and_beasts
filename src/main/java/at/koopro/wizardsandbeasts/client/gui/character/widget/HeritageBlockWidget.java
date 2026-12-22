package at.koopro.wizardsandbeasts.client.gui.character.widget;

import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.heritage.state.ClientHeritageDataState;
import at.koopro.wizardsandbeasts.client.spell.state.ClientSignatureSpellState;
import at.koopro.wizardsandbeasts.heritage.ConditionOrigin;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageTraits;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData;
import at.koopro.wizardsandbeasts.house.House;
import at.koopro.wizardsandbeasts.house.HouseService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Renders the heritage block at the top of the sheet's Identity page: who this character is.
 *
 * <p>Heritage, any condition they carry, and then their traits, magical affinities and special characteristics by
 * name ({@link HeritageTraits}). The lineage, the house and the Patronus hang on the wall under the portrait instead
 * (2026-12-22), where they are read on every page. The block used to print heritage, variant, patronus and animagus
 * and stop there, which told a player their label and nothing about what it meant.
 *
 * <p>Drawn with the shared kit ({@code UiText}) since 2026-10-07. That pass removed a heading that repeated
 * the first row's label ("Heritage" over "Heritage"), English labels typed into the code, a trait heading
 * that ran into the next column, and an Animagus row that printed the internal id of whatever form the
 * player stood in ("Human default").
 */
public final class HeritageBlockWidget {

    private static final UiSurface S = UiSurface.BOARD;
    private static final int LINE_H = WizardsMetrics.LINE_TIGHT;
    private static final String NONE = "—";
    private static final String KEY = "gui.wizards_and_beasts.character_sheet.identity.";

    private HeritageBlockWidget() {}

    /**
     * Draws the heritage block as name/value rows across the page, then each trait group as a wrapped line.
     *
     * <p>Until 2026-10-15 this sat in a 92px column beside the tab content and stacked every label above its
     * value to make room. On the Identity page it has the full width, so a row is one line again.
     *
     * @return the y below the block
     */
    public static int draw(@NonNull GuiGraphics g, int x, int y, int w) {
        Font font = Minecraft.getInstance().font;
        PlayerHeritageData data = ClientHeritageDataState.get();
        @Nullable Heritage heritage = data.getSelectedHeritage();
        @Nullable HeritageVariant variant = data.getSelectedHeritageVariant();
        ConditionOrigin condition = data.getCondition();

        // The plaque under the portrait names one of the two; both are only worth a row when they differ.
        if (heritage != null && variant != null && !heritage.getDisplayName().equals(variant.getDisplayName())) {
            y = row(g, font, x, y, w, "heritage", heritage.getDisplayName());
        }
        if (condition != null) {
            // Named, not hidden: the character knows. A condition is a fact about them, like a scar.
            y = row(g, font, x, y, w, "condition",
                    Component.translatable(condition.condition().getTranslationKey()).getString()
                            + " (" + Component.translatable(condition.getTranslationKey()).getString() + ")");
        }
        // The Animagus record (heritage remake P6): the animal and its markings once known, the register, and how
        // far the ritual has come while it runs.
        var animagus = at.koopro.wizardsandbeasts.client.form.ClientAnimagus.get();
        if (!animagus.form().isEmpty()) {
            String coat = animagus.coat();
            boolean rings = at.koopro.wizardsandbeasts.animagus.ritual.AnimagusCoat.marked(coat);
            String plain = rings ? coat.substring(0, coat.lastIndexOf('_')) : coat;
            String described = at.koopro.wizardsandbeasts.animagus.registry.AnimagusRegister
                    .describe(animagus.form(), plain).getString();
            y = row(g, font, x, y, w, animagus.mishap() ? "animagus_mishap" : "animagus", described);
            if (rings) {
                y = row(g, font, x, y, w, "animagus_markings", Component.translatable(
                        "gui.wizards_and_beasts.character_sheet.identity.markings."
                                + coat.substring(coat.lastIndexOf('_') + 1)).getString());
            }
            if (animagus.unlocked()) {
                y = row(g, font, x, y, w, "animagus_register", Component.translatable(animagus.registered()
                        ? "gui.wizards_and_beasts.character_sheet.identity.registered"
                        : "gui.wizards_and_beasts.character_sheet.identity.unregistered").getString());
            }
        } else {
            String transformedInto = resolveAnimagus();
            if (!NONE.equals(transformedInto)) {
                y = row(g, font, x, y, w, "animagus", transformedInto);
            }
        }
        if (!"none".equals(animagus.stage())) {
            y = row(g, font, x, y, w, "animagus_ritual", Component.translatable(
                    "gui.wizards_and_beasts.character_sheet.identity.ritual." + animagus.stage()).getString());
        }

        for (HeritageTraits.Kind kind : HeritageTraits.Kind.values()) {
            java.util.List<HeritageTraits.Trait> traits = HeritageTraits.of(data, kind);
            if (traits.isEmpty()) {
                continue;
            }
            UiText.drawFit(g, font, S, Component.translatable(kind.getHeadingKey()), x, y, w, S.ink2());
            y += LINE_H;
            StringBuilder names = new StringBuilder();
            for (HeritageTraits.Trait trait : traits) {
                if (names.length() > 0) {
                    names.append(", ");
                }
                names.append(Component.translatable(trait.getNameKey()).getString());
            }
            y = UiText.drawWrapped(g, font, S, UiText.Role.BODY, Component.literal(names.toString()), x + 4, y, w - 4, 4);
            y += WizardsMetrics.SPACE_XS;
        }
        return y;
    }

    /** The house the Sorting Hat chose, from the player's synced HOUSE attachment; null until sorted. */
    public static @Nullable String houseName() {
        var player = Minecraft.getInstance().player;
        House house = player == null ? null : HouseService.houseOf(player);
        return house == null ? null : Component.translatable(house.nameKey()).getString();
    }

    /** The shape the player's Patronus takes; null until one has been cast. */
    public static @Nullable String patronusName() {
        String name = resolvePatronus();
        return NONE.equals(name) ? null : name;
    }

    // ── internals ───────────────────────────────────────────────────────────

    /** Label left, value right — the value dimmed when there is nothing to say. */
    private static int row(@NonNull GuiGraphics g, @NonNull Font font, int x, int y, int w,
                           @NonNull String key, @NonNull String value) {
        return Ui.statRow(g, font, S, x, y, w, Component.translatable(KEY + key), Component.literal(value),
                NONE.equals(value) ? S.ink3() : S.ink());
    }

    /** The patronus's animal by its entity name when the game has one, else its id tidied into words. */
    @NonNull
    private static String resolvePatronus() {
        String form = ClientSignatureSpellState.getPatronusForm();
        if (form == null || form.isEmpty()) {
            return NONE;
        }
        int colon = form.indexOf(':');
        String ns = colon >= 0 ? form.substring(0, colon) : "minecraft";
        String path = colon >= 0 ? form.substring(colon + 1) : form;
        String key = "entity." + ns + "." + path;
        return I18n.exists(key) ? I18n.get(key) : words(path);
    }

    /**
     * The Animagus form, only when the player is in one: the human form a player stands in the rest of the
     * time is not an Animagus form, and printing its id read as a fault.
     */
    @NonNull
    private static String resolveAnimagus() {
        String formId = ClientHeritageDataState.get().getActiveFormId();
        if (formId == null || formId.isEmpty() || !formId.startsWith("animagus_")) {
            return NONE;
        }
        return words(formId.substring("animagus_".length()));
    }

    private static String words(String id) {
        String spaced = id.replace('_', ' ');
        return spaced.isEmpty() ? NONE : Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }
}
