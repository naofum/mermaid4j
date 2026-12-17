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
package io.github.naofum.mermaid4j.internal.block;

import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.scene.EllipseNode;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.Stroke;
import io.github.naofum.mermaid4j.internal.text.TextBlock;

import java.util.List;

/**
 * Block 図の葉ブロックの自然サイズと形状パス。
 */
final class BlockShapes {

    /** 自然サイズ。 */
    record Size(double width, double height) {
    }

    private static final double MIN_WIDTH = 80.0;
    private static final double MIN_HEIGHT = 44.0;
    private static final double DOUBLE_CIRCLE_GAP = 5.5;

    private BlockShapes() {
    }

    static Size naturalSize(BlockShape shape, TextBlock block) {
        double textW = block.width();
        double textH = block.height();
        Size size = switch (shape) {
            case RECT, ROUND -> new Size(Math.max(MIN_WIDTH, textW + 32), Math.max(MIN_HEIGHT, textH + 20));
            case STADIUM -> {
                double h = Math.max(MIN_HEIGHT, textH + 20);
                double r = h / 2.0;
                yield new Size(Math.max(MIN_WIDTH, textW + 2 * r + 16), h);
            }
            case SUBROUTINE -> new Size(Math.max(MIN_WIDTH, textW + 44), Math.max(MIN_HEIGHT, textH + 20));
            case CYLINDER -> new Size(Math.max(MIN_WIDTH, textW + 32), Math.max(MIN_HEIGHT, textH + 26));
            case CIRCLE -> {
                double r = circleInnerRadius(textW, textH);
                double d = Math.max(MIN_WIDTH, 2 * r);
                yield new Size(d, d);
            }
            case DOUBLE_CIRCLE -> {
                double r = circleInnerRadius(textW, textH) + DOUBLE_CIRCLE_GAP;
                double d = Math.max(MIN_WIDTH, 2 * r);
                yield new Size(d, d);
            }
            case DIAMOND -> {
                double a = textW / 2.0 + 8;
                double b = textH / 2.0 + 6;
                double halfH = Math.max(MIN_HEIGHT / 2.0, 2 * b + 8);
                double halfW = a * halfH / Math.max(1.0, halfH - b);
                yield new Size(Math.max(MIN_WIDTH, 2 * halfW), 2 * halfH);
            }
            case HEXAGON -> {
                double h = Math.max(MIN_HEIGHT, textH + 20);
                double side = Math.min(22, h * 0.36);
                yield new Size(Math.max(MIN_WIDTH, textW + 2 * side + 20), h);
            }
            case PARALLELOGRAM_RIGHT, PARALLELOGRAM_LEFT -> {
                double h = Math.max(MIN_HEIGHT, textH + 20);
                double slant = Math.min(20, h * 0.32);
                yield new Size(Math.max(MIN_WIDTH, textW + 2 * slant + 28), h);
            }
            case ASYMMETRIC -> {
                double h = Math.max(MIN_HEIGHT, textH + 20);
                double p = Math.min(16, h * 0.22);
                yield new Size(Math.max(MIN_WIDTH, textW + 2 * p + 24), h);
            }
        };
        return new Size(Math.max(MIN_WIDTH, size.width()), Math.max(MIN_HEIGHT, size.height()));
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

    private static double asymPoint(double h) {
        return Math.min(16.0, h * 0.22);
    }

    static void appendShape(Rect rect, BlockShape shape, Fill fill, Stroke stroke, List<SceneNode> nodes) {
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
            case ASYMMETRIC -> {
                double p = asymPoint(h);
                nodes.add(polygon(fill, stroke,
                        new double[] {x + p, x + w, x + w, x + p, x},
                        new double[] {y, y, y + h, y + h, cy}));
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
}
