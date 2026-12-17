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
package io.github.naofum.mermaid4j.internal.requirement;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.PathUtils;
import io.github.naofum.mermaid4j.internal.geom.Pt;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.layout.EdgeGeometry;
import io.github.naofum.mermaid4j.internal.layout.LabelPlacement;
import io.github.naofum.mermaid4j.internal.layout.LayeredLayout;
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
import io.github.naofum.mermaid4j.internal.text.LabelNormalizer;
import io.github.naofum.mermaid4j.internal.text.TextBlock;
import io.github.naofum.mermaid4j.internal.text.TextMeasurer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RequirementDiagram のレイアウトとシーン構築。
 */
public final class RequirementLayout {

    private static final double PAD_X = 14.0;
    private static final double HEADER_PAD_Y = 8.0;
    private static final double KIND_GAP = 2.0;
    private static final double BODY_PAD_Y = 6.0;
    private static final double NAME_WRAP = 200.0;
    private static final double BODY_WRAP = 240.0;
    private static final double MIN_REQUIREMENT_WIDTH = 180.0;
    private static final double MIN_ELEMENT_WIDTH = 140.0;
    private static final double NODE_GAP = 38.0;
    private static final double RANK_GAP = 82.0;
    private static final double EDGE_STUB = 30.0;
    private static final double ARROW_LENGTH = 9.0;
    private static final double ARROW_HALF_WIDTH = 4.5;
    private static final double[] LABEL_FRACTIONS = {0.5, 0.42, 0.58, 0.34, 0.66, 0.26, 0.74};

    private RequirementLayout() {
    }

    private static final class NodeMetrics {
        RequirementNode node;
        boolean requirement;
        TextBlock kindBlock;
        TextBlock nameBlock;
        TextBlock bodyBlock;
        double width;
        double height;
        double headerHeight;
    }

    /**
     * RequirementDiagram をレイアウトする。
     */
    public static DiagramLayout layout(RequirementModel model, RenderContext ctx) {
        RenderConfig config = ctx.config();
        ThemePalette palette = ctx.palette();
        TextMeasurer measurer = ctx.measurer();
        List<RenderWarning> warnings = ctx.warnings();
        String fontFamily = config.fontFamily();
        FontSpec nameFont = new FontSpec(config.fontSize(), true, false);
        FontSpec kindFont = new FontSpec(Math.max(10.0, config.fontSize() - 2.0), false, false);
        FontSpec bodyFont = new FontSpec(Math.max(10.0, config.fontSize() - 1.0), false, false);
        FontSpec labelFont = new FontSpec(Math.max(10.0, config.fontSize() - 2.0), false, false);

        Map<String, NodeMetrics> metrics = new LinkedHashMap<>();
        for (RequirementNode node : model.nodes()) {
            ctx.checkDeadline();
            NodeMetrics m = new NodeMetrics();
            m.node = node;
            m.requirement = node instanceof RequirementDef;
            List<String> bodyLines = new ArrayList<>();
            double minWidth;
            String kindText;
            if (node instanceof RequirementDef def) {
                kindText = def.kind().displayName();
                List<String> nameLines = LabelNormalizer.normalize(def.name(), def.line(), def.column(),
                        warnings, measurer, nameFont, NAME_WRAP, true);
                m.nameBlock = TextBlock.measure(measurer, nameFont, nameLines);
                addBodyField(bodyLines, "id: " + def.id(), def.line(), def.column(), warnings, measurer, bodyFont);
                addBodyField(bodyLines, "text: " + def.text(), def.line(), def.column(), warnings, measurer,
                        bodyFont);
                addBodyField(bodyLines, "risk: " + def.risk().displayName(), def.line(), def.column(), warnings,
                        measurer, bodyFont);
                addBodyField(bodyLines, "verifymethod: " + def.verifyMethod().displayName(), def.line(),
                        def.column(), warnings, measurer, bodyFont);
                minWidth = MIN_REQUIREMENT_WIDTH;
            } else {
                ElementDef def = (ElementDef) node;
                kindText = "element";
                List<String> nameLines = LabelNormalizer.normalize(def.name(), def.line(), def.column(),
                        warnings, measurer, nameFont, NAME_WRAP, true);
                m.nameBlock = TextBlock.measure(measurer, nameFont, nameLines);
                if (def.type() != null) {
                    addBodyField(bodyLines, "type: " + def.type(), def.line(), def.column(), warnings, measurer,
                            bodyFont);
                }
                if (def.docRef() != null) {
                    addBodyField(bodyLines, "docref: " + def.docRef(), def.line(), def.column(), warnings,
                            measurer, bodyFont);
                }
                minWidth = MIN_ELEMENT_WIDTH;
            }
            m.kindBlock = TextBlock.measure(measurer, kindFont, List.of(kindText));
            m.bodyBlock = bodyLines.isEmpty() ? null : TextBlock.measure(measurer, bodyFont, bodyLines);
            m.headerHeight = HEADER_PAD_Y + m.kindBlock.height() + KIND_GAP + m.nameBlock.height() + HEADER_PAD_Y;
            double bodyHeight = m.bodyBlock == null ? 0.0 : BODY_PAD_Y + m.bodyBlock.height() + BODY_PAD_Y;
            double maxTextW = Math.max(m.kindBlock.width(), m.nameBlock.width());
            if (m.bodyBlock != null) {
                maxTextW = Math.max(maxTextW, m.bodyBlock.width());
            }
            m.width = Math.ceil(Math.max(minWidth, maxTextW + 2.0 * PAD_X));
            m.height = Math.ceil(m.headerHeight + bodyHeight);
            metrics.put(node.name(), m);
        }

        List<LayeredLayout.LNode> lnodes = new ArrayList<>();
        for (RequirementNode node : model.nodes()) {
            NodeMetrics m = metrics.get(node.name());
            lnodes.add(new LayeredLayout.LNode(node.name(), m.width, m.height));
        }
        List<LayeredLayout.LEdge> ledges = new ArrayList<>();
        for (RequirementRelation rel : model.relationships()) {
            ledges.add(new LayeredLayout.LEdge(rel.index(), rel.source(), rel.target()));
        }
        LayoutDirection direction = model.direction();
        LayeredLayout.Result layout = LayeredLayout.layout(lnodes, ledges, direction, ctx, NODE_GAP, RANK_GAP);
        Map<String, Rect> rects = new LinkedHashMap<>(layout.rects());

        Map<PortKey, List<PortRequest>> requests = new LinkedHashMap<>();
        for (RequirementRelation rel : model.relationships()) {
            LayeredLayout.EdgePath info = layout.edges().get(rel.index());
            boolean forward = info != null && info.forward();
            PortSide outSide = EdgeGeometry.sourceSide(direction, forward);
            PortSide inSide = outSide.opposite();
            Rect sr = rects.get(rel.source());
            Rect tr = rects.get(rel.target());
            if (sr == null || tr == null) {
                continue;
            }
            boolean horizontalSide = outSide == PortSide.LEFT || outSide == PortSide.RIGHT;
            double sourceOther = horizontalSide ? tr.centerY() : tr.centerX();
            double targetOther = horizontalSide ? sr.centerY() : sr.centerX();
            requests.computeIfAbsent(new PortKey(rel.source(), outSide), k -> new ArrayList<>())
                    .add(new PortRequest(rel.index(), true, sourceOther, rel.index() * 2));
            requests.computeIfAbsent(new PortKey(rel.target(), inSide), k -> new ArrayList<>())
                    .add(new PortRequest(rel.index(), false, targetOther, rel.index() * 2 + 1));
        }
        Map<Integer, Pt> sourcePorts = new LinkedHashMap<>();
        Map<Integer, Pt> targetPorts = new LinkedHashMap<>();
        for (Map.Entry<PortKey, List<PortRequest>> entry : requests.entrySet()) {
            List<PortRequest> list = entry.getValue();
            list.sort(Comparator.comparingDouble(PortRequest::otherCoord).thenComparingInt(PortRequest::tie));
            Rect rect = rects.get(entry.getKey().nodeName());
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

        List<SceneNode> nodeNodes = new ArrayList<>();
        for (RequirementNode node : model.nodes()) {
            ctx.checkDeadline();
            nodeNodes.add(renderNode(metrics.get(node.name()), rects.get(node.name()), palette, kindFont, nameFont,
                    bodyFont, fontFamily));
        }
        List<SceneNode> edgeGroups = new ArrayList<>();
        List<SceneNode> labelGroups = new ArrayList<>();
        List<Rect> placedLabels = new ArrayList<>();
        List<Rect> nodeRects = List.copyOf(rects.values());
        for (RequirementRelation rel : model.relationships()) {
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
            double[] tangent = PathUtils.tangentAtEnd(raw);
            Path strokePath = PathUtils.trimEnd(raw, ARROW_LENGTH);
            List<SceneNode> group = new ArrayList<>();
            group.add(new PathNode(strokePath, null,
                    new Stroke(palette.line(), 1.0, 1.4, List.of(), LineCap.ROUND, LineJoin.ROUND)));
            group.add(arrowNode(tp, tangent[0], tangent[1], palette.line()));
            edgeGroups.add(Group.identified(group));
            addLabel(raw, rel.kind().displayName(), LABEL_FRACTIONS, nodeRects, placedLabels, labelGroups,
                    labelFont, palette, fontFamily, measurer);
        }
        List<SceneNode> all = new ArrayList<>();
        all.addAll(nodeNodes);
        all.addAll(edgeGroups);
        all.addAll(labelGroups);
        return SceneOps.normalize(all);
    }

    private static void addBodyField(List<String> out, String raw, int line, int column, List<RenderWarning> warnings,
                                     TextMeasurer measurer, FontSpec font) {
        out.addAll(LabelNormalizer.normalize(raw, line, column, warnings, measurer, font, BODY_WRAP, true));
    }

    private static SceneNode renderNode(NodeMetrics m, Rect rect, ThemePalette palette, FontSpec kindFont,
                                        FontSpec nameFont, FontSpec bodyFont, String fontFamily) {
        double x = rect.x();
        double y = rect.y();
        Fill fill;
        if (m.requirement) {
            fill = Fill.of(palette.nodeFill());
        } else {
            fill = Fill.of(mix(palette.pieColor(0), palette.background(), 0.14));
        }
        Stroke border = new Stroke(palette.nodeStroke(), 1.0, 1.5, List.of(), LineCap.ROUND, LineJoin.ROUND);
        Fill textFill = Fill.of(palette.nodeText());
        List<SceneNode> items = new ArrayList<>();
        items.add(RectNode.rounded(x, y, rect.width(), rect.height(), 4.0, fill, border));
        if (m.bodyBlock != null) {
            Stroke divider = new Stroke(palette.nodeStroke(), 1.0, 1.0, List.of(), LineCap.BUTT, LineJoin.MITER);
            Path line = Path.builder().moveTo(x, y + m.headerHeight)
                    .lineTo(x + rect.width(), y + m.headerHeight).build();
            items.add(new PathNode(line, null, divider));
        }
        double top = y + HEADER_PAD_Y;
        items.add(TextNode.fromBlock(rect.centerX(), top, Anchor.MIDDLE, m.kindBlock, kindFont, fontFamily, textFill));
        top += m.kindBlock.height() + KIND_GAP;
        items.add(TextNode.fromBlock(rect.centerX(), top, Anchor.MIDDLE, m.nameBlock, nameFont, fontFamily, textFill));
        if (m.bodyBlock != null) {
            items.add(TextNode.fromBlock(x + PAD_X, y + m.headerHeight + BODY_PAD_Y, Anchor.START, m.bodyBlock,
                    bodyFont, fontFamily, textFill));
        }
        return Group.identified(items);
    }

    private static PathNode arrowNode(Pt tip, double dirX, double dirY, Rgba color) {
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

    private static void addLabel(Path rawPath, String rawText, double[] fractions, List<Rect> nodeRects,
                                 List<Rect> placedLabels, List<SceneNode> labelGroups, FontSpec labelFont,
                                 ThemePalette palette, String fontFamily, TextMeasurer measurer) {
        TextBlock block = TextBlock.measure(measurer, labelFont, List.of(rawText));
        Rect bestBox = LabelPlacement.choose(rawPath, block, 4.0, 2.0, fractions, nodeRects, placedLabels);
        placedLabels.add(bestBox);
        List<SceneNode> items = new ArrayList<>();
        items.add(RectNode.rounded(bestBox.x(), bestBox.y(), bestBox.width(), bestBox.height(), 3.0,
                Fill.of(palette.edgeLabelBackground()), null));
        items.add(TextNode.fromBlock(bestBox.centerX(), bestBox.centerY() - block.height() / 2.0, Anchor.MIDDLE,
                block, labelFont, fontFamily, Fill.of(palette.text())));
        labelGroups.add(Group.identified(items));
    }

    private static Rgba mix(Rgba color, Rgba background, double colorRatio) {
        double bgRatio = 1.0 - colorRatio;
        return new Rgba(
                (int) Math.round(color.r() * colorRatio + background.r() * bgRatio),
                (int) Math.round(color.g() * colorRatio + background.g() * bgRatio),
                (int) Math.round(color.b() * colorRatio + background.b() * bgRatio),
                1.0);
    }

    private record PortKey(String nodeName, PortSide side) {
    }

    private record PortRequest(int relationshipIndex, boolean source, double otherCoord, int tie) {
    }
}
