package at.koopro.wizardsandbeasts.client.currency.gui;

import at.koopro.wizardsandbeasts.client.gui.ui.Ui.Rect;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;

/**
 * Every rectangle on the Gringotts counter, from the screen size and the widths its labels need.
 *
 * <p>Native GUI pixels, never scaled: the screen this replaces scaled a 400x256 design by 0.72-1.35 while
 * its text stayed native, and at 720p its labels no longer fitted their buttons. Painting, widget bounds
 * and hit-tests all read this.
 *
 * <p>Two ledger pages on the bank's marble -- the <b>vault page</b> (coin rows: icon, name, vault count, purse
 * count; then the amount field, the coin it counts, deposit and withdraw, and what the vault holds afterwards)
 * and the <b>counter page</b> (changing coins, the Dragot board with its own amount field, the door to the
 * bank's business). Side by side from {@link #TWO_PAGE_MIN_CONTENT_W}; below it the pages share one rect
 * and two tabs choose between them.
 *
 * @param tabs empty in the two-page arrangement
 */
@NullMarked
public record GringottsLayout(Mode mode, Rect panel, Rect content, int titleY, int ruleY, List<Rect> tabs,
                              Rect vaultPage, Rect counterPage, Vault vault, Counter counter) {

    public enum Mode { TWO_PAGE, TABBED }

    /**
     * The vault page.
     *
     * @param rows       one per coin, galleon / sickle / knut, full page width
     * @param vaultRight right edge of the vault count column
     * @param coins      which coin the amount counts, in the rows' order
     * @param all        fills the amount with everything of that coin
     * @param afterY     the line saying what the vault holds afterwards
     */
    public record Vault(int headingY, int columnHeadY, List<Rect> rows,
                        int iconX, int nameX, int nameRight, int vaultRight, int walletRight,
                        int amountHeadY, Rect amount, List<Rect> coins, Rect all,
                        Rect deposit, Rect withdraw, int afterY) {}

    /** The counter page: the coin changes, the Dragot board, its amount and two trades, the business door. */
    public record Counter(int exchangeHeadY, Rect largest, Rect breakGalleon, Rect breakSickle, int ruleY,
                          int dragotHeadY, int boardY, Rect amount, int valueX,
                          Rect sell, Rect buy, Rect business) {}

    /** What the screen measured with its font. */
    public record Measure(int vaultColW, int walletColW, int tabW, int allW) {}

    static final int MARGIN = 8;
    static final int MAX_W = 460;
    /**
     * The sheet is as tall as its pages need and no taller: two pages side by side need 204, the tabbed
     * arrangement 224 (a tab row on top, and one page holding the longer column).
     */
    static final int MAX_H_TWO_PAGE = 204;
    static final int MAX_H_TABBED = 224;
    /** Marble shown round the pages: the frame's gold inlay sits 4-5px in. */
    static final int INSET = 10;
    static final int GUTTER = 8;
    static final int PAGE_PAD = 7;
    static final int TWO_PAGE_MIN_CONTENT_W = 360;
    public static final int BUTTON_H = 16;
    public static final int CHIP_H = 13;
    public static final int ROW_H = 17;
    /** A coin's item icon inside a chip's frame. */
    public static final int COIN_W = 20;
    static final int DRAGOT_FIELD_W = 48;
    static final int ICON = 16;

    public static GringottsLayout of(int screenW, int screenH, Measure m) {
        int pw = Math.min(MAX_W, screenW - 2 * MARGIN);
        Mode mode = pw - 2 * INSET >= TWO_PAGE_MIN_CONTENT_W ? Mode.TWO_PAGE : Mode.TABBED;
        int ph = Math.min(mode == Mode.TWO_PAGE ? MAX_H_TWO_PAGE : MAX_H_TABBED, screenH - 2 * MARGIN);
        Rect panel = new Rect((screenW - pw) / 2, (screenH - ph) / 2, pw, ph);
        Rect content = panel.inset(INSET);
        int titleY = content.y() + 3;
        int ruleY = titleY + 12;
        int bodyTop = ruleY + 5;

        List<Rect> tabs = new ArrayList<>(2);
        Rect vaultPage;
        Rect counterPage;
        if (mode == Mode.TWO_PAGE) {
            int vaultW = clamp(Math.round((content.w() - GUTTER) * 0.55f), 190, 230);
            vaultPage = new Rect(content.x(), bodyTop, vaultW, content.bottom() - bodyTop);
            counterPage = new Rect(vaultPage.right() + GUTTER, bodyTop, content.right() - vaultPage.right() - GUTTER,
                    content.bottom() - bodyTop);
        } else {
            int tabY = bodyTop;
            tabs.add(new Rect(content.x(), tabY, m.tabW(), CHIP_H));
            tabs.add(new Rect(content.x() + m.tabW() + 2, tabY, m.tabW(), CHIP_H));
            int pageTop = tabY + CHIP_H + 3;
            vaultPage = new Rect(content.x(), pageTop, content.w(), content.bottom() - pageTop);
            counterPage = vaultPage;
        }
        return new GringottsLayout(mode, panel, content, titleY, ruleY, List.copyOf(tabs), vaultPage, counterPage,
                vault(vaultPage.inset(PAGE_PAD), m), counter(counterPage.inset(PAGE_PAD)));
    }

    private static Vault vault(Rect in, Measure m) {
        int headingY = in.y();
        int columnHeadY = headingY + 11;
        int walletRight = in.right();
        int vaultRight = walletRight - m.walletColW() - 10;
        int iconX = in.x();
        int nameX = iconX + ICON + 4;
        int nameRight = vaultRight - m.vaultColW() - 4;

        List<Rect> rows = new ArrayList<>(3);
        int rowTop = columnHeadY + 11;
        for (int i = 0; i < 3; i++) {
            rows.add(new Rect(in.x(), rowTop + i * ROW_H, in.w(), ROW_H));
        }
        int amountHeadY = rowTop + 3 * ROW_H + 6;
        int amountY = amountHeadY + 11;
        Rect all = new Rect(in.right() - m.allW(), amountY, m.allW(), BUTTON_H);
        List<Rect> coins = new ArrayList<>(3);
        int coinsLeft = all.x() - 4 - 3 * COIN_W - 2 * 2;
        for (int i = 0; i < 3; i++) {
            coins.add(new Rect(coinsLeft + i * (COIN_W + 2), amountY, COIN_W, BUTTON_H));
        }
        Rect amount = new Rect(in.x(), amountY, coinsLeft - 4 - in.x(), BUTTON_H);
        int goY = amountY + BUTTON_H + 5;
        int half = (in.w() - 4) / 2;
        return new Vault(headingY, columnHeadY, List.copyOf(rows), iconX, nameX, nameRight, vaultRight, walletRight,
                amountHeadY, amount, List.copyOf(coins), all,
                new Rect(in.x(), goY, half, BUTTON_H), new Rect(in.right() - half, goY, half, BUTTON_H),
                goY + BUTTON_H + 5);
    }

    private static Counter counter(Rect in) {
        int half = (in.w() - 4) / 2;
        int exchangeHeadY = in.y();
        Rect largest = new Rect(in.x(), exchangeHeadY + 11, in.w(), BUTTON_H);
        int breakY = largest.bottom() + 3;
        int ruleY = breakY + BUTTON_H + 4;
        int dragotHeadY = ruleY + 7;
        int boardY = dragotHeadY + 13;
        Rect amount = new Rect(in.x(), boardY + 11, DRAGOT_FIELD_W, BUTTON_H);
        int tradeY = amount.bottom() + 3;
        return new Counter(exchangeHeadY, largest,
                new Rect(in.x(), breakY, half, BUTTON_H), new Rect(in.right() - half, breakY, half, BUTTON_H),
                ruleY, dragotHeadY, boardY, amount, amount.right() + 5,
                new Rect(in.x(), tradeY, half, BUTTON_H), new Rect(in.right() - half, tradeY, half, BUTTON_H),
                new Rect(in.x(), in.bottom() - BUTTON_H, in.w(), BUTTON_H));
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
