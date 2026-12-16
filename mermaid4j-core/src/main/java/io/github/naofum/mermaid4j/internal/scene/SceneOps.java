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

import java.util.ArrayList;
import java.util.List;

/**
 * シーンノードの平行移動ユーティリティ。
 */
public final class SceneOps {

    private SceneOps() {
    }

    /** ノード全体を (dx, dy) だけ平行移動した新しいノードを返す。 */
    public static SceneNode translate(SceneNode node, double dx, double dy) {
        if (dx == 0.0 && dy == 0.0) {
            return node;
        }
        if (node instanceof Group group) {
            List<SceneNode> children = new ArrayList<>(group.children().size());
            for (SceneNode child : group.children()) {
                children.add(translate(child, dx, dy));
            }
            return new Group(children, group.assignId());
        }
        if (node instanceof RectNode r) {
            return new RectNode(r.x() + dx, r.y() + dy, r.width(), r.height(), r.rx(), r.ry(), r.fill(), r.stroke());
        }
        if (node instanceof EllipseNode e) {
            return new EllipseNode(e.cx() + dx, e.cy() + dy, e.rx(), e.ry(), e.fill(), e.stroke());
        }
        if (node instanceof PathNode p) {
            return new PathNode(translate(p.path(), dx, dy), p.fill(), p.stroke());
        }
        if (node instanceof TextNode t) {
            List<TextNode.Line> lines = new ArrayList<>(t.lines().size());
            for (TextNode.Line line : t.lines()) {
                lines.add(new TextNode.Line(line.text(), line.width(), line.baselineY() + dy));
            }
            return new TextNode(t.anchorX() + dx, t.anchor(), lines, t.fontFamily(), t.fontSize(),
                    t.bold(), t.italic(), t.fill());
        }
        throw new IllegalStateException("Unknown scene node: " + node.getClass());
    }

    /**
     * ノード群を外接矩形が原点から始まるように平行移動し、レイアウト結果にまとめる。
     */
    public static DiagramLayout normalize(List<? extends SceneNode> nodes) {
        SceneBounds.Bounds b = SceneBounds.ofAll(nodes);
        double dx = -b.minX();
        double dy = -b.minY();
        List<SceneNode> shifted = new ArrayList<>(nodes.size());
        for (SceneNode n : nodes) {
            shifted.add(translate(n, dx, dy));
        }
        double w = Math.max(1.0, b.width());
        double h = Math.max(1.0, b.height());
        if (w >= 1.0 && h >= 1.0 && !nodes.isEmpty()) {
            // 幅・高さは切り上げて、境界上の描画がキャンバス外に出ないようにする
            w = Math.ceil(w * 100.0) / 100.0;
            h = Math.ceil(h * 100.0) / 100.0;
        }
        return new DiagramLayout(w, h, shifted);
    }

    /** パスを平行移動する。 */
    public static Path translate(Path path, double dx, double dy) {
        Path.Builder b = Path.builder();
        for (Path.Segment segment : path.segments()) {
            if (segment instanceof Path.MoveTo s) {
                b.moveTo(s.x() + dx, s.y() + dy);
            } else if (segment instanceof Path.LineTo s) {
                b.lineTo(s.x() + dx, s.y() + dy);
            } else if (segment instanceof Path.QuadTo s) {
                b.quadTo(s.cx() + dx, s.cy() + dy, s.x() + dx, s.y() + dy);
            } else if (segment instanceof Path.CubicTo s) {
                b.cubicTo(s.c1x() + dx, s.c1y() + dy, s.c2x() + dx, s.c2y() + dy, s.x() + dx, s.y() + dy);
            } else if (segment instanceof Path.Close) {
                b.close();
            }
        }
        return b.build();
    }
}
