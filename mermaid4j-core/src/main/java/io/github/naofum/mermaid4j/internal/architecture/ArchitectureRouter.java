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
import java.util.Collections;
import java.util.List;

/**
 * Architecture 図の辺を直線・直角折れ線で経路付けする。
 */
final class ArchitectureRouter {

    private static final double STUB = 24.0;
    private static final double CLEARANCE = 4.0;
    private static final double EPS = 1e-7;
    private static final double BEND_PENALTY = 16.0;
    private static final int MAX_DETOUR_DEPTH = 6;
    private static final int MAX_RESULTS = 64;
    private static final int MAX_RESOLVE_CALLS = 512;

    private ArchitectureRouter() {
    }

    /**
     * ルーティング対象の端点情報。
     *
     * @param port   枠またはグループ境界上のポート
     * @param side   辺の向き
     * @param bounds 外周チャネル計算に使う外接矩形（サービスの名称を含む）
     * @param frame  端点自身の枠（グループ境界端点では null）
     */
    record Endpoint(Pt port, ArchitectureSide side, Rect bounds, Rect frame) {
    }

    private record Candidate(List<Pt> points, double cost) {
    }

    private record Hit(int segmentIndex, Rect rect) {
    }

    /**
     * 始点・終点のポートと辺の向きから、軸平行な折れ線の頂点列を返す。
     */
    static List<Pt> route(Endpoint source, Endpoint target, List<Rect> obstacleRects) {
        List<Rect> obstacles = new ArrayList<>(obstacleRects.size());
        for (Rect rect : obstacleRects) {
            boolean ownFrame = (source.frame() != null && rect.equals(source.frame()))
                    || (target.frame() != null && rect.equals(target.frame()));
            obstacles.add(ownFrame ? rect : rect.expand(CLEARANCE));
        }
        List<Pt> sourceEscape = escape(source, obstacles);
        List<Pt> targetEscape = escape(target, obstacles);
        Pt sourceAnchor = sourceEscape.get(sourceEscape.size() - 1);
        Pt targetAnchor = targetEscape.get(targetEscape.size() - 1);
        Rect globalBounds = globalBounds(obstacles, source.bounds(), target.bounds(), sourceAnchor, targetAnchor);
        List<List<Pt>> connectors = connectors(sourceAnchor, targetAnchor,
                source.bounds(), target.bounds(), globalBounds);

        List<List<Pt>> resolved = new ArrayList<>();
        int[] budget = {MAX_RESOLVE_CALLS};
        for (List<Pt> connector : connectors) {
            resolve(connector, obstacles, 0, resolved, budget);
            if (resolved.size() >= MAX_RESULTS) {
                break;
            }
        }
        List<Pt> targetPrefix = new ArrayList<>(targetEscape);
        Collections.reverse(targetPrefix);
        double[] sourceNormal = normal(source.side());
        double[] targetNormal = normal(target.side());
        List<Pt> best = null;
        double bestCost = Double.POSITIVE_INFINITY;
        for (List<Pt> connector : resolved) {
            List<Pt> full = combine(sourceEscape, connector, targetPrefix);
            if (full.size() < 2 || !isOrthogonal(full)
                    || !hasEndpointDirections(full, sourceNormal, targetNormal)
                    || hasReversal(full)
                    || crossesAny(full, obstacles)) {
                continue;
            }
            double cost = length(full) + Math.max(0, full.size() - 2) * BEND_PENALTY;
            if (best == null || cost < bestCost - EPS) {
                best = full;
                bestCost = cost;
            }
        }
        if (best != null) {
            return best;
        }

        List<Pt> fallbackConnector = List.of(sourceAnchor,
                new Pt(targetAnchor.x(), sourceAnchor.y()), targetAnchor);
        List<Pt> fallback = combine(sourceEscape, fallbackConnector, targetPrefix);
        return fallback.size() >= 2 ? fallback : List.of(source.port(), target.port());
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

    private static List<Pt> escape(Endpoint endpoint, List<Rect> obstacles) {
        double[] normal = normal(endpoint.side());
        Pt port = endpoint.port();
        Pt stub = port.plus(normal[0] * STUB, normal[1] * STUB);
        Rect blocker = nearestBlocker(port, normal, obstacles);
        if (blocker == null) {
            return List.of(port, stub);
        }
        return switch (endpoint.side()) {
            case TOP -> {
                double turnY = blocker.bottom();
                double sideX = port.x() - blocker.x() <= blocker.right() - port.x()
                        ? blocker.x() : blocker.right();
                yield List.of(port, new Pt(port.x(), turnY), new Pt(sideX, turnY),
                        new Pt(sideX, blocker.y() - STUB));
            }
            case BOTTOM -> {
                double turnY = blocker.y();
                double sideX = port.x() - blocker.x() <= blocker.right() - port.x()
                        ? blocker.x() : blocker.right();
                yield List.of(port, new Pt(port.x(), turnY), new Pt(sideX, turnY),
                        new Pt(sideX, blocker.bottom() + STUB));
            }
            case LEFT -> {
                double turnX = blocker.right();
                double sideY = port.y() - blocker.y() <= blocker.bottom() - port.y()
                        ? blocker.y() : blocker.bottom();
                yield List.of(port, new Pt(turnX, port.y()), new Pt(turnX, sideY),
                        new Pt(blocker.x() - STUB, sideY));
            }
            case RIGHT -> {
                double turnX = blocker.x();
                double sideY = port.y() - blocker.y() <= blocker.bottom() - port.y()
                        ? blocker.y() : blocker.bottom();
                yield List.of(port, new Pt(turnX, port.y()), new Pt(turnX, sideY),
                        new Pt(blocker.right() + STUB, sideY));
            }
        };
    }

    private static Rect nearestBlocker(Pt port, double[] normal, List<Rect> obstacles) {
        Rect best = null;
        double bestDistance = STUB;
        for (Rect rect : obstacles) {
            double distance;
            if (normal[1] < 0.0) {
                if (!between(port.x(), rect.x(), rect.right())
                        || rect.bottom() > port.y() + EPS || rect.y() >= port.y() - EPS) {
                    continue;
                }
                distance = port.y() - rect.bottom();
            } else if (normal[1] > 0.0) {
                if (!between(port.x(), rect.x(), rect.right())
                        || rect.y() < port.y() - EPS || rect.bottom() <= port.y() + EPS) {
                    continue;
                }
                distance = rect.y() - port.y();
            } else if (normal[0] < 0.0) {
                if (!between(port.y(), rect.y(), rect.bottom())
                        || rect.right() > port.x() + EPS || rect.x() >= port.x() - EPS) {
                    continue;
                }
                distance = port.x() - rect.right();
            } else {
                if (!between(port.y(), rect.y(), rect.bottom())
                        || rect.x() < port.x() - EPS || rect.right() <= port.x() + EPS) {
                    continue;
                }
                distance = rect.x() - port.x();
            }
            if (distance >= 0.0 && distance < bestDistance - EPS) {
                bestDistance = distance;
                best = rect;
            }
        }
        return best;
    }

    private static boolean between(double value, double min, double max) {
        return value > min + EPS && value < max - EPS;
    }

    private static List<List<Pt>> connectors(Pt source, Pt target,
                                             Rect sourceBounds, Rect targetBounds, Rect globalBounds) {
        List<List<Pt>> connectors = new ArrayList<>();
        if (Math.abs(source.x() - target.x()) <= EPS || Math.abs(source.y() - target.y()) <= EPS) {
            connectors.add(List.of(source, target));
        }
        connectors.add(List.of(source, new Pt(target.x(), source.y()), target));
        connectors.add(List.of(source, new Pt(source.x(), target.y()), target));

        double midX = (source.x() + target.x()) / 2.0;
        connectors.add(List.of(source, new Pt(midX, source.y()), new Pt(midX, target.y()), target));
        double midY = (source.y() + target.y()) / 2.0;
        connectors.add(List.of(source, new Pt(source.x(), midY), new Pt(target.x(), midY), target));

        double minX = Math.min(Math.min(sourceBounds.x(), targetBounds.x()), Math.min(source.x(), target.x()));
        double maxX = Math.max(Math.max(sourceBounds.right(), targetBounds.right()), Math.max(source.x(), target.x()));
        double minY = Math.min(Math.min(sourceBounds.y(), targetBounds.y()), Math.min(source.y(), target.y()));
        double maxY = Math.max(Math.max(sourceBounds.bottom(), targetBounds.bottom()), Math.max(source.y(), target.y()));
        addOuter(connectors, source, target, minX - STUB, maxX + STUB, minY - STUB, maxY + STUB);
        addOuter(connectors, source, target,
                globalBounds.x() - STUB, globalBounds.right() + STUB,
                globalBounds.y() - STUB, globalBounds.bottom() + STUB);
        return connectors;
    }

    private static void addOuter(List<List<Pt>> connectors, Pt source, Pt target,
                                 double left, double right, double top, double bottom) {
        connectors.add(List.of(source, new Pt(source.x(), top), new Pt(target.x(), top), target));
        connectors.add(List.of(source, new Pt(source.x(), bottom), new Pt(target.x(), bottom), target));
        connectors.add(List.of(source, new Pt(left, source.y()), new Pt(left, target.y()), target));
        connectors.add(List.of(source, new Pt(right, source.y()), new Pt(right, target.y()), target));
    }

    private static Rect globalBounds(List<Rect> obstacles, Rect sourceBounds, Rect targetBounds,
                                     Pt sourceAnchor, Pt targetAnchor) {
        double minX = Math.min(Math.min(sourceBounds.x(), targetBounds.x()),
                Math.min(sourceAnchor.x(), targetAnchor.x()));
        double minY = Math.min(Math.min(sourceBounds.y(), targetBounds.y()),
                Math.min(sourceAnchor.y(), targetAnchor.y()));
        double maxX = Math.max(Math.max(sourceBounds.right(), targetBounds.right()),
                Math.max(sourceAnchor.x(), targetAnchor.x()));
        double maxY = Math.max(Math.max(sourceBounds.bottom(), targetBounds.bottom()),
                Math.max(sourceAnchor.y(), targetAnchor.y()));
        for (Rect rect : obstacles) {
            minX = Math.min(minX, rect.x());
            minY = Math.min(minY, rect.y());
            maxX = Math.max(maxX, rect.right());
            maxY = Math.max(maxY, rect.bottom());
        }
        return new Rect(minX, minY, maxX - minX, maxY - minY);
    }

    private static void resolve(List<Pt> path, List<Rect> obstacles, int depth,
                                List<List<Pt>> results, int[] budget) {
        if (budget[0] <= 0 || results.size() >= MAX_RESULTS) {
            return;
        }
        budget[0]--;
        List<Pt> simplified = simplify(path);
        if (simplified.size() < 2) {
            return;
        }
        Hit hit = firstHit(simplified, obstacles);
        if (hit == null) {
            results.add(simplified);
            return;
        }
        if (depth >= MAX_DETOUR_DEPTH) {
            return;
        }
        Pt a = simplified.get(hit.segmentIndex());
        Pt b = simplified.get(hit.segmentIndex() + 1);
        Rect rect = hit.rect();
        if (insideOpen(a, rect) || insideOpen(b, rect)) {
            return;
        }
        if (Math.abs(a.y() - b.y()) <= EPS) {
            for (double y : new double[] {rect.y(), rect.bottom()}) {
                List<Pt> detour = replaceSegment(simplified, hit.segmentIndex(),
                        new Pt(a.x(), y), new Pt(b.x(), y));
                resolve(detour, obstacles, depth + 1, results, budget);
            }
        } else {
            for (double x : new double[] {rect.x(), rect.right()}) {
                List<Pt> detour = replaceSegment(simplified, hit.segmentIndex(),
                        new Pt(x, a.y()), new Pt(x, b.y()));
                resolve(detour, obstacles, depth + 1, results, budget);
            }
        }
    }

    private static List<Pt> replaceSegment(List<Pt> points, int segmentIndex, Pt first, Pt second) {
        List<Pt> result = new ArrayList<>(points.size() + 2);
        for (int i = 0; i <= segmentIndex; i++) {
            result.add(points.get(i));
        }
        result.add(first);
        result.add(second);
        for (int i = segmentIndex + 1; i < points.size(); i++) {
            result.add(points.get(i));
        }
        return result;
    }

    private static List<Pt> combine(List<Pt> sourceEscape, List<Pt> connector, List<Pt> targetPrefix) {
        List<Pt> points = new ArrayList<>(sourceEscape.size() + connector.size() + targetPrefix.size());
        points.addAll(sourceEscape);
        for (int i = 1; i < connector.size(); i++) {
            points.add(connector.get(i));
        }
        for (int i = 1; i < targetPrefix.size(); i++) {
            points.add(targetPrefix.get(i));
        }
        return simplify(points);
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

    private static Hit firstHit(List<Pt> points, List<Rect> obstacles) {
        Rect bounds = bounds(points);
        for (int segment = 1; segment < points.size(); segment++) {
            Pt a = points.get(segment - 1);
            Pt b = points.get(segment);
            for (Rect rect : obstacles) {
                if (!bounds.intersects(rect)) {
                    continue;
                }
                if (segmentCrossesBox(a, b, rect)) {
                    return new Hit(segment - 1, rect);
                }
            }
        }
        return null;
    }

    private static boolean crossesAny(List<Pt> points, List<Rect> obstacles) {
        Rect bounds = bounds(points);
        for (int segment = 1; segment < points.size(); segment++) {
            Pt a = points.get(segment - 1);
            Pt b = points.get(segment);
            for (Rect rect : obstacles) {
                if (!bounds.intersects(rect)) {
                    continue;
                }
                if (segmentCrossesBox(a, b, rect)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Rect bounds(List<Pt> points) {
        double minX = points.get(0).x();
        double minY = points.get(0).y();
        double maxX = minX;
        double maxY = minY;
        for (Pt point : points) {
            minX = Math.min(minX, point.x());
            minY = Math.min(minY, point.y());
            maxX = Math.max(maxX, point.x());
            maxY = Math.max(maxY, point.y());
        }
        return new Rect(minX, minY, maxX - minX, maxY - minY);
    }

    private static boolean segmentCrossesBox(Pt a, Pt b, Rect box) {
        double left = box.x() + EPS;
        double right = box.right() - EPS;
        double top = box.y() + EPS;
        double bottom = box.bottom() - EPS;
        if (left >= right || top >= bottom) {
            return false;
        }
        if (Math.abs(a.y() - b.y()) <= EPS) {
            double minX = Math.min(a.x(), b.x());
            double maxX = Math.max(a.x(), b.x());
            return a.y() > top && a.y() < bottom && maxX > left && minX < right;
        }
        double minY = Math.min(a.y(), b.y());
        double maxY = Math.max(a.y(), b.y());
        return a.x() > left && a.x() < right && maxY > top && minY < bottom;
    }

    private static boolean insideOpen(Pt point, Rect rect) {
        return point.x() > rect.x() + EPS && point.x() < rect.right() - EPS
                && point.y() > rect.y() + EPS && point.y() < rect.bottom() - EPS;
    }

    private static double[] normal(ArchitectureSide side) {
        return switch (side) {
            case TOP -> new double[] {0.0, -1.0};
            case BOTTOM -> new double[] {0.0, 1.0};
            case LEFT -> new double[] {-1.0, 0.0};
            case RIGHT -> new double[] {1.0, 0.0};
        };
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
