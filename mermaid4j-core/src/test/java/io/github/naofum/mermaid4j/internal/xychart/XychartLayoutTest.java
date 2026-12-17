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
package io.github.naofum.mermaid4j.internal.xychart;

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

class XychartLayoutTest {

    private static RenderContext ctx(List<RenderWarning> warnings) {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), warnings, Long.MAX_VALUE);
    }

    private static DiagramLayout layout(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        RenderContext ctx = ctx(new ArrayList<>());
        XychartModel model = XychartParser.parse(pre, ctx);
        return XychartLayout.layout(model, ctx);
    }

    private static final class BarVis {
        Rect rect;
        String fillHex;
    }

    private static final class LineVis {
        List<double[]> points = new ArrayList<>();
        String strokeHex;
        double strokeWidth;
    }

    private static final class TextVis {
        String text;
        TextNode node;
        Rect rect;
    }

    private static final class Infos {
        final List<PathNode> paths = new ArrayList<>();
        final List<BarVis> bars = new ArrayList<>();
        final List<LineVis> lines = new ArrayList<>();
        final List<TextVis> texts = new ArrayList<>();
        final List<Rect> legendSwatches = new ArrayList<>();
        final List<TextVis> legendTexts = new ArrayList<>();
        Rect plot;

        PathNode axisPath() {
            return paths.stream().filter(p -> p.stroke() != null && p.stroke().width() == 1.5)
                    .findFirst().orElseThrow();
        }

        PathNode gridPath() {
            return paths.stream().filter(p -> p.stroke() != null && p.stroke().opacity() == 0.15)
                    .findFirst().orElseThrow();
        }

        TextVis text(String value) {
            return texts.stream().filter(t -> t.text.equals(value)).findFirst().orElseThrow();
        }
    }

    private static Infos inspect(DiagramLayout layout) {
        Infos info = new Infos();
        for (SceneNode node : layout.nodes()) {
            if (node instanceof PathNode p) {
                info.paths.add(p);
            } else if (node instanceof TextNode t) {
                info.texts.add(textVis(t));
            } else if (node instanceof Group g) {
                List<PathNode> paths = new ArrayList<>();
                List<RectNode> rects = new ArrayList<>();
                List<TextNode> texts = new ArrayList<>();
                for (SceneNode child : g.children()) {
                    if (child instanceof PathNode p) {
                        paths.add(p);
                    } else if (child instanceof RectNode r) {
                        rects.add(r);
                    } else if (child instanceof TextNode t) {
                        texts.add(t);
                    }
                }
                if (!paths.isEmpty()) {
                    LineVis lv = new LineVis();
                    PathNode p = paths.get(0);
                    lv.strokeHex = p.stroke().color().hex();
                    lv.strokeWidth = p.stroke().width();
                    lv.points.addAll(points(p.path()));
                    info.lines.add(lv);
                } else if (!rects.isEmpty() && texts.isEmpty()) {
                    RectNode r = rects.get(0);
                    BarVis bv = new BarVis();
                    bv.rect = new Rect(r.x(), r.y(), r.width(), r.height());
                    bv.fillHex = r.fill().color().hex();
                    info.bars.add(bv);
                } else if (rects.size() == 1 && texts.size() == 1) {
                    RectNode r = rects.get(0);
                    info.legendSwatches.add(new Rect(r.x(), r.y(), r.width(), r.height()));
                    info.legendTexts.add(textVis(texts.get(0)));
                }
            }
        }
        info.plot = plotRect(layout);
        return info;
    }

    private static TextVis textVis(TextNode t) {
        String text = joinLines(t);
        double width = t.lines().stream().mapToDouble(TextNode.Line::width).max().orElse(0.0);
        double top = t.lines().stream().mapToDouble(TextNode.Line::baselineY).min().orElse(0.0)
                - t.fontSize();
        double bottom = t.lines().stream().mapToDouble(TextNode.Line::baselineY).max().orElse(0.0)
                + t.fontSize() * 0.25;
        double left = t.left();
        TextVis tv = new TextVis();
        tv.text = text;
        tv.node = t;
        tv.rect = new Rect(left, top, width, bottom - top);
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

    private static Rect plotRect(DiagramLayout layout) {
        PathNode axis = null;
        for (SceneNode node : layout.nodes()) {
            if (node instanceof PathNode p && p.stroke() != null && p.stroke().width() == 1.5) {
                axis = p;
                break;
            }
        }
        assertThat(axis).isNotNull();
        List<double[]> pts = points(axis.path());
        double minX = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (double[] pt : pts) {
            minX = Math.min(minX, pt[0]);
            maxX = Math.max(maxX, pt[0]);
            minY = Math.min(minY, pt[1]);
            maxY = Math.max(maxY, pt[1]);
        }
        // Axis extends tick length on left/bottom; recover plot rectangle from grid paths instead.
        PathNode grid = null;
        for (SceneNode node : layout.nodes()) {
            if (node instanceof PathNode p && p.stroke() != null && p.stroke().opacity() == 0.15) {
                grid = p;
                break;
            }
        }
        assertThat(grid).isNotNull();
        List<double[]> gridPts = points(grid.path());
        double gx0 = Double.POSITIVE_INFINITY;
        double gx1 = Double.NEGATIVE_INFINITY;
        double gy0 = Double.POSITIVE_INFINITY;
        double gy1 = Double.NEGATIVE_INFINITY;
        for (double[] pt : gridPts) {
            gx0 = Math.min(gx0, pt[0]);
            gx1 = Math.max(gx1, pt[0]);
            gy0 = Math.min(gy0, pt[1]);
            gy1 = Math.max(gy1, pt[1]);
        }
        // For vertical orientation grid spans plot width and y range; for horizontal grid spans plot height and x range.
        if (gx1 - gx0 >= 500.0) {
            return new Rect(gx0, Math.min(minY, gy0), 560.0, 320.0);
        }
        return new Rect(Math.min(minX, gx0), gy0, 560.0, 320.0);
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
    void verticalChartDrawsAxesGridBarsLinesLabelsAndLegend() {
        DiagramLayout layout = layout("""
                xychart
                  title "Sales Revenue"
                  x-axis "Quarter" [Q1, Q2, Q3]
                  y-axis "Revenue" 0 --> 100
                  bar "Sales" [20, 60, 40]
                  line "Trend" [30, 50, 80]
                """);
        Infos info = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(info.plot.width()).isCloseTo(560.0, offset(1e-6));
        assertThat(info.plot.height()).isCloseTo(320.0, offset(1e-6));
        assertThat(info.bars).hasSize(3);
        assertThat(info.lines).hasSize(1);
        assertThat(info.lines.get(0).strokeWidth).isCloseTo(2.0, offset(1e-6));
        assertThat(info.lines.get(0).strokeHex).isEqualTo(palette.pieColor(1).hex());
        assertThat(info.gridPath().stroke().color().hex()).isEqualTo(palette.line().hex());
        assertThat(info.axisPath().stroke().color().hex()).isEqualTo(palette.line().hex());
        assertThat(info.gridPath().path().segments().size()).isEqualTo(5 * 2);

        assertThat(info.bars).extracting(b -> b.fillHex).containsOnly(palette.pieColor(0).hex());
        List<double[]> trend = info.lines.get(0).points;
        assertThat(trend).hasSize(3);
        Rect plot = info.plot;
        assertThat(info.bars.get(0).rect.y() + info.bars.get(0).rect.height())
                .isCloseTo(plot.bottom(), offset(1e-6));
        assertThat(info.bars.get(1).rect.y()).isLessThan(info.bars.get(0).rect.y());
        assertThat(info.bars.get(1).rect.height()).isGreaterThan(info.bars.get(0).rect.height());
        assertThat(info.bars.get(0).rect.y()).isCloseTo(plot.bottom() - 0.2 * 320.0, offset(1e-6));
        assertThat(trend.get(0)[1]).isCloseTo(plot.bottom() - 0.3 * 320.0, offset(1e-6));
        assertThat(trend.get(2)[1]).isCloseTo(plot.bottom() - 0.8 * 320.0, offset(1e-6));
        assertThat(info.bars.get(0).rect.x()).isLessThan(info.bars.get(1).rect.x());
        assertThat(info.bars.get(1).rect.x()).isLessThan(info.bars.get(2).rect.x());
        assertThat(overlaps(info.bars.get(0).rect, info.bars.get(1).rect)).isFalse();

        assertThat(info.texts).extracting(t -> t.text)
                .contains("0", "25", "50", "75", "100", "Q1", "Q2", "Q3", "Quarter", "Revenue");
        assertThat(info.legendSwatches).hasSize(2);
        assertThat(info.legendTexts).extracting(t -> t.text).containsExactly("Sales", "Trend");
        assertThat(overlaps(info.legendSwatches.get(0), info.legendSwatches.get(1))).isFalse();
        assertThat(overlaps(info.legendTexts.get(0).rect, info.legendTexts.get(1).rect)).isFalse();
        for (TextVis t : info.texts) {
            assertThat(t.rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(t.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(t.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(t.rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
        for (BarVis bar : info.bars) {
            assertThat(overlaps(bar.rect, plot)).isTrue();
            assertThat(bar.rect.x()).isGreaterThanOrEqualTo(plot.x() - 1e-6);
            assertThat(bar.rect.right()).isLessThanOrEqualTo(plot.right() + 1e-6);
            assertThat(bar.rect.y()).isGreaterThanOrEqualTo(plot.y() - 1e-6);
            assertThat(bar.rect.bottom()).isLessThanOrEqualTo(plot.bottom() + 1e-6);
        }
    }

    @Test
    void horizontalChartSwapsAxesAndHandlesNegativeValuesAndMultipleBars() {
        DiagramLayout layout = layout("""
                xychart horizontal
                  x-axis [A, B, C]
                  y-axis "Value" -50 --> 100
                  bar "B1" [-20, 50, 100]
                  bar "B2" [30, -40, 20]
                  line "L" [10, 60, -10]
                """);
        Infos info = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(info.plot.width()).isCloseTo(560.0, offset(1e-6));
        assertThat(info.plot.height()).isCloseTo(320.0, offset(1e-6));
        assertThat(info.bars).hasSize(6);
        assertThat(info.lines).hasSize(1);
        assertThat(info.lines.get(0).strokeHex).isEqualTo(palette.pieColor(2).hex());
        assertThat(info.legendTexts).extracting(t -> t.text).containsExactly("B1", "B2", "L");
        assertThat(info.bars).extracting(b -> b.fillHex)
                .containsExactly(palette.pieColor(0).hex(), palette.pieColor(0).hex(),
                        palette.pieColor(0).hex(), palette.pieColor(1).hex(),
                        palette.pieColor(1).hex(), palette.pieColor(1).hex());
        // First category A, bar B1 value -20 starts at 0 and extends left.
        Rect b1a = info.bars.get(0).rect;
        Rect b2a = info.bars.get(1).rect;
        assertThat(b1a.y()).isLessThan(b2a.y());
        assertThat(overlaps(b1a, b2a)).isFalse();
        assertThat(b1a.x()).isLessThan(info.plot.x() + 0.5 * info.plot.width());
        assertThat(b1a.width()).isGreaterThan(0);
        assertThat(info.bars.get(2).rect.x() + info.bars.get(2).rect.width())
                .isCloseTo(info.plot.x() + info.plot.width(), offset(1e-6));
        assertThat(info.bars.get(2).rect.x()).isGreaterThan(info.plot.x());
        assertThat(info.bars.get(2).rect.x()).isLessThan(info.plot.x() + 0.5 * info.plot.width());
        List<double[]> linePoints = info.lines.get(0).points;
        assertThat(linePoints).hasSize(3);
        for (double[] pt : linePoints) {
            assertThat(pt[0]).isBetween(info.plot.x() - 1e-6, info.plot.right() + 1e-6);
            assertThat(pt[1]).isBetween(info.plot.y() - 1e-6, info.plot.bottom() + 1e-6);
        }
        assertThat(info.texts).extracting(t -> t.text)
                .contains("A", "B", "C", "Value", "-50", "-12.5", "25", "62.5", "100");
        for (TextVis t : info.texts) {
            assertThat(t.rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(t.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(t.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(t.rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
    }

    @Test
    void numericXAxisMapsLinePointsAndAutoAxisUsesDataRange() {
        DiagramLayout layout = layout("""
                xychart
                  x-axis "Time" 0 --> 10
                  line "Series" [1, 3, 2]
                """);
        Infos info = inspect(layout);
        assertThat(info.lines).hasSize(1);
        List<double[]> pts = info.lines.get(0).points;
        assertThat(pts).hasSize(3);
        assertThat(pts.get(0)[0]).isLessThan(pts.get(1)[0]);
        assertThat(pts.get(1)[0]).isLessThan(pts.get(2)[0]);
        assertThat(pts.get(0)[1]).isGreaterThan(pts.get(1)[1]);
        assertThat(pts.get(1)[1]).isLessThan(pts.get(2)[1]);
        assertThat(info.texts).extracting(t -> t.text)
                .contains("0", "2.5", "5", "7.5", "10", "Time");
        assertThat(info.legendTexts).extracting(t -> t.text).containsExactly("Series");
        // Data 1..3 with auto zero baseline maps 0 at bottom and 3 at top tick.
        assertThat(pts.get(0)[1]).isCloseTo(info.plot.bottom() - (1.0 / 3.0) * 320.0, offset(1e-6));
        assertThat(pts.get(1)[1]).isCloseTo(info.plot.y(), offset(1e-6));
    }

    @Test
    void multipleBarsAreGroupedAndClippedToPlotAndLabelsDoNotOverlap() {
        DiagramLayout layout = layout("""
                xychart
                  x-axis [a, b, c]
                  y-axis 0 --> 10
                  bar [5, 15, -2]
                  bar [3, 4, 5]
                  line [2, 8, 12]
                """);
        Infos info = inspect(layout);
        assertThat(info.bars).hasSize(6);
        List<Rect> bars = info.bars.stream().map(b -> b.rect).toList();
        assertNoOverlap(bars, "bar");
        for (Rect bar : bars) {
            assertThat(bar.y()).isGreaterThanOrEqualTo(info.plot.y() - 1e-6);
            assertThat(bar.bottom()).isLessThanOrEqualTo(info.plot.bottom() + 1e-6);
        }
        for (double[] pt : info.lines.get(0).points) {
            assertThat(pt[1]).isGreaterThanOrEqualTo(info.plot.y() - 1e-6);
            assertThat(pt[1]).isLessThanOrEqualTo(info.plot.bottom() + 1e-6);
        }
        List<Rect> categoryLabels = info.texts.stream()
                .filter(t -> t.text.equals("a") || t.text.equals("b") || t.text.equals("c"))
                .map(t -> t.rect).toList();
        assertThat(categoryLabels).hasSize(3);
        assertNoOverlap(categoryLabels, "category");
    }

    @Test
    void denseCategoriesDecimateLabelsAndHtmlWarningsAreReported() {
        StringBuilder source = new StringBuilder("xychart\nx-axis [");
        for (int i = 0; i < 100; i++) {
            if (i > 0) {
                source.append(',');
            }
            source.append("c").append(i);
        }
        source.append("]\nline [");
        for (int i = 0; i < 100; i++) {
            if (i > 0) {
                source.append(',');
            }
            source.append(i);
        }
        source.append("]\n");
        List<RenderWarning> warnings = new ArrayList<>();
        PreprocessedSource pre = SourcePreprocessor.process(source.toString());
        RenderContext ctx = ctx(warnings);
        XychartModel model = XychartParser.parse(pre, ctx);
        DiagramLayout layout = XychartLayout.layout(model, ctx);
        Infos info = inspect(layout);
        long categoryLabels = info.texts.stream().filter(t -> t.text.startsWith("c")).count();
        assertThat(categoryLabels).isLessThan(100).isGreaterThan(0);
        List<Rect> labelRects = info.texts.stream().filter(t -> t.text.startsWith("c"))
                .map(t -> t.rect).toList();
        assertNoOverlap(labelRects, "category");

        PreprocessedSource html = SourcePreprocessor.process("""
                xychart
                  x-axis ["<b>A</b>", B]
                  bar "<i>Sales</i>" [1, 2]
                """);
        RenderContext htmlCtx = ctx(warnings);
        XychartModel htmlModel = XychartParser.parse(html, htmlCtx);
        XychartLayout.layout(htmlModel, htmlCtx);
        assertThat(warnings).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
    }
}
