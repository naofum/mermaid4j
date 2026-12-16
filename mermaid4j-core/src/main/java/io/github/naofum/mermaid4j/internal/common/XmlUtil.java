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
package io.github.naofum.mermaid4j.internal.common;

/**
 * XML 出力用の文字列処理。
 */
public final class XmlUtil {

    private XmlUtil() {
    }

    /**
     * XML 1.0 で許されない文字を U+FFFD に置き換える。
     *
     * @param text 入力
     * @return サニタイズ済み文字列
     */
    public static String sanitize(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            int len = Character.charCount(cp);
            if (isXmlChar(cp)) {
                sb.appendCodePoint(cp);
            } else {
                sb.append('\uFFFD');
                // 単独サロゲートが 2 つ続く場合はそれぞれ置換する
                if (len == 1 && Character.isSurrogate(text.charAt(i)) && i + 1 < text.length()
                        && Character.isSurrogate(text.charAt(i + 1))) {
                    sb.append('\uFFFD');
                    i += 2;
                    continue;
                }
            }
            i += len;
        }
        return sb.toString();
    }

    /** XML 1.0 の Char 生成規則に合うか。 */
    public static boolean isXmlChar(int cp) {
        return cp == 0x9 || cp == 0xA || cp == 0xD
                || (cp >= 0x20 && cp <= 0xD7FF)
                || (cp >= 0xE000 && cp <= 0xFFFD)
                || (cp >= 0x10000 && cp <= 0x10FFFF);
    }

    /** XML のテキスト・属性値としてエスケープする。 */
    public static String escape(String text) {
        String value = sanitize(text);
        StringBuilder sb = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&apos;");
                case '\n' -> sb.append("&#10;");
                case '\r' -> sb.append("&#13;");
                case '\t' -> sb.append("&#9;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }
}
