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

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.icon.IconPack;
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.style.Themes;
import io.github.naofum.mermaid4j.internal.text.FontSpec;
import io.github.naofum.mermaid4j.internal.text.TextMeasurer;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 1 回の描画のためのコンテキスト。スレッドをまたいで共有しない。
 */
public final class RenderContext {

    private final RenderConfig config;
    private final ThemePalette palette;
    private final TextMeasurer measurer;
    private final List<RenderWarning> warnings;
    private final long deadlineNanos;
    private final Map<String, IconPack> iconPacks;

    /**
     * @param config        解決済み設定
     * @param measurer      テキスト計測器
     * @param warnings      警告の追加先（可変リスト）
     * @param deadlineNanos 期限（{@link System#nanoTime()} 基準、無期限なら {@link Long#MAX_VALUE}）
     */
    public RenderContext(RenderConfig config, TextMeasurer measurer, List<RenderWarning> warnings, long deadlineNanos) {
        this(config, measurer, warnings, deadlineNanos, Map.of());
    }

    /**
     * @param config        解決済み設定
     * @param measurer      テキスト計測器
     * @param warnings      警告の追加先（可変リスト）
     * @param deadlineNanos 期限（{@link System#nanoTime()} 基準、無期限なら {@link Long#MAX_VALUE}）
     * @param iconPacks     登録済みアイコンパック（prefix から IconPack）
     */
    public RenderContext(RenderConfig config, TextMeasurer measurer, List<RenderWarning> warnings,
                          long deadlineNanos, Map<String, IconPack> iconPacks) {
        this.config = config;
        this.palette = Themes.of(config.theme());
        this.measurer = measurer;
        this.warnings = warnings;
        this.deadlineNanos = deadlineNanos;
        this.iconPacks = iconPacks == null ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(iconPacks));
    }

    public RenderConfig config() {
        return config;
    }

    public ThemePalette palette() {
        return palette;
    }

    public TextMeasurer measurer() {
        return measurer;
    }

    public List<RenderWarning> warnings() {
        return warnings;
    }

    public long deadlineNanos() {
        return deadlineNanos;
    }

    /** 登録済みのアイコンパック（prefix から IconPack への不変マップ）。 */
    public Map<String, IconPack> iconPacks() {
        return iconPacks;
    }

    public String fontFamily() {
        return config.fontFamily();
    }

    public FontSpec baseFont() {
        return FontSpec.normal(config.fontSize());
    }

    /** 割り込みとタイムアウトを確認する。 */
    public void checkDeadline() {
        if (Thread.currentThread().isInterrupted()) {
            throw new MermaidRenderException("Rendering interrupted");
        }
        if (deadlineNanos != Long.MAX_VALUE && System.nanoTime() - deadlineNanos > 0) {
            throw new MermaidRenderException("Rendering timed out");
        }
    }
}
