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
package io.github.naofum.mermaid4j.internal.c4;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.PathUtils;
import io.github.naofum.mermaid4j.internal.geom.Pt;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.layout.EdgeGeometry;
import io.github.naofum.mermaid4j.internal.layout.PortSide;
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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * C4 図のレイアウトとシーン構築。
 */
public final class C4Layout {

    private static final double MAX_ROW_WIDTH = 920.0;
    private static final double ITEM_GAP = 24.0;
    private static final double ROW_GAP = 32.0;
    private static final double ELEMENT_PAD_X = 12.0;
    private static final double ELEMENT_PAD_Y = 10.0;
    private static final double ELEMENT_GAP = 3.0;
    private static final double MIN_ELEMENT_WIDTH = 150.0;
    private static final double MIN_BOUNDARY_WIDTH = 180.0;
    private static final double BOUNDARY_PAD_X = 12.0;
    private static final double BOUNDARY_HEADER_TOP = 8.0;
    private static final double BOUNDARY_HEADER_BOTTOM = 8.0;
    private static final double BOUNDARY_META_GAP = 2.0;
    private static final double BOUNDARY_BOTTOM_PAD = 12.0;
    private static final double LABEL_WRAP = 200.0;
    private static final double DESCR_WRAP = 220.0;
    private static final double EDGE_STUB = 24.0;
    private static final double ARROW_LENGTH = 9.0;
    private static final double ARROW_HALF_WIDTH = 4.5;
    private static final double[] LABEL_FRACTIONS = {0.5, 0.42, 0.58, 0.34, 0.66, 0.26, 0.74, 0.18, 0.82};

    private C4Layout() {
    }

    private static final class RowLayout {
        final List<NodeLayout> children = new ArrayList<>();
        double width;
        double height;
    }

    private static final class NodeLayout {
        C4Item item;
        boolean boundary;
        List<NodeLayout> children = new ArrayList<>();
        List<RowLayout> rows = new ArrayList<>();
        TextBlock kindBlock;
        TextBlock labelBlock;
        TextBlock technologyBlock;
        TextBlock descriptionBlock;
        TextBlock boundaryMetaBlock;
        double width;
        double height;
        double headerHeight;
        double contentWidth;
        double contentHeight;
        Rect rect;
    }

    private record EdgeRequest(C4Relation relation, PortSide sourceSide, PortSide targetSide, Rect sourceRect,
                               Rect targetRect) {
    }

    private record PortKey(String alias, PortSide side) {
    }

    private record PortRequest(int relationIndex, boolean source, double otherCoord, int tie) {
    }

    /**
     * C4 図をレイアウトする。
     */
    public static DiagramLayout layout(C4Model model, RenderContext ctx) {
        return new Impl(model, ctx).run();
    }

    private static final class Impl {
        private final C4Model model;
        private final RenderContext ctx;
        private final RenderConfig config;
        private final ThemePalette palette;
        private final TextMeasurer measurer;
        private final List<RenderWarning> warnings;
        private final String fontFamily;
        private final FontSpec labelFont;
        private final FontSpec smallFont;
        private final Map<String, NodeLayout> nodeByAlias = new LinkedHashMap<>();
        private final List<NodeLayout> roots = new ArrayList<>();
        private final List<NodeLayout> orderedNodes = new ArrayList<>();

        Impl(C4Model model, RenderContext ctx) {
            this.model = model;
            this.ctx = ctx;
            this.config = ctx.config();
            this.palette = ctx.palette();
            this.measurer = ctx.measurer();
            this.warnings = ctx.warnings();
            this.fontFamily = config.fontFamily();
            this.labelFont = new FontSpec(config.fontSize(), true, false);
            this.smallFont = new FontSpec(Math.max(10.0, config.fontSize() - 2.0), false, false);
        }

        DiagramLayout run() {
            buildTree();
            for (NodeLayout root : roots) {
                measureTree(root);
            }
            List<RowLayout> rootRows = packRows(roots);
            placeRows(rootRows, 0.0, 0.0);
            Map<String, Rect> elementRects = new LinkedHashMap<>();
            for (C4Element element : model.elements()) {
                elementRects.put(element.alias(), nodeByAlias.get(element.alias()).rect);
            }
            List<SceneNode> scene = new ArrayList<>();
            for (C4Boundary boundary : model.boundaries()) {
                ctx.checkDeadline();
                scene.add(renderBoundary(nodeByAlias.get(boundary.alias())));
            }
            scene.addAll(buildEdges(elementRects));
            for (C4Element element : model.elements()) {
                ctx.checkDeadline();
                scene.add(renderElement(nodeByAlias.get(element.alias())));
            }
            scene.addAll(labelGroups);
            return SceneOps.normalize(scene);
        }

        private final List<SceneNode> labelGroups = new ArrayList<>();
        private final List<Rect> placedLabels = new ArrayList<>();

        private void buildTree() {
            for (C4Item item : model.items()) {
                NodeLayout node = new NodeLayout();
                node.item = item;
                node.boundary = item instanceof C4Boundary;
                orderedNodes.add(node);
                nodeByAlias.put(item.alias(), node);
                if (item.parentAlias() == null) {
                    roots.add(node);
                } else {
                    nodeByAlias.get(item.parentAlias()).children.add(node);
                }
            }
        }

        private void measureTree(NodeLayout node) {
            ctx.checkDeadline();
            if (!node.boundary) {
                measureElement(node);
                return;
            }
            for (NodeLayout child : node.children) {
                measureTree(child);
            }
            C4Boundary boundary = (C4Boundary) node.item;
            node.labelBlock = measureBlock(boundary.label(), boundary.line(), boundary.column(), labelFont,
                    DESCR_WRAP);
            List<String> metaLines = new ArrayList<>();
            if (boundary.type() != null) {
                metaLines.addAll(normalize("[" + boundary.type() + "]", boundary.line(), boundary.column(),
                        smallFont, DESCR_WRAP));
            }
            if (boundary.description() != null) {
                metaLines.addAll(normalize(boundary.description(), boundary.line(), boundary.column(),
                        smallFont, DESCR_WRAP));
            }
            node.boundaryMetaBlock = metaLines.isEmpty() ? null : TextBlock.measure(measurer, smallFont, metaLines);
            node.headerHeight = BOUNDARY_HEADER_TOP + node.labelBlock.height()
                    + (node.boundaryMetaBlock == null ? 0.0 : BOUNDARY_META_GAP + node.boundaryMetaBlock.height())
                    + BOUNDARY_HEADER_BOTTOM;
            node.rows = packRows(node.children);
            for (RowLayout row : node.rows) {
                node.contentWidth = Math.max(node.contentWidth, row.width);
                node.contentHeight += row.height;
            }
            if (!node.rows.isEmpty()) {
                node.contentHeight += ROW_GAP * (node.rows.size() - 1);
            }
            double headerW = Math.max(node.labelBlock.width(),
                    node.boundaryMetaBlock == null ? 0.0 : node.boundaryMetaBlock.width());
            double maxContent = Math.max(headerW, node.contentWidth);
            node.width = Math.ceil(Math.max(MIN_BOUNDARY_WIDTH, maxContent + 2.0 * BOUNDARY_PAD_X));
            node.height = Math.ceil(node.headerHeight + node.contentHeight + BOUNDARY_BOTTOM_PAD);
        }

        private void measureElement(NodeLayout node) {
            C4Element element = (C4Element) node.item;
            node.kindBlock = TextBlock.measure(measurer, smallFont, List.of(element.kind().displayName()));
            node.labelBlock = measureBlock(element.label(), element.line(), element.column(), labelFont, LABEL_WRAP);
            if (element.technology() != null) {
                node.technologyBlock = measureBlock("[" + element.technology() + "]", element.line(),
                        element.column(), smallFont, LABEL_WRAP);
            }
            if (element.description() != null) {
                node.descriptionBlock = measureBlock(element.description(), element.line(), element.column(),
                        smallFont, DESCR_WRAP);
            }
            double contentW = Math.max(node.kindBlock.width(), node.labelBlock.width());
            if (node.technologyBlock != null) {
                contentW = Math.max(contentW, node.technologyBlock.width());
            }
            if (node.descriptionBlock != null) {
                contentW = Math.max(contentW, node.descriptionBlock.width());
            }
            node.width = Math.ceil(Math.max(MIN_ELEMENT_WIDTH, contentW + 2.0 * ELEMENT_PAD_X));
            double h = ELEMENT_PAD_Y + node.kindBlock.height() + ELEMENT_GAP + node.labelBlock.height();
            if (node.technologyBlock != null) {
                h += ELEMENT_GAP + node.technologyBlock.height();
            }
            if (node.descriptionBlock != null) {
                h += ELEMENT_GAP + node.descriptionBlock.height();
            }
            node.height = Math.ceil(h + ELEMENT_PAD_Y);
        }

        private TextBlock measureBlock(String raw, int line, int column, FontSpec font, double wrap) {
            return TextBlock.measure(measurer, font, normalize(raw, line, column, font, wrap));
        }

        private List<String> normalize(String raw, int line, int column, FontSpec font, double wrap) {
            return LabelNormalizer.normalize(raw, line, column, warnings, measurer, font, wrap, true);
        }

        private List<RowLayout> packRows(List<NodeLayout> nodes) {
            List<RowLayout> rows = new ArrayList<>();
            RowLayout current = null;
            for (NodeLayout node : nodes) {
                double needed = current == null || current.children.isEmpty()
                        ? node.width
                        : current.width + ITEM_GAP + node.width;
                if (current != null && !current.children.isEmpty() && needed > MAX_ROW_WIDTH) {
                    rows.add(current);
                    current = null;
                }
                if (current == null) {
                    current = new RowLayout();
                }
                current.children.add(node);
                current.width = current.children.size() == 1 ? node.width : current.width + ITEM_GAP + node.width;
                current.height = Math.max(current.height, node.height);
            }
            if (current != null) {
                rows.add(current);
            }
            return rows;
        }

        private void placeRows(List<RowLayout> rows, double startX, double startY) {
            double y = startY;
            for (RowLayout row : rows) {
                double x = startX;
                for (NodeLayout child : row.children) {
                    child.rect = new Rect(x, y, child.width, child.height);
                    if (child.boundary) {
                        double contentX = x + (child.width - child.contentWidth) / 2.0;
                        double contentY = y + child.headerHeight;
                        placeRows(child.rows, contentX, contentY);
                    }
                    x += child.width + ITEM_GAP;
                }
                y += row.height + ROW_GAP;
            }
        }

        private SceneNode renderBoundary(NodeLayout node) {
            C4Boundary boundary = (C4Boundary) node.item;
            Rect r = node.rect;
            Rgba color = palette.pieColor(4);
            double ratio = boundary.kind().deploymentNode() ? 0.10 : 0.06;
            Fill fill = Fill.of(mix(color, palette.background(), ratio));
            List<Double> dash = boundary.kind().deploymentNode() ? List.of() : List.of(4.0, 3.0);
            Stroke stroke = new Stroke(darken(color), 1.0, 1.2, dash, LineCap.ROUND, LineJoin.ROUND);
            List<SceneNode> items = new ArrayList<>();
            items.add(RectNode.rounded(r.x(), r.y(), r.width(), r.height(), 6.0, fill, stroke));
            double top = r.y() + BOUNDARY_HEADER_TOP;
            Fill textFill = Fill.of(palette.text());
            items.add(TextNode.fromBlock(r.x() + BOUNDARY_PAD_X, top, Anchor.START, node.labelBlock, labelFont,
                    fontFamily, textFill));
            if (node.boundaryMetaBlock != null) {
                top += node.labelBlock.height() + BOUNDARY_META_GAP;
                items.add(TextNode.fromBlock(r.x() + BOUNDARY_PAD_X, top, Anchor.START, node.boundaryMetaBlock,
                        smallFont, fontFamily, textFill));
            }
            return Group.identified(items);
        }

        private SceneNode renderElement(NodeLayout node) {
            C4Element element = (C4Element) node.item;
            Rect r = node.rect;
            Rgba color = palette.pieColor(element.kind().category().colorIndex());
            Fill fill = Fill.of(mix(color, palette.background(), 0.18));
            List<Double> dash = element.kind().external() ? List.of(5.0, 4.0) : List.of();
            Stroke stroke = new Stroke(darken(color), 1.0, 1.4, dash, LineCap.ROUND, LineJoin.ROUND);
            double radius = element.kind().category() == C4Category.PERSON ? 14.0 : 6.0;
            List<SceneNode> items = new ArrayList<>();
            items.add(RectNode.rounded(r.x(), r.y(), r.width(), r.height(), radius, fill, stroke));
            double cx = r.centerX();
            double top = r.y() + ELEMENT_PAD_Y;
            Fill textFill = Fill.of(palette.text());
            items.add(TextNode.fromBlock(cx, top, Anchor.MIDDLE, node.kindBlock, smallFont, fontFamily, textFill));
            top += node.kindBlock.height() + ELEMENT_GAP;
            items.add(TextNode.fromBlock(cx, top, Anchor.MIDDLE, node.labelBlock, labelFont, fontFamily, textFill));
            top += node.labelBlock.height();
            if (node.technologyBlock != null) {
                top += ELEMENT_GAP;
                items.add(TextNode.fromBlock(cx, top, Anchor.MIDDLE, node.technologyBlock, smallFont, fontFamily,
                        textFill));
                top += node.technologyBlock.height();
            }
            if (node.descriptionBlock != null) {
                top += ELEMENT_GAP;
                items.add(TextNode.fromBlock(cx, top, Anchor.MIDDLE, node.descriptionBlock, smallFont, fontFamily,
                        textFill));
            }
            return Group.identified(items);
        }

        private List<SceneNode> buildEdges(Map<String, Rect> elementRects) {
            List<EdgeRequest> requests = new ArrayList<>();
            Map<PortKey, List<PortRequest>> portRequests = new LinkedHashMap<>();
            for (C4Relation rel : model.relationships()) {
                Rect sr = elementRects.get(rel.source());
                Rect tr = elementRects.get(rel.target());
                double dx = tr.centerX() - sr.centerX();
                double dy = tr.centerY() - sr.centerY();
                PortSide outSide;
                PortSide inSide;
                if (Math.abs(dx) >= Math.abs(dy)) {
                    outSide = dx >= 0 ? PortSide.RIGHT : PortSide.LEFT;
                    inSide = outSide.opposite();
                } else {
                    outSide = dy >= 0 ? PortSide.BOTTOM : PortSide.TOP;
                    inSide = outSide.opposite();
                }
                requests.add(new EdgeRequest(rel, outSide, inSide, sr, tr));
                boolean horizontal = outSide == PortSide.LEFT || outSide == PortSide.RIGHT;
                double sourceOther = horizontal ? tr.centerY() : tr.centerX();
                double targetOther = horizontal ? sr.centerY() : sr.centerX();
                portRequests.computeIfAbsent(new PortKey(rel.source(), outSide), k -> new ArrayList<>())
                        .add(new PortRequest(rel.index(), true, sourceOther, rel.index() * 2));
                portRequests.computeIfAbsent(new PortKey(rel.target(), inSide), k -> new ArrayList<>())
                        .add(new PortRequest(rel.index(), false, targetOther, rel.index() * 2 + 1));
            }
            Map<Integer, Pt> sourcePorts = new LinkedHashMap<>();
            Map<Integer, Pt> targetPorts = new LinkedHashMap<>();
            for (Map.Entry<PortKey, List<PortRequest>> entry : portRequests.entrySet()) {
                List<PortRequest> list = entry.getValue();
                list.sort(Comparator.comparingDouble(PortRequest::otherCoord).thenComparingInt(PortRequest::tie));
                Rect rect = elementRects.get(entry.getKey().alias());
                int count = list.size();
                for (int i = 0; i < count; i++) {
                    PortRequest req = list.get(i);
                    double fraction = (i + 1.0) / (count + 1.0);
                    Pt p = EdgeGeometry.rectPort(rect, entry.getKey().side(), fraction);
                    if (req.source()) {
                        sourcePorts.put(req.relationIndex(), p);
                    } else {
                        targetPorts.put(req.relationIndex(), p);
                    }
                }
            }
            List<SceneNode> edgeGroups = new ArrayList<>();
            List<Rect> elementRectList = List.copyOf(elementRects.values());
            for (EdgeRequest request : requests) {
                ctx.checkDeadline();
                C4Relation rel = request.relation();
                Pt sp = sourcePorts.get(rel.index());
                Pt tp = targetPorts.get(rel.index());
                double[] outDir = sideDirection(request.sourceSide());
                double[] inDir = sideDirection(request.targetSide());
                Pt c1 = new Pt(sp.x() + outDir[0] * EDGE_STUB, sp.y() + outDir[1] * EDGE_STUB);
                Pt c2 = new Pt(tp.x() + inDir[0] * EDGE_STUB, tp.y() + inDir[1] * EDGE_STUB);
                Path raw = Path.builder().moveTo(sp.x(), sp.y())
                        .cubicTo(c1.x(), c1.y(), c2.x(), c2.y(), tp.x(), tp.y()).build();
                double[] tStart = PathUtils.tangentAtStart(raw);
                double[] tEnd = PathUtils.tangentAtEnd(raw);
                Path strokePath = raw;
                if (rel.bidirectional()) {
                    strokePath = PathUtils.trimStart(strokePath, ARROW_LENGTH);
                }
                strokePath = PathUtils.trimEnd(strokePath, ARROW_LENGTH);
                List<SceneNode> group = new ArrayList<>();
                group.add(new PathNode(strokePath, null,
                        new Stroke(palette.line(), 1.0, 1.4, List.of(), LineCap.ROUND, LineJoin.ROUND)));
                group.add(arrowNode(tp, tEnd[0], tEnd[1], palette.line()));
                if (rel.bidirectional()) {
                    group.add(arrowNode(sp, -tStart[0], -tStart[1], palette.line()));
                }
                edgeGroups.add(Group.identified(group));
                addEdgeLabel(raw, rel, elementRectList);
            }
            return edgeGroups;
        }

        private void addEdgeLabel(Path path, C4Relation rel, List<Rect> elementRectList) {
            List<String> lines = new ArrayList<>();
            lines.addAll(normalize(rel.label(), rel.line(), rel.column(), smallFont, LABEL_WRAP));
            if (rel.technology() != null) {
                lines.addAll(normalize("[" + rel.technology() + "]", rel.line(), rel.column(), smallFont,
                        LABEL_WRAP));
            }
            if (rel.description() != null) {
                lines.addAll(normalize(rel.description(), rel.line(), rel.column(), smallFont, LABEL_WRAP));
            }
            TextBlock block = TextBlock.measure(measurer, smallFont, lines);
            Rect box = chooseLabelBox(path, block, elementRectList, placedLabels);
            placedLabels.add(box);
            List<SceneNode> items = new ArrayList<>();
            items.add(RectNode.rounded(box.x(), box.y(), box.width(), box.height(), 3.0,
                    Fill.of(palette.edgeLabelBackground()), null));
            items.add(TextNode.fromBlock(box.centerX(), box.centerY() - block.height() / 2.0, Anchor.MIDDLE,
                    block, smallFont, fontFamily, Fill.of(palette.text())));
            labelGroups.add(Group.identified(items));
        }

        private Rect chooseLabelBox(Path path, TextBlock block, List<Rect> avoidRects, List<Rect> placed) {
            List<Pt> samples = PathUtils.flatten(path, 12);
            double halfWidth = block.width() / 2.0 + 4.0;
            double halfHeight = block.height() / 2.0 + 2.0;
            double boxWidth = block.width() + 8.0;
            double boxHeight = block.height() + 4.0;
            double bestScore = Double.POSITIVE_INFINITY;
            Rect bestBox = null;
            for (double fraction : LABEL_FRACTIONS) {
                Pt point = PathUtils.pointAtFraction(samples, fraction);
                Pt before = PathUtils.pointAtFraction(samples, Math.max(0.0, fraction - 0.01));
                Pt after = PathUtils.pointAtFraction(samples, Math.min(1.0, fraction + 0.01));
                double tx = after.x() - before.x();
                double ty = after.y() - before.y();
                double len = Math.hypot(tx, ty);
                if (len < 1e-9) {
                    tx = 1.0;
                    ty = 0.0;
                } else {
                    tx /= len;
                    ty /= len;
                }
                double nx = -ty;
                double ny = tx;
                double step = Math.abs(nx) * (halfWidth + 14.0) + Math.abs(ny) * (halfHeight + 12.0);
                for (int m = 0; m <= 6; m++) {
                    int[] signs = m == 0 ? new int[] {0} : new int[] {1, -1};
                    for (int sign : signs) {
                        double offset = sign * m * step;
                        double cx = point.x() + nx * offset;
                        double cy = point.y() + ny * offset;
                        Rect box = new Rect(cx - halfWidth, cy - halfHeight, boxWidth, boxHeight);
                        double score = labelScore(box, avoidRects, placed);
                        if (score < bestScore) {
                            bestScore = score;
                            bestBox = box;
                        }
                    }
                }
            }
            if (bestBox == null || bestScore > 0.0) {
                double y = 0.0;
                for (Rect r : avoidRects) {
                    y = Math.max(y, r.bottom());
                }
                for (Rect r : placed) {
                    y = Math.max(y, r.bottom());
                }
                Rect fallback = new Rect(0.0, y + 12.0, boxWidth, boxHeight);
                if (bestBox == null || labelScore(fallback, avoidRects, placed) < bestScore) {
                    bestBox = fallback;
                }
            }
            return bestBox;
        }

        private double labelScore(Rect box, List<Rect> avoidRects, List<Rect> placed) {
            double score = 0.0;
            for (Rect rect : avoidRects) {
                if (box.intersects(rect.expand(2.0))) {
                    score += 10000.0 + overlapArea(box, rect);
                }
            }
            for (Rect rect : placed) {
                if (box.intersects(rect.expand(1.0))) {
                    score += 5000.0 + overlapArea(box, rect);
                }
            }
            return score;
        }

        private double overlapArea(Rect a, Rect b) {
            double w = Math.min(a.right(), b.right()) - Math.max(a.x(), b.x());
            double h = Math.min(a.bottom(), b.bottom()) - Math.max(a.y(), b.y());
            return w > 0.0 && h > 0.0 ? w * h : 0.0;
        }

        private double[] sideDirection(PortSide side) {
            return switch (side) {
                case LEFT -> new double[] {-1.0, 0.0};
                case RIGHT -> new double[] {1.0, 0.0};
                case TOP -> new double[] {0.0, -1.0};
                case BOTTOM -> new double[] {0.0, 1.0};
            };
        }

        private PathNode arrowNode(Pt tip, double dirX, double dirY, Rgba color) {
            double len = Math.hypot(dirX, dirY);
            if (len < 1e-9) {
                dirX = 1.0;
                dirY = 0.0;
            } else {
                dirX /= len;
                dirY /= len;
            }
            double px = -dirY;
            double py = dirX;
            double baseX = tip.x() - dirX * ARROW_LENGTH;
            double baseY = tip.y() - dirY * ARROW_LENGTH;
            Path path = Path.builder()
                    .moveTo(tip.x(), tip.y())
                    .lineTo(baseX + px * ARROW_HALF_WIDTH, baseY + py * ARROW_HALF_WIDTH)
                    .lineTo(baseX - px * ARROW_HALF_WIDTH, baseY - py * ARROW_HALF_WIDTH)
                    .close()
                    .build();
            return new PathNode(path, Fill.of(color), null);
        }

        private Rgba darken(Rgba c) {
            return new Rgba((int) Math.round(c.r() * 0.72), (int) Math.round(c.g() * 0.72),
                    (int) Math.round(c.b() * 0.72), c.alpha());
        }

        private Rgba mix(Rgba color, Rgba background, double colorRatio) {
            double bgRatio = 1.0 - colorRatio;
            return new Rgba(
                    (int) Math.round(color.r() * colorRatio + background.r() * bgRatio),
                    (int) Math.round(color.g() * colorRatio + background.g() * bgRatio),
                    (int) Math.round(color.b() * colorRatio + background.b() * bgRatio),
                    1.0);
        }
    }
}
