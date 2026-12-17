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

import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Pt;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.EllipseNode;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.Stroke;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import io.github.naofum.mermaid4j.internal.text.FontSpec;
import io.github.naofum.mermaid4j.internal.text.TextBlock;

import java.util.ArrayList;
import java.util.List;

/**
 * 14 図形のサイズ計算、形状パス、境界上のポート位置。
 */
final class ShapeGeometry {

    /** 図形の計算サイズ。 */
    record Size(double width, double height) {
    }

    private static final double DOUBLE_CIRCLE_GAP = 5.5;

    private ShapeGeometry() {
    }

    static Size size(Shape shape, TextBlock block) {
        return size(shape, block.width(), block.height());
    }

    static Size size(Shape shape, double textW, double textH) {
        return switch (shape) {
            case RECT -> new Size(Math.max(40, textW + 32), Math.max(36, textH + 20));
            case ROUND -> new Size(Math.max(40, textW + 32), Math.max(36, textH + 20));
            case STADIUM -> {
                double h = Math.max(38, textH + 20);
                double r = h / 2.0;
                yield new Size(Math.max(48, textW + 2 * r + 16), h);
            }
            case SUBROUTINE -> new Size(Math.max(48, textW + 44), Math.max(36, textH + 20));
            case CYLINDER -> new Size(Math.max(48, textW + 32), Math.max(44, textH + 26));
            case CIRCLE -> {
                double r = circleInnerRadius(textW, textH);
                yield new Size(2 * r, 2 * r);
            }
            case DOUBLE_CIRCLE -> {
                double r = circleInnerRadius(textW, textH) + DOUBLE_CIRCLE_GAP;
                yield new Size(2 * r, 2 * r);
            }
            case DIAMOND -> {
                double a = textW / 2.0 + 8;
                double b = textH / 2.0 + 6;
                double halfH = Math.max(30, 2 * b + 8);
                double halfW = a * halfH / Math.max(1.0, halfH - b);
                yield new Size(Math.max(80, 2 * halfW), 2 * halfH);
            }
            case HEXAGON -> {
                double h = Math.max(36, textH + 20);
                double side = Math.min(22, h * 0.36);
                yield new Size(Math.max(56, textW + 2 * side + 20), h);
            }
            case PARALLELOGRAM_RIGHT, PARALLELOGRAM_LEFT -> {
                double h = Math.max(36, textH + 20);
                double slant = Math.min(20, h * 0.32);
                yield new Size(Math.max(56, textW + 2 * slant + 28), h);
            }
            case TRAPEZOID, TRAPEZOID_ALT -> {
                double h = Math.max(36, textH + 20);
                double inset = Math.min(20, h * 0.32);
                yield new Size(Math.max(56, textW + 2 * inset + 24), h);
            }
            case ASYMMETRIC -> {
                double h = Math.max(36, textH + 20);
                double p = Math.min(16, h * 0.22);
                yield new Size(Math.max(56, textW + 2 * p + 24), h);
            }
        };
    }

    private static double circleInnerRadius(double textW, double textH) {
        double a = textW / 2.0 + 6;
        double b = textH / 2.0 + 4;
        return Math.max(22, Math.sqrt(a * a + b * b) / 0.90);
    }

    private static double roundRadius(double h) {
        return Math.min(12.0, h / 2.0);
    }

    private static double cylinderCap(double h) {
        return Math.min(16.0, h * 0.28);
    }

    private static double hexSide(double h) {
        return Math.min(22.0, h * 0.36);
    }

    private static double slant(double h) {
        return Math.min(20.0, h * 0.32);
    }

    private static double trapezoidInset(double h) {
        return Math.min(20.0, h * 0.32);
    }

    private static double asymPoint(double h) {
        return Math.min(16.0, h * 0.22);
    }

    static double textOffsetY(Shape shape, Rect rect) {
        return shape == Shape.CYLINDER ? cylinderCap(rect.height()) / 2.0 : 0.0;
    }

    /**
     * ノードの図形とラベルをシーンノードとして描画する。
     */
    static Group render(Rect rect, Shape shape, TextBlock label, FontSpec font, NodeVisual visual, String fontFamily) {
        List<SceneNode> nodes = new ArrayList<>();
        appendShape(rect, shape, visual.fill(), visual.stroke(), nodes);
        double topY = rect.centerY() + textOffsetY(shape, rect) - label.height() / 2.0;
        TextNode text = TextNode.fromBlock(rect.centerX(), topY, Anchor.MIDDLE, label, font, fontFamily,
                visual.textFill());
        nodes.add(text);
        return Group.identified(nodes);
    }

    /** Markdown ラベルのノードを描画する。 */
    static Group renderRich(Rect rect, Shape shape, FlowRichLabel label, NodeVisual visual, String fontFamily) {
        List<SceneNode> nodes = new ArrayList<>();
        appendShape(rect, shape, visual.fill(), visual.stroke(), nodes);
        double topY = rect.centerY() + textOffsetY(shape, rect) - label.height() / 2.0;
        label.render(nodes, rect.centerX(), topY, Anchor.MIDDLE, visual.font(), fontFamily, visual.textFill());
        return Group.identified(nodes);
    }

    private static void appendShape(Rect rect, Shape shape, Fill fill, Stroke stroke, List<SceneNode> nodes) {
        double x = rect.x();
        double y = rect.y();
        double w = rect.width();
        double h = rect.height();
        double cx = rect.centerX();
        double cy = rect.centerY();
        switch (shape) {
            case RECT -> nodes.add(RectNode.plain(x, y, w, h, fill, stroke));
            case ROUND -> nodes.add(RectNode.rounded(x, y, w, h, roundRadius(h), fill, stroke));
            case STADIUM -> nodes.add(RectNode.rounded(x, y, w, h, h / 2.0, fill, stroke));
            case SUBROUTINE -> {
                nodes.add(RectNode.plain(x, y, w, h, fill, stroke));
                nodes.add(lineNode(x + 8, y, x + 8, y + h, stroke));
                nodes.add(lineNode(x + w - 8, y, x + w - 8, y + h, stroke));
            }
            case CYLINDER -> {
                double cap = cylinderCap(h);
                double ry = cap / 2.0;
                double cyTop = y + ry;
                double cyBottom = y + h - ry;
                double rx = w / 2.0;
                double k = 4.0 / 3.0;
                Path.Builder b = Path.builder();
                b.moveTo(x, cyTop);
                b.cubicTo(x, cyTop - k * ry, x + w, cyTop - k * ry, x + w, cyTop);
                b.lineTo(x + w, cyBottom);
                b.cubicTo(x + w, cyBottom + k * ry, x, cyBottom + k * ry, x, cyBottom);
                b.close();
                nodes.add(new PathNode(b.build(), fill, stroke));
                nodes.add(new EllipseNode(cx, cyTop, rx, ry, null, stroke));
            }
            case CIRCLE -> nodes.add(new EllipseNode(cx, cy, w / 2.0, h / 2.0, fill, stroke));
            case DOUBLE_CIRCLE -> {
                double big = Math.min(w, h) / 2.0;
                nodes.add(new EllipseNode(cx, cy, big, big, fill, stroke));
                nodes.add(new EllipseNode(cx, cy, Math.max(1, big - DOUBLE_CIRCLE_GAP),
                        Math.max(1, big - DOUBLE_CIRCLE_GAP), null, stroke));
            }
            case DIAMOND -> nodes.add(polygon(fill, stroke,
                    new double[] {cx, x + w, cx, x},
                    new double[] {y, cy, y + h, cy}));
            case HEXAGON -> {
                double side = hexSide(h);
                nodes.add(polygon(fill, stroke,
                        new double[] {x + side, x + w - side, x + w, x + w - side, x + side, x},
                        new double[] {y, y, cy, y + h, y + h, cy}));
            }
            case PARALLELOGRAM_RIGHT -> {
                double s = slant(h);
                nodes.add(polygon(fill, stroke,
                        new double[] {x + s, x + w, x + w - s, x},
                        new double[] {y, y, y + h, y + h}));
            }
            case PARALLELOGRAM_LEFT -> {
                double s = slant(h);
                nodes.add(polygon(fill, stroke,
                        new double[] {x, x + w - s, x + w, x + s},
                        new double[] {y, y, y + h, y + h}));
            }
            case TRAPEZOID -> {
                double inset = trapezoidInset(h);
                nodes.add(polygon(fill, stroke,
                        new double[] {x + inset, x + w - inset, x + w, x},
                        new double[] {y, y, y + h, y + h}));
            }
            case TRAPEZOID_ALT -> {
                double inset = trapezoidInset(h);
                nodes.add(polygon(fill, stroke,
                        new double[] {x, x + w, x + w - inset, x + inset},
                        new double[] {y, y, y + h, y + h}));
            }
            case ASYMMETRIC -> {
                double p = asymPoint(h);
                nodes.add(polygon(fill, stroke,
                        new double[] {x + p, x + w, x + w, x + p, x},
                        new double[] {y, y, y + h, y + h, cy}));
            }
            default -> throw new IllegalStateException("Unknown shape: " + shape);
        }
    }

    private static PathNode lineNode(double x1, double y1, double x2, double y2, Stroke stroke) {
        Path path = Path.builder().moveTo(x1, y1).lineTo(x2, y2).build();
        return new PathNode(path, null, stroke);
    }

    private static PathNode polygon(Fill fill, Stroke stroke, double[] xs, double[] ys) {
        Path.Builder b = Path.builder();
        b.moveTo(xs[0], ys[0]);
        for (int i = 1; i < xs.length; i++) {
            b.lineTo(xs[i], ys[i]);
        }
        b.close();
        return new PathNode(b.build(), fill, stroke);
    }

    /**
     * 指定した辺の割合（0〜1）に対応する図形境界上の点を返す。
     */
    static Pt port(Rect r, Shape shape, Side side, double fraction) {
        double f = Math.max(0.0, Math.min(1.0, fraction));
        return switch (side) {
            case TOP -> horizontalPort(r, shape, true, f);
            case BOTTOM -> horizontalPort(r, shape, false, f);
            case LEFT -> verticalPort(r, shape, true, f);
            case RIGHT -> verticalPort(r, shape, false, f);
        };
    }

    private static Pt horizontalPort(Rect r, Shape shape, boolean top, double f) {
        double x = r.x();
        double y = r.y();
        double w = r.width();
        double h = r.height();
        double cx = r.centerX();
        double cy = r.centerY();
        double minX;
        double maxX;
        switch (shape) {
            case ROUND -> {
                double rr = roundRadius(h);
                minX = x + rr;
                maxX = x + w - rr;
            }
            case STADIUM -> {
                double rr = h / 2.0;
                minX = x + rr;
                maxX = x + w - rr;
            }
            case HEXAGON -> {
                double side = hexSide(h);
                minX = x + side;
                maxX = x + w - side;
            }
            case PARALLELOGRAM_RIGHT -> {
                double s = slant(h);
                minX = top ? x + s : x;
                maxX = top ? x + w : x + w - s;
            }
            case PARALLELOGRAM_LEFT -> {
                double s = slant(h);
                minX = top ? x : x + s;
                maxX = top ? x + w - s : x + w;
            }
            case TRAPEZOID -> {
                double inset = trapezoidInset(h);
                minX = top ? x + inset : x;
                maxX = top ? x + w - inset : x + w;
            }
            case TRAPEZOID_ALT -> {
                double inset = trapezoidInset(h);
                minX = top ? x : x + inset;
                maxX = top ? x + w : x + w - inset;
            }
            case ASYMMETRIC -> {
                double p = asymPoint(h);
                minX = x + p;
                maxX = x + w;
            }
            default -> {
                minX = x;
                maxX = x + w;
            }
        }
        if (maxX < minX) {
            maxX = minX = cx;
        }
        double px = minX + (maxX - minX) * f;
        double py;
        switch (shape) {
            case CYLINDER -> {
                double cap = cylinderCap(h);
                double ry = cap / 2.0;
                double rx = w / 2.0;
                double dx = clamp((px - cx) / rx, -1.0, 1.0);
                double dy = Math.sqrt(Math.max(0.0, 1.0 - dx * dx)) * ry;
                py = top ? y + ry - dy : y + h - ry + dy;
            }
            case CIRCLE, DOUBLE_CIRCLE -> {
                double radius = Math.min(w, h) / 2.0;
                double dx = clamp((px - cx) / radius, -1.0, 1.0);
                double dy = Math.sqrt(Math.max(0.0, 1.0 - dx * dx)) * radius;
                py = top ? cy - dy : cy + dy;
            }
            case DIAMOND -> {
                double a = w / 2.0;
                double b = h / 2.0;
                double dx = clamp(Math.abs(px - cx) / a, 0.0, 1.0);
                double dy = b * (1.0 - dx);
                py = top ? cy - dy : cy + dy;
            }
            default -> py = top ? y : y + h;
        }
        return new Pt(px, py);
    }

    private static Pt verticalPort(Rect r, Shape shape, boolean left, double f) {
        double x = r.x();
        double y = r.y();
        double w = r.width();
        double h = r.height();
        double cx = r.centerX();
        double cy = r.centerY();
        double minY = y;
        double maxY = y + h;
        if (shape == Shape.ROUND) {
            double rr = roundRadius(h);
            minY = y + rr;
            maxY = y + h - rr;
        } else if (shape == Shape.CYLINDER) {
            double cap = cylinderCap(h) / 2.0;
            minY = y + cap;
            maxY = y + h - cap;
        }
        if (maxY < minY) {
            maxY = minY = cy;
        }
        double py = minY + (maxY - minY) * f;
        double dx;
        switch (shape) {
            case STADIUM -> {
                double radius = h / 2.0;
                double dy = clamp(py - cy, -radius, radius);
                double arc = Math.sqrt(Math.max(0.0, radius * radius - dy * dy));
                dx = left ? (x + radius - arc) : (x + w - radius + arc);
            }
            case CIRCLE, DOUBLE_CIRCLE -> {
                double radius = Math.min(w, h) / 2.0;
                double dy = clamp(py - cy, -radius, radius);
                double arc = Math.sqrt(Math.max(0.0, radius * radius - dy * dy));
                dx = left ? cx - arc : cx + arc;
            }
            case DIAMOND -> {
                double a = w / 2.0;
                double b = h / 2.0;
                double dy = clamp(Math.abs(py - cy) / b, 0.0, 1.0);
                double half = a * (1.0 - dy);
                dx = left ? cx - half : cx + half;
            }
            case HEXAGON -> {
                double side = hexSide(h);
                double factor = 1.0 - Math.abs(py - cy) / (h / 2.0);
                double off = side * factor;
                dx = left ? x + off : x + w - off;
            }
            case PARALLELOGRAM_RIGHT -> {
                double s = slant(h);
                double t = (py - y) / h;
                dx = left ? x + s * (1.0 - t) : x + w - s * t;
            }
            case PARALLELOGRAM_LEFT -> {
                double s = slant(h);
                double t = (py - y) / h;
                dx = left ? x + s * t : x + w - s * (1.0 - t);
            }
            case TRAPEZOID -> {
                double inset = trapezoidInset(h);
                double t = (py - y) / h;
                dx = left ? x + inset * (1.0 - t) : x + w - inset * (1.0 - t);
            }
            case TRAPEZOID_ALT -> {
                double inset = trapezoidInset(h);
                double t = (py - y) / h;
                dx = left ? x + inset * t : x + w - inset * t;
            }
            case ASYMMETRIC -> {
                double p = asymPoint(h);
                double t = (py - y) / h;
                double leftX = t < 0.5 ? x + p * (1.0 - 2.0 * t) : x + p * (2.0 * t - 1.0);
                dx = left ? leftX : x + w;
            }
            default -> dx = left ? x : x + w;
        }
        return new Pt(dx, py);
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}
