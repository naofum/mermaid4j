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
package io.github.naofum.mermaid4j.internal.block;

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

class BlockParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static BlockModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return BlockParser.parse(pre, ctx());
    }

    private static final String VALID = """
            BLOCK-BETA;
            columns 2
            columns 4
            a["A label"] b:2
            block:group:2
              columns 3
              c("C") d(["D"]) e[["E"]]
              f[("F")] g(("G")) h((("H")))
              i{"I"} j{{"J"}} k>"K"]
              l[/"L"/] m[\\"M"\\]
              space:2
            end
            a --> b
            a --- c
            a -- "Hi \\"there\\"" --> group
            """;

    @Test
    void parsesColumnsItemsShapesSpacesCompositesAndLinks() {
        BlockModel model = parse(VALID);
        assertThat(model.columns()).isEqualTo(4);
        assertThat(model.items()).hasSize(3);
        BlockItem a = model.items().get(0);
        assertThat(a.kind()).isEqualTo(BlockItem.Kind.LEAF);
        assertThat(a.id()).isEqualTo("a");
        assertThat(a.label()).isEqualTo("A label");
        assertThat(a.shape()).isEqualTo(BlockShape.RECT);
        assertThat(a.width()).isEqualTo(1);
        assertThat(a.line()).isEqualTo(4);
        assertThat(a.column()).isEqualTo(1);
        BlockItem b = model.items().get(1);
        assertThat(b.label()).isEqualTo("b");
        assertThat(b.width()).isEqualTo(2);

        BlockItem group = model.items().get(2);
        assertThat(group.kind()).isEqualTo(BlockItem.Kind.COMPOSITE);
        assertThat(group.id()).isEqualTo("group");
        assertThat(group.width()).isEqualTo(2);
        assertThat(group.columns()).isEqualTo(3);
        assertThat(group.children()).hasSize(12);
        assertThat(group.children().get(0).shape()).isEqualTo(BlockShape.ROUND);
        assertThat(group.children().get(1).shape()).isEqualTo(BlockShape.STADIUM);
        assertThat(group.children().get(2).shape()).isEqualTo(BlockShape.SUBROUTINE);
        assertThat(group.children().get(3).shape()).isEqualTo(BlockShape.CYLINDER);
        assertThat(group.children().get(4).shape()).isEqualTo(BlockShape.CIRCLE);
        assertThat(group.children().get(5).shape()).isEqualTo(BlockShape.DOUBLE_CIRCLE);
        assertThat(group.children().get(6).shape()).isEqualTo(BlockShape.DIAMOND);
        assertThat(group.children().get(7).shape()).isEqualTo(BlockShape.HEXAGON);
        assertThat(group.children().get(8).shape()).isEqualTo(BlockShape.ASYMMETRIC);
        assertThat(group.children().get(9).shape()).isEqualTo(BlockShape.PARALLELOGRAM_RIGHT);
        assertThat(group.children().get(10).shape()).isEqualTo(BlockShape.PARALLELOGRAM_LEFT);
        assertThat(group.children().get(10).label()).isEqualTo("M");
        assertThat(group.children().get(11).kind()).isEqualTo(BlockItem.Kind.SPACE);
        assertThat(group.children().get(11).width()).isEqualTo(2);
        assertThat(group.children().get(11).id()).isNull();

        assertThat(model.links()).hasSize(3);
        assertThat(model.links().get(0).kind()).isEqualTo(BlockLink.Kind.ARROW);
        assertThat(model.links().get(0).sourceId()).isEqualTo("a");
        assertThat(model.links().get(0).targetId()).isEqualTo("b");
        assertThat(model.links().get(0).label()).isNull();
        assertThat(model.links().get(1).kind()).isEqualTo(BlockLink.Kind.LINE);
        assertThat(model.links().get(1).sourceId()).isEqualTo("a");
        assertThat(model.links().get(1).targetId()).isEqualTo("c");
        assertThat(model.links().get(2).kind()).isEqualTo(BlockLink.Kind.ARROW);
        assertThat(model.links().get(2).label()).isEqualTo("Hi \"there\"");
        assertThat(model.links().get(2).targetId()).isEqualTo("group");
        assertThat(model.links().get(2).line()).isEqualTo(15);
        assertThat(model.links().get(2).column()).isEqualTo(1);

        BlockModel simple = parse("block\ncolumns 1\ncolumns 2\nx y\n");
        assertThat(simple.columns()).isEqualTo(2);
        assertThat(simple.items()).extracting(BlockItem::label).containsExactly("x", "y");
        BlockModel oneLine = parse("block\nx:2 y space z\n");
        assertThat(oneLine.columns()).isEqualTo(5);
        assertThat(oneLine.items()).extracting(BlockItem::width).containsExactly(2, 1, 1, 1);
        assertThat(oneLine.items().get(2).isSpace()).isTrue();
    }

    @Test
    void rejectsInvalidSyntaxStylingAndLinkErrors() {
        List<String> invalid = List.of(
                "block extra\na\n",
                "other\na\n",
                "block\n",
                "block\nspace:2\n",
                "block\na[bad]\n",
                "block\na[\"\"]\n",
                "block\na[\"x]\n",
                "block\na{{x}}\n",
                "block\na[/\"x\"\\]\n",
                "block\na[\\\"x\"/]\n",
                "block\na<[\"x\"]>(right)\n",
                "block\nstyle a fill:#fff\n",
                "block\nclassDef c fill:#fff\n",
                "block\nclass a c\n",
                "block\ncolumns\n",
                "block\ncolumns 0\n",
                "block\ncolumns x\n",
                "block\ncolumns 2 3\n",
                "block\nend\n",
                "block\nblock:g\na\n",
                "block\nblock:\nend\n",
                "block\nblock:g extra\nend\n",
                "block\nblock:g:\nend\n",
                "block\nblock:space\nend\n",
                "block\na\na\n",
                "block\na\nblock:a\nend\n",
                "block\ncolumns 2\na:3\n",
                "block\ncolumns 4\nblock:g:2\ncolumns 1\na:2\nend\n",
                "block\na:0\n",
                "block\na:abc\n",
                "block\na:\n",
                "block\na:2:3\n",
                "block\nspace:0\n",
                "block\nspace:abc\n",
                "block\nspace[\"x\"]\n",
                "block\na --> b\n",
                "block\na --> a\n",
                "block\nspace --> a\n",
                "block\n--> a\n",
                "block\na -->\n",
                "block\na -- x --> b\n",
                "block\na -- \"x\" --- b\n",
                "block\na --> b --> c\n",
                "block\na[\"x\"] --> b\n",
                "block\na --> \"b\"\n",
                "block\na\nend extra\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> parse(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(InternalParseException.class);
        }
        assertThatThrownBy(() -> parse("block\na[/\"x\"\\]\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("trapezoid")
                .satisfies(e -> {
                    assertThat(((InternalParseException) e).line()).isEqualTo(2);
                    assertThat(((InternalParseException) e).column()).isEqualTo(1);
                });
        assertThatThrownBy(() -> parse("block\na<[\"x\"]>(right)\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("arrow");
        assertThatThrownBy(() -> parse("block\na\nstyle a fill:#fff\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("styling")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> parse("block\na\nclassDef c fill:#fff\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unsupported syntax");
        assertThatThrownBy(() -> parse("block\n  a[bad]\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("quoted")
                .satisfies(e -> {
                    assertThat(((InternalParseException) e).line()).isEqualTo(2);
                    assertThat(((InternalParseException) e).column()).isEqualTo(3);
                });
        assertThatThrownBy(() -> parse("block\nblock:g\na\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("missing end")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(2));
        assertThatThrownBy(() -> parse("block\na --> b\na\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unknown block ID")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(2));
        assertThatThrownBy(() -> parse("block\na --> a\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("itself");
        assertThatThrownBy(() -> parse("block\nspace --> a\na\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("space");
        assertThatThrownBy(() -> parse("block\ncolumns 2\na:3\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("exceeds columns");
    }

    @Test
    void limitsAreEnforced() {
        StringBuilder many = new StringBuilder("block\ncolumns 100\n");
        for (int i = 0; i < 1000; i++) {
            if (i % 100 == 0) {
                if (i > 0) {
                    many.append('\n');
                }
            } else {
                many.append(' ');
            }
            many.append("b").append(i);
        }
        many.append('\n');
        BlockModel model = parse(many.toString());
        assertThat(countItems(model.items())).isEqualTo(1000);
        assertThatThrownBy(() -> parse(many + "extra\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum block count");

        StringBuilder depth20 = new StringBuilder("block\n");
        for (int i = 0; i < 20; i++) {
            depth20.append("block:n").append(i).append('\n');
        }
        depth20.append("leaf\n");
        for (int i = 19; i >= 0; i--) {
            depth20.append("end\n");
        }
        BlockModel deep = parse(depth20.toString());
        assertThat(deep.items()).hasSize(1);
        StringBuilder depth21 = new StringBuilder("block\n");
        for (int i = 0; i < 21; i++) {
            depth21.append("block:n").append(i).append('\n');
        }
        depth21.append("leaf\n");
        for (int i = 0; i < 21; i++) {
            depth21.append("end\n");
        }
        assertThatThrownBy(() -> parse(depth21.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("nest depth");

        StringBuilder links = new StringBuilder("block\na\nb\n");
        for (int i = 0; i < 2000; i++) {
            links.append("a --> b\n");
        }
        assertThat(parse(links.toString()).links()).hasSize(2000);
        assertThatThrownBy(() -> parse(links + "a --> b\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum link count");

        assertThatThrownBy(() -> parse("block\ncolumns 101\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum column count");
        assertThatThrownBy(() -> parse("block\na:101\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum");
    }

    private static int countItems(List<BlockItem> items) {
        int count = 0;
        for (BlockItem item : items) {
            if (!item.isSpace()) {
                count++;
            }
            count += countItems(item.children());
        }
        return count;
    }
}
