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
package io.github.naofum.mermaid4j.internal.icon;

import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.Stroke;

import java.util.ArrayList;
import java.util.List;

/**
 * 変換・正規化済みのアイコン。ビューボックス情報と図形列を保持する。
 */
public final class IconGraphic {

    private final double left;
    private final double top;
    private final double width;
    private final double height;
    private final List<IconShape> shapes;
    private final List<String> warnings;

    IconGraphic(double left, double top, double width, double height,
                List<IconShape> shapes, List<String> warnings) {
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
        this.shapes = List.copyOf(shapes);
        this.warnings = List.copyOf(warnings);
    }

    public double left() {
        return left;
    }

    public double top() {
        return top;
    }

    public double width() {
        return width;
    }

    public double height() {
        return height;
    }

    /**
     * 変換時に無視・近似した機能の警告メッセージを返す。
     */
    public List<String> warnings() {
        return warnings;
    }

    List<IconShape> shapes() {
        return shapes;
    }

    /**
     * アイコンを指定矩形にアスペクト比を保って中央揃えで描画するシーンノード列を返す。
     */
    public List<SceneNode> render(Rect box, Rgba currentColor) {
        if (width <= 0.0 || height <= 0.0 || !Double.isFinite(width) || !Double.isFinite(height)) {
            return List.of();
        }
        double scale = Math.min(box.width() / width, box.height() / height);
        if (!Double.isFinite(scale) || scale <= 0.0) {
            return List.of();
        }
        double offsetX = box.x() + (box.width() - width * scale) / 2.0 - left * scale;
        double offsetY = box.y() + (box.height() - height * scale) / 2.0 - top * scale;
        if (!Double.isFinite(offsetX) || !Double.isFinite(offsetY)) {
            return List.of();
        }
        List<SceneNode> nodes = new ArrayList<>(shapes.size());
        for (IconShape shape : shapes) {
            Fill fill = null;
            Rgba fillColor = shape.fill().resolve(currentColor);
            if (fillColor != null && shape.fillOpacity() > 0.0) {
                fill = Fill.of(fillColor, shape.fillOpacity());
            }
            Stroke stroke = null;
            Rgba strokeColor = shape.stroke().resolve(currentColor);
            if (strokeColor != null && shape.strokeWidth() > 0.0 && shape.strokeOpacity() > 0.0) {
                List<Double> dash = new ArrayList<>(shape.dash().size());
                for (double value : shape.dash()) {
                    dash.add(value * scale);
                }
                stroke = new Stroke(strokeColor, shape.strokeOpacity(), shape.strokeWidth() * scale,
                        dash, shape.lineCap(), shape.lineJoin());
            }
            if (fill == null && stroke == null) {
                continue;
            }
            Path path = transformPath(shape.path(), scale, offsetX, offsetY);
            nodes.add(new PathNode(path, fill, stroke));
        }
        return nodes;
    }

    private static Path transformPath(Path path, double scale, double offsetX, double offsetY) {
        Path.Builder builder = Path.builder();
        for (Path.Segment segment : path.segments()) {
            if (segment instanceof Path.MoveTo move) {
                builder.moveTo(finite(move.x() * scale + offsetX), finite(move.y() * scale + offsetY));
            } else if (segment instanceof Path.LineTo line) {
                builder.lineTo(finite(line.x() * scale + offsetX), finite(line.y() * scale + offsetY));
            } else if (segment instanceof Path.QuadTo quad) {
                builder.quadTo(finite(quad.cx() * scale + offsetX), finite(quad.cy() * scale + offsetY),
                        finite(quad.x() * scale + offsetX), finite(quad.y() * scale + offsetY));
            } else if (segment instanceof Path.CubicTo cubic) {
                builder.cubicTo(finite(cubic.c1x() * scale + offsetX), finite(cubic.c1y() * scale + offsetY),
                        finite(cubic.c2x() * scale + offsetX), finite(cubic.c2y() * scale + offsetY),
                        finite(cubic.x() * scale + offsetX), finite(cubic.y() * scale + offsetY));
            } else if (segment instanceof Path.Close) {
                builder.close();
            }
        }
        return builder.build();
    }

    private static double finite(double value) {
        if (!Double.isFinite(value)) {
            throw new IconParseException("Icon geometry is out of range");
        }
        return value;
    }
}
