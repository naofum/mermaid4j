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

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.EllipseNode;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import io.github.naofum.mermaid4j.internal.style.Themes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MindmapLayoutTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static DiagramLayout layout(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        MindmapModel model = MindmapParser.parse(pre, ctx());
        return MindmapLayout.layout(model, ctx());
    }

    private record NodeShape(String label, Rect rect, SceneNode shape, TextNode text) {
    }

    private static Map<String, NodeShape> nodeShapes(DiagramLayout layout) {
        Map<String, NodeShape> out = new LinkedHashMap<>();
        collectNodes(layout.nodes(), out);
        return out;
    }

    private static void collectNodes(List<SceneNode> nodes, Map<String, NodeShape> out) {
        for (SceneNode node : nodes) {
            if (node instanceof Group g) {
                if (g.children().size() == 2 && g.children().get(1) instanceof TextNode text
                        && !(g.children().get(0) instanceof TextNode)) {
                    SceneNode shape = g.children().get(0);
                    String label = text.lines().isEmpty() ? "" : text.lines().get(0).text();
                    out.put(label, new NodeShape(label, bounds(shape), shape, text));
                } else {
                    collectNodes(g.children(), out);
                }
            }
        }
    }

    private static Rect bounds(SceneNode shape) {
        if (shape instanceof RectNode r) {
            return new Rect(r.x(), r.y(), r.width(), r.height());
        }
        if (shape instanceof EllipseNode e) {
            return new Rect(e.cx() - e.rx(), e.cy() - e.ry(), 2 * e.rx(), 2 * e.ry());
        }
        if (shape instanceof PathNode p) {
            double minX = Double.POSITIVE_INFINITY;
            double minY = Double.POSITIVE_INFINITY;
            double maxX = Double.NEGATIVE_INFINITY;
            double maxY = Double.NEGATIVE_INFINITY;
            for (Path.Segment s : p.path().segments()) {
                double[] xs;
                double[] ys;
                if (s instanceof Path.MoveTo m) {
                    xs = new double[] {m.x()};
                    ys = new double[] {m.y()};
                } else if (s instanceof Path.LineTo l) {
                    xs = new double[] {l.x()};
                    ys = new double[] {l.y()};
                } else if (s instanceof Path.QuadTo q) {
                    xs = new double[] {q.cx(), q.x()};
                    ys = new double[] {q.cy(), q.y()};
                } else if (s instanceof Path.CubicTo c) {
                    xs = new double[] {c.c1x(), c.c2x(), c.x()};
                    ys = new double[] {c.c1y(), c.c2y(), c.y()};
                } else {
                    continue;
                }
                for (double x : xs) {
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                }
                for (double y : ys) {
                    minY = Math.min(minY, y);
                    maxY = Math.max(maxY, y);
                }
            }
            return new Rect(minX, minY, maxX - minX, maxY - minY);
        }
        throw new AssertionError("unexpected shape " + shape);
    }

    @Test
    void alternatesSidesStacksSubtreesAndKeepsGaps() {
        String source = """
                mindmap
                  root[Root]
                    a[A]
                      a1[A1]
                      a2[A2]
                    b[B]
                      b1[B1]
                    c[C]
                    d[D]
                """;
        DiagramLayout layout = layout(source);
        Map<String, NodeShape> shapes = nodeShapes(layout);
        assertThat(shapes.keySet()).containsExactly("Root", "A", "A1", "A2", "B", "B1", "C", "D");
        Rect root = shapes.get("Root").rect();
        Rect a = shapes.get("A").rect();
        Rect b = shapes.get("B").rect();
        Rect c = shapes.get("C").rect();
        Rect d = shapes.get("D").rect();
        Rect a1 = shapes.get("A1").rect();
        Rect a2 = shapes.get("A2").rect();
        double tol = 1e-6;
        assertThat(a.x()).isCloseTo(root.right() + 56.0, org.assertj.core.data.Offset.offset(tol));
        assertThat(b.right()).isCloseTo(root.x() - 56.0, org.assertj.core.data.Offset.offset(tol));
        assertThat(c.x()).isCloseTo(root.right() + 56.0, org.assertj.core.data.Offset.offset(tol));
        assertThat(d.right()).isCloseTo(root.x() - 56.0, org.assertj.core.data.Offset.offset(tol));
        assertThat(a.y()).isLessThan(c.y());
        assertThat(b.y()).isLessThan(d.y());
        assertThat(a1.x()).isCloseTo(a.right() + 56.0, org.assertj.core.data.Offset.offset(tol));
        assertThat(a2.x()).isCloseTo(a.right() + 56.0, org.assertj.core.data.Offset.offset(tol));
        assertThat(a1.y()).isLessThan(a2.y());
        double aCenterY = a.y() + a.height() / 2.0;
        double spanMid = (a1.y() + a2.bottom()) / 2.0;
        assertThat(aCenterY).isCloseTo(spanMid, org.assertj.core.data.Offset.offset(tol));

        List<Rect> rects = new ArrayList<>();
        for (NodeShape ns : shapes.values()) {
            rects.add(ns.rect());
        }
        for (int i = 0; i < rects.size(); i++) {
            for (int j = i + 1; j < rects.size(); j++) {
                assertThat(rects.get(i).intersects(rects.get(j))).as("node %d intersects %d", i, j).isFalse();
            }
        }
        Group edges = (Group) layout.nodes().get(0);
        assertThat(edges.children()).hasSize(7);
        assertThat(edges.children()).allMatch(n -> n instanceof PathNode);
    }

    @Test
    void branchColorsContrastAndDepthWidthsFollowSpec() {
        String source = """
                mindmap
                  root((Root))
                    a[A]
                      a1[A1]
                        a11[A11]
                    b[B]
                """;
        DiagramLayout layout = layout(source);
        Map<String, NodeShape> shapes = nodeShapes(layout);
        Group edges = (Group) layout.nodes().get(0);
        List<PathNode> paths = new ArrayList<>();
        for (SceneNode n : edges.children()) {
            paths.add((PathNode) n);
        }
        assertThat(paths).hasSize(4);
        assertThat(paths.get(0).stroke().width()).isEqualTo(4.0);
        assertThat(paths.get(1).stroke().width()).isEqualTo(3.0);
        assertThat(paths.get(2).stroke().width()).isEqualTo(2.0);
        assertThat(paths.get(3).stroke().width()).isEqualTo(4.0);
        var palette = Themes.of(Theme.DEFAULT);
        assertThat(paths.get(0).stroke().color().hex()).isEqualTo(palette.pieColor(0).hex());
        assertThat(paths.get(3).stroke().color().hex()).isEqualTo(palette.pieColor(1).hex());
        assertThat(paths.get(1).stroke().color().hex()).isEqualTo(palette.pieColor(0).hex());

        assertThat(fillHex(shapes.get("Root").shape())).isEqualTo(palette.nodeFill().hex());
        assertThat(fillHex(shapes.get("A").shape())).isEqualTo(palette.pieColor(0).hex());
        assertThat(fillHex(shapes.get("A1").shape())).isEqualTo(palette.pieColor(0).hex());
        assertThat(fillHex(shapes.get("A11").shape())).isEqualTo(palette.pieColor(0).hex());
        assertThat(fillHex(shapes.get("B").shape())).isEqualTo(palette.pieColor(1).hex());
        assertThat(shapes.get("A").text().fill().color().hex()).isEqualTo("#ffffff");
        assertThat(shapes.get("B").text().fill().color().hex()).isEqualTo("#1a1a1a");
        assertThat(shapes.get("A").text().bold()).isTrue();
        assertThat(shapes.get("A1").text().bold()).isFalse();
    }

    private static String fillHex(SceneNode shape) {
        if (shape instanceof RectNode r) {
            return r.fill().color().hex();
        }
        if (shape instanceof EllipseNode e) {
            return e.fill().color().hex();
        }
        if (shape instanceof PathNode p) {
            return p.fill().color().hex();
        }
        throw new AssertionError("no fill");
    }

    @Test
    void allShapesUseExpectedGeometryAndStayInCanvas() {
        String source = """
                mindmap
                  root((Root))
                    r[Rect]
                    rd(Round)
                    c((Circle))
                    cl)Cloud(
                    bg))Bang((
                    hx{{Hex}}
                """;
        DiagramLayout layout = layout(source);
        Map<String, NodeShape> shapes = nodeShapes(layout);
        assertThat(shapes).containsKeys("Root", "Rect", "Round", "Circle", "Cloud", "Bang", "Hex");
        assertThat(shapes.get("Root").shape()).isInstanceOf(EllipseNode.class);
        assertThat(shapes.get("Circle").shape()).isInstanceOf(EllipseNode.class);
        RectNode rect = (RectNode) shapes.get("Rect").shape();
        assertThat(rect.rx()).isZero();
        RectNode round = (RectNode) shapes.get("Round").shape();
        assertThat(round.rx()).isEqualTo(8.0);
        assertThat(shapes.get("Cloud").shape()).isInstanceOf(PathNode.class);
        assertThat(shapes.get("Bang").shape()).isInstanceOf(PathNode.class);
        assertThat(shapes.get("Hex").shape()).isInstanceOf(PathNode.class);
        for (NodeShape ns : shapes.values()) {
            assertThat(ns.rect().x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(ns.rect().y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(ns.rect().right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(ns.rect().bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
    }
}
