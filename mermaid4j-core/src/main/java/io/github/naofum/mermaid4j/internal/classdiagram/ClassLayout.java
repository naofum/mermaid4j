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
package io.github.naofum.mermaid4j.internal.classdiagram;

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
 * クラス図のレイアウトとシーン構築。
 */
public final class ClassLayout {

    private static final double PAD_X = 14.0;
    private static final double TITLE_PAD_Y = 8.0;
    private static final double COMPARTMENT_PAD_Y = 6.0;
    private static final double MIN_BOX_WIDTH = 130.0;
    private static final double TRIANGLE_LENGTH = 12.0;
    private static final double TRIANGLE_HALF_WIDTH = 6.0;
    private static final double DIAMOND_LENGTH = 14.0;
    private static final double DIAMOND_HALF_WIDTH = 5.0;
    private static final double ARROW_LENGTH = 9.0;
    private static final double ARROW_HALF_WIDTH = 4.5;
    private static final double NODE_GAP = 34.0;
    private static final double RANK_GAP = 68.0;
    private static final double EDGE_STUB = 22.0;

    private ClassLayout() {
    }

    private static final class Metrics {
        ClassDef def;
        FontSpec nameFont;
        FontSpec memberFont;
        FontSpec stereoFont;
        TextBlock stereoBlock;
        TextBlock nameBlock;
        TextBlock attrBlock;
        TextBlock methodBlock;
        double width;
        double height;
        double titleHeight;
        double attrHeight;
        double methodHeight;
    }

    /**
     * クラス図をレイアウトする。
     */
    public static DiagramLayout layout(ClassModel model, RenderContext ctx) {
        RenderConfig config = ctx.config();
        ThemePalette palette = ctx.palette();
        TextMeasurer measurer = ctx.measurer();
        String fontFamily = config.fontFamily();
        FontSpec nameFont = new FontSpec(config.fontSize(), true, false);
        FontSpec memberFont = new FontSpec(Math.max(10.0, config.fontSize() - 1.0), false, false);
        FontSpec stereoFont = new FontSpec(Math.max(10.0, config.fontSize() - 2.0), false, true);
        FontSpec labelFont = new FontSpec(Math.max(10.0, config.fontSize() - 2.0), false, false);

        Map<String, Metrics> metrics = new LinkedHashMap<>();
        for (ClassDef def : model.classes()) {
            ctx.checkDeadline();
            Metrics m = new Metrics();
            m.def = def;
            m.nameFont = nameFont;
            m.memberFont = memberFont;
            m.stereoFont = stereoFont;
            String nameText = PlainText.singleLine(def.id());
            m.nameBlock = TextBlock.measure(measurer, nameFont, List.of(nameText));
            if (def.stereotype() != null && !PlainText.singleLine(def.stereotype()).isEmpty()) {
                m.stereoBlock = TextBlock.measure(measurer, stereoFont,
                        List.of("«" + PlainText.singleLine(def.stereotype()) + "»"));
            }
            List<String> attrs = new ArrayList<>();
            for (ClassMember cm : def.attributes()) {
                attrs.add(PlainText.singleLine(cm.displayText()));
            }
            if (!attrs.isEmpty()) {
                m.attrBlock = TextBlock.measure(measurer, memberFont, attrs);
            }
            List<String> methods = new ArrayList<>();
            for (ClassMember cm : def.methods()) {
                methods.add(PlainText.singleLine(cm.displayText()));
            }
            if (!methods.isEmpty()) {
                m.methodBlock = TextBlock.measure(measurer, memberFont, methods);
            }
            double maxTextW = m.nameBlock.width();
            if (m.stereoBlock != null) {
                maxTextW = Math.max(maxTextW, m.stereoBlock.width());
            }
            if (m.attrBlock != null) {
                maxTextW = Math.max(maxTextW, m.attrBlock.width());
            }
            if (m.methodBlock != null) {
                maxTextW = Math.max(maxTextW, m.methodBlock.width());
            }
            m.width = Math.max(MIN_BOX_WIDTH, Math.ceil(maxTextW + 2 * PAD_X));
            m.titleHeight = TITLE_PAD_Y + (m.stereoBlock == null ? 0 : m.stereoBlock.height() + 2.0)
                    + m.nameBlock.height() + TITLE_PAD_Y;
            m.attrHeight = m.attrBlock == null ? 0 : COMPARTMENT_PAD_Y + m.attrBlock.height() + COMPARTMENT_PAD_Y;
            m.methodHeight = m.methodBlock == null ? 0 : COMPARTMENT_PAD_Y + m.methodBlock.height() + COMPARTMENT_PAD_Y;
            m.height = Math.ceil(m.titleHeight + m.attrHeight + m.methodHeight);
            metrics.put(def.id(), m);
        }

        List<LayeredLayout.LNode> lnodes = new ArrayList<>();
        for (ClassDef def : model.classes()) {
            Metrics m = metrics.get(def.id());
            lnodes.add(new LayeredLayout.LNode(def.id(), m.width, m.height));
        }
        List<LayeredLayout.LEdge> ledges = new ArrayList<>();
        for (ClassRelation rel : model.relations()) {
            ledges.add(new LayeredLayout.LEdge(rel.index(), rel.left(), rel.right()));
        }
        LayoutDirection direction = model.direction();
        LayeredLayout.Result layout = LayeredLayout.layout(lnodes, ledges, direction, ctx, NODE_GAP, RANK_GAP);
        Map<String, Rect> rects = new LinkedHashMap<>(layout.rects());

        // ポート割当
        Map<PortKey, List<PortRequest>> requests = new LinkedHashMap<>();
        for (ClassRelation rel : model.relations()) {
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
        Map<Integer, Pt> sourcePorts = new HashMap<>();
        Map<Integer, Pt> targetPorts = new HashMap<>();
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
                    sourcePorts.put(req.relationIndex(), p);
                } else {
                    targetPorts.put(req.relationIndex(), p);
                }
            }
        }

        List<SceneNode> classNodes = new ArrayList<>();
        for (ClassDef def : model.classes()) {
            classNodes.add(renderClass(metrics.get(def.id()), rects.get(def.id()), palette, measurer, fontFamily));
        }
        List<SceneNode> edgeGroups = new ArrayList<>();
        List<SceneNode> labelGroups = new ArrayList<>();
        List<Rect> placedLabels = new ArrayList<>();
        List<Rect> nodeRects = List.copyOf(rects.values());
        Stroke markerStroke = new Stroke(palette.line(), 1.0, 1.4, List.of(), LineCap.ROUND, LineJoin.ROUND);

        for (ClassRelation rel : model.relations()) {
            ctx.checkDeadline();
            Pt sp = sourcePorts.get(rel.index());
            Pt tp = targetPorts.get(rel.index());
            LayeredLayout.EdgePath info = layout.edges().get(rel.index());
            if (sp == null || tp == null) {
                continue;
            }
            boolean forward = info != null && info.forward();
            PortSide outSide = EdgeGeometry.sourceSide(direction, forward);
            List<Pt> waypoints = EdgeGeometry.stubWaypoints(sp, outSide, info == null ? null : info.vias(),
                    outSide.opposite(), tp, EDGE_STUB);
            Path raw = EdgeGeometry.basisPath(waypoints);
            double leftBackoff = markerBackoff(rel.leftMarker());
            double rightBackoff = markerBackoff(rel.rightMarker());
            Path strokePath = raw;
            if (rightBackoff > 0) {
                strokePath = PathUtils.trimEnd(strokePath, rightBackoff);
            }
            if (leftBackoff > 0) {
                strokePath = PathUtils.trimStart(strokePath, leftBackoff);
            }
            Stroke stroke = new Stroke(palette.line(), 1.0, 1.4, rel.dashed() ? List.of(5.0, 5.0) : List.of(),
                    LineCap.ROUND, LineJoin.ROUND);
            List<SceneNode> group = new ArrayList<>();
            group.add(new PathNode(strokePath, null, stroke));
            if (rel.leftMarker() != ClassMarker.NONE) {
                double[] t = PathUtils.tangentAtStart(raw);
                group.addAll(markerNodes(sp, -t[0], -t[1], rel.leftMarker(), palette, markerStroke));
            }
            if (rel.rightMarker() != ClassMarker.NONE) {
                double[] t = PathUtils.tangentAtEnd(raw);
                group.addAll(markerNodes(tp, t[0], t[1], rel.rightMarker(), palette, markerStroke));
            }
            edgeGroups.add(Group.identified(group));

            if (rel.leftMultiplicity() != null) {
                addLabel(raw, rel.leftMultiplicity(), new double[] {0.22, 0.15, 0.30, 0.10, 0.36, 0.44},
                        nodeRects, placedLabels, labelGroups, labelFont, palette, fontFamily, measurer);
            }
            if (rel.rightMultiplicity() != null) {
                addLabel(raw, rel.rightMultiplicity(), new double[] {0.78, 0.85, 0.7, 0.9, 0.64, 0.56},
                        nodeRects, placedLabels, labelGroups, labelFont, palette, fontFamily, measurer);
            }
            if (rel.label() != null) {
                addLabel(raw, rel.label(), new double[] {0.5, 0.42, 0.58, 0.34, 0.66, 0.26, 0.74},
                        nodeRects, placedLabels, labelGroups, labelFont, palette, fontFamily, measurer);
            }
        }

        List<SceneNode> all = new ArrayList<>();
        all.addAll(classNodes);
        all.addAll(edgeGroups);
        all.addAll(labelGroups);
        return SceneOps.normalize(all);
    }

    private static SceneNode renderClass(Metrics m, Rect rect, ThemePalette palette, TextMeasurer measurer,
                                         String fontFamily) {
        double x = rect.x();
        double y = rect.y();
        Fill fill = Fill.of(palette.nodeFill());
        Stroke border = new Stroke(palette.nodeStroke(), 1.0, 1.5, List.of(), LineCap.ROUND, LineJoin.ROUND);
        Fill textFill = Fill.of(palette.nodeText());
        List<SceneNode> items = new ArrayList<>();
        items.add(RectNode.rounded(x, y, rect.width(), rect.height(), 4.0, fill, border));
        Stroke divider = new Stroke(palette.nodeStroke(), 1.0, 1.0, List.of(), LineCap.BUTT, LineJoin.MITER);
        boolean hasAttrs = m.attrBlock != null;
        boolean hasMethods = m.methodBlock != null;
        if (hasAttrs || hasMethods) {
            Path p = Path.builder().moveTo(x, y + m.titleHeight).lineTo(x + rect.width(), y + m.titleHeight).build();
            items.add(new PathNode(p, null, divider));
        }
        if (hasAttrs && hasMethods) {
            double yy = y + m.titleHeight + m.attrHeight;
            Path p = Path.builder().moveTo(x, yy).lineTo(x + rect.width(), yy).build();
            items.add(new PathNode(p, null, divider));
        }
        double titleTop = y + TITLE_PAD_Y;
        if (m.stereoBlock != null) {
            items.add(TextNode.fromBlock(rect.centerX(), titleTop, Anchor.MIDDLE, m.stereoBlock, m.stereoFont,
                    fontFamily, textFill));
            titleTop += m.stereoBlock.height() + 2.0;
        }
        items.add(TextNode.fromBlock(rect.centerX(), titleTop, Anchor.MIDDLE, m.nameBlock, m.nameFont, fontFamily,
                textFill));
        double cursor = y + m.titleHeight;
        if (hasAttrs) {
            items.add(TextNode.fromBlock(x + PAD_X, cursor + COMPARTMENT_PAD_Y, Anchor.START, m.attrBlock,
                    m.memberFont, fontFamily, textFill));
            cursor += m.attrHeight;
        }
        if (hasMethods) {
            items.add(TextNode.fromBlock(x + PAD_X, cursor + COMPARTMENT_PAD_Y, Anchor.START, m.methodBlock,
                    m.memberFont, fontFamily, textFill));
        }
        return Group.identified(items);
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

    private static double markerBackoff(ClassMarker marker) {
        return switch (marker) {
            case TRIANGLE_HOLLOW -> TRIANGLE_LENGTH;
            case DIAMOND_FILLED, DIAMOND_HOLLOW -> DIAMOND_LENGTH;
            case ARROW_OPEN -> 8.0;
            case NONE -> 0.0;
        };
    }

    /**
     * 端点マーカーを描く。dirInto はマーカーの先端が向く単位ベクトル（端点からノードの内側へ）。
     */
    private static List<SceneNode> markerNodes(Pt tip, double dirX, double dirY, ClassMarker marker,
                                               ThemePalette palette, Stroke markerStroke) {
        List<SceneNode> nodes = new ArrayList<>();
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
        Fill background = Fill.of(palette.background());
        Fill lineFill = Fill.of(palette.line());
        switch (marker) {
            case NONE -> {
            }
            case TRIANGLE_HOLLOW -> {
                Pt base = new Pt(tip.x() - dirX * TRIANGLE_LENGTH, tip.y() - dirY * TRIANGLE_LENGTH);
                Path.Builder b = Path.builder();
                b.moveTo(tip.x(), tip.y());
                b.lineTo(base.x() + px * TRIANGLE_HALF_WIDTH, base.y() + py * TRIANGLE_HALF_WIDTH);
                b.lineTo(base.x() - px * TRIANGLE_HALF_WIDTH, base.y() - py * TRIANGLE_HALF_WIDTH);
                b.close();
                nodes.add(new PathNode(b.build(), background, markerStroke));
            }
            case DIAMOND_FILLED, DIAMOND_HOLLOW -> {
                Pt mid1 = new Pt(tip.x() - dirX * DIAMOND_LENGTH / 2.0 + px * DIAMOND_HALF_WIDTH,
                        tip.y() - dirY * DIAMOND_LENGTH / 2.0 + py * DIAMOND_HALF_WIDTH);
                Pt back = new Pt(tip.x() - dirX * DIAMOND_LENGTH, tip.y() - dirY * DIAMOND_LENGTH);
                Pt mid2 = new Pt(tip.x() - dirX * DIAMOND_LENGTH / 2.0 - px * DIAMOND_HALF_WIDTH,
                        tip.y() - dirY * DIAMOND_LENGTH / 2.0 - py * DIAMOND_HALF_WIDTH);
                Path.Builder b = Path.builder();
                b.moveTo(tip.x(), tip.y());
                b.lineTo(mid1.x(), mid1.y());
                b.lineTo(back.x(), back.y());
                b.lineTo(mid2.x(), mid2.y());
                b.close();
                nodes.add(new PathNode(b.build(), marker == ClassMarker.DIAMOND_FILLED ? lineFill : background,
                        markerStroke));
            }
            case ARROW_OPEN -> {
                Pt base = new Pt(tip.x() - dirX * ARROW_LENGTH, tip.y() - dirY * ARROW_LENGTH);
                Path.Builder b = Path.builder();
                b.moveTo(base.x() + px * ARROW_HALF_WIDTH, base.y() + py * ARROW_HALF_WIDTH);
                b.lineTo(tip.x(), tip.y());
                b.lineTo(base.x() - px * ARROW_HALF_WIDTH, base.y() - py * ARROW_HALF_WIDTH);
                nodes.add(new PathNode(b.build(), null, markerStroke));
            }
        }
        return nodes;
    }

    private record PortKey(String nodeId, PortSide side) {
    }

    private record PortRequest(int relationIndex, boolean source, double otherCoord, int tie) {
    }
}
