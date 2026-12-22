package at.koopro.wizardsandbeasts.client.currency.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.currency.state.ClientDragotQuoteState;
import at.koopro.wizardsandbeasts.client.currency.state.ClientVaultDataState;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette.GuiSkin;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui.Rect;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.ui.UiTooltips;
import at.koopro.wizardsandbeasts.client.gui.util.UiContrast;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedChip;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedTextField;
import at.koopro.wizardsandbeasts.client.heritage.state.ClientHeritageDataState;
import at.koopro.wizardsandbeasts.currency.dragot.DragotRates;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.currency.vault.PlayerVaultData;
import at.koopro.wizardsandbeasts.network.currency.VaultActionC2SPayload;
import at.koopro.wizardsandbeasts.network.currency.VaultActionC2SPayload.Action;
import at.koopro.wizardsandbeasts.registry.CurrencyItemRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * The counter at Gringotts: the bank's white marble round two ledger pages.
 *
 * <p>The <b>vault page</b> is the account. Each coin is a row: its item icon, its name, what the vault holds and
 * what the wallet holds. Below them the player writes how many, picks the coin, and deposits or withdraws; a
 * line says what the vault will hold afterwards (for the button under the pointer, a deposit otherwise).
 *
 * <p>The <b>counter page</b> is everything else the goblins do at the desk: changing the vault's coins into
 * the largest ones or breaking one, the Dragot rate with its drift, Dragot trades of a written amount with what
 * they come to, and the door to the bank's wider business.
 *
 * <p>Every rectangle comes from {@link GringottsLayout}, in native pixels; below 360px of content the two
 * pages become tabs. Controls that cannot do anything right now are greyed from the synced vault and the
 * player's inventory -- the server still checks every action itself. Art from {@code tools/gui_chrome.py}
 * ({@code artefact/gringotts/}, {@code sprites/gringotts/}).
 *
 * <p>Replaced 2026-10-22: a scaled 400x256 ledger sheet with fifteen buttons in fixed design widths, whose
 * labels and arrows no longer fitted at 720p, and which was rebuilt from scratch on every vault sync.
 * Reworked 2026-12-22: written amounts instead of an arrow pair per coin and a 1 / 10 / 64 / All picker.
 */
public class GringottsScreen extends Screen {

    /** Inks and seal of the goblins' ledger; the page material is this screen's own. */
    private static final GuiSkin SKIN = GuiSkin.GOBLIN_LEDGER;
    private static final UiSurface S = UiSurface.of(SKIN);
    private static final String BUTTONS = "gringotts";
    private static final String KEY = "gui.wizards_and_beasts.gringotts.";
    private static final Identifier MARBLE = art("marble");
    private static final Identifier LEDGER = art("ledger");

    /** The ledger stock, for clamping inks onto it (gui_chrome.py LEDGER). */
    private static final int PAPER = 0xFFEFE4C6;
    private static final int INK = SKIN.ink();
    private static final int INK_2 = SKIN.muted();
    private static final int HEADING = UiContrast.readableOn(0x6A1E1A, PAPER, UiContrast.AA_TEXT);
    /** The bronze lintel the bank's name is set in, and its gilt lettering. */
    private static final int BRONZE = 0xFF8C5A2B;
    private static final int BRONZE_LIGHT = 0xFFC08A4A;
    private static final int BRONZE_DARK = 0xFF5A3818;
    private static final int GILT = 0xFFEBC874;
    /** The account book's red margin rule, and the counter's slab of grey-veined marble over its page. */
    private static final int MARGIN = 0xFFC86A6A;
    private static final int SLAB = 0x38766E5E;
    /** The ledger's blue ruling, under each coin row. */
    private static final int RULING = 0x709FB2C4;
    private static final int BUTTON_INK = 0xFF2A1512;
    private static final int BUTTON_INK_OFF = 0xFF7A6A55;
    private static final int MAX_AMOUNT = VaultActionC2SPayload.MAX_TRANSACTION_AMOUNT;
    private static final Pattern DIGITS = Pattern.compile("\\d*");

    private enum Coin {
        GALLEON("galleon", 0xD4AF37, Action.DEPOSIT_GALLEON, Action.WITHDRAW_GALLEON),
        SICKLE("sickle", 0x8A8A8A, Action.DEPOSIT_SICKLE, Action.WITHDRAW_SICKLE),
        KNUT("knut", 0xCD7F32, Action.DEPOSIT_KNUT, Action.WITHDRAW_KNUT);

        final String key;
        final int ink;
        final Action deposit;
        final Action withdraw;

        Coin(String key, int hue, Action deposit, Action withdraw) {
            this.key = key;
            this.ink = UiContrast.readableOn(hue, PAPER, UiContrast.AA_TEXT);
            this.deposit = deposit;
            this.withdraw = withdraw;
        }

        Item item() {
            return switch (this) {
                case GALLEON -> CurrencyItemRegistry.GALLEON.get();
                case SICKLE -> CurrencyItemRegistry.SICKLE.get();
                case KNUT -> CurrencyItemRegistry.KNUT.get();
            };
        }

        Component plural() {
            return Component.translatable(KEY + "coin." + key);
        }

        Component name(long amount) {
            return amount == 1 ? Component.translatable(KEY + "coin." + key + ".one") : plural();
        }
    }

    private GringottsLayout layout;
    /** What the player wrote and picked. Kept here, not in the widgets, so a resize does not lose it. */
    private String amountText = "1";
    private String dragotText = "1";
    private Coin coin = Coin.GALLEON;
    private boolean counterTab = false;

    private final List<AbstractWidget> vaultWidgets = new ArrayList<>();
    private final List<AbstractWidget> counterWidgets = new ArrayList<>();
    private @Nullable ThemedTextField amountField;
    private @Nullable ThemedButton all;
    private @Nullable ThemedButton deposit;
    private @Nullable ThemedButton withdraw;
    private @Nullable ThemedButton largest;
    private @Nullable ThemedButton breakGalleon;
    private @Nullable ThemedButton breakSickle;
    private @Nullable ThemedButton sell;
    private @Nullable ThemedButton buy;

    public GringottsScreen() {
        super(Component.translatable(KEY + "title"));
    }

    private static Identifier art(String name) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/gui/artefact/gringotts/" + name + ".png");
    }

    // ── widgets ───────────────────────────────────────────────────────────

    @Override
    protected void init() {
        super.init();
        int countW = font.width("99,999");
        layout = GringottsLayout.of(width, height, new GringottsLayout.Measure(
                Math.max(countW, font.width(Component.translatable(KEY + "vault"))),
                Math.max(countW, font.width(Component.translatable(KEY + "wallet"))),
                Math.max(ThemedChip.widthFor(font, Component.translatable(KEY + "tab.vault")),
                        ThemedChip.widthFor(font, Component.translatable(KEY + "tab.counter"))) + 8,
                font.width(Component.translatable(KEY + "amount.all")) + 14));

        vaultWidgets.clear();
        counterWidgets.clear();

        if (layout.mode() == GringottsLayout.Mode.TABBED) {
            Rect a = layout.tabs().get(0);
            Rect b = layout.tabs().get(1);
            addRenderableWidget(ThemedChip.skinned(a.x(), a.y(), a.w(), a.h(), Component.translatable(KEY + "tab.vault"),
                    () -> setTab(false), () -> !counterTab, BUTTONS, BUTTON_INK, BUTTON_INK_OFF));
            addRenderableWidget(ThemedChip.skinned(b.x(), b.y(), b.w(), b.h(), Component.translatable(KEY + "tab.counter"),
                    () -> setTab(true), () -> counterTab, BUTTONS, BUTTON_INK, BUTTON_INK_OFF));
        }

        GringottsLayout.Vault v = layout.vault();
        amountField = numberField(v.amount(), Component.translatable(KEY + "amount.head"), amountText,
                text -> amountText = text);
        vaultWidgets.add(amountField);
        for (Coin c : Coin.values()) {
            Rect r = v.coins().get(c.ordinal());
            // The coin itself is painted over the chip; its name is the tooltip, which is also narrated.
            ThemedChip chip = ThemedChip.skinned(r.x(), r.y(), r.w(), r.h(), Component.empty(),
                    () -> pick(c), () -> coin == c, BUTTONS, BUTTON_INK, BUTTON_INK_OFF);
            chip.setTooltip(Tooltip.create(c.plural()));
            vaultWidgets.add(addRenderableWidget(chip));
        }
        all = vault(button(v.all(), Component.translatable(KEY + "amount.all"), this::fillAll));
        all.setTooltip(Tooltip.create(Component.translatable(KEY + "amount.all.tip")));
        deposit = vault(button(v.deposit(), Component.translatable(KEY + "deposit"),
                () -> send(coin.deposit, number(amountText))));
        withdraw = vault(button(v.withdraw(), Component.translatable(KEY + "withdraw"),
                () -> send(coin.withdraw, number(amountText))));

        GringottsLayout.Counter c = layout.counter();
        largest = counter(button(c.largest(), Component.translatable(KEY + "exchange.largest"),
                () -> send(Action.EXCHANGE_TO_LARGEST, 1)));
        largest.setTooltip(Tooltip.create(Component.translatable(KEY + "exchange.largest.tip",
                CurrencyHelper.KNUTS_PER_SICKLE, CurrencyHelper.SICKLES_PER_GALLEON)));
        breakGalleon = breakButton(c.breakGalleon(), "galleon_to_sickles", Action.EXCHANGE_GALLEON_TO_SICKLES,
                CurrencyHelper.SICKLES_PER_GALLEON);
        breakSickle = breakButton(c.breakSickle(), "sickle_to_knuts", Action.EXCHANGE_SICKLE_TO_KNUTS,
                CurrencyHelper.KNUTS_PER_SICKLE);
        ThemedTextField dragotField = numberField(c.amount(), Component.translatable(KEY + "dragot.amount"), dragotText,
                text -> dragotText = text);
        counterWidgets.add(dragotField);
        sell = counter(button(c.sell(), Component.translatable(KEY + "dragot.sell"),
                () -> send(Action.SELL_DRAGOTS, number(dragotText))));
        buy = counter(button(c.buy(), Component.translatable(KEY + "dragot.buy"),
                () -> send(Action.BUY_DRAGOTS, number(dragotText))));
        ThemedButton business = counter(button(c.business(), Component.translatable(KEY + "business"),
                () -> at.koopro.wizardsandbeasts.client.location.LocationScreen.request(
                        Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "gringotts"))));
        business.setTooltip(Tooltip.create(Component.translatable(KEY + "business.tip")));

        applyTab();
        refresh();
    }

    private ThemedButton button(Rect r, Component label, Runnable action) {
        return addRenderableWidget(ThemedButton.skinned(r.x(), r.y(), r.w(), r.h(), label, action, BUTTONS, null, 0,
                BUTTON_INK, BUTTON_INK_OFF));
    }

    private ThemedButton vault(ThemedButton b) {
        vaultWidgets.add(b);
        return b;
    }

    private ThemedButton counter(ThemedButton b) {
        counterWidgets.add(b);
        return b;
    }

    /** "Break 1 Galleon", or the short "1G → 17S" where the page is too narrow for the words. */
    private ThemedButton breakButton(Rect r, String key, Action action, int ratio) {
        Component words = Component.translatable(KEY + "exchange." + key + ".words");
        Component label = font.width(words) <= r.w() - 12 ? words : Component.translatable(KEY + "exchange." + key, ratio);
        ThemedButton b = counter(button(r, label, () -> send(action, 1)));
        b.setTooltip(Tooltip.create(Component.translatable(KEY + "exchange." + key + ".tip", ratio)));
        return b;
    }

    /** A field that takes digits only, up to the server's own limit for one action. */
    private ThemedTextField numberField(Rect r, Component narration, String initial, Consumer<String> onEdit) {
        ThemedTextField field = new ThemedTextField(font, r.x(), r.y(), r.w(), r.h(), narration).skin(SKIN);
        field.setMaxLength(Integer.toString(MAX_AMOUNT).length());
        field.setFilter(text -> DIGITS.matcher(text).matches());
        field.setValue(initial);
        field.setResponder(onEdit);
        return addRenderableWidget(field);
    }

    private void setTab(boolean counter) {
        counterTab = counter;
        applyTab();
    }

    /** In the tabbed arrangement only the chosen page's controls exist on screen. */
    private void applyTab() {
        boolean tabbed = layout.mode() == GringottsLayout.Mode.TABBED;
        for (var w : vaultWidgets) {
            w.visible = !tabbed || !counterTab;
        }
        for (var w : counterWidgets) {
            w.visible = !tabbed || counterTab;
        }
    }

    // ── actions ───────────────────────────────────────────────────────────

    /** What a field says, capped as the server caps it; 0 for an empty one. */
    private static int number(String text) {
        return text.isEmpty() ? 0 : Math.min(MAX_AMOUNT, Integer.parseInt(text));
    }

    private void pick(Coin picked) {
        coin = picked;
        refresh();
    }

    /** Writes in everything of the chosen coin: what the wallet carries, or with an empty wallet what the vault holds. */
    private void fillAll() {
        long have = wallet(coin) > 0 ? wallet(coin) : vaultCount(ClientVaultDataState.get(), coin);
        if (amountField != null) {
            amountField.setValue(Long.toString(Math.min(MAX_AMOUNT, have)));
        }
        refresh();
    }

    /** The vault as it would stand after the written amount is moved, worked out by the server's own rules. */
    private PlayerVaultData after(boolean withdrawing) {
        PlayerVaultData result = ClientVaultDataState.get().copy();
        int n = number(amountText);
        if (withdrawing) {
            switch (coin) {
                case GALLEON -> result.withdrawGalleons(Math.min(n, result.getGalleons()));
                case SICKLE -> result.withdrawSmartSickles(n);
                case KNUT -> result.withdrawSmartKnuts(n);
            }
        } else {
            long moved = Math.min(n, wallet(coin));
            switch (coin) {
                case GALLEON -> result.depositGalleons(moved);
                case SICKLE -> result.depositSickles(moved);
                case KNUT -> result.depositKnuts(moved);
            }
        }
        return result;
    }

    /** The commission this customer pays, as the server charges it: a goblin's own rate for a goblin. */
    private static float fee() {
        return ClientHeritageDataState.get().hasTrait("goblin_property") ? DragotRates.GOBLIN_FEE : DragotRates.GRINGOTTS_FEE;
    }

    private void send(Action action, int n) {
        ClientPacketDistributor.sendToServer(new VaultActionC2SPayload(action.ordinal(), n));
    }

    @Override
    public void tick() {
        super.tick();
        refresh();
    }

    /**
     * Greys what cannot act, from the synced vault and the inventory. Mirrors the server's own checks (a Knut
     * withdrawal may break larger coins; an exchange works inside the vault); the server still decides.
     */
    private void refresh() {
        if (all == null || deposit == null || withdraw == null || largest == null || breakGalleon == null
                || breakSickle == null || sell == null || buy == null) {
            return;
        }
        PlayerVaultData vault = ClientVaultDataState.get();
        int n = number(amountText);
        all.active = wallet(coin) > 0 || vaultCount(vault, coin) > 0;
        deposit.active = n > 0 && wallet(coin) > 0;
        withdraw.active = n > 0 && switch (coin) {
            case GALLEON -> vault.getGalleons() > 0;
            case SICKLE -> vault.getSickles() > 0 || vault.getGalleons() > 0;
            case KNUT -> vault.getTotalInKnuts() > 0;
        };
        largest.active = vault.getKnuts() >= CurrencyHelper.KNUTS_PER_SICKLE
                || vault.getSickles() >= CurrencyHelper.SICKLES_PER_GALLEON;
        breakGalleon.active = vault.getGalleons() >= 1;
        breakSickle.active = vault.getSickles() >= 1;
        int dragots = number(dragotText);
        boolean trade = ClientDragotQuoteState.hasQuote() && dragots > 0;
        sell.active = trade && ClientDragotQuoteState.purse() >= dragots;
        buy.active = trade && vault.canAfford(
                DragotRates.knutsToBuyDragots(dragots, ClientDragotQuoteState.rate(), fee()));
    }

    // ── painting ──────────────────────────────────────────────────────────

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderMenuBackground(g);
        Rect p = layout.panel();
        McStylePanel.drawNineSliceTiled(g, MARBLE, p.x(), p.y(), p.w(), p.h(),
                WizardsMetrics.PANEL_SPRITE_SIZE, WizardsMetrics.PANEL_SPRITE_BORDER);
        renderTitle(g);

        boolean tabbed = layout.mode() == GringottsLayout.Mode.TABBED;
        if (!tabbed || !counterTab) {
            page(g, layout.vaultPage());
            renderVault(g, mouseX, mouseY);
        }
        if (!tabbed || counterTab) {
            if (!tabbed) {
                page(g, layout.counterPage());
                Rect cp = layout.counterPage().inset(3);
                g.fill(cp.x(), cp.y(), cp.right(), cp.bottom(), SLAB);
            }
            renderCounter(g);
        }
        super.render(g, mouseX, mouseY, partialTick);
        if (!tabbed || !counterTab) {
            for (Coin c : Coin.values()) {
                Rect r = layout.vault().coins().get(c.ordinal());
                g.renderItem(new ItemStack(c.item()), r.x() + (r.w() - 16) / 2, r.y() + (r.h() - 16) / 2);
            }
        }
    }

    /**
     * The bank's name in gilt on a burnished bronze lintel (GUI redesign C, 2026-12-15), after the bank's
     * "burnished bronze" doors (CANON, PS ch.5); the goblins' seal at its end.
     */
    private void renderTitle(GuiGraphics g) {
        Rect c = layout.content();
        int top = layout.titleY() - 5;
        int bottom = layout.ruleY() + 3;
        g.fill(c.x(), top, c.right(), bottom, BRONZE);
        g.fill(c.x(), top, c.right(), top + 1, BRONZE_LIGHT);
        g.fill(c.x(), bottom - 1, c.right(), bottom, BRONZE_DARK);
        UiText.drawCentered(g, font, S, Component.literal(title.getString().toUpperCase(Locale.ROOT)),
                c.x() + c.w() / 2, layout.titleY() + 1, GILT);
        McStylePanel.drawSkinSeal(g, SKIN, c.right() - McStylePanel.SEAL_SIZE - 2, layout.titleY() - 4);
    }

    private static void page(GuiGraphics g, Rect r) {
        McStylePanel.drawNineSliceTiled(g, LEDGER, r.x(), r.y(), r.w(), r.h(),
                WizardsMetrics.PANEL_SPRITE_SIZE, WizardsMetrics.PANEL_SPRITE_BORDER);
    }

    private void renderVault(GuiGraphics g, int mouseX, int mouseY) {
        GringottsLayout.Vault v = layout.vault();
        PlayerVaultData vault = ClientVaultDataState.get();
        Rect first = v.rows().get(0);

        g.drawString(font, Component.translatable(KEY + "vault_no", vaultNumber()), first.x(), v.headingY(), HEADING, false);
        // The account book's double red margin, between the coins' icons and their names.
        int marginX = v.nameX() - 4;
        Rect lastRow = v.rows().get(v.rows().size() - 1);
        g.fill(marginX, first.y() - 2, marginX + 1, lastRow.bottom(), MARGIN);
        g.fill(marginX + 2, first.y() - 2, marginX + 3, lastRow.bottom(), MARGIN);
        UiText.drawRight(g, font, S, Component.translatable(KEY + "vault"), v.vaultRight(), v.columnHeadY(), HEADING);
        UiText.drawRight(g, font, S, Component.translatable(KEY + "wallet"), v.walletRight(), v.columnHeadY(), HEADING);

        Coin[] coins = Coin.values();
        for (int i = 0; i < coins.length; i++) {
            Coin c = coins[i];
            Rect row = v.rows().get(i);
            int textY = row.y() + (row.h() - font.lineHeight) / 2 + 1;
            g.fill(row.x(), row.bottom() - 1, row.right(), row.bottom(), RULING);
            g.renderItem(new ItemStack(c.item()), v.iconX(), row.y() + (row.h() - 16) / 2);

            int nameRoom = v.nameRight() - v.nameX();
            String name = c.plural().getString();
            if (font.width(name) > nameRoom) {
                name = Component.translatable(KEY + "coin." + c.key + ".short").getString();
            }
            g.drawString(font, name, v.nameX(), textY, c.ink, false);
            long inVault = vaultCount(vault, c);
            long inWallet = wallet(c);
            UiText.drawRight(g, font, S, Component.literal(count(inVault)), v.vaultRight(), textY,
                    inVault > 0 ? INK : INK_2);
            UiText.drawRight(g, font, S, Component.literal(count(inWallet)), v.walletRight(), textY,
                    inWallet > 0 ? INK : INK_2);

            if (new Rect(row.x(), row.y(), v.nameRight() - row.x(), row.h()).contains(mouseX, mouseY)) {
                UiTooltips.show(g, font, c.plural(), List.of(
                        Component.translatable(KEY + "row.tip", count(inVault), count(inWallet))), mouseX, mouseY);
            }
        }

        // What each column comes to, under the pointer on its heading.
        int wg = wallet(Coin.GALLEON);
        int ws = wallet(Coin.SICKLE);
        int wk = wallet(Coin.KNUT);
        totalTip(g, v.vaultRight(), v.columnHeadY(), Component.translatable(KEY + "vault"),
                CurrencyHelper.formatCurrency(vault.getGalleons(), vault.getSickles(), vault.getKnuts()),
                vault.getTotalInKnuts(), mouseX, mouseY);
        totalTip(g, v.walletRight(), v.columnHeadY(), Component.translatable(KEY + "wallet"),
                CurrencyHelper.formatCurrency(wg, ws, wk), CurrencyHelper.toKnuts(wg, ws, wk), mouseX, mouseY);

        g.drawString(font, Component.translatable(KEY + "amount.head"), first.x(), v.amountHeadY(), HEADING, false);
        if (number(amountText) > 0) {
            boolean withdrawing = withdraw != null && withdraw.isHoveredOrFocused()
                    || deposit != null && !deposit.active && withdraw != null && withdraw.active;
            long left = vaultCount(after(withdrawing), coin);
            Component line = Component.translatable(KEY + "after", count(left), coin.name(left));
            g.drawString(font, UiText.fit(font, line.getString(), first.w()), first.x(), v.afterY(), INK_2, false);
        }
    }

    private void totalTip(GuiGraphics g, int right, int y, Component label, String value, long knuts,
                          int mouseX, int mouseY) {
        int w = font.width(label);
        if (new Rect(right - w, y - 1, w, 11).contains(mouseX, mouseY)) {
            UiTooltips.show(g, font, Component.literal(value), List.of(
                    Component.translatable(KEY + "total.tip", count(knuts))), mouseX, mouseY);
        }
    }

    private void renderCounter(GuiGraphics g) {
        GringottsLayout.Counter c = layout.counter();
        Rect in = layout.counterPage().inset(7);
        g.drawString(font, Component.translatable(KEY + "exchange_head"), in.x(), c.exchangeHeadY(), HEADING, false);

        g.fill(in.x(), c.ruleY(), in.right(), c.ruleY() + 1, INK_2);
        g.renderItem(new ItemStack(CurrencyItemRegistry.DRAGOT.get()), in.x(), c.dragotHeadY() - 4);
        g.drawString(font, Component.translatable(KEY + "dragot.head"), in.x() + 20, c.dragotHeadY(), HEADING, false);
        if (!ClientDragotQuoteState.hasQuote()) {
            UiText.drawWrapped(g, font, S, UiText.Role.LABEL, Component.translatable(KEY + "dragot.none"),
                    in.x(), c.boardY(), in.w(), 2);
            return;
        }
        Component rate = Component.translatable(KEY + "dragot.rate",
                String.format(Locale.ROOT, "%.3f", ClientDragotQuoteState.rate()));
        g.drawString(font, rate, in.x(), c.boardY(), INK, false);
        float drift = ClientDragotQuoteState.drift();
        // The rate's move against the bank's standing rate: an arrow and a sign as well as a colour.
        Component move = Component.literal((drift >= 0 ? "▲ " : "▼ ")
                + String.format(Locale.ROOT, "%+.1f%%", drift));
        int chipX = in.right() - Ui.chipWidth(font, move);
        if (chipX > in.x() + font.width(rate) + 4) {
            Ui.chip(g, font, S, chipX, c.boardY() - 2, move, drift >= 0 ? Ui.Tone.GOOD : Ui.Tone.BAD);
        }
        UiText.drawRight(g, font, S, Component.translatable(KEY + "dragot.purse", ClientDragotQuoteState.purse()),
                in.right(), c.dragotHeadY(), INK_2);

        // What the written Dragots fetch, after the bank's commission; what they cost while Buy is pointed at.
        int n = number(dragotText);
        if (n > 0) {
            boolean buying = buy != null && buy.isHoveredOrFocused();
            float rateNow = ClientDragotQuoteState.rate();
            long knuts = buying ? DragotRates.knutsToBuyDragots(n, rateNow, fee()) : DragotRates.dragotsToKnuts(n, rateNow, fee());
            Component value = Component.translatable(KEY + (buying ? "dragot.cost" : "dragot.fetch"),
                    // "12 S", not "12S": next to a figure the font's S reads as a 5.
                    CurrencyHelper.formatFromKnuts(knuts).replaceAll("([GSK])", " $1"));
            g.drawString(font, UiText.fit(font, value.getString(), in.right() - c.valueX()), c.valueX(),
                    c.amount().y() + (c.amount().h() - font.lineHeight) / 2 + 1, INK_2, false);
        }
    }

    // ── data ──────────────────────────────────────────────────────────────

    /**
     * The vault's number, four digits fixed by the player's id: every account at Gringotts has one (Harry's is
     * 687, CANON, PS ch.5). The game keeps no number of its own, so this one is derived, not stored.
     */
    private static String vaultNumber() {
        var player = Minecraft.getInstance().player;
        int n = player == null ? 0 : Math.floorMod(player.getUUID().hashCode(), 9000) + 100;
        return String.valueOf(n);
    }

    private static @Nullable Inventory inventory() {
        return Minecraft.getInstance().player == null ? null : Minecraft.getInstance().player.getInventory();
    }

    private static int wallet(Coin coin) {
        Inventory inv = inventory();
        return inv == null ? 0 : CurrencyHelper.countItem(inv, coin.item());
    }

    private static long vaultCount(PlayerVaultData vault, Coin coin) {
        return switch (coin) {
            case GALLEON -> vault.getGalleons();
            case SICKLE -> vault.getSickles();
            case KNUT -> vault.getKnuts();
        };
    }

    private static String count(long n) {
        return String.format(Locale.ROOT, "%,d", n);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
