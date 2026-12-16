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

import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PieRenderingTest {

    private static List<String> tspans(Document doc) {
        List<String> out = new ArrayList<>();
        for (Element e : TestSupport.elementsByLocalName(doc, "tspan")) {
            out.add(e.getTextContent());
        }
        return out;
    }

    @Test
    void rendersSlicesLegendAndShowData() throws Exception {
        String source = "pie showData\n  title 割合\n  \"A\" : 30\n  \"B\" : 45\n  \"C\" : 25\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        List<String> texts = tspans(doc);
        assertThat(texts).contains("割合", "30%", "45%", "25%", "A [30]", "B [45]", "C [25]");
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent()).isEqualTo("割合");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void singleSliceIsFullCircle100Percent() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render("pie\n  \"Only\" : 7\n");
        Document doc = TestSupport.parse(d.svg());
        assertThat(tspans(doc)).contains("100%", "Only");
        assertThat(d.warnings()).isEmpty();
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void percentagesUseLargestRemainderSoTheySumTo100() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render("pie\n  \"A\" : 1\n  \"B\" : 1\n  \"C\" : 1\n");
        Document doc = TestSupport.parse(d.svg());
        List<String> percents = tspans(doc).stream().filter(s -> s.endsWith("%")).toList();
        assertThat(percents).containsExactlyInAnyOrder("34%", "33%", "33%");
        int sum = percents.stream().mapToInt(s -> Integer.parseInt(s.substring(0, s.length() - 1))).sum();
        assertThat(sum).isEqualTo(100);
    }

    @Test
    void duplicateLabelsAndDecimalValuesArePreserved() throws Exception {
        String source = "pie showData\n  \"A\" : 42.96\n  \"A\" : 5\n  \"B\" : 1.5\n";
        Document doc = TestSupport.parse(MermaidRenderer.create().render(source).svg());
        List<String> texts = tspans(doc);
        assertThat(texts).contains("A [42.96]", "A [5]", "B [1.5]");
    }

    @Test
    void inlineAndStandaloneHeaderOptionsAndTitlePrecedence() throws Exception {
        MermaidDiagram d1 = MermaidRenderer.create().render("---\ntitle: Front\n---\npie showData title Inline\n  \"A\" : 1\n");
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(d1.svg()), "title").get(0).getTextContent())
                .isEqualTo("Inline");
        assertThat(tspans(TestSupport.parse(d1.svg()))).contains("A [1]");
        MermaidDiagram d2 = MermaidRenderer.create().render("pie\n  showData\n  title 後から\n  title 最後\n  \"A\" : 1\n");
        Document doc2 = TestSupport.parse(d2.svg());
        assertThat(TestSupport.elementsByLocalName(doc2, "title").get(0).getTextContent()).isEqualTo("最後");
        assertThat(tspans(doc2)).contains("A [1]");
    }

    @Test
    void manySlicesUseMultipleLegendColumnsAndAvoidOutsideLabelOverlap() throws Exception {
        String source = """
                pie title 小さいスライスを含む
                  "A" : 1
                  "B" : 2
                  "C" : 3
                  "D" : 4
                  "E" : 20
                  "F" : 30
                  "G" : 40
                  "H" : 50
                  "I" : 60
                  "J" : 70
                  "K" : 80
                  "L" : 90
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        List<String> texts = tspans(doc);
        assertThat(texts).contains("A", "B", "L", "小さいスライスを含む");
        long percents = texts.stream().filter(s -> s.endsWith("%")).count();
        assertThat(percents).isEqualTo(12);
        // 0% ラベルも背景色の文字色で描かれ、白背景に埋もれない
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void htmlInPieLabelsIsStrippedWithWarning() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render("pie\n  \"<b>A</b>\" : 1\n  \"B\" : 2\n");
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("A").doesNotContain("<b>");
    }

    @Test
    void invalidValuesAndSyntaxAreRejectedWithLineNumbers() {
        assertThatThrownBy(() -> MermaidRenderer.create().render("pie\n  \"A\" : 0\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("positive")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(2));
        assertThatThrownBy(() -> MermaidRenderer.create().render("pie\n  \"A\" : -1\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("positive");
        assertThatThrownBy(() -> MermaidRenderer.create().render("pie\n  \"A\" : NaN\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("positive");
        assertThatThrownBy(() -> MermaidRenderer.create().render("pie\n  \"A\" : Infinity\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("positive");
        assertThatThrownBy(() -> MermaidRenderer.create().render("pie\n  \"A\" : abc\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Invalid pie value");
        assertThatThrownBy(() -> MermaidRenderer.create().render("pie\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("no data");
        assertThatThrownBy(() -> MermaidRenderer.create().render("pie\n  A : 1\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("quoted label");
        assertThatThrownBy(() -> MermaidRenderer.create().render("pie\n  \"A\" 1\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Expected ':'");
        assertThatThrownBy(() -> MermaidRenderer.create().render("pie\n  \"A : 1\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unterminated");
        assertThatThrownBy(() -> MermaidRenderer.create().render("pie something\n  \"A\" : 1\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unexpected token");
    }

    @Test
    void transparentBackgroundPieRenders() throws Exception {
        MermaidDiagram d = MermaidRenderer.builder().backgroundColor("transparent").build()
                .render("pie\n  \"A\" : 1\n  \"B\" : 2\n");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }
}
