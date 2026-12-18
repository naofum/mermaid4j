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
package io.github.naofum.mermaid4j.internal.handdrawn;

import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Pt;
import io.github.naofum.mermaid4j.internal.scene.EllipseNode;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.LineCap;
import io.github.naofum.mermaid4j.internal.scene.LineJoin;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.Scene;
import io.github.naofum.mermaid4j.internal.scene.SceneBounds;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.Stroke;

import java.util.ArrayList;
import java.util.List;

/**
 * 手書き風ルックのシーン変換。
 *
 * <p>固定シードの決定的な擬似乱数で輪郭だけを揺らし、塗り・テキスト・矢印先端・
 * 小さな端点マーカー・アイコンはそのまま残す。SVG と PNG は同じ変換済みシーンを描く。</p>
 */
public final class HandDrawnScene {

    private static final long SEED = 0x6D346A48414E44L;
    private static final double CLOSED_JITTER = 1.1;
    private static final double OPEN_JITTER = 0.85;
    private static final double MIN_SHAPE_EXTENT = 20.0;
    private static final double MIN_ELLIPSE_RADIUS = 6.0;
    private static final double MAX_OPEN_SEGMENT = 48.0;
    private static final double MAX_CLOSED_SEGMENT = 64.0;
    private static final double SECONDARY_OPACITY_FACTOR = 0.55;
    private static final double SECONDARY_WIDTH_FACTOR = 0.85;
    private static final int CURVE_SAMPLES = 8;

    private HandDrawnScene() {
    }

    /**
     * シーンを手書き風に変換する。
     *
     * @param scene 変換前のシーン
     * @return 輪郭をスケッチしたシーン
     */
    public static Scene apply(Scene scene) {
        if (scene == null) {
            throw new NullPointerException("scene");
        }
        Rng rng = new Rng(SEED);
        return new Scene(scene.width(), scene.height(), transformGroup(scene.root(), rng));
    }

    private static Group transformGroup(Group group, Rng rng) {
        List<SceneNode> children = new ArrayList<>();
        for (SceneNode child : group.children()) {
            transformNode(child, children, rng);
        }
        return new Group(children, group.assignId());
    }

    private static void transformNode(SceneNode node, List<SceneNode> out, Rng rng) {
        if (node instanceof Group g) {
            out.add(transformGroup(g, rng));
        } else if (node instanceof RectNode r) {
            transformRect(r, out, rng);
        } else if (node instanceof EllipseNode e) {
            transformEllipse(e, out, rng);
        } else if (node instanceof PathNode p) {
            transformPath(p, out, rng);
        } else {
            out.add(node);
        }
    }

    private static void transformRect(RectNode r, List<SceneNode> out, Rng rng) {
        if (!visibleStroke(r.stroke()) || r.width() < 2.0 || r.height() < 2.0) {
            out.add(r);
            return;
        }
        if (visibleFill(r.fill())) {
            out.add(new RectNode(r.x(), r.y(), r.width(), r.height(), r.rx(), r.ry(), r.fill(), null));
        }
        double amp = Math.min(CLOSED_JITTER, Math.max(0.35, Math.min(r.width(), r.height()) * 0.04));
        boolean rounded = r.rx() > 0.0 && r.ry() > 0.0;
        List<Pt> base = rectContour(r);
        for (int pass = 0; pass < 2; pass++) {
            List<Pt> contour = jitterCopy(base, pass == 0 ? amp : amp * 0.9, rng, null);
            Path path = rounded ? closedSmooth(contour) : closedPolyline(contour);
            Stroke stroke = pass == 0 ? r.stroke() : secondary(r.stroke());
            out.add(new PathNode(path, null, stroke));
        }
    }

    private static void transformEllipse(EllipseNode e, List<SceneNode> out, Rng rng) {
        if (!visibleStroke(e.stroke()) || e.rx() < MIN_ELLIPSE_RADIUS || e.ry() < MIN_ELLIPSE_RADIUS) {
            out.add(e);
            return;
        }
        if (visibleFill(e.fill())) {
            out.add(new EllipseNode(e.cx(), e.cy(), e.rx(), e.ry(), e.fill(), null));
        }
        double amp = Math.min(CLOSED_JITTER, Math.max(0.35, Math.min(e.rx(), e.ry()) * 0.06));
        int steps = (int) Math.max(10, Math.min(28,
                Math.ceil(2.0 * Math.PI * Math.max(e.rx(), e.ry()) / 42.0)));
        List<Pt> base = ellipseContour(e, steps);
        for (int pass = 0; pass < 2; pass++) {
            List<Pt> contour = jitterCopy(base, pass == 0 ? amp : amp * 0.9, rng, null);
            Stroke stroke = pass == 0 ? e.stroke() : secondary(e.stroke());
            out.add(new PathNode(closedSmooth(contour), null, stroke));
        }
    }

    private static void transformPath(PathNode p, List<SceneNode> out, Rng rng) {
        if (!visibleStroke(p.stroke())) {
            out.add(p);
            return;
        }
        SceneBounds.Bounds bounds = SceneBounds.ofPath(p.path());
        if (Math.max(bounds.width(), bounds.height()) < MIN_SHAPE_EXTENT) {
            out.add(p);
            return;
        }
        if (visibleFill(p.fill())) {
            out.add(new PathNode(p.path(), p.fill(), null));
        }
        if (hasClose(p.path())) {
            List<List<Pt>> subpaths = flattenSubpaths(p.path());
            boolean curved = hasCurve(p.path());
            double amp = Math.min(CLOSED_JITTER,
                    Math.max(0.35, Math.min(bounds.width(), bounds.height()) * 0.04));
            for (int pass = 0; pass < 2; pass++) {
                Path sketch = sketchClosedSubpaths(subpaths, curved, pass == 0 ? amp : amp * 0.9, rng);
                Stroke stroke = pass == 0 ? p.stroke() : secondary(p.stroke());
                out.add(new PathNode(sketch, null, stroke));
            }
        } else {
            out.add(new PathNode(sketchOpenPath(p.path(), OPEN_JITTER, rng), null, p.stroke()));
        }
    }

    private static Path sketchClosedSubpaths(List<List<Pt>> subpaths, boolean curved, double amp, Rng rng) {
        Path.Builder builder = Path.builder();
        for (List<Pt> raw : subpaths) {
            List<Pt> pts = dedupeClosed(raw);
            if (pts.size() < 2) {
                continue;
            }
            List<Pt> resampled = resampleClosed(pts, curved ? MAX_CLOSED_SEGMENT * 0.75 : MAX_CLOSED_SEGMENT);
            List<Pt> jittered = jitterCopy(resampled, amp, rng, null);
            Path piece = curved ? closedSmooth(jittered) : closedPolyline(jittered);
            appendSegments(builder, piece);
        }
        return builder.build();
    }

    private static Path sketchOpenPath(Path original, double amp, Rng rng) {
        Path.Builder builder = Path.builder();
        for (List<Pt> raw : flattenSubpaths(original)) {
            if (raw.isEmpty()) {
                continue;
            }
            List<Pt> pts = resampleOpen(raw, MAX_OPEN_SEGMENT);
            if (pts.size() == 2) {
                Pt a = pts.get(0);
                Pt b = pts.get(1);
                if (distance(a, b) >= 8.0) {
                    pts = List.of(a, new Pt((a.x() + b.x()) / 2.0, (a.y() + b.y()) / 2.0), b);
                }
            }
            double[] factors = openFactors(pts.size());
            List<Pt> jittered = jitterCopy(pts, amp, rng, factors);
            appendOpenPath(builder, jittered);
        }
        return builder.build();
    }

    private static double[] openFactors(int count) {
        double[] factors = new double[count];
        if (count <= 2) {
            return factors;
        }
        for (int i = 1; i < count - 1; i++) {
            factors[i] = Math.min(1.0, Math.min(i, count - 1 - i) * 0.75);
        }
        return factors;
    }

    private static void appendOpenPath(Path.Builder builder, List<Pt> pts) {
        if (pts.isEmpty()) {
            return;
        }
        builder.moveTo(pts.get(0).x(), pts.get(0).y());
        if (pts.size() == 1) {
            return;
        }
        if (pts.size() == 2) {
            builder.lineTo(pts.get(1).x(), pts.get(1).y());
            return;
        }
        for (int i = 1; i < pts.size() - 1; i++) {
            Pt current = pts.get(i);
            Pt next = pts.get(i + 1);
            builder.quadTo(current.x(), current.y(),
                    (current.x() + next.x()) / 2.0, (current.y() + next.y()) / 2.0);
        }
        Pt last = pts.get(pts.size() - 1);
        builder.lineTo(last.x(), last.y());
    }

    private static List<Pt> rectContour(RectNode r) {
        double x = r.x();
        double y = r.y();
        double w = r.width();
        double h = r.height();
        boolean rounded = r.rx() > 0.0 && r.ry() > 0.0;
        double rx = rounded ? Math.min(r.rx(), w / 2.0) : 0.0;
        double ry = rounded ? Math.min(r.ry(), h / 2.0) : 0.0;
        List<Pt> pts = new ArrayList<>();
        if (!rounded || rx <= 0.0 || ry <= 0.0) {
            addLinear(pts, x, y, x + w, y, MAX_CLOSED_SEGMENT);
            addLinear(pts, x + w, y, x + w, y + h, MAX_CLOSED_SEGMENT);
            addLinear(pts, x + w, y + h, x, y + h, MAX_CLOSED_SEGMENT);
            addLinear(pts, x, y + h, x, y, MAX_CLOSED_SEGMENT);
        } else {
            int arcSteps = Math.max(2, Math.min(5, (int) Math.ceil(Math.max(rx, ry) / 18.0) + 1));
            addLinear(pts, x + rx, y, x + w - rx, y, MAX_CLOSED_SEGMENT);
            addArc(pts, x + w - rx, y + ry, rx, ry, -90.0, 90.0, arcSteps);
            addLinear(pts, x + w, y + ry, x + w, y + h - ry, MAX_CLOSED_SEGMENT);
            addArc(pts, x + w - rx, y + h - ry, rx, ry, 0.0, 90.0, arcSteps);
            addLinear(pts, x + w - rx, y + h, x + rx, y + h, MAX_CLOSED_SEGMENT);
            addArc(pts, x + rx, y + h - ry, rx, ry, 90.0, 90.0, arcSteps);
            addLinear(pts, x, y + h - ry, x, y + ry, MAX_CLOSED_SEGMENT);
            addArc(pts, x + rx, y + ry, rx, ry, 180.0, 90.0, arcSteps);
        }
        return dedupeClosed(pts);
    }

    private static List<Pt> ellipseContour(EllipseNode e, int steps) {
        List<Pt> pts = new ArrayList<>(steps);
        for (int k = 0; k < steps; k++) {
            double angle = 2.0 * Math.PI * k / steps;
            pts.add(new Pt(e.cx() + Math.cos(angle) * e.rx(), e.cy() + Math.sin(angle) * e.ry()));
        }
        return pts;
    }

    private static void addLinear(List<Pt> pts, double x1, double y1, double x2, double y2, double maxSeg) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double length = Math.hypot(dx, dy);
        int parts = Math.max(1, (int) Math.ceil(length / maxSeg));
        for (int k = 0; k < parts; k++) {
            double t = (double) k / parts;
            pts.add(new Pt(x1 + dx * t, y1 + dy * t));
        }
    }

    private static void addArc(List<Pt> pts, double cx, double cy, double rx, double ry,
                               double startDeg, double sweepDeg, int steps) {
        for (int k = 0; k < steps; k++) {
            double angle = Math.toRadians(startDeg + sweepDeg * k / (double) steps);
            pts.add(new Pt(cx + Math.cos(angle) * rx, cy + Math.sin(angle) * ry));
        }
    }

    private static List<Pt> dedupeClosed(List<Pt> pts) {
        List<Pt> out = new ArrayList<>();
        for (Pt p : pts) {
            if (out.isEmpty() || distance(out.get(out.size() - 1), p) > 1e-6) {
                out.add(p);
            }
        }
        if (out.size() > 1 && distance(out.get(0), out.get(out.size() - 1)) <= 1e-6) {
            out.remove(out.size() - 1);
        }
        return out;
    }

    private static List<Pt> resampleClosed(List<Pt> pts, double maxSeg) {
        List<Pt> out = new ArrayList<>();
        int n = pts.size();
        for (int i = 0; i < n; i++) {
            Pt a = pts.get(i);
            Pt b = pts.get((i + 1) % n);
            double dx = b.x() - a.x();
            double dy = b.y() - a.y();
            int parts = Math.max(1, (int) Math.ceil(Math.hypot(dx, dy) / maxSeg));
            for (int k = 0; k < parts; k++) {
                double t = (double) k / parts;
                addDistinct(out, new Pt(a.x() + dx * t, a.y() + dy * t));
            }
        }
        return dedupeClosed(out);
    }

    private static List<Pt> resampleOpen(List<Pt> pts, double maxSeg) {
        List<Pt> out = new ArrayList<>();
        for (int i = 0; i + 1 < pts.size(); i++) {
            Pt a = pts.get(i);
            Pt b = pts.get(i + 1);
            double dx = b.x() - a.x();
            double dy = b.y() - a.y();
            int parts = Math.max(1, (int) Math.ceil(Math.hypot(dx, dy) / maxSeg));
            for (int k = 0; k < parts; k++) {
                double t = (double) k / parts;
                addDistinct(out, new Pt(a.x() + dx * t, a.y() + dy * t));
            }
        }
        if (!pts.isEmpty()) {
            addDistinct(out, pts.get(pts.size() - 1));
        }
        return out;
    }

    private static void addDistinct(List<Pt> pts, Pt p) {
        if (pts.isEmpty() || distance(pts.get(pts.size() - 1), p) > 1e-9) {
            pts.add(p);
        }
    }

    private static List<Pt> jitterCopy(List<Pt> pts, double amp, Rng rng, double[] factors) {
        List<Pt> out = new ArrayList<>(pts.size());
        for (int i = 0; i < pts.size(); i++) {
            double factor = factors == null ? 1.0 : factors[i];
            double a = amp * factor;
            Pt p = pts.get(i);
            out.add(new Pt(p.x() + a * rng.nextSigned(), p.y() + a * rng.nextSigned()));
        }
        return out;
    }

    private static Path closedPolyline(List<Pt> pts) {
        Path.Builder builder = Path.builder();
        builder.moveTo(pts.get(0).x(), pts.get(0).y());
        for (int i = 1; i < pts.size(); i++) {
            builder.lineTo(pts.get(i).x(), pts.get(i).y());
        }
        builder.close();
        return builder.build();
    }

    private static Path closedSmooth(List<Pt> pts) {
        int n = pts.size();
        Path.Builder builder = Path.builder();
        builder.moveTo(pts.get(0).x(), pts.get(0).y());
        if (n == 1) {
            builder.close();
            return builder.build();
        }
        if (n == 2) {
            builder.lineTo(pts.get(1).x(), pts.get(1).y());
            builder.close();
            return builder.build();
        }
        for (int i = 0; i < n; i++) {
            Pt prev = pts.get((i - 1 + n) % n);
            Pt current = pts.get(i);
            Pt next = pts.get((i + 1) % n);
            Pt next2 = pts.get((i + 2) % n);
            double c1x = current.x() + (next.x() - prev.x()) / 6.0;
            double c1y = current.y() + (next.y() - prev.y()) / 6.0;
            double c2x = next.x() - (next2.x() - current.x()) / 6.0;
            double c2y = next.y() - (next2.y() - current.y()) / 6.0;
            builder.cubicTo(c1x, c1y, c2x, c2y, next.x(), next.y());
        }
        builder.close();
        return builder.build();
    }

    private static void appendSegments(Path.Builder builder, Path piece) {
        for (Path.Segment segment : piece.segments()) {
            if (segment instanceof Path.MoveTo m) {
                builder.moveTo(m.x(), m.y());
            } else if (segment instanceof Path.LineTo l) {
                builder.lineTo(l.x(), l.y());
            } else if (segment instanceof Path.QuadTo q) {
                builder.quadTo(q.cx(), q.cy(), q.x(), q.y());
            } else if (segment instanceof Path.CubicTo c) {
                builder.cubicTo(c.c1x(), c.c1y(), c.c2x(), c.c2y(), c.x(), c.y());
            } else if (segment instanceof Path.Close) {
                builder.close();
            }
        }
    }

    private static List<List<Pt>> flattenSubpaths(Path path) {
        List<List<Pt>> result = new ArrayList<>();
        List<Pt> current = null;
        double cx = 0.0;
        double cy = 0.0;
        double startX = 0.0;
        double startY = 0.0;
        for (Path.Segment segment : path.segments()) {
            if (segment instanceof Path.MoveTo m) {
                current = new ArrayList<>();
                result.add(current);
                current.add(new Pt(m.x(), m.y()));
                cx = m.x();
                cy = m.y();
                startX = cx;
                startY = cy;
            } else if (segment instanceof Path.LineTo l) {
                if (current == null) {
                    current = new ArrayList<>();
                    result.add(current);
                }
                addDistinct(current, new Pt(l.x(), l.y()));
                cx = l.x();
                cy = l.y();
            } else if (segment instanceof Path.QuadTo q) {
                if (current == null) {
                    current = new ArrayList<>();
                    result.add(current);
                }
                double x0 = cx;
                double y0 = cy;
                for (int i = 1; i <= CURVE_SAMPLES; i++) {
                    double t = (double) i / CURVE_SAMPLES;
                    double mt = 1.0 - t;
                    double x = mt * mt * x0 + 2.0 * mt * t * q.cx() + t * t * q.x();
                    double y = mt * mt * y0 + 2.0 * mt * t * q.cy() + t * t * q.y();
                    addDistinct(current, new Pt(x, y));
                }
                cx = q.x();
                cy = q.y();
            } else if (segment instanceof Path.CubicTo c) {
                if (current == null) {
                    current = new ArrayList<>();
                    result.add(current);
                }
                double x0 = cx;
                double y0 = cy;
                for (int i = 1; i <= CURVE_SAMPLES; i++) {
                    double t = (double) i / CURVE_SAMPLES;
                    double mt = 1.0 - t;
                    double x = mt * mt * mt * x0 + 3.0 * mt * mt * t * c.c1x()
                            + 3.0 * mt * t * t * c.c2x() + t * t * t * c.x();
                    double y = mt * mt * mt * y0 + 3.0 * mt * mt * t * c.c1y()
                            + 3.0 * mt * t * t * c.c2y() + t * t * t * c.y();
                    addDistinct(current, new Pt(x, y));
                }
                cx = c.x();
                cy = c.y();
            } else if (segment instanceof Path.Close) {
                cx = startX;
                cy = startY;
            }
        }
        return result;
    }

    private static boolean hasClose(Path path) {
        for (Path.Segment segment : path.segments()) {
            if (segment instanceof Path.Close) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasCurve(Path path) {
        for (Path.Segment segment : path.segments()) {
            if (segment instanceof Path.QuadTo || segment instanceof Path.CubicTo) {
                return true;
            }
        }
        return false;
    }

    private static boolean visibleStroke(Stroke stroke) {
        return stroke != null && stroke.width() > 0.0 && stroke.effectiveAlpha() > 0.0;
    }

    private static boolean visibleFill(Fill fill) {
        return fill != null && fill.effectiveAlpha() > 0.0;
    }

    private static Stroke secondary(Stroke stroke) {
        double opacity = stroke.opacity() * SECONDARY_OPACITY_FACTOR;
        double width = Math.max(0.8, stroke.width() * SECONDARY_WIDTH_FACTOR);
        return new Stroke(stroke.color(), opacity, width, stroke.dash(), LineCap.ROUND, LineJoin.ROUND);
    }

    private static double distance(Pt a, Pt b) {
        return Math.hypot(a.x() - b.x(), a.y() - b.y());
    }

    /** SplitMix64 ベースの固定シード擬似乱数（実装非依存の決定的な数列）。 */
    private static final class Rng {
        private long state;

        private Rng(long seed) {
            state = seed;
        }

        private long nextLong() {
            state += 0x9E3779B97F4A7C15L;
            long z = state;
            z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
            z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
            return z ^ (z >>> 31);
        }

        private double nextSigned() {
            return ((nextLong() >>> 11) * 0x1.0p-53) * 2.0 - 1.0;
        }
    }
}
