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

import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.LineCap;
import io.github.naofum.mermaid4j.internal.scene.LineJoin;
import io.github.naofum.mermaid4j.internal.scene.Stroke;
import io.github.naofum.mermaid4j.internal.style.StyleOverrides;
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.text.FontSpec;

import java.util.List;

/**
 * テーマとスタイル上書きからノード・エッジの最終的な見た目を解決する。
 */
final class FlowStyleResolver {

    private FlowStyleResolver() {
    }

    static NodeVisual node(FlowchartModel model, FlowNode node, RenderContext ctx) {
        ThemePalette palette = ctx.palette();
        RenderConfig config = ctx.config();
        StyleOverrides o = model.resolveNodeOverrides(node);
        double opacity = o.opacity() != null ? o.opacity() : 1.0;
        Rgba fillColor = o.fill() != null ? o.fill() : palette.nodeFill();
        double fillOpacity = (o.fillOpacity() != null ? o.fillOpacity() : 1.0) * opacity;
        Fill fill = new Fill(fillColor, fillOpacity);
        Rgba strokeColor = o.stroke() != null ? o.stroke() : palette.nodeStroke();
        double strokeOpacity = (o.strokeOpacity() != null ? o.strokeOpacity() : 1.0) * opacity;
        double strokeWidth = o.strokeWidth() != null ? o.strokeWidth() : 1.5;
        List<Double> dash = o.dashArray() != null ? o.dashArray() : List.of();
        Stroke stroke = new Stroke(strokeColor, strokeOpacity, strokeWidth, dash, LineCap.ROUND, LineJoin.ROUND);
        Rgba textColor = o.color() != null ? o.color() : palette.nodeText();
        Fill textFill = new Fill(textColor, opacity);
        double fontSize = o.fontSize() != null ? o.fontSize() : config.fontSize();
        boolean bold = o.bold() != null && o.bold();
        boolean italic = o.italic() != null && o.italic();
        return new NodeVisual(fill, stroke, textFill, new FontSpec(fontSize, bold, italic));
    }

    static NodeVisual subgraph(FlowchartModel model, FlowSubgraph subgraph, RenderContext ctx) {
        ThemePalette palette = ctx.palette();
        RenderConfig config = ctx.config();
        StyleOverrides o = model.resolveSubgraphOverrides(subgraph);
        double opacity = o.opacity() != null ? o.opacity() : 1.0;
        Rgba fillColor = o.fill() != null ? o.fill() : palette.clusterFill();
        double fillOpacity = (o.fillOpacity() != null ? o.fillOpacity() : 1.0) * opacity;
        Fill fill = new Fill(fillColor, fillOpacity);
        Rgba strokeColor = o.stroke() != null ? o.stroke() : palette.clusterStroke();
        double strokeOpacity = (o.strokeOpacity() != null ? o.strokeOpacity() : 1.0) * opacity;
        double strokeWidth = o.strokeWidth() != null ? o.strokeWidth() : 1.2;
        List<Double> dash = o.dashArray() != null ? o.dashArray() : List.of();
        Stroke stroke = new Stroke(strokeColor, strokeOpacity, strokeWidth, dash, LineCap.ROUND, LineJoin.ROUND);
        Rgba textColor = o.color() != null ? o.color() : palette.clusterText();
        Fill textFill = new Fill(textColor, opacity);
        double fontSize = o.fontSize() != null ? o.fontSize() : config.fontSize();
        boolean bold = o.bold() == null || o.bold();
        boolean italic = o.italic() != null && o.italic();
        return new NodeVisual(fill, stroke, textFill, new FontSpec(fontSize, bold, italic));
    }

    static EdgeVisual edge(FlowchartModel model, FlowEdge edge, RenderContext ctx) {
        ThemePalette palette = ctx.palette();
        RenderConfig config = ctx.config();
        StyleOverrides o = model.resolveEdgeOverrides(edge.index());
        double opacity = o.opacity() != null ? o.opacity() : 1.0;
        Rgba color;
        if (o.stroke() != null) {
            color = o.stroke();
        } else if (o.color() != null) {
            color = o.color();
        } else {
            color = palette.line();
        }
        double strokeOpacity = (o.strokeOpacity() != null ? o.strokeOpacity() : 1.0) * opacity;
        double baseWidth = switch (edge.style().line()) {
            case THICK -> 2.5;
            case INVISIBLE -> 0.0;
            default -> 1.5;
        };
        double width = o.strokeWidth() != null ? o.strokeWidth() : baseWidth;
        List<Double> dash;
        if (o.dashArray() != null) {
            dash = o.dashArray();
        } else if (edge.style().line() == LineStyle.DOTTED) {
            dash = List.of(5.0, 5.0);
        } else {
            dash = List.of();
        }
        Stroke stroke = new Stroke(color, strokeOpacity, width, dash, LineCap.ROUND, LineJoin.ROUND);
        Fill markerFill = new Fill(color, strokeOpacity);
        Fill textFill = new Fill(palette.text(), 1.0);
        Fill labelBg = new Fill(palette.edgeLabelBackground(), 1.0);
        FontSpec labelFont = FontSpec.normal(Math.max(10.0, config.fontSize() - 2.0));
        return new EdgeVisual(stroke, markerFill, textFill, labelBg, labelFont, edge.style());
    }
}
