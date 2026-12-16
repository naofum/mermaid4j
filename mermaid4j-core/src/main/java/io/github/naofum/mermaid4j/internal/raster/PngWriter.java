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
package io.github.naofum.mermaid4j.internal.raster;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.scene.EllipseNode;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.Scene;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.Stroke;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import io.github.naofum.mermaid4j.internal.text.TextMeasurer;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * シーンを Java2D で直接ラスタライズして PNG を生成する。
 */
public final class PngWriter {

    private PngWriter() {
    }

    /**
     * PNG を生成する。
     *
     * @param scene    シーン
     * @param scale    倍率（論理 px に対するピクセル比）
     * @param measurer フォント解決に使うテキスト計測器
     * @return PNG バイト列
     */
    public static byte[] write(Scene scene, double scale, TextMeasurer measurer) {
        if (!Double.isFinite(scale) || scale < Limits.MIN_PNG_SCALE || scale > Limits.MAX_PNG_SCALE) {
            throw new IllegalArgumentException("scale must be between " + Limits.MIN_PNG_SCALE + " and " + Limits.MAX_PNG_SCALE);
        }
        int pixelWidth = (int) Math.ceil(scene.width() * scale);
        int pixelHeight = (int) Math.ceil(scene.height() * scale);
        if (pixelWidth < 1 || pixelHeight < 1) {
            pixelWidth = Math.max(1, pixelWidth);
            pixelHeight = Math.max(1, pixelHeight);
        }
        if (pixelWidth > Limits.MAX_PNG_DIMENSION || pixelHeight > Limits.MAX_PNG_DIMENSION
                || (long) pixelWidth * pixelHeight > Limits.MAX_PNG_PIXELS) {
            throw new MermaidRenderException("PNG dimensions exceed limits: " + pixelWidth + "x" + pixelHeight);
        }
        int imageType = hasOpaqueFullBackground(scene) ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB;
        BufferedImage image = new BufferedImage(pixelWidth, pixelHeight, imageType);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.scale(scale, scale);
            drawNode(g, scene.root(), measurer);
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            boolean ok = ImageIO.write(image, "png", out);
            if (!ok) {
                throw new MermaidRenderException("No PNG writer available");
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new MermaidRenderException("Failed to write PNG: " + e.getMessage(), e);
        }
    }

    /** ルート先頭に不透明なキャンバス全体の背景矩形があれば RGB で書き出せる。 */
    private static boolean hasOpaqueFullBackground(Scene scene) {
        if (!(scene.root().children().isEmpty())) {
            SceneNode first = scene.root().children().get(0);
            if (first instanceof RectNode r && r.fill() != null && r.fill().effectiveAlpha() >= 0.999
                    && r.x() <= 0.0 && r.y() <= 0.0
                    && r.x() + r.width() >= scene.width() && r.y() + r.height() >= scene.height()) {
                return true;
            }
        }
        return false;
    }

    private static void drawNode(Graphics2D g, SceneNode node, TextMeasurer measurer) {
        if (node instanceof Group group) {
            for (SceneNode child : group.children()) {
                drawNode(g, child, measurer);
            }
        } else if (node instanceof RectNode r) {
            Shape shape = (r.rx() > 0 || r.ry() > 0)
                    ? new RoundRectangle2D.Double(r.x(), r.y(), r.width(), r.height(), r.rx() * 2.0, r.ry() * 2.0)
                    : new java.awt.geom.Rectangle2D.Double(r.x(), r.y(), r.width(), r.height());
            drawShape(g, shape, r.fill(), r.stroke());
        } else if (node instanceof EllipseNode e) {
            drawShape(g, new Ellipse2D.Double(e.cx() - e.rx(), e.cy() - e.ry(), 2.0 * e.rx(), 2.0 * e.ry()),
                    e.fill(), e.stroke());
        } else if (node instanceof PathNode p) {
            Path2D.Double path2d = new Path2D.Double(Path2D.WIND_NON_ZERO);
            for (Path.Segment segment : p.path().segments()) {
                if (segment instanceof Path.MoveTo s) {
                    path2d.moveTo(s.x(), s.y());
                } else if (segment instanceof Path.LineTo s) {
                    path2d.lineTo(s.x(), s.y());
                } else if (segment instanceof Path.QuadTo s) {
                    path2d.quadTo(s.cx(), s.cy(), s.x(), s.y());
                } else if (segment instanceof Path.CubicTo s) {
                    path2d.curveTo(s.c1x(), s.c1y(), s.c2x(), s.c2y(), s.x(), s.y());
                } else if (segment instanceof Path.Close) {
                    path2d.closePath();
                }
            }
            drawShape(g, path2d, p.fill(), p.stroke());
        } else if (node instanceof TextNode t) {
            if (t.fill() == null || t.fill().effectiveAlpha() <= 0) {
                return;
            }
            Font font = measurer.resolve(t.fontSpec()).font();
            g.setFont(font);
            g.setPaint(awtColor(t.fill().color(), t.fill().effectiveAlpha()));
            for (TextNode.Line line : t.lines()) {
                if (!line.text().isEmpty()) {
                    g.drawString(line.text(), (float) t.leftX(line), (float) line.baselineY());
                }
            }
        }
    }

    private static void drawShape(Graphics2D g, Shape shape, Fill fill, Stroke stroke) {
        if (fill != null && fill.effectiveAlpha() > 0) {
            g.setPaint(awtColor(fill.color(), fill.effectiveAlpha()));
            g.fill(shape);
        }
        if (stroke != null && stroke.width() > 0 && stroke.effectiveAlpha() > 0) {
            g.setPaint(awtColor(stroke.color(), stroke.effectiveAlpha()));
            g.setStroke(awtStroke(stroke));
            g.draw(shape);
        }
    }

    private static Color awtColor(Rgba c, double alpha) {
        int a = (int) Math.round(Math.max(0.0, Math.min(1.0, alpha)) * 255.0);
        return new Color(c.r(), c.g(), c.b(), a);
    }

    private static BasicStroke awtStroke(Stroke s) {
        int cap = switch (s.cap()) {
            case BUTT -> BasicStroke.CAP_BUTT;
            case ROUND -> BasicStroke.CAP_ROUND;
            case SQUARE -> BasicStroke.CAP_SQUARE;
        };
        int join = switch (s.join()) {
            case MITER -> BasicStroke.JOIN_MITER;
            case ROUND -> BasicStroke.JOIN_ROUND;
            case BEVEL -> BasicStroke.JOIN_BEVEL;
        };
        List<Double> dash = s.dash();
        if (dash == null || dash.isEmpty()) {
            return new BasicStroke((float) s.width(), cap, join);
        }
        boolean anyPositive = false;
        for (double d : dash) {
            if (d > 0) {
                anyPositive = true;
                break;
            }
        }
        if (!anyPositive) {
            return new BasicStroke((float) s.width(), cap, join);
        }
        int n = dash.size();
        int len = n % 2 == 0 ? n : n * 2;
        float[] arr = new float[len];
        for (int i = 0; i < len; i++) {
            double d = dash.get(i % n);
            arr[i] = (float) Math.max(0.01, d);
        }
        return new BasicStroke((float) s.width(), cap, join, 10.0f, arr, 0.0f);
    }
}
