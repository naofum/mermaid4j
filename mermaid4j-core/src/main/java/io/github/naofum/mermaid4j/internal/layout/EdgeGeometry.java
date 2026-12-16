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
package io.github.naofum.mermaid4j.internal.layout;

import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Pt;
import io.github.naofum.mermaid4j.internal.geom.Rect;

import java.util.ArrayList;
import java.util.List;

/**
 * 矩形ノード向けのポート計算と滑らかなエッジ経路（クラス図・状態図・ER 図で共用）。
 */
public final class EdgeGeometry {

    private EdgeGeometry() {
    }

    /** 層の進行方向に対して、順方向エッジの始点が接続する辺。 */
    public static PortSide sourceSide(LayoutDirection direction, boolean forward) {
        return switch (direction) {
            case TB -> forward ? PortSide.BOTTOM : PortSide.TOP;
            case BT -> forward ? PortSide.TOP : PortSide.BOTTOM;
            case LR -> forward ? PortSide.RIGHT : PortSide.LEFT;
            case RL -> forward ? PortSide.LEFT : PortSide.RIGHT;
        };
    }

    /** 辺から外向きの法線ベクトルの x 成分。 */
    public static double normalX(PortSide side) {
        return switch (side) {
            case LEFT -> -1.0;
            case RIGHT -> 1.0;
            case TOP, BOTTOM -> 0.0;
        };
    }

    /** 辺から外向きの法線ベクトルの y 成分。 */
    public static double normalY(PortSide side) {
        return switch (side) {
            case TOP -> -1.0;
            case BOTTOM -> 1.0;
            case LEFT, RIGHT -> 0.0;
        };
    }

    /**
     * 端点で辺に垂直に出る短いスタブ付きの経路点列を作る。
     * これにより端点の接線が辺の法線方向に揃う。
     */
    public static List<Pt> stubWaypoints(Pt source, PortSide sourceSide, List<Pt> vias,
                                         PortSide targetSide, Pt target, double stub) {
        List<Pt> pts = new ArrayList<>();
        pts.add(source);
        if (stub > 0) {
            pts.add(new Pt(source.x() + normalX(sourceSide) * stub, source.y() + normalY(sourceSide) * stub));
        }
        if (vias != null) {
            pts.addAll(vias);
        }
        if (stub > 0) {
            pts.add(new Pt(target.x() + normalX(targetSide) * stub, target.y() + normalY(targetSide) * stub));
        }
        pts.add(target);
        return pts;
    }

    /** 矩形の辺上の点。fraction は 0〜1。 */
    public static Pt rectPort(Rect r, PortSide side, double fraction) {
        double f = Math.max(0.0, Math.min(1.0, fraction));
        return switch (side) {
            case TOP -> new Pt(r.x() + r.width() * f, r.y());
            case BOTTOM -> new Pt(r.x() + r.width() * f, r.bottom());
            case LEFT -> new Pt(r.x(), r.y() + r.height() * f);
            case RIGHT -> new Pt(r.right(), r.y() + r.height() * f);
        };
    }

    /** 経路点を通る滑らかな 3 次ベジェ列（Catmull-Rom 風）。 */
    public static Path basisPath(List<Pt> pts) {
        Path.Builder b = Path.builder();
        Pt first = pts.get(0);
        b.moveTo(first.x(), first.y());
        if (pts.size() < 2) {
            return b.build();
        }
        int n = pts.size();
        for (int i = 0; i + 1 < n; i++) {
            Pt p0 = pts.get(i);
            Pt p1 = pts.get(i + 1);
            Pt prev = i == 0 ? p0 : pts.get(i - 1);
            Pt next = i + 2 < n ? pts.get(i + 2) : p1;
            double c1x = p0.x() + (p1.x() - prev.x()) / 6.0;
            double c1y = p0.y() + (p1.y() - prev.y()) / 6.0;
            double c2x = p1.x() - (next.x() - p0.x()) / 6.0;
            double c2y = p1.y() - (next.y() - p0.y()) / 6.0;
            b.cubicTo(c1x, c1y, c2x, c2y, p1.x(), p1.y());
        }
        return b.build();
    }
}
