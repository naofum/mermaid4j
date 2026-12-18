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

import io.github.naofum.mermaid4j.AsciiCharset;
import io.github.naofum.mermaid4j.internal.ascii.TextCanvas.LineStyle;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextCanvasTest {

    @Test
    void rendersTrimmedTrailingSpacesAndKeepsLeadingSpaces() {
        TextCanvas canvas = new TextCanvas(AsciiCharset.UNICODE);
        canvas.put(2, 0, "hello");
        assertThat(canvas.render()).isEqualTo("  hello\n");
    }

    @Test
    void drawsBoxCornersAndMergesCrossingLines() {
        TextCanvas canvas = new TextCanvas(AsciiCharset.UNICODE);
        canvas.drawBox(0, 0, 5, 3, LineStyle.SOLID);
        canvas.hline(2, 6, 1, LineStyle.SOLID);
        canvas.vline(3, 0, 2, LineStyle.SOLID);
        assertThat(canvas.render()).isEqualTo("""
                ┌──┬┐
                │ ─┼┼──
                └──┴┘
                """);
    }

    @Test
    void usesAsciiGlyphsInAsciiCharset() {
        TextCanvas canvas = new TextCanvas(AsciiCharset.ASCII);
        canvas.drawBox(0, 0, 5, 3, LineStyle.SOLID);
        canvas.hline(1, 4, 1, LineStyle.DOTTED);
        canvas.vline(0, 0, 2, LineStyle.THICK);
        assertThat(canvas.render()).isEqualTo("""
                +---+
                #...+
                +---+
                """);
    }

    @Test
    void handlesWideCharactersAndOverwrite() {
        TextCanvas canvas = new TextCanvas(AsciiCharset.UNICODE);
        canvas.put(0, 0, "太郎");
        assertThat(canvas.render()).isEqualTo("太郎\n");
        canvas.put(1, 0, "A");
        assertThat(canvas.render()).isEqualTo(" A郎\n");
        canvas.put(2, 0, "B");
        assertThat(canvas.render()).isEqualTo(" AB\n");
    }

    @Test
    void clearRectErasesWideCharactersAndLines() {
        TextCanvas canvas = new TextCanvas(AsciiCharset.UNICODE);
        canvas.put(0, 0, "日本語");
        canvas.drawBox(0, 1, 4, 3, LineStyle.SOLID);
        canvas.clearRect(1, 1, 2, 2);
        assertThat(canvas.render()).isEqualTo("""
                日本語
                ┌  ┐
                │  │
                └──┘
                """);
    }

    @Test
    void textCellsAreNotOverwrittenByLinesButSpacesAre() {
        TextCanvas canvas = new TextCanvas(AsciiCharset.UNICODE);
        canvas.put(0, 0, "A B");
        canvas.hline(0, 2, 0, LineStyle.SOLID);
        assertThat(canvas.render()).isEqualTo("A─B\n");
    }

    @Test
    void thickAndDottedStylesRenderAsExpected() {
        TextCanvas unicode = new TextCanvas(AsciiCharset.UNICODE);
        unicode.hline(0, 3, 0, LineStyle.DOTTED);
        unicode.vline(0, 1, 2, LineStyle.DOTTED);
        unicode.hline(0, 3, 3, LineStyle.THICK);
        unicode.vline(0, 4, 5, LineStyle.THICK);
        assertThat(unicode.render()).isEqualTo("""
                ┄┄┄┄
                ┊
                ┊
                ━━━━
                ┃
                ┃
                """);
    }

    @Test
    void controlCharactersAreReplacedWithSpaces() {
        TextCanvas canvas = new TextCanvas(AsciiCharset.ASCII);
        canvas.put(0, 0, "a\tb");
        assertThat(canvas.render()).isEqualTo("a b\n");
    }
}
