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

import io.github.naofum.mermaid4j.internal.sankey.SankeyLayout;
import io.github.naofum.mermaid4j.internal.sankey.SankeyModel;
import io.github.naofum.mermaid4j.internal.sankey.SankeyParser;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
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

class SankeyLayoutTest {

    private static RenderContext ctx(List<RenderWarning> warnings) {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), warnings, Long.MAX_VALUE);
    }

    private static DiagramLayout layout(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        RenderContext ctx = ctx(new ArrayList<>());
        SankeyModel model = SankeyParser.parse(pre, ctx);
        return SankeyLayout.layout(model, ctx);
    }

    private static final class NodeVis {
        String name;
        String value;
        Rect rect;
        String fillHex;
        String strokeHex;
        double strokeWidth;
        double radius;
        TextNode nameText;
        TextNode valueText;
        Rect labelRect;
        String labelFillHex;
        double labelRadius;
    }

    private static final class LinkVis {
        double sourceX;
        double sourceTop;
        double sourceBottom;
        double targetX;
        double targetTop;
        double targetBottom;
        String fillHex;
        double opacity;
    }

    private static final class Infos {
        final List<NodeVis> nodes = new ArrayList<>();
        final List<LinkVis> links = new ArrayList<>();

        NodeVis node(String name) {
            return nodes.stream().filter(n -> n.name.equals(name)).findFirst().orElseThrow();
        }
    }

    private static Infos inspect(DiagramLayout layout) {
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        List<RectNode> nodeRects = new ArrayList<>();
        List<String> nodeStrokes = new ArrayList<>();
        List<Group> labelGroups = new ArrayList<>();
        Infos info = new Infos();
        for (SceneNode node : layout.nodes()) {
            if (!(node instanceof Group group)) {
                continue;
            }
            List<PathNode> paths = new ArrayList<>();
            List<RectNode> rects = new ArrayList<>();
            List<TextNode> texts = new ArrayList<>();
            for (SceneNode child : group.children()) {
                if (child instanceof PathNode p) {
                    paths.add(p);
                } else if (child instanceof RectNode r) {
                    rects.add(r);
                } else if (child instanceof TextNode t) {
                    texts.add(t);
                }
            }
            if (!paths.isEmpty()) {
                PathNode p = paths.get(0);
                LinkVis lv = new LinkVis();
                lv.fillHex = p.fill().color().hex();
                lv.opacity = p.fill().opacity();
                Path path = p.path();
                int cubic = 0;
                for (Path.Segment s : path.segments()) {
                    if (s instanceof Path.MoveTo m) {
                        lv.sourceX = m.x();
                        lv.sourceTop = m.y();
                    } else if (s instanceof Path.CubicTo c) {
                        if (cubic == 0) {
                            lv.targetX = c.x();
                            lv.targetTop = c.y();
                        } else {
                            lv.sourceBottom = c.y();
                        }
                        cubic++;
                    } else if (s instanceof Path.LineTo l) {
                        lv.targetBottom = l.y();
                    }
                }
                info.links.add(lv);
            } else if (texts.isEmpty() && rects.size() == 1) {
                nodeRects.add(rects.get(0));
                nodeStrokes.add(rects.get(0).stroke().color().hex());
            } else if (!texts.isEmpty() && rects.size() == 1) {
                NodeVis nv = new NodeVis();
                nv.name = joinLines(texts.get(0));
                nv.value = joinLines(texts.get(1));
                nv.nameText = texts.get(0);
                nv.valueText = texts.get(1);
                nv.labelRect = new Rect(rects.get(0).x(), rects.get(0).y(), rects.get(0).width(),
                        rects.get(0).height());
                nv.labelFillHex = rects.get(0).fill().color().hex();
                assertThat(nv.labelFillHex).isEqualTo(palette.edgeLabelBackground().hex());
                nv.labelRadius = rects.get(0).rx();
                labelGroups.add(group);
                info.nodes.add(nv);
            }
        }
        assertThat(nodeRects).hasSize(info.nodes.size());
        for (int i = 0; i < info.nodes.size(); i++) {
            RectNode r = nodeRects.get(i);
            NodeVis nv = info.nodes.get(i);
            nv.rect = new Rect(r.x(), r.y(), r.width(), r.height());
            nv.fillHex = r.fill().color().hex();
            nv.strokeHex = nodeStrokes.get(i);
            nv.strokeWidth = r.stroke().width();
            nv.radius = r.rx();
        }
        return info;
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

    private static String darkenHex(io.github.naofum.mermaid4j.internal.color.Rgba c) {
        return String.format("#%02x%02x%02x",
                (int) Math.round(c.r() * 0.72), (int) Math.round(c.g() * 0.72),
                (int) Math.round(c.b() * 0.72));
    }

    private static boolean overlaps(Rect a, Rect b) {
        return a.x() < b.right() - 1e-6 && b.x() < a.right() - 1e-6
                && a.y() < b.bottom() - 1e-6 && b.y() < a.bottom() - 1e-6;
    }

    private static void assertNoOverlap(List<Rect> rects, String label) {
        for (int i = 0; i < rects.size(); i++) {
            for (int j = i + 1; j < rects.size(); j++) {
                assertThat(overlaps(rects.get(i), rects.get(j)))
                        .as("%s %d overlaps %d", label, i, j).isFalse();
            }
        }
    }

    @Test
    void layoutDrawsProportionalNodesRibbonsAndLabels() {
        DiagramLayout layout = layout("""
                sankey-beta
                Coal, Electric Power, 40.5
                Coal, Heating, 10
                Electric Power, Industry, 30.5
                Electric Power, Homes, 10
                """);
        Infos info = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(info.nodes).hasSize(5);
        assertThat(info.links).hasSize(4);
        assertThat(info.nodes).extracting(n -> n.name)
                .containsExactly("Coal", "Electric Power", "Heating", "Industry", "Homes");
        assertThat(info.nodes).extracting(n -> n.value)
                .containsExactly("50.5", "40.5", "10", "30.5", "10");

        NodeVis coal = info.node("Coal");
        NodeVis electric = info.node("Electric Power");
        NodeVis heating = info.node("Heating");
        NodeVis industry = info.node("Industry");
        NodeVis homes = info.node("Homes");
        assertThat(coal.fillHex).isEqualTo(palette.pieColor(0).hex());
        assertThat(electric.fillHex).isEqualTo(palette.pieColor(1).hex());
        assertThat(heating.fillHex).isEqualTo(palette.pieColor(2).hex());
        assertThat(industry.fillHex).isEqualTo(palette.pieColor(3).hex());
        assertThat(homes.fillHex).isEqualTo(palette.pieColor(4).hex());
        assertThat(coal.strokeHex).isEqualTo(darkenHex(palette.pieColor(0)));
        assertThat(coal.strokeWidth).isCloseTo(1.0, offset(1e-6));
        assertThat(coal.radius).isZero();
        assertThat(electric.rect.width()).isCloseTo(14.0, offset(1e-6));

        assertThat(coal.rect.height()).isCloseTo(360.0, offset(1e-6));
        assertThat(electric.rect.height()).isCloseTo(40.5 * 360.0 / 50.5, offset(1e-6));
        assertThat(heating.rect.height()).isCloseTo(10.0 * 360.0 / 50.5, offset(1e-6));
        assertThat(electric.rect.x()).isGreaterThan(coal.rect.x());
        assertThat(heating.rect.x()).isCloseTo(electric.rect.x(), offset(1e-6));
        assertThat(industry.rect.x()).isGreaterThan(electric.rect.x());
        assertThat(homes.rect.x()).isCloseTo(industry.rect.x(), offset(1e-6));
        assertThat(heating.rect.y()).isGreaterThan(electric.rect.y());

        assertThat(coal.labelRect.right()).isLessThanOrEqualTo(coal.rect.x() - 8.0 + 1e-6);
        assertThat(electric.labelRect.x()).isGreaterThanOrEqualTo(electric.rect.right() + 8.0 - 1e-6);
        assertThat(coal.labelRadius).isCloseTo(3.0, offset(1e-6));
        assertThat(coal.nameText.fontSize()).isCloseTo(16.0, offset(1e-6));
        assertThat(coal.valueText.fontSize()).isCloseTo(14.0, offset(1e-6));

        double scale = 360.0 / 50.5;
        double[] expectedThickness = {40.5 * scale, 10.0 * scale, 30.5 * scale, 10.0 * scale};
        String[] sources = {"Coal", "Coal", "Electric Power", "Electric Power"};
        String[] targets = {"Electric Power", "Heating", "Industry", "Homes"};
        for (int i = 0; i < 4; i++) {
            LinkVis link = info.links.get(i);
            NodeVis src = info.node(sources[i]);
            NodeVis dst = info.node(targets[i]);
            assertThat(link.fillHex).isEqualTo(src.fillHex);
            assertThat(link.opacity).isCloseTo(0.35, offset(1e-6));
            assertThat(link.sourceX).isCloseTo(src.rect.right(), offset(1e-6));
            assertThat(link.targetX).isCloseTo(dst.rect.x(), offset(1e-6));
            assertThat(Math.abs(link.sourceBottom - link.sourceTop)).isCloseTo(expectedThickness[i], offset(1e-6));
            assertThat(Math.abs(link.targetBottom - link.targetTop)).isCloseTo(expectedThickness[i], offset(1e-6));
            assertThat(between(link.sourceTop, link.sourceBottom, src.rect.y(), src.rect.bottom())).isTrue();
            assertThat(between(link.targetTop, link.targetBottom, dst.rect.y(), dst.rect.bottom())).isTrue();
        }
        assertThat(overlapsBand(info.links.get(0), info.links.get(1))).isFalse();
        assertThat(overlapsBand(info.links.get(2), info.links.get(3))).isFalse();

        List<Rect> labelRects = info.nodes.stream().map(n -> n.labelRect).toList();
        List<Rect> nodeRects = info.nodes.stream().map(n -> n.rect).toList();
        assertNoOverlap(labelRects, "label");
        assertNoOverlap(nodeRects, "node");
        for (Rect label : labelRects) {
            for (Rect node : nodeRects) {
                assertThat(overlaps(label, node)).isFalse();
            }
        }
        for (NodeVis n : info.nodes) {
            for (Rect r : List.of(n.rect, n.labelRect)) {
                assertThat(r.x()).isGreaterThanOrEqualTo(-1e-6);
                assertThat(r.y()).isGreaterThanOrEqualTo(-1e-6);
                assertThat(r.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
                assertThat(r.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
            }
        }
    }

    private static boolean between(double a, double b, double low, double high) {
        double min = Math.min(a, b);
        double max = Math.max(a, b);
        return min >= low - 1e-6 && max <= high + 1e-6;
    }

    private static boolean overlapsBand(LinkVis a, LinkVis b) {
        double aTop = Math.min(a.sourceTop, a.sourceBottom);
        double aBottom = Math.max(a.sourceTop, a.sourceBottom);
        double bTop = Math.min(b.sourceTop, b.sourceBottom);
        double bBottom = Math.max(b.sourceTop, b.sourceBottom);
        return a.sourceX == b.sourceX && aTop < bBottom - 1e-6 && bTop < aBottom - 1e-6;
    }

    @Test
    void bandsStackParallelLinksAndSkipLayersAndLabelsAvoidNodes() {
        DiagramLayout layout = layout("""
                sankey-beta
                A,B,2
                A,B,3
                A,C,1
                B,D,1
                C,D,1
                A,D,5
                """);
        Infos info = inspect(layout);
        assertThat(info.nodes).hasSize(4);
        assertThat(info.links).hasSize(6);
        NodeVis a = info.node("A");
        NodeVis b = info.node("B");
        NodeVis c = info.node("C");
        NodeVis d = info.node("D");
        assertThat(a.rect.x()).isLessThan(b.rect.x());
        assertThat(b.rect.x()).isCloseTo(c.rect.x(), offset(1e-6));
        assertThat(d.rect.x()).isGreaterThan(b.rect.x());
        assertThat(b.value).isEqualTo("5");
        assertThat(c.value).isEqualTo("1");
        assertThat(d.value).isEqualTo("7");
        assertThat(a.value).isEqualTo("11");

        double scale = 360.0 / 11.0;
        LinkVis ab1 = info.links.get(0);
        LinkVis ab2 = info.links.get(1);
        LinkVis ad = info.links.get(5);
        assertThat(Math.abs(ab1.sourceBottom - ab1.sourceTop)).isCloseTo(2.0 * scale, offset(1e-6));
        assertThat(Math.abs(ab2.sourceBottom - ab2.sourceTop)).isCloseTo(3.0 * scale, offset(1e-6));
        assertThat(overlapsBand(ab1, ab2)).isFalse();
        assertThat(overlapsBand(ab1, ad)).isFalse();
        assertThat(overlapsBand(ab2, ad)).isFalse();
        for (LinkVis link : info.links) {
            NodeVis src = switch (info.links.indexOf(link)) {
                case 0, 1, 2, 5 -> a;
                case 3 -> b;
                case 4 -> c;
                default -> throw new AssertionError();
            };
            NodeVis dst = switch (info.links.indexOf(link)) {
                case 0, 1 -> b;
                case 2 -> c;
                case 3, 4, 5 -> d;
                default -> throw new AssertionError();
            };
            assertThat(between(link.sourceTop, link.sourceBottom, src.rect.y(), src.rect.bottom())).isTrue();
            assertThat(between(link.targetTop, link.targetBottom, dst.rect.y(), dst.rect.bottom())).isTrue();
        }
        assertThat(ad.targetX - ad.sourceX).isGreaterThan(ab1.targetX - ab1.sourceX);

        List<Rect> labelRects = info.nodes.stream().map(n -> n.labelRect).toList();
        List<Rect> nodeRects = info.nodes.stream().map(n -> n.rect).toList();
        assertNoOverlap(labelRects, "label");
        assertNoOverlap(nodeRects, "node");
        for (Rect label : labelRects) {
            for (Rect node : nodeRects) {
                assertThat(overlaps(label, node)).isFalse();
            }
        }
        for (NodeVis n : info.nodes) {
            for (Rect r : List.of(n.rect, n.labelRect)) {
                assertThat(r.x()).isGreaterThanOrEqualTo(-1e-6);
                assertThat(r.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
                assertThat(r.y()).isGreaterThanOrEqualTo(-1e-6);
                assertThat(r.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
            }
        }
    }

    @Test
    void wrapsLongNamesRoundsValuesAndReportsHtmlWarnings() {
        List<RenderWarning> warnings = new ArrayList<>();
        PreprocessedSource pre = SourcePreprocessor.process("""
                sankey-beta
                顧客 <b>太字</b>のとても長いとても長いとても長い名前です,行き先,0.1
                顧客 <b>太字</b>のとても長いとても長いとても長い名前です,別の行き先,0.2
                """);
        RenderContext ctx = ctx(warnings);
        SankeyModel model = SankeyParser.parse(pre, ctx);
        DiagramLayout layout = SankeyLayout.layout(model, ctx);
        Infos info = inspect(layout);
        assertThat(warnings).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        NodeVis source = info.nodes.get(0);
        assertThat(source.name.replace("\n", "")).isEqualTo("顧客 太字のとても長いとても長いとても長い名前です");
        assertThat(source.value).isEqualTo("0.3");
        assertThat(source.nameText.lines()).hasSizeGreaterThan(1);
        assertThat(source.labelRect.width()).isLessThanOrEqualTo(172.0 + 1e-6);
        assertThat(source.labelRect.x()).isGreaterThanOrEqualTo(-1e-6);
    }

    @Test
    void layoutIsDeterministicAndFitsCanvas() {
        String source = """
                sankey-beta
                A,B,1
                A,C,2
                B,D,1
                C,D,2
                """;
        DiagramLayout first = layout(source);
        DiagramLayout second = layout(source);
        assertThat(first.width()).isEqualTo(second.width());
        assertThat(first.height()).isEqualTo(second.height());
        assertThat(first.nodes()).hasSameSizeAs(second.nodes());
        Infos info = inspect(first);
        assertThat(info.nodes).hasSize(4);
        assertThat(info.links).hasSize(4);
        for (NodeVis n : info.nodes) {
            assertThat(n.rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(n.rect.right()).isLessThanOrEqualTo(first.width() + 1e-6);
            assertThat(n.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(n.rect.bottom()).isLessThanOrEqualTo(first.height() + 1e-6);
        }
    }
}
