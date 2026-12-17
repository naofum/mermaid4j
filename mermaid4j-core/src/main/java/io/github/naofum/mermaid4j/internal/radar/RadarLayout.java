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
 * Radar 図のレイアウトとシーン構築。
 */
public final class RadarLayout {

    private static final double RADIUS = 150.0;
    private static final double AXIS_LABEL_RADIUS = RADIUS + 12.0;
    private static final double AXIS_LABEL_WRAP = 120.0;
    private static final double GRID_OPACITY = 0.3;
    private static final double GRID_WIDTH = 1.0;
    private static final double AXIS_WIDTH = 1.5;
    private static final double CURVE_OPACITY = 0.18;
    private static final double CURVE_WIDTH = 2.0;
    private static final double LEGEND_WRAP = 420.0;
    private static final double LEGEND_SWATCH = 10.0;
    private static final double LEGEND_SWATCH_RADIUS = 2.0;
    private static final double LEGEND_SWATCH_GAP = 6.0;
    private static final double LEGEND_ITEM_GAP = 16.0;
    private static final double LEGEND_ROW_GAP = 4.0;
    private static final double LEGEND_TOP_GAP = 16.0;
    private static final double LEGEND_NAME_WRAP = 160.0;
    private static final double TOP_LABEL_ROOM = 60.0;
    private static final double CENTER_X = RADIUS + 160.0;

    private RadarLayout() {
    }

    private static final class LegendItemLayout {
        TextBlock block;
        Rgba color;
        double itemWidth;
        double itemHeight;
        double rowHeight;
        double rowWidth;
        double x;
        double y;
    }

    private static final class LegendRow {
        final List<LegendItemLayout> items = new ArrayList<>();
        double width;
        double height;
    }

    /**
     * Radar 図をレイアウトする。
     */
    public static DiagramLayout layout(RadarModel model, RenderContext ctx) {
        return new Impl(model, ctx).run();
    }

    private static final class Impl {
        private final RadarModel model;
        private final RenderContext ctx;
        private final ThemePalette palette;
        private final TextMeasurer measurer;
        private final List<RenderWarning> warnings;
        private final String fontFamily;
        private final FontSpec smallFont;
        private final Fill textFill;
        private final List<LegendItemLayout> legendItems = new ArrayList<>();
        private double legendHeight;

        Impl(RadarModel model, RenderContext ctx) {
            this.model = model;
            this.ctx = ctx;
            RenderConfig config = ctx.config();
            this.palette = ctx.palette();
            this.measurer = ctx.measurer();
            this.warnings = ctx.warnings();
            this.fontFamily = config.fontFamily();
            this.smallFont = new FontSpec(Math.max(10.0, config.fontSize() - 2.0), false, false);
            this.textFill = Fill.of(palette.text());
        }

        DiagramLayout run() {
            prepareLegend();
            double centerY = (legendItems.isEmpty() ? 0.0 : legendHeight + LEGEND_TOP_GAP)
                    + TOP_LABEL_ROOM + RADIUS;
            List<SceneNode> scene = new ArrayList<>();
            addGraticule(scene, centerY);
            addAxes(scene, centerY);
            addCurves(scene, centerY);
            addAxisLabels(scene, centerY);
            addLegend(scene);
            return SceneOps.normalize(scene);
        }

        private void prepareLegend() {
            if (!model.showLegend()) {
                return;
            }
            List<LegendRow> rows = new ArrayList<>();
            LegendRow current = null;
            double rowX = 0.0;
            for (int ci = 0; ci < model.curves().size(); ci++) {
                ctx.checkDeadline();
                RadarCurve curve = model.curves().get(ci);
                RadarText name = curve.label() != null ? curve.label()
                        : new RadarText(curve.id(), curve.line(), curve.column());
                TextBlock block = measure(name, LEGEND_NAME_WRAP);
                LegendItemLayout item = new LegendItemLayout();
                item.block = block;
                item.color = palette.pieColor(ci);
                item.itemWidth = LEGEND_SWATCH + LEGEND_SWATCH_GAP + block.width();
                item.itemHeight = Math.max(LEGEND_SWATCH, block.height());
                if (current != null && rowX + LEGEND_ITEM_GAP + item.itemWidth > LEGEND_WRAP) {
                    rows.add(current);
                    current = null;
                    rowX = 0.0;
                }
                if (current == null) {
                    current = new LegendRow();
                    rowX = 0.0;
                } else {
                    rowX += LEGEND_ITEM_GAP;
                }
                item.x = rowX;
                current.items.add(item);
                rowX += item.itemWidth;
                current.width = rowX;
                current.height = Math.max(current.height, item.itemHeight);
                legendItems.add(item);
            }
            if (current != null) {
                rows.add(current);
            }
            double y = 0.0;
            for (int ri = 0; ri < rows.size(); ri++) {
                LegendRow row = rows.get(ri);
                for (LegendItemLayout item : row.items) {
                    item.rowHeight = row.height;
                    item.rowWidth = row.width;
                    item.y = y + (row.height - item.itemHeight) / 2.0;
                }
                y += row.height;
                if (ri + 1 < rows.size()) {
                    y += LEGEND_ROW_GAP;
                }
            }
            legendHeight = y;
        }

        private void addGraticule(List<SceneNode> scene, double centerY) {
            Stroke stroke = new Stroke(palette.line(), GRID_OPACITY, GRID_WIDTH, List.of(),
                    LineCap.ROUND, LineJoin.ROUND);
            int ticks = model.ticks();
            int axisCount = model.axes().size();
            for (int j = 1; j <= ticks; j++) {
                ctx.checkDeadline();
                double radius = RADIUS * j / ticks;
                if (model.graticule() == RadarGraticule.CIRCLE) {
                    scene.add(new EllipseNode(CENTER_X, centerY, radius, radius, null, stroke));
                } else {
                    Path.Builder builder = Path.builder();
                    for (int i = 0; i < axisCount; i++) {
                        double angle = angle(i, axisCount);
                        double x = CENTER_X + Math.cos(angle) * radius;
                        double y = centerY + Math.sin(angle) * radius;
                        if (i == 0) {
                            builder.moveTo(x, y);
                        } else {
                            builder.lineTo(x, y);
                        }
                    }
                    builder.close();
                    scene.add(new PathNode(builder.build(), null, stroke));
                }
            }
        }

        private void addAxes(List<SceneNode> scene, double centerY) {
            Path.Builder builder = Path.builder();
            int count = model.axes().size();
            for (int i = 0; i < count; i++) {
                double angle = angle(i, count);
                builder.moveTo(CENTER_X, centerY);
                builder.lineTo(CENTER_X + Math.cos(angle) * RADIUS, centerY + Math.sin(angle) * RADIUS);
            }
            scene.add(new PathNode(builder.build(), null, Stroke.of(palette.line(), AXIS_WIDTH)));
        }

        private void addCurves(List<SceneNode> scene, double centerY) {
            int count = model.axes().size();
            double span = model.max() - model.min();
            for (int ci = 0; ci < model.curves().size(); ci++) {
                ctx.checkDeadline();
                RadarCurve curve = model.curves().get(ci);
                Rgba color = palette.pieColor(ci);
                Path.Builder builder = Path.builder();
                for (int i = 0; i < count; i++) {
                    double value = Math.max(model.min(), Math.min(model.max(), curve.values().get(i)));
                    double radius = RADIUS * (value - model.min()) / span;
                    double angle = angle(i, count);
                    double x = CENTER_X + Math.cos(angle) * radius;
                    double y = centerY + Math.sin(angle) * radius;
                    if (i == 0) {
                        builder.moveTo(x, y);
                    } else {
                        builder.lineTo(x, y);
                    }
                }
                builder.close();
                PathNode node = new PathNode(builder.build(), Fill.of(color, CURVE_OPACITY),
                        Stroke.of(color, CURVE_WIDTH));
                scene.add(Group.identified(List.of(node)));
            }
        }

        private void addAxisLabels(List<SceneNode> scene, double centerY) {
            int count = model.axes().size();
            for (int i = 0; i < count; i++) {
                ctx.checkDeadline();
                RadarAxis axis = model.axes().get(i);
                RadarText name = axis.label() != null ? axis.label()
                        : new RadarText(axis.id(), axis.line(), axis.column());
                TextBlock block = measure(name, AXIS_LABEL_WRAP);
                double angle = angle(i, count);
                double cos = Math.cos(angle);
                double sin = Math.sin(angle);
                double px = CENTER_X + cos * AXIS_LABEL_RADIUS;
                double py = centerY + sin * AXIS_LABEL_RADIUS;
                Anchor anchor;
                if (cos > 0.15) {
                    anchor = Anchor.START;
                } else if (cos < -0.15) {
                    anchor = Anchor.END;
                } else {
                    anchor = Anchor.MIDDLE;
                }
                scene.add(TextNode.fromBlock(px, py - block.height() / 2.0, anchor, block, smallFont,
                        fontFamily, textFill));
            }
        }

        private void addLegend(List<SceneNode> scene) {
            for (LegendItemLayout item : legendItems) {
                ctx.checkDeadline();
                double rowLeft = CENTER_X - item.rowWidth / 2.0;
                double x = rowLeft + item.x;
                double swatchY = item.y + (item.rowHeight - LEGEND_SWATCH) / 2.0;
                double textY = item.y + (item.rowHeight - item.block.height()) / 2.0;
                List<SceneNode> children = new ArrayList<>();
                children.add(RectNode.rounded(x, swatchY, LEGEND_SWATCH, LEGEND_SWATCH,
                        LEGEND_SWATCH_RADIUS, Fill.of(item.color), null));
                children.add(TextNode.fromBlock(x + LEGEND_SWATCH + LEGEND_SWATCH_GAP, textY,
                        Anchor.START, item.block, smallFont, fontFamily, textFill));
                scene.add(Group.identified(children));
            }
        }

        private double angle(int index, int count) {
            return -Math.PI / 2.0 + 2.0 * Math.PI * index / count;
        }

        private TextBlock measure(RadarText text, double wrap) {
            List<String> lines = LabelNormalizer.normalize(text.text(), text.line(), text.column(), warnings,
                    measurer, smallFont, wrap, true);
            return TextBlock.measure(measurer, smallFont, lines);
        }
    }
}
