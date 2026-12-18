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
package io.github.naofum.mermaid4j.internal.ascii;

import io.github.naofum.mermaid4j.AsciiCharset;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.ascii.TextCanvas.LineStyle;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.flowchart.Direction;
import io.github.naofum.mermaid4j.internal.flowchart.EdgeStyle;
import io.github.naofum.mermaid4j.internal.flowchart.FlowEdge;
import io.github.naofum.mermaid4j.internal.flowchart.FlowNode;
import io.github.naofum.mermaid4j.internal.flowchart.FlowRichLabel;
import io.github.naofum.mermaid4j.internal.flowchart.FlowSubgraph;
import io.github.naofum.mermaid4j.internal.flowchart.FlowchartModel;
import io.github.naofum.mermaid4j.internal.flowchart.Marker;
import io.github.naofum.mermaid4j.internal.text.LabelNormalizer;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * flowchart / graph を等幅セル上に描画する。
 */
public final class FlowchartAsciiLayout {

    private static final int PORT_GAP_NODE_NODE = 4;
    private static final int PORT_GAP_NODE_DUMMY = 2;
    private static final int PORT_GAP_DUMMY_DUMMY = 1;
    private static final int ORDER_ITERATIONS = 4;

    private final FlowchartModel model;
    private final String title;
    private final AsciiCharset charset;
    private final RenderContext ctx;
    private final List<RenderWarning> warnings;
    private final boolean ascii;
    private final boolean vertical;
    private final boolean increasing;
    private final Direction direction;

    private final List<NodeInfo> nodes = new ArrayList<>();
    private final Map<String, NodeInfo> nodeById = new LinkedHashMap<>();
    private final Map<String, FlowSubgraph> subgraphById = new LinkedHashMap<>();
    private final Map<String, List<String>> subgraphTitleLines = new LinkedHashMap<>();
    private final List<EdgeInfo> edges = new ArrayList<>();
    private final List<SelfLoopInfo> selfLoops = new ArrayList<>();
    private final List<Item> allItems = new ArrayList<>();
    private final List<List<Item>> layers = new ArrayList<>();
    private final List<GapInfo> gaps = new ArrayList<>();
    private final List<FrameInfo> frames = new ArrayList<>();

    private final List<String> titleLines;
    private int maxLayer;
    private int maxCross;
    private int totalP;
    private int shiftX;
    private int shiftY;
    private int diagramTop;
    private int finalWidth;

    private FlowchartAsciiLayout(FlowchartModel model, String title, AsciiCharset charset, RenderContext ctx) {
        this.model = model;
        this.title = title;
        this.charset = charset;
        this.ctx = ctx;
        this.warnings = ctx.warnings();
        this.ascii = charset == AsciiCharset.ASCII;
        this.direction = model.direction();
        this.vertical = !direction.horizontal();
        this.increasing = direction == Direction.TB || direction == Direction.LR;
        this.titleLines = title == null ? List.of() : normalizeLabel(title, 0, 0, false);
    }

    public static String render(FlowchartModel model, String title, AsciiCharset charset, RenderContext ctx) {
        return new FlowchartAsciiLayout(model, title, charset, ctx).run();
    }

    // ---- data ----

    private static final class NodeInfo {
        int index;
        FlowNode node;
        List<String> lines;
        boolean rounded;
        int w;
        int h;
        int layer;
        int x;
        int y;
        Item item;
    }

    private static final class Item {
        int id;
        int layer;
        NodeInfo node;
        EdgeInfo dummyEdge;
        int crossSize;
        int primarySize;
        int crossStart;
        int crossCenter;
        int primaryStart;
    }

    private static final class Link {
        EdgeInfo edge;
        Item src;
        Item dst;
        int gapIndex;
        int c1;
        int c2;
        int laneIdx = -1;
        int labelRowIdx = -1;
        boolean first;
        boolean last;
        boolean labeled;
    }

    private static final class SelfLoopInfo {
        EdgeInfo edge;
        Item nodeItem;
        int gapIndex;
        int c1;
        int c2;
        int laneIdx = -1;
        int labelRowIdx = -1;
        boolean labeled;
    }

    private static final class EdgeInfo {
        FlowEdge original;
        int fromNode;
        int toNode;
        boolean selfLoop;
        boolean back;
        boolean visible;
        LineStyle lineStyle;
        Marker startMarker;
        Marker endMarker;
        List<String> labelLines = List.of();
        int labelMaxW;
        List<Item> chain = new ArrayList<>();
        List<Link> links = new ArrayList<>();
        SelfLoopInfo selfLoopInfo;

        boolean visible() {
            return visible;
        }
    }

    private static final class GapInfo {
        int index;
        int laneCount;
        int labelCount;
        int maxLabelW;
        int size;
        int startP;
        int padStart;
        int padEnd;
        int routeStart;
        final List<Link> links = new ArrayList<>();
        final List<SelfLoopInfo> selfLoops = new ArrayList<>();
        final List<Link> labeledLinks = new ArrayList<>();
        final List<SelfLoopInfo> labeledSelfLoops = new ArrayList<>();
    }

    private static final class PortRequest {
        Link link;
        SelfLoopInfo selfLoop;
        boolean selfStart;
        boolean source;
        double otherCross;
        int tie;
    }

    private static final class FrameInfo {
        FlowSubgraph subgraph;
        List<String> titleLines;
        int x;
        int y;
        int w;
        int h;
    }

    // ---- labels ----

    private List<String> normalizeLabel(String raw, int line, int column, boolean decodeEntities) {
        return LabelNormalizer.normalize(raw, line, column, warnings, null, null, 0, decodeEntities);
    }

    private List<String> labelLines(String raw, int line, int column) {
        if (raw == null) {
            return List.of();
        }
        String unwrapped = FlowRichLabel.unwrapEdgeLabel(raw);
        if (FlowRichLabel.isMarkdown(unwrapped)) {
            return FlowRichLabel.plainLines(unwrapped.substring(1, unwrapped.length() - 1), line, column, warnings);
        }
        return normalizeLabel(raw, line, column, true);
    }

    private static int maxWidth(List<String> lines) {
        int w = 0;
        for (String line : lines) {
            w = Math.max(w, DisplayWidth.of(line));
        }
        return w;
    }

    // ---- pipeline ----

    private String run() {
        prepareNodesAndSubgraphs();
        if (nodes.isEmpty()) {
            return drawEmpty();
        }
        prepareEdges();
        computeRanks();
        buildItemsAndChains();
        computePortCountsAndNodeSizes();
        orderLayers();
        layoutCross();
        assignPorts();
        layoutGaps();
        layoutPrimary();
        computeFrames();
        computeBoundsAndShift();
        return draw();
    }

    private String drawEmpty() {
        if (titleLines.isEmpty()) {
            return "";
        }
        int w = maxWidth(titleLines);
        TextCanvas canvas = new TextCanvas(charset);
        for (int i = 0; i < titleLines.size(); i++) {
            if (!titleLines.get(i).isEmpty()) {
                canvas.put((w - DisplayWidth.of(titleLines.get(i))) / 2, i, titleLines.get(i));
            }
        }
        return canvas.render();
    }

    private void prepareNodesAndSubgraphs() {
        for (FlowSubgraph sg : model.subgraphs()) {
            subgraphById.put(sg.id(), sg);
            subgraphTitleLines.put(sg.id(), labelLines(sg.title(), sg.line(), sg.column()));
        }
        for (FlowNode n : model.nodes()) {
            ctx.checkDeadline();
            NodeInfo info = new NodeInfo();
            info.index = nodes.size();
            info.node = n;
            info.lines = labelLines(n.label(), n.line(), n.column());
            info.rounded = switch (n.shape()) {
                case ROUND, STADIUM, CIRCLE, DOUBLE_CIRCLE -> true;
                default -> false;
            };
            nodes.add(info);
            nodeById.put(n.id(), info);
        }
    }

    private void prepareEdges() {
        for (FlowEdge e : model.edges()) {
            ctx.checkDeadline();
            EdgeInfo info = new EdgeInfo();
            info.original = e;
            info.fromNode = resolveEndpoint(e.from());
            info.toNode = resolveEndpoint(e.to());
            if (info.fromNode < 0 || info.toNode < 0) {
                continue;
            }
            info.selfLoop = info.fromNode == info.toNode;
            EdgeStyle style = e.style();
            info.visible = style.line() != io.github.naofum.mermaid4j.internal.flowchart.LineStyle.INVISIBLE;
            info.lineStyle = mapLineStyle(style.line());
            info.startMarker = style.start();
            info.endMarker = style.end();
            if (info.visible() && e.label() != null) {
                List<String> lines = labelLines(e.label(), e.line(), e.column());
                if (!vertical) {
                    lines = List.of(String.join(" ", lines));
                }
                int mw = maxWidth(lines);
                info.labelLines = lines;
                info.labelMaxW = mw;
            }
            edges.add(info);
        }
    }

    private static LineStyle mapLineStyle(io.github.naofum.mermaid4j.internal.flowchart.LineStyle style) {
        return switch (style) {
            case SOLID -> LineStyle.SOLID;
            case DOTTED -> LineStyle.DOTTED;
            case THICK -> LineStyle.THICK;
            case INVISIBLE -> LineStyle.SOLID;
        };
    }

    private int resolveEndpoint(String id) {
        NodeInfo direct = nodeById.get(id);
        if (direct != null) {
            return direct.index;
        }
        FlowSubgraph sg = subgraphById.get(id);
        if (sg == null) {
            return -1;
        }
        for (NodeInfo n : nodes) {
            String current = n.node.subgraphId();
            while (current != null) {
                if (current.equals(id)) {
                    return n.index;
                }
                FlowSubgraph parent = subgraphById.get(current);
                if (parent == null) {
                    break;
                }
                current = parent.parentId();
            }
        }
        return -1;
    }

    // ---- ranking ----

    private void computeRanks() {
        int n = nodes.size();
        int m = edges.size();
        boolean[] self = new boolean[m];
        int[] from = new int[m];
        int[] to = new int[m];
        List<List<Integer>> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(new ArrayList<>());
        }
        for (int e = 0; e < m; e++) {
            EdgeInfo edge = edges.get(e);
            self[e] = edge.selfLoop;
            from[e] = edge.fromNode;
            to[e] = edge.toNode;
            if (!self[e]) {
                out.get(from[e]).add(e);
            }
        }
        int[] state = new int[n];
        boolean[] reversed = new boolean[m];
        for (int s = 0; s < n; s++) {
            if (state[s] != 0) {
                continue;
            }
            Deque<int[]> stack = new ArrayDeque<>();
            state[s] = 1;
            stack.push(new int[] {s, 0});
            while (!stack.isEmpty()) {
                int[] frame = stack.peek();
                int u = frame[0];
                List<Integer> outs = out.get(u);
                if (frame[1] < outs.size()) {
                    int e = outs.get(frame[1]++);
                    int v = to[e];
                    if (state[v] == 0) {
                        state[v] = 1;
                        stack.push(new int[] {v, 0});
                    } else if (state[v] == 1) {
                        reversed[e] = true;
                        int tmp = from[e];
                        from[e] = to[e];
                        to[e] = tmp;
                    }
                } else {
                    state[u] = 2;
                    stack.pop();
                }
            }
        }
        List<List<Integer>> orientedOut = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            orientedOut.add(new ArrayList<>());
        }
        int[] indeg = new int[n];
        for (int e = 0; e < m; e++) {
            if (self[e]) {
                continue;
            }
            orientedOut.get(from[e]).add(e);
            indeg[to[e]]++;
        }
        PriorityQueue<Integer> ready = new PriorityQueue<>();
        for (int i = 0; i < n; i++) {
            if (indeg[i] == 0) {
                ready.add(i);
            }
        }
        int[] rank = new int[n];
        int max = 0;
        while (!ready.isEmpty()) {
            int u = ready.poll();
            for (int e : orientedOut.get(u)) {
                int v = to[e];
                int minLen = Math.max(1, Math.min(10, edges.get(e).original.minLength()));
                int need = rank[u] + minLen;
                if (rank[v] < need) {
                    rank[v] = need;
                }
                if (--indeg[v] == 0) {
                    ready.add(v);
                }
            }
        }
        for (int i = 0; i < n; i++) {
            nodes.get(i).layer = rank[i];
            max = Math.max(max, rank[i]);
        }
        maxLayer = max;
        for (int e = 0; e < m; e++) {
            edges.get(e).back = reversed[e];
        }
    }

    private void buildItemsAndChains() {
        layers.clear();
        for (int r = 0; r <= maxLayer; r++) {
            layers.add(new ArrayList<>());
        }
        allItems.clear();
        for (NodeInfo node : nodes) {
            Item item = new Item();
            item.id = allItems.size();
            item.layer = node.layer;
            item.node = node;
            item.crossSize = vertical ? node.w : node.h;
            item.primarySize = vertical ? node.h : node.w;
            node.item = item;
            allItems.add(item);
            layers.get(node.layer).add(item);
        }
        int nextDummyId = allItems.size();
        for (EdgeInfo edge : edges) {
            if (!edge.visible()) {
                continue;
            }
            if (edge.selfLoop) {
                SelfLoopInfo info = new SelfLoopInfo();
                info.edge = edge;
                info.nodeItem = nodes.get(edge.fromNode).item;
                info.gapIndex = info.nodeItem.layer;
                edge.selfLoopInfo = info;
                selfLoops.add(info);
                continue;
            }
            int fromLayer = nodes.get(edge.fromNode).layer;
            int toLayer = nodes.get(edge.toNode).layer;
            List<Item> chain = new ArrayList<>();
            chain.add(nodes.get(edge.fromNode).item);
            if (!edge.back) {
                for (int r = fromLayer + 1; r < toLayer; r++) {
                    Item d = dummyItem(nextDummyId++, r, edge);
                    chain.add(d);
                }
            } else {
                for (int r = fromLayer - 1; r > toLayer; r--) {
                    Item d = dummyItem(nextDummyId++, r, edge);
                    chain.add(d);
                }
            }
            chain.add(nodes.get(edge.toNode).item);
            edge.chain = chain;
            for (int i = 0; i + 1 < chain.size(); i++) {
                Link link = new Link();
                link.edge = edge;
                link.src = chain.get(i);
                link.dst = chain.get(i + 1);
                link.gapIndex = Math.min(link.src.layer, link.dst.layer);
                link.first = i == 0;
                link.last = i + 2 == chain.size();
                edge.links.add(link);
            }
        }
    }

    private Item dummyItem(int id, int layer, EdgeInfo edge) {
        Item item = new Item();
        item.id = id;
        item.layer = layer;
        item.dummyEdge = edge;
        item.crossSize = 1;
        item.primarySize = 0;
        allItems.add(item);
        layers.get(layer).add(item);
        return item;
    }

    private void computePortCountsAndNodeSizes() {
        int n = nodes.size();
        int[] outCount = new int[n];
        int[] inCount = new int[n];
        for (EdgeInfo edge : edges) {
            if (!edge.visible()) {
                continue;
            }
            if (edge.selfLoop) {
                outCount[edge.fromNode] += 2;
                continue;
            }
            if (!edge.back) {
                outCount[edge.fromNode]++;
                inCount[edge.toNode]++;
            } else {
                inCount[edge.fromNode]++;
                outCount[edge.toNode]++;
            }
        }
        for (int i = 0; i < n; i++) {
            NodeInfo node = nodes.get(i);
            int labelW = maxWidth(node.lines);
            int baseW = Math.max(4, labelW + 4);
            int lineH = node.lines.size() + 2;
            int ports = Math.max(outCount[i], inCount[i]);
            int minPortSize;
            if (ports == 0) {
                minPortSize = 0;
            } else if (ports == 1) {
                minPortSize = 3;
            } else {
                minPortSize = vertical ? 2 * ports + 3 : 2 * ports + 1;
            }
            if (vertical) {
                node.w = Math.max(baseW, minPortSize);
                node.h = lineH;
            } else {
                node.w = baseW;
                node.h = Math.max(lineH, minPortSize);
            }
        }
        // 同じ層のノードは流れ方向の寸法を揃える
        int[] layerPrimary = new int[maxLayer + 1];
        for (int r = 0; r <= maxLayer; r++) {
            int size = 0;
            for (Item item : layers.get(r)) {
                if (item.node != null) {
                    size = Math.max(size, vertical ? item.node.h : item.node.w);
                }
            }
            layerPrimary[r] = size;
        }
        for (NodeInfo node : nodes) {
            int size = layerPrimary[node.layer];
            if (vertical) {
                node.h = size;
                node.item.primarySize = size;
            } else {
                node.w = size;
                node.item.primarySize = size;
            }
            node.item.crossSize = vertical ? node.w : node.h;
        }
    }

    private void orderLayers() {
        int itemCount = allItems.size();
        List<List<Integer>> up = new ArrayList<>(itemCount);
        List<List<Integer>> down = new ArrayList<>(itemCount);
        for (int i = 0; i < itemCount; i++) {
            up.add(new ArrayList<>());
            down.add(new ArrayList<>());
        }
        for (EdgeInfo edge : edges) {
            if (!edge.visible() || edge.selfLoop) {
                continue;
            }
            for (Link link : edge.links) {
                if (link.src.layer < link.dst.layer) {
                    down.get(link.src.id).add(link.dst.id);
                    up.get(link.dst.id).add(link.src.id);
                } else {
                    up.get(link.src.id).add(link.dst.id);
                    down.get(link.dst.id).add(link.src.id);
                }
            }
        }
        int[] pos = new int[itemCount];
        fillPositions(pos);
        for (int pass = 0; pass < ORDER_ITERATIONS; pass++) {
            for (int r = 1; r <= maxLayer; r++) {
                sortLayer(r, true, up, pos);
                fillLayerPositions(r, pos);
            }
            for (int r = maxLayer - 1; r >= 0; r--) {
                sortLayer(r, false, down, pos);
                fillLayerPositions(r, pos);
            }
        }
    }

    private void fillPositions(int[] pos) {
        for (int r = 0; r <= maxLayer; r++) {
            fillLayerPositions(r, pos);
        }
    }

    private void fillLayerPositions(int r, int[] pos) {
        List<Item> items = layers.get(r);
        for (int i = 0; i < items.size(); i++) {
            pos[items.get(i).id] = i;
        }
    }

    private void sortLayer(int r, boolean useUp, List<List<Integer>> neighbors, int[] pos) {
        List<Item> items = new ArrayList<>(layers.get(r));
        Map<Integer, Double> bary = new HashMap<>();
        Map<Integer, Integer> oldIndex = new HashMap<>();
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            oldIndex.put(item.id, i);
            List<Integer> ns = neighbors.get(item.id);
            double sum = 0;
            int count = 0;
            for (int id : ns) {
                sum += pos[id];
                count++;
            }
            bary.put(item.id, count == 0 ? i : sum / count);
        }
        items.sort(Comparator
                .comparingDouble((Item it) -> bary.get(it.id))
                .thenComparingInt(it -> oldIndex.get(it.id))
                .thenComparingInt(it -> it.id));
        layers.set(r, items);
    }

    // ---- cross-axis layout ----

    private int blankGap(Item a, Item b) {
        if (a.node != null && b.node != null) {
            return PORT_GAP_NODE_NODE;
        }
        if (a.node != null || b.node != null) {
            return PORT_GAP_NODE_DUMMY;
        }
        return PORT_GAP_DUMMY_DUMMY;
    }

    private void layoutCross() {
        int[] layerTotal = new int[maxLayer + 1];
        maxCross = 0;
        for (int r = 0; r <= maxLayer; r++) {
            List<Item> items = layers.get(r);
            int total = 0;
            for (int i = 0; i < items.size(); i++) {
                if (i > 0) {
                    total += blankGap(items.get(i - 1), items.get(i));
                }
                total += items.get(i).crossSize;
            }
            layerTotal[r] = total;
            maxCross = Math.max(maxCross, total);
        }
        boolean alignStart = !model.subgraphs().isEmpty();
        int anchor = (maxCross - 1) / 2;
        for (int r = 0; r <= maxLayer; r++) {
            List<Item> items = layers.get(r);
            int offset = alignStart ? 0 : anchor - (layerTotal[r] - 1) / 2;
            int cursor = offset;
            for (int i = 0; i < items.size(); i++) {
                Item item = items.get(i);
                if (i > 0) {
                    cursor += blankGap(items.get(i - 1), item);
                }
                item.crossStart = cursor;
                item.crossCenter = item.node != null ? cursor + (item.crossSize - 1) / 2 : cursor;
                cursor += item.crossSize;
            }
        }
    }

    // ---- ports ----

    private void assignPorts() {
        int n = nodes.size();
        List<List<PortRequest>> outReq = new ArrayList<>();
        List<List<PortRequest>> inReq = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            outReq.add(new ArrayList<>());
            inReq.add(new ArrayList<>());
        }
        for (EdgeInfo edge : edges) {
            if (!edge.visible()) {
                continue;
            }
            if (edge.selfLoop) {
                SelfLoopInfo info = edge.selfLoopInfo;
                PortRequest start = new PortRequest();
                start.selfLoop = info;
                start.selfStart = true;
                start.otherCross = info.nodeItem.crossCenter;
                start.tie = edge.original.index() * 2;
                outReq.get(edge.fromNode).add(start);
                PortRequest end = new PortRequest();
                end.selfLoop = info;
                end.selfStart = false;
                end.otherCross = info.nodeItem.crossCenter;
                end.tie = edge.original.index() * 2 + 1;
                outReq.get(edge.fromNode).add(end);
                continue;
            }
            Link first = edge.links.get(0);
            Link last = edge.links.get(edge.links.size() - 1);
            List<PortRequest> srcList = edge.back ? inReq.get(edge.fromNode) : outReq.get(edge.fromNode);
            PortRequest src = new PortRequest();
            src.link = first;
            src.source = true;
            src.otherCross = first.dst.crossCenter;
            src.tie = edge.original.index() * 2;
            srcList.add(src);
            List<PortRequest> dstList = edge.back ? outReq.get(edge.toNode) : inReq.get(edge.toNode);
            PortRequest dst = new PortRequest();
            dst.link = last;
            dst.source = false;
            dst.otherCross = last.src.crossCenter;
            dst.tie = edge.original.index() * 2 + 1;
            dstList.add(dst);
        }
        for (int i = 0; i < n; i++) {
            NodeInfo node = nodes.get(i);
            assignSidePorts(node, outReq.get(i), true);
            assignSidePorts(node, inReq.get(i), false);
        }
        for (EdgeInfo edge : edges) {
            if (!edge.visible() || edge.selfLoop) {
                continue;
            }
            for (Link link : edge.links) {
                if (link.src.node == null) {
                    link.c1 = link.src.crossCenter;
                }
                if (link.dst.node == null) {
                    link.c2 = link.dst.crossCenter;
                }
            }
        }
    }

    private void assignSidePorts(NodeInfo node, List<PortRequest> requests, boolean outSide) {
        if (requests.isEmpty()) {
            return;
        }
        requests.sort(Comparator
                .comparingDouble((PortRequest r) -> r.otherCross)
                .thenComparingInt(r -> r.tie));
        int k = requests.size();
        int m = node.item.crossSize - 2;
        int base = node.item.crossStart;
        int startIdx = 0;
        int span = m;
        if (m >= k + 2) {
            startIdx = 1;
            span = m - 2;
        }
        for (int i = 0; i < k; i++) {
            int idx;
            if (k == 1) {
                idx = (m - 1) / 2;
            } else {
                idx = startIdx + (int) Math.round((double) i * (span - 1) / (k - 1));
            }
            if (idx < 0) {
                idx = 0;
            }
            if (idx >= m) {
                idx = m - 1;
            }
            int portCross = base + 1 + idx;
            PortRequest req = requests.get(i);
            if (req.selfLoop != null) {
                if (req.selfStart) {
                    req.selfLoop.c1 = portCross;
                } else {
                    req.selfLoop.c2 = portCross;
                }
            } else if (req.source) {
                req.link.c1 = portCross;
            } else {
                req.link.c2 = portCross;
            }
        }
    }

    // ---- gaps ----

    private record SubgraphExtent(int minLayer, int maxLayer, int lowExtent, int highExtent) {
    }

    private int[] boundaryLow;
    private int[] boundaryHigh;

    private void computeBoundaryPads() {
        boundaryLow = new int[maxLayer + 1];
        boundaryHigh = new int[maxLayer + 1];
        if (model.subgraphs().isEmpty()) {
            return;
        }
        Map<String, List<FlowSubgraph>> children = new LinkedHashMap<>();
        List<FlowSubgraph> roots = new ArrayList<>();
        for (FlowSubgraph sg : model.subgraphs()) {
            if (sg.parentId() == null) {
                roots.add(sg);
            } else {
                children.computeIfAbsent(sg.parentId(), k -> new ArrayList<>()).add(sg);
            }
        }
        childExtents.clear();
        for (FlowSubgraph root : roots) {
            computeSubgraphExtent(root, children);
        }
    }

    private final Map<String, SubgraphExtent> childExtents = new LinkedHashMap<>();

    private SubgraphExtent computeSubgraphExtent(FlowSubgraph sg, Map<String, List<FlowSubgraph>> children) {
        int minL = Integer.MAX_VALUE;
        int maxL = Integer.MIN_VALUE;
        for (NodeInfo node : nodes) {
            if (sg.id().equals(node.node.subgraphId())) {
                minL = Math.min(minL, node.layer);
                maxL = Math.max(maxL, node.layer);
            }
        }
        for (FlowSubgraph child : children.getOrDefault(sg.id(), List.of())) {
            SubgraphExtent ce = computeSubgraphExtent(child, children);
            if (ce != null) {
                minL = Math.min(minL, ce.minLayer);
                maxL = Math.max(maxL, ce.maxLayer);
            }
        }
        if (minL == Integer.MAX_VALUE) {
            return null;
        }
        List<String> lines = subgraphTitleLines.getOrDefault(sg.id(), List.of());
        int lowExtra = vertical ? lines.size() + 1 : 2;
        int highExtra = 2;
        int physicalLowLayer = increasing ? minL : maxL;
        int physicalHighLayer = increasing ? maxL : minL;
        int lowChild = 0;
        int highChild = 0;
        for (FlowSubgraph child : children.getOrDefault(sg.id(), List.of())) {
            SubgraphExtent ce = childExtents.get(child.id());
            if (ce == null) {
                continue;
            }
            int childLowLayer = increasing ? ce.minLayer : ce.maxLayer;
            int childHighLayer = increasing ? ce.maxLayer : ce.minLayer;
            if (childLowLayer == physicalLowLayer) {
                lowChild = Math.max(lowChild, ce.lowExtent);
            }
            if (childHighLayer == physicalHighLayer) {
                highChild = Math.max(highChild, ce.highExtent);
            }
        }
        int lowExtent = lowExtra + lowChild;
        int highExtent = highExtra + highChild;
        boundaryLow[physicalLowLayer] = Math.max(boundaryLow[physicalLowLayer], lowExtent);
        boundaryHigh[physicalHighLayer] = Math.max(boundaryHigh[physicalHighLayer], highExtent);
        SubgraphExtent result = new SubgraphExtent(minL, maxL, lowExtent, highExtent);
        childExtents.put(sg.id(), result);
        return result;
    }

    private void layoutGaps() {
        computeBoundaryPads();
        boolean trailingGap = false;
        for (SelfLoopInfo loop : selfLoops) {
            if (loop.gapIndex == maxLayer) {
                trailingGap = true;
            }
        }
        int gapCount = maxLayer + (trailingGap ? 1 : 0);
        gaps.clear();
        for (int g = 0; g < gapCount; g++) {
            GapInfo gap = new GapInfo();
            gap.index = g;
            gaps.add(gap);
        }
        for (EdgeInfo edge : edges) {
            if (!edge.visible() || edge.selfLoop) {
                continue;
            }
            for (Link link : edge.links) {
                gaps.get(link.gapIndex).links.add(link);
            }
        }
        for (SelfLoopInfo loop : selfLoops) {
            gaps.get(loop.gapIndex).selfLoops.add(loop);
        }
        for (GapInfo gap : gaps) {
            List<Object> laneObjects = new ArrayList<>();
            for (Link link : gap.links) {
                if (link.c1 != link.c2) {
                    laneObjects.add(link);
                }
            }
            for (SelfLoopInfo loop : gap.selfLoops) {
                laneObjects.add(loop);
            }
            laneObjects.sort(Comparator.comparingInt(o -> edgeIndexOf(o).original.index()));
            gap.laneCount = laneObjects.size();
            for (int i = 0; i < laneObjects.size(); i++) {
                Object o = laneObjects.get(i);
                if (o instanceof Link link) {
                    link.laneIdx = i;
                } else {
                    ((SelfLoopInfo) o).laneIdx = i;
                }
            }
            for (Link link : gap.links) {
                if (link.last && link.edge.labelMaxW > 0) {
                    link.labeled = true;
                    gap.labeledLinks.add(link);
                }
            }
            for (SelfLoopInfo loop : gap.selfLoops) {
                if (loop.edge.labelMaxW > 0) {
                    loop.labeled = true;
                    gap.labeledSelfLoops.add(loop);
                }
            }
            List<Object> labelObjects = new ArrayList<>();
            labelObjects.addAll(gap.labeledLinks);
            labelObjects.addAll(gap.labeledSelfLoops);
            labelObjects.sort(Comparator.comparingInt(o -> edgeIndexOf(o).original.index()));
            int labelLineTotal = 0;
            for (Object o : labelObjects) {
                int lineCount = vertical ? nonEmptyLineCount(edgeIndexOf(o).labelLines) : 1;
                if (o instanceof Link link) {
                    link.labelRowIdx = vertical ? labelLineTotal : 0;
                } else {
                    ((SelfLoopInfo) o).labelRowIdx = vertical ? labelLineTotal : 0;
                }
                labelLineTotal += lineCount;
            }
            gap.labelCount = vertical ? labelLineTotal : labelObjects.size();
            int maxLabel = 0;
            for (Object o : labelObjects) {
                maxLabel = Math.max(maxLabel, edgeIndexOf(o).labelMaxW);
            }
            gap.maxLabelW = maxLabel;
            int padStart;
            int padEnd;
            int g = gap.index;
            if (g < maxLayer) {
                padStart = increasing ? boundaryHigh[g] : boundaryLow[g];
                padEnd = increasing ? boundaryLow[g + 1] : boundaryHigh[g + 1];
            } else {
                padStart = increasing ? boundaryHigh[g] : boundaryLow[g];
                padEnd = 0;
            }
            gap.padStart = padStart;
            gap.padEnd = padEnd;
            gap.routeStart = Math.max(1, padStart);
            boolean hasContent = !gap.links.isEmpty() || !gap.selfLoops.isEmpty();
            int frameExtra = (padStart > 0 || padEnd > 0) ? 1 : 0;
            if (!hasContent) {
                gap.size = Math.max(1, padStart + padEnd + frameExtra);
            } else if (vertical) {
                int needed = gap.routeStart + gap.laneCount + gap.labelCount + Math.max(1, padEnd);
                gap.size = Math.max(2, needed + frameExtra);
            } else {
                int labelWidth = gap.labelCount > 0 ? gap.maxLabelW + 2 : 0;
                int needed = gap.routeStart + gap.laneCount + labelWidth + Math.max(1, padEnd);
                gap.size = Math.max(2, needed + frameExtra);
            }
        }
    }

    private EdgeInfo edgeIndexOf(Object o) {
        if (o instanceof Link link) {
            return link.edge;
        }
        return ((SelfLoopInfo) o).edge;
    }

    private static int nonEmptyLineCount(List<String> lines) {
        int count = 0;
        for (String line : lines) {
            if (DisplayWidth.of(line) > 0) {
                count++;
            }
        }
        return count;
    }

    // ---- primary-axis layout ----

    private void layoutPrimary() {
        int[] layerSize = new int[maxLayer + 1];
        for (int r = 0; r <= maxLayer; r++) {
            int size = 0;
            for (Item item : layers.get(r)) {
                size = Math.max(size, item.primarySize);
            }
            layerSize[r] = size;
        }
        int total = 0;
        for (int r = 0; r <= maxLayer; r++) {
            total += layerSize[r];
            if (r < gaps.size()) {
                total += gaps.get(r).size;
            }
        }
        totalP = total;
        int[] layerP = new int[maxLayer + 1];
        if (increasing) {
            int pos = 0;
            for (int r = 0; r <= maxLayer; r++) {
                layerP[r] = pos;
                pos += layerSize[r];
                if (r < gaps.size()) {
                    gaps.get(r).startP = pos;
                    pos += gaps.get(r).size;
                }
            }
        } else {
            int pos = total;
            for (int r = 0; r <= maxLayer; r++) {
                pos -= layerSize[r];
                layerP[r] = pos;
                if (r < gaps.size()) {
                    pos -= gaps.get(r).size;
                    gaps.get(r).startP = pos;
                }
            }
        }
        for (int r = 0; r <= maxLayer; r++) {
            for (Item item : layers.get(r)) {
                item.primaryStart = layerP[r];
                if (item.node != null) {
                    NodeInfo node = item.node;
                    if (vertical) {
                        node.x = item.crossStart;
                        node.y = layerP[r];
                        node.w = item.crossSize;
                        node.h = layerSize[r];
                    } else {
                        node.x = layerP[r];
                        node.y = item.crossStart;
                        node.w = layerSize[r];
                        node.h = item.crossSize;
                    }
                }
            }
        }
    }

    private int gapP(int g, int logicalRow) {
        GapInfo gap = gaps.get(g);
        return increasing ? gap.startP + logicalRow : gap.startP + (gap.size - 1 - logicalRow);
    }

    // ---- subgraph frames ----

    private void computeFrames() {
        Map<String, List<FlowSubgraph>> children = new LinkedHashMap<>();
        List<FlowSubgraph> roots = new ArrayList<>();
        for (FlowSubgraph sg : model.subgraphs()) {
            if (sg.parentId() == null) {
                roots.add(sg);
            } else {
                children.computeIfAbsent(sg.parentId(), k -> new ArrayList<>()).add(sg);
            }
        }
        for (FlowSubgraph sg : roots) {
            computeFrame(sg, children);
        }
    }

    private int[] computeFrame(FlowSubgraph sg, Map<String, List<FlowSubgraph>> children) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (NodeInfo node : nodes) {
            if (!sg.id().equals(node.node.subgraphId())) {
                continue;
            }
            minX = Math.min(minX, node.x);
            minY = Math.min(minY, node.y);
            maxX = Math.max(maxX, node.x + node.w - 1);
            maxY = Math.max(maxY, node.y + node.h - 1);
        }
        for (FlowSubgraph child : children.getOrDefault(sg.id(), List.of())) {
            int[] b = computeFrame(child, children);
            if (b != null) {
                minX = Math.min(minX, b[0]);
                minY = Math.min(minY, b[1]);
                maxX = Math.max(maxX, b[2]);
                maxY = Math.max(maxY, b[3]);
            }
        }
        if (minX == Integer.MAX_VALUE) {
            return null;
        }
        List<String> lines = subgraphTitleLines.getOrDefault(sg.id(), List.of());
        int titlePad = lines.size() + 1;
        int left = minX - 2;
        int right = maxX + 2;
        int top = minY - titlePad;
        int bottom = maxY + 2;
        right = Math.max(right, left + maxWidth(lines) + 4);
        FrameInfo frame = new FrameInfo();
        frame.subgraph = sg;
        frame.titleLines = lines;
        frame.x = left;
        frame.y = top;
        frame.w = right - left + 1;
        frame.h = bottom - top + 1;
        frames.add(frame);
        return new int[] {left, top, right, bottom};
    }

    // ---- bounds ----

    private void computeBoundsAndShift() {
        int minX = 0;
        int minY = 0;
        int maxX = 0;
        int maxY = 0;
        if (vertical) {
            maxX = Math.max(0, maxCross - 1);
            maxY = Math.max(0, totalP - 1);
        } else {
            maxX = Math.max(0, totalP - 1);
            maxY = Math.max(0, maxCross - 1);
        }
        for (NodeInfo node : nodes) {
            minX = Math.min(minX, node.x);
            minY = Math.min(minY, node.y);
            maxX = Math.max(maxX, node.x + node.w - 1);
            maxY = Math.max(maxY, node.y + node.h - 1);
        }
        for (FrameInfo frame : frames) {
            minX = Math.min(minX, frame.x);
            minY = Math.min(minY, frame.y);
            maxX = Math.max(maxX, frame.x + frame.w - 1);
            maxY = Math.max(maxY, frame.y + frame.h - 1);
        }
        // エッジラベルの外接範囲
        for (GapInfo gap : gaps) {
            for (Link link : gap.labeledLinks) {
                int lineOffset = 0;
                for (String line : link.edge.labelLines) {
                    int lw = DisplayWidth.of(line);
                    if (lw == 0) {
                        continue;
                    }
                    int[] pos = labelPosition(gap, link, link.edge, lw, lineOffset++);
                    minX = Math.min(minX, pos[0]);
                    minY = Math.min(minY, pos[1]);
                    maxX = Math.max(maxX, pos[0] + lw - 1);
                    maxY = Math.max(maxY, pos[1]);
                }
            }
            for (SelfLoopInfo loop : gap.labeledSelfLoops) {
                int lineOffset = 0;
                for (String line : loop.edge.labelLines) {
                    int lw = DisplayWidth.of(line);
                    if (lw == 0) {
                        continue;
                    }
                    int[] pos = labelPosition(gap, loop, loop.edge, lw, lineOffset++);
                    minX = Math.min(minX, pos[0]);
                    minY = Math.min(minY, pos[1]);
                    maxX = Math.max(maxX, pos[0] + lw - 1);
                    maxY = Math.max(maxY, pos[1]);
                }
            }
        }
        int contentWidth = maxX - minX + 1;
        int titleMax = maxWidth(titleLines);
        int extraLeft = titleMax > contentWidth ? (titleMax - contentWidth) / 2 : 0;
        shiftX = -minX + extraLeft;
        shiftY = -minY;
        finalWidth = Math.max(contentWidth, titleMax);
        diagramTop = titleLines.isEmpty() ? 0 : titleLines.size() + 1;
    }

    private int[] labelPosition(GapInfo gap, Object entry, EdgeInfo edge, int lineWidth, int lineOffset) {
        if (vertical) {
            int c1;
            int c2;
            if (entry instanceof Link link) {
                c1 = link.c1;
                c2 = link.c2;
            } else {
                SelfLoopInfo loop = (SelfLoopInfo) entry;
                c1 = loop.c1;
                c2 = loop.c2;
            }
            int row = gap.routeStart + gap.laneCount + (entry instanceof Link link ? link.labelRowIdx
                    : ((SelfLoopInfo) entry).labelRowIdx) + lineOffset;
            int p = gapP(gap.index, row);
            int x;
            if (entry instanceof Link link && link.c1 == link.c2) {
                x = c1 + 2;
            } else {
                x = Math.floorDiv(c1 + c2, 2) - lineWidth / 2;
            }
            return new int[] {x, p};
        }
        int labelStartLogical = gap.routeStart + gap.laneCount;
        int labelAreaWidth = gap.maxLabelW + 2;
        int left = Math.min(gapP(gap.index, labelStartLogical),
                gapP(gap.index, labelStartLogical + labelAreaWidth - 1));
        int x = left + 1 + (gap.maxLabelW - lineWidth) / 2;
        int row;
        if (entry instanceof Link link) {
            row = link.c2;
        } else {
            SelfLoopInfo loop = (SelfLoopInfo) entry;
            row = Math.floorDiv(loop.c1 + loop.c2, 2);
        }
        if (vertical) {
            return new int[] {x, row};
        }
        return new int[] {x, row};
    }

    // ---- drawing ----

    private int canvasX(int p, int c) {
        return (vertical ? c : p) + shiftX;
    }

    private int canvasY(int p, int c) {
        return (vertical ? p : c) + shiftY + diagramTop;
    }

    private void primaryLine(TextCanvas canvas, int c, int p1, int p2, LineStyle style) {
        if (vertical) {
            canvas.vline(canvasX(p1, c), canvasY(p1, c), canvasY(p2, c), style);
        } else {
            canvas.hline(canvasX(p1, c), canvasX(p2, c), canvasY(p1, c), style);
        }
    }

    private void crossLine(TextCanvas canvas, int p, int c1, int c2, LineStyle style) {
        if (vertical) {
            canvas.hline(canvasX(p, c1), canvasX(p, c2), canvasY(p, c1), style);
        } else {
            canvas.vline(canvasX(p, c1), canvasY(p, c1), canvasY(p, c2), style);
        }
    }

    private String draw() {
        TextCanvas canvas = new TextCanvas(charset);
        drawFrameBorders(canvas);
        drawDummyLines(canvas);
        drawEdgeLines(canvas);
        drawNodes(canvas);
        drawEdgeLabels(canvas);
        drawMarkers(canvas);
        drawFrameTitles(canvas);
        drawTitle(canvas);
        return canvas.render();
    }

    private void drawFrameBorders(TextCanvas canvas) {
        for (FrameInfo frame : frames) {
            int x = frame.x + shiftX;
            int y = frame.y + shiftY + diagramTop;
            canvas.drawBox(x, y, frame.w, frame.h, LineStyle.SOLID);
        }
    }

    private void drawDummyLines(TextCanvas canvas) {
        for (int r = 0; r <= maxLayer; r++) {
            int pStart = layers.get(r).isEmpty() ? 0 : layers.get(r).get(0).primaryStart;
            int pSize = 0;
            for (Item item : layers.get(r)) {
                pSize = Math.max(pSize, item.primarySize);
            }
            if (pSize <= 0) {
                continue;
            }
            for (Item item : layers.get(r)) {
                if (item.node == null && item.dummyEdge.visible()) {
                    primaryLine(canvas, item.crossCenter, pStart, pStart + pSize - 1,
                            item.dummyEdge.lineStyle);
                }
            }
        }
    }

    private record BorderArm(int borderP, int armMask) {
    }

    private BorderArm borderArm(NodeInfo node, int gapIndex, int portCross) {
        GapInfo gap = gaps.get(gapIndex);
        int gapStart = gap.startP;
        int gapEnd = gap.startP + gap.size - 1;
        int nodeLow;
        int nodeHigh;
        if (vertical) {
            nodeLow = node.y;
            nodeHigh = node.y + node.h - 1;
        } else {
            nodeLow = node.x;
            nodeHigh = node.x + node.w - 1;
        }
        if (nodeHigh < gapStart) {
            return new BorderArm(nodeHigh, vertical ? TextCanvas.D : TextCanvas.R);
        }
        if (nodeLow > gapEnd) {
            return new BorderArm(nodeLow, vertical ? TextCanvas.U : TextCanvas.L);
        }
        // 通常は層の境界に接するため到達しない。念のため近い側へ付ける
        int toStart = Math.abs(nodeLow - gapStart);
        int toEnd = Math.abs(nodeHigh - gapEnd);
        if (toStart <= toEnd) {
            return new BorderArm(nodeLow, vertical ? TextCanvas.U : TextCanvas.L);
        }
        return new BorderArm(nodeHigh, vertical ? TextCanvas.D : TextCanvas.R);
    }

    private void addBorderArm(TextCanvas canvas, BorderArm arm, int portCross) {
        if (vertical) {
            canvas.addLine(portCross + shiftX, arm.borderP + shiftY + diagramTop, arm.armMask, LineStyle.SOLID);
        } else {
            canvas.addLine(arm.borderP + shiftX, portCross + shiftY + diagramTop, arm.armMask, LineStyle.SOLID);
        }
    }

    private void drawEdgeLines(TextCanvas canvas) {
        for (GapInfo gap : gaps) {
            for (Link link : gap.links) {
                if (!link.edge.visible()) {
                    continue;
                }
                drawLinkLines(canvas, gap, link);
            }
            for (SelfLoopInfo loop : gap.selfLoops) {
                if (loop.edge.visible()) {
                    drawSelfLoopLines(canvas, gap, loop);
                }
            }
        }
    }

    private void drawLinkLines(TextCanvas canvas, GapInfo gap, Link link) {
        EdgeInfo edge = link.edge;
        LineStyle style = edge.lineStyle;
        int gs = link.src.layer == gap.index ? 0 : gap.size - 1;
        int gt = link.dst.layer == gap.index ? 0 : gap.size - 1;
        int ps = gapP(gap.index, gs);
        int pt = gapP(gap.index, gt);
        int c1 = link.c1;
        int c2 = link.c2;
        if (link.src.node != null) {
            addBorderArm(canvas, borderArm(link.src.node, gap.index, c1), c1);
        }
        if (link.dst.node != null && edge.endMarker == Marker.NONE) {
            addBorderArm(canvas, borderArm(link.dst.node, gap.index, c2), c2);
        }
        if (c1 == c2) {
            primaryLine(canvas, c1, ps, pt, style);
            return;
        }
        int laneRow = gap.routeStart + link.laneIdx;
        int laneP = gapP(gap.index, laneRow);
        primaryLine(canvas, c1, ps, laneP, style);
        crossLine(canvas, laneP, c1, c2, style);
        primaryLine(canvas, c2, laneP, pt, style);
    }

    private void drawSelfLoopLines(TextCanvas canvas, GapInfo gap, SelfLoopInfo loop) {
        EdgeInfo edge = loop.edge;
        LineStyle style = edge.lineStyle;
        int p0 = gapP(gap.index, 0);
        int laneP = gapP(gap.index, gap.routeStart + loop.laneIdx);
        addBorderArm(canvas, borderArm(loop.nodeItem.node, gap.index, loop.c1), loop.c1);
        if (edge.endMarker == Marker.NONE) {
            addBorderArm(canvas, borderArm(loop.nodeItem.node, gap.index, loop.c2), loop.c2);
        }
        primaryLine(canvas, loop.c1, p0, laneP, style);
        crossLine(canvas, laneP, loop.c1, loop.c2, style);
        primaryLine(canvas, loop.c2, laneP, p0, style);
    }

    private void drawNodes(TextCanvas canvas) {
        for (NodeInfo node : nodes) {
            int x = node.x + shiftX;
            int y = node.y + shiftY + diagramTop;
            canvas.drawBox(x, y, node.w, node.h, LineStyle.SOLID);
            if (node.rounded && !ascii) {
                canvas.putGlyph(x, y, "╭");
                canvas.putGlyph(x + node.w - 1, y, "╮");
                canvas.putGlyph(x, y + node.h - 1, "╰");
                canvas.putGlyph(x + node.w - 1, y + node.h - 1, "╯");
            }
            int innerW = node.w - 2;
            int innerH = node.h - 2;
            int startY = y + 1 + Math.max(0, (innerH - node.lines.size()) / 2);
            for (int i = 0; i < node.lines.size(); i++) {
                String line = node.lines.get(i);
                if (line.isEmpty()) {
                    continue;
                }
                int lw = DisplayWidth.of(line);
                int lx = x + 1 + Math.max(0, (innerW - lw) / 2);
                canvas.put(lx, startY + i, line);
            }
        }
    }

    private void drawEdgeLabels(TextCanvas canvas) {
        for (GapInfo gap : gaps) {
            for (Link link : gap.labeledLinks) {
                int lineOffset = 0;
                for (String line : link.edge.labelLines) {
                    int lw = DisplayWidth.of(line);
                    if (lw == 0) {
                        continue;
                    }
                    int[] pos = labelPosition(gap, link, link.edge, lw, lineOffset++);
                    if (vertical) {
                        canvas.put(canvasX(pos[1], pos[0]), canvasY(pos[1], pos[0]), line);
                    } else {
                        canvas.put(canvasX(pos[0], pos[1]), canvasY(pos[0], pos[1]), line);
                    }
                }
            }
            for (SelfLoopInfo loop : gap.labeledSelfLoops) {
                int lineOffset = 0;
                for (String line : loop.edge.labelLines) {
                    int lw = DisplayWidth.of(line);
                    if (lw == 0) {
                        continue;
                    }
                    int[] pos = labelPosition(gap, loop, loop.edge, lw, lineOffset++);
                    if (vertical) {
                        canvas.put(canvasX(pos[1], pos[0]), canvasY(pos[1], pos[0]), line);
                    } else {
                        canvas.put(canvasX(pos[0], pos[1]), canvasY(pos[0], pos[1]), line);
                    }
                }
            }
        }
    }

    private void drawMarkers(TextCanvas canvas) {
        for (GapInfo gap : gaps) {
            for (Link link : gap.links) {
                if (!link.edge.visible()) {
                    continue;
                }
                EdgeInfo edge = link.edge;
                int gs = link.src.layer == gap.index ? 0 : gap.size - 1;
                int gt = link.dst.layer == gap.index ? 0 : gap.size - 1;
                int ps = gapP(gap.index, gs);
                int pt = gapP(gap.index, gt);
                if (link.first && edge.startMarker != Marker.NONE) {
                    String glyph = markerGlyph(edge.startMarker, Integer.signum(ps - pt));
                    if (glyph != null) {
                        putPc(canvas, ps, link.c1, glyph);
                    }
                }
                if (link.last && edge.endMarker != Marker.NONE) {
                    String glyph = markerGlyph(edge.endMarker, Integer.signum(pt - ps));
                    if (glyph != null) {
                        putPc(canvas, pt, link.c2, glyph);
                    }
                }
            }
            for (SelfLoopInfo loop : gap.selfLoops) {
                if (!loop.edge.visible()) {
                    continue;
                }
                EdgeInfo edge = loop.edge;
                int p0 = gapP(gap.index, 0);
                int laneP = gapP(gap.index, gap.routeStart + loop.laneIdx);
                int dir = Integer.signum(p0 - laneP);
                if (edge.startMarker != Marker.NONE) {
                    String glyph = markerGlyph(edge.startMarker, dir);
                    if (glyph != null) {
                        putPc(canvas, p0, loop.c1, glyph);
                    }
                }
                if (edge.endMarker != Marker.NONE) {
                    String glyph = markerGlyph(edge.endMarker, dir);
                    if (glyph != null) {
                        putPc(canvas, p0, loop.c2, glyph);
                    }
                }
            }
        }
    }

    private void putPc(TextCanvas canvas, int p, int c, String glyph) {
        canvas.putGlyph(canvasX(p, c), canvasY(p, c), glyph);
    }

    private String markerGlyph(Marker marker, int primaryDirection) {
        return switch (marker) {
            case NONE -> null;
            case CIRCLE -> ascii ? "o" : "○";
            case CROSS -> ascii ? "x" : "✕";
            case ARROW -> {
                boolean positive = primaryDirection > 0;
                if (vertical) {
                    yield positive ? (ascii ? "v" : "▼") : (ascii ? "^" : "▲");
                }
                yield positive ? (ascii ? ">" : "▶") : (ascii ? "<" : "◀");
            }
        };
    }

    private void drawFrameTitles(TextCanvas canvas) {
        for (FrameInfo frame : frames) {
            int x = frame.x + shiftX;
            int y = frame.y + shiftY + diagramTop;
            for (int i = 0; i < frame.titleLines.size(); i++) {
                String line = frame.titleLines.get(i);
                if (line.isEmpty()) {
                    continue;
                }
                if (i == 0) {
                    canvas.put(x + 2, y, " " + line + " ");
                } else {
                    canvas.put(x + 2, y + i, line);
                }
            }
        }
    }

    private void drawTitle(TextCanvas canvas) {
        for (int i = 0; i < titleLines.size(); i++) {
            String line = titleLines.get(i);
            if (line.isEmpty()) {
                continue;
            }
            int lw = DisplayWidth.of(line);
            canvas.put((finalWidth - lw) / 2, i, line);
        }
    }
}
