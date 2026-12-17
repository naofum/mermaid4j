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
package io.github.naofum.mermaid4j.internal.flowchart;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import io.github.naofum.mermaid4j.internal.style.StyleOverrides;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FlowchartP1ParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static FlowchartModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return FlowchartParser.parse(pre, ctx());
    }

    @Test
    void parsesEdgeMarkersMinLengthAndIds() {
        String source = """
                flowchart LR
                  A e1@--> B
                  B e2@<-.-> C
                  C e3@o==x D
                  D e4@---> E
                  E e5@----> F
                  F e6@-..-> G
                  G e7@===> H
                  H e8@<--- I
                  I e9@--- J
                  J e10@----> K
                """;
        FlowchartModel model = parse(source);
        List<FlowEdge> edges = model.edges();
        assertThat(edges).hasSize(10);
        assertThat(edges).extracting(FlowEdge::id).containsExactly("e1", "e2", "e3", "e4", "e5", "e6", "e7", "e8",
                "e9", "e10");

        FlowEdge e1 = edges.get(0);
        assertThat(e1.style().line()).isEqualTo(LineStyle.SOLID);
        assertThat(e1.style().start()).isEqualTo(Marker.NONE);
        assertThat(e1.style().end()).isEqualTo(Marker.ARROW);
        assertThat(e1.minLength()).isEqualTo(1);

        FlowEdge e2 = edges.get(1);
        assertThat(e2.style().line()).isEqualTo(LineStyle.DOTTED);
        assertThat(e2.style().start()).isEqualTo(Marker.ARROW);
        assertThat(e2.style().end()).isEqualTo(Marker.ARROW);
        assertThat(e2.minLength()).isEqualTo(1);

        FlowEdge e3 = edges.get(2);
        assertThat(e3.style().line()).isEqualTo(LineStyle.THICK);
        assertThat(e3.style().start()).isEqualTo(Marker.CIRCLE);
        assertThat(e3.style().end()).isEqualTo(Marker.CROSS);
        assertThat(e3.minLength()).isEqualTo(1);

        assertThat(edges.get(3).minLength()).isEqualTo(2);
        assertThat(edges.get(4).minLength()).isEqualTo(3);
        assertThat(edges.get(5).style().line()).isEqualTo(LineStyle.DOTTED);
        assertThat(edges.get(5).minLength()).isEqualTo(2);
        assertThat(edges.get(6).style().line()).isEqualTo(LineStyle.THICK);
        assertThat(edges.get(6).minLength()).isEqualTo(2);
        assertThat(edges.get(7).style().start()).isEqualTo(Marker.ARROW);
        assertThat(edges.get(7).style().end()).isEqualTo(Marker.NONE);
        assertThat(edges.get(7).minLength()).isEqualTo(1);
        assertThat(edges.get(8).style().start()).isEqualTo(Marker.NONE);
        assertThat(edges.get(8).style().end()).isEqualTo(Marker.NONE);
        assertThat(edges.get(9).minLength()).isEqualTo(3);
    }

    @Test
    void parsesInlineLabelsWithMinLengthAndMarkdown() {
        FlowchartModel model = parse("""
                flowchart LR
                  A -- ラベル --> B
                  B -- No ----> C
                  C == 太線 ==> D
                  D -->|"`**強調**`"| E
                  E --> F["`**太字**と*斜体*`"]
                """);
        List<FlowEdge> edges = model.edges();
        assertThat(edges).hasSize(5);
        assertThat(edges.get(0).label()).isEqualTo("ラベル");
        assertThat(edges.get(0).minLength()).isEqualTo(1);
        assertThat(edges.get(1).label()).isEqualTo("No");
        assertThat(edges.get(1).minLength()).isEqualTo(3);
        assertThat(edges.get(2).label()).isEqualTo("太線");
        assertThat(edges.get(2).minLength()).isEqualTo(1);
        assertThat(edges.get(3).label()).isEqualTo("\"`**強調**`\"");
        assertThat(edges.get(4).label()).isNull();
        FlowNode f = model.node("F");
        assertThat(f.label()).isEqualTo("`**太字**と*斜体*`");
    }

    @Test
    void parsesNestedSubgraphsDirectionsStylesAndEndpoints() {
        FlowchartModel model = parse("""
                flowchart TB
                  accTitle: アクセシブルタイトル
                  accDescr {
                    説明 1
                    説明 2
                  }
                  subgraph outer [Outer]
                    direction LR
                    subgraph inner [Inner]
                      A --> B
                    end
                    C
                    inner --> C
                  end
                  classDef hot fill:#ff0000,stroke:#330000
                  class outer hot
                  style inner stroke:#00ff00
                  D
                  outer --> D
                """);
        assertThat(model.accTitle()).isEqualTo("アクセシブルタイトル");
        assertThat(model.accDescr()).contains("説明 1").contains("説明 2");
        List<FlowSubgraph> sgs = model.subgraphs();
        assertThat(sgs).extracting(FlowSubgraph::id).containsExactly("outer", "inner");
        FlowSubgraph outer = model.subgraph("outer");
        FlowSubgraph inner = model.subgraph("inner");
        assertThat(outer.parentId()).isNull();
        assertThat(inner.parentId()).isEqualTo("outer");
        assertThat(outer.direction()).isEqualTo(Direction.LR);
        assertThat(inner.direction()).isNull();
        assertThat(outer.classes()).containsExactly("hot");
        assertThat(model.resolveSubgraphOverrides(outer).fill().hex()).isEqualTo("#ff0000");
        assertThat(model.resolveSubgraphOverrides(inner).stroke().hex()).isEqualTo("#00ff00");
        assertThat(model.node("A").subgraphId()).isEqualTo("inner");
        assertThat(model.node("B").subgraphId()).isEqualTo("inner");
        assertThat(model.node("C").subgraphId()).isEqualTo("outer");
        assertThat(model.node("D").subgraphId()).isNull();
        assertThat(model.edges()).anySatisfy(e -> {
            assertThat(e.from()).isEqualTo("inner");
            assertThat(e.to()).isEqualTo("C");
        });
        assertThat(model.edges()).anySatisfy(e -> {
            assertThat(e.from()).isEqualTo("outer");
            assertThat(e.to()).isEqualTo("D");
        });
    }

    @Test
    void resolvesEdgeStylePrecedenceAndMultipleLinkStyle() {
        RenderContext ctx = ctx();
        PreprocessedSource pre = SourcePreprocessor.process("""
                flowchart LR
                  A e1@--> B
                  B e2@--> C
                  C --> D
                  classDef hot stroke:#111111
                  class e1 hot
                  style e1 stroke:#222222
                  linkStyle default stroke:#333333,stroke-width:1px
                  linkStyle e1,2,99,unknown stroke:#444444
                """);
        FlowchartModel model = FlowchartParser.parse(pre, ctx);
        StyleOverrides e0 = model.resolveEdgeOverrides(0);
        StyleOverrides e1 = model.resolveEdgeOverrides(1);
        StyleOverrides e2 = model.resolveEdgeOverrides(2);
        assertThat(e0.stroke().hex()).isEqualTo("#444444");
        assertThat(e0.strokeWidth()).isEqualTo(1.0);
        assertThat(e1.stroke().hex()).isEqualTo("#333333");
        assertThat(e2.stroke().hex()).isEqualTo("#444444");
        List<String> warnings = ctx.warnings().stream().map(RenderWarning::code).toList();
        assertThat(warnings).contains(WarningCodes.REFERENCE_UNKNOWN);
        assertThat(ctx.warnings().stream()
                .filter(w -> w.code().equals(WarningCodes.REFERENCE_UNKNOWN)).count()).isEqualTo(2);
    }

    @Test
    void rejectsInvalidP1FlowchartInputs() {
        String tooLong = "flowchart LR\n  A " + "-".repeat(12) + "> B\n";
        List<String> invalid = List.of(
                "flowchart LR\n  direction LR\n  A --> B\n",
                "flowchart LR\n  subgraph s\n    direction XX\n    A\n  end\n",
                "flowchart LR\n  subgraph s [S]\n    A\n  end\n  subgraph s [T]\n    B\n  end\n",
                "flowchart LR\n  subgraph s [S]\n    A\n  end\n  s[ラベル] --> B\n",
                "flowchart LR\n  subgraph s [S]\n    A\n  end\n  s --> s\n",
                "flowchart LR\n  subgraph s [S]\n    A\n  end\n  A --> s\n",
                tooLong,
                "flowchart LR\n  A e1@--> B\n  A e1@--> C\n",
                "flowchart LR\n  A e1@--> e1\n",
                "flowchart LR\n  A --> B\n  linkStyle 0,default stroke:#000\n",
                "flowchart LR\n  A --> B\n  linkStyle x.y stroke:#000\n",
                "flowchart LR\n  accTitle:\n  A --> B\n",
                "flowchart LR\n  accDescr:   \n  A --> B\n",
                "flowchart LR\n  subgraph s [S]\n    A\n",
                "flowchart LR\n  A --> B\n  end\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> parse(source)).as("case %d: %s", idx, source)
                    .isInstanceOf(InternalParseException.class);
        }
        assertThatThrownBy(() -> parse("flowchart LR\n  subgraph s [S]\n    A\n  end\n  A --> s\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("subgraph")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(5));
        assertThatThrownBy(() -> parse(tooLong))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("minimum link length");
    }
}
