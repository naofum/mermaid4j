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
package io.github.naofum.mermaid4j.internal.treemap;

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

class TreemapParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static TreemapModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return TreemapParser.parse(pre, ctx());
    }

    @Test
    void parsesHierarchySectionsLeavesValuesQuotesAndBothHeaders() {
        TreemapModel model = parse("""
                treemap
                "Products"
                    "Electronics"
                        "Phones": 50
                        "Computers": 30
                    "Clothing"
                        "Men's": 40
                        "Women's": 40
                """);
        assertThat(model.roots()).hasSize(1);
        TreemapNode products = model.roots().get(0);
        assertThat(products.label()).isEqualTo("Products");
        assertThat(products.leaf()).isFalse();
        assertThat(products.line()).isEqualTo(2);
        assertThat(products.column()).isEqualTo(1);
        assertThat(products.totalValue()).isEqualTo(160.0);
        assertThat(products.children()).extracting(TreemapNode::label)
                .containsExactly("Electronics", "Clothing");
        TreemapNode electronics = products.children().get(0);
        assertThat(electronics.leaf()).isFalse();
        assertThat(electronics.totalValue()).isEqualTo(80.0);
        assertThat(electronics.children()).hasSize(2);
        TreemapNode phones = electronics.children().get(0);
        assertThat(phones.label()).isEqualTo("Phones");
        assertThat(phones.leaf()).isTrue();
        assertThat(phones.value()).isEqualTo(50.0);
        assertThat(phones.line()).isEqualTo(4);
        assertThat(phones.column()).isEqualTo(9);
        assertThat(electronics.children().get(1).value()).isEqualTo(30.0);

        TreemapModel lower = parse("TREEMAP-BETA;\n\"A\": 1\n\"B\"\n\t\"B1\": 2.5\n");
        assertThat(lower.roots()).hasSize(2);
        assertThat(lower.roots().get(0).label()).isEqualTo("A");
        assertThat(lower.roots().get(0).value()).isEqualTo(1.0);
        assertThat(lower.roots().get(1).children().get(0).label()).isEqualTo("B1");
        assertThat(lower.roots().get(1).children().get(0).value()).isEqualTo(2.5);
        assertThat(lower.roots().get(1).totalValue()).isEqualTo(2.5);

        TreemapModel escaped = parse("""
                treemap
                  "A \\"B\\" \\\\ C": 1.5
                """);
        assertThat(escaped.roots().get(0).label()).isEqualTo("A \"B\" \\ C");
        assertThat(escaped.roots().get(0).value()).isEqualTo(1.5);
    }

    @Test
    void invalidNodesValuesIndentationAndStylingAreRejected() {
        List<String> invalid = List.of(
                "treemap extra\n\"A\": 1\n",
                "other\n\"A\": 1\n",
                "treemap\n",
                "treemap\n\"\"\n    \"A\": 1\n",
                "treemap\n\"A\n",
                "treemap\n\"A\" trailing\n",
                "treemap\n\"A\":\n",
                "treemap\n\"A\": abc\n",
                "treemap\n\"A\": 0\n",
                "treemap\n\"A\": -1\n",
                "treemap\n\"A\": NaN\n",
                "treemap\n\"A\": Infinity\n",
                "treemap\n\"A\": 1 extra\n",
                "treemap\n\"A\":::c\n    \"B\": 1\n",
                "treemap\n\"A\": 1:::c\n",
                "treemap\n\"A\": 1\nclassDef c fill:#fff;\n",
                "treemap\n\"A\": 1\nstyle A fill:#fff\n",
                "treemap\n:::c\n",
                "treemap\nplain text\n",
                "treemap\n\"A\"\n",
                "treemap\n\"A\"\n    \"B\"\n",
                "treemap\n\"A\": 1\n    \"B\": 2\n",
                "treemap\n    \"A\": 1\n\"B\": 2\n",
                "treemap\n\"A\": 1\n\"A\": 2 extra\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> parse(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(InternalParseException.class);
        }
        assertThatThrownBy(() -> parse("treemap\n\"A\"\n    \"B\"\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("section has no children")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> parse("treemap\n\"A\": 1\n    \"B\": 2\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("leaf cannot have children")
                .satisfies(e -> {
                    assertThat(((InternalParseException) e).line()).isEqualTo(3);
                    assertThat(((InternalParseException) e).column()).isEqualTo(5);
                });
        assertThatThrownBy(() -> parse("treemap\n\"A\":::c\n    \"B\": 1\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("styling");
    }

    @Test
    void limitsAreEnforced() {
        StringBuilder leaves = new StringBuilder("treemap\n\"Root\"\n");
        for (int i = 0; i < 999; i++) {
            leaves.append("  \"L").append(i).append("\": 1\n");
        }
        assertThat(parse(leaves.toString()).roots().get(0).children()).hasSize(999);
        assertThatThrownBy(() -> parse(leaves + "  \"extra\": 1\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum node count");

        String depth20 = nestedSections(19);
        assertThat(parse(depth20).roots()).hasSize(1);
        assertThatThrownBy(() -> parse(nestedSections(20)))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum depth");
    }

    private static String nestedSections(int sectionCount) {
        StringBuilder sb = new StringBuilder("treemap\n");
        for (int i = 0; i < sectionCount; i++) {
            sb.append("  ".repeat(i)).append("\"S").append(i).append("\"\n");
        }
        sb.append("  ".repeat(sectionCount)).append("\"Leaf\": 1\n");
        return sb.toString();
    }
}
