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
package io.github.naofum.mermaid4j.internal.mindmap;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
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
import io.github.naofum.mermaid4j.internal.text.LabelNormalizer;
import io.github.naofum.mermaid4j.internal.text.TextBlock;
import io.github.naofum.mermaid4j.internal.text.TextMeasurer;

import java.util.ArrayList;
import java.util.List;

/**
 * マインドマップのレイアウトとシーン構築。
 */
public final class MindmapLayout {

    private static final double H_GAP = 56.0;
    private static final double V_GAP = 18.0;
    private static final Rgba DARK_TEXT = Rgba.fromHex("#1a1a1a");
    private static final Rgba LIGHT_TEXT = Rgba.fromHex("#ffffff");

    private MindmapLayout() {
    }

    /**
     * マインドマップをレイアウトする。
     */
    public static DiagramLayout layout(MindmapModel model, RenderContext ctx) {
        return new Impl(model, ctx).run();
    }

    private record ShapeSize(double width, double height) {
    }

    private static final class LayoutNode {
        MindmapNode model;
        int index;
        int depth;
        int branch;
        int side;
        FontSpec font;
        TextBlock block;
        double width;
        double height;
        double x;
        double y;
        Rgba fill;
        Rgba stroke;
        Rgba text;
        double strokeWidth;
    }

    private static final class Impl {
        private final MindmapModel model;
        private final RenderContext ctx;
        private final RenderConfig config;
        private final ThemePalette palette;
        private final TextMeasurer measurer;
        private final List<RenderWarning> warnings;
        private final String fontFamily;
        private final int n;
        private final LayoutNode[] nodes;
        private final double[] subtreeHeight;

        Impl(MindmapModel model, RenderContext ctx) {
            this.model = model;
            this.ctx = ctx;
            this.config = ctx.config();
            this.palette = ctx.palette();
            this.measurer = ctx.measurer();
            this.warnings = ctx.warnings();
            this.fontFamily = config.fontFamily();
            this.n = model.nodes().size();
            this.nodes = new LayoutNode[n];
            this.subtreeHeight = new double[n];
        }

        DiagramLayout run() {
            buildNodes();
            computeSubtreeHeights(model.rootIndex());
            LayoutNode root = nodes[model.rootIndex()];
            root.x = -root.width / 2.0;
            root.y = -root.height / 2.0;
            List<Integer> right = new ArrayList<>();
            List<Integer> left = new ArrayList<>();
            List<Integer> rootChildren = root.model.children();
            for (int j = 0; j < rootChildren.size(); j++) {
                if (j % 2 == 0) {
                    right.add(rootChildren.get(j));
                } else {
                    left.add(rootChildren.get(j));
                }
            }
            placeSide(right, root.x + root.width + H_GAP, 1);
            placeSide(left, root.x - H_GAP, -1);

            List<SceneNode> scene = new ArrayList<>();
            List<SceneNode> edgeNodes = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                ctx.checkDeadline();
                LayoutNode node = nodes[i];
                if (node.model.parentIndex() < 0) {
                    continue;
                }
                LayoutNode parent = nodes[node.model.parentIndex()];
                boolean isRight = node.side > 0;
                double sx = isRight ? parent.x + parent.width : parent.x;
                double sy = parent.y + parent.height / 2.0;
                double ex = isRight ? node.x : node.x + node.width;
                double ey = node.y + node.height / 2.0;
                double dx = ex - sx;
                Path path = Path.builder().moveTo(sx, sy)
                        .cubicTo(sx + dx * 0.5, sy, ex - dx * 0.5, ey, ex, ey).build();
                double strokeWidth = node.depth == 1 ? 4.0 : node.depth == 2 ? 3.0 : 2.0;
                Rgba branchColor = palette.pieColor(node.branch);
                Stroke stroke = new Stroke(branchColor, 1.0, strokeWidth, List.of(), LineCap.ROUND, LineJoin.ROUND);
                edgeNodes.add(new PathNode(path, null, stroke));
            }
            if (!edgeNodes.isEmpty()) {
                scene.add(Group.of(edgeNodes));
            }
            for (int i = 0; i < n; i++) {
                ctx.checkDeadline();
                scene.add(renderNode(nodes[i]));
            }
            return SceneOps.normalize(scene);
        }

        private void buildNodes() {
            int[] depth = new int[n];
            int[] branch = new int[n];
            int[] side = new int[n];
            depth[model.rootIndex()] = 0;
            branch[model.rootIndex()] = -1;
            side[model.rootIndex()] = 0;
            List<Integer> rootChildren = model.root().children();
            for (int j = 0; j < rootChildren.size(); j++) {
                int ch = rootChildren.get(j);
                depth[ch] = 1;
                branch[ch] = j;
                side[ch] = j % 2 == 0 ? 1 : -1;
            }
            for (int i = 0; i < n; i++) {
                ctx.checkDeadline();
                MindmapNode node = model.node(i);
                if (node.parentIndex() >= 0) {
                    depth[i] = depth[node.parentIndex()] + 1;
                    if (depth[i] > 1) {
                        branch[i] = branch[node.parentIndex()];
                        side[i] = side[node.parentIndex()];
                    }
                }
                LayoutNode ln = new LayoutNode();
                ln.model = node;
                ln.index = i;
                ln.depth = depth[i];
                ln.branch = branch[i];
                ln.side = side[i];
                ln.font = depth[i] == 0
                        ? new FontSpec(Math.min(96.0, config.fontSize() + 2.0), true, false)
                        : depth[i] == 1 ? new FontSpec(config.fontSize(), true, false) : ctx.baseFont();
                List<String> lines = LabelNormalizer.normalize(node.label(), node.line(), node.column(), warnings,
                        measurer, ln.font, config.wrappingWidth(), true);
                ln.block = TextBlock.measure(measurer, ln.font, lines);
                ShapeSize size = measureShape(node.shape(), ln.block.width(), ln.block.height());
                ln.width = size.width();
                ln.height = size.height();
                if (depth[i] == 0) {
                    ln.fill = palette.nodeFill();
                    ln.stroke = palette.nodeStroke();
                    ln.text = palette.nodeText();
                    ln.strokeWidth = 2.0;
                } else {
                    Rgba c = palette.pieColor(branch[i]);
                    ln.fill = c;
                    ln.stroke = darken(c);
                    ln.text = contrastText(c);
                    ln.strokeWidth = 1.2;
                }
                nodes[i] = ln;
            }
        }

        private ShapeSize measureShape(MindmapShape shape, double textW, double textH) {
            return switch (shape) {
                case RECT -> new ShapeSize(Math.max(48.0, textW + 28.0), Math.max(32.0, textH + 16.0));
                case ROUND -> new ShapeSize(Math.max(48.0, textW + 32.0), Math.max(34.0, textH + 18.0));
                case CIRCLE -> {
                    double a = textW / 2.0 + 8.0;
                    double b = textH / 2.0 + 6.0;
                    double r = Math.max(26.0, Math.sqrt(a * a + b * b));
                    yield new ShapeSize(2.0 * r, 2.0 * r);
                }
                case HEXAGON -> {
                    double h = Math.max(36.0, textH + 18.0);
                    double side = Math.min(20.0, h * 0.35);
                    yield new ShapeSize(Math.max(56.0, textW + 2.0 * side + 18.0), h);
                }
                case CLOUD -> new ShapeSize(Math.max(64.0, textW + 36.0), Math.max(42.0, textH + 24.0));
                case BANG -> new ShapeSize(Math.max(66.0, textW + 38.0), Math.max(44.0, textH + 26.0));
            };
        }

        private double computeSubtreeHeights(int idx) {
            LayoutNode node = nodes[idx];
            double self = node.height;
            double childrenTotal = 0.0;
            List<Integer> children = node.model.children();
            for (int i = 0; i < children.size(); i++) {
                if (i > 0) {
                    childrenTotal += V_GAP;
                }
                childrenTotal += computeSubtreeHeights(children.get(i));
            }
            double h = Math.max(self, childrenTotal);
            subtreeHeight[idx] = h;
            return h;
        }

        private void placeSide(List<Integer> children, double anchorX, int sign) {
            if (children.isEmpty()) {
                return;
            }
            double total = 0.0;
            for (int i = 0; i < children.size(); i++) {
                if (i > 0) {
                    total += V_GAP;
                }
                total += subtreeHeight[children.get(i)];
            }
            double y = -total / 2.0;
            for (int i = 0; i < children.size(); i++) {
                int ch = children.get(i);
                placeSubtree(ch, anchorX, y, sign);
                y += subtreeHeight[ch] + V_GAP;
            }
        }

        private void placeSubtree(int idx, double anchorX, double topY, int sign) {
            LayoutNode node = nodes[idx];
            double nodeTop = topY + (subtreeHeight[idx] - node.height) / 2.0;
            node.x = sign > 0 ? anchorX : anchorX - node.width;
            node.y = nodeTop;
            List<Integer> children = node.model.children();
            if (children.isEmpty()) {
                return;
            }
            double childrenTotal = 0.0;
            for (int i = 0; i < children.size(); i++) {
                if (i > 0) {
                    childrenTotal += V_GAP;
                }
                childrenTotal += subtreeHeight[children.get(i)];
            }
            double childY = topY + (subtreeHeight[idx] - childrenTotal) / 2.0;
            double childAnchor = sign > 0 ? node.x + node.width + H_GAP : node.x - H_GAP;
            for (int i = 0; i < children.size(); i++) {
                int ch = children.get(i);
                placeSubtree(ch, childAnchor, childY, sign);
                childY += subtreeHeight[ch] + V_GAP;
            }
        }

        private SceneNode renderNode(LayoutNode node) {
            List<SceneNode> items = new ArrayList<>();
            Fill fill = Fill.of(node.fill);
            Stroke stroke = new Stroke(node.stroke, 1.0, node.strokeWidth, List.of(), LineCap.ROUND, LineJoin.ROUND);
            double x = node.x;
            double y = node.y;
            double w = node.width;
            double h = node.height;
            double cx = x + w / 2.0;
            double cy = y + h / 2.0;
            switch (node.model.shape()) {
                case RECT -> items.add(RectNode.plain(x, y, w, h, fill, stroke));
                case ROUND -> items.add(RectNode.rounded(x, y, w, h, 8.0, fill, stroke));
                case CIRCLE -> items.add(new EllipseNode(cx, cy, w / 2.0, h / 2.0, fill, stroke));
                case HEXAGON -> items.add(hexagon(x, y, w, h, fill, stroke));
                case CLOUD -> items.add(cloud(x, y, w, h, fill, stroke));
                case BANG -> items.add(bang(cx, cy, w / 2.0, h / 2.0, fill, stroke));
            }
            items.add(TextNode.fromBlock(cx, cy - node.block.height() / 2.0, Anchor.MIDDLE, node.block, node.font,
                    fontFamily, Fill.of(node.text)));
            return Group.identified(items);
        }

        private PathNode hexagon(double x, double y, double w, double h, Fill fill, Stroke stroke) {
            double side = Math.min(20.0, h * 0.35);
            double cy = y + h / 2.0;
            double[] xs = {x + side, x + w - side, x + w, x + w - side, x + side, x};
            double[] ys = {y, y, cy, y + h, y + h, cy};
            return polygon(xs, ys, fill, stroke);
        }

        private PathNode cloud(double x, double y, double w, double h, Fill fill, Stroke stroke) {
            Path.Builder b = Path.builder();
            b.moveTo(x + 0.22 * w, y + 0.35 * h);
            b.cubicTo(x + 0.08 * w, y + 0.30 * h, x + 0.04 * w, y + 0.55 * h, x + 0.16 * w, y + 0.66 * h);
            b.cubicTo(x + 0.10 * w, y + 0.88 * h, x + 0.34 * w, y + 0.98 * h, x + 0.48 * w, y + 0.84 * h);
            b.cubicTo(x + 0.60 * w, y + 0.98 * h, x + 0.86 * w, y + 0.92 * h, x + 0.84 * w, y + 0.70 * h);
            b.cubicTo(x + 0.98 * w, y + 0.62 * h, x + 0.96 * w, y + 0.34 * h, x + 0.80 * w, y + 0.28 * h);
            b.cubicTo(x + 0.76 * w, y + 0.06 * h, x + 0.44 * w, y + 0.04 * h, x + 0.36 * w, y + 0.22 * h);
            b.cubicTo(x + 0.32 * w, y + 0.24 * h, x + 0.27 * w, y + 0.28 * h, x + 0.22 * w, y + 0.35 * h);
            b.close();
            return new PathNode(b.build(), fill, stroke);
        }

        private PathNode bang(double cx, double cy, double rx, double ry, Fill fill, Stroke stroke) {
            int points = 24;
            double[] xs = new double[points];
            double[] ys = new double[points];
            for (int i = 0; i < points; i++) {
                double angle = -Math.PI / 2.0 + 2.0 * Math.PI * i / points;
                double factor = i % 2 == 0 ? 1.0 : 0.72;
                xs[i] = cx + Math.cos(angle) * rx * factor;
                ys[i] = cy + Math.sin(angle) * ry * factor;
            }
            return polygon(xs, ys, fill, stroke);
        }

        private PathNode polygon(double[] xs, double[] ys, Fill fill, Stroke stroke) {
            Path.Builder b = Path.builder();
            b.moveTo(xs[0], ys[0]);
            for (int i = 1; i < xs.length; i++) {
                b.lineTo(xs[i], ys[i]);
            }
            b.close();
            return new PathNode(b.build(), fill, stroke);
        }

        private static Rgba darken(Rgba c) {
            return new Rgba((int) Math.round(c.r() * 0.72), (int) Math.round(c.g() * 0.72),
                    (int) Math.round(c.b() * 0.72), c.alpha());
        }

        private static Rgba contrastText(Rgba background) {
            double luma = (0.2126 * background.r() + 0.7152 * background.g() + 0.0722 * background.b()) / 255.0;
            return luma >= 0.58 ? DARK_TEXT : LIGHT_TEXT;
        }
    }
}
