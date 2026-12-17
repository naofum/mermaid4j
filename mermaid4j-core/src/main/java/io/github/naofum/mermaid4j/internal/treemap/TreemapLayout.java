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
package io.github.naofum.mermaid4j.internal.treemap;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.Group;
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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Treemap 図のレイアウトとシーン構築。
 */
public final class TreemapLayout {

    private static final double WIDTH = 640.0;
    private static final double HEIGHT = 420.0;
    private static final double PAD = 6.0;
    private static final double LABEL_GAP = 2.0;
    private static final double SECTION_STROKE = 1.2;
    private static final double LEAF_STROKE = 1.0;
    private static final double SECTION_MIX = 0.08;
    private static final double LEAF_MIX_BASE = 0.22;
    private static final double LEAF_MIX_STEP = 0.10;
    private static final double LEAF_MIX_MAX = 0.55;

    private TreemapLayout() {
    }

    private static final class NodeLayout {
        final TreemapNode node;
        final NodeLayout parent;
        final int order;
        final List<NodeLayout> children = new ArrayList<>();
        final double total;
        Rect rect;
        int depth;
        Rgba baseColor;
        TextBlock labelBlock;
        TextBlock valueBlock;
        boolean drawLabel;
        boolean drawValue;

        NodeLayout(TreemapNode node, NodeLayout parent, int order) {
            this.node = node;
            this.parent = parent;
            this.order = order;
            this.total = node.totalValue();
        }
    }

    /**
     * Treemap をレイアウトする。
     */
    public static DiagramLayout layout(TreemapModel model, RenderContext ctx) {
        return new Impl(model, ctx).run();
    }

    private static final class Impl {
        private final TreemapModel model;
        private final RenderContext ctx;
        private final ThemePalette palette;
        private final TextMeasurer measurer;
        private final List<RenderWarning> warnings;
        private final String fontFamily;
        private final FontSpec labelFont;
        private final FontSpec valueFont;
        private final Fill textFill;
        private int orderCounter;

        Impl(TreemapModel model, RenderContext ctx) {
            this.model = model;
            this.ctx = ctx;
            this.palette = ctx.palette();
            this.measurer = ctx.measurer();
            this.warnings = ctx.warnings();
            this.fontFamily = ctx.config().fontFamily();
            this.labelFont = ctx.baseFont();
            this.valueFont = new FontSpec(Math.max(10.0, ctx.config().fontSize() - 2.0), false, false);
            this.textFill = Fill.of(palette.text());
        }

        DiagramLayout run() {
            List<NodeLayout> roots = new ArrayList<>();
            for (TreemapNode node : model.roots()) {
                roots.add(build(node, null));
            }
            tile(roots, new Rect(0.0, 0.0, WIDTH, HEIGHT));
            for (int i = 0; i < roots.size(); i++) {
                prepare(roots.get(i), 0, palette.pieColor(i));
            }
            List<SceneNode> scene = new ArrayList<>();
            for (NodeLayout root : roots) {
                render(scene, root);
            }
            return SceneOps.normalize(scene);
        }

        private NodeLayout build(TreemapNode node, NodeLayout parent) {
            ctx.checkDeadline();
            NodeLayout layout = new NodeLayout(node, parent, orderCounter++);
            for (TreemapNode child : node.children()) {
                layout.children.add(build(child, layout));
            }
            return layout;
        }

        private void prepare(NodeLayout layout, int depth, Rgba baseColor) {
            ctx.checkDeadline();
            layout.depth = depth;
            layout.baseColor = baseColor;
            Rect r = layout.rect;
            double availWidth = Math.max(0.0, r.width() - 2.0 * PAD);
            double availHeight = Math.max(0.0, r.height() - 2.0 * PAD);
            double wrap = Math.max(20.0, availWidth);
            List<String> labelLines = LabelNormalizer.normalize(layout.node.label(), layout.node.line(),
                    layout.node.column(), warnings, measurer, labelFont, wrap, true);
            layout.labelBlock = TextBlock.measure(measurer, labelFont, labelLines);
            if (layout.node.leaf()) {
                layout.valueBlock = TextBlock.measure(measurer, valueFont,
                        List.of(formatValue(layout.node.value())));
                layout.drawLabel = layout.labelBlock.width() <= availWidth + 1e-6
                        && layout.labelBlock.height() <= availHeight + 1e-6;
                double valueTop = layout.drawLabel ? layout.labelBlock.height() + LABEL_GAP : 0.0;
                layout.drawValue = layout.valueBlock.width() <= availWidth + 1e-6
                        && valueTop + layout.valueBlock.height() <= availHeight + 1e-6;
                return;
            }
            boolean labelFits = layout.labelBlock.width() <= availWidth + 1e-6
                    && layout.labelBlock.height() + 3.0 * PAD <= r.height() + 1e-6;
            layout.drawLabel = labelFits;
            double innerY = r.y() + (labelFits ? layout.labelBlock.height() + 2.0 * PAD : PAD);
            double innerHeight = Math.max(0.0, r.y() + r.height() - PAD - innerY);
            Rect inner = new Rect(r.x() + PAD, innerY, availWidth, innerHeight);
            tile(layout.children, inner);
            for (NodeLayout child : layout.children) {
                prepare(child, depth + 1, baseColor);
            }
        }

        private void render(List<SceneNode> scene, NodeLayout layout) {
            ctx.checkDeadline();
            Rect r = layout.rect;
            List<SceneNode> items = new ArrayList<>();
            if (layout.node.leaf()) {
                double ratio = Math.min(LEAF_MIX_MAX, LEAF_MIX_BASE + LEAF_MIX_STEP * layout.depth);
                Rgba fillColor = mix(layout.baseColor, palette.background(), ratio);
                Stroke stroke = Stroke.of(darken(layout.baseColor), LEAF_STROKE);
                items.add(RectNode.plain(r.x(), r.y(), r.width(), r.height(), Fill.of(fillColor), stroke));
                double top = r.y() + PAD;
                if (layout.drawLabel) {
                    items.add(TextNode.fromBlock(r.x() + PAD, top, Anchor.START, layout.labelBlock,
                            labelFont, fontFamily, textFill));
                    top += layout.labelBlock.height() + LABEL_GAP;
                }
                if (layout.drawValue) {
                    items.add(TextNode.fromBlock(r.x() + PAD, top, Anchor.START, layout.valueBlock,
                            valueFont, fontFamily, textFill));
                }
                scene.add(Group.identified(items));
                return;
            }
            Rgba fillColor = mix(layout.baseColor, palette.background(), SECTION_MIX);
            Stroke stroke = Stroke.of(darken(layout.baseColor), SECTION_STROKE);
            items.add(RectNode.plain(r.x(), r.y(), r.width(), r.height(), Fill.of(fillColor), stroke));
            if (layout.drawLabel) {
                items.add(TextNode.fromBlock(r.x() + PAD, r.y() + PAD, Anchor.START, layout.labelBlock,
                        labelFont, fontFamily, textFill));
            }
            scene.add(Group.identified(items));
            for (NodeLayout child : layout.children) {
                render(scene, child);
            }
        }

        private void tile(List<NodeLayout> nodes, Rect rect) {
            if (nodes.isEmpty() || rect.width() <= 0.0 || rect.height() <= 0.0) {
                return;
            }
            List<NodeLayout> sorted = new ArrayList<>(nodes);
            sorted.sort(Comparator.comparingDouble((NodeLayout n) -> -n.total).thenComparingInt(n -> n.order));
            double total = 0.0;
            for (NodeLayout node : sorted) {
                total += node.total;
            }
            if (total <= 0.0) {
                return;
            }
            int i = 0;
            Rect remaining = new Rect(rect.x(), rect.y(), rect.width(), rect.height());
            while (i < sorted.size() && remaining.width() > 1e-9 && remaining.height() > 1e-9) {
                double remainingTotal = 0.0;
                for (int k = i; k < sorted.size(); k++) {
                    remainingTotal += sorted.get(k).total;
                }
                double remainingArea = remaining.width() * remaining.height();
                double side = Math.min(remaining.width(), remaining.height());
                if (side <= 1e-12) {
                    break;
                }
                int rowEnd = i + 1;
                double rowSum = sorted.get(i).total;
                double bestWorst = worst(sorted, i, rowEnd, rowSum, side, remainingArea, remainingTotal);
                while (rowEnd < sorted.size()) {
                    double nextSum = rowSum + sorted.get(rowEnd).total;
                    double worst = worst(sorted, i, rowEnd + 1, nextSum, side, remainingArea, remainingTotal);
                    if (worst > bestWorst + 1e-12) {
                        break;
                    }
                    rowSum = nextSum;
                    rowEnd++;
                    bestWorst = worst;
                }
                double rowArea = remainingArea * rowSum / remainingTotal;
                if (remaining.width() >= remaining.height()) {
                    double thickness = rowArea / remaining.height();
                    thickness = Math.max(0.0, Math.min(remaining.width(), thickness));
                    double y = remaining.y();
                    for (int k = i; k < rowEnd; k++) {
                        double h = remaining.height() * sorted.get(k).total / rowSum;
                        sorted.get(k).rect = new Rect(remaining.x(), y, thickness, h);
                        y += h;
                    }
                    remaining = new Rect(remaining.x() + thickness, remaining.y(),
                            Math.max(0.0, remaining.width() - thickness), remaining.height());
                } else {
                    double thickness = rowArea / remaining.width();
                    thickness = Math.max(0.0, Math.min(remaining.height(), thickness));
                    double x = remaining.x();
                    for (int k = i; k < rowEnd; k++) {
                        double w = remaining.width() * sorted.get(k).total / rowSum;
                        sorted.get(k).rect = new Rect(x, remaining.y(), w, thickness);
                        x += w;
                    }
                    remaining = new Rect(remaining.x(), remaining.y() + thickness, remaining.width(),
                            Math.max(0.0, remaining.height() - thickness));
                }
                i = rowEnd;
            }
        }

        private double worst(List<NodeLayout> items, int start, int end, double rowSum, double side,
                             double remainingArea, double remainingTotal) {
            if (side <= 0.0 || rowSum <= 0.0) {
                return Double.POSITIVE_INFINITY;
            }
            double rowArea = remainingArea * rowSum / remainingTotal;
            double thickness = rowArea / side;
            if (thickness <= 0.0) {
                return Double.POSITIVE_INFINITY;
            }
            double worst = 0.0;
            for (int k = start; k < end; k++) {
                double itemArea = rowArea * items.get(k).total / rowSum;
                double length = itemArea / thickness;
                if (length <= 0.0) {
                    continue;
                }
                double ratio = Math.max(length / thickness, thickness / length);
                worst = Math.max(worst, ratio);
            }
            return worst;
        }

        private Rgba darken(Rgba color) {
            return new Rgba((int) Math.round(color.r() * 0.72), (int) Math.round(color.g() * 0.72),
                    (int) Math.round(color.b() * 0.72), color.alpha());
        }

        private Rgba mix(Rgba color, Rgba background, double colorRatio) {
            double bgRatio = 1.0 - colorRatio;
            return new Rgba(
                    (int) Math.round(color.r() * colorRatio + background.r() * bgRatio),
                    (int) Math.round(color.g() * colorRatio + background.g() * bgRatio),
                    (int) Math.round(color.b() * colorRatio + background.b() * bgRatio),
                    1.0);
        }

        private String formatValue(double value) {
            BigDecimal bd = BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros();
            if (bd.compareTo(BigDecimal.ZERO) == 0) {
                return "0";
            }
            return bd.toPlainString();
        }
    }
}
