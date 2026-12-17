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
import io.github.naofum.mermaid4j.internal.geom.Rect;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FlowchartRenderingTest {

    @Test
    void rendersAllFourteenShapes() throws Exception {
        String source = """
                flowchart TB
                  a[四角] --> b(角丸)
                  b --> c([スタジアム])
                  c --> d[[サブルーチン]]
                  d --> e[(円柱)]
                  e --> f((円))
                  f --> g(((二重円)))
                  g --> h{菱形}
                  h --> i{{六角形}}
                  i --> j[/平行四辺形/]
                  j --> k[\\平行四辺形\\]
                  k --> l[/台形\\]
                  l --> m[\\台形/]
                  m --> n>非対称]
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        String text = TestSupport.allText(doc);
        for (String label : List.of("四角", "角丸", "スタジアム", "サブルーチン", "円柱", "円", "二重円", "菱形",
                "六角形", "平行四辺形", "台形", "非対称")) {
            assertThat(text).contains(label);
        }
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void rendersAllEdgeOperatorsAndLabels() throws Exception {
        String source = """
                flowchart LR
                  A -->|矢印| B
                  B ---|線| C
                  C -.->|点線矢印| D
                  D -.-|点線| E
                  E ==>|太線矢印| F
                  F ===|太線| G
                  G --o|円| H
                  H --x|クロス| I
                  I <-->|両矢印| J
                  J o--o|両円| K
                  K x--x|両クロス| L
                  L ~~~|不可視| M
                  M -- インライン --> N
                  N -. 点線インライン .-> O
                  O == 太線インライン ==> P
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        String text = TestSupport.allText(doc);
        for (String label : List.of("矢印", "線", "点線矢印", "点線", "太線矢印", "太線", "円", "クロス", "両矢印",
                "両円", "両クロス", "インライン", "点線インライン", "太線インライン")) {
            assertThat(text).contains(label);
        }
        assertThat(text).doesNotContain("不可視");
        assertThat(TestSupport.elementsByLocalName(doc, "path")).isNotEmpty();
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void supportsChainsAmpersandsSelfLoopsAndMultiEdges() throws Exception {
        String source = "flowchart LR\n  A --> B --> C\n  A & B --> C & D\n  C --> C\n  A --> C\n  A --> C\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("A").contains("B").contains("C").contains("D");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void directionsChangeAspectRatio() throws Exception {
        String template = "flowchart %s\n  A[開始] --> B[処理] --> C[終了]\n";
        MermaidDiagram tb = MermaidRenderer.create().render(template.formatted("TB"));
        MermaidDiagram bt = MermaidRenderer.create().render(template.formatted("BT"));
        MermaidDiagram lr = MermaidRenderer.create().render(template.formatted("LR"));
        MermaidDiagram rl = MermaidRenderer.create().render(template.formatted("RL"));
        assertThat(tb.height()).isGreaterThan(tb.width());
        assertThat(bt.height()).isGreaterThan(bt.width());
        assertThat(lr.width()).isGreaterThan(lr.height());
        assertThat(rl.width()).isGreaterThan(rl.height());
        assertThat(bt.width()).isEqualTo(tb.width());
        assertThat(lr.height()).isLessThan(tb.height());
        TestSupport.assertCompatibleSvg(tb);
        TestSupport.assertCompatibleSvg(bt);
        TestSupport.assertCompatibleSvg(lr);
        TestSupport.assertCompatibleSvg(rl);
    }

    @Test
    void subgraphsWithCrossClusterEdgesRenderWithoutOverlapErrors() throws Exception {
        String source = """
                flowchart TB
                  Start([開始]) --> A
                  subgraph front [フロントエンド]
                    A[画面] --> B[状態管理]
                  end
                  subgraph back [バックエンド]
                    C[API] --> D[(DB)]
                  end
                  B -->|HTTP| C
                  D --> End([終了])
                  A -.-> M[監視]
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        String text = TestSupport.allText(doc);
        assertThat(text).contains("フロントエンド").contains("バックエンド").contains("HTTP").contains("監視");
        // クラスタの背景矩形（角丸）が 2 つ以上ある
        long roundedRects = TestSupport.elementsByLocalName(doc, "rect").stream()
                .filter(r -> r.getAttribute("rx").equals("8")).count();
        assertThat(roundedRects).isGreaterThanOrEqualTo(2);
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void emptySubgraphProducesWarningAndIsNotDrawn() throws Exception {
        String source = "flowchart LR\n  subgraph empty [空]\n  end\n  A --> B\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.DIRECTIVE_IGNORED);
        assertThat(TestSupport.allText(TestSupport.parse(d.svg()))).doesNotContain("空");
    }

    @Test
    void stylesAndReferenceWarningsWork() throws Exception {
        String source = """
                flowchart LR
                  A[通常]:::important -->|成功| B[注意]
                  B -.-> C{分岐}
                  classDef important fill:#ffe0b2,stroke:#e65100,stroke-width:2px,color:#000000
                  class A,B important
                  style B fill:#fff9c4,stroke:#f9a825
                  linkStyle default stroke:#555555,stroke-width:1.5px
                  linkStyle 0 stroke:#d32f2f,stroke-width:2px
                  linkStyle 99 stroke:#000000
                  class Z unknownClass
                  style Z fill:#123456
                  style A fill:url(http://evil),bogus:1
                  click A "https://example.com"
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        List<String> codes = d.warnings().stream().map(RenderWarning::code).toList();
        assertThat(codes).contains(WarningCodes.DIRECTIVE_IGNORED, WarningCodes.REFERENCE_UNKNOWN,
                WarningCodes.STYLE_UNSUPPORTED);
        assertThat(codes.stream().filter(c -> c.equals(WarningCodes.REFERENCE_UNKNOWN)).count()).isGreaterThanOrEqualTo(3);
        String svg = d.svg();
        assertThat(svg).contains("fill=\"#ffe0b2\"").contains("fill=\"#fff9c4\"").contains("stroke=\"#e65100\"")
                .contains("stroke=\"#d32f2f\"");
        assertThat(svg).doesNotContain("evil").doesNotContain("https://example.com");
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void htmlInLabelsIsStrippedWithWarning() throws Exception {
        String source = "flowchart LR\n  A[\"<b>太字</b><br>2行目\"] --> B[通常]\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        String svg = d.svg();
        assertThat(svg).doesNotContain("&lt;b&gt;").doesNotContain("<b>");
        Document doc = TestSupport.parse(svg);
        String text = TestSupport.allText(doc);
        assertThat(text).contains("太字").contains("2行目");
    }

    @Test
    void semicolonsAndCommentsAreHandled() throws Exception {
        String source = "flowchart LR\n  %% comment\n  A[開始] --> B[中間]; B --> C[終了]\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("開始").contains("中間").contains("終了");
    }

    @Test
    void redeclarationUpdatesLabelAndKeepsPositions() throws Exception {
        String source = "flowchart LR\n  A[最初] --> B[次]\n  A[更新後]\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("更新後").doesNotContain("最初");
    }

    @Test
    void nestedSubgraphsDirectionsAndContainment() throws Exception {
        String source = """
                flowchart TB
                  subgraph outer [外側]
                    direction LR
                    subgraph left [左]
                      direction LR
                      A[開始] --> B[処理]
                    end
                    subgraph right [右]
                      direction TB
                      C[確認] --> D[完了]
                    end
                    left --> right
                  end
                  E[終了] --> outer
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        String text = TestSupport.allText(doc);
        assertThat(text).contains("外側", "左", "右", "開始", "処理", "確認", "完了", "終了");
        List<Element> clusters = TestSupport.elementsByLocalName(doc, "rect").stream()
                .filter(r -> r.getAttribute("rx").equals("8")).toList();
        assertThat(clusters).hasSize(3);
        Rect outer = rectOf(clusters.get(0));
        Rect left = rectOf(clusters.get(1));
        Rect right = rectOf(clusters.get(2));
        assertThat(containsRect(outer, left)).isTrue();
        assertThat(containsRect(outer, right)).isTrue();
        assertThat(left.intersects(right)).isFalse();
        assertThat(left.width()).isGreaterThan(left.height());
        assertThat(right.height()).isGreaterThan(right.width());
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    private static Rect rectOf(Element e) {
        return new Rect(Double.parseDouble(e.getAttribute("x")), Double.parseDouble(e.getAttribute("y")),
                Double.parseDouble(e.getAttribute("width")), Double.parseDouble(e.getAttribute("height")));
    }

    private static boolean containsRect(Rect outer, Rect inner) {
        return inner.x() >= outer.x() && inner.y() >= outer.y()
                && inner.right() <= outer.right() && inner.bottom() <= outer.bottom();
    }

    @Test
    void subgraphEndpointsAndSubgraphStylesRender() throws Exception {
        String source = """
                flowchart TB
                  subgraph front [フロント]
                    A[画面] --> B[状態]
                  end
                  subgraph back [バック]
                    C[API]
                  end
                  classDef accent fill:#e3f2fd,stroke:#1565c0,stroke-width:2px,color:#0d47a1
                  class front accent
                  style front stroke:#d32f2f
                  front --> back
                  back --> D[利用者]
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        String svg = d.svg();
        assertThat(svg).contains("fill=\"#e3f2fd\"").contains("stroke=\"#d32f2f\"").contains("fill=\"#0d47a1\"");
        Document doc = TestSupport.parse(svg);
        String text = TestSupport.allText(doc);
        assertThat(text).contains("フロント", "バック", "画面", "状態", "API", "利用者");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void emptySubgraphsAndTheirEdgesAreWarnedAndIgnored() throws Exception {
        String source = """
                flowchart LR
                  subgraph empty [空]
                  end
                  A --> B
                  A --> empty
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).extracting(RenderWarning::code)
                .contains(WarningCodes.DIRECTIVE_IGNORED, WarningCodes.REFERENCE_UNKNOWN);
        assertThat(TestSupport.allText(TestSupport.parse(d.svg()))).doesNotContain("空");
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void edgeIdsMarkersMinLengthAndStylesRender() throws Exception {
        String source = """
                flowchart LR
                  A e1@--> B
                  B e2@<-.-> C
                  C o==x D
                  D ----> E
                  classDef hot stroke:#1565c0,stroke-width:2px
                  class e1 hot
                  style e1 stroke:#2e7d32
                  linkStyle default stroke:#555555
                  linkStyle e1,2 stroke:#d32f2f,stroke-width:3px
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        String svg = d.svg();
        assertThat(svg).contains("stroke=\"#d32f2f\"").contains("stroke-width=\"3\"").contains("stroke=\"#555555\"");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void markdownEntityCodesAndAccessibilityRender() throws Exception {
        String source = """
                ---
                title: 視覚タイトル
                ---
                flowchart LR
                  accTitle: アクセシブル名
                  accDescr {
                    説明 1
                    説明 2
                  }
                  A["`**太字**と*斜体*の
                  2 行目`"] -->|"`**強調**`"| B["A #quot;q#quot; #9829; #lt;tag#gt; #bogus;"]
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        List<Element> titles = TestSupport.elementsByLocalName(doc, "title");
        assertThat(titles).hasSize(1);
        assertThat(titles.get(0).getTextContent()).isEqualTo("アクセシブル名");
        List<Element> descs = TestSupport.elementsByLocalName(doc, "desc");
        assertThat(descs).hasSize(1);
        assertThat(descs.get(0).getTextContent()).contains("説明 1").contains("説明 2");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("視覚タイトル", "太字", "斜体", "2 行目", "強調", "A \"q\" ♥ <tag> #bogus;");
        String svg = d.svg();
        assertThat(svg).contains("font-weight=\"bold\"").contains("font-style=\"italic\"");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void markdownSubgraphTitleAndInlineEdgeLabelRender() throws Exception {
        String source = """
                flowchart LR
                  subgraph s ["`**見出し**`"]
                    A -- "`**線**`" --> B
                  end
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("見出し", "線");
        assertThat(d.svg()).contains("font-weight=\"bold\"");
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void accessibilityDescriptionOnlyAndRepeatedTitle() throws Exception {
        MermaidDiagram onlyDesc = MermaidRenderer.create().render(
                "flowchart LR\n  accDescr: 説明のみ\n  A --> B\n");
        Document doc1 = TestSupport.parse(onlyDesc.svg());
        assertThat(TestSupport.elementsByLocalName(doc1, "title")).isEmpty();
        assertThat(TestSupport.elementsByLocalName(doc1, "desc")).hasSize(1);
        assertThat(TestSupport.elementsByLocalName(doc1, "desc").get(0).getTextContent()).isEqualTo("説明のみ");
        TestSupport.assertCompatibleSvg(onlyDesc);

        MermaidDiagram repeated = MermaidRenderer.create().render(
                "flowchart LR\n  accTitle: 旧タイトル\n  accTitle: 新タイトル\n  A --> B\n");
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(repeated.svg()), "title").get(0)
                .getTextContent()).isEqualTo("新タイトル");
        TestSupport.assertCompatibleSvg(repeated);
    }

    @Test
    void invalidFlowchartInputsReportUsefulErrors() {
        assertThatThrownBy(() -> MermaidRenderer.create().render("flowchart LR\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("no nodes");
        assertThatThrownBy(() -> MermaidRenderer.create().render("flowchart LR\n  subgraph s [S]\n    A --> B\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unclosed subgraph")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(2));
        assertThatThrownBy(() -> MermaidRenderer.create().render("flowchart LR\n  A[unterminated --> B\n"))
                .isInstanceOf(MermaidParseException.class)
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(2));
        assertThatThrownBy(() -> MermaidRenderer.create().render("flowchart LR\n  end\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unexpected 'end'");
        assertThatThrownBy(() -> MermaidRenderer.create().render("flowchart LR\n  A --> \n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("line 2");
        assertThatThrownBy(() -> MermaidRenderer.create().render("flowchart LR\n  A -->|unterminated B\n"))
                .isInstanceOf(MermaidParseException.class);
    }

    @Test
    void p1SubgraphAndSyntaxErrorsReportLines() {
        String selfEdge = "flowchart TB\n  subgraph s [S]\n    A --> B\n  end\n  s --> s\n";
        assertThatThrownBy(() -> MermaidRenderer.create().render(selfEdge))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("subgraph")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(5));
        String descendant = "flowchart TB\n  subgraph s [S]\n    A --> B\n  end\n  s --> A\n";
        assertThatThrownBy(() -> MermaidRenderer.create().render(descendant))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("subgraph")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(5));
        String tooLong = "flowchart LR\n  A " + "-".repeat(12) + "> B\n";
        assertThatThrownBy(() -> MermaidRenderer.create().render(tooLong))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("minimum link length")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(2));
        String duplicateEdgeId = "flowchart LR\n  A e1@--> B\n  B e1@--> C\n";
        assertThatThrownBy(() -> MermaidRenderer.create().render(duplicateEdgeId))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Duplicate")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(3));
        String topDirection = "flowchart LR\n  direction TB\n  A --> B\n";
        assertThatThrownBy(() -> MermaidRenderer.create().render(topDirection))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("direction")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(2));
        String emptyAcc = "flowchart LR\n  accTitle:\n  A --> B\n";
        assertThatThrownBy(() -> MermaidRenderer.create().render(emptyAcc))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("accTitle")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(2));
    }

    @Test
    void unsupportedFlowchartSyntaxIsRejectedNotMisparsed() {
        assertThatThrownBy(() -> MermaidRenderer.create().render("flowchart-elk LR\n  A --> B\n"))
                .isInstanceOf(UnsupportedDiagramException.class);
        assertThatThrownBy(() -> MermaidRenderer.create().render("flowchart LR\n  A --> B\n  end\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unexpected 'end'");
    }

    @Test
    void sourceConfigCurvesAllRender() throws Exception {
        for (String curve : List.of("basis", "linear", "step", "stepBefore", "stepAfter")) {
            String source = "---\nconfig:\n  flowchart:\n    curve: " + curve + "\n---\nflowchart TD\n  A --> B{判定}\n  B -->|Yes| C\n  B -->|No| D\n";
            MermaidDiagram d = MermaidRenderer.create().render(source);
            assertThat(d.warnings()).as("curve %s", curve).isEmpty();
            TestSupport.assertCompatibleSvg(d);
            TestSupport.assertPng(d.png(1.0), d.width(), d.height());
        }
    }
}
