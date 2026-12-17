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
package io.github.naofum.mermaid4j.internal.text;

import java.util.HashMap;
import java.util.Map;

/**
 * Mermaid のエンティティコード（{@code #quot;} / {@code #9829;}）を文字へ変換する。
 */
public final class EntityCodes {

    private static final Map<String, String> NAMED = new HashMap<>();

    static {
        named("quot", 0x22);
        named("amp", 0x26);
        named("lt", 0x3C);
        named("gt", 0x3E);
        named("apos", 0x27);
        named("nbsp", 0xA0);
        named("copy", 0xA9);
        named("reg", 0xAE);
        named("trade", 0x2122);
        named("hellip", 0x2026);
        named("mdash", 0x2014);
        named("ndash", 0x2013);
        named("lsquo", 0x2018);
        named("rsquo", 0x2019);
        named("ldquo", 0x201C);
        named("rdquo", 0x201D);
        named("bull", 0x2022);
        named("times", 0xD7);
        named("divide", 0xF7);
        named("deg", 0xB0);
        named("plusmn", 0xB1);
        named("hearts", 0x2665);
        named("spades", 0x2660);
        named("clubs", 0x2663);
        named("diams", 0x2666);
        named("larr", 0x2190);
        named("rarr", 0x2192);
        named("uarr", 0x2191);
        named("darr", 0x2193);
        named("harr", 0x2194);
        named("infin", 0x221E);
        named("le", 0x2264);
        named("ge", 0x2265);
        named("ne", 0x2260);
        named("middot", 0xB7);
        named("laquo", 0xAB);
        named("raquo", 0xBB);
        named("euro", 0x20AC);
        named("pound", 0xA3);
        named("yen", 0xA5);
        named("cent", 0xA2);
        named("sect", 0xA7);
        named("para", 0xB6);
        named("micro", 0xB5);
    }

    private EntityCodes() {
    }

    private static void named(String name, int codePoint) {
        NAMED.put(name, new String(Character.toChars(codePoint)));
    }

    /**
     * 文字列中のエンティティコードを変換する。未知の名前や不正な番号はそのまま残す。
     */
    public static String decode(String text) {
        if (text == null || text.indexOf('#') < 0) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text.length());
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '#') {
                int semi = text.indexOf(';', i + 1);
                if (semi > i + 1) {
                    String token = text.substring(i + 1, semi);
                    String replacement = decodeToken(token);
                    if (replacement != null) {
                        sb.append(replacement);
                        i = semi + 1;
                        continue;
                    }
                }
            }
            sb.append(c);
            i++;
        }
        return sb.toString();
    }

    private static String decodeToken(String token) {
        boolean allDigits = true;
        for (int i = 0; i < token.length(); i++) {
            char ch = token.charAt(i);
            if (ch < '0' || ch > '9') {
                allDigits = false;
                break;
            }
        }
        if (allDigits) {
            if (token.length() > 7) {
                return null;
            }
            int cp = Integer.parseInt(token);
            if (!isXmlChar(cp) || cp == 0) {
                return null;
            }
            return new String(Character.toChars(cp));
        }
        boolean validName = !token.isEmpty() && Character.isLetter(token.charAt(0));
        if (validName) {
            for (int i = 1; i < token.length(); i++) {
                char ch = token.charAt(i);
                if (!Character.isLetterOrDigit(ch)) {
                    validName = false;
                    break;
                }
            }
        }
        if (!validName) {
            return null;
        }
        return NAMED.get(token);
    }

    private static boolean isXmlChar(int cp) {
        return cp == 0x9 || cp == 0xA || cp == 0xD
                || (cp >= 0x20 && cp <= 0xD7FF)
                || (cp >= 0xE000 && cp <= 0xFFFD)
                || (cp >= 0x10000 && cp <= 0x10FFFF);
    }
}
