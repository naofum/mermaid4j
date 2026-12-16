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
package io.github.naofum.mermaid4j.internal.er;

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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ER 図のレイアウトとシーン構築。
 */
public final class ErLayout {

    private static final double PAD_X = 14.0;
    private static final double TITLE_PAD_Y = 8.0;
    private static final double ATTR_PAD_Y = 6.0;
    private static final double ATTR_ROW_PAD = 4.0;
    private static final double COLUMN_GAP = 12.0;
    private static final double MIN_ENTITY_WIDTH = 120.0;
    private static final double BAR_NEAR = 8.0;
    private static final double BAR_FAR = 14.0;
    private static final double BAR_HALF_WIDTH = 5.0;
    private static final double FOOT_LENGTH = 18.0;
    private static final double FOOT_HALF_WIDTH = 8.0;
    private static final double CIRCLE_RADIUS = 4.0;
    private static final double ZERO_ONE_CIRCLE_CENTER = BAR_NEAR + 4.0 + CIRCLE_RADIUS;
    private static final double ZERO_MANY_CIRCLE_CENTER = FOOT_LENGTH + 3.0 + CIRCLE_RADIUS;
    private static final double ONE_MANY_BAR_DISTANCE = FOOT_LENGTH + 6.0;
    private static final double NODE_GAP = 38.0;
    private static final double RANK_GAP = 88.0;
    private static final double EDGE_STUB = 38.0;
    private static final double[] LABEL_FRACTIONS = {0.5, 0.42, 0.58, 0.34, 0.66, 0.26, 0.74};

    private ErLayout() {
    }

    private static final class AttributeRow {
        ErAttribute attr;
        TextBlock typeBlock;
        TextBlock nameBlock;
        TextBlock keysBlock;
        TextBlock commentBlock;
    }

    private static final class EntityMetrics {
        ErEntity def;
        FontSpec titleFont;
        FontSpec attrFont;
        TextBlock titleBlock;
        List<AttributeRow> rows = new ArrayList<>();
        double width;
        double height;
        double titleHeight;
        double attrHeight;
        double rowHeight;
        double typeColWidth;
        double nameColWidth;
        double keyColWidth;
        double commentColWidth;
        boolean hasKeys;
        boolean hasComments;
    }

    /**
     * ER 図をレイアウトする。
     */
    public static DiagramLayout layout(ErModel model, RenderContext ctx) {
        RenderConfig config = ctx.config();
        ThemePalette palette = ctx.palette();
        TextMeasurer measurer = ctx.measurer();
        String fontFamily = config.fontFamily();
        FontSpec titleFont = new FontSpec(config.fontSize(), true, false);
        FontSpec attrFont = new FontSpec(Math.max(10.0, config.fontSize() - 1.0), false, false);
        FontSpec labelFont = new FontSpec(Math.max(10.0, config.fontSize() - 2.0), false, false);
        TextBlock baseLine = TextBlock.measure(measurer, attrFont, List.of("Mg"));

        Map<String, EntityMetrics> metrics = new LinkedHashMap<>();
        for (ErEntity entity : model.entities()) {
            ctx.checkDeadline();
            EntityMetrics m = new EntityMetrics();
            m.def = entity;
            m.titleFont = titleFont;
            m.attrFont = attrFont;
            m.titleBlock = TextBlock.measure(measurer, titleFont, List.of(PlainText.singleLine(entity.id())));
            m.rowHeight = Math.ceil(baseLine.height() + ATTR_ROW_PAD);
            double maxType = 0;
            double maxName = 0;
            double maxKey = 0;
            double maxComment = 0;
            for (ErAttribute attr : entity.attributes()) {
                AttributeRow row = new AttributeRow();
                row.attr = attr;
                row.typeBlock = TextBlock.measure(measurer, attrFont, List.of(PlainText.singleLine(attr.type())));
                row.nameBlock = TextBlock.measure(measurer, attrFont, List.of(PlainText.singleLine(attr.name())));
                String keysText = String.join(", ", attr.keys());
                row.keysBlock = keysText.isEmpty() ? null
                        : TextBlock.measure(measurer, attrFont, List.of(PlainText.singleLine(keysText)));
                String commentText = attr.comment() == null ? "" : PlainText.singleLine(attr.comment());
                row.commentBlock = commentText.isEmpty() ? null
                        : TextBlock.measure(measurer, attrFont, List.of(commentText));
                if (row.keysBlock != null) {
                    m.hasKeys = true;
                    maxKey = Math.max(maxKey, row.keysBlock.width());
                }
                if (row.commentBlock != null) {
                    m.hasComments = true;
                    maxComment = Math.max(maxComment, row.commentBlock.width());
                }
                maxType = Math.max(maxType, row.typeBlock.width());
                maxName = Math.max(maxName, row.nameBlock.width());
                m.rows.add(row);
            }
            m.typeColWidth = maxType;
            m.nameColWidth = maxName;
            m.keyColWidth = maxKey;
            m.commentColWidth = maxComment;
            double attrContentWidth = maxType + COLUMN_GAP + maxName
                    + (m.hasKeys ? COLUMN_GAP + maxKey : 0)
                    + (m.hasComments ? COLUMN_GAP + maxComment : 0);
            double contentWidth = Math.max(m.titleBlock.width(), attrContentWidth);
            m.width = Math.max(MIN_ENTITY_WIDTH, Math.ceil(contentWidth + 2 * PAD_X));
            m.titleHeight = TITLE_PAD_Y + m.titleBlock.height() + TITLE_PAD_Y;
            m.attrHeight = m.rows.isEmpty() ? 0
                    : ATTR_PAD_Y + m.rows.size() * m.rowHeight + ATTR_PAD_Y;
            m.height = Math.ceil(m.titleHeight + m.attrHeight);
            metrics.put(entity.id(), m);
        }

        List<LayeredLayout.LNode> lnodes = new ArrayList<>();
        for (ErEntity entity : model.entities()) {
            EntityMetrics m = metrics.get(entity.id());
            lnodes.add(new LayeredLayout.LNode(entity.id(), m.width, m.height));
        }
        List<LayeredLayout.LEdge> ledges = new ArrayList<>();
        for (ErRelationship rel : model.relationships()) {
            ledges.add(new LayeredLayout.LEdge(rel.index(), rel.left(), rel.right()));
        }
        LayoutDirection direction = model.direction();
        LayeredLayout.Result layout = LayeredLayout.layout(lnodes, ledges, direction, ctx, NODE_GAP, RANK_GAP);
        Map<String, Rect> rects = new LinkedHashMap<>(layout.rects());

        // ポート割当
        Map<PortKey, List<PortRequest>> requests = new LinkedHashMap<>();
        for (ErRelationship rel : model.relationships()) {
            LayeredLayout.EdgePath info = layout.edges().get(rel.index());
            boolean forward = info != null && info.forward();
            PortSide outSide = EdgeGeometry.sourceSide(direction, forward);
            PortSide inSide = outSide.opposite();
            Rect lr = rects.get(rel.left());
            Rect rr = rects.get(rel.right());
            if (lr == null || rr == null) {
                continue;
            }
            boolean horizontalSide = outSide == PortSide.LEFT || outSide == PortSide.RIGHT;
            double leftOther = horizontalSide ? rr.centerY() : rr.centerX();
            double rightOther = horizontalSide ? lr.centerY() : lr.centerX();
            requests.computeIfAbsent(new PortKey(rel.left(), outSide), k -> new ArrayList<>())
                    .add(new PortRequest(rel.index(), true, leftOther, rel.index() * 2));
            requests.computeIfAbsent(new PortKey(rel.right(), inSide), k -> new ArrayList<>())
                    .add(new PortRequest(rel.index(), false, rightOther, rel.index() * 2 + 1));
        }
        Map<Integer, Pt> sourcePorts = new LinkedHashMap<>();
        Map<Integer, Pt> targetPorts = new LinkedHashMap<>();
        for (Map.Entry<PortKey, List<PortRequest>> entry : requests.entrySet()) {
            List<PortRequest> list = entry.getValue();
            list.sort(Comparator.comparingDouble(PortRequest::otherCoord).thenComparingInt(PortRequest::tie));
            Rect rect = rects.get(entry.getKey().nodeId());
            int count = list.size();
            for (int i = 0; i < count; i++) {
                PortRequest req = list.get(i);
                double fraction = (i + 1.0) / (count + 1.0);
                Pt p = EdgeGeometry.rectPort(rect, entry.getKey().side(), fraction);
                if (req.source()) {
                    sourcePorts.put(req.relationshipIndex(), p);
                } else {
                    targetPorts.put(req.relationshipIndex(), p);
                }
            }
        }

        List<SceneNode> entityNodes = new ArrayList<>();
        for (ErEntity entity : model.entities()) {
            ctx.checkDeadline();
            entityNodes.add(renderEntity(metrics.get(entity.id()), rects.get(entity.id()), palette, fontFamily));
        }
        List<SceneNode> edgeGroups = new ArrayList<>();
        List<SceneNode> labelGroups = new ArrayList<>();
        List<Rect> placedLabels = new ArrayList<>();
        List<Rect> nodeRects = new ArrayList<>(rects.values());
        Stroke cardStroke = new Stroke(palette.line(), 1.0, 1.2, List.of(), LineCap.ROUND, LineJoin.ROUND);

        for (ErRelationship rel : model.relationships()) {
            ctx.checkDeadline();
            Pt sp = sourcePorts.get(rel.index());
            Pt tp = targetPorts.get(rel.index());
            if (sp == null || tp == null) {
                continue;
            }
            LayeredLayout.EdgePath info = layout.edges().get(rel.index());
            boolean forward = info != null && info.forward();
            PortSide outSide = EdgeGeometry.sourceSide(direction, forward);
            List<Pt> waypoints = EdgeGeometry.stubWaypoints(sp, outSide, info == null ? null : info.vias(),
                    outSide.opposite(), tp, EDGE_STUB);
            Path raw = EdgeGeometry.basisPath(waypoints);
            double[] tStart = PathUtils.tangentAtStart(raw);
            double[] tEnd = PathUtils.tangentAtEnd(raw);
            Path strokePath = raw;
            double rightExtent = markerExtent(rel.rightCardinality());
            double leftExtent = markerExtent(rel.leftCardinality());
            if (rightExtent > 0) {
                strokePath = PathUtils.trimEnd(strokePath, rightExtent);
            }
            if (leftExtent > 0) {
                strokePath = PathUtils.trimStart(strokePath, leftExtent);
            }
            Stroke stroke = new Stroke(palette.line(), 1.0, 1.4,
                    rel.identifying() ? List.of() : List.of(5.0, 5.0), LineCap.ROUND, LineJoin.ROUND);
            List<SceneNode> group = new ArrayList<>();
            group.add(new PathNode(strokePath, null, stroke));
            group.addAll(cardinalityNodes(sp, tStart[0], tStart[1], rel.leftCardinality(), cardStroke));
            group.addAll(cardinalityNodes(tp, -tEnd[0], -tEnd[1], rel.rightCardinality(), cardStroke));
            edgeGroups.add(Group.identified(group));

            if (rel.label() != null && !PlainText.singleLine(rel.label()).isEmpty()) {
                addLabel(raw, rel.label(), LABEL_FRACTIONS, nodeRects, placedLabels, labelGroups,
                        labelFont, palette, fontFamily, measurer);
            }
        }

        List<SceneNode> all = new ArrayList<>();
        all.addAll(entityNodes);
        all.addAll(edgeGroups);
        all.addAll(labelGroups);
        return SceneOps.normalize(all);
    }

    private static SceneNode renderEntity(EntityMetrics m, Rect rect, ThemePalette palette, String fontFamily) {
        double x = rect.x();
        double y = rect.y();
        List<SceneNode> items = new ArrayList<>();
        Fill fill = Fill.of(palette.nodeFill());
        Stroke border = new Stroke(palette.nodeStroke(), 1.0, 1.5, List.of(), LineCap.ROUND, LineJoin.ROUND);
        items.add(RectNode.rounded(x, y, rect.width(), rect.height(), 4.0, fill, border));
        if (!m.rows.isEmpty()) {
            Stroke divider = new Stroke(palette.nodeStroke(), 1.0, 1.0, List.of(), LineCap.BUTT, LineJoin.MITER);
            Path line = Path.builder().moveTo(x, y + m.titleHeight).lineTo(x + rect.width(), y + m.titleHeight).build();
            items.add(new PathNode(line, null, divider));
        }
        Fill textFill = Fill.of(palette.nodeText());
        items.add(TextNode.fromBlock(rect.centerX(), y + TITLE_PAD_Y, Anchor.MIDDLE, m.titleBlock, m.titleFont,
                fontFamily, textFill));
        double cursor = y + m.titleHeight + ATTR_PAD_Y;
        double typeX = x + PAD_X;
        double nameX = typeX + m.typeColWidth + COLUMN_GAP;
        double keyX = nameX + m.nameColWidth + COLUMN_GAP;
        double commentX = (m.hasKeys ? keyX + m.keyColWidth : nameX + m.nameColWidth) + COLUMN_GAP;
        for (AttributeRow row : m.rows) {
            items.add(cell(row.typeBlock, typeX, cursor, m.rowHeight, m.attrFont, fontFamily, textFill));
            items.add(cell(row.nameBlock, nameX, cursor, m.rowHeight, m.attrFont, fontFamily, textFill));
            if (row.keysBlock != null) {
                items.add(cell(row.keysBlock, keyX, cursor, m.rowHeight, m.attrFont, fontFamily, textFill));
            }
            if (row.commentBlock != null) {
                items.add(cell(row.commentBlock, commentX, cursor, m.rowHeight, m.attrFont, fontFamily, textFill));
            }
            cursor += m.rowHeight;
        }
        return Group.identified(items);
    }

    private static TextNode cell(TextBlock block, double x, double rowTop, double rowHeight, FontSpec font,
                                 String fontFamily, Fill fill) {
        double top = rowTop + (rowHeight - block.height()) / 2.0;
        return TextNode.fromBlock(x, top, Anchor.START, block, font, fontFamily, fill);
    }

    private static double markerExtent(ErCardinality cardinality) {
        return switch (cardinality) {
            case ONE -> BAR_FAR;
            case ZERO_OR_ONE -> ZERO_ONE_CIRCLE_CENTER + CIRCLE_RADIUS;
            case ZERO_OR_MANY -> ZERO_MANY_CIRCLE_CENTER + CIRCLE_RADIUS;
            case ONE_OR_MANY -> ONE_MANY_BAR_DISTANCE;
        };
    }

    /**
     * 端点マーカーを描く。ux, uy はエンティティから離れて辺へ向かう単位ベクトル。
     */
    private static List<SceneNode> cardinalityNodes(Pt endpoint, double ux, double uy, ErCardinality cardinality,
                                                    Stroke stroke) {
        double len = Math.hypot(ux, uy);
        if (len < 1e-9) {
            ux = 0;
            uy = 1;
        } else {
            ux /= len;
            uy /= len;
        }
        double px = -uy;
        double py = ux;
        List<SceneNode> nodes = new ArrayList<>();
        switch (cardinality) {
            case ONE -> {
                nodes.add(bar(endpoint, ux, uy, px, py, BAR_NEAR, stroke));
                nodes.add(bar(endpoint, ux, uy, px, py, BAR_FAR, stroke));
            }
            case ZERO_OR_ONE -> {
                nodes.add(bar(endpoint, ux, uy, px, py, BAR_NEAR, stroke));
                Pt center = offset(endpoint, ux, uy, ZERO_ONE_CIRCLE_CENTER);
                nodes.add(new EllipseNode(center.x(), center.y(), CIRCLE_RADIUS, CIRCLE_RADIUS, null, stroke));
            }
            case ZERO_OR_MANY -> {
                nodes.addAll(crowFoot(endpoint, ux, uy, px, py, stroke));
                Pt center = offset(endpoint, ux, uy, ZERO_MANY_CIRCLE_CENTER);
                nodes.add(new EllipseNode(center.x(), center.y(), CIRCLE_RADIUS, CIRCLE_RADIUS, null, stroke));
            }
            case ONE_OR_MANY -> {
                nodes.addAll(crowFoot(endpoint, ux, uy, px, py, stroke));
                nodes.add(bar(endpoint, ux, uy, px, py, ONE_MANY_BAR_DISTANCE, stroke));
            }
        }
        return nodes;
    }

    private static Pt offset(Pt p, double ux, double uy, double d) {
        return new Pt(p.x() + ux * d, p.y() + uy * d);
    }

    private static SceneNode bar(Pt endpoint, double ux, double uy, double px, double py, double distance,
                                 Stroke stroke) {
        Pt center = offset(endpoint, ux, uy, distance);
        Path.Builder b = Path.builder();
        b.moveTo(center.x() - px * BAR_HALF_WIDTH, center.y() - py * BAR_HALF_WIDTH);
        b.lineTo(center.x() + px * BAR_HALF_WIDTH, center.y() + py * BAR_HALF_WIDTH);
        return new PathNode(b.build(), null, stroke);
    }

    private static List<SceneNode> crowFoot(Pt endpoint, double ux, double uy, double px, double py, Stroke stroke) {
        List<SceneNode> nodes = new ArrayList<>();
        Pt apex = offset(endpoint, ux, uy, FOOT_LENGTH);
        Pt left = new Pt(endpoint.x() - px * FOOT_HALF_WIDTH, endpoint.y() - py * FOOT_HALF_WIDTH);
        Pt right = new Pt(endpoint.x() + px * FOOT_HALF_WIDTH, endpoint.y() + py * FOOT_HALF_WIDTH);
        nodes.add(line(left, apex, stroke));
        nodes.add(line(apex, right, stroke));
        nodes.add(line(apex, endpoint, stroke));
        return nodes;
    }

    private static SceneNode line(Pt a, Pt b, Stroke stroke) {
        Path path = Path.builder().moveTo(a.x(), a.y()).lineTo(b.x(), b.y()).build();
        return new PathNode(path, null, stroke);
    }

    private static void addLabel(Path rawPath, String rawText, double[] fractions, List<Rect> nodeRects,
                                 List<Rect> placedLabels, List<SceneNode> labelGroups, FontSpec labelFont,
                                 ThemePalette palette, String fontFamily, TextMeasurer measurer) {
        String text = PlainText.singleLine(rawText);
        if (text.isEmpty()) {
            return;
        }
        TextBlock block = TextBlock.measure(measurer, labelFont, List.of(text));
        Rect bestBox = LabelPlacement.choose(rawPath, block, 4.0, 2.0, fractions, nodeRects, placedLabels);
        placedLabels.add(bestBox);
        List<SceneNode> items = new ArrayList<>();
        items.add(RectNode.rounded(bestBox.x(), bestBox.y(), bestBox.width(), bestBox.height(), 3.0,
                Fill.of(palette.edgeLabelBackground()), null));
        items.add(TextNode.fromBlock(bestBox.centerX(), bestBox.centerY() - block.height() / 2.0, Anchor.MIDDLE,
                block, labelFont, fontFamily, Fill.of(palette.text())));
        labelGroups.add(Group.identified(items));
    }

    private record PortKey(String nodeId, PortSide side) {
    }

    private record PortRequest(int relationshipIndex, boolean source, double otherCoord, int tie) {
    }
}
