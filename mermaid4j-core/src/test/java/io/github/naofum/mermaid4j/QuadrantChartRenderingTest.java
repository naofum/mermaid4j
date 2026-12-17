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

class QuadrantChartRenderingTest {

    private static final String SAMPLE = """
            ---
            title: Front Matter のタイトル
            ---
            quadrantChart
              title キャンペーンの到達度と反応
              x-axis 低い到達度 --> 高い到達度
              y-axis 低い反応 --> 高い反応
              quadrant-1 拡大すべき
              quadrant-2 宣伝が必要
              quadrant-3 再評価
              quadrant-4 改善の余地
              Campaign A: [0.30, 0.60]
              Campaign B:::boost: [0.45, 0.23] radius: 10
              Campaign C:::boost: [0.57, 0.69] color: #ff3300
              classDef boost color: #109060, radius: 7, stroke-color: #310085, stroke-width: 2px
            """;

    @Test
    void rendersQuadrantChartWithTitleAxesQuadrantsPointsAndStyles() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render(SAMPLE);
        assertThat(d.type()).isEqualTo(DiagramType.QUADRANTCHART);
        assertThat(d.warnings()).isEmpty();
        var doc = TestSupport.parse(d.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent())
                .isEqualTo("キャンペーンの到達度と反応");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("低い到達度", "高い到達度", "低い反応", "高い反応", "拡大すべき", "宣伝が必要",
                "再評価", "改善の余地", "Campaign A", "Campaign B", "Campaign C");
        assertThat(text).doesNotContain("Front Matter");
        assertThat(d.svg()).contains("#109060").contains("#ff3300");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void minimalChartAndTitleFormsWork() throws Exception {
        MermaidRenderer r = MermaidRenderer.create();
        MermaidDiagram empty = r.render("quadrantChart\n");
        assertThat(empty.type()).isEqualTo(DiagramType.QUADRANTCHART);
        assertThat(empty.warnings()).isEmpty();
        TestSupport.assertCompatibleSvg(empty);
        TestSupport.assertPng(empty.png(1.0), empty.width(), empty.height());

        MermaidDiagram fm = r.render("---\ntitle: Front\n---\nquadrantChart\n  A: [0.2, 0.8]\n");
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(fm.svg()), "title").get(0)
                .getTextContent()).isEqualTo("Front");
        MermaidDiagram internal = r.render("---\ntitle: Front\n---\nquadrantChart\n  title: 内部\n  A: [0.2, 0.8]\n");
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(internal.svg()), "title").get(0)
                .getTextContent()).isEqualTo("内部");
        MermaidDiagram last = r.render("quadrantChart\n  title 一つ目\n  title: 二つ目\n  A: [0.2, 0.8]\n");
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(last.svg()), "title").get(0)
                .getTextContent()).isEqualTo("二つ目");
        MermaidDiagram cleared = r.render("---\ntitle: Front\n---\nquadrantChart\n  title\n  A: [0.2, 0.8]\n");
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(cleared.svg()), "title")).isEmpty();
        TestSupport.assertCompatibleSvg(fm);
    }

    @Test
    void quotedAxisLabelsHtmlWarningsEntitiesAndCjkAreHandled() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render("""
                quadrantChart
                  title 年表<br>テスト
                  x-axis <b>低い</b> --> "高い #9829;"
                  y-axis "下 \\"引用\\"" --> 上
                  quadrant-1 <i>右上</i>
                  quadrant-2 左上
                  Point A<br>二行目: [0.5, 0.5]
                """);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("低い", "高い", "♥", "下 \"引用\"", "上", "右上", "左上", "Point A", "二行目");
        assertThat(d.svg()).doesNotContain("<b>").doesNotContain("<i>");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void invalidStylesAndUnknownClassesWarnAndAreIgnored() throws Exception {
        MermaidRenderer r = MermaidRenderer.create();
        String base = "quadrantChart\n  Point A: [0.5, 0.5]\n";
        String baseSvg = r.render(base).svg();
        MermaidDiagram styled = r.render(
                "quadrantChart\n  Point A: [0.5, 0.5] color: notacolor, radius: 0, unknown: x\n");
        assertThat(styled.warnings()).extracting(RenderWarning::code)
                .contains(WarningCodes.STYLE_UNSUPPORTED);
        assertThat(styled.svg()).isEqualTo(baseSvg);
        TestSupport.assertCompatibleSvg(styled);
        MermaidDiagram unknownClass = r.render("quadrantChart\n  Point A:::missing: [0.5, 0.5]\n");
        assertThat(unknownClass.warnings()).extracting(RenderWarning::code)
                .contains(WarningCodes.REFERENCE_UNKNOWN);
        assertThat(unknownClass.svg()).isEqualTo(baseSvg);
        TestSupport.assertCompatibleSvg(unknownClass);
    }

    @Test
    void unsupportedConfigWarnsAndIsIgnored() throws Exception {
        String plain = "quadrantChart\n  A: [0.2, 0.8]\n";
        String configured = """
                ---
                config:
                  quadrantChart:
                    chartWidth: 400
                    chartHeight: 400
                    pointRadius: 3
                  themeVariables:
                    quadrant1Fill: "#ff0000"
                ---
                """ + plain;
        MermaidRenderer r = MermaidRenderer.create();
        MermaidDiagram d = r.render(configured);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.CONFIG_UNKNOWN_KEY);
        assertThat(d.svg()).isEqualTo(r.render(plain).svg());
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void invalidQuadrantInputsReportErrors() {
        List<String> invalid = List.of(
                "quadrantChart extra\n",
                "quadrantChart\n  x-axis\n",
                "quadrantChart\n  x-axis --> High\n",
                "quadrantChart\n  x-axis Low -->\n",
                "quadrantChart\n  x-axis \"Low\n",
                "quadrantChart\n  y-axis \"unterminated --> Top\n",
                "quadrantChart\n  quadrant-5 Bad\n",
                "quadrantChart\n  quadrant-1\n",
                "quadrantChart\n  Point A [0.5, 0.5]\n",
                "quadrantChart\n  : [0.5, 0.5]\n",
                "quadrantChart\n  Point A: 0.5, 0.5\n",
                "quadrantChart\n  Point A: [0.5]\n",
                "quadrantChart\n  Point A: [0.5, 0.5\n",
                "quadrantChart\n  Point A: [abc, 0.5]\n",
                "quadrantChart\n  Point A: [-0.1, 0.5]\n",
                "quadrantChart\n  Point A: [0.5, 1.1]\n",
                "quadrantChart\n  Point A: [NaN, 0.5]\n",
                "quadrantChart\n  Point A: [Infinity, 0.5]\n",
                "quadrantChart\n  Point::: : [0.5, 0.5]\n",
                "quadrantChart\n  Point:::a b: [0.5, 0.5]\n",
                "quadrantChart\n  Point:::a:::b: [0.5, 0.5]\n",
                "quadrantChart\n  classDef\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(MermaidParseException.class);
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "quadrantChart\n  Point A: [0.5, 0.5]\n  Point B: [0.5, 1.5]\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("line 3");
    }

    @Test
    void limitsAreEnforced() {
        StringBuilder points = new StringBuilder("quadrantChart\n");
        for (int i = 0; i < 1_001; i++) {
            points.append("  P").append(i).append(": [0.5, 0.5]\n");
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(points.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum point count");

        StringBuilder classes = new StringBuilder("quadrantChart\n");
        for (int i = 0; i < 201; i++) {
            classes.append("  classDef c").append(i).append(" color: #109060\n");
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(classes.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum class definition count");
    }
}
