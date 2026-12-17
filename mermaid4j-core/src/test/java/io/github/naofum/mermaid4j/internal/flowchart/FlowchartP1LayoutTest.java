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
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FlowchartP1LayoutTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static DiagramLayout layout(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        FlowchartModel model = FlowchartParser.parse(pre, ctx());
        return FlowchartLayout.layout(model, ctx());
    }

    private static void collect(SceneNode node, List<SceneNode> out) {
        out.add(node);
        if (node instanceof Group g) {
            for (SceneNode child : g.children()) {
                collect(child, out);
            }
        }
    }

    /** タイトル文字からクラスタ枠の矩形を引く。 */
    private static Map<String, Rect> clusterRects(DiagramLayout layout) {
        Map<String, Rect> result = new LinkedHashMap<>();
        List<SceneNode> nodes = new ArrayList<>();
        for (SceneNode n : layout.nodes()) {
            collect(n, nodes);
        }
        for (SceneNode node : nodes) {
            if (!(node instanceof Group g) || g.children().isEmpty()) {
                continue;
            }
            if (!(g.children().get(0) instanceof RectNode r) || Math.abs(r.rx() - 8.0) > 1e-9) {
                continue;
            }
            String title = null;
            for (SceneNode child : g.children()) {
                if (child instanceof TextNode t && !t.lines().isEmpty()) {
                    title = t.lines().get(0).text();
                    break;
                }
            }
            if (title != null) {
                result.putIfAbsent(title, new Rect(r.x(), r.y(), r.width(), r.height()));
            }
        }
        return result;
    }

    private static boolean contains(Rect outer, Rect inner) {
        return inner.x() >= outer.x() && inner.y() >= outer.y()
                && inner.right() <= outer.right() && inner.bottom() <= outer.bottom();
    }

    @Test
    void threeLevelNestingKeepsContainmentAndSiblingsDoNotOverlap() {
        String source = """
                flowchart TB
                  subgraph outer [Outer]
                    direction LR
                    subgraph left [Left]
                      direction TB
                      subgraph deep [Deep]
                        A --> B
                      end
                      C
                      deep --> C
                    end
                    subgraph right [Right]
                      D --> E
                    end
                    left --> right
                  end
                  F --> outer
                """;
        DiagramLayout layout = layout(source);
        Map<String, Rect> rects = clusterRects(layout);
        assertThat(rects).containsKeys("Outer", "Left", "Deep", "Right");
        Rect outer = rects.get("Outer");
        Rect left = rects.get("Left");
        Rect deep = rects.get("Deep");
        Rect right = rects.get("Right");
        assertThat(contains(outer, left)).isTrue();
        assertThat(contains(outer, right)).isTrue();
        assertThat(contains(left, deep)).isTrue();
        assertThat(left.intersects(right)).isFalse();
        assertThat(deep.intersects(right)).isFalse();
        // 外側は左右に広がる（LR）ので、縦積みより横長になる
        assertThat(outer.width()).isGreaterThan(left.width() + right.width());
        assertThat(left.y()).isLessThan(deep.y());
    }

    @Test
    void nestedDirectionChangesInnerAspectRatio() {
        String lr = """
                flowchart TB
                  subgraph s [S]
                    direction LR
                    A --> B
                  end
                """;
        String tb = """
                flowchart TB
                  subgraph s [S]
                    direction TB
                    A --> B
                  end
                """;
        Rect lrRect = clusterRects(layout(lr)).get("S");
        Rect tbRect = clusterRects(layout(tb)).get("S");
        assertThat(lrRect.width()).isGreaterThan(lrRect.height());
        assertThat(tbRect.height()).isGreaterThan(tbRect.width());
        assertThat(lrRect.width()).isGreaterThan(tbRect.width());
    }

    @Test
    void minLengthAffectsRenderedHeight() {
        String normal = "flowchart TB\n  A --> B\n  B --> C\n";
        String longer = "flowchart TB\n  A --> B\n  B ----> C\n";
        DiagramLayout n = layout(normal);
        DiagramLayout l = layout(longer);
        assertThat(l.height()).isGreaterThan(n.height() + 100.0);
    }

    @Test
    void markdownEdgeLabelRendersBoldAndItalicRunsAndWraps() {
        String source = """
                flowchart LR
                  A -->|"`**太字**と*斜体*の長いラベル`"| B
                  C["`1 行目
                  2 行目 **強調**`"] --> D
                """;
        DiagramLayout layout = layout(source);
        boolean bold = false;
        boolean italic = false;
        boolean lineWrap = false;
        List<SceneNode> nodes = new ArrayList<>();
        for (SceneNode n : layout.nodes()) {
            collect(n, nodes);
        }
        for (SceneNode node : nodes) {
            if (node instanceof TextNode t) {
                bold |= t.bold();
                italic |= t.italic();
                for (TextNode.Line line : t.lines()) {
                    if (line.text().contains("2 行目")) {
                        lineWrap = true;
                    }
                }
            }
        }
        assertThat(bold).isTrue();
        assertThat(italic).isTrue();
        assertThat(lineWrap).isTrue();
    }

    @Test
    void uniqueNodesAndClustersStayWithinCanvas() {
        String source = """
                flowchart LR
                  subgraph a [A]
                    subgraph b [B]
                      X --> Y
                    end
                    Z
                  end
                  W --> a
                """;
        DiagramLayout layout = layout(source);
        assertThat(layout.width()).isPositive();
        assertThat(layout.height()).isPositive();
        List<SceneNode> nodes = new ArrayList<>();
        for (SceneNode n : layout.nodes()) {
            collect(n, nodes);
        }
        for (SceneNode node : nodes) {
            if (node instanceof RectNode r) {
                assertThat(r.x()).isGreaterThanOrEqualTo(-1e-6);
                assertThat(r.y()).isGreaterThanOrEqualTo(-1e-6);
                assertThat(r.x() + r.width()).isLessThanOrEqualTo(layout.width() + 1e-6);
                assertThat(r.y() + r.height()).isLessThanOrEqualTo(layout.height() + 1e-6);
            }
        }
    }
}
