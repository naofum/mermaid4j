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

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import org.junit.jupiter.api.Test;

import java.awt.Font;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LabelNormalizerTest {

    static final class StubMeasurer implements TextMeasurer {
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

    private final StubMeasurer measurer = new StubMeasurer();
    private final FontSpec font = new FontSpec(16, false, false);

    @Test
    void brTagsBecomeLineBreaksAndHtmlIsStrippedWithWarning() {
        List<RenderWarning> warnings = new ArrayList<>();
        List<String> lines = LabelNormalizer.normalize("<b>太字</b><br>2行目<BR />3行目", 3, 5, warnings, measurer, font, 0);
        assertThat(lines).containsExactly("太字", "2行目", "3行目");
        assertThat(warnings).hasSize(1);
        assertThat(warnings.get(0).code()).isEqualTo(WarningCodes.HTML_IGNORED);
        assertThat(warnings.get(0).line()).isEqualTo(3);
        assertThat(warnings.get(0).column()).isEqualTo(5);
    }

    @Test
    void spacesAreNormalizedPerLine() {
        List<String> lines = LabelNormalizer.normalize("  a   b \t c  \n  d  ", 1, 1, null, measurer, font, 0);
        assertThat(lines).containsExactly("a b c", "d");
        assertThat(LabelNormalizer.normalize(null, 1, 1, null, measurer, font, 0)).containsExactly("");
        assertThat(LabelNormalizer.normalize("a\u3000\u3000b", 1, 1, null, measurer, font, 0)).containsExactly("a b");
    }

    @Test
    void wrappingBreaksAtSpacesAndCjkBoundariesWithoutLosingText() {
        // 1 文字 = 8px。幅 64px なら 8 文字まで。
        List<String> spaced = LabelNormalizer.normalize("one two three four", 1, 1, null, measurer, font, 72);
        assertThat(spaced).containsExactly("one two", "three", "four");
        assertThat(String.join(" ", spaced)).isEqualTo("one two three four");

        List<String> cjk = LabelNormalizer.normalize("あいうえおかきくけこ", 1, 1, null, measurer, font, 64);
        assertThat(cjk).containsExactly("あいうえおかきく", "けこ");
    }

    @Test
    void longUnbreakableTokenStaysOnOneLineAndWrappingCanBeDisabled() {
        String token = "a".repeat(40);
        assertThat(LabelNormalizer.normalize(token, 1, 1, null, measurer, font, 64)).containsExactly(token);
        assertThat(LabelNormalizer.normalize("one two three", 1, 1, null, measurer, font, 0))
                .containsExactly("one two three");
    }

    @Test
    void htmlTagsInsideQuotedTextWithoutLineBreakStillWarn() {
        List<RenderWarning> warnings = new ArrayList<>();
        List<String> lines = LabelNormalizer.normalize("<i>斜体</i>", 1, 1, warnings, measurer, font, 0);
        assertThat(lines).containsExactly("斜体");
        assertThat(warnings).extracting(RenderWarning::code).containsExactly(WarningCodes.HTML_IGNORED);
    }

    @Test
    void invalidXmlCharactersAreReplaced() {
        List<String> lines = LabelNormalizer.normalize("a\u0001b\u0000c", 1, 1, null, measurer, font, 0);
        assertThat(lines).containsExactly("a\uFFFDb\uFFFDc");
    }
}
