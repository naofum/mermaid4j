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
package io.github.naofum.mermaid4j;

import io.github.naofum.mermaid4j.internal.config.RenderConfig;

import java.time.Duration;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Mermaid 図を描画するためのエントリーポイント。
 *
 * <p>このクラスは不変かつスレッドセーフである。複数のスレッドから同時に {@link #render(String)} を
 * 呼んでよい。</p>
 */
public final class MermaidRenderer {

    private static final Set<DiagramType> SUPPORTED = Collections.unmodifiableSet(EnumSet.allOf(DiagramType.class));
    private static final Pattern ID_PREFIX = Pattern.compile("[A-Za-z_][A-Za-z0-9_-]{0,31}");
    private static final Pattern HEX_COLOR = Pattern.compile("#[0-9a-fA-F]{6}");

    private final Theme apiTheme;
    private final String apiFontFamily;
    private final Double apiFontSize;
    private final String apiBackgroundColor;
    private final String idPrefix;
    private final Duration timeout;

    private MermaidRenderer(Theme apiTheme, String apiFontFamily, Double apiFontSize, String apiBackgroundColor,
                            String idPrefix, Duration timeout) {
        this.apiTheme = apiTheme;
        this.apiFontFamily = apiFontFamily;
        this.apiFontSize = apiFontSize;
        this.apiBackgroundColor = apiBackgroundColor;
        this.idPrefix = idPrefix;
        this.timeout = timeout;
    }

    /**
     * すべて既定値のレンダラーを生成する。
     *
     * @return レンダラー
     */
    public static MermaidRenderer create() {
        return new Builder().build();
    }

    /**
     * オプションを指定するビルダーを返す。
     *
     * @return ビルダー
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Mermaid ソースを描画する。
     *
     * @param source Mermaid ソース
     * @return 描画結果（SVG、PNG 生成、論理サイズ、警告）
     * @throws NullPointerException          source が null
     * @throws MermaidParseException         構文エラーまたは未対応の構文
     * @throws UnsupportedDiagramException  対応していない図種
     * @throws MermaidRenderException       タイムアウト、資源上限超過など
     */
    public MermaidDiagram render(String source) {
        Objects.requireNonNull(source, "source");
        return MermaidPipeline.render(this, source);
    }

    /**
     * 対応している図種の不変セットを返す。
     *
     * @return 対応図種
     */
    public Set<DiagramType> supportedTypes() {
        return SUPPORTED;
    }

    Theme apiTheme() {
        return apiTheme;
    }

    String apiFontFamily() {
        return apiFontFamily;
    }

    Double apiFontSize() {
        return apiFontSize;
    }

    String apiBackgroundColor() {
        return apiBackgroundColor;
    }

    String idPrefix() {
        return idPrefix;
    }

    Duration timeout() {
        return timeout;
    }

    /**
     * {@link MermaidRenderer} のビルダー。スレッドセーフではない。
     */
    public static final class Builder {
        private Theme theme;
        private String fontFamily;
        private Double fontSize;
        private String backgroundColor;
        private String idPrefix = "m4j";
        private Duration timeout = Duration.ofSeconds(30);

        private Builder() {
        }

        /**
         * テーマを指定する。指定した場合はソース内の設定より優先される。
         *
         * @param theme テーマ
         * @return このビルダー
         */
        public Builder theme(Theme theme) {
            if (theme == null) {
                throw new IllegalArgumentException("theme must not be null");
            }
            this.theme = theme;
            return this;
        }

        /**
         * CSS の {@code font-family} リストを指定する。
         *
         * @param cssFontFamilyList フォントファミリリスト（例: {@code "Meiryo, sans-serif"}）
         * @return このビルダー
         */
        public Builder fontFamily(String cssFontFamilyList) {
            if (!RenderConfig.isValidFontFamily(cssFontFamilyList)) {
                throw new IllegalArgumentException("Invalid fontFamily: must be non-blank, at most 256 chars, and contain no control characters");
            }
            this.fontFamily = cssFontFamilyList.trim();
            return this;
        }

        /**
         * 基本フォントサイズ（CSS px）を指定する。
         *
         * @param pixels 6 以上 72 以下の有限値
         * @return このビルダー
         */
        public Builder fontSize(double pixels) {
            if (!Double.isFinite(pixels) || pixels < 6.0 || pixels > 72.0) {
                throw new IllegalArgumentException("fontSize must be a finite number between 6 and 72");
            }
            this.fontSize = pixels;
            return this;
        }

        /**
         * キャンバス背景色を指定する。
         *
         * @param color {@code #rrggbb} または {@code transparent}
         * @return このビルダー
         */
        public Builder backgroundColor(String color) {
            if (color == null) {
                throw new IllegalArgumentException("backgroundColor must not be null");
            }
            String value = color.trim();
            if (value.equalsIgnoreCase("transparent")) {
                this.backgroundColor = "transparent";
            } else if (HEX_COLOR.matcher(value).matches()) {
                this.backgroundColor = value.toLowerCase(java.util.Locale.ROOT);
            } else {
                throw new IllegalArgumentException("backgroundColor must be #rrggbb or transparent");
            }
            return this;
        }

        /**
         * SVG の ID 接頭辞を指定する。
         *
         * @param prefix {@code [A-Za-z_][A-Za-z0-9_-]{0,31}}
         * @return このビルダー
         */
        public Builder idPrefix(String prefix) {
            if (prefix == null || !ID_PREFIX.matcher(prefix).matches()) {
                throw new IllegalArgumentException("idPrefix must match [A-Za-z_][A-Za-z0-9_-]{0,31}");
            }
            this.idPrefix = prefix;
            return this;
        }

        /**
         * 描画の協調的タイムアウトを指定する。
         *
         * @param timeout 0 より大きい時間
         * @return このビルダー
         */
        public Builder timeout(Duration timeout) {
            if (timeout == null || timeout.isZero() || timeout.isNegative()) {
                throw new IllegalArgumentException("timeout must be positive");
            }
            this.timeout = timeout;
            return this;
        }

        /**
         * レンダラーを生成する。
         *
         * @return レンダラー
         */
        public MermaidRenderer build() {
            return new MermaidRenderer(theme, fontFamily, fontSize, backgroundColor, idPrefix, timeout);
        }
    }
}
