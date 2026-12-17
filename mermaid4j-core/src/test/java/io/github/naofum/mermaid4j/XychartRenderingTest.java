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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class XychartRenderingTest {

    private static final String SAMPLE = """
            ---
            title: Front Matter タイトル
            ---
            xychart
              title "売上推移"
              x-axis "四半期" [Q1, Q2, Q3, Q4]
              y-axis "売上 (百万円)" 0 --> 100
              bar "売上" [20, 45, 70, 90]
              line "傾向" [15, 40, 65, 95]
            """;

    @Test
    void rendersBarsLinesAxesLegendTitleAndCjk() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render(SAMPLE);
        assertThat(d.type()).isEqualTo(DiagramType.XYCHART);
        assertThat(d.warnings()).isEmpty();
        var doc = TestSupport.parse(d.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent()).isEqualTo("売上推移");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("Q1", "Q2", "Q3", "Q4", "四半期", "売上 (百万円)", "売上", "傾向",
                "0", "25", "50", "75", "100");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void bothHeadersAndOrientationsWorkWithFrontMatterTitleFallback() throws Exception {
        String body = """
                  x-axis [A, B]
                  line [1, 3]
                """;
        MermaidRenderer r = MermaidRenderer.create();
        MermaidDiagram a = r.render("xychart\n" + body);
        MermaidDiagram b = r.render("XYCHART-BETA;\n" + body);
        assertThat(a.type()).isEqualTo(DiagramType.XYCHART);
        assertThat(a.svg()).isEqualTo(b.svg());
        assertThat(a.warnings()).isEmpty();
        TestSupport.assertCompatibleSvg(a);
        TestSupport.assertPng(a.png(1.0), a.width(), a.height());

        String horizontalBody = """
                  x-axis [A, B]
                  line [1, 3]
                """;
        MermaidDiagram vertical = r.render("xychart vertical\n" + horizontalBody);
        MermaidDiagram horizontal = r.render("xychart horizontal\n" + horizontalBody);
        assertThat(vertical.svg()).isEqualTo(a.svg());
        assertThat(horizontal.svg()).isNotEqualTo(vertical.svg());
        TestSupport.assertCompatibleSvg(horizontal);

        MermaidDiagram fallback = r.render("---\ntitle: フロント\n---\nxychart\nline [1, 2]\n");
        var doc = TestSupport.parse(fallback.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent()).isEqualTo("フロント");

        MermaidDiagram emptyTitle = r.render("---\ntitle: 消す\n---\nxychart\ntitle \"\"\nline [1, 2]\n");
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(emptyTitle.svg()), "title")).isEmpty();
    }

    @Test
    void htmlWarningsAndUnknownConfigAreHandled() throws Exception {
        String plain = "---\ntitle: T\n---\nxychart\nx-axis [A, B]\nline [1, 2]\n";
        MermaidDiagram d = MermaidRenderer.create().render("""
                ---
                title: T
                config:
                  xyChart:
                    width: 900
                    showDataLabel: true
                  themeVariables:
                    titleColor: "#ff0000"
                ---
                xychart
                  x-axis ["<b>A</b>", B]
                  line "<i>Sales</i>" [1, 2]
                """);
        assertThat(d.warnings()).extracting(RenderWarning::code)
                .contains(WarningCodes.HTML_IGNORED, WarningCodes.CONFIG_UNKNOWN_KEY);
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("A", "Sales", "1", "2");
        assertThat(d.svg()).doesNotContain("<b>").doesNotContain("<i>");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
        MermaidRenderer r = MermaidRenderer.create();
        MermaidDiagram configured = r.render("""
                ---
                title: T
                config:
                  xyChart:
                    width: 900
                ---
                xychart
                  x-axis [A, B]
                  line [1, 2]
                """);
        assertThat(configured.warnings()).extracting(RenderWarning::code)
                .contains(WarningCodes.CONFIG_UNKNOWN_KEY);
        assertThat(configured.svg()).isEqualTo(r.render(plain).svg());
    }

    @Test
    void invalidSyntaxAndUnsupportedPointLabelsReportErrors() {
        List<String> invalid = List.of(
                "xychart\n",
                "xychart gamma\nline [1]\n",
                "xychart\ntitle A B\nline [1]\n",
                "xychart\nx-axis [a]\nline [1, 2]\n",
                "xychart\nline [1, 2]\nbar [1]\n",
                "xychart\nline [540 \"PaLM\"]\n",
                "xychart\nbar [1, 0]\nline [1, NaN]\n",
                "xychart\ndiagonal [1]\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(MermaidParseException.class);
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render("xychart\nline [540 \"PaLM\", 100]\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("line 2");
        assertThatThrownBy(() -> MermaidRenderer.create().render("xychart\nx-axis [A, B]\nline [1]\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("line 3");
    }
}
