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
package io.github.naofum.mermaid4j.internal.color;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * CSS の色表記を {@link Rgba} に正規化する。
 *
 * <p>対応: {@code #rgb} / {@code #rgba} / {@code #rrggbb} / {@code #rrggbbaa}、
 * {@code rgb()} / {@code rgba()} / {@code hsl()} / {@code hsla()}、基本色名、{@code transparent}、{@code none}。</p>
 */
public final class ColorParser {

    private static final Map<String, int[]> NAMED = new HashMap<>();

    static {
        named("black", 0x000000);
        named("silver", 0xc0c0c0);
        named("gray", 0x808080);
        named("grey", 0x808080);
        named("white", 0xffffff);
        named("maroon", 0x800000);
        named("red", 0xff0000);
        named("purple", 0x800080);
        named("fuchsia", 0xff00ff);
        named("magenta", 0xff00ff);
        named("green", 0x008000);
        named("lime", 0x00ff00);
        named("olive", 0x808000);
        named("yellow", 0xffff00);
        named("navy", 0x000080);
        named("blue", 0x0000ff);
        named("teal", 0x008080);
        named("aqua", 0x00ffff);
        named("cyan", 0x00ffff);
        named("orange", 0xffa500);
        named("brown", 0xa52a2a);
        named("pink", 0xffc0cb);
        named("gold", 0xffd700);
        named("beige", 0xf5f5dc);
        named("ivory", 0xfffff0);
        named("khaki", 0xf0e68c);
        named("lavender", 0xe6e6fa);
        named("lightblue", 0xadd8e6);
        named("lightgreen", 0x90ee90);
        named("lightgray", 0xd3d3d3);
        named("lightgrey", 0xd3d3d3);
        named("lightyellow", 0xffffe0);
        named("lightcoral", 0xf08080);
        named("lightpink", 0xffb6c1);
        named("lightcyan", 0xe0ffff);
        named("darkblue", 0x00008b);
        named("darkgreen", 0x006400);
        named("darkred", 0x8b0000);
        named("darkgray", 0xa9a9a9);
        named("darkgrey", 0xa9a9a9);
        named("darkorange", 0xff8c00);
        named("darkviolet", 0x9400d3);
        named("dimgray", 0x696969);
        named("dimgrey", 0x696969);
        named("goldenrod", 0xdaa520);
        named("indigo", 0x4b0082);
        named("coral", 0xff7f50);
        named("crimson", 0xdc143c);
        named("salmon", 0xfa8072);
        named("skyblue", 0x87ceeb);
        named("steelblue", 0x4682b4);
        named("tan", 0xd2b48c);
        named("tomato", 0xff6347);
        named("turquoise", 0x40e0d0);
        named("violet", 0xee82ee);
        named("wheat", 0xf5deb3);
        named("whitesmoke", 0xf5f5f5);
        named("yellowgreen", 0x9acd32);
        named("aliceblue", 0xf0f8ff);
        named("rebeccapurple", 0x663399);
    }

    private ColorParser() {
    }

    private static void named(String name, int rgb) {
        NAMED.put(name, new int[] {(rgb >> 16) & 0xff, (rgb >> 8) & 0xff, rgb & 0xff});
    }

    /**
     * 色を解析する。
     *
     * @param text 色文字列
     * @return 正規化された色
     * @throws IllegalArgumentException 解釈できない場合
     */
    public static Rgba parse(String text) {
        if (text == null) {
            throw new IllegalArgumentException("Color is null");
        }
        String s = text.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) {
            throw new IllegalArgumentException("Color is empty");
        }
        if (s.equals("transparent") || s.equals("none")) {
            return new Rgba(0, 0, 0, 0.0);
        }
        if (s.startsWith("#")) {
            return parseHex(s.substring(1));
        }
        if (s.startsWith("rgb(") || s.startsWith("rgba(")) {
            return parseRgb(s);
        }
        if (s.startsWith("hsl(") || s.startsWith("hsla(")) {
            return parseHsl(s);
        }
        int[] rgb = NAMED.get(s);
        if (rgb != null) {
            return new Rgba(rgb[0], rgb[1], rgb[2], 1.0);
        }
        throw new IllegalArgumentException("Unsupported color: " + text);
    }

    /** 解析できるかだけを返す。 */
    public static boolean isValid(String text) {
        try {
            parse(text);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static Rgba parseHex(String hex) {
        if (!hex.matches("[0-9a-f]+")) {
            throw new IllegalArgumentException("Invalid hex color");
        }
        int r;
        int g;
        int b;
        double a = 1.0;
        if (hex.length() == 3 || hex.length() == 4) {
            r = Integer.parseInt(hex.substring(0, 1).repeat(2), 16);
            g = Integer.parseInt(hex.substring(1, 2).repeat(2), 16);
            b = Integer.parseInt(hex.substring(2, 3).repeat(2), 16);
            if (hex.length() == 4) {
                a = Integer.parseInt(hex.substring(3, 4).repeat(2), 16) / 255.0;
            }
        } else if (hex.length() == 6 || hex.length() == 8) {
            r = Integer.parseInt(hex.substring(0, 2), 16);
            g = Integer.parseInt(hex.substring(2, 4), 16);
            b = Integer.parseInt(hex.substring(4, 6), 16);
            if (hex.length() == 8) {
                a = Integer.parseInt(hex.substring(6, 8), 16) / 255.0;
            }
        } else {
            throw new IllegalArgumentException("Invalid hex color length");
        }
        return new Rgba(r, g, b, a);
    }

    private static Rgba parseRgb(String s) {
        String body = s.substring(s.indexOf('(') + 1);
        if (!body.endsWith(")")) {
            throw new IllegalArgumentException("Unterminated rgb()");
        }
        body = body.substring(0, body.length() - 1).trim();
        String[] parts = body.split("[,\\s/]+");
        if (parts.length < 3 || parts.length > 4) {
            throw new IllegalArgumentException("Invalid rgb() arguments");
        }
        int r = channel(parts[0]);
        int g = channel(parts[1]);
        int b = channel(parts[2]);
        double a = parts.length == 4 ? alpha(parts[3]) : 1.0;
        return new Rgba(r, g, b, a);
    }

    private static int channel(String t) {
        String v = t.trim();
        double value;
        if (v.endsWith("%")) {
            value = parseDecimal(v.substring(0, v.length() - 1)) * 255.0 / 100.0;
        } else {
            value = parseDecimal(v);
        }
        return (int) Math.round(Math.max(0.0, Math.min(255.0, value)));
    }

    private static double alpha(String t) {
        String v = t.trim();
        double value;
        if (v.endsWith("%")) {
            value = parseDecimal(v.substring(0, v.length() - 1)) / 100.0;
        } else {
            value = parseDecimal(v);
        }
        return Math.max(0.0, Math.min(1.0, value));
    }

    private static Rgba parseHsl(String s) {
        String body = s.substring(s.indexOf('(') + 1);
        if (!body.endsWith(")")) {
            throw new IllegalArgumentException("Unterminated hsl()");
        }
        body = body.substring(0, body.length() - 1).trim();
        String[] parts = body.split("[,\\s/]+");
        if (parts.length < 3 || parts.length > 4) {
            throw new IllegalArgumentException("Invalid hsl() arguments");
        }
        double h = parseAngle(parts[0]);
        double sat = percent(parts[1]);
        double light = percent(parts[2]);
        double a = parts.length == 4 ? alpha(parts[3]) : 1.0;
        double c = (1.0 - Math.abs(2.0 * light - 1.0)) * sat;
        double hp = ((h % 360.0) + 360.0) % 360.0 / 60.0;
        double x = c * (1.0 - Math.abs(hp % 2.0 - 1.0));
        double r1;
        double g1;
        double b1;
        if (hp < 1) {
            r1 = c;
            g1 = x;
            b1 = 0;
        } else if (hp < 2) {
            r1 = x;
            g1 = c;
            b1 = 0;
        } else if (hp < 3) {
            r1 = 0;
            g1 = c;
            b1 = x;
        } else if (hp < 4) {
            r1 = 0;
            g1 = x;
            b1 = c;
        } else if (hp < 5) {
            r1 = x;
            g1 = 0;
            b1 = c;
        } else {
            r1 = c;
            g1 = 0;
            b1 = x;
        }
        double m = light - c / 2.0;
        return new Rgba(
                (int) Math.round((r1 + m) * 255.0),
                (int) Math.round((g1 + m) * 255.0),
                (int) Math.round((b1 + m) * 255.0),
                a);
    }

    private static double percent(String t) {
        String v = t.trim();
        if (!v.endsWith("%")) {
            throw new IllegalArgumentException("Expected percentage");
        }
        double p = parseDecimal(v.substring(0, v.length() - 1));
        return Math.max(0.0, Math.min(100.0, p)) / 100.0;
    }

    private static double parseAngle(String t) {
        String v = t.trim().toLowerCase(Locale.ROOT);
        if (v.endsWith("deg")) {
            return parseDecimal(v.substring(0, v.length() - 3));
        }
        if (v.endsWith("rad")) {
            return Math.toDegrees(parseDecimal(v.substring(0, v.length() - 3)));
        }
        if (v.endsWith("turn")) {
            return parseDecimal(v.substring(0, v.length() - 4)) * 360.0;
        }
        return parseDecimal(v);
    }

    private static double parseDecimal(String v) {
        try {
            double d = Double.parseDouble(v.trim());
            if (!Double.isFinite(d)) {
                throw new IllegalArgumentException("Non-finite number");
            }
            return d;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid number: " + v, e);
        }
    }
}
