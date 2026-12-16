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
package io.github.naofum.mermaid4j.internal.state;

import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.PathUtils;
import io.github.naofum.mermaid4j.internal.geom.Pt;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.layout.EdgeGeometry;
import io.github.naofum.mermaid4j.internal.layout.LayeredLayout;
import io.github.naofum.mermaid4j.internal.layout.LabelPlacement;
import io.github.naofum.mermaid4j.internal.layout.LayoutDirection;
import io.github.naofum.mermaid4j.internal.layout.PortSide;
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
import io.github.naofum.mermaid4j.internal.text.PlainText;
import io.github.naofum.mermaid4j.internal.text.TextBlock;
import io.github.naofum.mermaid4j.internal.text.TextMeasurer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 状態図のレイアウトとシーン構築。
 */
public final class StateLayout {

    private static final double PAD_X = 14.0;
    private static final double PAD_Y = 8.0;
    private static final double MIN_STATE_WIDTH = 90.0;
    private static final double MIN_STATE_HEIGHT = 40.0;
    private static final double NOTE_PAD_X = 8.0;
    private static final double NOTE_PAD_Y = 5.0;
    private static final double NOTE_GAP = 14.0;
    private static final double NOTE_STACK_GAP = 6.0;
    private static final double COMPOSITE_PAD_X = 14.0;
    private static final double COMPOSITE_PAD_Y = 8.0;
    private static final double COMPOSITE_BOTTOM_PAD = 10.0;
    private static final double COMPOSITE_TITLE_PAD_Y = 5.0;
    private static final double MIN_COMPOSITE_WIDTH = 120.0;
    private static final double START_BOX = 14.0;
    private static final double END_BOX = 20.0;
    private static final double ARROW_LENGTH = 9.0;
    private static final double ARROW_HALF_WIDTH = 4.5;
    private static final double LOOP_BASE = 30.0;
    private static final double LOOP_STEP = 16.0;
    private static final double NODE_GAP = 32.0;
    private static final double RANK_GAP = 64.0;
    private static final double EDGE_STUB = 18.0;
    private static final double[] LABEL_FRACTIONS = {0.5, 0.42, 0.58, 0.34, 0.66, 0.26, 0.74};

    private final RenderContext ctx;
    private final RenderConfig config;
    private final ThemePalette palette;
    private final TextMeasurer measurer;
    private final String fontFamily;
    private final FontSpec stateFont;
    private final FontSpec compositeTitleFont;
    private final FontSpec noteFont;
    private final FontSpec labelFont;

    private StateLayout(RenderContext ctx) {
        this.ctx = ctx;
        this.config = ctx.config();
        this.palette = ctx.palette();
        this.measurer = ctx.measurer();
        this.fontFamily = config.fontFamily();
        this.stateFont = new FontSpec(config.fontSize(), false, false);
        this.compositeTitleFont = new FontSpec(config.fontSize(), true, false);
        this.noteFont = new FontSpec(Math.max(10.0, config.fontSize() - 1.0), false, false);
        this.labelFont = new FontSpec(Math.max(10.0, config.fontSize() - 2.0), false, false);
    }

    /**
     * 状態図をレイアウトする。
     */
    public static DiagramLayout layout(StateModel model, RenderContext ctx) {
        StateLayout layout = new StateLayout(ctx);
        ScopeRender root = layout.renderScope(model.root());
        if (root.nodes().isEmpty()) {
            return new DiagramLayout(1.0, 1.0, List.of());
        }
        return new DiagramLayout(Math.max(1.0, root.width()), Math.max(1.0, root.height()), root.nodes());
    }

    private record ScopeRender(double width, double height, List<SceneNode> nodes) {
    }

    private static final class NoteMetrics {
        final StateNote note;
        final TextBlock block;
        final double boxWidth;
        final double boxHeight;

        NoteMetrics(StateNote note, TextBlock block, double boxWidth, double boxHeight) {
            this.note = note;
            this.block = block;
            this.boxWidth = boxWidth;
            this.boxHeight = boxHeight;
        }
    }

    private static final class NodeInfo {
        String id;
        StateDef def;
        boolean startPseudo;
        boolean endPseudo;
        boolean composite;
        TextBlock titleBlock;
        FontSpec titleFont;
        ScopeRender childLayout;
        double titleHeight;
        double bodyWidth;
        double bodyHeight;
        double bodyOffsetX;
        double bodyOffsetY;
        double occWidth;
        double occHeight;
        List<NoteMetrics> leftNotes = List.of();
        List<NoteMetrics> rightNotes = List.of();
        double leftStackHeight;
        double rightStackHeight;
        Rect occRect;
        Rect bodyRect;
    }

    private record PortKey(String nodeId, PortSide side) {
    }

    private record PortRequest(int transitionIndex, boolean source, double otherCoord, int tie) {
    }

    private ScopeRender renderScope(ScopeModel scope) {
        LayoutDirection direction = scope.direction();
        List<NodeInfo> infos = new ArrayList<>();
        LinkedHashMap<String, NodeInfo> nodeById = new LinkedHashMap<>();
        if (scope.hasStart()) {
            NodeInfo start = pseudoInfo(ScopeModel.START_ID, true);
            infos.add(start);
            nodeById.put(start.id, start);
        }
        for (StateDef def : scope.states()) {
            ctx.checkDeadline();
            NodeInfo info = buildStateInfo(def);
            infos.add(info);
            nodeById.put(info.id, info);
        }
        if (scope.hasEnd()) {
            NodeInfo end = pseudoInfo(ScopeModel.END_ID, false);
            infos.add(end);
            nodeById.put(end.id, end);
        }

        List<LayeredLayout.LNode> lnodes = new ArrayList<>(infos.size());
        for (NodeInfo info : infos) {
            lnodes.add(new LayeredLayout.LNode(info.id, info.occWidth, info.occHeight));
        }
        List<LayeredLayout.LEdge> ledges = new ArrayList<>(scope.transitions().size());
        for (StateTransition tr : scope.transitions()) {
            ledges.add(new LayeredLayout.LEdge(tr.index(), tr.from(), tr.to()));
        }
        LayeredLayout.Result graph = LayeredLayout.layout(lnodes, ledges, direction, ctx, NODE_GAP, RANK_GAP);
        for (NodeInfo info : infos) {
            Rect occ = graph.rects().get(info.id);
            if (occ == null) {
                occ = new Rect(0, 0, info.occWidth, info.occHeight);
            }
            info.occRect = occ;
            info.bodyRect = new Rect(occ.x() + info.bodyOffsetX, occ.y() + info.bodyOffsetY,
                    info.bodyWidth, info.bodyHeight);
        }

        // 非自己遷移のポート割当
        Map<PortKey, List<PortRequest>> requests = new LinkedHashMap<>();
        for (StateTransition tr : scope.transitions()) {
            if (tr.from().equals(tr.to())) {
                continue;
            }
            NodeInfo from = nodeById.get(tr.from());
            NodeInfo to = nodeById.get(tr.to());
            if (from == null || to == null) {
                throw new IllegalStateException("Unknown transition endpoint: " + tr);
            }
            LayeredLayout.EdgePath ep = graph.edges().get(tr.index());
            boolean forward = ep != null && ep.forward();
            PortSide outSide = EdgeGeometry.sourceSide(direction, forward);
            PortSide inSide = outSide.opposite();
            boolean horizontalSide = outSide == PortSide.LEFT || outSide == PortSide.RIGHT;
            double sourceOther = horizontalSide ? to.bodyRect.centerY() : to.bodyRect.centerX();
            double targetOther = horizontalSide ? from.bodyRect.centerY() : from.bodyRect.centerX();
            requests.computeIfAbsent(new PortKey(tr.from(), outSide), k -> new ArrayList<>())
                    .add(new PortRequest(tr.index(), true, sourceOther, tr.index() * 2));
            requests.computeIfAbsent(new PortKey(tr.to(), inSide), k -> new ArrayList<>())
                    .add(new PortRequest(tr.index(), false, targetOther, tr.index() * 2 + 1));
        }
        Map<Integer, Pt> sourcePorts = new LinkedHashMap<>();
        Map<Integer, Pt> targetPorts = new LinkedHashMap<>();
        for (Map.Entry<PortKey, List<PortRequest>> entry : requests.entrySet()) {
            List<PortRequest> list = entry.getValue();
            list.sort(Comparator.comparingDouble(PortRequest::otherCoord).thenComparingInt(PortRequest::tie));
            NodeInfo info = nodeById.get(entry.getKey().nodeId());
            int count = list.size();
            for (int i = 0; i < count; i++) {
                PortRequest req = list.get(i);
                double fraction = (i + 1.0) / (count + 1.0);
                Pt port = portOnBoundary(info, entry.getKey().side(), fraction);
                if (req.source()) {
                    sourcePorts.put(req.transitionIndex(), port);
                } else {
                    targetPorts.put(req.transitionIndex(), port);
                }
            }
        }

        // ノード
        List<SceneNode> nodeGroups = new ArrayList<>(infos.size());
        for (NodeInfo info : infos) {
            ctx.checkDeadline();
            if (info.startPseudo || info.endPseudo) {
                nodeGroups.add(renderPseudo(info));
            } else {
                nodeGroups.add(renderState(info));
            }
        }

        // エッジ
        List<SceneNode> edgeGroups = new ArrayList<>();
        List<SceneNode> labelGroups = new ArrayList<>();
        List<Rect> avoidRects = new ArrayList<>();
        for (NodeInfo info : infos) {
            avoidRects.add(info.occRect);
        }
        List<Rect> placedLabels = new ArrayList<>();
        Map<String, Integer> selfLoopCounts = new LinkedHashMap<>();
        Stroke edgeStroke = new Stroke(palette.line(), 1.0, 1.4, List.of(),
                LineCap.ROUND, LineJoin.ROUND);
        for (StateTransition tr : scope.transitions()) {
            ctx.checkDeadline();
            Path raw;
            Pt targetTip;
            if (tr.from().equals(tr.to())) {
                NodeInfo info = nodeById.get(tr.from());
                int loopIndex = selfLoopCounts.getOrDefault(tr.from(), 0);
                selfLoopCounts.put(tr.from(), loopIndex + 1);
                raw = selfLoopPath(info, direction, loopIndex);
                targetTip = lastPoint(raw);
            } else {
                Pt sp = sourcePorts.get(tr.index());
                Pt tp = targetPorts.get(tr.index());
                NodeInfo from = nodeById.get(tr.from());
                NodeInfo to = nodeById.get(tr.to());
                if (sp == null || tp == null || from == null || to == null) {
                    continue;
                }
                LayeredLayout.EdgePath ep = graph.edges().get(tr.index());
                boolean forward = ep != null && ep.forward();
                PortSide outSide = EdgeGeometry.sourceSide(direction, forward);
                List<Pt> waypoints = EdgeGeometry.stubWaypoints(sp, outSide, ep == null ? null : ep.vias(),
                        outSide.opposite(), tp, EDGE_STUB);
                raw = EdgeGeometry.basisPath(waypoints);
                targetTip = tp;
            }
            if (isDegenerate(raw)) {
                continue;
            }
            Path strokePath = PathUtils.trimEnd(raw, ARROW_LENGTH);
            List<SceneNode> items = new ArrayList<>();
            items.add(new PathNode(strokePath, null, edgeStroke));
            double[] tangent = PathUtils.tangentAtEnd(raw);
            items.add(arrowMarker(targetTip, tangent[0], tangent[1]));
            edgeGroups.add(Group.identified(items));

            if (tr.label() != null && !PlainText.singleLine(tr.label()).isEmpty()) {
                addLabel(raw, tr.label(), LABEL_FRACTIONS,
                        avoidRects, placedLabels, labelGroups, labelFont, palette, fontFamily, measurer);
            }
        }

        List<SceneNode> all = new ArrayList<>();
        all.addAll(nodeGroups);
        all.addAll(edgeGroups);
        all.addAll(labelGroups);
        if (all.isEmpty()) {
            return new ScopeRender(0.0, 0.0, List.of());
        }
        DiagramLayout normalized = SceneOps.normalize(all);
        return new ScopeRender(normalized.width(), normalized.height(), normalized.nodes());
    }

    private NodeInfo pseudoInfo(String id, boolean start) {
        NodeInfo info = new NodeInfo();
        info.id = id;
        info.startPseudo = start;
        info.endPseudo = !start;
        double box = start ? START_BOX : END_BOX;
        info.bodyWidth = box;
        info.bodyHeight = box;
        info.occWidth = box;
        info.occHeight = box;
        return info;
    }

    private NodeInfo buildStateInfo(StateDef def) {
        NodeInfo info = new NodeInfo();
        info.id = def.id();
        info.def = def;
        info.composite = def.composite();
        String display = def.displayName() != null ? def.displayName() : def.id();
        List<String> lines = PlainText.lines(display, true);
        if (def.composite()) {
            info.titleFont = compositeTitleFont;
            info.titleBlock = TextBlock.measure(measurer, compositeTitleFont, lines);
            info.childLayout = renderScope(def.body());
            info.titleHeight = info.titleBlock.height() + 2 * COMPOSITE_TITLE_PAD_Y;
            double width = Math.max(MIN_COMPOSITE_WIDTH,
                    Math.ceil(info.titleBlock.width() + 2 * COMPOSITE_PAD_X));
            double height;
            if (info.childLayout.nodes().isEmpty()) {
                height = Math.ceil(info.titleHeight + COMPOSITE_BOTTOM_PAD);
            } else {
                width = Math.max(width, Math.ceil(info.childLayout.width() + 2 * COMPOSITE_PAD_X));
                height = Math.ceil(info.titleHeight + COMPOSITE_PAD_Y + info.childLayout.height()
                        + COMPOSITE_BOTTOM_PAD);
            }
            info.bodyWidth = width;
            info.bodyHeight = height;
        } else {
            info.titleFont = stateFont;
            info.titleBlock = TextBlock.measure(measurer, stateFont, lines);
            info.bodyWidth = Math.max(MIN_STATE_WIDTH, Math.ceil(info.titleBlock.width() + 2 * PAD_X));
            info.bodyHeight = Math.max(MIN_STATE_HEIGHT, Math.ceil(info.titleBlock.height() + 2 * PAD_Y));
        }
        applyNotes(info, def.notes());
        return info;
    }

    private void applyNotes(NodeInfo info, List<StateNote> notes) {
        List<NoteMetrics> left = new ArrayList<>();
        List<NoteMetrics> right = new ArrayList<>();
        for (StateNote note : notes) {
            ctx.checkDeadline();
            TextBlock block = TextBlock.measure(measurer, noteFont, PlainText.lines(note.text(), true));
            double boxWidth = Math.max(20.0, Math.ceil(block.width() + 2 * NOTE_PAD_X));
            double boxHeight = Math.ceil(block.height() + 2 * NOTE_PAD_Y);
            NoteMetrics nm = new NoteMetrics(note, block, boxWidth, boxHeight);
            if (note.side() == NoteSide.LEFT) {
                left.add(nm);
            } else {
                right.add(nm);
            }
        }
        info.leftNotes = left;
        info.rightNotes = right;
        info.leftStackHeight = stackHeight(left);
        info.rightStackHeight = stackHeight(right);
        double leftPart = left.isEmpty() ? 0.0 : maxBoxWidth(left) + NOTE_GAP;
        double rightPart = right.isEmpty() ? 0.0 : maxBoxWidth(right) + NOTE_GAP;
        double baseWidth = leftPart + info.bodyWidth + rightPart;
        info.occWidth = Math.ceil(baseWidth);
        info.occHeight = Math.ceil(Math.max(info.bodyHeight,
                Math.max(info.leftStackHeight, info.rightStackHeight)));
        info.bodyOffsetX = leftPart;
        info.bodyOffsetY = (info.occHeight - info.bodyHeight) / 2.0;
    }

    private static double stackHeight(List<NoteMetrics> notes) {
        if (notes.isEmpty()) {
            return 0.0;
        }
        double total = NOTE_STACK_GAP * (notes.size() - 1);
        for (NoteMetrics nm : notes) {
            total += nm.boxHeight;
        }
        return total;
    }

    private static double maxBoxWidth(List<NoteMetrics> notes) {
        double max = 0.0;
        for (NoteMetrics nm : notes) {
            max = Math.max(max, nm.boxWidth);
        }
        return max;
    }

    private Pt portOnBoundary(NodeInfo info, PortSide side, double fraction) {
        Rect r = info.bodyRect;
        Pt p = EdgeGeometry.rectPort(r, side, fraction);
        if (info.startPseudo || info.endPseudo) {
            double cx = r.centerX();
            double cy = r.centerY();
            double dx = p.x() - cx;
            double dy = p.y() - cy;
            double len = Math.hypot(dx, dy);
            double radius = (info.startPseudo ? START_BOX : END_BOX) / 2.0;
            if (len < 1e-9) {
                return new Pt(cx + radius, cy);
            }
            return new Pt(cx + dx / len * radius, cy + dy / len * radius);
        }
        return p;
    }

    private SceneNode renderPseudo(NodeInfo info) {
        Rect r = info.bodyRect;
        List<SceneNode> items = new ArrayList<>();
        if (info.startPseudo) {
            double radius = START_BOX / 2.0;
            items.add(new EllipseNode(r.centerX(), r.centerY(), radius, radius,
                    Fill.of(palette.nodeStroke()), null));
        } else {
            double outer = END_BOX / 2.0;
            double inner = outer * 0.55;
            Stroke stroke = new Stroke(palette.nodeStroke(), 1.0, 1.4, List.of(),
                    LineCap.ROUND, LineJoin.ROUND);
            items.add(new EllipseNode(r.centerX(), r.centerY(), outer, outer, null, stroke));
            items.add(new EllipseNode(r.centerX(), r.centerY(), inner, inner,
                    Fill.of(palette.nodeStroke()), null));
        }
        return Group.identified(items);
    }

    private SceneNode renderState(NodeInfo info) {
        Rect r = info.bodyRect;
        List<SceneNode> items = new ArrayList<>();
        if (info.composite) {
            Fill frameFill = Fill.of(palette.clusterFill());
            Stroke frameStroke = new Stroke(palette.clusterStroke(), 1.0, 1.2, List.of(),
                    LineCap.ROUND, LineJoin.ROUND);
            items.add(RectNode.rounded(r.x(), r.y(), r.width(), r.height(), 6.0, frameFill, frameStroke));
            double dividerY = r.y() + info.titleHeight;
            Path divider = Path.builder().moveTo(r.x(), dividerY).lineTo(r.right(), dividerY).build();
            items.add(new PathNode(divider, null, new Stroke(palette.clusterStroke(), 1.0, 1.0, List.of(),
                    LineCap.BUTT, LineJoin.MITER)));
            items.add(TextNode.fromBlock(r.x() + COMPOSITE_PAD_X, r.y() + COMPOSITE_TITLE_PAD_Y, Anchor.START,
                    info.titleBlock, info.titleFont, fontFamily, Fill.of(palette.clusterText())));
            ScopeRender child = info.childLayout;
            if (child != null && !child.nodes().isEmpty()) {
                double contentHeight = r.height() - info.titleHeight - COMPOSITE_PAD_Y - COMPOSITE_BOTTOM_PAD;
                double dx = r.x() + (r.width() - child.width()) / 2.0;
                double dy = r.y() + info.titleHeight + COMPOSITE_PAD_Y
                        + Math.max(0.0, (contentHeight - child.height()) / 2.0);
                for (SceneNode node : child.nodes()) {
                    items.add(SceneOps.translate(node, dx, dy));
                }
            }
        } else {
            Fill fill = Fill.of(palette.nodeFill());
            Stroke stroke = new Stroke(palette.nodeStroke(), 1.0, 1.5, List.of(),
                    LineCap.ROUND, LineJoin.ROUND);
            items.add(RectNode.rounded(r.x(), r.y(), r.width(), r.height(), 8.0, fill, stroke));
            double top = r.centerY() - info.titleBlock.height() / 2.0;
            items.add(TextNode.fromBlock(r.centerX(), top, Anchor.MIDDLE, info.titleBlock, info.titleFont,
                    fontFamily, Fill.of(palette.nodeText())));
        }
        addNotes(info, r, items);
        return Group.identified(items);
    }

    private void addNotes(NodeInfo info, Rect body, List<SceneNode> items) {
        addNotesForSide(info.leftNotes, info.leftStackHeight, body, items, true);
        addNotesForSide(info.rightNotes, info.rightStackHeight, body, items, false);
    }

    private void addNotesForSide(List<NoteMetrics> notes, double stackHeight, Rect body, List<SceneNode> items,
                                 boolean left) {
        if (notes.isEmpty()) {
            return;
        }
        double y = body.centerY() - stackHeight / 2.0;
        for (NoteMetrics nm : notes) {
            double x = left ? body.x() - NOTE_GAP - nm.boxWidth : body.right() + NOTE_GAP;
            List<SceneNode> noteItems = new ArrayList<>();
            Fill fill = Fill.of(palette.noteFill());
            Stroke stroke = new Stroke(palette.noteStroke(), 1.0, 1.2, List.of(),
                    LineCap.ROUND, LineJoin.ROUND);
            noteItems.add(RectNode.rounded(x, y, nm.boxWidth, nm.boxHeight, 4.0, fill, stroke));
            double textTop = y + (nm.boxHeight - nm.block.height()) / 2.0;
            noteItems.add(TextNode.fromBlock(x + nm.boxWidth / 2.0, textTop, Anchor.MIDDLE, nm.block, noteFont,
                    fontFamily, Fill.of(palette.text())));
            items.add(Group.identified(noteItems));
            y += nm.boxHeight + NOTE_STACK_GAP;
        }
    }

    private static Path selfLoopPath(NodeInfo info, LayoutDirection direction, int loopIndex) {
        Rect body = info.bodyRect;
        Path.Builder b = Path.builder();
        if (direction.horizontal()) {
            double out = LOOP_BASE + LOOP_STEP * loopIndex;
            double cx = body.centerX();
            double y = body.bottom();
            b.moveTo(cx - 9.0, y);
            b.cubicTo(cx - 26.0, y + out, cx + 26.0, y + out, cx + 9.0, y);
            return b.build();
        }
        double cy = body.centerY();
        double x = body.right();
        if (info.rightNotes.isEmpty()) {
            double out = LOOP_BASE + LOOP_STEP * loopIndex;
            b.moveTo(x, cy - 9.0);
            b.cubicTo(x + out, cy - 26.0, x + out, cy + 26.0, x, cy + 9.0);
            return b.build();
        }
        // 右側にノートがある場合は、ノートの外側を回るようにループを広げる。
        double inset = Math.min(3.0, body.height() / 4.0);
        double startY = body.y() + inset;
        double endY = body.bottom() - inset;
        double noteTop = cy - info.rightStackHeight / 2.0;
        double noteBottom = cy + info.rightStackHeight / 2.0;
        double topControl = Math.min(startY, noteTop) - 26.0;
        double bottomControl = Math.max(endY, noteBottom) + 26.0;
        double out = Math.max(LOOP_BASE + LOOP_STEP * loopIndex,
                info.occRect.right() - body.right() + 30.0 + LOOP_STEP * loopIndex);
        double controlX = x + out;
        b.moveTo(x, startY);
        b.cubicTo(controlX, topControl, controlX, bottomControl, x, endY);
        return b.build();
    }

    private static boolean isDegenerate(Path path) {
        for (Path.Segment s : path.segments()) {
            if (!(s instanceof Path.MoveTo)) {
                return false;
            }
        }
        return true;
    }

    private static Pt lastPoint(Path path) {
        double x = 0;
        double y = 0;
        for (Path.Segment s : path.segments()) {
            if (s instanceof Path.MoveTo m) {
                x = m.x();
                y = m.y();
            } else if (s instanceof Path.LineTo l) {
                x = l.x();
                y = l.y();
            } else if (s instanceof Path.QuadTo q) {
                x = q.x();
                y = q.y();
            } else if (s instanceof Path.CubicTo c) {
                x = c.x();
                y = c.y();
            }
        }
        return new Pt(x, y);
    }

    private SceneNode arrowMarker(Pt tip, double dirX, double dirY) {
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
        Pt base = new Pt(tip.x() - dirX * ARROW_LENGTH, tip.y() - dirY * ARROW_LENGTH);
        Path.Builder b = Path.builder();
        b.moveTo(tip.x(), tip.y());
        b.lineTo(base.x() + px * ARROW_HALF_WIDTH, base.y() + py * ARROW_HALF_WIDTH);
        b.lineTo(base.x() - px * ARROW_HALF_WIDTH, base.y() - py * ARROW_HALF_WIDTH);
        b.close();
        return new PathNode(b.build(), Fill.of(palette.line()), null);
    }

    private static void addLabel(Path rawPath, String rawText, double[] fractions, List<Rect> avoidRects,
                                 List<Rect> placedLabels, List<SceneNode> labelGroups, FontSpec labelFont,
                                 ThemePalette palette, String fontFamily, TextMeasurer measurer) {
        String text = PlainText.singleLine(rawText);
        if (text.isEmpty()) {
            return;
        }
        TextBlock block = TextBlock.measure(measurer, labelFont, List.of(text));
        Rect bestBox = LabelPlacement.choose(rawPath, block, 4.0, 2.0, fractions, avoidRects, placedLabels);
        placedLabels.add(bestBox);
        List<SceneNode> items = new ArrayList<>();
        items.add(RectNode.rounded(bestBox.x(), bestBox.y(), bestBox.width(), bestBox.height(), 3.0,
                Fill.of(palette.edgeLabelBackground()), null));
        items.add(TextNode.fromBlock(bestBox.centerX(), bestBox.centerY() - block.height() / 2.0, Anchor.MIDDLE,
                block, labelFont, fontFamily, Fill.of(palette.text())));
        labelGroups.add(Group.identified(items));
    }

}
