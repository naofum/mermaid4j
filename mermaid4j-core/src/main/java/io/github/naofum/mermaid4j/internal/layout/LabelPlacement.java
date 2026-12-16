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
import io.github.naofum.mermaid4j.internal.geom.PathUtils;
import io.github.naofum.mermaid4j.internal.geom.Pt;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.text.TextBlock;

import java.util.List;

/**
 * エッジラベルの位置を候補から選ぶ共通処理（クラス図・状態図・ER 図用）。
 */
public final class LabelPlacement {

    private LabelPlacement() {
    }

    /**
     * 経路に沿った候補と、経路の法線方向へずらした候補から、ノードや既配置ラベルとの重なりが
     * 最小の矩形を選ぶ。同点の場合は候補順を優先する（決定的）。
     *
     * @param rawPath       ラベルを配置する経路
     * @param block         計測済みテキスト
     * @param padX          ラベル背景の左右パディング
     * @param padY          ラベル背景の上下パディング
     * @param fractions     経路長に対する割合の候補（0〜1、順序付き）
     * @param avoidRects    避けたい矩形（ノードの占有矩形など）
     * @param placedLabels  既に配置したラベルの矩形
     * @return 選んだラベル背景の矩形
     */
    public static Rect choose(Path rawPath, TextBlock block, double padX, double padY, double[] fractions,
                              List<Rect> avoidRects, List<Rect> placedLabels) {
        List<Pt> samples = PathUtils.flatten(rawPath, 12);
        double halfWidth = block.width() / 2.0 + padX;
        double halfHeight = block.height() / 2.0 + padY;
        double boxWidth = block.width() + 2 * padX;
        double boxHeight = block.height() + 2 * padY;
        double bestScore = Double.POSITIVE_INFINITY;
        Rect bestBox = null;
        for (double f : fractions) {
            if (f <= 0.0 || f >= 1.0) {
                continue;
            }
            Pt point = PathUtils.pointAtFraction(samples, f);
            Pt before = PathUtils.pointAtFraction(samples, Math.max(0.0, f - 0.01));
            Pt after = PathUtils.pointAtFraction(samples, Math.min(1.0, f + 0.01));
            double tx = after.x() - before.x();
            double ty = after.y() - before.y();
            double len = Math.hypot(tx, ty);
            if (len < 1e-9) {
                tx = 1.0;
                ty = 0.0;
            } else {
                tx /= len;
                ty /= len;
            }
            double nx = -ty;
            double ny = tx;
            double shift = Math.abs(nx) * (halfWidth + 20.0) + Math.abs(ny) * (halfHeight + 12.0);
            for (double offset : new double[] {0.0, shift, -shift}) {
                double cx = point.x() + nx * offset;
                double cy = point.y() + ny * offset;
                Rect box = new Rect(cx - halfWidth, cy - halfHeight, boxWidth, boxHeight);
                double score = score(box, avoidRects, placedLabels);
                if (score < bestScore) {
                    bestScore = score;
                    bestBox = box;
                }
            }
        }
        if (bestBox == null) {
            Pt point = PathUtils.pointAtFraction(samples, 0.5);
            bestBox = new Rect(point.x() - halfWidth, point.y() - halfHeight, boxWidth, boxHeight);
        }
        return bestBox;
    }

    private static double score(Rect box, List<Rect> avoidRects, List<Rect> placedLabels) {
        double score = 0.0;
        for (Rect nr : avoidRects) {
            if (box.intersects(nr.expand(2.0))) {
                score += 10000 + overlapArea(box, nr);
            }
        }
        for (Rect lr : placedLabels) {
            if (box.intersects(lr.expand(1.0))) {
                score += 5000 + overlapArea(box, lr);
            }
        }
        return score;
    }

    private static double overlapArea(Rect a, Rect b) {
        double w = Math.min(a.right(), b.right()) - Math.max(a.x(), b.x());
        double h = Math.min(a.bottom(), b.bottom()) - Math.max(a.y(), b.y());
        return w > 0 && h > 0 ? w * h : 0.0;
    }
}
