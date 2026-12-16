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
    void nestedSubgraphAndDirectionAreExplicitErrors() {
        String nested = "flowchart TB\n  subgraph outer [外]\n    subgraph inner [内]\n      A --> B\n    end\n  end\n";
        assertThatThrownBy(() -> MermaidRenderer.create().render(nested))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("nested")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(3));
        String direction = "flowchart TB\n  subgraph s [S]\n    direction LR\n    A --> B\n  end\n";
        assertThatThrownBy(() -> MermaidRenderer.create().render(direction))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("direction")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(3));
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
    void unsupportedSubgraphEndpointIsAnError() {
        String source = "flowchart TB\n  subgraph s [S]\n    A --> B\n  end\n  s --> C\n";
        assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("subgraph");
    }

    @Test
    void unsupportedFlowchartSyntaxIsRejectedNotMisparsed() {
        assertThatThrownBy(() -> MermaidRenderer.create().render("flowchart-elk LR\n  A --> B\n"))
                .isInstanceOf(UnsupportedDiagramException.class);
        assertThatThrownBy(() -> MermaidRenderer.create().render("flowchart LR\n  accTitle: title\n  A --> B\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unsupported syntax");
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
