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
package io.github.naofum.mermaid4j.internal.config;

import io.github.naofum.mermaid4j.Look;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.style.Themes;
import io.github.naofum.mermaid4j.internal.style.ThemeVariables;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 解決済みの描画設定。
 *
 * @param theme           テーマ
 * @param palette         解決済みのテーマパレット（{@code themeVariables} 適用後）
 * @param fontFamily      CSS フォントファミリリスト
 * @param fontSize        基本フォントサイズ
 * @param backgroundColor 背景色（{@code #rrggbb} または {@code transparent}）
 * @param idPrefix        SVG ID の接頭辞
 * @param timeout         タイムアウト
 * @param curve           フローチャートの曲線
 * @param wrappingWidth   フローチャートのラベル折り返し幅（0 で無効）
 * @param look            描画ルック
 */
public record RenderConfig(Theme theme, ThemePalette palette, String fontFamily, double fontSize,
                           String backgroundColor, String idPrefix, Duration timeout, Curve curve,
                           double wrappingWidth, Look look) {

    public static final double DEFAULT_WRAPPING_WIDTH = 200.0;

    /**
     * パレットをテーマの既定値、ルックを {@link Look#CLASSIC} で補う簡易コンストラクタ。
     */
    public RenderConfig(Theme theme, String fontFamily, double fontSize, String backgroundColor,
                        String idPrefix, Duration timeout, Curve curve, double wrappingWidth) {
        this(theme, Themes.of(theme), fontFamily, fontSize, backgroundColor, idPrefix, timeout, curve, wrappingWidth,
                Look.CLASSIC);
    }

    /**
     * API 明示値 > ソース内設定 > 既定値 の順で設定を解決する。
     */
    public static RenderConfig resolve(PreprocessedSource source, ApiOptions api, List<RenderWarning> warnings) {
        Map<String, Object> cfg = source.config();
        for (String key : cfg.keySet()) {
            if (!key.equals("theme") && !key.equals("themeVariables") && !key.equals("fontFamily")
                    && !key.equals("fontSize") && !key.equals("flowchart") && !key.equals("layout")
                    && !key.equals("look")) {
                warnings.add(new RenderWarning(WarningCodes.CONFIG_UNKNOWN_KEY, 0, 0,
                        "Unknown configuration key ignored: " + key));
            }
        }

        Theme sourceTheme = Theme.DEFAULT;
        if (cfg.containsKey("theme")) {
            Object raw = cfg.get("theme");
            Theme parsed = raw instanceof String s ? Theme.fromName(s) : null;
            if (parsed == null) {
                warnings.add(new RenderWarning(WarningCodes.THEME_FALLBACK, 0, 0,
                        "Unknown theme '" + raw + "'; using default"));
            } else {
                sourceTheme = parsed;
            }
        }
        Theme theme = api.theme() != null ? api.theme() : sourceTheme;
        ThemePalette palette = Themes.of(theme);
        if (cfg.containsKey("themeVariables")) {
            palette = ThemeVariables.resolve(palette, cfg.get("themeVariables"), warnings);
        }

        String fontFamily = "sans-serif";
        if (api.fontFamily() != null) {
            fontFamily = api.fontFamily();
        } else if (cfg.containsKey("fontFamily")) {
            Object raw = cfg.get("fontFamily");
            if (raw instanceof String s && isValidFontFamily(s)) {
                fontFamily = s.trim();
            } else {
                warnings.add(new RenderWarning(WarningCodes.CONFIG_VALUE_IGNORED, 0, 0,
                        "Invalid fontFamily in diagram config; using sans-serif"));
            }
        }

        double fontSize = 16.0;
        if (api.fontSize() != null) {
            fontSize = api.fontSize();
        } else if (cfg.containsKey("fontSize")) {
            Double parsed = toDouble(cfg.get("fontSize"));
            if (parsed != null && parsed >= 6.0 && parsed <= 72.0) {
                fontSize = parsed;
            } else {
                warnings.add(new RenderWarning(WarningCodes.CONFIG_VALUE_IGNORED, 0, 0,
                        "fontSize must be between 6 and 72; using 16"));
            }
        }

        Curve curve = Curve.BASIS;
        double wrappingWidth = DEFAULT_WRAPPING_WIDTH;
        if (cfg.containsKey("flowchart")) {
            Object raw = cfg.get("flowchart");
            if (raw instanceof Map<?, ?> fc) {
                for (Object k : fc.keySet()) {
                    String key = String.valueOf(k);
                    if (!key.equals("curve") && !key.equals("wrappingWidth") && !key.equals("htmlLabels")) {
                        warnings.add(new RenderWarning(WarningCodes.CONFIG_UNKNOWN_KEY, 0, 0,
                                "Unknown flowchart configuration key ignored: " + key));
                    }
                }
                if (fc.containsKey("curve")) {
                    Object rawCurve = fc.get("curve");
                    Curve parsed = rawCurve instanceof String s ? Curve.fromName(s) : null;
                    if (parsed == null) {
                        warnings.add(new RenderWarning(WarningCodes.CONFIG_VALUE_IGNORED, 0, 0,
                                "Unsupported flowchart.curve '" + rawCurve + "'; using basis"));
                    } else {
                        curve = parsed;
                    }
                }
                if (fc.containsKey("wrappingWidth")) {
                    Double parsed = toDouble(fc.get("wrappingWidth"));
                    if (parsed != null && (parsed == 0.0 || (parsed >= 40.0 && parsed <= 2000.0))) {
                        wrappingWidth = parsed;
                    } else {
                        warnings.add(new RenderWarning(WarningCodes.CONFIG_VALUE_IGNORED, 0, 0,
                                "flowchart.wrappingWidth must be 0 or between 40 and 2000; using 200"));
                    }
                }
                if (fc.containsKey("htmlLabels")) {
                    Object h = fc.get("htmlLabels");
                    if (!(h instanceof Boolean b) || b) {
                        warnings.add(new RenderWarning(WarningCodes.CONFIG_VALUE_IGNORED, 0, 0,
                                "flowchart.htmlLabels is not supported; SVG text is always used"));
                    }
                }
            } else {
                warnings.add(new RenderWarning(WarningCodes.CONFIG_VALUE_IGNORED, 0, 0,
                        "flowchart configuration must be a mapping; ignored"));
            }
        }
        if (api.wrappingWidth() != null) {
            wrappingWidth = api.wrappingWidth();
        }

        Look sourceLook = Look.CLASSIC;
        if (cfg.containsKey("look")) {
            Object raw = cfg.get("look");
            Look parsed = raw instanceof String s ? Look.fromName(s) : null;
            if (parsed == null) {
                warnings.add(new RenderWarning(WarningCodes.CONFIG_VALUE_IGNORED, 0, 0,
                        "Unsupported look '" + raw + "'; using classic"));
            } else {
                sourceLook = parsed;
            }
        }
        Look look = api.look() != null ? api.look() : sourceLook;

        if (cfg.containsKey("layout")) {
            Object raw = cfg.get("layout");
            if (!(raw instanceof String s) || !s.trim().equalsIgnoreCase("dagre")) {
                warnings.add(new RenderWarning(WarningCodes.CONFIG_VALUE_IGNORED, 0, 0,
                        "Unsupported layout '" + raw + "'; using the built-in layered layout"));
            }
        }

        String backgroundColor = api.backgroundColor() != null
                ? api.backgroundColor()
                : palette.background().hex();

        return new RenderConfig(theme, palette, fontFamily, fontSize, backgroundColor, api.idPrefix(),
                api.timeout(), curve, wrappingWidth, look);
    }

    /** API のフォントファミリとして妥当か。 */
    public static boolean isValidFontFamily(String value) {
        if (value == null) {
            return false;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty() || trimmed.length() > 256) {
            return false;
        }
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c < 0x20 || c == 0x7f) {
                return false;
            }
        }
        return true;
    }

    private static Double toDouble(Object value) {
        if (value instanceof Number n) {
            double d = n.doubleValue();
            return Double.isFinite(d) ? d : null;
        }
        if (value instanceof String s) {
            try {
                double d = Double.parseDouble(s.trim());
                return Double.isFinite(d) ? d : null;
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    /** テーマ名を大文字小文字を無視して解決する。 */
    public static Theme parseThemeOrNull(String name) {
        return Theme.fromName(name == null ? null : name.toLowerCase(Locale.ROOT));
    }
}
