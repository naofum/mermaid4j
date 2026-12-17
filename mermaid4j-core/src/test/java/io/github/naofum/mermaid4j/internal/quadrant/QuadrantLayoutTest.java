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
package io.github.naofum.mermaid4j.internal.quadrant;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.EllipseNode;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

class QuadrantLayoutTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static DiagramLayout layout(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        QuadrantModel model = QuadrantParser.parse(pre, ctx());
        return QuadrantLayout.layout(model, ctx());
    }

    private static final class PointVis {
        String label;
        EllipseNode marker;
        TextNode labelNode;
    }

    private static final class Infos {
        final List<RectNode> fills = new ArrayList<>();
        RectNode border;
        PathNode cross;
        final List<TextNode> labels = new ArrayList<>();
        final List<PointVis> points = new ArrayList<>();
        double plotX;
        double plotY;
        double plotW;
        double plotH;

        double plotRight() {
            return plotX + plotW;
        }

        double plotBottom() {
            return plotY + plotH;
        }

        PointVis point(String label) {
            return points.stream().filter(p -> p.label.equals(label)).findFirst().orElseThrow();
        }

        TextNode label(String text) {
            return labels.stream().filter(t -> firstLine(t).equals(text)).findFirst().orElseThrow();
        }
    }

    private static Infos inspect(DiagramLayout layout) {
        Infos info = new Infos();
        for (SceneNode node : layout.nodes()) {
            if (node instanceof RectNode r) {
                if (r.fill() != null) {
                    info.fills.add(r);
                } else {
                    info.border = r;
                }
            } else if (node instanceof PathNode p) {
                info.cross = p;
            } else if (node instanceof TextNode t) {
                info.labels.add(t);
            } else if (node instanceof Group g) {
                EllipseNode marker = null;
                TextNode text = null;
                for (SceneNode child : g.children()) {
                    if (child instanceof EllipseNode e) {
                        marker = e;
                    } else if (child instanceof TextNode t) {
                        text = t;
                    }
                }
                if (marker != null && text != null) {
                    PointVis pv = new PointVis();
                    pv.label = firstLine(text);
                    pv.marker = marker;
                    pv.labelNode = text;
                    info.points.add(pv);
                }
            }
        }
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (RectNode r : info.fills) {
            minX = Math.min(minX, r.x());
            minY = Math.min(minY, r.y());
            maxX = Math.max(maxX, r.x() + r.width());
            maxY = Math.max(maxY, r.y() + r.height());
        }
        info.plotX = minX;
        info.plotY = minY;
        info.plotW = maxX - minX;
        info.plotH = maxY - minY;
        return info;
    }

    private static String firstLine(TextNode t) {
        return t.lines().isEmpty() ? "" : t.lines().get(0).text();
    }

    private static double maxWidth(TextNode t) {
        return t.lines().stream().mapToDouble(TextNode.Line::width).max().orElse(0.0);
    }

    private static String mixHex(Rgba color, Rgba background, double ratio) {
        double bgRatio = 1.0 - ratio;
        return String.format("#%02x%02x%02x",
                (int) Math.round(color.r() * ratio + background.r() * bgRatio),
                (int) Math.round(color.g() * ratio + background.g() * bgRatio),
                (int) Math.round(color.b() * ratio + background.b() * bgRatio));
    }

    private static String darkenHex(Rgba c) {
        return String.format("#%02x%02x%02x",
                (int) Math.round(c.r() * 0.72),
                (int) Math.round(c.g() * 0.72),
                (int) Math.round(c.b() * 0.72));
    }

    private static List<double[]> lines(Path path) {
        List<double[]> lines = new ArrayList<>();
        double cx = 0;
        double cy = 0;
        for (Path.Segment segment : path.segments()) {
            if (segment instanceof Path.MoveTo m) {
                cx = m.x();
                cy = m.y();
            } else if (segment instanceof Path.LineTo l) {
                lines.add(new double[] {cx, cy, l.x(), l.y()});
                cx = l.x();
                cy = l.y();
            }
        }
        return lines;
    }

    @Test
    void layoutDrawsQuadrantsAxesLabelsAndPointsInNormalizedCoordinates() {
        String source = """
                quadrantChart
                  x-axis Low --> High
                  y-axis Bottom --> Top
                  quadrant-1 TR
                  quadrant-2 TL
                  quadrant-3 BL
                  quadrant-4 BR
                  A: [0.25, 0.75]
                  B: [0.75, 0.75]
                  C: [0.25, 0.25]
                  D: [0.75, 0.25]
                  E: [0.5, 0.5]
                """;
        DiagramLayout layout = layout(source);
        Infos info = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);

        assertThat(info.fills).hasSize(4);
        assertThat(info.border).isNotNull();
        assertThat(info.border.fill()).isNull();
        assertThat(info.border.stroke().width()).isCloseTo(2.0, offset(1e-6));
        assertThat(info.plotW).isCloseTo(480.0, offset(1e-6));
        assertThat(info.plotH).isCloseTo(480.0, offset(1e-6));
        assertThat(info.border.x()).isCloseTo(info.plotX, offset(1e-6));
        assertThat(info.border.y()).isCloseTo(info.plotY, offset(1e-6));
        assertThat(info.border.width()).isCloseTo(info.plotW, offset(1e-6));
        assertThat(info.border.height()).isCloseTo(info.plotH, offset(1e-6));
        for (int i = 0; i < info.fills.size(); i++) {
            for (int j = i + 1; j < info.fills.size(); j++) {
                RectNode a = info.fills.get(i);
                RectNode b = info.fills.get(j);
                boolean overlap = a.x() < b.x() + b.width() && b.x() < a.x() + a.width()
                        && a.y() < b.y() + b.height() && b.y() < a.y() + a.height();
                assertThat(overlap).isFalse();
            }
        }
        double half = 240.0;
        Map<String, String> quadrantFills = new LinkedHashMap<>();
        for (RectNode r : info.fills) {
            String key = (r.x() > info.plotX + 1.0 ? "R" : "L") + (r.y() > info.plotY + 1.0 ? "B" : "T");
            quadrantFills.put(key, r.fill().color().hex());
            assertThat(r.width()).isCloseTo(half, offset(1e-6));
            assertThat(r.height()).isCloseTo(half, offset(1e-6));
        }
        assertThat(quadrantFills.get("RT")).isEqualTo(mixHex(palette.pieColor(0), palette.background(), 0.14));
        assertThat(quadrantFills.get("LT")).isEqualTo(mixHex(palette.pieColor(1), palette.background(), 0.14));
        assertThat(quadrantFills.get("LB")).isEqualTo(mixHex(palette.pieColor(2), palette.background(), 0.14));
        assertThat(quadrantFills.get("RB")).isEqualTo(mixHex(palette.pieColor(3), palette.background(), 0.14));

        assertThat(info.cross).isNotNull();
        assertThat(info.cross.stroke().width()).isCloseTo(1.0, offset(1e-6));
        List<double[]> lines = lines(info.cross.path());
        assertThat(lines).hasSize(2);
        double midX = info.plotX + info.plotW / 2.0;
        double midY = info.plotY + info.plotH / 2.0;
        assertThat(lines.get(0)[0]).isCloseTo(midX, offset(1e-6));
        assertThat(lines.get(0)[1]).isCloseTo(info.plotY, offset(1e-6));
        assertThat(lines.get(0)[2]).isCloseTo(midX, offset(1e-6));
        assertThat(lines.get(0)[3]).isCloseTo(info.plotBottom(), offset(1e-6));
        assertThat(lines.get(1)[0]).isCloseTo(info.plotX, offset(1e-6));
        assertThat(lines.get(1)[1]).isCloseTo(midY, offset(1e-6));
        assertThat(lines.get(1)[2]).isCloseTo(info.plotRight(), offset(1e-6));
        assertThat(lines.get(1)[3]).isCloseTo(midY, offset(1e-6));

        TextNode low = info.label("Low");
        TextNode high = info.label("High");
        TextNode bottom = info.label("Bottom");
        TextNode top = info.label("Top");
        assertThat(low.anchor()).isEqualTo(Anchor.START);
        assertThat(high.anchor()).isEqualTo(Anchor.START);
        assertThat(low.bold()).isFalse();
        assertThat(low.anchorX()).isCloseTo(info.plotX, offset(1e-6));
        assertThat(high.anchorX() + maxWidth(high)).isCloseTo(info.plotRight(), offset(1e-6));
        assertThat(low.lines().get(0).baselineY()).isGreaterThan(info.plotBottom());
        assertThat(high.lines().get(0).baselineY()).isGreaterThan(info.plotBottom());
        assertThat(bottom.anchorX() + maxWidth(bottom)).isCloseTo(info.plotX - 8.0, offset(1e-6));
        assertThat(top.anchorX() + maxWidth(top)).isCloseTo(info.plotX - 8.0, offset(1e-6));
        assertThat(top.lines().get(0).baselineY()).isLessThan(info.plotY + 40.0);
        assertThat(bottom.lines().get(0).baselineY()).isGreaterThan(info.plotBottom() - 40.0);
        assertThat(low.fill().color().hex()).isEqualTo(palette.text().hex());

        TextNode tr = info.label("TR");
        TextNode tl = info.label("TL");
        TextNode bl = info.label("BL");
        TextNode br = info.label("BR");
        for (TextNode t : List.of(tr, tl, bl, br)) {
            assertThat(t.anchor()).isEqualTo(Anchor.MIDDLE);
            assertThat(t.bold()).isTrue();
            assertThat(t.fill().color().hex()).isEqualTo(palette.text().hex());
        }
        assertThat(tr.anchorX()).isCloseTo(info.plotX + 360.0, offset(1e-6));
        assertThat(tl.anchorX()).isCloseTo(info.plotX + 120.0, offset(1e-6));
        assertThat(bl.anchorX()).isCloseTo(info.plotX + 120.0, offset(1e-6));
        assertThat(br.anchorX()).isCloseTo(info.plotX + 360.0, offset(1e-6));
        assertThat(tr.lines().get(0).baselineY()).isLessThan(bl.lines().get(0).baselineY());

        Map<String, double[]> coords = Map.of("A", new double[] {0.25, 0.75}, "B", new double[] {0.75, 0.75},
                "C", new double[] {0.25, 0.25}, "D", new double[] {0.75, 0.25}, "E", new double[] {0.5, 0.5});
        Rgba defaultFill = palette.pieColor(4);
        for (Map.Entry<String, double[]> e : coords.entrySet()) {
            PointVis pv = info.point(e.getKey());
            double expectedX = info.plotX + e.getValue()[0] * info.plotW;
            double expectedY = info.plotY + (1.0 - e.getValue()[1]) * info.plotH;
            assertThat(pv.marker.cx()).isCloseTo(expectedX, offset(1e-6));
            assertThat(pv.marker.cy()).isCloseTo(expectedY, offset(1e-6));
            assertThat(pv.marker.rx()).isCloseTo(5.0, offset(1e-6));
            assertThat(pv.marker.ry()).isCloseTo(5.0, offset(1e-6));
            assertThat(pv.marker.fill().color().hex()).isEqualTo(defaultFill.hex());
            assertThat(pv.marker.stroke().color().hex()).isEqualTo(darkenHex(defaultFill));
            assertThat(pv.marker.stroke().width()).isCloseTo(1.2, offset(1e-6));
            assertThat(pv.labelNode.lines().get(0).baselineY()).isGreaterThan(pv.marker.cy() + 5.0);
            assertThat(pv.labelNode.fill().color().hex()).isEqualTo(palette.text().hex());
        }
        assertThat(info.points).hasSize(5);
        assertThat(layout.width()).isGreaterThanOrEqualTo(info.plotRight() - 1e-6);
        assertThat(layout.height()).isGreaterThanOrEqualTo(info.plotBottom() - 1e-6);
    }

    @Test
    void minimalChartRendersFourQuadrantsOnly() {
        DiagramLayout layout = layout("quadrantChart\n");
        Infos info = inspect(layout);
        assertThat(info.fills).hasSize(4);
        assertThat(info.border).isNotNull();
        assertThat(info.cross).isNotNull();
        assertThat(info.labels).isEmpty();
        assertThat(info.points).isEmpty();
        assertThat(info.plotW).isCloseTo(480.0, offset(1e-6));
        assertThat(info.plotH).isCloseTo(480.0, offset(1e-6));
        assertThat(layout.width()).isGreaterThanOrEqualTo(info.plotRight() - 1e-6);
        assertThat(layout.height()).isGreaterThanOrEqualTo(info.plotBottom() - 1e-6);
    }

    @Test
    void pointStylesApplyDirectThenClassThenTheme() {
        String source = """
                quadrantChart
                  P1: [0.1, 0.1]
                  P2:::c: [0.3, 0.3]
                  P3:::c: [0.5, 0.5] color: #ff3300, radius: 12
                  P4: [0.7, 0.7] radius: 25, color: #00ff33, stroke-color: #10f0f0, stroke-width: 0
                  classDef c color: #109060, radius: 10, stroke-color: #310085, stroke-width: 10px
                """;
        DiagramLayout layout = layout(source);
        Infos info = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        Rgba defaultFill = palette.pieColor(4);

        PointVis p1 = info.point("P1");
        assertThat(p1.marker.rx()).isCloseTo(5.0, offset(1e-6));
        assertThat(p1.marker.fill().color().hex()).isEqualTo(defaultFill.hex());
        assertThat(p1.marker.stroke().color().hex()).isEqualTo(darkenHex(defaultFill));
        assertThat(p1.marker.stroke().width()).isCloseTo(1.2, offset(1e-6));

        PointVis p2 = info.point("P2");
        assertThat(p2.marker.rx()).isCloseTo(10.0, offset(1e-6));
        assertThat(p2.marker.fill().color().hex()).isEqualTo("#109060");
        assertThat(p2.marker.stroke().color().hex()).isEqualTo("#310085");
        assertThat(p2.marker.stroke().width()).isCloseTo(10.0, offset(1e-6));

        PointVis p3 = info.point("P3");
        assertThat(p3.marker.rx()).isCloseTo(12.0, offset(1e-6));
        assertThat(p3.marker.fill().color().hex()).isEqualTo("#ff3300");
        assertThat(p3.marker.stroke().color().hex()).isEqualTo("#310085");
        assertThat(p3.marker.stroke().width()).isCloseTo(10.0, offset(1e-6));

        PointVis p4 = info.point("P4");
        assertThat(p4.marker.rx()).isCloseTo(25.0, offset(1e-6));
        assertThat(p4.marker.fill().color().hex()).isEqualTo("#00ff33");
        assertThat(p4.marker.stroke()).isNull();
    }

    @Test
    void longLabelsWrapExpandPlotAndEdgePointsStayInsideCanvas() {
        String longWord = "VeryLongUnbreakableAxisLabelWithoutAnySpacesAtAll";
        String source = """
                quadrantChart
                  x-axis %s --> %s
                  y-axis とても長い下端の軸ラベルで折り返しを確認するためのテキスト --> とても長い上端の軸ラベルで折り返しを確認するためのテキスト
                  quadrant-1 とても長い象限ラベルのテキストをここに書いて折り返しを確認します
                  quadrant-2 左上の象限ラベル
                  quadrant-3 左下の象限ラベル
                  quadrant-4 右下の象限ラベル
                  とても長い点ラベルのテキストをここに書いて折り返しを確認します: [0, 0]
                  TopRight: [1, 1]
                """.formatted(longWord, longWord);
        DiagramLayout layout = layout(source);
        Infos info = inspect(layout);
        assertThat(info.plotW).isGreaterThan(480.0);
        assertThat(info.plotX).isGreaterThan(0.0);

        TextNode xLeft = info.labels.stream()
                .filter(t -> firstLine(t).equals(longWord) && t.lines().get(0).baselineY() > info.plotBottom())
                .findFirst().orElseThrow();
        TextNode xRight = info.labels.stream()
                .filter(t -> firstLine(t).equals(longWord) && t.lines().get(0).baselineY() > info.plotBottom())
                .reduce((a, b) -> b).orElseThrow();
        assertThat(xLeft.anchorX()).isCloseTo(info.plotX, offset(1e-6));
        assertThat(xLeft.anchorX() + maxWidth(xLeft)).isLessThanOrEqualTo(xRight.anchorX() + 1e-6);
        assertThat(xRight.anchorX() + maxWidth(xRight)).isCloseTo(info.plotRight(), offset(1e-6));
        assertThat(xLeft.lines().size()).isEqualTo(1);

        TextNode quadrantLabel = info.labels.stream()
                .filter(t -> t.bold() && firstLine(t).startsWith("とても長い象限"))
                .findFirst().orElseThrow();
        assertThat(quadrantLabel.lines().size()).isGreaterThan(1);
        assertThat(quadrantLabel.anchorX()).isCloseTo(info.plotX + info.plotW * 0.75, offset(1e-6));

        TextNode yBottom = info.labels.stream()
                .filter(t -> firstLine(t).startsWith("とても長い下端"))
                .findFirst().orElseThrow();
        TextNode yTop = info.labels.stream()
                .filter(t -> firstLine(t).startsWith("とても長い上端"))
                .findFirst().orElseThrow();
        assertThat(yBottom.lines().size()).isGreaterThan(1);
        assertThat(yTop.lines().size()).isGreaterThan(1);
        assertThat(yBottom.anchorX() + maxWidth(yBottom)).isCloseTo(info.plotX - 8.0, offset(1e-6));
        assertThat(yTop.anchorX() + maxWidth(yTop)).isCloseTo(info.plotX - 8.0, offset(1e-6));
        assertThat(yTop.lines().get(yTop.lines().size() - 1).baselineY())
                .isLessThan(yBottom.lines().get(0).baselineY());

        PointVis bottomLeft = info.points.get(0);
        assertThat(bottomLeft.marker.cx()).isCloseTo(info.plotX, offset(1e-6));
        assertThat(bottomLeft.marker.cy()).isCloseTo(info.plotBottom(), offset(1e-6));
        assertThat(bottomLeft.labelNode.lines().size()).isGreaterThan(1);
        assertThat(bottomLeft.labelNode.anchorX()).isCloseTo(info.plotX, offset(1e-6));
        assertThat(bottomLeft.labelNode.anchorX() + maxWidth(bottomLeft.labelNode))
                .isLessThanOrEqualTo(info.plotRight() + 1e-6);
        assertThat(bottomLeft.labelNode.lines().get(bottomLeft.labelNode.lines().size() - 1).baselineY())
                .isLessThan(bottomLeft.marker.cy() - 5.0);

        PointVis topRight = info.points.get(1);
        assertThat(topRight.marker.cx()).isCloseTo(info.plotRight(), offset(1e-6));
        assertThat(topRight.marker.cy()).isCloseTo(info.plotY, offset(1e-6));
        assertThat(topRight.labelNode.anchorX() + maxWidth(topRight.labelNode))
                .isCloseTo(info.plotRight(), offset(1e-6));
        assertThat(topRight.labelNode.lines().get(0).baselineY())
                .isGreaterThan(topRight.marker.cy() + 5.0);

        for (PointVis pv : info.points) {
            assertThat(pv.marker.cx() - pv.marker.rx()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(pv.marker.cy() - pv.marker.ry()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(pv.marker.cx() + pv.marker.rx()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(pv.marker.cy() + pv.marker.ry()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
        assertThat(layout.width()).isGreaterThanOrEqualTo(info.plotRight() - 1e-6);
        assertThat(layout.height()).isGreaterThanOrEqualTo(info.plotBottom() - 1e-6);
    }
}
