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
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.EllipseNode;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.LineCap;
import io.github.naofum.mermaid4j.internal.scene.LineJoin;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.SceneOps;
import io.github.naofum.mermaid4j.internal.scene.Stroke;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.text.FontSpec;
import io.github.naofum.mermaid4j.internal.text.LabelNormalizer;
import io.github.naofum.mermaid4j.internal.text.TextBlock;
import io.github.naofum.mermaid4j.internal.text.TextMeasurer;

import java.util.ArrayList;
import java.util.List;

/**
 * QuadrantChart のレイアウトとシーン構築。
 */
public final class QuadrantLayout {

    private static final double BASE_PLOT_SIZE = 480.0;
    private static final double X_AXIS_WRAP = 220.0;
    private static final double Y_AXIS_WRAP = 160.0;
    private static final double QUADRANT_WRAP = 180.0;
    private static final double POINT_WRAP = 120.0;
    private static final double AXIS_GAP = 8.0;
    private static final double QUADRANT_LABEL_TOP = 8.0;
    private static final double POINT_TEXT_GAP = 5.0;
    private static final double DEFAULT_POINT_RADIUS = 5.0;
    private static final double DEFAULT_STROKE_WIDTH = 1.2;

    private QuadrantLayout() {
    }

    /**
     * QuadrantChart をレイアウトする。
     */
    public static DiagramLayout layout(QuadrantModel model, RenderContext ctx) {
        return new Impl(model, ctx).run();
    }

    private static final class PointLayout {
        QuadrantPoint point;
        TextBlock labelBlock;
    }

    private static final class Impl {
        private final QuadrantModel model;
        private final RenderContext ctx;
        private final RenderConfig config;
        private final ThemePalette palette;
        private final TextMeasurer measurer;
        private final List<RenderWarning> warnings;
        private final String fontFamily;
        private final FontSpec axisFont;
        private final FontSpec quadrantFont;
        private final FontSpec pointLabelFont;
        private TextBlock xLeftBlock;
        private TextBlock xRightBlock;
        private TextBlock yBottomBlock;
        private TextBlock yTopBlock;
        private TextBlock quadrant1Block;
        private TextBlock quadrant2Block;
        private TextBlock quadrant3Block;
        private TextBlock quadrant4Block;
        private final List<PointLayout> points = new ArrayList<>();

        Impl(QuadrantModel model, RenderContext ctx) {
            this.model = model;
            this.ctx = ctx;
            this.config = ctx.config();
            this.palette = ctx.palette();
            this.measurer = ctx.measurer();
            this.warnings = ctx.warnings();
            this.fontFamily = config.fontFamily();
            this.axisFont = ctx.baseFont();
            this.quadrantFont = new FontSpec(config.fontSize(), true, false);
            this.pointLabelFont = new FontSpec(Math.max(10.0, config.fontSize() - 4.0), false, false);
        }

        DiagramLayout run() {
            xLeftBlock = measure(model.xLeft(), axisFont, X_AXIS_WRAP);
            xRightBlock = measure(model.xRight(), axisFont, X_AXIS_WRAP);
            yBottomBlock = measure(model.yBottom(), axisFont, Y_AXIS_WRAP);
            yTopBlock = measure(model.yTop(), axisFont, Y_AXIS_WRAP);
            quadrant1Block = measure(model.quadrant1(), quadrantFont, QUADRANT_WRAP);
            quadrant2Block = measure(model.quadrant2(), quadrantFont, QUADRANT_WRAP);
            quadrant3Block = measure(model.quadrant3(), quadrantFont, QUADRANT_WRAP);
            quadrant4Block = measure(model.quadrant4(), quadrantFont, QUADRANT_WRAP);
            for (QuadrantPoint point : model.points()) {
                ctx.checkDeadline();
                PointLayout pl = new PointLayout();
                pl.point = point;
                pl.labelBlock = measure(new QuadrantText(point.label(), point.line(), point.column()),
                        pointLabelFont, POINT_WRAP);
                points.add(pl);
            }
            return build();
        }

        private TextBlock measure(QuadrantText text, FontSpec font, double wrapWidth) {
            if (text == null) {
                return null;
            }
            List<String> lines = LabelNormalizer.normalize(text.text(), text.line(), text.column(), warnings,
                    measurer, font, wrapWidth, true);
            return TextBlock.measure(measurer, font, lines);
        }

        private DiagramLayout build() {
            double xLeftW = width(xLeftBlock);
            double xRightW = width(xRightBlock);
            double yBottomW = width(yBottomBlock);
            double yTopW = width(yTopBlock);
            double yBottomH = height(yBottomBlock);
            double yTopH = height(yTopBlock);
            double quadrantMaxW = Math.max(Math.max(width(quadrant1Block), width(quadrant2Block)),
                    Math.max(width(quadrant3Block), width(quadrant4Block)));
            double quadrantMaxH = Math.max(Math.max(height(quadrant1Block), height(quadrant2Block)),
                    Math.max(height(quadrant3Block), height(quadrant4Block)));
            double pointMaxW = 0.0;
            double pointMaxH = 0.0;
            for (PointLayout pl : points) {
                pointMaxW = Math.max(pointMaxW, pl.labelBlock.width());
                pointMaxH = Math.max(pointMaxH, pl.labelBlock.height());
            }
            double plotW = BASE_PLOT_SIZE;
            plotW = Math.max(plotW, xLeftW + (xRightBlock != null ? 16.0 + xRightW : 0.0));
            plotW = Math.max(plotW, 2.0 * (quadrantMaxW + 16.0));
            plotW = Math.max(plotW, pointMaxW + 16.0);
            double plotH = BASE_PLOT_SIZE;
            if (yBottomBlock != null || yTopBlock != null) {
                double yH = yBottomH + (yTopBlock != null ? 12.0 + yTopH : 0.0);
                plotH = Math.max(plotH, yH);
            }
            plotH = Math.max(plotH, 2.0 * (quadrantMaxH + 16.0));
            plotH = Math.max(plotH, pointMaxH + 16.0);
            double leftMargin = (yBottomBlock != null || yTopBlock != null)
                    ? Math.max(yBottomW, yTopW) + AXIS_GAP
                    : 0.0;
            double plotX = leftMargin;
            double plotTop = 0.0;
            double plotRight = plotX + plotW;
            double plotBottom = plotTop + plotH;
            double midX = plotX + plotW / 2.0;
            double midY = plotTop + plotH / 2.0;
            List<SceneNode> scene = new ArrayList<>();
            Rgba background = palette.background();
            scene.add(RectNode.plain(midX, plotTop, plotW / 2.0, plotH / 2.0,
                    Fill.of(mix(palette.pieColor(0), background, 0.14)), null));
            scene.add(RectNode.plain(plotX, plotTop, plotW / 2.0, plotH / 2.0,
                    Fill.of(mix(palette.pieColor(1), background, 0.14)), null));
            scene.add(RectNode.plain(plotX, midY, plotW / 2.0, plotH / 2.0,
                    Fill.of(mix(palette.pieColor(2), background, 0.14)), null));
            scene.add(RectNode.plain(midX, midY, plotW / 2.0, plotH / 2.0,
                    Fill.of(mix(palette.pieColor(3), background, 0.14)), null));
            scene.add(RectNode.plain(plotX, plotTop, plotW, plotH, null,
                    new Stroke(palette.line(), 1.0, 2.0, List.of(), LineCap.ROUND, LineJoin.ROUND)));
            Path cross = Path.builder()
                    .moveTo(midX, plotTop).lineTo(midX, plotBottom)
                    .moveTo(plotX, midY).lineTo(plotRight, midY)
                    .build();
            scene.add(new PathNode(cross, null,
                    new Stroke(palette.line(), 1.0, 1.0, List.of(), LineCap.ROUND, LineJoin.ROUND)));
            Fill textFill = Fill.of(palette.text());
            if (xLeftBlock != null) {
                scene.add(TextNode.fromBlock(plotX, plotBottom + AXIS_GAP, Anchor.START, xLeftBlock,
                        axisFont, fontFamily, textFill));
            }
            if (xRightBlock != null) {
                scene.add(TextNode.fromBlock(plotRight - xRightBlock.width(), plotBottom + AXIS_GAP, Anchor.START,
                        xRightBlock, axisFont, fontFamily, textFill));
            }
            if (yBottomBlock != null) {
                scene.add(TextNode.fromBlock(plotX - AXIS_GAP - yBottomBlock.width(),
                        plotBottom - yBottomBlock.height(), Anchor.START, yBottomBlock, axisFont, fontFamily,
                        textFill));
            }
            if (yTopBlock != null) {
                scene.add(TextNode.fromBlock(plotX - AXIS_GAP - yTopBlock.width(), plotTop, Anchor.START,
                        yTopBlock, axisFont, fontFamily, textFill));
            }
            if (quadrant1Block != null) {
                scene.add(TextNode.fromBlock(midX + plotW / 4.0, plotTop + QUADRANT_LABEL_TOP, Anchor.MIDDLE,
                        quadrant1Block, quadrantFont, fontFamily, textFill));
            }
            if (quadrant2Block != null) {
                scene.add(TextNode.fromBlock(plotX + plotW / 4.0, plotTop + QUADRANT_LABEL_TOP, Anchor.MIDDLE,
                        quadrant2Block, quadrantFont, fontFamily, textFill));
            }
            if (quadrant3Block != null) {
                scene.add(TextNode.fromBlock(plotX + plotW / 4.0, midY + QUADRANT_LABEL_TOP, Anchor.MIDDLE,
                        quadrant3Block, quadrantFont, fontFamily, textFill));
            }
            if (quadrant4Block != null) {
                scene.add(TextNode.fromBlock(midX + plotW / 4.0, midY + QUADRANT_LABEL_TOP, Anchor.MIDDLE,
                        quadrant4Block, quadrantFont, fontFamily, textFill));
            }
            Rgba defaultFill = palette.pieColor(4);
            Rgba defaultStroke = darken(defaultFill);
            for (PointLayout pl : points) {
                ctx.checkDeadline();
                QuadrantPoint point = pl.point;
                QuadrantPointStyle style = QuadrantPointStyle.EMPTY;
                if (point.className() != null) {
                    QuadrantPointStyle classStyle = model.classDefs().get(point.className());
                    if (classStyle != null) {
                        style = style.overriddenBy(classStyle);
                    }
                }
                style = style.overriddenBy(point.directStyle());
                double radius = style.radius() != null ? style.radius() : DEFAULT_POINT_RADIUS;
                Rgba fill = style.fill() != null ? style.fill() : defaultFill;
                double strokeWidth = style.strokeWidth() != null ? style.strokeWidth() : DEFAULT_STROKE_WIDTH;
                Rgba strokeColor = style.strokeColor() != null ? style.strokeColor() : defaultStroke;
                Stroke stroke = strokeWidth <= 0.0 ? null
                        : new Stroke(strokeColor, 1.0, strokeWidth, List.of(), LineCap.ROUND, LineJoin.ROUND);
                double cx = plotX + point.x() * plotW;
                double cy = plotTop + (1.0 - point.y()) * plotH;
                EllipseNode marker = new EllipseNode(cx, cy, radius, radius, Fill.of(fill), stroke);
                double w = pl.labelBlock.width();
                double h = pl.labelBlock.height();
                double labelX = Math.max(plotX, Math.min(cx - w / 2.0, plotRight - w));
                double labelTop = cy + radius + POINT_TEXT_GAP;
                if (labelTop + h > plotBottom) {
                    labelTop = cy - radius - POINT_TEXT_GAP - h;
                }
                labelTop = Math.max(plotTop, Math.min(labelTop, plotBottom - h));
                TextNode label = TextNode.fromBlock(labelX, labelTop, Anchor.START, pl.labelBlock,
                        pointLabelFont, fontFamily, textFill);
                scene.add(Group.identified(List.of(marker, label)));
            }
            return SceneOps.normalize(scene);
        }

        private static double width(TextBlock block) {
            return block == null ? 0.0 : block.width();
        }

        private static double height(TextBlock block) {
            return block == null ? 0.0 : block.height();
        }

        private static Rgba darken(Rgba c) {
            return new Rgba((int) Math.round(c.r() * 0.72), (int) Math.round(c.g() * 0.72),
                    (int) Math.round(c.b() * 0.72), c.alpha());
        }

        private static Rgba mix(Rgba color, Rgba background, double colorRatio) {
            double bgRatio = 1.0 - colorRatio;
            return new Rgba(
                    (int) Math.round(color.r() * colorRatio + background.r() * bgRatio),
                    (int) Math.round(color.g() * colorRatio + background.g() * bgRatio),
                    (int) Math.round(color.b() * colorRatio + background.b() * bgRatio),
                    1.0);
        }
    }
}
