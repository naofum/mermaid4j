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
package io.github.naofum.mermaid4j.internal.svg;

import io.github.naofum.mermaid4j.internal.common.NumFmt;
import io.github.naofum.mermaid4j.internal.common.XmlUtil;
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

/**
 * シーンを Word / Batik 互換の SVG 1.1 文字列に書き出す。
 *
 * <p>プレゼンテーション属性だけを使い、{@code <style>}、{@code style} 属性、SVG マーカー、
 * スクリプト、リンク、外部参照は出力しない。</p>
 */
public final class SvgWriter {

    private SvgWriter() {
    }

    /**
     * SVG 文書を生成する。
     *
     * @param scene    シーン
     * @param title    アクセシブルタイトル（null 可）
     * @param idPrefix SVG ID の接頭辞
     * @return 完全な SVG 文書
     */
    public static String write(Scene scene, String title, String idPrefix) {
        return write(scene, title, null, idPrefix);
    }

    /**
     * SVG 文書を生成する。
     *
     * @param scene       シーン
     * @param title       アクセシブルタイトル（null 可）
     * @param description アクセシブル説明（null 可）
     * @param idPrefix    SVG ID の接頭辞
     * @return 完全な SVG 文書
     */
    public static String write(Scene scene, String title, String description, String idPrefix) {
        StringBuilder sb = new StringBuilder(4096);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(scene.width())
                .append("\" height=\"").append(scene.height())
                .append("\" viewBox=\"0 0 ").append(scene.width()).append(' ').append(scene.height()).append("\">\n");
        if (title != null && !title.isBlank()) {
            sb.append("  <title>").append(XmlUtil.escape(title)).append("</title>\n");
        }
        if (description != null && !description.isBlank()) {
            sb.append("  <desc>").append(XmlUtil.escape(description)).append("</desc>\n");
        }
        Writer w = new Writer(sb, idPrefix == null ? "m4j" : idPrefix);
        w.writeNode(scene.root(), 1);
        sb.append("</svg>\n");
        return sb.toString();
    }

    private static final class Writer {
        private final StringBuilder sb;
        private final String idPrefix;
        private int nextId = 1;

        private Writer(StringBuilder sb, String idPrefix) {
            this.sb = sb;
            this.idPrefix = idPrefix;
        }

        private void indent(int depth) {
            sb.append("  ".repeat(depth));
        }

        private void writeNode(SceneNode node, int depth) {
            if (node instanceof Group g) {
                writeGroup(g, depth);
            } else if (node instanceof RectNode r) {
                writeRect(r, depth);
            } else if (node instanceof EllipseNode e) {
                writeEllipse(e, depth);
            } else if (node instanceof PathNode p) {
                writePath(p, depth);
            } else if (node instanceof TextNode t) {
                writeText(t, depth);
            } else {
                throw new IllegalStateException("Unknown scene node: " + node.getClass());
            }
        }

        private void writeGroup(Group group, int depth) {
            indent(depth);
            sb.append("<g");
            if (group.assignId()) {
                sb.append(" id=\"").append(idPrefix).append('-').append(nextId++).append('"');
            }
            sb.append(">\n");
            for (SceneNode child : group.children()) {
                writeNode(child, depth + 1);
            }
            indent(depth);
            sb.append("</g>\n");
        }

        private void writeRect(RectNode r, int depth) {
            indent(depth);
            sb.append("<rect x=\"").append(NumFmt.coord(r.x())).append("\" y=\"").append(NumFmt.coord(r.y()))
                    .append("\" width=\"").append(NumFmt.coord(r.width())).append("\" height=\"")
                    .append(NumFmt.coord(r.height())).append('"');
            if (r.rx() > 0 || r.ry() > 0) {
                sb.append(" rx=\"").append(NumFmt.coord(r.rx())).append("\" ry=\"")
                        .append(NumFmt.coord(r.ry())).append('"');
            }
            appendShapeStyle(r.fill(), r.stroke());
            sb.append("/>\n");
        }

        private void writeEllipse(EllipseNode e, int depth) {
            indent(depth);
            sb.append("<ellipse cx=\"").append(NumFmt.coord(e.cx())).append("\" cy=\"").append(NumFmt.coord(e.cy()))
                    .append("\" rx=\"").append(NumFmt.coord(e.rx())).append("\" ry=\"").append(NumFmt.coord(e.ry()))
                    .append('"');
            appendShapeStyle(e.fill(), e.stroke());
            sb.append("/>\n");
        }

        private void writePath(PathNode p, int depth) {
            indent(depth);
            sb.append("<path d=\"");
            boolean first = true;
            for (Path.Segment segment : p.path().segments()) {
                if (!first) {
                    sb.append(' ');
                }
                first = false;
                if (segment instanceof Path.MoveTo s) {
                    sb.append("M ").append(NumFmt.coord(s.x())).append(' ').append(NumFmt.coord(s.y()));
                } else if (segment instanceof Path.LineTo s) {
                    sb.append("L ").append(NumFmt.coord(s.x())).append(' ').append(NumFmt.coord(s.y()));
                } else if (segment instanceof Path.QuadTo s) {
                    sb.append("Q ").append(NumFmt.coord(s.cx())).append(' ').append(NumFmt.coord(s.cy()))
                            .append(' ').append(NumFmt.coord(s.x())).append(' ').append(NumFmt.coord(s.y()));
                } else if (segment instanceof Path.CubicTo s) {
                    sb.append("C ").append(NumFmt.coord(s.c1x())).append(' ').append(NumFmt.coord(s.c1y()))
                            .append(' ').append(NumFmt.coord(s.c2x())).append(' ').append(NumFmt.coord(s.c2y()))
                            .append(' ').append(NumFmt.coord(s.x())).append(' ').append(NumFmt.coord(s.y()));
                } else if (segment instanceof Path.Close) {
                    sb.append('Z');
                }
            }
            sb.append('"');
            appendShapeStyle(p.fill(), p.stroke());
            sb.append("/>\n");
        }

        private void writeText(TextNode t, int depth) {
            indent(depth);
            sb.append("<text font-family=\"").append(XmlUtil.escape(t.fontFamily()))
                    .append("\" font-size=\"").append(NumFmt.coord(t.fontSize())).append('"');
            if (t.bold()) {
                sb.append(" font-weight=\"bold\"");
            }
            if (t.italic()) {
                sb.append(" font-style=\"italic\"");
            }
            appendFill(t.fill());
            if (t.lines().isEmpty()) {
                sb.append("/>\n");
                return;
            }
            sb.append(">\n");
            for (TextNode.Line line : t.lines()) {
                indent(depth + 1);
                sb.append("<tspan x=\"").append(NumFmt.coord(t.leftX(line))).append("\" y=\"")
                        .append(NumFmt.coord(line.baselineY())).append("\">")
                        .append(XmlUtil.escape(line.text())).append("</tspan>\n");
            }
            indent(depth);
            sb.append("</text>\n");
        }

        private void appendShapeStyle(Fill fill, Stroke stroke) {
            appendFill(fill);
            if (stroke != null && stroke.width() > 0 && stroke.effectiveAlpha() > 0) {
                sb.append(" stroke=\"").append(stroke.color().hex()).append("\" stroke-width=\"")
                        .append(NumFmt.coord(stroke.width())).append('"');
                double alpha = stroke.effectiveAlpha();
                if (alpha < 1.0) {
                    sb.append(" stroke-opacity=\"").append(NumFmt.opacity(alpha)).append('"');
                }
                if (!stroke.dash().isEmpty()) {
                    sb.append(" stroke-dasharray=\"");
                    for (int i = 0; i < stroke.dash().size(); i++) {
                        if (i > 0) {
                            sb.append(' ');
                        }
                        sb.append(NumFmt.coord(stroke.dash().get(i)));
                    }
                    sb.append('"');
                }
                sb.append(" stroke-linecap=\"").append(stroke.cap().svgValue()).append("\" stroke-linejoin=\"")
                        .append(stroke.join().svgValue()).append('"');
            }
        }

        private void appendFill(Fill fill) {
            if (fill == null || fill.effectiveAlpha() <= 0) {
                sb.append(" fill=\"none\"");
                return;
            }
            sb.append(" fill=\"").append(fill.color().hex()).append('"');
            double alpha = fill.effectiveAlpha();
            if (alpha < 1.0) {
                sb.append(" fill-opacity=\"").append(NumFmt.opacity(alpha)).append('"');
            }
        }
    }
}
