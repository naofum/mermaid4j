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
package io.github.naofum.mermaid4j.internal.block;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Pt;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Block 図のレイアウトとシーン構築。
 */
public final class BlockLayout {

    private static final double GAP = 12.0;
    private static final double LABEL_WRAP = 160.0;
    private static final double LINK_LABEL_WRAP = 160.0;
    private static final double PAD = 10.0;
    private static final double HEADER_X = 10.0;
    private static final double HEADER_Y = 8.0;
    private static final double CONTAINER_RADIUS = 6.0;
    private static final double BOX_STROKE = 1.2;
    private static final double LINK_STROKE = 1.4;
    private static final double STUB = 24.0;
    private static final double ARROW_LENGTH = 9.0;
    private static final double ARROW_HALF_WIDTH = 4.5;
    private static final double LINK_LABEL_PAD_X = 5.0;
    private static final double LINK_LABEL_PAD_Y = 4.0;
    private static final double LINK_LABEL_RADIUS = 3.0;
    private static final double FALLBACK_GAP = 8.0;
    private static final double[] LABEL_T = {0.5, 0.4, 0.6, 0.3, 0.7, 0.2, 0.8, 0.1, 0.9, 0.0, 1.0};

    private BlockLayout() {
    }

    private enum Side {
        TOP,
        BOTTOM,
        LEFT,
        RIGHT
    }

    private static final class RowPlan {
        final List<NodeLayout> items = new ArrayList<>();
        double height;
    }

    private static final class GridPlan {
        final int columns;
        double colWidth;
        double width;
        double height;
        final List<RowPlan> rows = new ArrayList<>();

        GridPlan(int columns) {
            this.columns = columns;
        }
    }

    private static final class NodeLayout {
        final BlockItem item;
        final NodeLayout parent;
        final int order;
        final List<NodeLayout> children = new ArrayList<>();
        Rect rect;
        double naturalWidth;
        double naturalHeight;
        TextBlock labelBlock;
        TextBlock headerBlock;
        GridPlan gridPlan;

        NodeLayout(BlockItem item, NodeLayout parent, int order) {
            this.item = item;
            this.parent = parent;
            this.order = order;
        }
    }

    private record EndpointKey(int nodeOrder, Side side) {
    }

    private static final class EndpointRef {
        final int edgeIndex;
        final boolean source;
        final EdgeLayout edge;

        EndpointRef(int edgeIndex, boolean source, EdgeLayout edge) {
            this.edgeIndex = edgeIndex;
            this.source = source;
            this.edge = edge;
        }
    }

    private static final class EdgeLayout {
        final BlockLink link;
        final NodeLayout source;
        final NodeLayout target;
        final Side sourceSide;
        final Side targetSide;
        double sourceFraction;
        double targetFraction;
        Pt start;
        Pt portEnd;
        Pt c1;
        Pt c2;
        Pt pathEnd;
        double arrowDirX;
        double arrowDirY;

        EdgeLayout(BlockLink link, NodeLayout source, NodeLayout target, Side sourceSide, Side targetSide) {
            this.link = link;
            this.source = source;
            this.target = target;
            this.sourceSide = sourceSide;
            this.targetSide = targetSide;
        }
    }

    private static final class LinkLabelLayout {
        final BlockLink link;
        final TextBlock block;
        final Rect rect;

        LinkLabelLayout(BlockLink link, TextBlock block, Rect rect) {
            this.link = link;
            this.block = block;
            this.rect = rect;
        }
    }

    /**
     * Block 図をレイアウトする。
     */
    public static DiagramLayout layout(BlockModel model, RenderContext ctx) {
        return new Impl(model, ctx).run();
    }

    private static final class Impl {
        private final BlockModel model;
        private final RenderContext ctx;
        private final ThemePalette palette;
        private final TextMeasurer measurer;
        private final List<RenderWarning> warnings;
        private final String fontFamily;
        private final FontSpec baseFont;
        private final FontSpec headerFont;
        private final Fill nodeFill;
        private final Fill nodeTextFill;
        private final Fill clusterFill;
        private final Fill clusterTextFill;
        private final Fill textFill;
        private final Fill edgeLabelFill;
        private final Stroke nodeStroke;
        private final Stroke clusterStroke;
        private final Stroke linkStroke;
        private final Map<String, NodeLayout> byId = new LinkedHashMap<>();
        private final List<NodeLayout> roots = new ArrayList<>();
        private int orderCounter;

        Impl(BlockModel model, RenderContext ctx) {
            this.model = model;
            this.ctx = ctx;
            this.palette = ctx.palette();
            this.measurer = ctx.measurer();
            this.warnings = ctx.warnings();
            this.fontFamily = ctx.config().fontFamily();
            this.baseFont = ctx.baseFont();
            this.headerFont = ctx.baseFont().withBold(true);
            this.nodeFill = Fill.of(palette.nodeFill());
            this.nodeTextFill = Fill.of(palette.nodeText());
            this.clusterFill = Fill.of(palette.clusterFill());
            this.clusterTextFill = Fill.of(palette.clusterText());
            this.textFill = Fill.of(palette.text());
            this.edgeLabelFill = Fill.of(palette.edgeLabelBackground());
            this.nodeStroke = Stroke.of(palette.nodeStroke(), BOX_STROKE);
            this.clusterStroke = Stroke.of(palette.clusterStroke(), BOX_STROKE);
            this.linkStroke = Stroke.of(palette.line(), LINK_STROKE);
        }

        DiagramLayout run() {
            for (BlockItem item : model.items()) {
                roots.add(buildNodes(item, null));
            }
            GridPlan rootPlan = planGrid(roots, model.columns());
            placeGrid(rootPlan, roots, 0.0, 0.0);
            for (NodeLayout root : roots) {
                if (root.item.isComposite()) {
                    placeInner(root);
                }
            }
            List<Rect> blockRects = new ArrayList<>();
            for (NodeLayout root : roots) {
                collectBlockRects(root, blockRects);
            }
            List<EdgeLayout> edges = buildEdges();
            List<SceneNode> scene = new ArrayList<>();
            for (EdgeLayout edge : edges) {
                scene.add(edgeScene(edge));
            }
            for (NodeLayout root : roots) {
                renderNode(scene, root);
            }
            for (LinkLabelLayout label : layoutLinkLabels(edges, blockRects)) {
                scene.add(linkLabelScene(label));
            }
            return SceneOps.normalize(scene);
        }

        private NodeLayout buildNodes(BlockItem item, NodeLayout parent) {
            ctx.checkDeadline();
            NodeLayout node = new NodeLayout(item, parent, orderCounter++);
            if (item.isLeaf()) {
                List<String> lines = LabelNormalizer.normalize(item.label(), item.line(), item.column(), warnings,
                        measurer, baseFont, LABEL_WRAP, true);
                node.labelBlock = TextBlock.measure(measurer, baseFont, lines);
                BlockShapes.Size size = BlockShapes.naturalSize(item.shape(), node.labelBlock);
                node.naturalWidth = size.width();
                node.naturalHeight = size.height();
            } else if (item.isComposite()) {
                for (BlockItem child : item.children()) {
                    node.children.add(buildNodes(child, node));
                }
                node.gridPlan = planGrid(node.children, item.columns());
                if (item.id() != null) {
                    List<String> lines = LabelNormalizer.normalize(item.id(), item.line(), item.column(), warnings,
                            measurer, headerFont, LABEL_WRAP, true);
                    node.headerBlock = TextBlock.measure(measurer, headerFont, lines);
                }
                double headerWidth = node.headerBlock == null ? 0.0 : node.headerBlock.width();
                double headerHeight = node.headerBlock == null ? 0.0 : node.headerBlock.height();
                node.naturalWidth = Math.max(node.gridPlan.width, headerWidth) + 2.0 * PAD;
                node.naturalHeight = node.gridPlan.height + headerHeight + 2.0 * PAD;
            } else {
                node.naturalWidth = 0.0;
                node.naturalHeight = 0.0;
            }
            if (item.id() != null) {
                byId.put(item.id(), node);
            }
            return node;
        }

        private GridPlan planGrid(List<NodeLayout> items, int columns) {
            GridPlan plan = new GridPlan(columns);
            if (columns <= 0 || items.isEmpty()) {
                return plan;
            }
            RowPlan current = null;
            int used = 0;
            for (NodeLayout node : items) {
                ctx.checkDeadline();
                int span = node.item.width();
                if (current != null && used + span > columns) {
                    plan.rows.add(current);
                    current = null;
                    used = 0;
                }
                if (current == null) {
                    current = new RowPlan();
                }
                current.items.add(node);
                used += span;
                if (used == columns) {
                    plan.rows.add(current);
                    current = null;
                    used = 0;
                }
            }
            if (current != null) {
                plan.rows.add(current);
            }
            double colWidth = 0.0;
            for (NodeLayout node : items) {
                if (node.item.isSpace()) {
                    continue;
                }
                int span = node.item.width();
                double need = node.naturalWidth - (span - 1) * GAP;
                double required = Math.ceil(need / span);
                if (required > colWidth) {
                    colWidth = required;
                }
            }
            plan.colWidth = Math.max(0.0, colWidth);
            double totalHeight = 0.0;
            for (int i = 0; i < plan.rows.size(); i++) {
                RowPlan row = plan.rows.get(i);
                double rowHeight = 0.0;
                for (NodeLayout node : row.items) {
                    if (!node.item.isSpace()) {
                        rowHeight = Math.max(rowHeight, node.naturalHeight);
                    }
                }
                row.height = rowHeight;
                totalHeight += rowHeight;
                if (i + 1 < plan.rows.size()) {
                    totalHeight += GAP;
                }
            }
            plan.width = plan.columns > 0 ? plan.columns * plan.colWidth + (plan.columns - 1) * GAP : 0.0;
            plan.height = totalHeight;
            return plan;
        }

        private void placeGrid(GridPlan plan, List<NodeLayout> items, double originX, double originY) {
            double y = originY;
            for (RowPlan row : plan.rows) {
                double x = originX;
                for (NodeLayout node : row.items) {
                    double width = node.item.width() * plan.colWidth + (node.item.width() - 1) * GAP;
                    node.rect = new Rect(x, y, Math.max(0.0, width), row.height);
                    x += width + GAP;
                }
                y += row.height + GAP;
            }
        }

        private void placeInner(NodeLayout composite) {
            GridPlan plan = composite.gridPlan;
            double headerHeight = composite.headerBlock == null ? 0.0 : composite.headerBlock.height();
            double innerX = composite.rect.x() + (composite.rect.width() - plan.width) / 2.0;
            double innerY = composite.rect.y() + PAD + headerHeight;
            placeGrid(plan, composite.children, innerX, innerY);
            for (NodeLayout child : composite.children) {
                if (child.item.isComposite()) {
                    placeInner(child);
                }
            }
        }

        private void collectBlockRects(NodeLayout node, List<Rect> out) {
            if (!node.item.isSpace() && node.rect != null) {
                out.add(node.rect);
            }
            for (NodeLayout child : node.children) {
                collectBlockRects(child, out);
            }
        }

        private void renderNode(List<SceneNode> scene, NodeLayout node) {
            ctx.checkDeadline();
            if (node.item.isSpace()) {
                return;
            }
            if (node.item.isComposite()) {
                List<SceneNode> items = new ArrayList<>();
                items.add(RectNode.rounded(node.rect.x(), node.rect.y(), node.rect.width(), node.rect.height(),
                        CONTAINER_RADIUS, clusterFill, clusterStroke));
                if (node.headerBlock != null) {
                    items.add(TextNode.fromBlock(node.rect.x() + HEADER_X, node.rect.y() + HEADER_Y, Anchor.START,
                            node.headerBlock, headerFont, fontFamily, clusterTextFill));
                }
                scene.add(Group.identified(items));
                for (NodeLayout child : node.children) {
                    renderNode(scene, child);
                }
                return;
            }
            List<SceneNode> items = new ArrayList<>();
            BlockShapes.appendShape(node.rect, node.item.shape(), nodeFill, nodeStroke, items);
            double topY = node.rect.centerY() - node.labelBlock.height() / 2.0;
            items.add(TextNode.fromBlock(node.rect.centerX(), topY, Anchor.MIDDLE, node.labelBlock, baseFont,
                    fontFamily, nodeTextFill));
            scene.add(Group.identified(items));
        }

        private List<EdgeLayout> buildEdges() {
            List<EdgeLayout> edges = new ArrayList<>(model.links().size());
            for (BlockLink link : model.links()) {
                ctx.checkDeadline();
                NodeLayout source = byId.get(link.sourceId());
                NodeLayout target = byId.get(link.targetId());
                Rect sourceRect = source.rect;
                Rect targetRect = target.rect;
                double dx = targetRect.centerX() - sourceRect.centerX();
                double dy = targetRect.centerY() - sourceRect.centerY();
                Side sourceSide;
                Side targetSide;
                if (Math.abs(dx) >= Math.abs(dy)) {
                    if (dx >= 0) {
                        sourceSide = Side.RIGHT;
                        targetSide = Side.LEFT;
                    } else {
                        sourceSide = Side.LEFT;
                        targetSide = Side.RIGHT;
                    }
                } else if (dy >= 0) {
                    sourceSide = Side.BOTTOM;
                    targetSide = Side.TOP;
                } else {
                    sourceSide = Side.TOP;
                    targetSide = Side.BOTTOM;
                }
                edges.add(new EdgeLayout(link, source, target, sourceSide, targetSide));
            }
            Map<EndpointKey, List<EndpointRef>> groups = new LinkedHashMap<>();
            for (int i = 0; i < edges.size(); i++) {
                EdgeLayout edge = edges.get(i);
                groups.computeIfAbsent(new EndpointKey(edge.source.order, edge.sourceSide), key -> new ArrayList<>())
                        .add(new EndpointRef(i, true, edge));
                groups.computeIfAbsent(new EndpointKey(edge.target.order, edge.targetSide), key -> new ArrayList<>())
                        .add(new EndpointRef(i, false, edge));
            }
            for (Map.Entry<EndpointKey, List<EndpointRef>> entry : groups.entrySet()) {
                Side side = entry.getKey().side();
                List<EndpointRef> refs = entry.getValue();
                boolean verticalSide = side == Side.LEFT || side == Side.RIGHT;
                refs.sort((a, b) -> {
                    NodeLayout otherA = a.source ? a.edge.target : a.edge.source;
                    NodeLayout otherB = b.source ? b.edge.target : b.edge.source;
                    double coordA = verticalSide ? otherA.rect.centerY() : otherA.rect.centerX();
                    double coordB = verticalSide ? otherB.rect.centerY() : otherB.rect.centerX();
                    int cmp = Double.compare(coordA, coordB);
                    if (cmp != 0) {
                        return cmp;
                    }
                    cmp = Integer.compare(a.edgeIndex, b.edgeIndex);
                    if (cmp != 0) {
                        return cmp;
                    }
                    if (a.source != b.source) {
                        return a.source ? -1 : 1;
                    }
                    return 0;
                });
                int count = refs.size();
                for (int r = 0; r < count; r++) {
                    double fraction = (r + 1.0) / (count + 1.0);
                    EndpointRef ref = refs.get(r);
                    if (ref.source) {
                        ref.edge.sourceFraction = fraction;
                    } else {
                        ref.edge.targetFraction = fraction;
                    }
                }
            }
            for (EdgeLayout edge : edges) {
                ctx.checkDeadline();
                edge.start = portPoint(edge.source.rect, edge.sourceSide, edge.sourceFraction);
                edge.portEnd = portPoint(edge.target.rect, edge.targetSide, edge.targetFraction);
                edge.c1 = addStub(edge.start, edge.sourceSide);
                edge.c2 = addStub(edge.portEnd, edge.targetSide);
                if (edge.link.kind() == BlockLink.Kind.ARROW) {
                    double vx = edge.portEnd.x() - edge.c2.x();
                    double vy = edge.portEnd.y() - edge.c2.y();
                    double len = Math.hypot(vx, vy);
                    double ux;
                    double uy;
                    if (len < 1e-9) {
                        ux = inwardX(edge.targetSide);
                        uy = inwardY(edge.targetSide);
                    } else {
                        ux = vx / len;
                        uy = vy / len;
                    }
                    edge.arrowDirX = ux;
                    edge.arrowDirY = uy;
                    edge.pathEnd = new Pt(edge.portEnd.x() - ux * ARROW_LENGTH,
                            edge.portEnd.y() - uy * ARROW_LENGTH);
                } else {
                    edge.pathEnd = edge.portEnd;
                }
            }
            return edges;
        }

        private SceneNode edgeScene(EdgeLayout edge) {
            List<SceneNode> nodes = new ArrayList<>();
            Path path = Path.builder()
                    .moveTo(edge.start.x(), edge.start.y())
                    .cubicTo(edge.c1.x(), edge.c1.y(), edge.c2.x(), edge.c2.y(),
                            edge.pathEnd.x(), edge.pathEnd.y())
                    .build();
            nodes.add(new PathNode(path, null, linkStroke));
            if (edge.link.kind() == BlockLink.Kind.ARROW) {
                double ux = edge.arrowDirX;
                double uy = edge.arrowDirY;
                double px = -uy;
                double py = ux;
                Pt base = edge.pathEnd;
                Path.Builder arrow = Path.builder();
                arrow.moveTo(edge.portEnd.x(), edge.portEnd.y());
                arrow.lineTo(base.x() + px * ARROW_HALF_WIDTH, base.y() + py * ARROW_HALF_WIDTH);
                arrow.lineTo(base.x() - px * ARROW_HALF_WIDTH, base.y() - py * ARROW_HALF_WIDTH);
                arrow.close();
                nodes.add(new PathNode(arrow.build(), Fill.of(palette.line()), null));
            }
            return Group.identified(nodes);
        }

        private List<LinkLabelLayout> layoutLinkLabels(List<EdgeLayout> edges, List<Rect> blockRects) {
            List<LinkLabelLayout> result = new ArrayList<>();
            List<Rect> placed = new ArrayList<>();
            double contentBottom = 0.0;
            double contentLeft = 0.0;
            for (Rect rect : blockRects) {
                contentBottom = Math.max(contentBottom, rect.bottom());
                contentLeft = Math.min(contentLeft, rect.x());
            }
            double fallbackY = contentBottom + FALLBACK_GAP;
            for (EdgeLayout edge : edges) {
                ctx.checkDeadline();
                if (edge.link.label() == null) {
                    continue;
                }
                List<String> lines = LabelNormalizer.normalize(edge.link.label(), edge.link.line(),
                        edge.link.column(), warnings, measurer, baseFont, LINK_LABEL_WRAP, true);
                TextBlock block = TextBlock.measure(measurer, baseFont, lines);
                double width = block.width() + 2.0 * LINK_LABEL_PAD_X;
                double height = block.height() + 2.0 * LINK_LABEL_PAD_Y;
                Rect rect = findLinkLabelRect(edge, width, height, blockRects, placed);
                if (rect == null) {
                    while (true) {
                        Rect candidate = new Rect(contentLeft, fallbackY, width, height);
                        if (isFree(candidate, blockRects, placed)) {
                            rect = candidate;
                            fallbackY += height + FALLBACK_GAP;
                            break;
                        }
                        fallbackY += height + FALLBACK_GAP;
                    }
                }
                placed.add(rect);
                result.add(new LinkLabelLayout(edge.link, block, rect));
            }
            return result;
        }

        private Rect findLinkLabelRect(EdgeLayout edge, double width, double height, List<Rect> blockRects,
                                       List<Rect> placed) {
            double step = height / 2.0 + FALLBACK_GAP;
            for (double t : LABEL_T) {
                Pt point = bezier(edge.start, edge.c1, edge.c2, edge.pathEnd, t);
                double[] tangent = bezierTangent(edge.start, edge.c1, edge.c2, edge.pathEnd, t);
                double tx = tangent[0];
                double ty = tangent[1];
                double len = Math.hypot(tx, ty);
                if (len < 1e-9) {
                    tx = edge.pathEnd.x() - edge.start.x();
                    ty = edge.pathEnd.y() - edge.start.y();
                    len = Math.hypot(tx, ty);
                    if (len < 1e-9) {
                        tx = 1.0;
                        ty = 0.0;
                        len = 1.0;
                    }
                }
                double nx = -ty / len;
                double ny = tx / len;
                for (int k = 0; k <= 8; k++) {
                    int magnitude = (k + 1) / 2;
                    int sign = k == 0 ? 0 : (k % 2 == 1 ? 1 : -1);
                    double offset = sign * magnitude * step;
                    double cx = point.x() + nx * offset;
                    double cy = point.y() + ny * offset;
                    Rect candidate = Rect.centered(cx, cy, width, height);
                    if (isFree(candidate, blockRects, placed)) {
                        return candidate;
                    }
                }
            }
            return null;
        }

        private boolean isFree(Rect candidate, List<Rect> blockRects, List<Rect> placed) {
            for (Rect block : blockRects) {
                if (candidate.intersects(block)) {
                    return false;
                }
            }
            for (Rect label : placed) {
                if (candidate.intersects(label)) {
                    return false;
                }
            }
            return true;
        }

        private SceneNode linkLabelScene(LinkLabelLayout label) {
            List<SceneNode> nodes = new ArrayList<>();
            nodes.add(RectNode.rounded(label.rect.x(), label.rect.y(), label.rect.width(), label.rect.height(),
                    LINK_LABEL_RADIUS, edgeLabelFill, null));
            nodes.add(TextNode.fromBlock(label.rect.x() + LINK_LABEL_PAD_X, label.rect.y() + LINK_LABEL_PAD_Y,
                    Anchor.START, label.block, baseFont, fontFamily, textFill));
            return Group.identified(nodes);
        }

        private Pt portPoint(Rect rect, Side side, double fraction) {
            return switch (side) {
                case TOP -> new Pt(rect.x() + rect.width() * fraction, rect.y());
                case BOTTOM -> new Pt(rect.x() + rect.width() * fraction, rect.bottom());
                case LEFT -> new Pt(rect.x(), rect.y() + rect.height() * fraction);
                case RIGHT -> new Pt(rect.right(), rect.y() + rect.height() * fraction);
            };
        }

        private Pt addStub(Pt point, Side side) {
            return switch (side) {
                case TOP -> new Pt(point.x(), point.y() - STUB);
                case BOTTOM -> new Pt(point.x(), point.y() + STUB);
                case LEFT -> new Pt(point.x() - STUB, point.y());
                case RIGHT -> new Pt(point.x() + STUB, point.y());
            };
        }

        private double inwardX(Side side) {
            return switch (side) {
                case LEFT -> 1.0;
                case RIGHT -> -1.0;
                case TOP, BOTTOM -> 0.0;
            };
        }

        private double inwardY(Side side) {
            return switch (side) {
                case TOP -> 1.0;
                case BOTTOM -> -1.0;
                case LEFT, RIGHT -> 0.0;
            };
        }
    }

    private static Pt bezier(Pt p0, Pt p1, Pt p2, Pt p3, double t) {
        double u = 1.0 - t;
        double b0 = u * u * u;
        double b1 = 3.0 * u * u * t;
        double b2 = 3.0 * u * t * t;
        double b3 = t * t * t;
        return new Pt(b0 * p0.x() + b1 * p1.x() + b2 * p2.x() + b3 * p3.x(),
                b0 * p0.y() + b1 * p1.y() + b2 * p2.y() + b3 * p3.y());
    }

    private static double[] bezierTangent(Pt p0, Pt p1, Pt p2, Pt p3, double t) {
        double u = 1.0 - t;
        double x = 3.0 * u * u * (p1.x() - p0.x()) + 6.0 * u * t * (p2.x() - p1.x())
                + 3.0 * t * t * (p3.x() - p2.x());
        double y = 3.0 * u * u * (p1.y() - p0.y()) + 6.0 * u * t * (p2.y() - p1.y())
                + 3.0 * t * t * (p3.y() - p2.y());
        return new double[] {x, y};
    }
}
