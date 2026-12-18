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
import io.github.naofum.mermaid4j.internal.icon.IconPack;
import io.github.naofum.mermaid4j.internal.icon.IconifyJsonParser;

import java.time.Duration;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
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
    private final Double apiWrappingWidth;
    private final Look apiLook;
    private final String apiBackgroundColor;
    private final String idPrefix;
    private final Duration timeout;
    private final Map<String, IconPack> iconPacks;

    private MermaidRenderer(Theme apiTheme, String apiFontFamily, Double apiFontSize, Double apiWrappingWidth,
                            Look apiLook, String apiBackgroundColor, String idPrefix, Duration timeout,
                            Map<String, IconPack> iconPacks) {
        this.apiTheme = apiTheme;
        this.apiFontFamily = apiFontFamily;
        this.apiFontSize = apiFontSize;
        this.apiWrappingWidth = apiWrappingWidth;
        this.apiLook = apiLook;
        this.apiBackgroundColor = apiBackgroundColor;
        this.idPrefix = idPrefix;
        this.timeout = timeout;
        this.iconPacks = Collections.unmodifiableMap(new LinkedHashMap<>(iconPacks));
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
     * Mermaid ソースを ASCII テキスト（等幅のプレーンテキスト）として描画する。
     *
     * <p>対応図種は {@code flowchart} / {@code graph} と {@code sequenceDiagram} だけである。
     * 罫線と矢印には Unicode の罫線文字を使う。テーマやフォントなどの描画オプションは無視する。</p>
     *
     * @param source Mermaid ソース
     * @return テキスト描画結果（テキスト、図種、警告）
     * @throws NullPointerException         source が null
     * @throws MermaidParseException        構文エラーまたは未対応の構文
     * @throws UnsupportedDiagramException  ASCII 出力に対応していない図種
     * @throws MermaidRenderException       タイムアウト、資源上限超過など
     */
    public AsciiDiagram renderAscii(String source) {
        return renderAscii(source, AsciiOptions.defaults());
    }

    /**
     * Mermaid ソースを ASCII テキスト（等幅のプレーンテキスト）として描画する。
     *
     * @param source  Mermaid ソース
     * @param options 出力オプション（null 不可）
     * @return テキスト描画結果（テキスト、図種、警告）
     * @throws NullPointerException         source または options が null
     * @throws MermaidParseException        構文エラーまたは未対応の構文
     * @throws UnsupportedDiagramException  ASCII 出力に対応していない図種
     * @throws MermaidRenderException       タイムアウト、資源上限超過など
     */
    public AsciiDiagram renderAscii(String source, AsciiOptions options) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(options, "options");
        return MermaidPipeline.renderAscii(this, source, options);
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

    Double apiWrappingWidth() {
        return apiWrappingWidth;
    }

    Look apiLook() {
        return apiLook;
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

    Map<String, IconPack> iconPacks() {
        return iconPacks;
    }

    /**
     * {@link MermaidRenderer} のビルダー。スレッドセーフではない。
     */
    public static final class Builder {
        private Theme theme;
        private String fontFamily;
        private Double fontSize;
        private Double wrappingWidth;
        private Look look;
        private String backgroundColor;
        private String idPrefix = "m4j";
        private Duration timeout = Duration.ofSeconds(30);
        private final Map<String, IconPack> iconPacks = new LinkedHashMap<>();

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
         * ラベルの折り返し幅（CSS px）を指定する。
         *
         * <p>0 を指定すると折り返しを無効にする。未指定時はソース内設定
         * {@code flowchart.wrappingWidth}、それもなければ 200 px を使う。</p>
         *
         * @param pixels 0 または 40 以上 2000 以下の有限値
         * @return このビルダー
         */
        public Builder wrappingWidth(double pixels) {
            if (!Double.isFinite(pixels) || (pixels != 0.0 && (pixels < 40.0 || pixels > 2000.0))) {
                throw new IllegalArgumentException("wrappingWidth must be 0 or a finite number between 40 and 2000");
            }
            this.wrappingWidth = pixels;
            return this;
        }

        /**
         * 描画ルックを指定する。指定した場合はソース内設定の {@code look} より優先される。
         *
         * @param look 描画ルック（null 不可）
         * @return このビルダー
         */
        public Builder look(Look look) {
            if (look == null) {
                throw new IllegalArgumentException("look must not be null");
            }
            this.look = look;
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
         * ローカルの Iconify JSON アイコンパックを登録する。
         *
         * <p>Architecture 図から {@code prefix:name} で参照できる。同じ {@code prefix} のパックは
         * 複数登録できない。SVG ボディは最初に参照された描画時に解析され、結果はレンダラー内でキャッシュされる。
         * core はファイルやネットワークへアクセスしない。</p>
         *
         * @param iconifyJson Iconify JSON 文字列（null 不可）
         * @return このビルダー
         * @throws IllegalArgumentException JSON が不正、上限超過、未対応の変換指定、または同じ prefix の重複
         */
        public Builder iconPack(String iconifyJson) {
            IconPack pack = IconifyJsonParser.parse(iconifyJson);
            if (iconPacks.containsKey(pack.prefix())) {
                throw new IllegalArgumentException("Duplicate icon pack prefix: " + pack.prefix());
            }
            iconPacks.put(pack.prefix(), pack);
            return this;
        }

        /**
         * レンダラーを生成する。
         *
         * @return レンダラー
         */
        public MermaidRenderer build() {
            return new MermaidRenderer(theme, fontFamily, fontSize, wrappingWidth, look, backgroundColor, idPrefix,
                    timeout, new LinkedHashMap<>(iconPacks));
        }
    }
}
