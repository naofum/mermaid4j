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
package io.github.naofum.mermaid4j.internal.requirement;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.style.Themes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

class RequirementLayoutTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static DiagramLayout layout(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        RequirementModel model = RequirementParser.parse(pre, ctx());
        return RequirementLayout.layout(model, ctx());
    }

    private static final class NodeVis {
        Rect rect;
        String fillHex;
        String kind;
        String name;
        String body;
        List<TextNode> texts;
        String text() {
            StringBuilder sb = new StringBuilder();
            for (TextNode t : texts) {
                for (TextNode.Line line : t.lines()) {
                    sb.append(line.text()).append('\n');
                }
            }
            return sb.toString();
        }
    }

    private static final class LabelVis {
        Rect rect;
        String fillHex;
        String text;
    }

    private static final class EdgeVis {
        PathNode strokePath;
        PathNode arrow;
    }

    private static final class Infos {
        final List<NodeVis> nodes = new ArrayList<>();
        final List<EdgeVis> edges = new ArrayList<>();
        final List<LabelVis> labels = new ArrayList<>();

        NodeVis node(String name) {
            return nodes.stream().filter(n -> n.name.equals(name)).findFirst().orElseThrow();
        }
    }

    private static Infos inspect(DiagramLayout layout) {
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        Infos info = new Infos();
        for (SceneNode node : layout.nodes()) {
            if (!(node instanceof Group group)) {
                continue;
            }
            RectNode rect = null;
            List<TextNode> texts = new ArrayList<>();
            List<PathNode> paths = new ArrayList<>();
            for (SceneNode child : group.children()) {
                if (child instanceof RectNode r) {
                    rect = r;
                } else if (child instanceof TextNode t) {
                    texts.add(t);
                } else if (child instanceof PathNode p) {
                    paths.add(p);
                }
            }
            if (rect != null && !texts.isEmpty()) {
                String fillHex = rect.fill().color().hex();
                if (texts.size() == 1 && fillHex.equals(palette.edgeLabelBackground().hex())) {
                    LabelVis lv = new LabelVis();
                    lv.rect = new Rect(rect.x(), rect.y(), rect.width(), rect.height());
                    lv.fillHex = fillHex;
                    lv.text = firstLine(texts.get(0));
                    info.labels.add(lv);
                } else {
                    NodeVis nv = new NodeVis();
                    nv.rect = new Rect(rect.x(), rect.y(), rect.width(), rect.height());
                    nv.fillHex = fillHex;
                    nv.texts = texts;
                    nv.kind = firstLine(texts.get(0));
                    nv.name = joinLines(texts.get(1));
                    nv.body = texts.size() > 2 ? joinLines(texts.get(2)) : "";
                    info.nodes.add(nv);
                }
            } else if (!paths.isEmpty()) {
                EdgeVis ev = new EdgeVis();
                for (PathNode p : paths) {
                    if (p.fill() != null) {
                        ev.arrow = p;
                    } else {
                        ev.strokePath = p;
                    }
                }
                info.edges.add(ev);
            }
        }
        return info;
    }

    private static String firstLine(TextNode t) {
        return t.lines().isEmpty() ? "" : t.lines().get(0).text();
    }

    private static String joinLines(TextNode t) {
        StringBuilder sb = new StringBuilder();
        for (TextNode.Line line : t.lines()) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(line.text());
        }
        return sb.toString();
    }

    private static String mixHex(Rgba color, Rgba background, double ratio) {
        double bgRatio = 1.0 - ratio;
        return String.format("#%02x%02x%02x",
                (int) Math.round(color.r() * ratio + background.r() * bgRatio),
                (int) Math.round(color.g() * ratio + background.g() * bgRatio),
                (int) Math.round(color.b() * ratio + background.b() * bgRatio));
    }

    private static double[] firstPoint(Path path) {
        for (Path.Segment s : path.segments()) {
            if (s instanceof Path.MoveTo m) {
                return new double[] {m.x(), m.y()};
            }
        }
        throw new AssertionError("path has no MoveTo");
    }

    private static boolean overlaps(Rect a, Rect b) {
        return a.x() < b.right() - 1e-6 && b.x() < a.right() - 1e-6
                && a.y() < b.bottom() - 1e-6 && b.y() < a.bottom() - 1e-6;
    }

    private static void assertNoOverlap(List<Rect> rects, String label) {
        for (int i = 0; i < rects.size(); i++) {
            for (int j = i + 1; j < rects.size(); j++) {
                assertThat(overlaps(rects.get(i), rects.get(j)))
                        .as("%s %d overlaps %d: %s vs %s", label, i, j, rects.get(i), rects.get(j))
                        .isFalse();
            }
        }
    }

    private static boolean onBoundary(Rect rect, double x, double y) {
        if (x < rect.x() - 1e-6 || x > rect.right() + 1e-6 || y < rect.y() - 1e-6 || y > rect.bottom() + 1e-6) {
            return false;
        }
        return Math.abs(x - rect.x()) < 1e-6 || Math.abs(x - rect.right()) < 1e-6
                || Math.abs(y - rect.y()) < 1e-6 || Math.abs(y - rect.bottom()) < 1e-6;
    }

    @Test
    void layoutDrawsRequirementAndElementCardsWithArrowAndLabel() {
        DiagramLayout layout = layout("""
                requirementDiagram
                  direction LR
                  requirement req_a {
                    id: 1
                    text: 最初の要件
                    risk: high
                    verifymethod: test
                  }
                  element elem_b {
                    type: simulation
                    docRef: docs/b
                  }
                  elem_b - satisfies -> req_a
                """);
        Infos info = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(info.nodes).hasSize(2);
        NodeVis req = info.node("req_a");
        NodeVis elem = info.node("elem_b");
        assertThat(req.kind).isEqualTo("requirement");
        assertThat(req.fillHex).isEqualTo(palette.nodeFill().hex());
        assertThat(req.text()).contains("requirement", "req_a", "id: 1", "text: 最初の要件", "risk: high",
                "verifymethod: test");
        assertThat(req.rect.width()).isGreaterThanOrEqualTo(180.0 - 1e-6);
        assertThat(elem.kind).isEqualTo("element");
        assertThat(elem.fillHex).isEqualTo(mixHex(palette.pieColor(0), palette.background(), 0.14));
        assertThat(elem.text()).contains("element", "elem_b", "type: simulation", "docref: docs/b");
        assertThat(elem.rect.width()).isGreaterThanOrEqualTo(140.0 - 1e-6);
        assertThat(elem.rect.right()).isLessThan(req.rect.x());

        assertThat(info.edges).hasSize(1);
        EdgeVis edge = info.edges.get(0);
        assertThat(edge.strokePath.stroke().color().hex()).isEqualTo(palette.line().hex());
        assertThat(edge.strokePath.stroke().width()).isCloseTo(1.4, offset(1e-6));
        assertThat(edge.arrow.fill().color().hex()).isEqualTo(palette.line().hex());
        double[] start = firstPoint(edge.strokePath.path());
        assertThat(start[0]).isCloseTo(elem.rect.right(), offset(1e-6));
        assertThat(start[1]).isCloseTo(elem.rect.centerY(), offset(1e-6));
        double[] tip = firstPoint(edge.arrow.path());
        assertThat(tip[0]).isCloseTo(req.rect.x(), offset(1e-6));
        assertThat(tip[1]).isCloseTo(req.rect.centerY(), offset(1e-6));

        assertThat(info.labels).hasSize(1);
        LabelVis label = info.labels.get(0);
        assertThat(label.text).isEqualTo("satisfies");
        assertThat(label.fillHex).isEqualTo(palette.edgeLabelBackground().hex());
        assertThat(overlaps(label.rect, req.rect)).isFalse();
        assertThat(overlaps(label.rect, elem.rect)).isFalse();
        List<Rect> all = List.of(req.rect, elem.rect, label.rect);
        for (Rect r : all) {
            assertThat(r.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(r.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
    }

    @Test
    void directionsAndDuplicateEdgesDistributePortsAndKeepLabelsSeparate() {
        String chain = """
                requirementDiagram
                  direction %s
                  element a {
                  }
                  element b {
                  }
                  a - traces -> b
                """;
        Infos tb = inspect(layout(chain.formatted("TB")));
        Infos bt = inspect(layout(chain.formatted("BT")));
        Infos lr = inspect(layout(chain.formatted("LR")));
        Infos rl = inspect(layout(chain.formatted("RL")));
        assertThat(tb.node("a").rect.centerY()).isLessThan(tb.node("b").rect.centerY());
        assertThat(bt.node("a").rect.centerY()).isGreaterThan(bt.node("b").rect.centerY());
        assertThat(lr.node("a").rect.centerX()).isLessThan(lr.node("b").rect.centerX());
        assertThat(rl.node("a").rect.centerX()).isGreaterThan(rl.node("b").rect.centerX());

        Infos multi = inspect(layout("""
                requirementDiagram
                  element e {
                  }
                  requirement r {
                    id: 1
                    text: t
                    risk: low
                    verifymethod: test
                  }
                  e - satisfies -> r
                  r <- copies - e
                """));
        assertThat(multi.nodes).hasSize(2);
        NodeVis e = multi.node("e");
        NodeVis r = multi.node("r");
        assertThat(multi.edges).hasSize(2);
        assertThat(multi.labels).extracting(l -> l.text).containsExactly("satisfies", "copies");
        assertNoOverlap(List.of(multi.labels.get(0).rect, multi.labels.get(1).rect), "labels");
        for (int i = 0; i < multi.edges.size(); i++) {
            assertThat(overlaps(multi.labels.get(i).rect, e.rect)).isFalse();
            assertThat(overlaps(multi.labels.get(i).rect, r.rect)).isFalse();
            double[] start = firstPoint(multi.edges.get(i).strokePath.path());
            assertThat(onBoundary(e.rect, start[0], start[1])).isTrue();
            double[] tip = firstPoint(multi.edges.get(i).arrow.path());
            assertThat(onBoundary(r.rect, tip[0], tip[1])).isTrue();
        }
        double[] tip0 = firstPoint(multi.edges.get(0).arrow.path());
        double[] tip1 = firstPoint(multi.edges.get(1).arrow.path());
        assertThat(Math.abs(tip0[0] - tip1[0]) + Math.abs(tip0[1] - tip1[1])).isGreaterThan(1.0);
    }

    @Test
    void longTextWrapsEmptyElementHasNoBodyAndNodesStayInsideCanvas() {
        DiagramLayout layout = layout("""
                requirementDiagram
                  requirement long_req {
                    id: REQ-LONG-001
                    text: とても長い要件テキストをここに書いて折り返しとカードの高さの増加を確認するために十分な長さにします
                    risk: medium
                    verifymethod: demonstration
                  }
                  element empty_elem {
                  }
                  long_req - traces -> empty_elem
                """);
        Infos info = inspect(layout);
        NodeVis req = info.node("long_req");
        NodeVis elem = info.node("empty_elem");
        assertThat(req.texts).hasSize(3);
        assertThat(req.texts.get(2).lines().size()).isGreaterThan(4);
        assertThat(req.text()).contains("id: REQ-LONG-001", "risk: medium", "verifymethod: demonstration");
        assertThat(elem.texts).hasSize(2);
        assertThat(elem.text()).contains("element", "empty_elem");
        assertThat(elem.body).isEmpty();
        assertNoOverlap(List.of(req.rect, elem.rect), "nodes");
        assertThat(info.labels).hasSize(1);
        Rect label = info.labels.get(0).rect;
        for (NodeVis n : info.nodes) {
            assertThat(overlaps(label, n.rect)).isFalse();
        }
        for (Rect r : List.of(req.rect, elem.rect, label)) {
            assertThat(r.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(r.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
    }

    @Test
    void complexGraphSatisfiesNodeLabelAndArrowInvariants() {
        DiagramLayout layout = layout("""
                requirementDiagram
                  direction LR
                  requirement a {
                    id: 1
                    text: a
                    risk: low
                    verifymethod: test
                  }
                  requirement b {
                    id: 2
                    text: b
                    risk: medium
                    verifymethod: analysis
                  }
                  element e1 {
                    type: simulation
                  }
                  element e2 {
                    type: test
                  }
                  e1 - satisfies -> a
                  a - derives -> b
                  b - traces -> a
                  e2 - verifies -> b
                  a <- copies - e2
                """);
        Infos info = inspect(layout);
        assertThat(info.nodes).hasSize(4);
        assertThat(info.edges).hasSize(5);
        assertThat(info.labels).extracting(l -> l.text)
                .containsExactly("satisfies", "derives", "traces", "verifies", "copies");
        String[] sources = {"e1", "a", "b", "e2", "e2"};
        String[] targets = {"a", "b", "a", "b", "a"};
        for (int i = 0; i < 5; i++) {
            NodeVis src = info.node(sources[i]);
            NodeVis dst = info.node(targets[i]);
            double[] start = firstPoint(info.edges.get(i).strokePath.path());
            assertThat(onBoundary(src.rect, start[0], start[1])).as("source of edge %d", i).isTrue();
            double[] tip = firstPoint(info.edges.get(i).arrow.path());
            assertThat(onBoundary(dst.rect, tip[0], tip[1])).as("target of edge %d", i).isTrue();
        }
        List<Rect> nodeRects = info.nodes.stream().map(n -> n.rect).toList();
        assertNoOverlap(nodeRects, "nodes");
        for (LabelVis label : info.labels) {
            assertThat(label.fillHex).isEqualTo(Themes.of(Theme.DEFAULT).edgeLabelBackground().hex());
            for (NodeVis n : info.nodes) {
                assertThat(overlaps(label.rect, n.rect)).as("label %s vs node %s", label.text, n.name).isFalse();
            }
            assertThat(label.rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(label.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(label.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(label.rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
        List<Rect> labelRects = info.labels.stream().map(l -> l.rect).toList();
        assertNoOverlap(labelRects, "labels");
        for (Rect r : nodeRects) {
            assertThat(r.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(r.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
    }
}
