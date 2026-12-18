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

/**
 * 等幅セル上での表示幅を計算する。
 *
 * <p>結合文字・書式文字は 0、東アジアの全角文字と絵文字は 2、それ以外は 1 とする。
 * 制御文字は 0 とする。絵文字の ZWJ 連結は構成要素ごとに数える。</p>
 */
public final class DisplayWidth {

    private static final int[][] WIDE = {
            {0x1100, 0x115F},
            {0x231A, 0x231B},
            {0x2329, 0x232A},
            {0x23E9, 0x23EC},
            {0x23F0, 0x23F0},
            {0x23F3, 0x23F3},
            {0x25FD, 0x25FE},
            {0x2614, 0x2615},
            {0x2648, 0x2653},
            {0x267F, 0x267F},
            {0x2693, 0x2693},
            {0x26A1, 0x26A1},
            {0x26AA, 0x26AB},
            {0x26BD, 0x26BE},
            {0x26C4, 0x26C5},
            {0x26CE, 0x26CE},
            {0x26D4, 0x26D4},
            {0x26EA, 0x26EA},
            {0x26F2, 0x26F3},
            {0x26F5, 0x26F5},
            {0x26FA, 0x26FA},
            {0x26FD, 0x26FD},
            {0x2705, 0x2705},
            {0x270A, 0x270B},
            {0x2728, 0x2728},
            {0x274C, 0x274C},
            {0x274E, 0x274E},
            {0x2753, 0x2755},
            {0x2757, 0x2757},
            {0x2795, 0x2797},
            {0x27B0, 0x27B0},
            {0x27BF, 0x27BF},
            {0x2B1B, 0x2B1C},
            {0x2B50, 0x2B50},
            {0x2B55, 0x2B55},
            {0x2E80, 0x2E99},
            {0x2E9B, 0x2EF3},
            {0x2F00, 0x2FD5},
            {0x2FF0, 0x2FFF},
            {0x3000, 0x303E},
            {0x3041, 0x3096},
            {0x3099, 0x30FF},
            {0x3105, 0x312F},
            {0x3131, 0x318E},
            {0x3190, 0x31E3},
            {0x31F0, 0x321E},
            {0x3220, 0x3247},
            {0x3250, 0xA48C},
            {0xA490, 0xA4C6},
            {0xA960, 0xA97C},
            {0xAC00, 0xD7A3},
            {0xF900, 0xFAFF},
            {0xFE10, 0xFE19},
            {0xFE30, 0xFE6B},
            {0xFF00, 0xFF60},
            {0xFFE0, 0xFFE6},
            {0x16FE0, 0x16FE4},
            {0x16FF0, 0x16FF1},
            {0x17000, 0x187F7},
            {0x18800, 0x18CD5},
            {0x18D00, 0x18D08},
            {0x1AFF0, 0x1AFF3},
            {0x1AFF5, 0x1AFFB},
            {0x1AFFD, 0x1AFFE},
            {0x1B000, 0x1B122},
            {0x1B132, 0x1B132},
            {0x1B150, 0x1B152},
            {0x1B155, 0x1B155},
            {0x1B164, 0x1B167},
            {0x1B170, 0x1B2FB},
            {0x1F004, 0x1F004},
            {0x1F0CF, 0x1F0CF},
            {0x1F18E, 0x1F18E},
            {0x1F191, 0x1F19A},
            {0x1F200, 0x1F202},
            {0x1F210, 0x1F23B},
            {0x1F240, 0x1F248},
            {0x1F250, 0x1F251},
            {0x1F260, 0x1F265},
            {0x1F300, 0x1FAFF},
            {0x20000, 0x3FFFD},
    };

    private DisplayWidth() {
    }

    /**
     * コードポイント 1 個の表示幅を返す。
     *
     * @param codePoint Unicode コードポイント
     * @return 0、1、または 2
     */
    public static int codePointWidth(int codePoint) {
        if (codePoint >= 0x20 && codePoint < 0x7F) {
            return 1;
        }
        if (Character.isISOControl(codePoint)) {
            return 0;
        }
        int type = Character.getType(codePoint);
        if (type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK
                || type == Character.FORMAT) {
            return 0;
        }
        if (codePoint >= 0xD800 && codePoint <= 0xDFFF) {
            return 0;
        }
        int lo = 0;
        int hi = WIDE.length - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            int[] range = WIDE[mid];
            if (codePoint < range[0]) {
                hi = mid - 1;
            } else if (codePoint > range[1]) {
                lo = mid + 1;
            } else {
                return 2;
            }
        }
        return 1;
    }

    /**
     * 文字列の表示幅を返す。改行は含まない前提とする。
     *
     * @param text 文字列（null は空として扱う）
     * @return 表示セル数
     */
    public static int of(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int width = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            width += codePointWidth(cp);
            i += Character.charCount(cp);
        }
        return width;
    }
}
