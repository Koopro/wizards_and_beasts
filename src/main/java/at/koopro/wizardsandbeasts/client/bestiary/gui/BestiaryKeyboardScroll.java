package at.koopro.wizardsandbeasts.client.bestiary.gui;

final class BestiaryKeyboardScroll {

    private BestiaryKeyboardScroll() {}

    static int page(int current, int pageCount, int direction) {
        int last = Math.max(0, pageCount - 1);
        int next = current + Integer.compare(direction, 0);
        return Math.max(0, Math.min(last, next));
    }

    static int offset(int current, int maximum, int direction, int step) {
        int delta = Integer.compare(direction, 0) * Math.max(1, step);
        return Math.max(0, Math.min(Math.max(0, maximum), current + delta));
    }

    static int visibleLines(int height, int lineHeight) {
        return lineHeight <= 0 ? 1 : Math.max(1, height / lineHeight);
    }
}