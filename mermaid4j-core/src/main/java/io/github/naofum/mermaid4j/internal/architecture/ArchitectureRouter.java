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

import io.github.naofum.mermaid4j.internal.geom.Pt;
import io.github.naofum.mermaid4j.internal.geom.Rect;

import java.util.ArrayList;
import java.util.List;

/**
 * Architecture 図の辺を直線・直角折れ線で経路付けする。
 */
final class ArchitectureRouter {

    static final double STUB = 24.0;
    private static final double EPS = 1e-7;
    private static final double BEND_PENALTY = 16.0;

    private ArchitectureRouter() {
    }

    private record Candidate(List<Pt> points, double cost) {
    }

    /**
     * 始点・終点のポートと辺の向きから、軸平行な折れ線の頂点列を返す。
     *
     * @param source          始点ポート
     * @param sourceSide      始点の辺
     * @param target          終点ポート
     * @param targetSide      終点の辺
     * @param sourceBounds    始点側の外接矩形（外周チャネルの計算に使う）
     * @param targetBounds    終点側の外接矩形（外周チャネルの計算に使う）
     * @param sourceObstacle  始点側の障害物枠（グループ境界端点では null）
     * @param targetObstacle  終点側の障害物枠（グループ境界端点では null）
     * @return 始点ポートから終点ポートまでの軸平行な頂点列
     */
    static List<Pt> route(Pt source, ArchitectureSide sourceSide, Pt target, ArchitectureSide targetSide,
                          Rect sourceBounds, Rect targetBounds, Rect sourceObstacle, Rect targetObstacle) {
        double[] sourceNormal = normal(sourceSide);
        double[] targetNormal = normal(targetSide);
        Pt sourceStub = source.plus(sourceNormal[0] * STUB, sourceNormal[1] * STUB);
        Pt targetStub = target.plus(targetNormal[0] * STUB, targetNormal[1] * STUB);
        List<List<Pt>> connectors = connectors(sourceStub, targetStub, sourceBounds, targetBounds);

        for (boolean checkObstacles : new boolean[] {true, false}) {
            Candidate best = null;
            for (List<Pt> connector : connectors) {
                List<Pt> raw = new ArrayList<>(connector.size() + 2);
                raw.add(source);
                raw.addAll(connector);
                raw.add(target);
                Candidate candidate = evaluate(raw, sourceNormal, targetNormal, sourceObstacle, targetObstacle,
                        checkObstacles);
                if (candidate != null && (best == null || candidate.cost() < best.cost() - EPS)) {
                    best = candidate;
                }
            }
            if (best != null) {
                return best.points();
            }
        }

        List<Pt> fallback = new ArrayList<>(5);
        fallback.add(source);
        fallback.add(sourceStub);
        fallback.add(new Pt(targetStub.x(), sourceStub.y()));
        fallback.add(targetStub);
        fallback.add(target);
        return simplify(fallback);
    }

    /**
     * 矢印の分だけ先頭・末尾を短縮した頂点列を返す。
     */
    static List<Pt> trim(List<Pt> points, double startTrim, double endTrim) {
        if (points.size() < 2 || (startTrim <= 0.0 && endTrim <= 0.0)) {
            return points;
        }
        double total = length(points);
        if (total <= EPS) {
            return points;
        }
        double maxTrim = total - EPS;
        if (startTrim + endTrim > maxTrim) {
            double scale = maxTrim / (startTrim + endTrim);
            startTrim *= scale;
            endTrim *= scale;
        }
        double start = startTrim;
        double end = total - endTrim;
        List<Pt> result = new ArrayList<>();
        result.add(pointAt(points, start));
        double accumulated = 0.0;
        for (int i = 1; i < points.size() - 1; i++) {
            accumulated += points.get(i).distanceTo(points.get(i - 1));
            if (accumulated > start + EPS && accumulated < end - EPS) {
                result.add(points.get(i));
            }
        }
        result.add(pointAt(points, end));
        return simplify(result);
    }

    private static List<List<Pt>> connectors(Pt sourceStub, Pt targetStub,
                                             Rect sourceBounds, Rect targetBounds) {
        List<List<Pt>> connectors = new ArrayList<>();
        double dx = targetStub.x() - sourceStub.x();
        double dy = targetStub.y() - sourceStub.y();
        if (Math.abs(dx) <= EPS || Math.abs(dy) <= EPS) {
            connectors.add(List.of(sourceStub, targetStub));
        }
        connectors.add(List.of(sourceStub, new Pt(targetStub.x(), sourceStub.y()), targetStub));
        connectors.add(List.of(sourceStub, new Pt(sourceStub.x(), targetStub.y()), targetStub));

        double midX = (sourceStub.x() + targetStub.x()) / 2.0;
        connectors.add(List.of(sourceStub, new Pt(midX, sourceStub.y()),
                new Pt(midX, targetStub.y()), targetStub));
        double midY = (sourceStub.y() + targetStub.y()) / 2.0;
        connectors.add(List.of(sourceStub, new Pt(sourceStub.x(), midY),
                new Pt(targetStub.x(), midY), targetStub));

        double top = Math.min(sourceBounds.y(), targetBounds.y()) - STUB;
        connectors.add(List.of(sourceStub, new Pt(sourceStub.x(), top),
                new Pt(targetStub.x(), top), targetStub));
        double bottom = Math.max(sourceBounds.bottom(), targetBounds.bottom()) + STUB;
        connectors.add(List.of(sourceStub, new Pt(sourceStub.x(), bottom),
                new Pt(targetStub.x(), bottom), targetStub));
        double left = Math.min(sourceBounds.x(), targetBounds.x()) - STUB;
        connectors.add(List.of(sourceStub, new Pt(left, sourceStub.y()),
                new Pt(left, targetStub.y()), targetStub));
        double right = Math.max(sourceBounds.right(), targetBounds.right()) + STUB;
        connectors.add(List.of(sourceStub, new Pt(right, sourceStub.y()),
                new Pt(right, targetStub.y()), targetStub));
        return connectors;
    }

    private static Candidate evaluate(List<Pt> raw, double[] sourceNormal, double[] targetNormal,
                                      Rect sourceObstacle, Rect targetObstacle, boolean checkObstacles) {
        List<Pt> points = simplify(raw);
        if (points.size() < 2 || !isOrthogonal(points)
                || !hasEndpointDirections(points, sourceNormal, targetNormal)
                || hasReversal(points)) {
            return null;
        }
        if (checkObstacles && (crossesBox(points, sourceObstacle) || crossesBox(points, targetObstacle))) {
            return null;
        }
        double cost = length(points) + Math.max(0, points.size() - 2) * BEND_PENALTY;
        return new Candidate(points, cost);
    }

    private static double[] normal(ArchitectureSide side) {
        return switch (side) {
            case TOP -> new double[] {0.0, -1.0};
            case BOTTOM -> new double[] {0.0, 1.0};
            case LEFT -> new double[] {-1.0, 0.0};
            case RIGHT -> new double[] {1.0, 0.0};
        };
    }

    private static List<Pt> simplify(List<Pt> raw) {
        List<Pt> points = new ArrayList<>(raw.size());
        for (Pt point : raw) {
            if (points.isEmpty() || points.get(points.size() - 1).distanceTo(point) > EPS) {
                points.add(point);
            }
        }
        boolean changed = true;
        while (changed && points.size() >= 3) {
            changed = false;
            for (int i = 1; i < points.size() - 1; i++) {
                Pt a = points.get(i - 1);
                Pt b = points.get(i);
                Pt c = points.get(i + 1);
                double cross = (b.x() - a.x()) * (c.y() - b.y()) - (b.y() - a.y()) * (c.x() - b.x());
                double dot = (b.x() - a.x()) * (c.x() - b.x()) + (b.y() - a.y()) * (c.y() - b.y());
                if (Math.abs(cross) <= EPS && dot > 0.0) {
                    points.remove(i);
                    changed = true;
                    break;
                }
            }
        }
        return List.copyOf(points);
    }

    private static boolean isOrthogonal(List<Pt> points) {
        for (int i = 1; i < points.size(); i++) {
            double dx = Math.abs(points.get(i).x() - points.get(i - 1).x());
            double dy = Math.abs(points.get(i).y() - points.get(i - 1).y());
            if (dx > EPS && dy > EPS) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasEndpointDirections(List<Pt> points,
                                                 double[] sourceNormal, double[] targetNormal) {
        int n = points.size();
        Pt source = points.get(0);
        Pt sourceNext = points.get(1);
        Pt target = points.get(n - 1);
        Pt targetPrevious = points.get(n - 2);
        double sx = sourceNext.x() - source.x();
        double sy = sourceNext.y() - source.y();
        boolean sourceOk = (sourceNormal[0] != 0.0 && Math.abs(sy) <= EPS && sx * sourceNormal[0] > EPS)
                || (sourceNormal[1] != 0.0 && Math.abs(sx) <= EPS && sy * sourceNormal[1] > EPS);
        if (!sourceOk) {
            return false;
        }
        double tx = target.x() - targetPrevious.x();
        double ty = target.y() - targetPrevious.y();
        return (targetNormal[0] != 0.0 && Math.abs(ty) <= EPS && tx * targetNormal[0] < -EPS)
                || (targetNormal[1] != 0.0 && Math.abs(tx) <= EPS && ty * targetNormal[1] < -EPS);
    }

    private static boolean hasReversal(List<Pt> points) {
        for (int i = 1; i < points.size() - 1; i++) {
            Pt a = points.get(i - 1);
            Pt b = points.get(i);
            Pt c = points.get(i + 1);
            double dot = (b.x() - a.x()) * (c.x() - b.x()) + (b.y() - a.y()) * (c.y() - b.y());
            if (dot < -EPS) {
                return true;
            }
        }
        return false;
    }

    private static boolean crossesBox(List<Pt> points, Rect box) {
        if (box == null) {
            return false;
        }
        double left = box.x() + EPS;
        double right = box.right() - EPS;
        double top = box.y() + EPS;
        double bottom = box.bottom() - EPS;
        if (left >= right || top >= bottom) {
            return false;
        }
        for (int i = 1; i < points.size(); i++) {
            Pt a = points.get(i - 1);
            Pt b = points.get(i);
            if (Math.abs(a.y() - b.y()) <= EPS) {
                double minX = Math.min(a.x(), b.x());
                double maxX = Math.max(a.x(), b.x());
                if (a.y() > top && a.y() < bottom && maxX > left && minX < right) {
                    return true;
                }
            } else {
                double minY = Math.min(a.y(), b.y());
                double maxY = Math.max(a.y(), b.y());
                if (a.x() > left && a.x() < right && maxY > top && minY < bottom) {
                    return true;
                }
            }
        }
        return false;
    }

    private static double length(List<Pt> points) {
        double total = 0.0;
        for (int i = 1; i < points.size(); i++) {
            total += points.get(i).distanceTo(points.get(i - 1));
        }
        return total;
    }

    private static Pt pointAt(List<Pt> points, double distance) {
        if (distance <= 0.0) {
            return points.get(0);
        }
        double remaining = distance;
        for (int i = 1; i < points.size(); i++) {
            Pt a = points.get(i - 1);
            Pt b = points.get(i);
            double segment = a.distanceTo(b);
            if (segment <= EPS) {
                continue;
            }
            if (remaining <= segment + EPS) {
                double t = Math.max(0.0, Math.min(1.0, remaining / segment));
                return new Pt(a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t);
            }
            remaining -= segment;
        }
        return points.get(points.size() - 1);
    }
}
