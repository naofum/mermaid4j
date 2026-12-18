/*
 * Copyright 2026 Naofumi Fukue
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.naofum.mermaid4j.internal.ascii;

import io.github.naofum.mermaid4j.AsciiCharset;

import java.util.ArrayList;
import java.util.List;

/**
 * 等幅セルのグリッドに文字と罫線を描くキャンバス。
 *
 * <p>行末の空白は出力時に取り除く。全角文字は 2 セルを占有し、罫線は接続方向のビットを
 * 合成して交差・分岐の文字へ変換する。文字が置かれたセルへ後から引いた罫線は文字を壊さない。</p>
 */
public final class TextCanvas {

    static final int L = 1;
    static final int R = 2;
    static final int U = 4;
    static final int D = 8;

    enum LineStyle {
        SOLID,
        DOTTED,
        THICK
    }

    private enum Kind {
        EMPTY,
        TEXT,
        CONT,
        LINE
    }

    private static final class Cell {
        final Kind kind;
        final String text;
        final int width;
        final int mask;
        final LineStyle style;

        private Cell(Kind kind, String text, int width, int mask, LineStyle style) {
            this.kind = kind;
            this.text = text;
            this.width = width;
            this.mask = mask;
            this.style = style;
        }
    }

    private static final Cell EMPTY = new Cell(Kind.EMPTY, null, 0, 0, null);
    private static final Cell CONT = new Cell(Kind.CONT, null, 0, 0, null);

    private final AsciiCharset charset;
    private final List<List<Cell>> rows = new ArrayList<>();

    public TextCanvas(AsciiCharset charset) {
        this.charset = charset;
    }

    private void ensure(int x, int y) {
        if (x < 0 || y < 0) {
            throw new IllegalArgumentException("Negative canvas coordinate: " + x + "," + y);
        }
        while (rows.size() <= y) {
            rows.add(new ArrayList<>());
        }
        List<Cell> row = rows.get(y);
        while (row.size() <= x) {
            row.add(EMPTY);
        }
    }

    private Cell get(int x, int y) {
        if (y < 0 || y >= rows.size()) {
            return EMPTY;
        }
        List<Cell> row = rows.get(y);
        if (x < 0 || x >= row.size()) {
            return EMPTY;
        }
        return row.get(x);
    }

    private void set(int x, int y, Cell cell) {
        ensure(x, y);
        rows.get(y).set(x, cell);
    }

    private void clearCell(int x, int y) {
        if (x < 0 || y < 0) {
            return;
        }
        Cell cell = get(x, y);
        if (cell.kind == Kind.EMPTY) {
            return;
        }
        if (cell.kind == Kind.CONT) {
            set(x, y, EMPTY);
            Cell lead = get(x - 1, y);
            if (lead.kind == Kind.TEXT && lead.width == 2) {
                set(x - 1, y, EMPTY);
            }
            return;
        }
        if (cell.kind == Kind.TEXT && cell.width == 2) {
            set(x, y, EMPTY);
            Cell next = get(x + 1, y);
            if (next.kind == Kind.CONT) {
                set(x + 1, y, EMPTY);
            }
            return;
        }
        set(x, y, EMPTY);
    }

    /**
     * 指定した位置に 1 行のテキストを書き込む。既存のセルは上書きする。
     *
     * @param x    開始列
     * @param y    行
     * @param text テキスト（改行を含まない）
     */
    void put(int x, int y, String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        StringBuilder cluster = new StringBuilder();
        int clusterWidth = 0;
        int cx = x;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            int w;
            if (Character.isISOControl(cp)) {
                cp = ' ';
                w = 1;
            } else {
                w = DisplayWidth.codePointWidth(cp);
            }
            if (w == 0) {
                if (cluster.length() > 0) {
                    cluster.appendCodePoint(cp);
                }
                continue;
            }
            if (cluster.length() > 0) {
                cx = writeCluster(cx, y, cluster.toString(), clusterWidth);
                cluster.setLength(0);
            }
            cluster.appendCodePoint(cp);
            clusterWidth = w;
        }
        if (cluster.length() > 0) {
            writeCluster(cx, y, cluster.toString(), clusterWidth);
        }
    }

    private int writeCluster(int x, int y, String cluster, int width) {
        clearCell(x, y);
        if (width == 2) {
            clearCell(x + 1, y);
            set(x, y, new Cell(Kind.TEXT, cluster, 2, 0, null));
            set(x + 1, y, CONT);
        } else {
            set(x, y, new Cell(Kind.TEXT, cluster, 1, 0, null));
        }
        return x + width;
    }

    /** 幅 1 の記号 1 文字を置く。 */
    void putGlyph(int x, int y, String glyph) {
        if (DisplayWidth.of(glyph) != 1) {
            throw new IllegalArgumentException("Glyph must have display width 1: " + glyph);
        }
        clearCell(x, y);
        set(x, y, new Cell(Kind.TEXT, glyph, 1, 0, null));
    }

    void clearRect(int x, int y, int w, int h) {
        for (int yy = y; yy < y + h; yy++) {
            for (int xx = x; xx < x + w; xx++) {
                clearCell(xx, yy);
            }
        }
    }

    void addLine(int x, int y, int mask, LineStyle style) {
        ensure(x, y);
        Cell cell = get(x, y);
        if (cell.kind == Kind.EMPTY) {
            set(x, y, new Cell(Kind.LINE, null, 1, mask, style));
            return;
        }
        if (cell.kind == Kind.TEXT) {
            if (cell.width == 1 && cell.text.equals(" ")) {
                set(x, y, new Cell(Kind.LINE, null, 1, mask, style));
            }
            return;
        }
        if (cell.kind == Kind.CONT) {
            return;
        }
        int mergedMask = cell.mask | mask;
        LineStyle mergedStyle;
        if (cell.style == style) {
            mergedStyle = style;
        } else if (cell.style == LineStyle.THICK || style == LineStyle.THICK) {
            mergedStyle = LineStyle.THICK;
        } else {
            mergedStyle = LineStyle.SOLID;
        }
        set(x, y, new Cell(Kind.LINE, null, 1, mergedMask, mergedStyle));
    }

    void hline(int x1, int x2, int y, LineStyle style) {
        int a = Math.min(x1, x2);
        int b = Math.max(x1, x2);
        if (a == b) {
            addLine(a, y, L | R, style);
            return;
        }
        for (int x = a; x <= b; x++) {
            int mask = (x > a ? L : 0) | (x < b ? R : 0);
            addLine(x, y, mask, style);
        }
    }

    void vline(int x, int y1, int y2, LineStyle style) {
        int a = Math.min(y1, y2);
        int b = Math.max(y1, y2);
        if (a == b) {
            addLine(x, a, U | D, style);
            return;
        }
        for (int y = a; y <= b; y++) {
            int mask = (y > a ? U : 0) | (y < b ? D : 0);
            addLine(x, y, mask, style);
        }
    }

    void drawBox(int x, int y, int w, int h, LineStyle style) {
        if (w < 2 || h < 2) {
            throw new IllegalArgumentException("Box must be at least 2x2: " + w + "x" + h);
        }
        addLine(x, y, R | D, style);
        addLine(x + w - 1, y, L | D, style);
        addLine(x, y + h - 1, R | U, style);
        addLine(x + w - 1, y + h - 1, L | U, style);
        if (w > 2) {
            for (int xx = x + 1; xx < x + w - 1; xx++) {
                addLine(xx, y, L | R, style);
                addLine(xx, y + h - 1, L | R, style);
            }
        }
        if (h > 2) {
            for (int yy = y + 1; yy < y + h - 1; yy++) {
                addLine(x, yy, U | D, style);
                addLine(x + w - 1, yy, U | D, style);
            }
        }
    }

    /**
     * キャンバスの内容を文字列へ変換する。各行は改行で区切られ、末尾にも改行が付く。
     *
     * @return テキスト（内容が空なら空文字列）
     */
    String render() {
        int lastRow = -1;
        for (int y = 0; y < rows.size(); y++) {
            if (rowHasContent(rows.get(y))) {
                lastRow = y;
            }
        }
        if (lastRow < 0) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (int y = 0; y <= lastRow; y++) {
            List<Cell> row = rows.get(y);
            int lastCell = -1;
            for (int x = 0; x < row.size(); x++) {
                Cell cell = row.get(x);
                if (cell.kind == Kind.LINE || (cell.kind == Kind.TEXT && !cell.text.isBlank())) {
                    lastCell = x;
                }
            }
            if (lastCell >= 0) {
                StringBuilder line = new StringBuilder();
                for (int x = 0; x <= lastCell; x++) {
                    Cell cell = row.get(x);
                    switch (cell.kind) {
                        case EMPTY -> line.append(' ');
                        case CONT -> {
                            // 全角文字の 2 セル目は文字列に含めない
                        }
                        case TEXT -> line.append(cell.text);
                        case LINE -> line.append(lineGlyph(cell.mask, cell.style));
                    }
                }
                int end = line.length();
                while (end > 0 && line.charAt(end - 1) == ' ') {
                    end--;
                }
                out.append(line, 0, end);
            }
            out.append('\n');
        }
        return out.toString();
    }

    private static boolean rowHasContent(List<Cell> row) {
        for (Cell cell : row) {
            if (cell.kind == Kind.LINE) {
                return true;
            }
            if (cell.kind == Kind.TEXT && !cell.text.isBlank()) {
                return true;
            }
        }
        return false;
    }

    private String lineGlyph(int mask, LineStyle style) {
        boolean horizontal = mask == 0 || ((mask & ~(L | R)) == 0 && (mask & (L | R)) != 0);
        boolean vertical = (mask & ~(U | D)) == 0 && (mask & (U | D)) != 0;
        if (horizontal) {
            return charset == AsciiCharset.ASCII
                    ? switch (style) {
                        case SOLID -> "-";
                        case DOTTED -> ".";
                        case THICK -> "=";
                    }
                    : switch (style) {
                        case SOLID -> "─";
                        case DOTTED -> "┄";
                        case THICK -> "━";
                    };
        }
        if (vertical) {
            return charset == AsciiCharset.ASCII
                    ? switch (style) {
                        case SOLID -> "|";
                        case DOTTED -> ".";
                        case THICK -> "#";
                    }
                    : switch (style) {
                        case SOLID -> "│";
                        case DOTTED -> "┊";
                        case THICK -> "┃";
                    };
        }
        if (charset == AsciiCharset.ASCII) {
            return "+";
        }
        return switch (mask) {
            case 10 -> "┌";
            case 9 -> "┐";
            case 6 -> "└";
            case 5 -> "┘";
            case 11 -> "┬";
            case 7 -> "┴";
            case 14 -> "├";
            case 13 -> "┤";
            default -> "┼";
        };
    }
}
