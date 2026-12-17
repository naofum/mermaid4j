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
package io.github.naofum.mermaid4j.internal.sankey;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SankeyParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static SankeyModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return SankeyParser.parse(pre, ctx());
    }

    @Test
    void parsesCsvLinksLayersQuotesAndBothHeaders() {
        SankeyModel model = parse("""
                sankey-beta

                %% source,target,value
                Coal, Electric Power, 40.5
                Coal, Heating, 10
                Electric Power, Industry, 30.5
                Electric Power, Homes, 10
                """);
        assertThat(model.nodes()).extracting(SankeyNode::name)
                .containsExactly("Coal", "Electric Power", "Heating", "Industry", "Homes");
        assertThat(model.nodes()).extracting(SankeyNode::layer).containsExactly(0, 1, 1, 2, 2);
        assertThat(model.nodes()).extracting(SankeyNode::index).containsExactly(0, 1, 2, 3, 4);
        SankeyNode coal = model.nodes().get(0);
        assertThat(coal.line()).isEqualTo(4);
        assertThat(coal.column()).isEqualTo(1);
        assertThat(model.links()).hasSize(4);
        SankeyLink first = model.links().get(0);
        assertThat(first.source()).isEqualTo("Coal");
        assertThat(first.target()).isEqualTo("Electric Power");
        assertThat(first.value()).isEqualTo(40.5);
        assertThat(first.line()).isEqualTo(4);
        assertThat(model.links().get(3).target()).isEqualTo("Homes");
        assertThat(model.links().get(3).value()).isEqualTo(10.0);

        SankeyModel lower = parse("SANKEY;\n  A , B , 1e2\n");
        assertThat(lower.nodes()).extracting(SankeyNode::name).containsExactly("A", "B");
        assertThat(lower.links().get(0).value()).isEqualTo(100.0);

        SankeyModel quoted = parse("sankey\n\nA,\"B, C\",1.5\nA,\"say \"\"hi\"\"\",2\n\"multi\nline\",C,3\n");
        assertThat(quoted.nodes()).extracting(SankeyNode::name)
                .containsExactly("A", "B, C", "say \"hi\"", "multi\nline", "C");
        assertThat(quoted.links()).hasSize(3);
        assertThat(quoted.links().get(0).target()).isEqualTo("B, C");
        assertThat(quoted.links().get(1).target()).isEqualTo("say \"hi\"");
        assertThat(quoted.links().get(2).source()).isEqualTo("multi\nline");
        assertThat(quoted.links().get(2).line()).isEqualTo(5);
    }

    @Test
    void acceptsParallelLinksAndAssignsLongestPathLayers() {
        SankeyModel model = parse("""
                sankey-beta
                A,B,1
                A,B,2
                A,C,3
                B,D,1
                C,D,1
                A,D,4
                """);
        assertThat(model.nodes()).extracting(SankeyNode::name)
                .containsExactly("A", "B", "C", "D");
        assertThat(model.nodes()).extracting(SankeyNode::layer).containsExactly(0, 1, 1, 2);
        assertThat(model.links()).hasSize(6);
        assertThat(model.links()).extracting(SankeyLink::source)
                .containsExactly("A", "A", "A", "B", "C", "A");
        assertThat(model.links()).extracting(SankeyLink::value)
                .containsExactly(1.0, 2.0, 3.0, 1.0, 1.0, 4.0);
    }

    @Test
    void invalidCsvValuesHeadersCyclesAndQuotesAreRejected() {
        List<String> invalid = List.of(
                "sankey-beta extra\nA,B,1\n",
                "other\nA,B,1\n",
                "sankey-beta\n",
                "sankey\nA,B\n",
                "sankey\nA,B,1,2\n",
                "sankey\n,A,1\n",
                "sankey\nA,,1\n",
                "sankey\nA,B,\n",
                "sankey\n\"\",B,1\n",
                "sankey\nA,B,abc\n",
                "sankey\nA,B,0\n",
                "sankey\nA,B,-1\n",
                "sankey\nA,B,NaN\n",
                "sankey\nA,B,Infinity\n",
                "sankey\nA,B,1e999\n",
                "sankey\nA,A,1\n",
                "sankey\nA,B,1\nB,C,1\nC,A,1\n",
                "sankey\nA,B,1\nC,D,1\nD,C,1\n",
                "sankey\n\"A,B,1\n",
                "sankey\nA,\"B\"x,1\n",
                "sankey\nA,B\"x,1\n",
                "sankey\n  title A\n  A,B,1\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> parse(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(InternalParseException.class);
        }
        assertThatThrownBy(() -> parse("sankey-beta\nA,B,1\nB,C,1\nC,A,1\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("cycle")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(2));
        assertThatThrownBy(() -> parse("sankey-beta\nA,B,1\nB,A,1\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("cycle");
        assertThatThrownBy(() -> parse("sankey-beta\nA,A,1\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("itself")
                .satisfies(e -> {
                    assertThat(((InternalParseException) e).line()).isEqualTo(2);
                    assertThat(((InternalParseException) e).column()).isEqualTo(1);
                });
        assertThatThrownBy(() -> parse("sankey-beta\nA,B,0\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("positive finite");
    }

    @Test
    void limitsAreEnforced() {
        StringBuilder chain = new StringBuilder("sankey-beta\n");
        for (int i = 0; i < 999; i++) {
            chain.append("n").append(i).append(",n").append(i + 1).append(",1\n");
        }
        SankeyModel atLimit = parse(chain.toString());
        assertThat(atLimit.nodes()).hasSize(1_000);
        assertThat(atLimit.links()).hasSize(999);
        assertThatThrownBy(() -> parse(chain + "n999,n1000,1\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum node count");

        StringBuilder links = new StringBuilder("sankey-beta\nA,B,1\n");
        for (int i = 0; i < 4_999; i++) {
            links.append("A,B,1\n");
        }
        SankeyModel linkLimit = parse(links.toString());
        assertThat(linkLimit.links()).hasSize(5_000);
        assertThatThrownBy(() -> parse(links + "A,B,1\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum link count");
    }
}
