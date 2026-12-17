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
package io.github.naofum.mermaid4j.internal.radar;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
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
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.style.Themes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

class RadarLayoutTest {

    private static RenderContext ctx(List<RenderWarning> warnings) {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), warnings, Long.MAX_VALUE);
    }

    private static DiagramLayout layout(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        RenderContext ctx = ctx(new ArrayList<>());
        RadarModel model = RadarParser.parse(pre, ctx);
        return RadarLayout.layout(model, ctx);
    }

    private static final class CurveVis {
        List<double[]> points = new ArrayList<>();
        String fillHex;
        double fillOpacity;
        String strokeHex;
        double strokeWidth;
    }

    private static final class TextVis {
        String text;
        TextNode node;
        Rect rect;
    }

    private static final class Infos {
        final List<EllipseNode> ellipses = new ArrayList<>();
        final List<PathNode> paths = new ArrayList<>();
        final List<CurveVis> curves = new ArrayList<>();
        final List<TextVis> texts = new ArrayList<>();
        final List<Rect> legendSwatches = new ArrayList<>();
        final List<TextVis> legendTexts = new ArrayList<>();
        PathNode axisPath;
        final List<double[]> axisVertices = new ArrayList<>();
        double[] center;

        CurveVis curve(int index) {
            return curves.get(index);
        }

        TextVis text(String value) {
            return texts.stream().filter(t -> t.text.equals(value)).findFirst().orElseThrow();
        }
    }

    private static Infos inspect(DiagramLayout layout) {
        Infos info = new Infos();
        for (SceneNode node : layout.nodes()) {
            if (node instanceof EllipseNode e) {
                info.ellipses.add(e);
            } else if (node instanceof PathNode p) {
                if (p.stroke() != null && p.stroke().opacity() == 0.3) {
                    info.paths.add(p);
                } else if (p.stroke() != null && p.fill() == null && p.stroke().width() == 1.5) {
                    info.axisPath = p;
                } else {
                    info.paths.add(p);
                }
            } else if (node instanceof TextNode t) {
                info.texts.add(textVis(t));
            } else if (node instanceof Group g) {
                PathNode path = null;
                RectNode swatch = null;
                TextNode text = null;
                for (SceneNode child : g.children()) {
                    if (child instanceof PathNode p) {
                        path = p;
                    } else if (child instanceof RectNode r) {
                        swatch = r;
                    } else if (child instanceof TextNode t) {
                        text = t;
                    }
                }
                if (path != null) {
                    CurveVis cv = new CurveVis();
                    cv.fillHex = path.fill().color().hex();
                    cv.fillOpacity = path.fill().opacity();
                    cv.strokeHex = path.stroke().color().hex();
                    cv.strokeWidth = path.stroke().width();
                    cv.points = curvePoints(path.path());
                    info.curves.add(cv);
                } else if (swatch != null && text != null) {
                    info.legendSwatches.add(new Rect(swatch.x(), swatch.y(), swatch.width(), swatch.height()));
                    info.legendTexts.add(textVis(text));
                }
            }
        }
        // Axis path: moveTo points are the center, lineTo points are axis vertices.
        if (info.axisPath != null) {
            for (Path.Segment segment : info.axisPath.path().segments()) {
                if (segment instanceof Path.MoveTo m && info.center == null) {
                    info.center = new double[] {m.x(), m.y()};
                } else if (segment instanceof Path.LineTo l) {
                    info.axisVertices.add(new double[] {l.x(), l.y()});
                }
            }
        }
        return info;
    }

    private static TextVis textVis(TextNode t) {
        String text = joinLines(t);
        double width = t.lines().stream().mapToDouble(TextNode.Line::width).max().orElse(0.0);
        double top = t.lines().stream().mapToDouble(TextNode.Line::baselineY).min().orElse(0.0) - t.fontSize();
        double bottom = t.lines().stream().mapToDouble(TextNode.Line::baselineY).max().orElse(0.0)
                + t.fontSize() * 0.25;
        TextVis tv = new TextVis();
        tv.text = text;
        tv.node = t;
        tv.rect = new Rect(t.left(), top, width, bottom - top);
        return tv;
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

    private static List<double[]> points(Path path) {
        List<double[]> points = new ArrayList<>();
        for (Path.Segment segment : path.segments()) {
            if (segment instanceof Path.MoveTo m) {
                points.add(new double[] {m.x(), m.y()});
            } else if (segment instanceof Path.LineTo l) {
                points.add(new double[] {l.x(), l.y()});
            }
        }
        return points;
    }

    private static List<double[]> curvePoints(Path path) {
        List<double[]> points = new ArrayList<>();
        for (Path.Segment segment : path.segments()) {
            if (segment instanceof Path.MoveTo m) {
                points.add(new double[] {m.x(), m.y()});
            } else if (segment instanceof Path.LineTo l) {
                points.add(new double[] {l.x(), l.y()});
            }
        }
        return points;
    }

    private static double[] vertex(Infos info, int axisIndex, int axisCount) {
        return info.axisVertices.get(axisIndex);
    }

    private static boolean overlaps(Rect a, Rect b) {
        return a.x() < b.right() - 1e-6 && b.x() < a.right() - 1e-6
                && a.y() < b.bottom() - 1e-6 && b.y() < a.bottom() - 1e-6;
    }

    @Test
    void circleChartDrawsGridAxesProportionalCurvesLabelsAndLegend() {
        DiagramLayout layout = layout("""
                radar
                  title "Performance"
                  axis speed["Speed"], quality["Quality"], cost["Cost"], ease["Ease"]
                  curve a["Alpha"]{4, 3, 2, 4}
                  curve b["Beta"]{2, 4, 3, 1}
                  max 5
                  min 0
                """);
        Infos info = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(info.center).isNotNull();
        assertThat(info.axisVertices).hasSize(4);
        assertThat(info.ellipses).hasSize(5);
        double[] center = info.center;
        for (int j = 0; j < 5; j++) {
            EllipseNode ring = info.ellipses.get(j);
            double expected = 150.0 * (j + 1) / 5.0;
            assertThat(ring.cx()).isCloseTo(center[0], offset(1e-6));
            assertThat(ring.cy()).isCloseTo(center[1], offset(1e-6));
            assertThat(ring.rx()).isCloseTo(expected, offset(1e-6));
            assertThat(ring.ry()).isCloseTo(expected, offset(1e-6));
            assertThat(ring.fill()).isNull();
            assertThat(ring.stroke().color().hex()).isEqualTo(palette.line().hex());
            assertThat(ring.stroke().width()).isCloseTo(1.0, offset(1e-6));
            assertThat(ring.stroke().opacity()).isCloseTo(0.3, offset(1e-6));
        }
        for (int i = 0; i < 4; i++) {
            double[] v = vertex(info, i, 4);
            double angle = -Math.PI / 2.0 + 2.0 * Math.PI * i / 4.0;
            assertThat(v[0]).isCloseTo(center[0] + Math.cos(angle) * 150.0, offset(1e-6));
            assertThat(v[1]).isCloseTo(center[1] + Math.sin(angle) * 150.0, offset(1e-6));
            assertThat(Math.hypot(v[0] - center[0], v[1] - center[1])).isCloseTo(150.0, offset(1e-6));
        }
        assertThat(info.axisPath.stroke().color().hex()).isEqualTo(palette.line().hex());
        assertThat(info.axisPath.stroke().width()).isCloseTo(1.5, offset(1e-6));

        assertThat(info.curves).hasSize(2);
        double[][] expectedValues = {{4, 3, 2, 4}, {2, 4, 3, 1}};
        for (int ci = 0; ci < 2; ci++) {
            CurveVis curve = info.curve(ci);
            assertThat(curve.fillHex).isEqualTo(palette.pieColor(ci).hex());
            assertThat(curve.strokeHex).isEqualTo(palette.pieColor(ci).hex());
            assertThat(curve.fillOpacity).isCloseTo(0.18, offset(1e-6));
            assertThat(curve.strokeWidth).isCloseTo(2.0, offset(1e-6));
            assertThat(curve.points).hasSize(4);
            for (int i = 0; i < 4; i++) {
                double[] pt = curve.points.get(i);
                double expectedRadius = 150.0 * expectedValues[ci][i] / 5.0;
                double dx = pt[0] - center[0];
                double dy = pt[1] - center[1];
                assertThat(Math.hypot(dx, dy)).isCloseTo(expectedRadius, offset(1e-6));
                double[] v = vertex(info, i, 4);
                double expectedAngle = Math.atan2(v[1] - center[1], v[0] - center[0]);
                if (expectedRadius > 1e-9) {
                    double angle = Math.atan2(dy, dx);
                    assertThat(Math.sin(angle - expectedAngle)).isCloseTo(0.0, offset(1e-6));
                }
            }
        }
        assertThat(info.axisPath.path().segments().stream()
                .filter(s -> s instanceof Path.Close).count()).isZero();

        assertThat(info.texts).extracting(t -> t.text)
                .contains("Speed", "Quality", "Cost", "Ease");
        assertThat(info.legendSwatches).hasSize(2);
        assertThat(info.legendTexts).extracting(t -> t.text).containsExactly("Alpha", "Beta");
        assertThat(info.legendTexts.get(0).node.fontSize()).isCloseTo(14.0, offset(1e-6));
        assertThat(overlaps(info.legendTexts.get(0).rect, info.legendTexts.get(1).rect)).isFalse();
        assertThat(overlaps(info.legendSwatches.get(0), info.legendSwatches.get(1))).isFalse();
        for (TextVis t : info.texts) {
            assertThat(t.rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(t.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(t.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(t.rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
        for (TextVis t : info.legendTexts) {
            assertThat(t.rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(t.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(t.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(t.rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
        // Axis labels, legend, and circle fit inside canvas; center remains inside layout.
        assertThat(center[0]).isBetween(0.0, (double) layout.width());
        assertThat(center[1]).isBetween(0.0, (double) layout.height());
    }

    @Test
    void polygonGraticuleClampsValuesAndShowLegendFalseHidesLegend() {
        DiagramLayout layout = layout("""
                radar
                  axis A, B, C
                  curve first{-5, 20, 5}
                  curve second{0, 10, 2.5}
                  min 0
                  max 10
                  ticks 3
                  graticule polygon
                  showLegend false
                """);
        Infos info = inspect(layout);
        assertThat(info.ellipses).isEmpty();
        assertThat(info.paths).hasSize(3);
        for (PathNode path : info.paths) {
            assertThat(path.stroke().opacity()).isCloseTo(0.3, offset(1e-6));
            List<double[]> pts = points(path.path());
            assertThat(pts).hasSize(3);
            assertThat(path.path().segments().stream().anyMatch(s -> s instanceof Path.Close)).isTrue();
        }
        double[] center = info.center;
        CurveVis first = info.curve(0);
        assertThat(first.points).hasSize(3);
        double[] expectedRadius = {0.0, 150.0, 75.0};
        for (int i = 0; i < 3; i++) {
            double[] pt = first.points.get(i);
            double r = Math.hypot(pt[0] - center[0], pt[1] - center[1]);
            assertThat(r).isCloseTo(expectedRadius[i], offset(1e-6));
        }
        assertThat(info.legendSwatches).isEmpty();
        assertThat(info.legendTexts).isEmpty();
        assertThat(info.texts).extracting(t -> t.text).contains("A", "B", "C");
        // Curves now render first vertex at the center because -5 clamps to min 0.
        assertThat(first.points.get(0)[0]).isCloseTo(center[0], offset(1e-6));
        assertThat(first.points.get(0)[1]).isCloseTo(center[1], offset(1e-6));
    }

    @Test
    void autoMaxWrapsLabelsHtmlWarningsCjkAndTextStaysWithinCanvas() {
        List<RenderWarning> warnings = new ArrayList<>();
        PreprocessedSource pre = SourcePreprocessor.process("""
                radar
                  axis longAxis["<b>とても長い</b>軸ラベルとても長い軸ラベル"], b["B"], c["C"]
                  curve data["系列"]{2, 4, 6}
                """);
        RenderContext ctx = ctx(warnings);
        RadarModel model = RadarParser.parse(pre, ctx);
        DiagramLayout layout = RadarLayout.layout(model, ctx);
        Infos info = inspect(layout);
        assertThat(model.max()).isEqualTo(6.0);
        assertThat(model.min()).isEqualTo(0.0);
        assertThat(warnings).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        TextVis longLabel = info.texts.stream()
                .filter(t -> t.text.replace("\n", "").equals("とても長い軸ラベルとても長い軸ラベル"))
                .findFirst().orElseThrow();
        assertThat(longLabel.node.lines()).hasSizeGreaterThan(1);
        assertThat(longLabel.rect.x()).isGreaterThanOrEqualTo(-1e-6);
        assertThat(longLabel.rect.y()).isGreaterThanOrEqualTo(-1e-6);
        assertThat(longLabel.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
        assertThat(longLabel.rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        assertThat(info.legendTexts).extracting(t -> t.text).containsExactly("系列");
    }

    @Test
    void layoutIsDeterministicAndTitleLabelsFallBackToIds() {
        String source = """
                radar
                  axis alpha, beta, gamma
                  curve c1{1, 2, 3}
                  curve c2{3, 2, 1}
                """;
        DiagramLayout first = layout(source);
        DiagramLayout second = layout(source);
        assertThat(first.width()).isEqualTo(second.width());
        assertThat(first.height()).isEqualTo(second.height());
        assertThat(first.nodes()).hasSameSizeAs(second.nodes());
        Infos info = inspect(first);
        assertThat(info.texts).extracting(t -> t.text).contains("alpha", "beta", "gamma");
        assertThat(info.legendTexts).extracting(t -> t.text).containsExactly("c1", "c2");
        for (CurveVis curve : info.curves) {
            for (double[] pt : curve.points) {
                assertThat(Math.hypot(pt[0] - info.center[0], pt[1] - info.center[1]))
                        .isLessThanOrEqualTo(150.0 + 1e-6);
            }
        }
    }
}
