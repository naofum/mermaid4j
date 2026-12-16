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
package io.github.naofum.mermaid4j.internal.flowchart;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.PathUtils;
import io.github.naofum.mermaid4j.internal.geom.Pt;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.layout.LayeredLayout;
import io.github.naofum.mermaid4j.internal.layout.LayoutDirection;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.EllipseNode;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.LineCap;
import io.github.naofum.mermaid4j.internal.scene.LineJoin;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneBounds;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * フローチャートのレイアウトとシーン構築。
 */
public final class FlowchartLayout {

    private static final double CLUSTER_PAD_X = 14.0;
    private static final double CLUSTER_BOTTOM_PAD = 12.0;
    private static final double CLUSTER_TITLE_TOP = 4.0;
    private static final double CLUSTER_TITLE_GAP = 6.0;
    private static final double[] LABEL_FRACTIONS = {0.5, 0.4, 0.6, 0.3, 0.7, 0.2, 0.8};
    private static final double ARROW_LENGTH = 9.0;
    private static final double ARROW_HALF_WIDTH = 4.2;
    private static final double CIRCLE_RADIUS = 4.5;
    private static final double CROSS_ARM = 4.5;
    private static final double CROSS_BACKOFF = 5.0;

    private final FlowchartModel model;
    private final RenderContext ctx;
    private final RenderConfig config;
    private final ThemePalette palette;
    private final TextMeasurer measurer;
    private final List<RenderWarning> warnings;
    private final Direction direction;
    private final Curve curve;
    private final String fontFamily;
    private final Map<String, NodeInfo> nodeInfos = new LinkedHashMap<>();
    private final Map<String, ClusterInfo> clusterInfos = new LinkedHashMap<>();
    private final Map<String, String> nodeToCluster = new HashMap<>();

    private FlowchartLayout(FlowchartModel model, RenderContext ctx) {
        this.model = model;
        this.ctx = ctx;
        this.config = ctx.config();
        this.palette = ctx.palette();
        this.measurer = ctx.measurer();
        this.warnings = ctx.warnings();
        this.direction = model.direction();
        this.curve = config.curve();
        this.fontFamily = config.fontFamily();
    }

    public static DiagramLayout layout(FlowchartModel model, RenderContext ctx) {
        return new FlowchartLayout(model, ctx).run();
    }

    private DiagramLayout run() {
        buildNodeInfos();
        buildClusters();
        List<PlainNode> topNodes = new ArrayList<>();
        for (NodeInfo info : nodeInfos.values()) {
            if (!nodeToCluster.containsKey(info.node.id())) {
                topNodes.add(new PlainNode(info.node.id(), info.width, info.height, info.shape, info, null));
            }
        }
        for (ClusterInfo cluster : clusterInfos.values()) {
            topNodes.add(new PlainNode(cluster.id, cluster.boxWidth, cluster.boxHeight, Shape.RECT, null, cluster));
        }
        List<PlainEdge> topEdges = new ArrayList<>();
        for (FlowEdge edge : model.edges()) {
            String cf = nodeToCluster.get(edge.from());
            String ct = nodeToCluster.get(edge.to());
            if (cf != null && cf.equals(ct)) {
                continue; // クラスタ内部のエッジは内部レイアウトで描画済み
            }
            String fromId = cf != null ? cf : edge.from();
            String toId = ct != null ? ct : edge.to();
            topEdges.add(new PlainEdge(edge.index(), fromId, toId, edge, FlowStyleResolver.edge(model, edge, ctx),
                    cf != null, ct != null));
        }
        RenderedGraph top = renderGraph(topNodes, topEdges);
        return top.layout;
    }

    private void buildNodeInfos() {
        for (FlowNode node : model.nodes()) {
            ctx.checkDeadline();
            NodeVisual visual = FlowStyleResolver.node(model, node, ctx);
            List<String> lines = LabelNormalizer.normalize(node.label(), node.line(), node.column(), warnings,
                    measurer, visual.font(), config.wrappingWidth());
            TextBlock block = TextBlock.measure(measurer, visual.font(), lines);
            ShapeGeometry.Size size = ShapeGeometry.size(node.shape(), block);
            nodeInfos.put(node.id(), new NodeInfo(node, visual, node.shape(), lines, block, size.width(), size.height()));
        }
    }

    private void buildClusters() {
        Map<String, List<NodeInfo>> members = new LinkedHashMap<>();
        for (NodeInfo info : nodeInfos.values()) {
            String sg = info.node.subgraphId();
            if (sg != null) {
                members.computeIfAbsent(sg, k -> new ArrayList<>()).add(info);
            }
        }
        for (FlowSubgraph sg : model.subgraphs()) {
            List<NodeInfo> list = members.getOrDefault(sg.id(), List.of());
            if (list.isEmpty()) {
                warnings.add(new RenderWarning(WarningCodes.DIRECTIVE_IGNORED, sg.line(), sg.column(),
                        "Subgraph has no nodes and is not drawn: " + sg.id()));
                continue;
            }
            FontSpec titleFont = new FontSpec(config.fontSize(), true, false);
            List<String> titleLines = LabelNormalizer.normalize(sg.title(), sg.line(), sg.column(), warnings,
                    measurer, titleFont, 0);
            TextBlock titleBlock = TextBlock.measure(measurer, titleFont, titleLines);
            Set<String> memberIds = new HashSet<>();
            for (NodeInfo ni : list) {
                memberIds.add(ni.node.id());
            }
            List<PlainNode> innerNodes = new ArrayList<>();
            for (NodeInfo ni : list) {
                innerNodes.add(new PlainNode(ni.node.id(), ni.width, ni.height, ni.shape, ni, null));
            }
            List<PlainEdge> innerEdges = new ArrayList<>();
            for (FlowEdge edge : model.edges()) {
                if (memberIds.contains(edge.from()) && memberIds.contains(edge.to())) {
                    innerEdges.add(new PlainEdge(edge.index(), edge.from(), edge.to(), edge, FlowStyleResolver.edge(model, edge, ctx),
                            false, false));
                }
            }
            RenderedGraph inner = renderGraph(innerNodes, innerEdges);
            ClusterInfo info = new ClusterInfo();
            info.subgraph = sg;
            info.id = sg.id();
            info.titleBlock = titleBlock;
            info.titleFont = titleFont;
            info.titleBand = CLUSTER_TITLE_TOP + titleBlock.height() + CLUSTER_TITLE_GAP;
            info.contentLayout = inner.layout;
            info.memberLocalRects = inner.rects;
            info.boxWidth = Math.max(inner.layout.width() + 2 * CLUSTER_PAD_X, titleBlock.width() + 2 * CLUSTER_PAD_X);
            info.boxHeight = info.titleBand + inner.layout.height() + CLUSTER_BOTTOM_PAD;
            clusterInfos.put(info.id, info);
            for (NodeInfo ni : list) {
                nodeToCluster.put(ni.node.id(), info.id);
            }
        }
    }

    private LayoutDirection layoutDirection() {
        return switch (direction) {
            case TB -> LayoutDirection.TB;
            case BT -> LayoutDirection.BT;
            case LR -> LayoutDirection.LR;
            case RL -> LayoutDirection.RL;
        };
    }

    private RenderedGraph renderGraph(List<PlainNode> nodes, List<PlainEdge> edges) {
        ctx.checkDeadline();
        Map<String, PlainNode> nodeById = new LinkedHashMap<>();
        List<LayeredLayout.LNode> lnodes = new ArrayList<>();
        for (PlainNode n : nodes) {
            nodeById.put(n.id, n);
            lnodes.add(new LayeredLayout.LNode(n.id, n.width, n.height));
        }
        List<LayeredLayout.LEdge> ledges = new ArrayList<>();
        for (PlainEdge e : edges) {
            ledges.add(new LayeredLayout.LEdge(e.index, e.fromId, e.toId));
        }
        LayoutDirection ld = layoutDirection();
        LayeredLayout.Result layout = LayeredLayout.layout(lnodes, ledges, ld, ctx);
        Map<String, Rect> rects = new LinkedHashMap<>(layout.rects());

        // ポート割当
        Map<PortKey, List<PortRequest>> requests = new LinkedHashMap<>();
        for (PlainEdge e : edges) {
            if (e.fromId.equals(e.toId)) {
                continue;
            }
            LayeredLayout.EdgePath info = layout.edges().get(e.index);
            boolean forward = info != null && info.forward();
            Side outSide = flowSide(forward);
            Side inSide = outSide.opposite();
            Rect fromRect = rects.get(e.fromId);
            Rect toRect = rects.get(e.toId);
            PlainNode fromNode = nodeById.get(e.fromId);
            PlainNode toNode = nodeById.get(e.toId);
            if (fromRect == null || toRect == null || fromNode == null || toNode == null) {
                continue;
            }
            boolean horizontal = outSide == Side.LEFT || outSide == Side.RIGHT;
            double fromOther = horizontal ? toRect.centerY() : toRect.centerX();
            double toOther = horizontal ? fromRect.centerY() : fromRect.centerX();
            requests.computeIfAbsent(new PortKey(e.fromId, outSide), k -> new ArrayList<>())
                    .add(new PortRequest(e.index, true, fromOther, e.index * 2));
            requests.computeIfAbsent(new PortKey(e.toId, inSide), k -> new ArrayList<>())
                    .add(new PortRequest(e.index, false, toOther, e.index * 2 + 1));
        }
        Map<Integer, Pt> sourcePorts = new HashMap<>();
        Map<Integer, Pt> targetPorts = new HashMap<>();
        for (Map.Entry<PortKey, List<PortRequest>> entry : requests.entrySet()) {
            List<PortRequest> list = entry.getValue();
            list.sort(Comparator.comparingDouble(PortRequest::otherCoord).thenComparingInt(PortRequest::tie));
            PlainNode node = nodeById.get(entry.getKey().nodeId);
            Rect r = rects.get(entry.getKey().nodeId);
            int count = list.size();
            for (int i = 0; i < count; i++) {
                PortRequest req = list.get(i);
                double fraction = (i + 1.0) / (count + 1.0);
                Pt p = ShapeGeometry.port(r, node.portShape, entry.getKey().side, fraction);
                if (req.source) {
                    sourcePorts.put(req.edgeIndex, p);
                } else {
                    targetPorts.put(req.edgeIndex, p);
                }
            }
        }

        // クラスタ配置
        Map<String, Placement> placements = new HashMap<>();
        for (PlainNode n : nodes) {
            if (n.cluster != null) {
                Rect r = rects.get(n.id);
                Placement p = new Placement();
                p.cluster = n.cluster;
                p.box = r;
                p.offsetX = r.x() + (r.width() - n.cluster.contentLayout.width()) / 2.0;
                p.offsetY = r.y() + n.cluster.titleBand;
                p.memberRects = new HashMap<>();
                for (Map.Entry<String, Rect> me : n.cluster.memberLocalRects.entrySet()) {
                    p.memberRects.put(me.getKey(), me.getValue().translate(p.offsetX, p.offsetY));
                }
                placements.put(n.id, p);
            }
        }

        List<SceneNode> clusterVisuals = new ArrayList<>();
        List<SceneNode> freeVisuals = new ArrayList<>();
        List<SceneNode> edgeGroups = new ArrayList<>();
        List<SceneNode> labelGroups = new ArrayList<>();
        List<Rect> placedLabels = new ArrayList<>();
        Map<String, Integer> selfLoopCounts = new HashMap<>();

        for (PlainNode n : nodes) {
            Rect r = rects.get(n.id);
            if (n.cluster != null) {
                clusterVisuals.add(renderCluster(n.cluster, r, placements.get(n.id)));
            } else {
                NodeInfo info = n.real;
                freeVisuals.add(ShapeGeometry.render(r, info.shape, info.labelBlock, info.visual.font(),
                        info.visual, fontFamily));
            }
        }

        for (PlainEdge e : edges) {
            ctx.checkDeadline();
            if (e.visual.invisible()) {
                continue;
            }
            if (e.fromId.equals(e.toId)) {
                renderSelfLoop(e, nodeById, rects, selfLoopCounts, edgeGroups, labelGroups, placedLabels);
                continue;
            }
            LayeredLayout.EdgePath info = layout.edges().get(e.index);
            List<Pt> waypoints = new ArrayList<>();
            Pt sp = sourcePorts.get(e.index);
            Pt tp = targetPorts.get(e.index);
            if (sp == null || tp == null) {
                continue;
            }
            waypoints.add(sp);
            if (info != null) {
                waypoints.addAll(info.vias());
            }
            waypoints.add(tp);
            Path rawPath = buildPath(waypoints);
            EdgeVisual visual = e.visual;
            boolean drawStart = !e.fromCluster && visual.style().start() != Marker.NONE;
            boolean drawEnd = !e.toCluster && visual.style().end() != Marker.NONE;
            double startBackoff = drawStart ? markerBackoff(visual.style().start()) : 0.0;
            double endBackoff = drawEnd ? markerBackoff(visual.style().end()) : 0.0;
            Path strokePath = rawPath;
            if (endBackoff > 0) {
                strokePath = PathUtils.trimEnd(strokePath, endBackoff);
            }
            if (startBackoff > 0) {
                strokePath = PathUtils.trimStart(strokePath, startBackoff);
            }
            List<SceneNode> group = new ArrayList<>();
            // 始点クラスタの内部コネクタ
            if (e.fromCluster) {
                List<SceneNode> connector = renderConnectorForCluster(e, true, placements, rects, sp, visual,
                        nodeById);
                group.addAll(connector);
            }
            group.add(new PathNode(strokePath, null, visual.stroke()));
            if (drawStart) {
                double[] startTravel = PathUtils.tangentAtStart(rawPath);
                group.addAll(markerNodes(sp, -startTravel[0], -startTravel[1], visual.style().start(), visual));
            }
            if (drawEnd) {
                double[] endTravel = PathUtils.tangentAtEnd(rawPath);
                group.addAll(markerNodes(tp, endTravel[0], endTravel[1], visual.style().end(), visual));
            }
            // 終点クラスタの内部コネクタ
            if (e.toCluster) {
                List<SceneNode> connector = renderConnectorForCluster(e, false, placements, rects, tp, visual,
                        nodeById);
                group.addAll(connector);
            }
            if (!group.isEmpty()) {
                edgeGroups.add(Group.identified(group));
            }
            // ラベル
            if (e.original.label() != null) {
                List<String> lines = LabelNormalizer.normalize(e.original.label(), e.original.line(),
                        e.original.column(), warnings, measurer, visual.labelFont(), 0);
                boolean hasText = lines.stream().anyMatch(s -> !s.isEmpty());
                if (hasText) {
                    TextBlock block = TextBlock.measure(measurer, visual.labelFont(), lines);
                    List<Rect> avoid = new ArrayList<>(rects.values());
                    SceneNode labelNode = placeEdgeLabel(rawPath, block, visual, avoid, placedLabels,
                            labelGroups);
                    // labelGroups へ追加済み
                }
            }
        }

        List<SceneNode> all = new ArrayList<>();
        all.addAll(clusterVisuals);
        all.addAll(freeVisuals);
        all.addAll(edgeGroups);
        all.addAll(labelGroups);
        SceneBounds.Bounds b = SceneBounds.ofAll(all);
        double dx = -b.minX();
        double dy = -b.minY();
        List<SceneNode> shifted = new ArrayList<>(all.size());
        for (SceneNode n : all) {
            shifted.add(SceneOps.translate(n, dx, dy));
        }
        double width = Math.max(1.0, Math.ceil(b.width() * 100.0) / 100.0);
        double height = Math.max(1.0, Math.ceil(b.height() * 100.0) / 100.0);
        Map<String, Rect> shiftedRects = new LinkedHashMap<>();
        for (Map.Entry<String, Rect> e : rects.entrySet()) {
            shiftedRects.put(e.getKey(), e.getValue().translate(dx, dy));
        }
        return new RenderedGraph(new DiagramLayout(width, height, shifted), shiftedRects);
    }

    private List<SceneNode> renderConnectorForCluster(PlainEdge e, boolean sourceSide, Map<String, Placement> placements,
                                                      Map<String, Rect> rects, Pt clusterBoundary, EdgeVisual visual,
                                                      Map<String, PlainNode> nodeById) {
        String clusterId = sourceSide ? e.fromId : e.toId;
        String memberId = sourceSide ? e.original.from() : e.original.to();
        Placement placement = placements.get(clusterId);
        NodeInfo info = nodeInfos.get(memberId);
        if (placement == null || info == null) {
            return List.of();
        }
        Rect memberRect = placement.memberRects.get(memberId);
        if (memberRect == null) {
            return List.of();
        }
        Side side = chooseSide(memberRect, clusterBoundary);
        Pt memberPort = ShapeGeometry.port(memberRect, info.shape, side, 0.5);
        Marker marker = sourceSide ? visual.style().start() : visual.style().end();
        if (sourceSide) {
            return renderConnector(memberPort, clusterBoundary, true, marker, visual);
        }
        return renderConnector(clusterBoundary, memberPort, false, marker, visual);
    }

    private List<SceneNode> renderConnector(Pt from, Pt to, boolean markerAtFrom, Marker marker, EdgeVisual visual) {
        Path raw = buildPath(List.of(from, to));
        List<SceneNode> nodes = new ArrayList<>();
        Path strokePath = raw;
        if (marker != Marker.NONE) {
            double backoff = markerBackoff(marker);
            if (markerAtFrom) {
                strokePath = backoff > 0 ? PathUtils.trimStart(raw, backoff) : raw;
            } else {
                strokePath = backoff > 0 ? PathUtils.trimEnd(raw, backoff) : raw;
            }
        }
        nodes.add(new PathNode(strokePath, null, visual.stroke()));
        if (marker != Marker.NONE) {
            if (markerAtFrom) {
                double[] t = PathUtils.tangentAtStart(raw);
                nodes.addAll(markerNodes(from, -t[0], -t[1], marker, visual));
            } else {
                double[] t = PathUtils.tangentAtEnd(raw);
                nodes.addAll(markerNodes(to, t[0], t[1], marker, visual));
            }
        }
        return nodes;
    }

    private Side chooseSide(Rect memberRect, Pt boundaryPoint) {
        if (direction.horizontal()) {
            return boundaryPoint.x() < memberRect.centerX() ? Side.LEFT : Side.RIGHT;
        }
        return boundaryPoint.y() < memberRect.centerY() ? Side.TOP : Side.BOTTOM;
    }

    private Side flowSide(boolean forward) {
        return switch (direction) {
            case TB -> forward ? Side.BOTTOM : Side.TOP;
            case BT -> forward ? Side.TOP : Side.BOTTOM;
            case LR -> forward ? Side.RIGHT : Side.LEFT;
            case RL -> forward ? Side.LEFT : Side.RIGHT;
        };
    }

    private SceneNode renderCluster(ClusterInfo cluster, Rect rect, Placement placement) {
        List<SceneNode> items = new ArrayList<>();
        Fill fill = Fill.of(palette.clusterFill());
        Stroke stroke = new Stroke(palette.clusterStroke(), 1.0, 1.2, List.of(), LineCap.ROUND, LineJoin.ROUND);
        items.add(RectNode.rounded(rect.x(), rect.y(), rect.width(), rect.height(), 8.0, fill, stroke));
        TextNode title = TextNode.fromBlock(rect.x() + CLUSTER_PAD_X, rect.y() + CLUSTER_TITLE_TOP, Anchor.START,
                cluster.titleBlock, cluster.titleFont, fontFamily, Fill.of(palette.clusterText()));
        items.add(title);
        for (SceneNode n : cluster.contentLayout.nodes()) {
            items.add(SceneOps.translate(n, placement.offsetX, placement.offsetY));
        }
        return Group.identified(items);
    }

    /**
     * エッジラベルを配置し、labelGroups に追加する。
     */
    private SceneNode placeEdgeLabel(Path path, TextBlock block, EdgeVisual visual, List<Rect> nodeRects,
                                     List<Rect> placedLabels, List<SceneNode> labelGroups) {
        double padX = 4.0;
        double padY = 2.0;
        List<Pt> samples = PathUtils.flatten(path, 12);
        double bestScore = Double.POSITIVE_INFINITY;
        Rect bestBox = null;
        for (double f : LABEL_FRACTIONS) {
            Pt p = PathUtils.pointAtFraction(samples, f);
            Rect box = new Rect(p.x() - block.width() / 2.0 - padX, p.y() - block.height() / 2.0 - padY,
                    block.width() + 2 * padX, block.height() + 2 * padY);
            double score = 0;
            for (Rect nr : nodeRects) {
                if (box.intersects(nr.expand(2.0))) {
                    score += 10000 + overlapArea(box, nr);
                }
            }
            for (Rect lr : placedLabels) {
                if (box.intersects(lr.expand(1.0))) {
                    score += 5000 + overlapArea(box, lr);
                }
            }
            if (score < bestScore) {
                bestScore = score;
                bestBox = box;
            }
        }
        if (bestBox == null) {
            Pt p = PathUtils.pointAtFraction(samples, 0.5);
            bestBox = new Rect(p.x() - block.width() / 2.0, p.y() - block.height() / 2.0, block.width(), block.height());
        }
        placedLabels.add(bestBox);
        List<SceneNode> items = new ArrayList<>();
        items.add(RectNode.rounded(bestBox.x(), bestBox.y(), bestBox.width(), bestBox.height(), 3.0,
                visual.labelBackground(), null));
        TextNode text = TextNode.fromBlock(bestBox.centerX(), bestBox.centerY() - block.height() / 2.0,
                Anchor.MIDDLE, block, visual.labelFont(), fontFamily, visual.textFill());
        items.add(text);
        Group g = Group.identified(items);
        labelGroups.add(g);
        return g;
    }

    private static double overlapArea(Rect a, Rect b) {
        double w = Math.min(a.right(), b.right()) - Math.max(a.x(), b.x());
        double h = Math.min(a.bottom(), b.bottom()) - Math.max(a.y(), b.y());
        return w > 0 && h > 0 ? w * h : 0.0;
    }

    private void renderSelfLoop(PlainEdge e, Map<String, PlainNode> nodeById, Map<String, Rect> rects,
                                Map<String, Integer> selfLoopCounts, List<SceneNode> edgeGroups,
                                List<SceneNode> labelGroups, List<Rect> placedLabels) {
        PlainNode node = nodeById.get(e.fromId);
        if (node == null || node.cluster != null) {
            return;
        }
        Rect r = rects.get(e.fromId);
        int k = selfLoopCounts.merge(e.fromId, 1, Integer::sum) - 1;
        EdgeVisual visual = e.visual;
        Shape shape = node.real.shape;
        Path raw;
        Pt labelCenter;
        boolean horizontal = direction.horizontal();
        double extension = 30.0 + 18.0 * k;
        if (!horizontal) {
            Pt start = ShapeGeometry.port(r, shape, Side.RIGHT, 0.32);
            Pt end = ShapeGeometry.port(r, shape, Side.RIGHT, 0.68);
            double ex = r.right() + extension;
            raw = Path.builder().moveTo(start.x(), start.y())
                    .cubicTo(ex, start.y() - 4.0, ex, end.y() + 4.0, end.x(), end.y()).build();
            labelCenter = new Pt(ex + 6.0, r.centerY());
        } else {
            Pt start = ShapeGeometry.port(r, shape, Side.BOTTOM, 0.32);
            Pt end = ShapeGeometry.port(r, shape, Side.BOTTOM, 0.68);
            double ey = r.bottom() + extension;
            raw = Path.builder().moveTo(start.x(), start.y())
                    .cubicTo(start.x() - 4.0, ey, end.x() + 4.0, ey, end.x(), end.y()).build();
            labelCenter = new Pt(r.centerX(), ey + 6.0);
        }
        Pt start = startPoint(raw);
        Pt end = endPoint(raw);
        boolean drawStart = visual.style().start() != Marker.NONE;
        boolean drawEnd = visual.style().end() != Marker.NONE;
        Path strokePath = raw;
        if (drawEnd) {
            double bo = markerBackoff(visual.style().end());
            if (bo > 0) {
                strokePath = PathUtils.trimEnd(strokePath, bo);
            }
        }
        if (drawStart) {
            double bo = markerBackoff(visual.style().start());
            if (bo > 0) {
                strokePath = PathUtils.trimStart(strokePath, bo);
            }
        }
        List<SceneNode> group = new ArrayList<>();
        group.add(new PathNode(strokePath, null, visual.stroke()));
        if (drawStart) {
            double[] t = PathUtils.tangentAtStart(raw);
            group.addAll(markerNodes(start, -t[0], -t[1], visual.style().start(), visual));
        }
        if (drawEnd) {
            double[] t = PathUtils.tangentAtEnd(raw);
            group.addAll(markerNodes(end, t[0], t[1], visual.style().end(), visual));
        }
        edgeGroups.add(Group.identified(group));
        if (e.original.label() != null) {
            List<String> lines = LabelNormalizer.normalize(e.original.label(), e.original.line(), e.original.column(),
                    warnings, measurer, visual.labelFont(), 0);
            if (lines.stream().anyMatch(s -> !s.isEmpty())) {
                TextBlock block = TextBlock.measure(measurer, visual.labelFont(), lines);
                double padX = 4.0;
                double padY = 2.0;
                Rect box;
                TextNode labelText;
                if (!horizontal) {
                    // ループの右側に左揃えで置く
                    box = new Rect(labelCenter.x() - padX, labelCenter.y() - block.height() / 2.0 - padY,
                            block.width() + 2 * padX, block.height() + 2 * padY);
                    labelText = TextNode.fromBlock(labelCenter.x(), labelCenter.y() - block.height() / 2.0,
                            Anchor.START, block, visual.labelFont(), fontFamily, visual.textFill());
                } else {
                    // ループの下に中央揃えで置く
                    box = new Rect(labelCenter.x() - block.width() / 2.0 - padX, labelCenter.y() - padY,
                            block.width() + 2 * padX, block.height() + 2 * padY);
                    labelText = TextNode.fromBlock(labelCenter.x(), labelCenter.y(), Anchor.MIDDLE,
                            block, visual.labelFont(), fontFamily, visual.textFill());
                }
                placedLabels.add(box);
                List<SceneNode> items = new ArrayList<>();
                items.add(RectNode.rounded(box.x(), box.y(), box.width(), box.height(), 3.0, visual.labelBackground(), null));
                items.add(labelText);
                labelGroups.add(Group.identified(items));
            }
        }
    }

    private static Pt startPoint(Path path) {
        for (Path.Segment s : path.segments()) {
            if (s instanceof Path.MoveTo m) {
                return new Pt(m.x(), m.y());
            }
        }
        return new Pt(0, 0);
    }

    private static Pt endPoint(Path path) {
        Pt last = new Pt(0, 0);
        for (Path.Segment s : path.segments()) {
            if (s instanceof Path.MoveTo m) {
                last = new Pt(m.x(), m.y());
            } else if (s instanceof Path.LineTo l) {
                last = new Pt(l.x(), l.y());
            } else if (s instanceof Path.QuadTo q) {
                last = new Pt(q.x(), q.y());
            } else if (s instanceof Path.CubicTo c) {
                last = new Pt(c.x(), c.y());
            }
        }
        return last;
    }

    private double markerBackoff(Marker marker) {
        return switch (marker) {
            case CIRCLE -> CIRCLE_RADIUS + 0.1;
            case CROSS -> CROSS_BACKOFF;
            case ARROW, NONE -> 0.0;
        };
    }

    /**
     * 端点の印を描く。dirInto は印の先端が向く方向（ノードの内側へ向かう単位ベクトル）。
     */
    private List<SceneNode> markerNodes(Pt tip, double dirX, double dirY, Marker marker, EdgeVisual visual) {
        List<SceneNode> nodes = new ArrayList<>();
        if (marker == Marker.NONE) {
            return nodes;
        }
        double len = Math.hypot(dirX, dirY);
        if (len < 1e-9) {
            dirX = 0;
            dirY = 1;
        } else {
            dirX /= len;
            dirY /= len;
        }
        double px = -dirY;
        double py = dirX;
        double[] dash = new double[0];
        Stroke markerStroke = new Stroke(visual.stroke().color(), visual.stroke().opacity(),
                Math.max(1.5, visual.stroke().width()), List.of(), LineCap.ROUND, LineJoin.ROUND);
        switch (marker) {
            case ARROW -> {
                Pt base = new Pt(tip.x() - dirX * ARROW_LENGTH, tip.y() - dirY * ARROW_LENGTH);
                Path.Builder b = Path.builder();
                b.moveTo(tip.x(), tip.y());
                b.lineTo(base.x() + px * ARROW_HALF_WIDTH, base.y() + py * ARROW_HALF_WIDTH);
                b.lineTo(base.x() - px * ARROW_HALF_WIDTH, base.y() - py * ARROW_HALF_WIDTH);
                b.close();
                nodes.add(new PathNode(b.build(), visual.markerFill(), null));
            }
            case CIRCLE -> {
                Pt c = new Pt(tip.x() - dirX * CIRCLE_RADIUS, tip.y() - dirY * CIRCLE_RADIUS);
                nodes.add(new EllipseNode(c.x(), c.y(), CIRCLE_RADIUS, CIRCLE_RADIUS, null, markerStroke));
            }
            case CROSS -> {
                Pt c = new Pt(tip.x() - dirX * CROSS_BACKOFF, tip.y() - dirY * CROSS_BACKOFF);
                double inv = 1.0 / Math.sqrt(2.0);
                double ax = (dirX + px) * inv * CROSS_ARM;
                double ay = (dirY + py) * inv * CROSS_ARM;
                double bx = (dirX - px) * inv * CROSS_ARM;
                double by = (dirY - py) * inv * CROSS_ARM;
                Path.Builder b = Path.builder();
                b.moveTo(c.x() - ax, c.y() - ay).lineTo(c.x() + ax, c.y() + ay);
                b.moveTo(c.x() - bx, c.y() - by).lineTo(c.x() + bx, c.y() + by);
                nodes.add(new PathNode(b.build(), null, markerStroke));
            }
            default -> {
            }
        }
        return nodes;
    }

    /**
     * 経路点から曲線設定に応じたパスを作る。
     */
    private Path buildPath(List<Pt> pts) {
        Path.Builder b = Path.builder();
        Pt first = pts.get(0);
        b.moveTo(first.x(), first.y());
        if (pts.size() < 2) {
            return b.build();
        }
        switch (curve) {
            case LINEAR -> {
                for (int i = 1; i < pts.size(); i++) {
                    b.lineTo(pts.get(i).x(), pts.get(i).y());
                }
            }
            case BASIS -> {
                int n = pts.size();
                for (int i = 0; i + 1 < n; i++) {
                    Pt p0 = pts.get(i);
                    Pt p1 = pts.get(i + 1);
                    Pt prev = i == 0 ? p0 : pts.get(i - 1);
                    Pt next = i + 2 < n ? pts.get(i + 2) : p1;
                    double c1x = p0.x() + (p1.x() - prev.x()) / 6.0;
                    double c1y = p0.y() + (p1.y() - prev.y()) / 6.0;
                    double c2x = p1.x() - (next.x() - p0.x()) / 6.0;
                    double c2y = p1.y() - (next.y() - p0.y()) / 6.0;
                    b.cubicTo(c1x, c1y, c2x, c2y, p1.x(), p1.y());
                }
            }
            case STEP, STEP_BEFORE, STEP_AFTER -> {
                for (int i = 0; i + 1 < pts.size(); i++) {
                    addStep(b, pts.get(i), pts.get(i + 1));
                }
            }
        }
        return b.build();
    }

    private void addStep(Path.Builder b, Pt a, Pt c) {
        double dx = c.x() - a.x();
        double dy = c.y() - a.y();
        boolean horizontal = direction.horizontal();
        if (Math.abs(dx) < 0.5 || Math.abs(dy) < 0.5) {
            b.lineTo(c.x(), c.y());
            return;
        }
        if (horizontal) {
            switch (curve) {
                case STEP -> {
                    double midX = (a.x() + c.x()) / 2.0;
                    b.lineTo(midX, a.y());
                    b.lineTo(midX, c.y());
                    b.lineTo(c.x(), c.y());
                }
                case STEP_BEFORE -> {
                    b.lineTo(a.x(), c.y());
                    b.lineTo(c.x(), c.y());
                }
                case STEP_AFTER -> {
                    b.lineTo(c.x(), a.y());
                    b.lineTo(c.x(), c.y());
                }
                default -> b.lineTo(c.x(), c.y());
            }
        } else {
            switch (curve) {
                case STEP -> {
                    double midY = (a.y() + c.y()) / 2.0;
                    b.lineTo(a.x(), midY);
                    b.lineTo(c.x(), midY);
                    b.lineTo(c.x(), c.y());
                }
                case STEP_BEFORE -> {
                    b.lineTo(c.x(), a.y());
                    b.lineTo(c.x(), c.y());
                }
                case STEP_AFTER -> {
                    b.lineTo(a.x(), c.y());
                    b.lineTo(c.x(), c.y());
                }
                default -> b.lineTo(c.x(), c.y());
            }
        }
    }

    // ---- data classes ----

    private static final class NodeInfo {
        FlowNode node;
        NodeVisual visual;
        Shape shape;
        List<String> labelLines;
        TextBlock labelBlock;
        double width;
        double height;

        NodeInfo(FlowNode node, NodeVisual visual, Shape shape, List<String> labelLines, TextBlock labelBlock,
                 double width, double height) {
            this.node = node;
            this.visual = visual;
            this.shape = shape;
            this.labelLines = labelLines;
            this.labelBlock = labelBlock;
            this.width = width;
            this.height = height;
        }
    }

    private static final class ClusterInfo {
        FlowSubgraph subgraph;
        String id;
        TextBlock titleBlock;
        FontSpec titleFont;
        double titleBand;
        DiagramLayout contentLayout;
        Map<String, Rect> memberLocalRects;
        double boxWidth;
        double boxHeight;
    }

    private static final class PlainNode {
        final String id;
        final double width;
        final double height;
        final Shape portShape;
        final NodeInfo real;
        final ClusterInfo cluster;

        PlainNode(String id, double width, double height, Shape portShape, NodeInfo real, ClusterInfo cluster) {
            this.id = id;
            this.width = width;
            this.height = height;
            this.portShape = portShape;
            this.real = real;
            this.cluster = cluster;
        }
    }

    private static final class PlainEdge {
        final int index;
        final String fromId;
        final String toId;
        final FlowEdge original;
        final EdgeVisual visual;
        final boolean fromCluster;
        final boolean toCluster;

        PlainEdge(int index, String fromId, String toId, FlowEdge original, EdgeVisual visual,
                  boolean fromCluster, boolean toCluster) {
            this.index = index;
            this.fromId = fromId;
            this.toId = toId;
            this.original = original;
            this.visual = visual;
            this.fromCluster = fromCluster;
            this.toCluster = toCluster;
        }
    }

    private record RenderedGraph(DiagramLayout layout, Map<String, Rect> rects) {
    }

    private static final class Placement {
        ClusterInfo cluster;
        Rect box;
        double offsetX;
        double offsetY;
        Map<String, Rect> memberRects;
    }

    private record PortKey(String nodeId, Side side) {
    }

    private record PortRequest(int edgeIndex, boolean source, double otherCoord, int tie) {
    }
}
