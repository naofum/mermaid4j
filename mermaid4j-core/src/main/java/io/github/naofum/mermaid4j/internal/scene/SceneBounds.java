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
package io.github.naofum.mermaid4j.internal.scene;

import io.github.naofum.mermaid4j.internal.geom.Path;

import java.util.List;

/**
 * シーンノードの外接矩形（ベジェは制御点を含む安全側の近似）。
 */
public final class SceneBounds {

    /** 外接矩形。 */
    public record Bounds(double minX, double minY, double maxX, double maxY) {
        public double width() {
            return maxX - minX;
        }

        public double height() {
            return maxY - minY;
        }

        public Bounds union(Bounds other) {
            if (other == null) {
                return this;
            }
            return new Bounds(Math.min(minX, other.minX), Math.min(minY, other.minY),
                    Math.max(maxX, other.maxX), Math.max(maxY, other.maxY));
        }
    }

    private SceneBounds() {
    }

    /** ノード 1 つの外接矩形。 */
    public static Bounds of(SceneNode node) {
        if (node instanceof Group g) {
            Bounds b = null;
            for (SceneNode child : g.children()) {
                b = b == null ? of(child) : b.union(of(child));
            }
            return b == null ? new Bounds(0, 0, 0, 0) : b;
        }
        if (node instanceof RectNode r) {
            return new Bounds(r.x(), r.y(), r.x() + r.width(), r.y() + r.height());
        }
        if (node instanceof EllipseNode e) {
            return new Bounds(e.cx() - e.rx(), e.cy() - e.ry(), e.cx() + e.rx(), e.cy() + e.ry());
        }
        if (node instanceof PathNode p) {
            return ofPath(p.path());
        }
        if (node instanceof TextNode t) {
            double left = t.left();
            double right = t.right();
            double top;
            double bottom;
            if (t.lines().isEmpty()) {
                top = 0;
                bottom = 0;
            } else {
                double firstBaseline = t.lines().get(0).baselineY();
                double lastBaseline = t.lines().get(t.lines().size() - 1).baselineY();
                top = firstBaseline - t.fontSize();
                bottom = lastBaseline + t.fontSize() * 0.35;
            }
            return new Bounds(left, top, right, bottom);
        }
        throw new IllegalStateException("Unknown scene node: " + node.getClass());
    }

    /** パスの外接矩形（制御点を含む）。 */
    public static Bounds ofPath(Path path) {
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (Path.Segment s : path.segments()) {
            double[] xs;
            double[] ys;
            if (s instanceof Path.MoveTo m) {
                xs = new double[] {m.x()};
                ys = new double[] {m.y()};
            } else if (s instanceof Path.LineTo l) {
                xs = new double[] {l.x()};
                ys = new double[] {l.y()};
            } else if (s instanceof Path.QuadTo q) {
                xs = new double[] {q.cx(), q.x()};
                ys = new double[] {q.cy(), q.y()};
            } else if (s instanceof Path.CubicTo c) {
                xs = new double[] {c.c1x(), c.c2x(), c.x()};
                ys = new double[] {c.c1y(), c.c2y(), c.y()};
            } else {
                continue;
            }
            for (int i = 0; i < xs.length; i++) {
                minX = Math.min(minX, xs[i]);
                minY = Math.min(minY, ys[i]);
                maxX = Math.max(maxX, xs[i]);
                maxY = Math.max(maxY, ys[i]);
            }
        }
        if (!Double.isFinite(minX)) {
            return new Bounds(0, 0, 0, 0);
        }
        return new Bounds(minX, minY, maxX, maxY);
    }

    /** 複数ノードの和。空なら 0 矩形。 */
    public static Bounds ofAll(List<? extends SceneNode> nodes) {
        Bounds b = null;
        for (SceneNode n : nodes) {
            Bounds nb = of(n);
            b = b == null ? nb : b.union(nb);
        }
        return b == null ? new Bounds(0, 0, 0, 0) : b;
    }
}
