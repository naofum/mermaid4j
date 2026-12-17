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
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.common.NumFmt;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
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
 * XY Chart のレイアウトとシーン構築。
 */
public final class XychartLayout {

    private static final double PLOT_WIDTH = 560.0;
    private static final double PLOT_HEIGHT = 320.0;
    private static final int VALUE_TICK_COUNT = 5;
    private static final double TICK_LENGTH = 5.0;
    private static final double LABEL_GAP = 4.0;
    private static final double AXIS_GAP = 2.0;
    private static final double AXIS_TITLE_GAP = 6.0;
    private static final double LEGEND_TOP_GAP = 12.0;
    private static final double LEGEND_ROW_GAP = 4.0;
    private static final double LEGEND_ITEM_GAP = 16.0;
    private static final double LEGEND_SWATCH = 10.0;
    private static final double LEGEND_SWATCH_GAP = 6.0;
    private static final double LEGEND_WRAP = 560.0;
    private static final double AXIS_TITLE_WRAP = 240.0;
    private static final double LEGEND_NAME_WRAP = 160.0;
    private static final double CATEGORY_WRAP_HORIZONTAL = 120.0;
    private static final double CATEGORY_NUMERIC_WRAP = 100.0;
    private static final double VERTICAL_MIN_LABEL_SPACING = 24.0;
    private static final double BAR_FILL_RATIO = 0.7;
    private static final double MAX_BAR_GROUP = 56.0;
    private static final double LINE_WIDTH = 2.0;
    private static final double AXIS_WIDTH = 1.5;
    private static final double GRID_WIDTH = 1.0;
    private static final double GRID_OPACITY = 0.15;
    private static final double SWATCH_RADIUS = 2.0;

    private XychartLayout() {
    }

    private static final class LegendItemLayout {
        TextBlock block;
        Rgba color;
        double itemWidth;
        double itemHeight;
        double rowHeight;
        double x;
        double y;
    }

    private static final class LegendRow {
        final List<LegendItemLayout> items = new ArrayList<>();
        double width;
        double height;
    }

    /**
     * XY Chart をレイアウトする。
     */
    public static DiagramLayout layout(XychartModel model, RenderContext ctx) {
        return new Impl(model, ctx).run();
    }

    private static final class Impl {
        private final XychartModel model;
        private final RenderContext ctx;
        private final ThemePalette palette;
        private final TextMeasurer measurer;
        private final List<RenderWarning> warnings;
        private final String fontFamily;
        private final FontSpec axisTitleFont;
        private final FontSpec smallFont;
        private final Fill textFill;
        private final List<LegendItemLayout> legendItems = new ArrayList<>();
        private double legendHeight;
        private double legendWidth;
        private double plotLeft;
        private double plotTop;
        private double plotBottom;

        Impl(XychartModel model, RenderContext ctx) {
            this.model = model;
            this.ctx = ctx;
            RenderConfig config = ctx.config();
            this.palette = ctx.palette();
            this.measurer = ctx.measurer();
            this.warnings = ctx.warnings();
            this.fontFamily = config.fontFamily();
            this.axisTitleFont = ctx.baseFont();
            this.smallFont = new FontSpec(Math.max(10.0, config.fontSize() - 2.0), false, false);
            this.textFill = Fill.of(palette.text());
        }

        DiagramLayout run() {
            prepareLegend();
            List<SceneNode> scene = new ArrayList<>();
            if (model.horizontal()) {
                layoutHorizontal(scene);
            } else {
                layoutVertical(scene);
            }
            return SceneOps.normalize(scene);
        }

        private void prepareLegend() {
            List<LegendRow> rows = new ArrayList<>();
            LegendRow current = null;
            double rowX = 0.0;
            for (int pi = 0; pi < model.plots().size(); pi++) {
                XychartPlot plot = model.plots().get(pi);
                if (plot.name() == null) {
                    continue;
                }
                ctx.checkDeadline();
                TextBlock block = measure(plot.name(), smallFont, LEGEND_NAME_WRAP);
                LegendItemLayout item = new LegendItemLayout();
                item.block = block;
                item.color = palette.pieColor(pi);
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
                    item.y = y + (row.height - item.itemHeight) / 2.0;
                }
                legendWidth = Math.max(legendWidth, row.width);
                y += row.height;
                if (ri + 1 < rows.size()) {
                    y += LEGEND_ROW_GAP;
                }
            }
            legendHeight = y;
        }

        private void layoutVertical(List<SceneNode> scene) {
            List<TextBlock> valueTicks = valueTickBlocks();
            double maxTickWidth = 0.0;
            double maxTickHeight = 0.0;
            for (TextBlock block : valueTicks) {
                maxTickWidth = Math.max(maxTickWidth, block.width());
                maxTickHeight = Math.max(maxTickHeight, block.height());
            }
            TextBlock yTitleBlock = model.yTitle() == null ? null : measure(model.yTitle(), axisTitleFont,
                    AXIS_TITLE_WRAP);
            TextBlock xTitleBlock = model.xTitle() == null ? null : measure(model.xTitle(), axisTitleFont,
                    AXIS_TITLE_WRAP);
            int count = model.plots().get(0).values().size();
            List<TextBlock> xLabels = new ArrayList<>();
            List<Integer> drawnIndices = new ArrayList<>();
            double maxXLabelWidth = 0.0;
            double maxXLabelHeight = 0.0;
            double slotWidth = 0.0;
            double numericHalf = 0.0;
            if (model.xNumeric()) {
                for (int i = 0; i < VALUE_TICK_COUNT; i++) {
                    double value = model.xMin() + (model.xMax() - model.xMin()) * i / (VALUE_TICK_COUNT - 1.0);
                    TextBlock block = labelBlock(NumFmt.coord(value), 0, 0, smallFont, CATEGORY_NUMERIC_WRAP);
                    xLabels.add(block);
                    drawnIndices.add(i);
                    maxXLabelWidth = Math.max(maxXLabelWidth, block.width());
                    maxXLabelHeight = Math.max(maxXLabelHeight, block.height());
                }
            } else {
                slotWidth = PLOT_WIDTH / model.categories().size();
                int step = 1;
                while (slotWidth * step < VERTICAL_MIN_LABEL_SPACING) {
                    step++;
                }
                double wrap = Math.max(20.0, slotWidth * step - 4.0);
                for (int i = 0; i < model.categories().size(); i++) {
                    ctx.checkDeadline();
                    TextBlock block = measure(model.categories().get(i), smallFont, wrap);
                    xLabels.add(block);
                    if (i % step == 0) {
                        drawnIndices.add(i);
                        maxXLabelWidth = Math.max(maxXLabelWidth, block.width());
                        maxXLabelHeight = Math.max(maxXLabelHeight, block.height());
                    }
                }
            }
            double leftMargin = Math.max(maxTickWidth + TICK_LENGTH + LABEL_GAP + AXIS_GAP,
                    maxXLabelWidth / 2.0 + AXIS_GAP);
            plotLeft = leftMargin;
            double top = 0.0;
            double legendTop = 0.0;
            if (!legendItems.isEmpty()) {
                legendTop = 0.0;
                top += legendHeight + LEGEND_TOP_GAP;
            }
            double yTitleTop = 0.0;
            if (yTitleBlock != null) {
                yTitleTop = top;
                top += yTitleBlock.height() + AXIS_TITLE_GAP;
            }
            plotTop = Math.max(top, maxTickHeight / 2.0 + AXIS_GAP);
            plotBottom = plotTop + PLOT_HEIGHT;
            double xLabelTop = plotBottom + TICK_LENGTH + LABEL_GAP;
            double xTitleTop = xLabelTop + maxXLabelHeight + AXIS_TITLE_GAP;

            scene.add(buildGridVertical(valueTicks));
            addBarsVertical(scene, valueTicks, count);
            addLinesVertical(scene, count);
            scene.add(buildAxesVertical(drawnIndices, xLabels, slotWidth));
            addValueTickLabelsVertical(scene, valueTicks);
            addXLabelsVertical(scene, drawnIndices, xLabels, slotWidth, xLabelTop);
            if (xTitleBlock != null) {
                scene.add(TextNode.fromBlock(plotLeft + PLOT_WIDTH / 2.0, xTitleTop, Anchor.MIDDLE,
                        xTitleBlock, axisTitleFont, fontFamily, textFill));
            }
            if (yTitleBlock != null) {
                scene.add(TextNode.fromBlock(plotLeft, yTitleTop, Anchor.START, yTitleBlock,
                        axisTitleFont, fontFamily, textFill));
            }
            addLegend(scene, legendTop);
        }

        private void layoutHorizontal(List<SceneNode> scene) {
            List<TextBlock> valueTicks = valueTickBlocks();
            double maxTickWidth = 0.0;
            double maxTickHeight = 0.0;
            for (TextBlock block : valueTicks) {
                maxTickWidth = Math.max(maxTickWidth, block.width());
                maxTickHeight = Math.max(maxTickHeight, block.height());
            }
            TextBlock yTitleBlock = model.yTitle() == null ? null : measure(model.yTitle(), axisTitleFont,
                    AXIS_TITLE_WRAP);
            TextBlock xTitleBlock = model.xTitle() == null ? null : measure(model.xTitle(), axisTitleFont,
                    AXIS_TITLE_WRAP);
            int count = model.plots().get(0).values().size();
            List<TextBlock> categoryBlocks = new ArrayList<>();
            List<Integer> drawnIndices = new ArrayList<>();
            double maxCategoryWidth = 0.0;
            double maxCategoryHeight = 0.0;
            double slotHeight = 0.0;
            if (model.xNumeric()) {
                for (int i = 0; i < VALUE_TICK_COUNT; i++) {
                    double value = model.xMin() + (model.xMax() - model.xMin()) * i / (VALUE_TICK_COUNT - 1.0);
                    TextBlock block = labelBlock(NumFmt.coord(value), 0, 0, smallFont, CATEGORY_NUMERIC_WRAP);
                    categoryBlocks.add(block);
                    drawnIndices.add(i);
                    maxCategoryWidth = Math.max(maxCategoryWidth, block.width());
                    maxCategoryHeight = Math.max(maxCategoryHeight, block.height());
                }
            } else {
                slotHeight = PLOT_HEIGHT / model.categories().size();
                for (int i = 0; i < model.categories().size(); i++) {
                    ctx.checkDeadline();
                    TextBlock block = measure(model.categories().get(i), smallFont, CATEGORY_WRAP_HORIZONTAL);
                    categoryBlocks.add(block);
                    maxCategoryHeight = Math.max(maxCategoryHeight, block.height());
                }
                double spacing = Math.max(1.0, slotHeight);
                int step = 1;
                while (step * spacing < maxCategoryHeight + 4.0) {
                    step++;
                }
                for (int i = 0; i < model.categories().size(); i++) {
                    if (i % step == 0) {
                        drawnIndices.add(i);
                        maxCategoryWidth = Math.max(maxCategoryWidth, categoryBlocks.get(i).width());
                    }
                }
            }
            plotLeft = maxCategoryWidth + TICK_LENGTH + LABEL_GAP + AXIS_GAP;
            double top = 0.0;
            double legendTop = 0.0;
            if (!legendItems.isEmpty()) {
                legendTop = 0.0;
                top += legendHeight + LEGEND_TOP_GAP;
            }
            double xTitleTop = 0.0;
            if (xTitleBlock != null) {
                xTitleTop = top;
                top += xTitleBlock.height() + AXIS_TITLE_GAP;
            }
            plotTop = Math.max(top, maxCategoryHeight / 2.0 + AXIS_GAP);
            plotBottom = plotTop + PLOT_HEIGHT;
            double valueLabelTop = plotBottom + TICK_LENGTH + LABEL_GAP;
            double yTitleTop = valueLabelTop + maxTickHeight + AXIS_TITLE_GAP;

            scene.add(buildGridHorizontal(valueTicks));
            addBarsHorizontal(scene, count);
            addLinesHorizontal(scene, count);
            scene.add(buildAxesHorizontal(drawnIndices, categoryBlocks, slotHeight));
            addValueTickLabelsHorizontal(scene, valueTicks, valueLabelTop);
            addCategoryLabelsHorizontal(scene, drawnIndices, categoryBlocks, slotHeight);
            if (xTitleBlock != null) {
                scene.add(TextNode.fromBlock(plotLeft, xTitleTop, Anchor.START, xTitleBlock,
                        axisTitleFont, fontFamily, textFill));
            }
            if (yTitleBlock != null) {
                scene.add(TextNode.fromBlock(plotLeft + PLOT_WIDTH / 2.0, yTitleTop, Anchor.MIDDLE,
                        yTitleBlock, axisTitleFont, fontFamily, textFill));
            }
            addLegend(scene, legendTop);
        }

        private List<TextBlock> valueTickBlocks() {
            List<TextBlock> blocks = new ArrayList<>();
            for (int i = 0; i < VALUE_TICK_COUNT; i++) {
                double value = model.yMin() + (model.yMax() - model.yMin()) * i / (VALUE_TICK_COUNT - 1.0);
                blocks.add(labelBlock(NumFmt.coord(value), 0, 0, smallFont, 0.0));
            }
            return blocks;
        }

        private PathNode buildGridVertical(List<TextBlock> ticks) {
            Path.Builder builder = Path.builder();
            for (int i = 0; i < VALUE_TICK_COUNT; i++) {
                double y = valueY(model.yMin() + (model.yMax() - model.yMin()) * i / (VALUE_TICK_COUNT - 1.0));
                builder.moveTo(plotLeft, y).lineTo(plotLeft + PLOT_WIDTH, y);
            }
            return new PathNode(builder.build(), null,
                    new Stroke(palette.line(), GRID_OPACITY, GRID_WIDTH, List.of(), LineCap.ROUND, LineJoin.ROUND));
        }

        private PathNode buildGridHorizontal(List<TextBlock> ticks) {
            Path.Builder builder = Path.builder();
            for (int i = 0; i < VALUE_TICK_COUNT; i++) {
                double x = valueX(model.yMin() + (model.yMax() - model.yMin()) * i / (VALUE_TICK_COUNT - 1.0));
                builder.moveTo(x, plotTop).lineTo(x, plotBottom);
            }
            return new PathNode(builder.build(), null,
                    new Stroke(palette.line(), GRID_OPACITY, GRID_WIDTH, List.of(), LineCap.ROUND, LineJoin.ROUND));
        }

        private PathNode buildAxesVertical(List<Integer> drawnIndices, List<TextBlock> labels, double slotWidth) {
            Path.Builder builder = Path.builder();
            builder.moveTo(plotLeft, plotTop).lineTo(plotLeft, plotBottom);
            builder.moveTo(plotLeft, plotBottom).lineTo(plotLeft + PLOT_WIDTH, plotBottom);
            for (int i = 0; i < VALUE_TICK_COUNT; i++) {
                double y = valueY(model.yMin() + (model.yMax() - model.yMin()) * i / (VALUE_TICK_COUNT - 1.0));
                builder.moveTo(plotLeft - TICK_LENGTH, y).lineTo(plotLeft, y);
            }
            if (model.xNumeric()) {
                for (int i = 0; i < VALUE_TICK_COUNT; i++) {
                    double x = plotLeft + PLOT_WIDTH * i / (VALUE_TICK_COUNT - 1.0);
                    builder.moveTo(x, plotBottom).lineTo(x, plotBottom + TICK_LENGTH);
                }
            } else {
                int count = model.categories().size();
                for (int i = 0; i < count; i++) {
                    double x = plotLeft + (i + 0.5) * slotWidth;
                    builder.moveTo(x, plotBottom).lineTo(x, plotBottom + TICK_LENGTH);
                }
            }
            return new PathNode(builder.build(), null, Stroke.of(palette.line(), AXIS_WIDTH));
        }

        private PathNode buildAxesHorizontal(List<Integer> drawnIndices, List<TextBlock> labels, double slotHeight) {
            Path.Builder builder = Path.builder();
            builder.moveTo(plotLeft, plotTop).lineTo(plotLeft, plotBottom);
            builder.moveTo(plotLeft, plotBottom).lineTo(plotLeft + PLOT_WIDTH, plotBottom);
            for (int i = 0; i < VALUE_TICK_COUNT; i++) {
                double x = valueX(model.yMin() + (model.yMax() - model.yMin()) * i / (VALUE_TICK_COUNT - 1.0));
                builder.moveTo(x, plotBottom).lineTo(x, plotBottom + TICK_LENGTH);
            }
            if (model.xNumeric()) {
                for (int i = 0; i < VALUE_TICK_COUNT; i++) {
                    double y = plotTop + PLOT_HEIGHT * i / (VALUE_TICK_COUNT - 1.0);
                    builder.moveTo(plotLeft - TICK_LENGTH, y).lineTo(plotLeft, y);
                }
            } else {
                int count = model.categories().size();
                for (int i = 0; i < count; i++) {
                    double y = plotTop + (i + 0.5) * slotHeight;
                    builder.moveTo(plotLeft - TICK_LENGTH, y).lineTo(plotLeft, y);
                }
            }
            return new PathNode(builder.build(), null, Stroke.of(palette.line(), AXIS_WIDTH));
        }

        private void addBarsVertical(List<SceneNode> scene, List<TextBlock> ticks, int count) {
            int barCount = barCount();
            if (barCount == 0) {
                return;
            }
            int barIndex = 0;
            double categorySlot = model.xNumeric() ? 0.0 : PLOT_WIDTH / count;
            double groupWidth = model.xNumeric()
                    ? Math.min(MAX_BAR_GROUP, BAR_FILL_RATIO * PLOT_WIDTH / (count + 1.0))
                    : categorySlot * BAR_FILL_RATIO;
            double numericEffective = PLOT_WIDTH - groupWidth;
            for (int pi = 0; pi < model.plots().size(); pi++) {
                XychartPlot plot = model.plots().get(pi);
                if (plot.kind() != XychartPlotKind.BAR) {
                    continue;
                }
                Rgba color = palette.pieColor(pi);
                double barWidth = groupWidth / barCount;
                for (int i = 0; i < count; i++) {
                    ctx.checkDeadline();
                    double x;
                    if (model.xNumeric()) {
                        double center = plotLeft + groupWidth / 2.0
                                + (count == 1 ? 0.5 : (double) i / (count - 1.0)) * numericEffective;
                        x = center - groupWidth / 2.0 + barIndex * barWidth;
                    } else {
                        double slotLeft = plotLeft + i * categorySlot;
                        double groupLeft = slotLeft + (categorySlot - groupWidth) / 2.0;
                        x = groupLeft + barIndex * barWidth;
                    }
                    double value = plot.values().get(i);
                    double baseline = valueY(0.0);
                    double end = valueY(value);
                    double top = Math.min(baseline, end);
                    double height = Math.abs(baseline - end);
                    scene.add(Group.identified(List.of(RectNode.plain(x, top, barWidth, height,
                            Fill.of(color), null))));
                }
                barIndex++;
            }
        }

        private void addLinesVertical(List<SceneNode> scene, int count) {
            int barCount = barCount();
            double categorySlot = model.xNumeric() ? 0.0 : PLOT_WIDTH / count;
            double groupWidth = model.xNumeric()
                    ? (barCount > 0 ? Math.min(MAX_BAR_GROUP, BAR_FILL_RATIO * PLOT_WIDTH / (count + 1.0)) : 0.0)
                    : 0.0;
            double numericEffective = PLOT_WIDTH - groupWidth;
            for (int pi = 0; pi < model.plots().size(); pi++) {
                XychartPlot plot = model.plots().get(pi);
                if (plot.kind() != XychartPlotKind.LINE) {
                    continue;
                }
                Path.Builder builder = Path.builder();
                for (int i = 0; i < count; i++) {
                    ctx.checkDeadline();
                    double x;
                    if (model.xNumeric()) {
                        x = plotLeft + groupWidth / 2.0
                                + (count == 1 ? 0.5 : (double) i / (count - 1.0)) * numericEffective;
                    } else {
                        x = plotLeft + (i + 0.5) * categorySlot;
                    }
                    double y = valueY(plot.values().get(i));
                    if (i == 0) {
                        builder.moveTo(x, y);
                    } else {
                        builder.lineTo(x, y);
                    }
                }
                scene.add(Group.identified(List.of(new PathNode(builder.build(), null,
                        Stroke.of(palette.pieColor(pi), LINE_WIDTH)))));
            }
        }

        private void addBarsHorizontal(List<SceneNode> scene, int count) {
            int barCount = barCount();
            if (barCount == 0) {
                return;
            }
            int barIndex = 0;
            double categorySlot = model.xNumeric() ? 0.0 : PLOT_HEIGHT / count;
            double groupHeight = model.xNumeric()
                    ? Math.min(MAX_BAR_GROUP, BAR_FILL_RATIO * PLOT_HEIGHT / (count + 1.0))
                    : categorySlot * BAR_FILL_RATIO;
            double numericEffective = PLOT_HEIGHT - groupHeight;
            for (int pi = 0; pi < model.plots().size(); pi++) {
                XychartPlot plot = model.plots().get(pi);
                if (plot.kind() != XychartPlotKind.BAR) {
                    continue;
                }
                Rgba color = palette.pieColor(pi);
                double barHeight = groupHeight / barCount;
                for (int i = 0; i < count; i++) {
                    ctx.checkDeadline();
                    double y;
                    if (model.xNumeric()) {
                        double center = plotTop + groupHeight / 2.0
                                + (count == 1 ? 0.5 : (double) i / (count - 1.0)) * numericEffective;
                        y = center - groupHeight / 2.0 + barIndex * barHeight;
                    } else {
                        double slotTop = plotTop + i * categorySlot;
                        double groupTop = slotTop + (categorySlot - groupHeight) / 2.0;
                        y = groupTop + barIndex * barHeight;
                    }
                    double value = plot.values().get(i);
                    double baseline = valueX(0.0);
                    double end = valueX(value);
                    double left = Math.min(baseline, end);
                    double width = Math.abs(baseline - end);
                    scene.add(Group.identified(List.of(RectNode.plain(left, y, width, barHeight,
                            Fill.of(color), null))));
                }
                barIndex++;
            }
        }

        private void addLinesHorizontal(List<SceneNode> scene, int count) {
            int barCount = barCount();
            double categorySlot = model.xNumeric() ? 0.0 : PLOT_HEIGHT / count;
            double groupHeight = model.xNumeric()
                    ? (barCount > 0 ? Math.min(MAX_BAR_GROUP, BAR_FILL_RATIO * PLOT_HEIGHT / (count + 1.0)) : 0.0)
                    : 0.0;
            double numericEffective = PLOT_HEIGHT - groupHeight;
            for (int pi = 0; pi < model.plots().size(); pi++) {
                XychartPlot plot = model.plots().get(pi);
                if (plot.kind() != XychartPlotKind.LINE) {
                    continue;
                }
                Path.Builder builder = Path.builder();
                for (int i = 0; i < count; i++) {
                    ctx.checkDeadline();
                    double y;
                    if (model.xNumeric()) {
                        y = plotTop + groupHeight / 2.0
                                + (count == 1 ? 0.5 : (double) i / (count - 1.0)) * numericEffective;
                    } else {
                        y = plotTop + (i + 0.5) * categorySlot;
                    }
                    double x = valueX(plot.values().get(i));
                    if (i == 0) {
                        builder.moveTo(x, y);
                    } else {
                        builder.lineTo(x, y);
                    }
                }
                scene.add(Group.identified(List.of(new PathNode(builder.build(), null,
                        Stroke.of(palette.pieColor(pi), LINE_WIDTH)))));
            }
        }

        private void addValueTickLabelsVertical(List<SceneNode> scene, List<TextBlock> ticks) {
            for (int i = 0; i < VALUE_TICK_COUNT; i++) {
                double value = model.yMin() + (model.yMax() - model.yMin()) * i / (VALUE_TICK_COUNT - 1.0);
                double y = valueY(value);
                TextBlock block = ticks.get(i);
                scene.add(TextNode.fromBlock(plotLeft - TICK_LENGTH - LABEL_GAP, y - block.height() / 2.0,
                        Anchor.END, block, smallFont, fontFamily, textFill));
            }
        }

        private void addValueTickLabelsHorizontal(List<SceneNode> scene, List<TextBlock> ticks,
                                                 double labelTop) {
            for (int i = 0; i < VALUE_TICK_COUNT; i++) {
                double value = model.yMin() + (model.yMax() - model.yMin()) * i / (VALUE_TICK_COUNT - 1.0);
                double x = valueX(value);
                TextBlock block = ticks.get(i);
                scene.add(TextNode.fromBlock(x, labelTop, Anchor.MIDDLE, block, smallFont, fontFamily, textFill));
            }
        }

        private void addXLabelsVertical(List<SceneNode> scene, List<Integer> drawnIndices,
                                        List<TextBlock> labels, double slotWidth, double labelTop) {
            for (int i : drawnIndices) {
                ctx.checkDeadline();
                double center = model.xNumeric()
                        ? plotLeft + PLOT_WIDTH * i / (VALUE_TICK_COUNT - 1.0)
                        : plotLeft + (i + 0.5) * slotWidth;
                scene.add(TextNode.fromBlock(center, labelTop, Anchor.MIDDLE, labels.get(i), smallFont,
                        fontFamily, textFill));
            }
        }

        private void addCategoryLabelsHorizontal(List<SceneNode> scene, List<Integer> drawnIndices,
                                                List<TextBlock> labels, double slotHeight) {
            for (int i : drawnIndices) {
                ctx.checkDeadline();
                double center = model.xNumeric()
                        ? plotTop + PLOT_HEIGHT * i / (VALUE_TICK_COUNT - 1.0)
                        : plotTop + (i + 0.5) * slotHeight;
                TextBlock block = labels.get(i);
                scene.add(TextNode.fromBlock(plotLeft - TICK_LENGTH - LABEL_GAP,
                        center - block.height() / 2.0, Anchor.END, block, smallFont, fontFamily, textFill));
            }
        }

        private void addLegend(List<SceneNode> scene, double legendTop) {
            for (LegendItemLayout item : legendItems) {
                ctx.checkDeadline();
                double x = plotLeft + item.x;
                double swatchY = legendTop + item.y + (item.rowHeight - LEGEND_SWATCH) / 2.0;
                double textY = legendTop + item.y + (item.rowHeight - item.block.height()) / 2.0;
                List<SceneNode> children = new ArrayList<>();
                children.add(RectNode.rounded(x, swatchY, LEGEND_SWATCH, LEGEND_SWATCH, SWATCH_RADIUS,
                        Fill.of(item.color), null));
                children.add(TextNode.fromBlock(x + LEGEND_SWATCH + LEGEND_SWATCH_GAP, textY, Anchor.START,
                        item.block, smallFont, fontFamily, textFill));
                scene.add(Group.identified(children));
            }
        }

        private int barCount() {
            int count = 0;
            for (XychartPlot plot : model.plots()) {
                if (plot.kind() == XychartPlotKind.BAR) {
                    count++;
                }
            }
            return count;
        }

        private double valueY(double value) {
            double clamped = Math.max(model.yMin(), Math.min(model.yMax(), value));
            double fraction = (clamped - model.yMin()) / (model.yMax() - model.yMin());
            return plotBottom - fraction * PLOT_HEIGHT;
        }

        private double valueX(double value) {
            double clamped = Math.max(model.yMin(), Math.min(model.yMax(), value));
            double fraction = (clamped - model.yMin()) / (model.yMax() - model.yMin());
            return plotLeft + fraction * PLOT_WIDTH;
        }

        private TextBlock measure(XychartText text, FontSpec font, double wrap) {
            List<String> lines = LabelNormalizer.normalize(text.text(), text.line(), text.column(), warnings,
                    measurer, font, wrap, true);
            return TextBlock.measure(measurer, font, lines);
        }

        private TextBlock labelBlock(String value, int line, int col, FontSpec font, double wrap) {
            List<String> lines = LabelNormalizer.normalize(value, line, col, warnings, measurer, font, wrap, true);
            return TextBlock.measure(measurer, font, lines);
        }
    }
}
