package at.koopro.wizardsandbeasts.client.map.ink;

import java.util.Arrays;

/** One value for every pixel of a page and of a margin around it: which side of a shore it is on, and how far from it. */
final class InkField {

    static final int FAR = 99;

    /** A yes or no for each square of the world's own grid, blocks or chunks. */
    interface Squares {
        boolean at(int x, int z);
    }

    private final int left;
    private final int top;
    private final int size;

    InkField(InkPage page, int margin) {
        left = page.left() - margin;
        top = page.top() - margin;
        size = InkPage.SIZE + 2 * margin;
    }

    int left() {
        return left;
    }

    int top() {
        return top;
    }

    int size() {
        return size;
    }

    /** Index of an absolute pixel, held inside the field. */
    int index(int x, int y) {
        return Math.clamp(y - top, 0, size - 1) * size + Math.clamp(x - left, 0, size - 1);
    }

    /** Which pixels lie inside a patch of squares once its corners are rubbed round. */
    boolean[] smooth(int scale, Squares squares) {
        int firstX = Math.floorDiv(left, scale) - 2;
        int firstZ = Math.floorDiv(top, scale) - 2;
        int across = size / scale + 6;
        boolean[] out = new boolean[size * size];
        float[] mask = new float[across * across];
        int inside = 0;
        for (int z = 0; z < across; z++) {
            for (int x = 0; x < across; x++) {
                if (squares.at(firstX + x, firstZ + z)) {
                    mask[z * across + x] = 1;
                    inside++;
                }
            }
        }
        if (inside == 0) {
            return out;
        }
        if (inside == mask.length) {
            Arrays.fill(out, true);
            return out;
        }
        float[][] taps = taps(scale);
        float[] rows = new float[across * size];
        for (int z = 0; z < across; z++) {
            for (int i = 0; i < size; i++) {
                int x = left + i;
                int from = z * across + Math.floorDiv(x, scale) - firstX - 2;
                float[] tap = taps[Math.floorMod(x, scale)];
                rows[z * size + i] = tap[0] * mask[from] + tap[1] * mask[from + 1] + tap[2] * mask[from + 2]
                        + tap[3] * mask[from + 3] + tap[4] * mask[from + 4];
            }
        }
        for (int j = 0; j < size; j++) {
            int y = top + j;
            int from = (Math.floorDiv(y, scale) - firstZ - 2) * size;
            float[] tap = taps[Math.floorMod(y, scale)];
            for (int i = 0; i < size; i++) {
                int at = from + i;
                out[j * size + i] = tap[0] * rows[at] + tap[1] * rows[at + size] + tap[2] * rows[at + 2 * size]
                        + tap[3] * rows[at + 3 * size] + tap[4] * rows[at + 4 * size] > 0.5F;
            }
        }
        return out;
    }

    private static float[][] taps(int scale) {
        float[][] taps = new float[scale][5];
        for (int phase = 0; phase < scale; phase++) {
            float sum = 0;
            for (int t = 0; t < 5; t++) {
                double off = t - 2 - ((phase + 0.5) / scale - 0.5);
                taps[phase][t] = (float) Math.exp(-off * off / (2 * 0.55 * 0.55));
                sum += taps[phase][t];
            }
            for (int t = 0; t < 5; t++) {
                taps[phase][t] /= sum;
            }
        }
        return taps;
    }

    /** Pixels to the nearest one that is (or is not) in the patch, up to {@link #FAR}. */
    int[] distance(boolean[] patch, boolean to) {
        // Three for a step and four for a diagonal one, which stays within a tenth of the true length.
        int[] d = new int[size * size];
        for (int i = 0; i < d.length; i++) {
            d[i] = patch[i] == to ? 0 : FAR * 3;
        }
        for (int j = 0; j < size; j++) {
            for (int i = 0; i < size; i++) {
                int at = j * size + i;
                int v = d[at];
                if (i > 0) {
                    v = Math.min(v, d[at - 1] + 3);
                }
                if (j > 0) {
                    v = Math.min(v, d[at - size] + 3);
                    if (i > 0) {
                        v = Math.min(v, d[at - size - 1] + 4);
                    }
                    if (i < size - 1) {
                        v = Math.min(v, d[at - size + 1] + 4);
                    }
                }
                d[at] = v;
            }
        }
        for (int j = size - 1; j >= 0; j--) {
            for (int i = size - 1; i >= 0; i--) {
                int at = j * size + i;
                int v = d[at];
                if (i < size - 1) {
                    v = Math.min(v, d[at + 1] + 3);
                }
                if (j < size - 1) {
                    v = Math.min(v, d[at + size] + 3);
                    if (i < size - 1) {
                        v = Math.min(v, d[at + size + 1] + 4);
                    }
                    if (i > 0) {
                        v = Math.min(v, d[at + size - 1] + 4);
                    }
                }
                d[at] = v;
            }
        }
        for (int i = 0; i < d.length; i++) {
            d[i] /= 3;
        }
        return d;
    }
}
