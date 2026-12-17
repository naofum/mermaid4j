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

class RadarRenderingTest {

    private static final String SAMPLE = """
            ---
            title: "Front Matter"
            ---
            radar
              title "Grades"
              axis m["Math"], s["Science"], e["English"]
              axis h["History"], g["Geography"], a["Art"]
              curve a["Alice"]{85, 90, 80, 70, 75, 90}
              curve b["Bob"]{70, 75, 85, 80, 90, 85}
              max 100
              min 0
            """;

    @Test
    void rendersRadarAxesCurvesOptionsLegendTitleAndCjk() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render(SAMPLE);
        assertThat(d.type()).isEqualTo(DiagramType.RADAR);
        assertThat(d.warnings()).isEmpty();
        var doc = TestSupport.parse(d.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent()).isEqualTo("Grades");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("Math", "Science", "English", "History", "Geography", "Art", "Alice", "Bob");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);

        MermaidDiagram keyed = MermaidRenderer.create().render("""
                radar-beta
                  axis 速度["速度"], 品質["品質"], コスト["コスト"]
                  curve c1["CJK"]{速度: 4, 品質: 3, コスト: 2}
                """);
        assertThat(keyed.type()).isEqualTo(DiagramType.RADAR);
        assertThat(keyed.warnings()).isEmpty();
        assertThat(TestSupport.allText(TestSupport.parse(keyed.svg())))
                .contains("速度", "品質", "コスト", "CJK");
        TestSupport.assertCompatibleSvg(keyed);
        TestSupport.assertPng(keyed.png(1.0), keyed.width(), keyed.height());
    }

    @Test
    void bothHeadersShareOutputAndTitleFallbackAndEmptyTitleWork() throws Exception {
        String body = """
                  axis A, B, C
                  curve c1{1, 2, 3}
                  curve c2{3, 2, 1}
                """;
        MermaidRenderer r = MermaidRenderer.create();
        MermaidDiagram a = r.render("radar\n" + body);
        MermaidDiagram b = r.render("RADAR-BETA;\n" + body);
        assertThat(a.type()).isEqualTo(DiagramType.RADAR);
        assertThat(a.svg()).isEqualTo(b.svg());
        assertThat(a.warnings()).isEmpty();
        TestSupport.assertCompatibleSvg(a);
        TestSupport.assertPng(a.png(1.0), a.width(), a.height());

        MermaidDiagram fallback = r.render("---\ntitle: フロント\n---\nradar\n" + body);
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(fallback.svg()), "title").get(0)
                .getTextContent()).isEqualTo("フロント");
        MermaidDiagram empty = r.render("---\ntitle: 消す\n---\nradar\ntitle \"\"\n" + body);
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(empty.svg()), "title")).isEmpty();
    }

    @Test
    void htmlWarningsAndUnknownRadarConfigAreHandled() throws Exception {
        String plain = "---\ntitle: T\n---\nradar\naxis A, B, C\ncurve c{1, 2, 3}\n";
        MermaidRenderer r = MermaidRenderer.create();
        MermaidDiagram d = r.render("""
                ---
                title: T
                config:
                  radar:
                    curveTension: 0.2
                  themeVariables:
                    radarColor: "#ff0000"
                ---
                radar
                  axis a["<b>A</b>"], b["B"], c["C"]
                  curve c["<i>Series</i>"]{1, 2, 3}
                """);
        assertThat(d.warnings()).extracting(RenderWarning::code)
                .contains(WarningCodes.HTML_IGNORED, WarningCodes.CONFIG_UNKNOWN_KEY);
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("A", "Series");
        assertThat(d.svg()).doesNotContain("<b>").doesNotContain("<i>");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());

        MermaidDiagram configured = r.render("---\ntitle: T\nconfig:\n  radar:\n    curveTension: 0.2\n---\n"
                + "radar\naxis A, B, C\ncurve c{1, 2, 3}\n");
        assertThat(configured.warnings()).extracting(RenderWarning::code)
                .contains(WarningCodes.CONFIG_UNKNOWN_KEY);
        assertThat(configured.svg()).isEqualTo(r.render(plain).svg());
    }

    @Test
    void invalidSyntaxAndLimitsReportErrors() {
        List<String> invalid = List.of(
                "radar extra\naxis A,B,C\ncurve c{1,2,3}\n",
                "radar\naxis A,B\ncurve c{1,2}\n",
                "radar\naxis A,B,C\n",
                "radar\naxis A,B,C\ncurve c{1,2}\n",
                "radar\naxis A,B,C\ncurve c{A:1,B:2}\n",
                "radar\naxis A,B,C\ncurve c{A:1,B:2,C:3,4}\n",
                "radar\naxis A,B,C\ncurve c{1,NaN,3}\n",
                "radar\naxis A,B,C\ncurve c{1,2,3}\nticks 0\n",
                "radar\naxis A,B,C\ncurve c{1,2,3}\nmin 5\nmax 1\n",
                "radar\naxis A,B,C\ncurve c{1,2,3}\ngraticule square\n",
                "radar\naxis A,B,C\ncurve c{1,2,3}\nshowLegend maybe\n",
                "radar\naxis A,B,C\ncurve c{1,2,3}\nunknown 1\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(MermaidParseException.class);
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render("radar\naxis A,B,C\ncurve c{1,2}\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("line 3");
        assertThatThrownBy(() -> MermaidRenderer.create().render("radar\naxis A,B,C\ncurve c{A:1,B:2}\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("missing axis: C");
    }
}
