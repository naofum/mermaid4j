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

import io.github.naofum.mermaid4j.internal.text.FontSpec;
import io.github.naofum.mermaid4j.internal.text.ResolvedFont;
import io.github.naofum.mermaid4j.internal.text.TextMeasurer;
import io.github.naofum.mermaid4j.internal.text.TextMetrics;

import java.awt.Font;

/**
 * 環境に依存しない固定幅のテキスト計測器（テスト専用）。
 */
public final class StubTextMeasurer implements TextMeasurer {

    public StubTextMeasurer() {
    }

    @Override
    public TextMetrics measure(FontSpec font, String text) {
        double scale = font.size() / 16.0;
        double width = text.codePointCount(0, text.length()) * 8.0 * scale;
        return new TextMetrics(width, 12.0 * scale, 4.0 * scale, 20.0 * scale);
    }

    @Override
    public ResolvedFont resolve(FontSpec font) {
        int style = Font.PLAIN | (font.bold() ? Font.BOLD : 0) | (font.italic() ? Font.ITALIC : 0);
        return new ResolvedFont(new Font("SansSerif", style, 1).deriveFont((float) font.size()), "SansSerif");
    }
}
