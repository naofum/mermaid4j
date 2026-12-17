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
package io.github.naofum.mermaid4j.internal.layout;

import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Pt;
import io.github.naofum.mermaid4j.internal.geom.Rect;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 階層グラフレイアウト（Sugiyama 系）。自己ループは層化から除外し、経路生成側で扱う。
 */
public final class LayeredLayout {

    /** レイアウト対象のノード。 */
    public record LNode(String id, double width, double height) {
    }

    /** レイアウト対象のエッジ。index は一意。minLength は層間の最小長（1 以上）。 */
    public record LEdge(int index, String from, String to, int minLength) {
        public LEdge {
            if (minLength < 1) {
                minLength = 1;
            }
        }

        public LEdge(int index, String from, String to) {
            this(index, from, to, 1);
        }
    }

    /**
     * エッジの付加情報。
     *
     * @param forward 元の from が to より前の層にあるか（自己ループは false）
     * @param vias    from から to へ向かう途中のダミー点（最終座標）
     */
    public record EdgePath(boolean forward, List<Pt> vias) {
        public EdgePath {
            vias = List.copyOf(vias);
        }
    }

    /** レイアウト結果。 */
    public record Result(Map<String, Rect> rects, Map<Integer, EdgePath> edges) {
    }

    private static final double NODE_GAP_U = 28.0;
    private static final double RANK_GAP_V = 54.0;
    private static final int ORDER_ITERATIONS = 10;
    private static final int RELAX_ITERATIONS = 60;

    private LayeredLayout() {
    }

    /**
     * レイアウトを実行する。
     */
    public static Result layout(List<LNode> nodes, List<LEdge> edges, LayoutDirection direction, RenderContext ctx) {
        return layout(nodes, edges, direction, ctx, NODE_GAP_U, RANK_GAP_V);
    }

    /**
     * ノード間隔と層間隔を指定してレイアウトを実行する。
     */
    public static Result layout(List<LNode> nodes, List<LEdge> edges, LayoutDirection direction, RenderContext ctx,
                                double nodeGapU, double rankGapV) {
        if (!Double.isFinite(nodeGapU) || nodeGapU < 0 || !Double.isFinite(rankGapV) || rankGapV < 0) {
            throw new IllegalArgumentException("Invalid layout gap");
        }
        if (nodes.isEmpty()) {
            return new Result(Map.of(), Map.of());
        }
        int n = nodes.size();
        int m = edges.size();
        Map<String, Integer> idToIndex = new HashMap<>();
        for (int i = 0; i < n; i++) {
            idToIndex.put(nodes.get(i).id(), i);
        }
        boolean horizontal = direction.horizontal();
        double[] nodeSu = new double[n];
        double[] nodeSv = new double[n];
        for (int i = 0; i < n; i++) {
            LNode node = nodes.get(i);
            nodeSu[i] = horizontal ? node.height() : node.width();
            nodeSv[i] = horizontal ? node.width() : node.height();
        }
        int[] from = new int[m];
        int[] to = new int[m];
        boolean[] self = new boolean[m];
        boolean[] reversed = new boolean[m];
        List<List<Integer>> outOriginal = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            outOriginal.add(new ArrayList<>());
        }
        for (int e = 0; e < m; e++) {
            Integer f = idToIndex.get(edges.get(e).from());
            Integer t = idToIndex.get(edges.get(e).to());
            if (f == null || t == null) {
                throw new IllegalArgumentException("Edge endpoint is not a layout node: " + edges.get(e));
            }
            from[e] = f;
            to[e] = t;
            if (f.intValue() == t.intValue()) {
                self[e] = true;
            } else {
                outOriginal.get(f).add(e);
            }
        }

        // 1. 循環除去（DFS の後退エッジを反転）
        int[] state = new int[n];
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
                List<Integer> out = outOriginal.get(u);
                if (frame[1] < out.size()) {
                    int e = out.get(frame[1]++);
                    int v = to[e];
                    if (state[v] == 0) {
                        state[v] = 1;
                        stack.push(new int[] {v, 0});
                    } else if (state[v] == 1) {
                        // 後退エッジ: 反転する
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

        // 2. トポロジカル順と層割り当て（最長パス）
        int[] indegree = new int[n];
        List<List<Integer>> outOriented = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            outOriented.add(new ArrayList<>());
        }
        for (int e = 0; e < m; e++) {
            if (self[e]) {
                continue;
            }
            outOriented.get(from[e]).add(e);
            indegree[to[e]]++;
        }
        java.util.PriorityQueue<Integer> ready = new java.util.PriorityQueue<>();
        for (int i = 0; i < n; i++) {
            if (indegree[i] == 0) {
                ready.add(i);
            }
        }
        List<Integer> topo = new ArrayList<>(n);
        while (!ready.isEmpty()) {
            int u = ready.poll();
            topo.add(u);
            for (int e : outOriented.get(u)) {
                int v = to[e];
                if (--indegree[v] == 0) {
                    ready.add(v);
                }
            }
        }
        if (topo.size() != n) {
            throw new IllegalStateException("Cycle removal failed");
        }
        int[] rank = new int[n];
        for (int u : topo) {
            for (int e : outOriented.get(u)) {
                int v = to[e];
                int needed = rank[u] + edges.get(e).minLength();
                if (rank[v] < needed) {
                    rank[v] = needed;
                }
            }
        }
        int maxRank = 0;
        for (int r : rank) {
            maxRank = Math.max(maxRank, r);
        }

        // 3. ダミーノードとチェーン
        int initialCapacity = n + m * Math.max(1, maxRank) + 8;
        int[] itemLayer = new int[initialCapacity];
        double[] itemSu = new double[initialCapacity];
        boolean[] dummy = new boolean[initialCapacity];
        for (int i = 0; i < n; i++) {
            itemLayer[i] = rank[i];
            itemSu[i] = nodeSu[i];
        }
        int itemCount = n;
        List<List<Integer>> chains = new ArrayList<>(m);
        for (int e = 0; e < m; e++) {
            chains.add(null);
        }
        for (int e = 0; e < m; e++) {
            if (self[e]) {
                continue;
            }
            int u = from[e];
            int v = to[e];
            int ru = rank[u];
            int rv = rank[v];
            List<Integer> chain = new ArrayList<>();
            chain.add(u);
            for (int r = ru + 1; r < rv; r++) {
                if (itemCount >= itemLayer.length) {
                    int newCap = itemLayer.length * 2;
                    itemLayer = Arrays.copyOf(itemLayer, newCap);
                    itemSu = Arrays.copyOf(itemSu, newCap);
                    dummy = Arrays.copyOf(dummy, newCap);
                }
                int id = itemCount++;
                itemLayer[id] = r;
                itemSu[id] = 0.0;
                dummy[id] = true;
                chain.add(id);
            }
            chain.add(v);
            chains.set(e, chain);
        }
        itemLayer = Arrays.copyOf(itemLayer, itemCount);
        itemSu = Arrays.copyOf(itemSu, itemCount);
        dummy = Arrays.copyOf(dummy, itemCount);

        List<List<Integer>> prevN = new ArrayList<>(itemCount);
        List<List<Integer>> nextN = new ArrayList<>(itemCount);
        for (int i = 0; i < itemCount; i++) {
            prevN.add(new ArrayList<>());
            nextN.add(new ArrayList<>());
        }
        for (int e = 0; e < m; e++) {
            List<Integer> chain = chains.get(e);
            if (chain == null) {
                continue;
            }
            for (int i = 0; i + 1 < chain.size(); i++) {
                int a = chain.get(i);
                int b = chain.get(i + 1);
                nextN.get(a).add(b);
                prevN.get(b).add(a);
            }
        }
        List<List<Integer>> layerItems = new ArrayList<>(maxRank + 1);
        for (int r = 0; r <= maxRank; r++) {
            layerItems.add(new ArrayList<>());
        }
        for (int i = 0; i < itemCount; i++) {
            layerItems.get(itemLayer[i]).add(i);
        }

        // 4. 層内順序（重心法）
        List<List<Integer>> orders = new ArrayList<>(maxRank + 1);
        int[] pos = new int[itemCount];
        for (int r = 0; r <= maxRank; r++) {
            orders.add(new ArrayList<>());
        }
        // 初期順序: 層 0 はアイテム番号順、以降は前層の重心
        List<Integer> layer0 = new ArrayList<>(layerItems.get(0));
        layer0.sort(Comparator.naturalOrder());
        orders.set(0, layer0);
        for (int i = 0; i < layer0.size(); i++) {
            pos[layer0.get(i)] = i;
        }
        for (int r = 1; r <= maxRank; r++) {
            List<Integer> layer = new ArrayList<>(layerItems.get(r));
            Map<Integer, Double> key = new HashMap<>();
            for (int item : layer) {
                double sum = 0;
                int count = 0;
                for (int nb : prevN.get(item)) {
                    sum += pos[nb];
                    count++;
                }
                key.put(item, count == 0 ? (double) item : sum / count);
            }
            layer.sort(Comparator.<Integer>comparingDouble(key::get).thenComparingInt(x -> x));
            orders.set(r, layer);
            for (int i = 0; i < layer.size(); i++) {
                pos[layer.get(i)] = i;
            }
        }
        long bestCross = countCrossings(orders, chains, itemLayer, maxRank);
        List<List<Integer>> bestOrders = copyOrders(orders);
        for (int iter = 0; iter < ORDER_ITERATIONS; iter++) {
            ctx.checkDeadline();
            // 下向きスイープ
            for (int r = 1; r <= maxRank; r++) {
                reorderLayer(orders.get(r), prevN, pos);
                List<Integer> layer = orders.get(r);
                for (int i = 0; i < layer.size(); i++) {
                    pos[layer.get(i)] = i;
                }
            }
            // 上向きスイープ
            for (int r = maxRank - 1; r >= 0; r--) {
                reorderLayer(orders.get(r), nextN, pos);
                List<Integer> layer = orders.get(r);
                for (int i = 0; i < layer.size(); i++) {
                    pos[layer.get(i)] = i;
                }
            }
            long cross = countCrossings(orders, chains, itemLayer, maxRank);
            if (cross < bestCross) {
                bestCross = cross;
                bestOrders = copyOrders(orders);
            }
        }
        orders = bestOrders;
        for (int r = 0; r <= maxRank; r++) {
            List<Integer> layer = orders.get(r);
            for (int i = 0; i < layer.size(); i++) {
                pos[layer.get(i)] = i;
            }
        }

        // 5. 層内方向（u）の座標割当
        double[] center = new double[itemCount];
        for (int r = 0; r <= maxRank; r++) {
            double cursor = 0;
            for (int item : orders.get(r)) {
                center[item] = cursor + itemSu[item] / 2.0;
                cursor += itemSu[item] + nodeGapU;
            }
        }
        for (int cycle = 0; cycle < 4; cycle++) {
            ctx.checkDeadline();
            for (int r = 1; r <= maxRank; r++) {
                List<Integer> layer = orders.get(r);
                for (int item : layer) {
                    List<Integer> nbs = prevN.get(item);
                    if (!nbs.isEmpty()) {
                        double sum = 0;
                        for (int nb : nbs) {
                            sum += center[nb];
                        }
                        center[item] = sum / nbs.size();
                    }
                }
                relaxLayer(layer, center, itemSu, nodeGapU);
            }
            for (int r = maxRank - 1; r >= 0; r--) {
                List<Integer> layer = orders.get(r);
                for (int item : layer) {
                    List<Integer> nbs = nextN.get(item);
                    if (!nbs.isEmpty()) {
                        double sum = 0;
                        for (int nb : nbs) {
                            sum += center[nb];
                        }
                        center[item] = sum / nbs.size();
                    }
                }
                relaxLayer(layer, center, itemSu, nodeGapU);
            }
        }
        for (int r = 0; r <= maxRank; r++) {
            relaxLayer(orders.get(r), center, itemSu, nodeGapU);
        }
        double minLeft = Double.POSITIVE_INFINITY;
        for (int i = 0; i < itemCount; i++) {
            minLeft = Math.min(minLeft, center[i] - itemSu[i] / 2.0);
        }
        if (!Double.isFinite(minLeft)) {
            minLeft = 0;
        }
        for (int i = 0; i < itemCount; i++) {
            center[i] -= minLeft;
        }

        // 6. 層の進行方向（v）の座標割当
        double[] layerThickness = new double[maxRank + 1];
        for (int i = 0; i < n; i++) {
            int r = itemLayer[i];
            layerThickness[r] = Math.max(layerThickness[r], nodeSv[i]);
        }
        double[] layerTopV = new double[maxRank + 1];
        double cursorV = 0;
        for (int r = 0; r <= maxRank; r++) {
            layerTopV[r] = cursorV;
            cursorV += layerThickness[r] + rankGapV;
        }
        double totalV = Math.max(0, cursorV - rankGapV);

        double[] itemV = new double[itemCount];
        for (int i = 0; i < itemCount; i++) {
            int r = itemLayer[i];
            double sv = dummy[i] ? 0.0 : nodeSv[i];
            itemV[i] = layerTopV[r] + (layerThickness[r] - sv) / 2.0;
        }

        // 7. 最終座標への変換
        Map<String, Rect> rects = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            double uLeft = center[i] - nodeSu[i] / 2.0;
            double vTop = itemV[i];
            double sv = nodeSv[i];
            double x;
            double y;
            switch (direction) {
                case TB -> {
                    x = uLeft;
                    y = vTop;
                }
                case BT -> {
                    x = uLeft;
                    y = totalV - vTop - sv;
                }
                case LR -> {
                    x = vTop;
                    y = uLeft;
                }
                default -> { // RL
                    x = totalV - vTop - sv;
                    y = uLeft;
                }
            }
            LNode node = nodes.get(i);
            rects.put(node.id(), new Rect(x, y, node.width(), node.height()));
        }
        Map<Integer, EdgePath> edgePaths = new LinkedHashMap<>();
        for (int e = 0; e < m; e++) {
            LEdge edge = edges.get(e);
            if (self[e]) {
                edgePaths.put(edge.index(), new EdgePath(false, List.of()));
                continue;
            }
            List<Integer> chain = chains.get(e);
            List<Pt> vias = new ArrayList<>();
            for (int i = 1; i + 1 < chain.size(); i++) {
                int item = chain.get(i);
                double u = center[item];
                double v = itemV[item];
                vias.add(transformPoint(direction, u, v, totalV));
            }
            if (reversed[e]) {
                java.util.Collections.reverse(vias);
                edgePaths.put(edge.index(), new EdgePath(false, vias));
            } else {
                edgePaths.put(edge.index(), new EdgePath(true, vias));
            }
        }
        return new Result(rects, edgePaths);
    }

    private static Pt transformPoint(LayoutDirection direction, double u, double v, double totalV) {
        return switch (direction) {
            case TB -> new Pt(u, v);
            case BT -> new Pt(u, totalV - v);
            case LR -> new Pt(v, u);
            case RL -> new Pt(totalV - v, u);
        };
    }

    private static void reorderLayer(List<Integer> layer, List<List<Integer>> neighborLists, int[] pos) {
        Map<Integer, Double> key = new HashMap<>();
        Map<Integer, Integer> oldPos = new HashMap<>();
        for (int i = 0; i < layer.size(); i++) {
            int item = layer.get(i);
            oldPos.put(item, i);
            double sum = 0;
            int count = 0;
            for (int nb : neighborLists.get(item)) {
                sum += pos[nb];
                count++;
            }
            key.put(item, count == 0 ? (double) i : sum / count);
        }
        layer.sort(Comparator.<Integer>comparingDouble(key::get)
                .thenComparingInt(oldPos::get)
                .thenComparingInt(x -> x));
    }

    private static void relaxLayer(List<Integer> layer, double[] center, double[] itemSu, double nodeGapU) {
        int size = layer.size();
        for (int iter = 0; iter < RELAX_ITERATIONS; iter++) {
            for (int i = 0; i + 1 < size; i++) {
                int a = layer.get(i);
                int b = layer.get(i + 1);
                double required = center[a] + itemSu[a] / 2.0 + nodeGapU + itemSu[b] / 2.0;
                double overlap = required - center[b];
                if (overlap > 0) {
                    center[a] -= overlap / 2.0;
                    center[b] += overlap / 2.0;
                }
            }
        }
    }

    private static List<List<Integer>> copyOrders(List<List<Integer>> orders) {
        List<List<Integer>> copy = new ArrayList<>(orders.size());
        for (List<Integer> layer : orders) {
            copy.add(new ArrayList<>(layer));
        }
        return copy;
    }

    /**
     * 隣接層間の交差数を数える（同じ端点を共有する組は交差に含めない）。
     */
    private static long countCrossings(List<List<Integer>> orders, List<List<Integer>> chains, int[] itemLayer,
                                       int maxRank) {
        if (maxRank <= 0) {
            return 0;
        }
        long total = 0;
        // 層ごとに、隣接層へのセグメント (uPos, vPos) を集める
        @SuppressWarnings("unchecked")
        List<int[]>[] segments = new List[maxRank];
        for (int r = 0; r < maxRank; r++) {
            segments[r] = new ArrayList<>();
        }
        int maxItems = 0;
        for (int item : itemLayer) {
            maxItems = Math.max(maxItems, item + 1);
        }
        for (List<Integer> layer : orders) {
            if (!layer.isEmpty()) {
                maxItems = Math.max(maxItems, java.util.Collections.max(layer) + 1);
            }
        }
        int[] positions = new int[maxItems];
        for (List<Integer> layer : orders) {
            for (int i = 0; i < layer.size(); i++) {
                positions[layer.get(i)] = i;
            }
        }
        for (List<Integer> chain : chains) {
            if (chain == null) {
                continue;
            }
            for (int i = 0; i + 1 < chain.size(); i++) {
                int a = chain.get(i);
                int b = chain.get(i + 1);
                int r = itemLayer[a];
                if (r >= 0 && r < maxRank) {
                    segments[r].add(new int[] {positions[a], positions[b]});
                }
            }
        }
        for (int r = 0; r < maxRank; r++) {
            total += countPairCrossings(segments[r], orders.get(r + 1).size());
        }
        return total;
    }

    private static long countPairCrossings(List<int[]> segments, int rightLayerSize) {
        if (segments.size() < 2) {
            return 0;
        }
        segments.sort((a, b) -> {
            if (a[0] != b[0]) {
                return Integer.compare(a[0], b[0]);
            }
            return Integer.compare(a[1], b[1]);
        });
        int size = Math.max(1, rightLayerSize);
        int[] bit = new int[size + 1];
        long crossings = 0;
        long previous = 0;
        int i = 0;
        while (i < segments.size()) {
            int j = i;
            int u = segments.get(i)[0];
            while (j < segments.size() && segments.get(j)[0] == u) {
                j++;
            }
            for (int k = i; k < j; k++) {
                int v = segments.get(k)[1];
                // 以前の層のセグメントのうち、v より大きい終点を持つもの
                long leq = bitSum(bit, v + 1);
                crossings += previous - leq;
            }
            for (int k = i; k < j; k++) {
                int v = segments.get(k)[1];
                bitAdd(bit, v + 1, 1);
                previous++;
            }
            i = j;
        }
        return crossings;
    }

    private static void bitAdd(int[] bit, int idx, int delta) {
        for (int i = idx; i < bit.length; i += i & -i) {
            bit[i] += delta;
        }
    }

    private static long bitSum(int[] bit, int idx) {
        long sum = 0;
        for (int i = idx; i > 0; i -= i & -i) {
            sum += bit[i];
        }
        return sum;
    }
}
