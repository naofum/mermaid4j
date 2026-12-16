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
package io.github.naofum.mermaid4j.internal.pie;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Pt;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.LineCap;
import io.github.naofum.mermaid4j.internal.scene.LineJoin;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.SceneOps;
import io.github.naofum.mermaid4j.internal.scene.Stroke;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.text.FontSpec;
import io.github.naofum.mermaid4j.internal.text.LabelNormalizer;
import io.github.naofum.mermaid4j.internal.text.TextBlock;
import io.github.naofum.mermaid4j.internal.text.TextMeasurer;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * 円グラフのレイアウトとシーン構築。
 */
public final class PieLayout {

    private static final double RADIUS = 86.0;
    private static final double LEGEND_TEXT_OFFSET = 20.0;
    private static final int LEGEND_ROWS_PER_COLUMN = 8;
    private static final Rgba DARK_TEXT = Rgba.fromHex("#1a1a1a");
    private static final Rgba LIGHT_TEXT = Rgba.fromHex("#ffffff");

    private PieLayout() {
    }

    public static DiagramLayout layout(PieModel model, RenderContext ctx) {
        RenderConfig config = ctx.config();
        ThemePalette palette = ctx.palette();
        TextMeasurer measurer = ctx.measurer();
        List<RenderWarning> warnings = ctx.warnings();
        FontSpec labelFont = ctx.baseFont();
        FontSpec percentFont = new FontSpec(Math.max(10.0, config.fontSize() - 2.0), true, false);
        String fontFamily = config.fontFamily();

        List<PieSlice> slices = model.slices();
        int n = slices.size();
        double total = 0;
        for (PieSlice s : slices) {
            total += s.value();
        }
        int[] percentages = percentages(slices, total);

        List<SliceStyle> styles = new ArrayList<>();
        for (PieSlice slice : slices) {
            ctx.checkDeadline();
            List<String> lines = LabelNormalizer.normalize(slice.label(), slice.line(), slice.column(), warnings,
                    measurer, labelFont, 0);
            if (model.showData()) {
                String v = formatValue(slice.value());
                List<String> nl = new ArrayList<>(lines);
                String last = nl.get(nl.size() - 1);
                nl.set(nl.size() - 1, last + " [" + v + "]");
                lines = nl;
            }
            TextBlock block = TextBlock.measure(measurer, labelFont, lines);
            SliceStyle st = new SliceStyle();
            st.slice = slice;
            st.labelBlock = block;
            st.color = palette.pieColor(styles.size());
            styles.add(st);
        }

        List<SceneNode> scene = new ArrayList<>();
        double startAngle = -Math.PI / 2.0;
        double maxOutsideRight = Double.NEGATIVE_INFINITY;
        Stroke separator = new Stroke(palette.background(), 1.0, 1.5, List.of(), LineCap.ROUND, LineJoin.ROUND);
        Stroke leaderStroke = new Stroke(palette.text(), 1.0, 1.0, List.of(), LineCap.ROUND, LineJoin.ROUND);
        List<OutsideLabel> outsideLabels = new ArrayList<>();
        boolean single = n == 1;
        for (int i = 0; i < n; i++) {
            SliceStyle st = styles.get(i);
            double sweep = 2.0 * Math.PI * (st.slice.value() / total);
            double endAngle = startAngle + sweep;
            boolean full = single || sweep >= 2.0 * Math.PI - 1e-9;
            Path wedge = wedgePath(0, 0, RADIUS, startAngle, endAngle, full);
            List<SceneNode> group = new ArrayList<>();
            group.add(new PathNode(wedge, Fill.of(st.color), separator));
            String pctText = percentages[i] + "%";
            TextBlock pctBlock = TextBlock.measure(measurer, percentFont, List.of(pctText));
            double mid = startAngle + sweep / 2.0;
            double cos = Math.cos(mid);
            double sin = Math.sin(mid);
            double chordHalf = RADIUS * Math.sin(Math.min(Math.PI / 2.0, sweep / 2.0));
            boolean inside = sweep >= 0.35 && pctBlock.width() <= chordHalf * 1.25 && pctBlock.height() <= RADIUS * 0.55;
            Fill pctFill = Fill.of(contrastText(st.color, palette.text()));
            if (inside) {
                double lx = cos * RADIUS * 0.58;
                double ly = sin * RADIUS * 0.58;
                group.add(TextNode.fromBlock(lx, ly - pctBlock.height() / 2.0, Anchor.MIDDLE, pctBlock,
                        percentFont, fontFamily, pctFill));
                scene.add(Group.identified(group));
            } else {
                // 外側ラベルは背景上の文字色を使い、円や既存ラベルと重ならない位置へ置く
                scene.add(Group.identified(group));
                OutsideLabel ol = new OutsideLabel();
                ol.block = pctBlock;
                ol.fill = Fill.of(palette.text());
                ol.cos = cos;
                ol.sin = sin;
                ol.circlePt = new Pt(cos * RADIUS, sin * RADIUS);
                outsideLabels.add(ol);
            }
            startAngle = endAngle;
        }
        // 外側ラベルは円と既存ラベルに重ならないよう、必要なら外側へ押し出す
        List<Rect> placedOutside = new ArrayList<>();
        for (OutsideLabel ol : outsideLabels) {
            double boxW = ol.block.width();
            double boxH = ol.block.height();
            Rect chosen = null;
            double bestRadial = RADIUS + 18.0;
            for (int k = 0; k < 40; k++) {
                double radial = RADIUS + 18.0 + k * 14.0;
                double cx = ol.cos * radial;
                double cy = ol.sin * radial;
                double bx = ol.cos >= 0 ? cx : cx - boxW;
                double by = cy - boxH / 2.0;
                Rect box = new Rect(bx, by, boxW, boxH);
                if (!collidesOutside(box, placedOutside)) {
                    chosen = box;
                    bestRadial = radial;
                    break;
                }
            }
            if (chosen == null) {
                double cx = ol.cos * bestRadial;
                double cy = ol.sin * bestRadial;
                chosen = new Rect(ol.cos >= 0 ? cx : cx - boxW, cy - boxH / 2.0, boxW, boxH);
            }
            placedOutside.add(chosen);
            double nearX = clamp(ol.circlePt.x(), chosen.x(), chosen.x() + chosen.width());
            double nearY = clamp(ol.circlePt.y(), chosen.y(), chosen.y() + chosen.height());
            Path leader = Path.builder().moveTo(ol.circlePt.x(), ol.circlePt.y()).lineTo(nearX, nearY).build();
            List<SceneNode> group = new ArrayList<>();
            group.add(new PathNode(leader, null, leaderStroke));
            group.add(TextNode.fromBlock(chosen.x(), chosen.y(), Anchor.START, ol.block, percentFont, fontFamily, ol.fill));
            scene.add(Group.identified(group));
            maxOutsideRight = Math.max(maxOutsideRight, chosen.right());
        }

        // 凡例
        int cols = (n + LEGEND_ROWS_PER_COLUMN - 1) / LEGEND_ROWS_PER_COLUMN;
        List<List<Integer>> columns = new ArrayList<>();
        for (int c = 0; c < cols; c++) {
            List<Integer> col = new ArrayList<>();
            for (int i = c * LEGEND_ROWS_PER_COLUMN; i < Math.min(n, (c + 1) * LEGEND_ROWS_PER_COLUMN); i++) {
                col.add(i);
            }
            columns.add(col);
        }
        double[] colWidths = new double[cols];
        double[] colHeights = new double[cols];
        double maxColHeight = 0;
        for (int c = 0; c < cols; c++) {
            double w = 0;
            double h = 0;
            for (int idx : columns.get(c)) {
                TextBlock block = styles.get(idx).labelBlock;
                w = Math.max(w, LEGEND_TEXT_OFFSET + block.width() + 14.0);
                h += block.height() + 8.0;
            }
            colWidths[c] = w;
            colHeights[c] = h;
            maxColHeight = Math.max(maxColHeight, h);
        }
        double legendStartX = Math.max(RADIUS + 80.0, Double.isFinite(maxOutsideRight) ? maxOutsideRight + 24.0 : RADIUS + 80.0);
        double legendTop = -maxColHeight / 2.0;
        Fill legendTextFill = Fill.of(palette.text());
        double xCursor = legendStartX;
        for (int c = 0; c < cols; c++) {
            double y = legendTop;
            for (int idx : columns.get(c)) {
                SliceStyle st = styles.get(idx);
                double rowHeight = st.labelBlock.height() + 8.0;
                double swatchY = y + 4.0 + (st.labelBlock.height() - 12.0) / 2.0;
                List<SceneNode> item = new ArrayList<>();
                item.add(RectNode.rounded(xCursor, swatchY, 12.0, 12.0, 2.0, Fill.of(st.color), null));
                item.add(TextNode.fromBlock(xCursor + LEGEND_TEXT_OFFSET, y + 4.0, Anchor.START, st.labelBlock,
                        labelFont, fontFamily, legendTextFill));
                scene.add(Group.identified(item));
                y += rowHeight;
            }
            xCursor += colWidths[c];
        }
        return SceneOps.normalize(scene);
    }

    private static boolean collidesOutside(Rect box, List<Rect> placed) {
        // 円（半径 RADIUS + 余白）との重なり
        double nx = clamp(0.0, box.x(), box.right());
        double ny = clamp(0.0, box.y(), box.bottom());
        if (Math.hypot(nx, ny) < RADIUS + 6.0) {
            return true;
        }
        for (Rect other : placed) {
            if (box.intersects(other.expand(3.0))) {
                return true;
            }
        }
        return false;
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static final class OutsideLabel {
        TextBlock block;
        Fill fill;
        double cos;
        double sin;
        Pt circlePt;
    }

    private static int[] percentages(List<PieSlice> slices, double total) {
        int n = slices.size();
        int[] pct = new int[n];
        double[] remainders = new double[n];
        int sum = 0;
        for (int i = 0; i < n; i++) {
            double exact = slices.get(i).value() / total * 100.0;
            int floor = (int) Math.floor(exact);
            pct[i] = floor;
            remainders[i] = exact - floor;
            sum += floor;
        }
        int remaining = 100 - sum;
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        Arrays.sort(order, Comparator.<Integer>comparingDouble(i -> -remainders[i]).thenComparingInt(i -> i));
        int pos = 0;
        while (remaining > 0 && n > 0) {
            pct[order[pos % n]]++;
            pos++;
            remaining--;
        }
        return pct;
    }

    private static Rgba contrastText(Rgba background, Rgba defaultText) {
        double luma = (0.2126 * background.r() + 0.7152 * background.g() + 0.0722 * background.b()) / 255.0;
        return luma >= 0.58 ? DARK_TEXT : LIGHT_TEXT;
    }

    private static String formatValue(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private static Path wedgePath(double cx, double cy, double r, double a0, double a1, boolean full) {
        Path.Builder b = Path.builder();
        if (full) {
            Pt p0 = point(cx, cy, r, a0);
            b.moveTo(p0.x(), p0.y());
            double sweep = 2.0 * Math.PI;
            int chunks = 4;
            double delta = sweep / chunks;
            double angle = a0;
            for (int i = 0; i < chunks; i++) {
                arcCubic(b, cx, cy, r, angle, angle + delta);
                angle += delta;
            }
            b.close();
            return b.build();
        }
        b.moveTo(cx, cy);
        Pt p0 = point(cx, cy, r, a0);
        b.lineTo(p0.x(), p0.y());
        double sweep = Math.max(0.0, a1 - a0);
        int chunks = Math.max(1, (int) Math.ceil(sweep / (Math.PI / 2.0)));
        double delta = sweep / chunks;
        double angle = a0;
        for (int i = 0; i < chunks; i++) {
            arcCubic(b, cx, cy, r, angle, angle + delta);
            angle += delta;
        }
        b.close();
        return b.build();
    }

    private static void arcCubic(Path.Builder b, double cx, double cy, double r, double a0, double a1) {
        double delta = a1 - a0;
        double k = 4.0 / 3.0 * Math.tan(delta / 4.0) * r;
        Pt p0 = point(cx, cy, r, a0);
        Pt p1 = point(cx, cy, r, a1);
        double tx0 = -Math.sin(a0) * k;
        double ty0 = Math.cos(a0) * k;
        double tx1 = -Math.sin(a1) * k;
        double ty1 = Math.cos(a1) * k;
        b.cubicTo(p0.x() + tx0, p0.y() + ty0, p1.x() - tx1, p1.y() - ty1, p1.x(), p1.y());
    }

    private static Pt point(double cx, double cy, double r, double angle) {
        return new Pt(cx + r * Math.cos(angle), cy + r * Math.sin(angle));
    }

    private static final class SliceStyle {
        PieSlice slice;
        TextBlock labelBlock;
        Rgba color;
    }
}
