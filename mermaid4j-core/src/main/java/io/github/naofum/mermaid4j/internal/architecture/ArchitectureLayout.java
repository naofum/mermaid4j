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
package io.github.naofum.mermaid4j.internal.architecture;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Pt;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.EllipseNode;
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
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Architecture 図のレイアウトとシーン構築。
 */
public final class ArchitectureLayout {

    private static final double SERVICE_LABEL_WRAP = 140.0;
    private static final double SERVICE_LABEL_GAP = 4.0;
    private static final double SERVICE_BOX = 64.0;
    private static final double SERVICE_ICON = 32.0;
    private static final double GROUP_TITLE_WRAP = 180.0;
    private static final double JUNCTION_RADIUS = 7.0;
    private static final double GROUP_PAD = 14.0;
    private static final double GROUP_TOP = 10.0;
    private static final double GROUP_HEADER_ICON = 18.0;
    private static final double GROUP_HEADER_GAP = 6.0;
    private static final double GROUP_CONTENT_GAP = 16.0;
    private static final double GROUP_RADIUS = 10.0;
    private static final double SERVICE_RADIUS = 8.0;
    private static final double BOX_STROKE = 1.2;
    private static final double ICON_STROKE = 1.4;
    private static final double ICON_FILL_OPACITY = 0.16;
    private static final double ITEM_GAP = 36.0;
    private static final double LAYER_GAP = 80.0;
    private static final double COMPONENT_GAP = 64.0;
    private static final double SHELF_WIDTH = 960.0;
    private static final double EDGE_STROKE = 1.4;
    private static final double ARROW_LENGTH = 9.0;
    private static final double ARROW_HALF_WIDTH = 4.5;

    private ArchitectureLayout() {
    }

    private static final class ItemLayout {
        final ArchitectureGroup group;
        final ArchitectureNode node;
        final String id;
        final int line;
        final int column;
        final List<ItemLayout> children = new ArrayList<>();
        ItemLayout parentGroup;
        Rect rect;
        Rect boxRect;
        Rect labelRect;
        Rect headerRect;
        double naturalWidth;
        double naturalHeight;
        TextBlock titleBlock;
        double headerWidth;
        double headerHeight;
        double contentWidth;
        double contentHeight;
        double contentOffsetX;
        double contentOffsetY;
        ScopePlan scopePlan;

        ItemLayout(ArchitectureGroup group, ArchitectureNode node) {
            this.group = group;
            this.node = node;
            if (group != null) {
                this.id = group.id();
                this.line = group.line();
                this.column = group.column();
            } else {
                this.id = node.id();
                this.line = node.line();
                this.column = node.column();
            }
        }

        boolean isGroup() {
            return group != null;
        }

        boolean isJunction() {
            return node != null && !node.isService();
        }

        boolean isService() {
            return node != null && node.isService();
        }
    }

    private record Placement(ItemLayout item, double x, double y, double width, double height) {
    }

    private record ScopeEdge(int sourceIndex, int targetIndex, int horizontalHint, int verticalHint) {
    }

    private static final class DisjointSet {
        private final int[] parent;

        DisjointSet(int size) {
            parent = new int[size];
            for (int i = 0; i < size; i++) {
                parent[i] = i;
            }
        }

        int find(int index) {
            int current = index;
            while (parent[current] != current) {
                parent[current] = parent[parent[current]];
                current = parent[current];
            }
            return current;
        }

        void union(int a, int b) {
            int rootA = find(a);
            int rootB = find(b);
            if (rootA == rootB) {
                return;
            }
            if (rootA < rootB) {
                parent[rootB] = rootA;
            } else {
                parent[rootA] = rootB;
            }
        }
    }

    private static final class ScopePlan {
        final double width;
        final double height;
        final List<Placement> placements;

        ScopePlan(double width, double height, List<Placement> placements) {
            this.width = width;
            this.height = height;
            this.placements = List.copyOf(placements);
        }

        static ScopePlan empty() {
            return new ScopePlan(0.0, 0.0, List.of());
        }
    }

    private record EndpointKey(ItemLayout item, ArchitectureSide side) {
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
        final ArchitectureEdge edge;
        final ItemLayout sourceItem;
        final ItemLayout targetItem;
        final boolean sourceJunction;
        final boolean targetJunction;
        final ArchitectureSide sourceSide;
        final ArchitectureSide targetSide;
        double sourceFraction;
        double targetFraction;
        Pt sourcePort;
        Pt targetPort;
        List<Pt> route;

        EdgeLayout(ArchitectureEdge edge, ItemLayout sourceItem, boolean sourceJunction,
                   ItemLayout targetItem, boolean targetJunction, ArchitectureSide sourceSide,
                   ArchitectureSide targetSide) {
            this.edge = edge;
            this.sourceItem = sourceItem;
            this.sourceJunction = sourceJunction;
            this.targetItem = targetItem;
            this.targetJunction = targetJunction;
            this.sourceSide = sourceSide;
            this.targetSide = targetSide;
        }
    }

    /**
     * Architecture 図をレイアウトする。
     */
    public static DiagramLayout layout(ArchitectureModel model, RenderContext ctx) {
        return new Impl(model, ctx).run();
    }

    private static final class Impl {
        private final ArchitectureModel model;
        private final RenderContext ctx;
        private final ThemePalette palette;
        private final TextMeasurer measurer;
        private final List<RenderWarning> warnings;
        private final String fontFamily;
        private final FontSpec baseFont;
        private final FontSpec headerFont;
        private final Fill nodeFill;
        private final Fill nodeText;
        private final Fill clusterFill;
        private final Fill clusterText;
        private final Stroke nodeStroke;
        private final Stroke clusterStroke;
        private final Stroke edgeStroke;
        private final Map<String, ItemLayout> groupItems = new LinkedHashMap<>();
        private final Map<String, ItemLayout> nodeItems = new LinkedHashMap<>();
        private final List<ItemLayout> rootItems = new ArrayList<>();
        private final Map<ItemLayout, List<ArchitectureEdge>> ownerEdges = new IdentityHashMap<>();
        private final List<ArchitectureEdge> rootEdges = new ArrayList<>();
        private ScopePlan rootPlan;

        Impl(ArchitectureModel model, RenderContext ctx) {
            this.model = model;
            this.ctx = ctx;
            this.palette = ctx.palette();
            this.measurer = ctx.measurer();
            this.warnings = ctx.warnings();
            this.fontFamily = ctx.config().fontFamily();
            this.baseFont = ctx.baseFont();
            this.headerFont = ctx.baseFont().withBold(true);
            this.nodeFill = Fill.of(palette.nodeFill());
            this.nodeText = Fill.of(palette.nodeText());
            this.clusterFill = Fill.of(palette.clusterFill());
            this.clusterText = Fill.of(palette.clusterText());
            this.nodeStroke = Stroke.of(palette.nodeStroke(), BOX_STROKE);
            this.clusterStroke = Stroke.of(palette.clusterStroke(), BOX_STROKE);
            this.edgeStroke = Stroke.of(palette.line(), EDGE_STROKE);
        }

        DiagramLayout run() {
            buildTree();
            for (ItemLayout root : rootItems) {
                measure(root);
            }
            rootPlan = planScope(rootItems, rootEdges);
            placeScope(rootPlan, 0.0, 0.0);
            List<ItemLayout> groupOrder = new ArrayList<>();
            collectGroups(rootItems, groupOrder);
            List<EdgeLayout> edges = buildEdges();
            List<SceneNode> scene = new ArrayList<>();
            for (ItemLayout group : groupOrder) {
                renderGroupContainer(scene, group);
            }
            for (EdgeLayout edge : edges) {
                scene.add(edgeScene(edge));
            }
            for (ItemLayout group : groupOrder) {
                scene.add(groupHeaderScene(group));
            }
            for (ArchitectureNode node : model.nodes()) {
                renderNode(scene, nodeItems.get(node.id()));
            }
            return SceneOps.normalize(scene);
        }

        private void buildTree() {
            for (ArchitectureGroup group : model.groups()) {
                groupItems.put(group.id(), new ItemLayout(group, null));
            }
            for (ArchitectureNode node : model.nodes()) {
                nodeItems.put(node.id(), new ItemLayout(null, node));
            }
            for (ArchitectureGroup group : model.groups()) {
                ItemLayout item = groupItems.get(group.id());
                if (group.parentId() != null) {
                    ItemLayout parent = groupItems.get(group.parentId());
                    item.parentGroup = parent;
                    parent.children.add(item);
                } else {
                    rootItems.add(item);
                }
            }
            for (ArchitectureNode node : model.nodes()) {
                ItemLayout item = nodeItems.get(node.id());
                if (node.parentGroupId() != null) {
                    ItemLayout parent = groupItems.get(node.parentGroupId());
                    item.parentGroup = parent;
                    parent.children.add(item);
                } else {
                    rootItems.add(item);
                }
            }
            sortChildren(rootItems);
            for (ItemLayout group : groupItems.values()) {
                sortChildren(group.children);
            }
            for (ArchitectureEdge edge : model.edges()) {
                if (edge.sourceGroup() || edge.targetGroup()) {
                    continue;
                }
                ItemLayout source = nodeItems.get(edge.sourceId());
                ItemLayout target = nodeItems.get(edge.targetId());
                if (source == null || target == null || source.parentGroup != target.parentGroup) {
                    continue;
                }
                if (source.parentGroup == null) {
                    rootEdges.add(edge);
                } else {
                    ownerEdges.computeIfAbsent(source.parentGroup, key -> new ArrayList<>()).add(edge);
                }
            }
        }

        private void sortChildren(List<ItemLayout> items) {
            items.sort(Comparator.comparingInt((ItemLayout item) -> item.line)
                    .thenComparingInt(item -> item.column));
        }

        private void measure(ItemLayout item) {
            ctx.checkDeadline();
            if (item.isGroup()) {
                for (ItemLayout child : item.children) {
                    measure(child);
                }
                item.scopePlan = planScope(item.children, ownerEdges.get(item));
                item.contentWidth = item.scopePlan.width;
                item.contentHeight = item.scopePlan.height;
                List<String> titleLines = LabelNormalizer.normalize(item.group.title(), item.group.line(),
                        item.group.column(), warnings, measurer, headerFont, GROUP_TITLE_WRAP, true);
                item.titleBlock = TextBlock.measure(measurer, headerFont, titleLines);
                item.headerHeight = Math.max(GROUP_HEADER_ICON, item.titleBlock.height());
                item.headerWidth = GROUP_HEADER_ICON + GROUP_HEADER_GAP + item.titleBlock.width();
                item.naturalWidth = Math.max(item.contentWidth, item.headerWidth) + 2.0 * GROUP_PAD;
                item.naturalHeight = GROUP_TOP + item.headerHeight + GROUP_CONTENT_GAP
                        + item.contentHeight + GROUP_PAD;
                item.contentOffsetX = (item.naturalWidth - item.contentWidth) / 2.0;
                item.contentOffsetY = GROUP_TOP + item.headerHeight + GROUP_CONTENT_GAP;
                return;
            }
            if (item.isJunction()) {
                item.naturalWidth = JUNCTION_RADIUS * 2.0;
                item.naturalHeight = JUNCTION_RADIUS * 2.0;
                return;
            }
            List<String> lines = LabelNormalizer.normalize(item.node.title(), item.node.line(),
                    item.node.column(), warnings, measurer, baseFont, SERVICE_LABEL_WRAP, true);
            item.titleBlock = TextBlock.measure(measurer, baseFont, lines);
            item.naturalWidth = Math.max(SERVICE_BOX, item.titleBlock.width());
            item.naturalHeight = SERVICE_BOX + SERVICE_LABEL_GAP + item.titleBlock.height();
        }

        private ScopePlan planScope(List<ItemLayout> items, List<ArchitectureEdge> edges) {
            if (items.isEmpty()) {
                return ScopePlan.empty();
            }
            ctx.checkDeadline();
            int n = items.size();
            Map<ItemLayout, Integer> index = new IdentityHashMap<>();
            for (int i = 0; i < n; i++) {
                index.put(items.get(i), i);
            }
            List<List<Integer>> adjacency = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                adjacency.add(new ArrayList<>());
            }
            List<ArchitectureEdge> scopeEdges = edges == null ? List.of() : edges;
            List<ScopeEdge> indexedEdges = new ArrayList<>();
            for (ArchitectureEdge edge : scopeEdges) {
                Integer si = index.get(nodeItems.get(edge.sourceId()));
                Integer ti = index.get(nodeItems.get(edge.targetId()));
                if (si == null || ti == null) {
                    continue;
                }
                adjacency.get(si).add(ti);
                adjacency.get(ti).add(si);
                indexedEdges.add(new ScopeEdge(si, ti,
                        horizontalHint(edge.sourceSide(), edge.targetSide()),
                        verticalHint(edge.sourceSide(), edge.targetSide())));
            }
            boolean[] visited = new boolean[n];
            List<ComponentPlan> components = new ArrayList<>();
            for (int start = 0; start < n; start++) {
                if (visited[start]) {
                    continue;
                }
                List<Integer> queue = new ArrayList<>();
                queue.add(start);
                visited[start] = true;
                int head = 0;
                List<Integer> componentIndices = new ArrayList<>();
                while (head < queue.size()) {
                    int current = queue.get(head++);
                    componentIndices.add(current);
                    for (int neighbor : adjacency.get(current)) {
                        if (!visited[neighbor]) {
                            visited[neighbor] = true;
                            queue.add(neighbor);
                        }
                    }
                }
                componentIndices.sort(Integer::compareTo);
                components.add(layoutComponent(items, componentIndices, indexedEdges));
            }
            List<Placement> placements = new ArrayList<>();
            double shelfX = 0.0;
            double shelfY = 0.0;
            double rowHeight = 0.0;
            double maxWidth = 0.0;
            for (ComponentPlan component : components) {
                ctx.checkDeadline();
                if (shelfX > 0.0 && shelfX + component.width > SHELF_WIDTH + 1e-9) {
                    shelfY += rowHeight + COMPONENT_GAP;
                    shelfX = 0.0;
                    rowHeight = 0.0;
                }
                for (Placement placement : component.placements) {
                    placements.add(new Placement(placement.item(), shelfX + placement.x(),
                            shelfY + placement.y(), placement.width(), placement.height()));
                }
                maxWidth = Math.max(maxWidth, shelfX + component.width);
                rowHeight = Math.max(rowHeight, component.height);
                shelfX += component.width + COMPONENT_GAP;
            }
            double totalHeight = shelfY + rowHeight;
            return new ScopePlan(maxWidth, totalHeight, placements);
        }

        private ComponentPlan layoutComponent(List<ItemLayout> items, List<Integer> componentIndices,
                                               List<ScopeEdge> allEdges) {
            int n = componentIndices.size();
            int[] localOf = new int[items.size()];
            for (int i = 0; i < localOf.length; i++) {
                localOf[i] = -1;
            }
            for (int local = 0; local < n; local++) {
                localOf[componentIndices.get(local)] = local;
            }
            List<ScopeEdge> edges = new ArrayList<>();
            for (ScopeEdge edge : allEdges) {
                int si = localOf[edge.sourceIndex()];
                int ti = localOf[edge.targetIndex()];
                if (si >= 0 && ti >= 0) {
                    edges.add(new ScopeEdge(si, ti, edge.horizontalHint(), edge.verticalHint()));
                }
            }
            DisjointSet columns = new DisjointSet(n);
            DisjointSet rows = new DisjointSet(n);
            for (ScopeEdge edge : edges) {
                if (edge.horizontalHint() == 0) {
                    columns.union(edge.sourceIndex(), edge.targetIndex());
                }
                if (edge.verticalHint() == 0) {
                    rows.union(edge.sourceIndex(), edge.targetIndex());
                }
            }
            int[] rankX = axisRanks(n, edges, columns, true);
            int[] rankY = axisRanks(n, edges, rows, false);
            rankX = compressRanks(rankX);
            rankY = compressRanks(rankY);
            int maxX = 0;
            int maxY = 0;
            for (int i = 0; i < n; i++) {
                maxX = Math.max(maxX, rankX[i]);
                maxY = Math.max(maxY, rankY[i]);
            }
            Map<Long, List<Integer>> cellItems = new LinkedHashMap<>();
            for (int local = 0; local < n; local++) {
                long key = cellKey(rankX[local], rankY[local]);
                cellItems.computeIfAbsent(key, ignored -> new ArrayList<>()).add(local);
            }
            double[] columnWidths = new double[maxX + 1];
            double[] rowHeights = new double[maxY + 1];
            List<CellPlan> cells = new ArrayList<>();
            for (Map.Entry<Long, List<Integer>> entry : cellItems.entrySet()) {
                int cellXRank = (int) (entry.getKey() >>> 32);
                int cellYRank = (int) (long) entry.getKey();
                List<Integer> locals = entry.getValue();
                double cellWidth = 0.0;
                double cellHeight = 0.0;
                for (int k = 0; k < locals.size(); k++) {
                    ItemLayout item = items.get(componentIndices.get(locals.get(k)));
                    cellWidth = Math.max(cellWidth, item.naturalWidth);
                    if (k > 0) {
                        cellHeight += ITEM_GAP;
                    }
                    cellHeight += item.naturalHeight;
                }
                columnWidths[cellXRank] = Math.max(columnWidths[cellXRank], cellWidth);
                rowHeights[cellYRank] = Math.max(rowHeights[cellYRank], cellHeight);
                cells.add(new CellPlan(cellXRank, cellYRank, locals, cellWidth, cellHeight));
            }
            double[] columnX = new double[maxX + 1];
            double x = 0.0;
            for (int c = 0; c <= maxX; c++) {
                columnX[c] = x;
                x += columnWidths[c];
                if (c < maxX) {
                    x += LAYER_GAP;
                }
            }
            double[] rowY = new double[maxY + 1];
            double y = 0.0;
            for (int r = 0; r <= maxY; r++) {
                rowY[r] = y;
                y += rowHeights[r];
                if (r < maxY) {
                    y += ITEM_GAP;
                }
            }
            List<Placement> placements = new ArrayList<>();
            for (CellPlan cell : cells) {
                double cellX = columnX[cell.xRank()] + (columnWidths[cell.xRank()] - cell.width()) / 2.0;
                double itemY = rowY[cell.yRank()];
                for (int local : cell.locals()) {
                    ItemLayout item = items.get(componentIndices.get(local));
                    double itemX = cellX + (cell.width() - item.naturalWidth) / 2.0;
                    placements.add(new Placement(item, itemX, itemY, item.naturalWidth, item.naturalHeight));
                    itemY += item.naturalHeight + ITEM_GAP;
                }
            }
            return new ComponentPlan(x, y, placements);
        }

        private static long cellKey(int x, int y) {
            return ((long) x << 32) | (Integer.toUnsignedLong(y));
        }

        private static int horizontalHint(ArchitectureSide sourceSide, ArchitectureSide targetSide) {
            int source = switch (sourceSide) {
                case RIGHT -> 1;
                case LEFT -> -1;
                default -> 0;
            };
            int target = switch (targetSide) {
                case LEFT -> 1;
                case RIGHT -> -1;
                default -> 0;
            };
            return source != 0 ? source : target;
        }

        private static int verticalHint(ArchitectureSide sourceSide, ArchitectureSide targetSide) {
            int source = switch (sourceSide) {
                case BOTTOM -> 1;
                case TOP -> -1;
                default -> 0;
            };
            int target = switch (targetSide) {
                case TOP -> 1;
                case BOTTOM -> -1;
                default -> 0;
            };
            return source != 0 ? source : target;
        }

        private static int[] axisRanks(int n, List<ScopeEdge> edges, DisjointSet sets, boolean horizontal) {
            int[] rootToGroup = new int[n];
            for (int i = 0; i < n; i++) {
                rootToGroup[i] = -1;
            }
            int[] groupOfItem = new int[n];
            int groupCount = 0;
            for (int i = 0; i < n; i++) {
                int root = sets.find(i);
                if (rootToGroup[root] < 0) {
                    rootToGroup[root] = groupCount++;
                }
                groupOfItem[i] = rootToGroup[root];
            }
            List<List<Integer>> adjacency = new ArrayList<>(groupCount);
            for (int i = 0; i < groupCount; i++) {
                adjacency.add(new ArrayList<>());
            }
            int[] indegree = new int[groupCount];
            for (ScopeEdge edge : edges) {
                int hint = horizontal ? edge.horizontalHint() : edge.verticalHint();
                if (hint == 0) {
                    continue;
                }
                int from;
                int to;
                if (hint > 0) {
                    from = groupOfItem[edge.sourceIndex()];
                    to = groupOfItem[edge.targetIndex()];
                } else {
                    from = groupOfItem[edge.targetIndex()];
                    to = groupOfItem[edge.sourceIndex()];
                }
                if (from == to) {
                    continue;
                }
                adjacency.get(from).add(to);
                indegree[to]++;
            }
            int[] groupRanks = longestPathRanks(groupCount, adjacency, indegree);
            int[] itemRanks = new int[n];
            for (int i = 0; i < n; i++) {
                itemRanks[i] = groupRanks[groupOfItem[i]];
            }
            return itemRanks;
        }

        private static int[] longestPathRanks(int nodeCount, List<List<Integer>> adjacency, int[] indegree) {
            int[] degree = new int[nodeCount];
            int[] rank = new int[nodeCount];
            boolean[] done = new boolean[nodeCount];
            PriorityQueue<Integer> ready = new PriorityQueue<>();
            for (int i = 0; i < nodeCount; i++) {
                degree[i] = indegree[i];
                if (degree[i] == 0) {
                    ready.add(i);
                }
            }
            int processed = 0;
            while (processed < nodeCount) {
                if (ready.isEmpty()) {
                    for (int i = 0; i < nodeCount; i++) {
                        if (!done[i]) {
                            degree[i] = 0;
                            ready.add(i);
                            break;
                        }
                    }
                }
                Integer current = ready.poll();
                if (current == null || done[current]) {
                    continue;
                }
                done[current] = true;
                processed++;
                for (int next : adjacency.get(current)) {
                    if (!done[next]) {
                        rank[next] = Math.max(rank[next], rank[current] + 1);
                        degree[next]--;
                        if (degree[next] == 0) {
                            ready.add(next);
                        }
                    }
                }
            }
            return rank;
        }

        private static int[] compressRanks(int[] ranks) {
            int max = 0;
            for (int rank : ranks) {
                max = Math.max(max, rank);
            }
            boolean[] present = new boolean[max + 1];
            for (int rank : ranks) {
                present[rank] = true;
            }
            int[] mapping = new int[max + 1];
            int next = 0;
            for (int rank = 0; rank <= max; rank++) {
                if (present[rank]) {
                    mapping[rank] = next++;
                }
            }
            int[] compressed = new int[ranks.length];
            for (int i = 0; i < ranks.length; i++) {
                compressed[i] = mapping[ranks[i]];
            }
            return compressed;
        }

        private record CellPlan(int xRank, int yRank, List<Integer> locals, double width, double height) {
        }

        private void placeScope(ScopePlan plan, double originX, double originY) {
            for (Placement placement : plan.placements) {
                ctx.checkDeadline();
                Rect rect = new Rect(originX + placement.x(), originY + placement.y(),
                        placement.width(), placement.height());
                ItemLayout item = placement.item();
                item.rect = rect;
                if (item.isGroup()) {
                    item.boxRect = rect;
                    item.headerRect = new Rect(rect.x() + GROUP_PAD, rect.y() + GROUP_TOP,
                            GROUP_HEADER_ICON + GROUP_HEADER_GAP + item.titleBlock.width(), item.headerHeight);
                    placeScope(item.scopePlan, rect.x() + item.contentOffsetX, rect.y() + item.contentOffsetY);
                } else if (item.isJunction()) {
                    item.boxRect = rect;
                } else {
                    double boxX = rect.x() + (rect.width() - SERVICE_BOX) / 2.0;
                    item.boxRect = new Rect(boxX, rect.y(), SERVICE_BOX, SERVICE_BOX);
                    item.labelRect = new Rect(item.boxRect.centerX() - item.titleBlock.width() / 2.0,
                            item.boxRect.bottom() + SERVICE_LABEL_GAP,
                            item.titleBlock.width(), item.titleBlock.height());
                }
            }
        }

        private void collectGroups(List<ItemLayout> items, List<ItemLayout> out) {
            for (ItemLayout item : items) {
                if (item.isGroup()) {
                    out.add(item);
                    collectGroups(item.children, out);
                }
            }
        }

        private List<EdgeLayout> buildEdges() {
            List<EdgeLayout> edges = new ArrayList<>(model.edges().size());
            for (ArchitectureEdge edge : model.edges()) {
                ctx.checkDeadline();
                ItemLayout sourceNode = nodeItems.get(edge.sourceId());
                ItemLayout targetNode = nodeItems.get(edge.targetId());
                ItemLayout sourceItem = sourceNode;
                boolean sourceJunction = false;
                if (edge.sourceGroup()) {
                    sourceItem = sourceNode.parentGroup;
                } else {
                    sourceJunction = sourceNode.isJunction();
                }
                ItemLayout targetItem = targetNode;
                boolean targetJunction = false;
                if (edge.targetGroup()) {
                    targetItem = targetNode.parentGroup;
                } else {
                    targetJunction = targetNode.isJunction();
                }
                edges.add(new EdgeLayout(edge, sourceItem, sourceJunction, targetItem, targetJunction,
                        edge.sourceSide(), edge.targetSide()));
            }
            Map<EndpointKey, List<EndpointRef>> groups = new LinkedHashMap<>();
            for (int i = 0; i < edges.size(); i++) {
                EdgeLayout edge = edges.get(i);
                groups.computeIfAbsent(new EndpointKey(edge.sourceItem, edge.sourceSide),
                        key -> new ArrayList<>()).add(new EndpointRef(i, true, edge));
                groups.computeIfAbsent(new EndpointKey(edge.targetItem, edge.targetSide),
                        key -> new ArrayList<>()).add(new EndpointRef(i, false, edge));
            }
            for (Map.Entry<EndpointKey, List<EndpointRef>> entry : groups.entrySet()) {
                EndpointKey key = entry.getKey();
                List<EndpointRef> refs = entry.getValue();
                boolean verticalSide = key.side() == ArchitectureSide.LEFT || key.side() == ArchitectureSide.RIGHT;
                refs.sort((a, b) -> {
                    ItemLayout otherA = a.source ? a.edge.targetItem : a.edge.sourceItem;
                    ItemLayout otherB = b.source ? b.edge.targetItem : b.edge.sourceItem;
                    double coordA = verticalSide ? otherA.boxRect.centerY() : otherA.boxRect.centerX();
                    double coordB = verticalSide ? otherB.boxRect.centerY() : otherB.boxRect.centerX();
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
            List<Rect> baseObstacles = new ArrayList<>();
            for (ItemLayout item : nodeItems.values()) {
                if (item.isService() || item.isJunction()) {
                    baseObstacles.add(item.boxRect);
                }
            }
            List<Rect> groupRects = new ArrayList<>();
            for (ItemLayout item : groupItems.values()) {
                baseObstacles.add(item.headerRect);
                groupRects.add(item.rect);
            }
            for (EdgeLayout edge : edges) {
                edge.sourcePort = portPoint(edge.sourceItem.boxRect, edge.sourceSide, edge.sourceFraction,
                        edge.sourceJunction);
                edge.targetPort = portPoint(edge.targetItem.boxRect, edge.targetSide, edge.targetFraction,
                        edge.targetJunction);
                List<Rect> obstacles = new ArrayList<>(baseObstacles.size() + groupRects.size());
                obstacles.addAll(baseObstacles);
                for (Rect groupRect : groupRects) {
                    if (!groupRect.contains(edge.sourcePort.x(), edge.sourcePort.y())
                            && !groupRect.contains(edge.targetPort.x(), edge.targetPort.y())) {
                        obstacles.add(groupRect);
                    }
                }
                Rect sourceFrame = edge.edge.sourceGroup() ? null : edge.sourceItem.boxRect;
                Rect targetFrame = edge.edge.targetGroup() ? null : edge.targetItem.boxRect;
                ArchitectureRouter.Endpoint sourceEndpoint = new ArchitectureRouter.Endpoint(
                        edge.sourcePort, edge.sourceSide, edge.sourceItem.rect, sourceFrame);
                ArchitectureRouter.Endpoint targetEndpoint = new ArchitectureRouter.Endpoint(
                        edge.targetPort, edge.targetSide, edge.targetItem.rect, targetFrame);
                List<Pt> centerline = ArchitectureRouter.route(sourceEndpoint, targetEndpoint, obstacles);
                edge.route = ArchitectureRouter.trim(centerline,
                        edge.edge.sourceArrow() ? ARROW_LENGTH : 0.0,
                        edge.edge.targetArrow() ? ARROW_LENGTH : 0.0);
            }
            return edges;
        }

        private Pt portPoint(Rect rect, ArchitectureSide side, double fraction, boolean junction) {
            if (junction) {
                double cx = rect.centerX();
                double cy = rect.centerY();
                double radius = Math.min(rect.width(), rect.height()) / 2.0;
                return switch (side) {
                    case TOP -> new Pt(cx, cy - radius);
                    case BOTTOM -> new Pt(cx, cy + radius);
                    case LEFT -> new Pt(cx - radius, cy);
                    case RIGHT -> new Pt(cx + radius, cy);
                };
            }
            return switch (side) {
                case TOP -> new Pt(rect.x() + rect.width() * fraction, rect.y());
                case BOTTOM -> new Pt(rect.x() + rect.width() * fraction, rect.bottom());
                case LEFT -> new Pt(rect.x(), rect.y() + rect.height() * fraction);
                case RIGHT -> new Pt(rect.right(), rect.y() + rect.height() * fraction);
            };
        }

        private SceneNode edgeScene(EdgeLayout edge) {
            List<SceneNode> nodes = new ArrayList<>();
            Path.Builder builder = Path.builder();
            Pt first = edge.route.get(0);
            builder.moveTo(first.x(), first.y());
            for (int i = 1; i < edge.route.size(); i++) {
                Pt point = edge.route.get(i);
                builder.lineTo(point.x(), point.y());
            }
            Path path = builder.build();
            nodes.add(new PathNode(path, null, edgeStroke));
            if (edge.edge.sourceArrow()) {
                nodes.add(arrowTriangle(edge.sourcePort, edge.route.get(0)));
            }
            if (edge.edge.targetArrow()) {
                nodes.add(arrowTriangle(edge.targetPort, edge.route.get(edge.route.size() - 1)));
            }
            return Group.identified(nodes);
        }

        private PathNode arrowTriangle(Pt tip, Pt baseCenter) {
            double dx = tip.x() - baseCenter.x();
            double dy = tip.y() - baseCenter.y();
            double len = Math.hypot(dx, dy);
            double ux;
            double uy;
            if (len < 1e-9) {
                ux = 1.0;
                uy = 0.0;
            } else {
                ux = dx / len;
                uy = dy / len;
            }
            double px = -uy;
            double py = ux;
            Path.Builder builder = Path.builder();
            builder.moveTo(tip.x(), tip.y());
            builder.lineTo(baseCenter.x() + px * ARROW_HALF_WIDTH,
                    baseCenter.y() + py * ARROW_HALF_WIDTH);
            builder.lineTo(baseCenter.x() - px * ARROW_HALF_WIDTH,
                    baseCenter.y() - py * ARROW_HALF_WIDTH);
            builder.close();
            return new PathNode(builder.build(), Fill.of(palette.line()), null);
        }

        private void renderGroupContainer(List<SceneNode> scene, ItemLayout group) {
            Rect rect = group.rect;
            RectNode container = RectNode.rounded(rect.x(), rect.y(), rect.width(), rect.height(),
                    GROUP_RADIUS, clusterFill, clusterStroke);
            scene.add(Group.identified(List.of(container)));
        }

        private SceneNode groupHeaderScene(ItemLayout group) {
            Rect rect = group.rect;
            List<SceneNode> nodes = new ArrayList<>();
            double iconY = rect.y() + GROUP_TOP + (group.headerHeight - GROUP_HEADER_ICON) / 2.0;
            Rect iconBox = new Rect(rect.x() + GROUP_PAD, iconY, GROUP_HEADER_ICON, GROUP_HEADER_ICON);
            appendIcon(nodes, group.group.icon(), iconBox, palette.clusterStroke());
            double textY = rect.y() + GROUP_TOP + (group.headerHeight - group.titleBlock.height()) / 2.0;
            double textX = rect.x() + GROUP_PAD + GROUP_HEADER_ICON + GROUP_HEADER_GAP;
            nodes.add(TextNode.fromBlock(textX, textY, Anchor.START, group.titleBlock, headerFont,
                    fontFamily, clusterText));
            return Group.identified(nodes);
        }

        private void renderNode(List<SceneNode> scene, ItemLayout item) {
            ctx.checkDeadline();
            Rect rect = item.rect;
            if (item.isJunction()) {
                EllipseNode circle = new EllipseNode(rect.centerX(), rect.centerY(), JUNCTION_RADIUS,
                        JUNCTION_RADIUS, Fill.of(palette.line()), null);
                scene.add(Group.identified(List.of(circle)));
                return;
            }
            List<SceneNode> nodes = new ArrayList<>();
            Rect box = item.boxRect;
            boolean externalIcon = item.node.icon() != null && !item.node.icon().isBuiltin();
            if (externalIcon) {
                appendIcon(nodes, item.node.icon(), box, palette.nodeStroke());
            } else {
                nodes.add(RectNode.rounded(box.x(), box.y(), box.width(), box.height(), SERVICE_RADIUS,
                        nodeFill, nodeStroke));
                Rect iconBox = new Rect(box.centerX() - SERVICE_ICON / 2.0, box.centerY() - SERVICE_ICON / 2.0,
                        SERVICE_ICON, SERVICE_ICON);
                appendIcon(nodes, item.node.icon(), iconBox, palette.nodeStroke());
            }
            double labelTop = box.bottom() + SERVICE_LABEL_GAP;
            nodes.add(TextNode.fromBlock(box.centerX(), labelTop, Anchor.MIDDLE, item.titleBlock,
                    baseFont, fontFamily, nodeText));
            scene.add(Group.identified(nodes));
        }

        private void appendIcon(List<SceneNode> nodes, ArchitectureIconSpec icon, Rect box, Rgba accent) {
            if (icon == null) {
                return;
            }
            if (!icon.isBuiltin()) {
                nodes.addAll(icon.external().graphic().render(box, accent));
                return;
            }
            ArchitectureIcon builtin = icon.builtin();
            double x = box.x();
            double y = box.y();
            double s = box.width() / 24.0;
            Stroke stroke = Stroke.of(accent, ICON_STROKE);
            Fill fill = Fill.of(accent, ICON_FILL_OPACITY);
            switch (builtin) {
                case CLOUD -> {
                    Path.Builder b = Path.builder();
                    b.moveTo(x + 6 * s, y + 18 * s);
                    b.cubicTo(x + 2 * s, y + 18 * s, x + 1 * s, y + 14 * s, x + 4 * s, y + 12 * s);
                    b.cubicTo(x + 4 * s, y + 6 * s, x + 12 * s, y + 4 * s, x + 15 * s, y + 9 * s);
                    b.cubicTo(x + 20 * s, y + 8 * s, x + 23 * s, y + 12 * s, x + 21 * s, y + 15 * s);
                    b.cubicTo(x + 21 * s, y + 17 * s, x + 19 * s, y + 18 * s, x + 17 * s, y + 18 * s);
                    b.close();
                    nodes.add(new PathNode(b.build(), fill, stroke));
                }
                case DATABASE -> {
                    double rx = 10 * s;
                    double ry = 3.5 * s;
                    double topCy = y + 6 * s;
                    double bottomCy = y + 18 * s;
                    double k = 4.0 / 3.0;
                    Path.Builder b = Path.builder();
                    b.moveTo(x + 2 * s, topCy);
                    b.cubicTo(x + 2 * s, topCy - k * ry, x + 22 * s, topCy - k * ry, x + 22 * s, topCy);
                    b.lineTo(x + 22 * s, bottomCy);
                    b.cubicTo(x + 22 * s, bottomCy + k * ry, x + 2 * s, bottomCy + k * ry,
                            x + 2 * s, bottomCy);
                    b.close();
                    nodes.add(new PathNode(b.build(), fill, stroke));
                    nodes.add(new EllipseNode(x + 12 * s, topCy, rx, ry, null, stroke));
                }
                case DISK -> {
                    nodes.add(RectNode.rounded(x + 2 * s, y + 4 * s, 20 * s, 16 * s, 3 * s, fill, stroke));
                    nodes.add(new EllipseNode(x + 12 * s, y + 12 * s, 5 * s, 5 * s, null, stroke));
                }
                case INTERNET -> {
                    nodes.add(new EllipseNode(x + 12 * s, y + 12 * s, 10 * s, 10 * s, fill, stroke));
                    nodes.add(new EllipseNode(x + 12 * s, y + 12 * s, 4 * s, 10 * s, null, stroke));
                    nodes.add(new EllipseNode(x + 12 * s, y + 12 * s, 10 * s, 4 * s, null, stroke));
                }
                case SERVER -> {
                    nodes.add(RectNode.rounded(x + 2 * s, y + 4 * s, 20 * s, 7 * s, 2 * s, fill, stroke));
                    nodes.add(RectNode.rounded(x + 2 * s, y + 13 * s, 20 * s, 7 * s, 2 * s, fill, stroke));
                }
            }
        }
    }

    private record ComponentPlan(double width, double height, List<Placement> placements) {
    }
}
