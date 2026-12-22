package at.koopro.wizardsandbeasts.client.gui.config;

import at.koopro.wizardsandbeasts.client.gui.widget.ThemedTextField;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * The words and the controls of the settings screen. A control writes to the live {@link ModConfigSpec.ConfigValue}
 * as it is used; only a dial waits for the hand to let go before the file is saved.
 *
 * <p>Buttons and dials draw nothing themselves. The screen is laid out in design pixels and scaled as one, so it draws
 * them, with everything else, in that pass; the widgets are there for the mouse, the keyboard and the narrator.
 */
public final class ConfigWidgets {

    /** The screens' own words. */
    static final String KEY = "gui.wizards_and_beasts.config.";
    /** NeoForge's convention for a config value's name; its line of explanation stands under {@code ….tooltip}. */
    private static final String VALUE_KEY = "wizards_and_beasts.configuration.";
    private static final int TICKS_PER_SECOND = 20;
    /** A range wider than this is written, not dialled: the dial has some seventy pixels to say it with. */
    private static final double WIDEST_DIAL = 100;

    private ConfigWidgets() {}

    // ── words ─────────────────────────────────────────────────────────────

    /** A setting's name; the key in plain words where the lang file has none. */
    static Component label(String key) {
        return I18n.exists(VALUE_KEY + key) ? Component.translatable(VALUE_KEY + key) : Component.literal(humanise(key));
    }

    /** What a setting does, in one line. */
    static Component line(String key) {
        return I18n.exists(VALUE_KEY + key + ".tooltip") ? Component.translatable(VALUE_KEY + key + ".tooltip") : Component.empty();
    }

    /** One choice of a setting that has a few. */
    static Component choice(String key, Enum<?> value) {
        String lang = VALUE_KEY + key + "." + value.name().toLowerCase(Locale.ROOT);
        return I18n.exists(lang) ? Component.translatable(lang) : Component.literal(humanise(value.name()));
    }

    static Component onOff(boolean on) {
        return Component.translatable(KEY + (on ? "on" : "off"));
    }

    /** A number with what it counts: "1.5x", "40%", "90 s". */
    static Component amount(SettingsChapter.Unit unit, Number value) {
        double v = value.doubleValue();
        return switch (unit) {
            case NONE -> Component.literal(plain(v));
            case TIMES -> Component.translatable(KEY + "unit.times", plain(v));
            case PERCENT -> Component.translatable(KEY + "unit.percent", plain(v));
            case SHARE -> Component.translatable(KEY + "unit.percent", plain(Math.round(v * 1000) / 10.0));
            case TICKS -> Component.translatable(KEY + "unit.seconds", plain(v / TICKS_PER_SECOND));
            case DAYS -> Component.translatable(KEY + (v == 1 ? "unit.day" : "unit.days"), plain(v));
            case BLOCKS -> Component.translatable(KEY + (v == 1 ? "unit.block" : "unit.blocks"), plain(v));
            case HEARTS -> Component.translatable(KEY + (v == 2 ? "unit.heart" : "unit.hearts"), plain(v / 2));
            case COINS -> Component.literal(CurrencyHelper.formatFromKnuts(value.longValue()));
            case GALLEONS -> Component.translatable(KEY + "unit.galleons", plain(v));
        };
    }

    private static String plain(double v) {
        return BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }

    /** Humanises a config key or enum constant: splits camelCase and underscores, title-cases words. */
    static String humanise(String key) {
        String spaced = key.replace('_', ' ')
                .replaceAll("([a-z0-9])([A-Z])", "$1 $2")
                .toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder(spaced.length());
        boolean wordStart = true;
        for (char c : spaced.toCharArray()) {
            out.append(wordStart && Character.isLetter(c) ? Character.toUpperCase(c) : c);
            wordStart = c == ' ';
        }
        return out.toString();
    }

    /** Centred text without the drop shadow vanilla always adds, which under ink on paper reads as a second copy. */
    static void drawCenteredNoShadow(@NonNull GuiGraphics graphics, @NonNull Font font,
                                     @NonNull String text, int centerX, int y, int color) {
        graphics.drawString(font, text, centerX - font.width(text) / 2, y, color, false);
    }

    // ── values ────────────────────────────────────────────────────────────

    static boolean changed(ModConfigSpec.ConfigValue<?> value) {
        return !Objects.equals(value.get(), value.getSpec().getDefault());
    }

    @SuppressWarnings("unchecked")
    static void reset(ModConfigSpec.ConfigValue<?> value) {
        persist((ModConfigSpec.ConfigValue<Object>) value, value.getSpec().getDefault());
    }

    static <T> void persist(ModConfigSpec.ConfigValue<T> value, T newValue) {
        value.set(newValue);
        value.save();
    }

    // ── controls ──────────────────────────────────────────────────────────

    /**
     * The control for one setting, unplaced; {@code null} for a list, which the screen only shows. {@code letGo} is told
     * of a value a dial has set and not yet saved.
     */
    @SuppressWarnings("unchecked")
    static @Nullable AbstractWidget control(SettingsChapter.Entry entry, ModConfigSpec.ConfigValue<?> value,
                                            java.util.function.Consumer<ModConfigSpec.ConfigValue<?>> letGo) {
        Object now = value.get();
        if (now instanceof Boolean) {
            ModConfigSpec.ConfigValue<Boolean> flag = (ModConfigSpec.ConfigValue<Boolean>) value;
            return new Spot(label(entry.key()), () -> persist(flag, !flag.get()));
        }
        if (now instanceof Enum<?>) {
            ModConfigSpec.ConfigValue<Enum<?>> choice = (ModConfigSpec.ConfigValue<Enum<?>>) value;
            return new Spot(label(entry.key()), () -> {
                Enum<?>[] all = choice.get().getDeclaringClass().getEnumConstants();
                persist(choice, all[(choice.get().ordinal() + 1) % all.length]);
            });
        }
        if (now instanceof Integer || now instanceof Double) {
            ModConfigSpec.ConfigValue<Number> number = (ModConfigSpec.ConfigValue<Number>) value;
            boolean whole = now instanceof Integer;
            ModConfigSpec.Range<?> range = value.getSpec().getRange();
            if (range != null) {
                double min = ((Number) range.getMin()).doubleValue();
                double max = ((Number) range.getMax()).doubleValue();
                if (max - min <= WIDEST_DIAL) {
                    double shipped = ((Number) value.getSpec().getDefault()).doubleValue();
                    return new Dial(entry, number, new DialScale(min, max, shipped, whole), whole, letGo);
                }
            }
            return numberField(entry, number, whole);
        }
        return now instanceof String ? textField(entry, (ModConfigSpec.ConfigValue<String>) value) : null;
    }

    private static EditBox numberField(SettingsChapter.Entry entry, ModConfigSpec.ConfigValue<Number> value, boolean whole) {
        EditBox box = new ThemedTextField(Minecraft.getInstance().font, 0, 0, 10, 10, label(entry.key()));
        box.setValue(plain(value.get().doubleValue()));
        box.setFilter(s -> s.isEmpty() || s.matches(whole ? "-?\\d*" : "-?\\d*\\.?\\d*"));
        box.setResponder(s -> {
            try {
                Number parsed = whole ? (Number) Integer.valueOf(s) : (Number) Double.valueOf(s);
                if (value.getSpec().test(parsed)) {
                    persist(value, parsed);
                }
            } catch (NumberFormatException ignored) {
                // Half-written ("", "-", "1."): the last whole number stands.
            }
        });
        return box;
    }

    private static EditBox textField(SettingsChapter.Entry entry, ModConfigSpec.ConfigValue<String> value) {
        EditBox box = new ThemedTextField(Minecraft.getInstance().font, 0, 0, 10, 10, label(entry.key()));
        box.setValue(value.get());
        box.setResponder(s -> {
            if (value.getSpec().test(s)) {
                persist(value, s);
            }
        });
        return box;
    }

    /** A place to press. The screen draws what is there. */
    static final class Spot extends AbstractButton {
        private final Runnable action;

        Spot(Component narration, Runnable action) {
            super(0, 0, 10, 10, narration);
            this.action = action;
        }

        @Override
        public void onPress(@NonNull InputWithModifiers input) {
            action.run();
        }

        @Override
        protected void renderContents(@NonNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            // Drawn by the screen, in its scaled pass.
        }

        @Override
        protected void updateWidgetNarration(@NonNull NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /** A groove with a tab on it. The screen draws both from {@link #position()}. */
    static final class Dial extends AbstractSliderButton {
        private final SettingsChapter.Entry entry;
        private final ModConfigSpec.ConfigValue<Number> number;
        private final DialScale scale;
        private final boolean whole;
        private final java.util.function.Consumer<ModConfigSpec.ConfigValue<?>> letGo;

        Dial(SettingsChapter.Entry entry, ModConfigSpec.ConfigValue<Number> number, DialScale scale, boolean whole,
             java.util.function.Consumer<ModConfigSpec.ConfigValue<?>> letGo) {
            super(0, 0, 10, 10, Component.empty(), scale.toDial(number.get().doubleValue()));
            this.entry = entry;
            this.number = number;
            this.scale = scale;
            this.whole = whole;
            this.letGo = letGo;
            updateMessage();
        }

        double position() {
            return value;
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable("options.generic_value", label(entry.key()), amount(entry.unit(), number.get())));
        }

        @Override
        protected void applyValue() {
            double picked = scale.fromDial(value);
            number.set(whole ? (Number) (int) Math.round(picked) : (Number) picked);
            letGo.accept(number);
        }

        @Override
        public void renderWidget(@NonNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            // Drawn by the screen, in its scaled pass.
        }
    }

    /** What a list setting shows in place of a control. */
    static Component listed(List<?> list) {
        return Component.translatable(KEY + "list_entries", list.size());
    }
}
