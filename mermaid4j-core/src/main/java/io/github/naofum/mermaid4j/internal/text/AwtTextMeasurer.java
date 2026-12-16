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

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.font.FontRenderContext;
import java.awt.font.LineMetrics;
import java.awt.font.TextLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Java2D のフォント機能を使う {@link TextMeasurer}。ヘッドレス環境で動作する。
 */
public final class AwtTextMeasurer implements TextMeasurer {

    private static final FontRenderContext FRC = new FontRenderContext(null, true, true);
    private static final Map<String, ResolvedFamily> RESOLUTION_CACHE = new ConcurrentHashMap<>();

    /** インストール済みフォントの列挙は高コストなので、必要になったときだけ 1 回行う。 */
    private static final class AvailableFonts {
        static final Map<String, String> NAMES = loadAvailableFamilies();
    }

    private final String requestedFamilyList;
    private final String resolvedFamily;
    private final boolean fallback;
    private final Map<FontSpec, Font> fonts = new ConcurrentHashMap<>();
    private final Map<MeasureKey, TextMetrics> metrics = new ConcurrentHashMap<>();

    /**
     * @param cssFamilyList CSS の font-family リスト
     */
    public AwtTextMeasurer(String cssFamilyList) {
        this.requestedFamilyList = cssFamilyList == null || cssFamilyList.isBlank() ? "sans-serif" : cssFamilyList.trim();
        ResolvedFamily resolved = resolveFamily(this.requestedFamilyList);
        this.resolvedFamily = resolved.family();
        this.fallback = resolved.fallback();
    }

    public String requestedFamilyList() {
        return requestedFamilyList;
    }

    public String resolvedFamily() {
        return resolvedFamily;
    }

    /** 指定されたフォントが見つからず論理フォントにフォールバックしたか。 */
    public boolean fallback() {
        return fallback;
    }

    @Override
    public TextMetrics measure(FontSpec spec, String text) {
        String value = text == null ? "" : text;
        MeasureKey key = new MeasureKey(spec, value);
        TextMetrics cached = metrics.get(key);
        if (cached != null) {
            return cached;
        }
        Font font = font(spec);
        double width;
        if (value.isEmpty()) {
            width = 0.0;
        } else {
            try {
                width = new TextLayout(value, font, FRC).getAdvance();
            } catch (RuntimeException e) {
                width = font.getStringBounds(value, FRC).getWidth();
            }
        }
        LineMetrics lm = font.getLineMetrics("Mg", FRC);
        double lineHeight = lm.getAscent() + lm.getDescent() + lm.getLeading();
        TextMetrics result = new TextMetrics(width, lm.getAscent(), lm.getDescent(), Math.max(1.0, lineHeight));
        metrics.put(key, result);
        return result;
    }

    @Override
    public ResolvedFont resolve(FontSpec spec) {
        return new ResolvedFont(font(spec), resolvedFamily);
    }

    private Font font(FontSpec spec) {
        return fonts.computeIfAbsent(spec, s -> {
            int style = Font.PLAIN;
            if (s.bold()) {
                style |= Font.BOLD;
            }
            if (s.italic()) {
                style |= Font.ITALIC;
            }
            return new Font(resolvedFamily, style, 1).deriveFont((float) s.size());
        });
    }

    private record MeasureKey(FontSpec spec, String text) {
    }

    private record ResolvedFamily(String family, boolean fallback) {
    }

    private static ResolvedFamily resolveFamily(String cssList) {
        ResolvedFamily cached = RESOLUTION_CACHE.get(cssList);
        if (cached != null) {
            return cached;
        }
        ResolvedFamily resolved = computeFamily(cssList);
        RESOLUTION_CACHE.putIfAbsent(cssList, resolved);
        return resolved;
    }

    private static ResolvedFamily computeFamily(String cssList) {
        List<String> requested = splitFamilies(cssList);
        for (String name : requested) {
            String generic = mapGeneric(name);
            if (generic != null) {
                return new ResolvedFamily(generic, false);
            }
            if (isLogicalFamily(name)) {
                return new ResolvedFamily(canonicalLogical(name), false);
            }
            String match = AvailableFonts.NAMES.get(name.toLowerCase(Locale.ROOT));
            if (match != null) {
                return new ResolvedFamily(match, false);
            }
        }
        return new ResolvedFamily("SansSerif", true);
    }

    private static List<String> splitFamilies(String cssList) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        char quote = 0;
        for (int i = 0; i < cssList.length(); i++) {
            char c = cssList.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                } else {
                    current.append(c);
                }
            } else if (c == '\'' || c == '"') {
                quote = c;
            } else if (c == ',') {
                addTrimmed(result, current);
            } else {
                current.append(c);
            }
        }
        addTrimmed(result, current);
        return result;
    }

    private static void addTrimmed(List<String> target, StringBuilder sb) {
        String value = sb.toString().trim();
        if (!value.isEmpty()) {
            target.add(value);
        }
        sb.setLength(0);
    }

    private static String mapGeneric(String name) {
        return switch (name.toLowerCase(Locale.ROOT).trim()) {
            case "sans-serif", "system-ui", "ui-sans-serif", "-apple-system" -> "SansSerif";
            case "serif", "ui-serif" -> "Serif";
            case "monospace", "ui-monospace" -> "Monospaced";
            case "cursive", "fantasy" -> "SansSerif";
            default -> null;
        };
    }

    private static boolean isLogicalFamily(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.equals("sansserif") || n.equals("serif") || n.equals("monospaced")
                || n.equals("dialog") || n.equals("dialoginput");
    }

    private static String canonicalLogical(String name) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "sansserif" -> "SansSerif";
            case "serif" -> "Serif";
            case "monospaced" -> "Monospaced";
            case "dialog" -> "Dialog";
            case "dialoginput" -> "DialogInput";
            default -> "SansSerif";
        };
    }

    private static Map<String, String> loadAvailableFamilies() {
        Map<String, String> names = new HashMap<>();
        try {
            GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
            for (String n : ge.getAvailableFontFamilyNames(Locale.ROOT)) {
                names.putIfAbsent(n.toLowerCase(Locale.ROOT), n);
            }
            for (String n : ge.getAvailableFontFamilyNames()) {
                names.putIfAbsent(n.toLowerCase(Locale.ROOT), n);
            }
        } catch (RuntimeException | LinkageError e) {
            // フォント環境が取得できない場合は論理フォントへフォールバックする
        }
        return names;
    }
}
