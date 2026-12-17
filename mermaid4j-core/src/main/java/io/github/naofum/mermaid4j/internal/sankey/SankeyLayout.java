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
package io.github.naofum.mermaid4j.internal.sankey;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.Group;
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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sankey 図のレイアウトとシーン構築。
 */
public final class SankeyLayout {

    private static final double TARGET_HEIGHT = 360.0;
    private static final double NODE_WIDTH = 14.0;
    private static final double NODE_GAP = 12.0;
    private static final double LAYER_GAP = 56.0;
    private static final double LABEL_OFFSET = 8.0;
    private static final double LABEL_WRAP = 160.0;
    private static final double LABEL_PAD_X = 6.0;
    private static final double LABEL_PAD_Y = 4.0;
    private static final double LABEL_LINE_GAP = 2.0;
    private static final double MIN_NODE_HEIGHT = 4.0;
    private static final double NODE_STROKE_WIDTH = 1.0;
    private static final double LINK_OPACITY = 0.35;
    private static final double LABEL_RADIUS = 3.0;

    private SankeyLayout() {
    }

    private static final class NodeLayout {
        SankeyNode node;
        TextBlock nameBlock;
        TextBlock valueBlock;
        double value;
        double inTotal;
        double outTotal;
        double height;
        double footprint;
        double labelWidth;
        double labelHeight;
        double labelX;
        double labelY;
        Rect rect;
        final List<LinkLayout> incoming = new ArrayList<>();
        final List<LinkLayout> outgoing = new ArrayList<>();
    }

    private static final class LinkLayout {
        SankeyLink link;
        int index;
        NodeLayout source;
        NodeLayout target;
        double thickness;
        double sourceTop;
        double targetTop;
    }

    /**
     * Sankey 図をレイアウトする。
     */
    public static DiagramLayout layout(SankeyModel model, RenderContext ctx) {
        return new Impl(model, ctx).run();
    }

    private static final class Impl {
        private final SankeyModel model;
        private final RenderContext ctx;
        private final RenderConfig config;
        private final ThemePalette palette;
        private final TextMeasurer measurer;
        private final List<RenderWarning> warnings;
        private final String fontFamily;
        private final FontSpec nameFont;
        private final FontSpec valueFont;
        private final List<NodeLayout> nodeLayouts = new ArrayList<>();
        private final List<LinkLayout> linkLayouts = new ArrayList<>();
        private final Map<String, NodeLayout> nodeByName = new LinkedHashMap<>();

        Impl(SankeyModel model, RenderContext ctx) {
            this.model = model;
            this.ctx = ctx;
            this.config = ctx.config();
            this.palette = ctx.palette();
            this.measurer = ctx.measurer();
            this.warnings = ctx.warnings();
            this.fontFamily = config.fontFamily();
            this.nameFont = ctx.baseFont();
            this.valueFont = new FontSpec(Math.max(10.0, config.fontSize() - 2.0), false, false);
        }

        DiagramLayout run() {
            buildNodesAndLinks();
            int maxLayer = 0;
            for (NodeLayout node : nodeLayouts) {
                maxLayer = Math.max(maxLayer, node.node.layer());
            }
            List<List<NodeLayout>> layers = new ArrayList<>(maxLayer + 1);
            for (int i = 0; i <= maxLayer; i++) {
                layers.add(new ArrayList<>());
            }
            for (NodeLayout node : nodeLayouts) {
                layers.get(node.node.layer()).add(node);
            }
            double maxLayerValue = 0.0;
            for (List<NodeLayout> layer : layers) {
                double sum = 0.0;
                for (NodeLayout node : layer) {
                    sum += node.value;
                }
                maxLayerValue = Math.max(maxLayerValue, sum);
            }
            double pxPerValue = maxLayerValue > 0.0 ? TARGET_HEIGHT / maxLayerValue : 1.0;
            for (NodeLayout node : nodeLayouts) {
                ctx.checkDeadline();
                measureNode(node, pxPerValue);
            }
            double[] layerHeights = new double[maxLayer + 1];
            double[] maxLabelWidths = new double[maxLayer + 1];
            double plotHeight = 0.0;
            for (int li = 0; li <= maxLayer; li++) {
                List<NodeLayout> layer = layers.get(li);
                double height = 0.0;
                for (int i = 0; i < layer.size(); i++) {
                    NodeLayout node = layer.get(i);
                    height += node.footprint;
                    if (i + 1 < layer.size()) {
                        height += NODE_GAP;
                    }
                    maxLabelWidths[li] = Math.max(maxLabelWidths[li], node.labelWidth);
                }
                layerHeights[li] = height;
                plotHeight = Math.max(plotHeight, height);
            }
            double[] layerX = new double[maxLayer + 1];
            layerX[0] = maxLabelWidths[0] + LABEL_OFFSET;
            for (int li = 1; li <= maxLayer; li++) {
                double previousLabelExtent = li - 1 == 0 ? 0.0 : LABEL_OFFSET + maxLabelWidths[li - 1];
                layerX[li] = layerX[li - 1] + NODE_WIDTH + previousLabelExtent + LAYER_GAP;
            }
            for (int li = 0; li <= maxLayer; li++) {
                double cursor = (plotHeight - layerHeights[li]) / 2.0;
                for (NodeLayout node : layers.get(li)) {
                    double nodeY = cursor + (node.footprint - node.height) / 2.0;
                    node.rect = new Rect(layerX[li], nodeY, NODE_WIDTH, node.height);
                    node.labelY = nodeY + node.height / 2.0 - node.labelHeight / 2.0;
                    if (li == 0) {
                        node.labelX = layerX[li] - LABEL_OFFSET - node.labelWidth;
                    } else {
                        node.labelX = layerX[li] + NODE_WIDTH + LABEL_OFFSET;
                    }
                    cursor += node.footprint + NODE_GAP;
                }
            }
            assignBands(pxPerValue);
            double width = layerX[maxLayer] + NODE_WIDTH + LABEL_OFFSET + maxLabelWidths[maxLayer];
            List<SceneNode> scene = new ArrayList<>();
            for (LinkLayout link : linkLayouts) {
                ctx.checkDeadline();
                scene.add(Group.identified(List.of(renderLink(link))));
            }
            for (NodeLayout node : nodeLayouts) {
                ctx.checkDeadline();
                scene.add(Group.identified(List.of(renderNode(node))));
            }
            for (NodeLayout node : nodeLayouts) {
                ctx.checkDeadline();
                scene.add(renderLabel(node));
            }
            return SceneOps.normalize(scene);
        }

        private void buildNodesAndLinks() {
            for (SankeyNode node : model.nodes()) {
                NodeLayout nl = new NodeLayout();
                nl.node = node;
                nodeLayouts.add(nl);
                nodeByName.put(node.name(), nl);
            }
            int index = 0;
            for (SankeyLink link : model.links()) {
                NodeLayout source = nodeByName.get(link.source());
                NodeLayout target = nodeByName.get(link.target());
                source.outTotal += link.value();
                target.inTotal += link.value();
                LinkLayout ll = new LinkLayout();
                ll.link = link;
                ll.index = index++;
                ll.source = source;
                ll.target = target;
                source.outgoing.add(ll);
                target.incoming.add(ll);
                linkLayouts.add(ll);
            }
            for (NodeLayout node : nodeLayouts) {
                node.value = Math.max(node.inTotal, node.outTotal);
            }
        }

        private void measureNode(NodeLayout node, double pxPerValue) {
            List<String> nameLines = LabelNormalizer.normalize(node.node.name(), node.node.line(),
                    node.node.column(), warnings, measurer, nameFont, LABEL_WRAP, true);
            node.nameBlock = TextBlock.measure(measurer, nameFont, nameLines);
            List<String> valueLines = List.of(formatValue(node.value));
            node.valueBlock = TextBlock.measure(measurer, valueFont, valueLines);
            node.labelWidth = Math.ceil(Math.max(node.nameBlock.width(), node.valueBlock.width())
                    + 2.0 * LABEL_PAD_X);
            node.labelHeight = Math.ceil(node.nameBlock.height() + LABEL_LINE_GAP
                    + node.valueBlock.height() + 2.0 * LABEL_PAD_Y);
            node.height = Math.max(MIN_NODE_HEIGHT, node.value * pxPerValue);
            node.footprint = Math.max(node.height, node.labelHeight);
        }

        private void assignBands(double pxPerValue) {
            for (NodeLayout node : nodeLayouts) {
                node.outgoing.sort(Comparator
                        .comparingDouble((LinkLayout l) -> l.target.rect.centerY())
                        .thenComparingInt(l -> l.target.node.index())
                        .thenComparingInt(l -> l.index));
                node.incoming.sort(Comparator
                        .comparingDouble((LinkLayout l) -> l.source.rect.centerY())
                        .thenComparingInt(l -> l.source.node.index())
                        .thenComparingInt(l -> l.index));
            }
            for (LinkLayout link : linkLayouts) {
                link.thickness = link.link.value() * pxPerValue;
            }
            for (NodeLayout node : nodeLayouts) {
                double outHeight = node.outTotal * pxPerValue;
                double offset = Math.max(0.0, (node.height - outHeight) / 2.0);
                for (LinkLayout link : node.outgoing) {
                    link.sourceTop = node.rect.y() + offset;
                    offset += link.thickness;
                }
                double inHeight = node.inTotal * pxPerValue;
                offset = Math.max(0.0, (node.height - inHeight) / 2.0);
                for (LinkLayout link : node.incoming) {
                    link.targetTop = node.rect.y() + offset;
                    offset += link.thickness;
                }
            }
        }

        private PathNode renderLink(LinkLayout link) {
            double sx = link.source.rect.x() + link.source.rect.width();
            double tx = link.target.rect.x();
            double sTop = link.sourceTop;
            double sBottom = sTop + link.thickness;
            double tTop = link.targetTop;
            double tBottom = tTop + link.thickness;
            double midX = (sx + tx) / 2.0;
            Path path = Path.builder()
                    .moveTo(sx, sTop)
                    .cubicTo(midX, sTop, midX, tTop, tx, tTop)
                    .lineTo(tx, tBottom)
                    .cubicTo(midX, tBottom, midX, sBottom, sx, sBottom)
                    .close()
                    .build();
            return new PathNode(path, Fill.of(nodeColor(link.source.node.index()), LINK_OPACITY), null);
        }

        private RectNode renderNode(NodeLayout node) {
            Rgba color = nodeColor(node.node.index());
            Stroke stroke = Stroke.of(darken(color), NODE_STROKE_WIDTH);
            return RectNode.plain(node.rect.x(), node.rect.y(), node.rect.width(), node.rect.height(),
                    Fill.of(color), stroke);
        }

        private Group renderLabel(NodeLayout node) {
            List<SceneNode> items = new ArrayList<>();
            items.add(RectNode.rounded(node.labelX, node.labelY, node.labelWidth, node.labelHeight,
                    LABEL_RADIUS, Fill.of(palette.edgeLabelBackground()), null));
            Fill textFill = Fill.of(palette.text());
            double textX = node.labelX + LABEL_PAD_X;
            double top = node.labelY + LABEL_PAD_Y;
            items.add(TextNode.fromBlock(textX, top, Anchor.START, node.nameBlock, nameFont, fontFamily,
                    textFill));
            top += node.nameBlock.height() + LABEL_LINE_GAP;
            items.add(TextNode.fromBlock(textX, top, Anchor.START, node.valueBlock, valueFont, fontFamily,
                    textFill));
            return Group.identified(items);
        }

        private Rgba nodeColor(int index) {
            return palette.pieColor(index);
        }

        private Rgba darken(Rgba color) {
            return new Rgba((int) Math.round(color.r() * 0.72), (int) Math.round(color.g() * 0.72),
                    (int) Math.round(color.b() * 0.72), color.alpha());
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
