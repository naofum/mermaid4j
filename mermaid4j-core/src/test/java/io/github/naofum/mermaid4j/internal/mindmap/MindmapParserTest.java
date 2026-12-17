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
package io.github.naofum.mermaid4j.internal.mindmap;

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

class MindmapParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static MindmapModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return MindmapParser.parse(pre, ctx());
    }

    @Test
    void parsesIndentationTreeShapesIdsAndQuotedLabels() {
        MindmapModel model = parse("""
                mindmap
                    Root
                        A
                            B
                          C
                        sq[Square]
                        rd(Rounded)
                        ci((Circle))
                        cl)Cloud(
                        bg))Bang((
                        hx{{Hexagon}}
                        q["  spaced  "]
                """);
        List<MindmapNode> nodes = model.nodes();
        assertThat(nodes).hasSize(11);
        assertThat(model.rootIndex()).isZero();
        assertThat(nodes.get(0).label()).isEqualTo("Root");
        assertThat(nodes.get(0).shape()).isEqualTo(MindmapShape.ROUND);
        assertThat(nodes.get(0).parentIndex()).isEqualTo(-1);
        assertThat(nodes.get(1).label()).isEqualTo("A");
        assertThat(nodes.get(1).parentIndex()).isZero();
        assertThat(nodes.get(2).label()).isEqualTo("B");
        assertThat(nodes.get(2).parentIndex()).isEqualTo(1);
        assertThat(nodes.get(3).label()).isEqualTo("C");
        assertThat(nodes.get(3).parentIndex()).isEqualTo(1);
        assertThat(nodes.get(1).children()).containsExactly(2, 3);
        assertThat(nodes.get(4).id()).isEqualTo("sq");
        assertThat(nodes.get(4).shape()).isEqualTo(MindmapShape.RECT);
        assertThat(nodes.get(4).label()).isEqualTo("Square");
        assertThat(nodes.get(4).parentIndex()).isZero();
        assertThat(nodes.get(5).shape()).isEqualTo(MindmapShape.ROUND);
        assertThat(nodes.get(6).shape()).isEqualTo(MindmapShape.CIRCLE);
        assertThat(nodes.get(7).shape()).isEqualTo(MindmapShape.CLOUD);
        assertThat(nodes.get(8).shape()).isEqualTo(MindmapShape.BANG);
        assertThat(nodes.get(9).shape()).isEqualTo(MindmapShape.HEXAGON);
        assertThat(nodes.get(10).label()).isEqualTo("  spaced  ");
    }

    @Test
    void quotedEscapesAndEntityLabelsAreParsed() {
        MindmapModel model = parse("mindmap\n  r[\"A \\\"quoted\\\" \\\\ value\"]\n    c((#9829;))\n");
        assertThat(model.node(0).label()).isEqualTo("A \"quoted\" \\ value");
        assertThat(model.node(1).label()).isEqualTo("#9829;");
        assertThat(model.node(1).shape()).isEqualTo(MindmapShape.CIRCLE);
    }

    @Test
    void rootIndentationIsBaselineAndCanBeArbitrary() {
        MindmapModel model = parse("mindmap\n        R\n            A\n                B\n              C\n");
        assertThat(model.root().label()).isEqualTo("R");
        assertThat(model.node(1).parentIndex()).isZero();
        assertThat(model.node(2).parentIndex()).isEqualTo(1);
        assertThat(model.node(3).parentIndex()).isEqualTo(1);
        assertThat(model.nodes()).allMatch(n -> n.id().startsWith("__mm_auto_"));
    }

    @Test
    void invalidStructureAndLabelsAreRejected() {
        assertThatThrownBy(() -> parse("mindmap\n  R\n  S\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("single root");
        assertThatThrownBy(() -> parse("mindmap\n  R\n    a[X]\n      b[Y]\n    a[Z]\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Duplicate")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(5));
        assertThatThrownBy(() -> parse("mindmap\n  R\n    id[]\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("empty");
        assertThatThrownBy(() -> parse("mindmap\n  R\n    id[X] tail\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unexpected text");
        assertThatThrownBy(() -> parse("mindmap\n  R\n    id{X}\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Invalid mindmap shape");
        assertThatThrownBy(() -> parse("mindmap\n  R\n    id[\"`md`\"]\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("markdown");
    }

    @Test
    void depthAndNodeLimitsThrowRenderExceptions() {
        StringBuilder deep = new StringBuilder("mindmap\n  N0\n");
        for (int i = 1; i <= 101; i++) {
            deep.append("  ".repeat(i + 1)).append("N").append(i).append('\n');
        }
        assertThatThrownBy(() -> parse(deep.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum depth");

        StringBuilder wide = new StringBuilder("mindmap\n  Root\n");
        for (int i = 0; i < 1000; i++) {
            wide.append("    N").append(i).append('\n');
        }
        assertThatThrownBy(() -> parse(wide.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum node count");
    }
}
