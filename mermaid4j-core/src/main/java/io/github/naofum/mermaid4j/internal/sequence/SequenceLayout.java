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
package io.github.naofum.mermaid4j.internal.sequence;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.PathUtils;
import io.github.naofum.mermaid4j.internal.geom.Pt;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.EllipseNode;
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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * シーケンス図の専用レイアウトとシーン構築。
 */
public final class SequenceLayout {

    private static final double MIN_COLUMN_GAP = 48.0;
    private static final double TOP_GAP = 18.0;
    private static final double BOTTOM_GAP = 18.0;
    private static final double LOOP_WIDTH = 24.0;
    private static final double ACT_BAR_WIDTH = 10.0;
    private static final double ACT_BAR_STEP = 6.0;
    private static final double MESSAGE_ROW_BOTTOM = 10.0;

    private final SequenceModel model;
    private final RenderContext ctx;
    private final RenderConfig config;
    private final ThemePalette palette;
    private final TextMeasurer measurer;
    private final List<RenderWarning> warnings;
    private final String fontFamily;
    private final FontSpec baseFont;
    private final FontSpec msgFont;
    private final FontSpec noteFont;
    private final FontSpec blockFont;
    private final int n;

    private final List<PartLayout> parts = new ArrayList<>();
    private final Map<SeqMessage, TextBlock> messageBlocks = new IdentityHashMap<>();
    private final Map<SeqNote, TextBlock> noteBlocks = new IdentityHashMap<>();
    private final List<MessageRender> messageRenders = new ArrayList<>();
    private final List<NoteRender> noteRenders = new ArrayList<>();
    private final List<FrameRender> frameRenders = new ArrayList<>();
    private final List<RectRender> rectRenders = new ArrayList<>();
    private final List<BoxRender> boxRenders = new ArrayList<>();
    private final List<List<ActiveBar>> activeStacks = new ArrayList<>();
    private final List<ActivationRecord> activationRecords = new ArrayList<>();
    private double[] centers;
    private double headerRowHeight;
    private double topBand;
    private double headerTop;

    private SequenceLayout(SequenceModel model, RenderContext ctx) {
        this.model = model;
        this.ctx = ctx;
        this.config = ctx.config();
        this.palette = ctx.palette();
        this.measurer = ctx.measurer();
        this.warnings = ctx.warnings();
        this.fontFamily = config.fontFamily();
        this.baseFont = ctx.baseFont();
        this.msgFont = ctx.baseFont();
        this.noteFont = ctx.baseFont();
        this.blockFont = new FontSpec(Math.max(10.0, config.fontSize() - 1.0), false, false);
        this.n = model.participants().size();
    }

    public static DiagramLayout layout(SequenceModel model, RenderContext ctx) {
        return new SequenceLayout(model, ctx).run();
    }

    private DiagramLayout run() {
        prepareParticipants();
        prepareLabels(model.events());
        double[] gaps = initialGaps();
        widenGaps(gaps, model.events());
        centers = new double[n];
        centers[0] = parts.get(0).headerW / 2.0;
        for (int i = 0; i + 1 < n; i++) {
            centers[i + 1] = centers[i] + gaps[i];
        }
        for (int i = 0; i < n; i++) {
            parts.get(i).centerX = centers[i];
            activeStacks.add(new ArrayList<>());
        }
        prepareBoxes();
        Cursor cursor = new Cursor();
        cursor.y = headerTop + headerRowHeight + TOP_GAP;
        layoutEvents(model.events(), 0, cursor);
        double closeY = cursor.y;
        for (int i = 0; i < n; i++) {
            if (parts.get(i).destroyed) {
                continue;
            }
            while (!activeStacks.get(i).isEmpty()) {
                deactivate(i, closeY, 0, 0, true);
            }
        }
        cursor.y += BOTTOM_GAP;
        double bottomStart = cursor.y;
        double totalHeight = bottomStart + headerRowHeight;

        List<SceneNode> scene = new ArrayList<>();
        List<SceneNode> frameLabelGroups = new ArrayList<>();
        // 0. 参加者グループ（最も背面）
        for (BoxRender br : boxRenders) {
            scene.add(renderBox(br, totalHeight));
        }
        // 1. フレーム（背景と区切り線は背面、ヘッダー・区切りラベルは前面）
        for (FrameRender f : frameRenders) {
            scene.add(renderFrameBackground(f));
            renderFrameLabels(f, frameLabelGroups);
        }
        // 1.5 背景矩形
        for (RectRender rr : rectRenders) {
            scene.add(renderRect(rr));
        }
        // 2. ライフライン
        List<SceneNode> lifelines = new ArrayList<>();
        Stroke lifeStroke = new Stroke(palette.actorStroke(), 0.85, 1.2, List.of(5.0, 5.0), LineCap.BUTT, LineJoin.MITER);
        List<SceneNode> destroyNodes = new ArrayList<>();
        Stroke destroyStroke = new Stroke(palette.line(), 1.0, 1.5, List.of(), LineCap.ROUND, LineJoin.ROUND);
        for (int i = 0; i < n; i++) {
            PartLayout p = parts.get(i);
            double startY;
            if (p.created) {
                double halfH = p.actor ? p.actorH / 2.0 : p.boxH / 2.0;
                startY = p.createCenterY + halfH;
            } else {
                startY = headerTop + headerRowHeight;
            }
            double endY = p.destroyed ? p.destroyY : bottomStart;
            if (endY > startY) {
                Path path = Path.builder().moveTo(centers[i], startY).lineTo(centers[i], endY).build();
                lifelines.add(new PathNode(path, null, lifeStroke));
            }
            if (p.destroyed) {
                double arm = 4.5;
                Path cross = Path.builder()
                        .moveTo(centers[i] - arm, p.destroyY - arm).lineTo(centers[i] + arm, p.destroyY + arm)
                        .moveTo(centers[i] - arm, p.destroyY + arm).lineTo(centers[i] + arm, p.destroyY - arm)
                        .build();
                destroyNodes.add(new PathNode(cross, null, destroyStroke));
            }
        }
        if (!lifelines.isEmpty()) {
            scene.add(Group.of(lifelines));
        }
        if (!destroyNodes.isEmpty()) {
            scene.add(Group.of(destroyNodes));
        }
        // 3. アクティベーションバー
        List<ActivationRecord> sorted = new ArrayList<>(activationRecords);
        sorted.sort(Comparator.comparingDouble((ActivationRecord a) -> a.startY).thenComparingInt(a -> a.depth));
        Fill actFill = Fill.of(palette.activationFill());
        Stroke actStroke = new Stroke(palette.actorStroke(), 1.0, 1.0, List.of(), LineCap.ROUND, LineJoin.ROUND);
        for (ActivationRecord a : sorted) {
            double x = centers[a.participant] - ACT_BAR_WIDTH / 2.0 + a.depth * ACT_BAR_STEP;
            double h = Math.max(6.0, a.endY - a.startY);
            List<SceneNode> bar = new ArrayList<>();
            bar.add(RectNode.plain(x, a.startY, ACT_BAR_WIDTH, h, actFill, actStroke));
            scene.add(Group.identified(bar));
        }
        // 4. メッセージ
        for (MessageRender m : messageRenders) {
            scene.add(renderMessage(m));
        }
        // 5. ノート
        for (NoteRender nr : noteRenders) {
            scene.add(renderNote(nr));
        }
        // 5.5 フレームのラベル（ライフラインやアクティベーションバーに隠れないよう前面に置く）
        scene.addAll(frameLabelGroups);
        // 6. 参加者ヘッダー（上下）
        for (PartLayout p : parts) {
            if (!p.created) {
                scene.add(renderParticipant(p, headerTop, headerRowHeight));
            }
        }
        for (PartLayout p : parts) {
            if (p.created) {
                scene.add(renderCreatedParticipant(p));
            }
        }
        for (PartLayout p : parts) {
            if (!p.destroyed) {
                scene.add(renderParticipant(p, bottomStart, headerRowHeight));
            }
        }
        DiagramLayout layout = SceneOps.normalize(scene);
        // 高さがヘッダー・イベントを十分含むことを保証（SceneOps.normalize は外接矩形ベース）
        return layout;
    }

    private void prepareBoxes() {
        topBand = 0.0;
        for (SeqBox box : model.boxes()) {
            ctx.checkDeadline();
            BoxRender br = new BoxRender();
            br.box = box;
            int first = box.participantIndices().get(0);
            int last = box.participantIndices().get(box.participantIndices().size() - 1);
            for (int idx : box.participantIndices()) {
                first = Math.min(first, idx);
                last = Math.max(last, idx);
            }
            br.left = centers[first] - parts.get(first).headerW / 2.0 - 10.0;
            br.right = centers[last] + parts.get(last).headerW / 2.0 + 10.0;
            if (!box.title().isEmpty()) {
                double maxWidth = Math.max(60.0, br.right - br.left - 20.0);
                List<String> lines = LabelNormalizer.normalize(box.title(), box.line(), box.column(), warnings,
                        measurer, blockFont, maxWidth);
                br.titleBlock = TextBlock.measure(measurer, blockFont, lines);
                topBand = Math.max(topBand, br.titleBlock.height() + 8.0);
            }
            boxRenders.add(br);
        }
        headerTop = topBand;
    }

    private SceneNode renderBox(BoxRender br, double totalHeight) {
        List<SceneNode> items = new ArrayList<>();
        Rgba color = br.box.color();
        double w = br.right - br.left;
        if (color == null) {
            Stroke stroke = new Stroke(palette.actorStroke(), 0.6, 1.0, List.of(4.0, 3.0), LineCap.ROUND,
                    LineJoin.ROUND);
            items.add(RectNode.rounded(br.left, 0.0, w, totalHeight, 4.0, null, stroke));
        } else if (color.alpha() > 0.0) {
            Stroke stroke = new Stroke(palette.actorStroke(), 0.4, 1.0, List.of(), LineCap.ROUND, LineJoin.ROUND);
            items.add(RectNode.rounded(br.left, 0.0, w, totalHeight, 4.0, Fill.of(color), stroke));
        }
        if (br.titleBlock != null) {
            items.add(TextNode.fromBlock(br.left + 10.0, 4.0, Anchor.START, br.titleBlock, blockFont, fontFamily,
                    Fill.of(palette.text())));
        }
        return items.isEmpty() ? Group.of(List.of()) : Group.of(items);
    }

    private SceneNode renderRect(RectRender rr) {
        double w = Math.max(1.0, rr.right - rr.left);
        double h = Math.max(1.0, rr.bottom - rr.top);
        return Group.of(List.of(RectNode.plain(rr.left, rr.top, w, h, Fill.of(rr.rect.color()), null)));
    }

    // ---- preparation ----

    private void prepareParticipants() {
        for (Participant p : model.participants()) {
            ctx.checkDeadline();
            PartLayout pl = new PartLayout();
            pl.participant = p;
            pl.nameLines = LabelNormalizer.normalize(p.displayName(), p.line(), p.column(), warnings, measurer,
                    baseFont, 0);
            pl.nameBlock = TextBlock.measure(measurer, baseFont, pl.nameLines);
            pl.actor = p.actor();
            pl.created = p.created();
            pl.boxW = Math.max(60.0, pl.nameBlock.width() + 24.0);
            pl.boxH = Math.max(34.0, pl.nameBlock.height() + 14.0);
            pl.actorW = Math.max(56.0, Math.max(26.0, pl.nameBlock.width()) + 12.0);
            pl.actorH = 34.0 + pl.nameBlock.height();
            pl.headerW = pl.actor ? pl.actorW : pl.boxW;
            pl.headerH = pl.actor ? pl.actorH : pl.boxH;
            headerRowHeight = Math.max(headerRowHeight, pl.headerH);
            parts.add(pl);
        }
    }

    private void prepareLabels(List<SeqEvent> events) {
        for (SeqEvent ev : events) {
            if (ev instanceof SeqMessage m) {
                List<String> lines = LabelNormalizer.normalize(m.label(), m.line(), m.column(), warnings, measurer,
                        msgFont, 0);
                if (m.sequenceNumber() != null) {
                    List<String> nl = new ArrayList<>(lines);
                    String first = nl.get(0);
                    nl.set(0, first.isEmpty() ? m.sequenceNumber() + "." : m.sequenceNumber() + ". " + first);
                    lines = nl;
                }
                messageBlocks.put(m, TextBlock.measure(measurer, msgFont, lines));
            } else if (ev instanceof SeqNote note) {
                List<String> lines = LabelNormalizer.normalize(note.label(), note.line(), note.column(), warnings,
                        measurer, noteFont, 0);
                noteBlocks.put(note, TextBlock.measure(measurer, noteFont, lines));
            } else if (ev instanceof SeqBlock block) {
                for (SeqBranch br : block.branches()) {
                    prepareLabels(br.events());
                }
            } else if (ev instanceof SeqRect rect) {
                prepareLabels(rect.events());
            }
        }
    }

    private double[] initialGaps() {
        double[] gaps = new double[Math.max(0, n - 1)];
        for (int i = 0; i + 1 < n; i++) {
            gaps[i] = parts.get(i).headerW / 2.0 + parts.get(i + 1).headerW / 2.0 + MIN_COLUMN_GAP;
        }
        return gaps;
    }

    private void widenGaps(double[] gaps, List<SeqEvent> events) {
        for (int pass = 0; pass < 8; pass++) {
            boolean changed = collectGapDeficits(events, gaps);
            if (!changed) {
                break;
            }
        }
    }

    private boolean collectGapDeficits(List<SeqEvent> events, double[] gaps) {
        boolean changed = false;
        for (SeqEvent ev : events) {
            if (ev instanceof SeqMessage m) {
                TextBlock block = messageBlocks.get(m);
                if (m.fromIndex() == m.toIndex()) {
                    int i = m.fromIndex();
                    if (i + 1 < n) {
                        double need = LOOP_WIDTH + 8.0 + block.width() + 16.0;
                        if (gaps[i] < need) {
                            gaps[i] = need;
                            changed = true;
                        }
                    }
                } else {
                    int lo = Math.min(m.fromIndex(), m.toIndex());
                    int hi = Math.max(m.fromIndex(), m.toIndex());
                    double need = block.width() + 28.0;
                    changed |= addSpanGap(gaps, lo, hi, need);
                }
            } else if (ev instanceof SeqNote note) {
                TextBlock block = noteBlocks.get(note);
                double boxW = block.width() + 20.0;
                if (note.placement() == NotePlacement.OVER) {
                    List<Integer> ids = note.participantIndices();
                    if (ids.size() == 2) {
                        int lo = Math.min(ids.get(0), ids.get(1));
                        int hi = Math.max(ids.get(0), ids.get(1));
                        double need = boxW + 24.0;
                        changed |= addSpanGap(gaps, lo, hi, need);
                    }
                } else {
                    int idx = note.participantIndices().get(0);
                    if (note.placement() == NotePlacement.RIGHT_OF) {
                        if (idx + 1 < n) {
                            double need = 12.0 + boxW + 12.0 + parts.get(idx + 1).headerW / 2.0;
                            if (gaps[idx] < need) {
                                gaps[idx] = need;
                                changed = true;
                            }
                        }
                    } else {
                        if (idx > 0) {
                            double need = 12.0 + boxW + 12.0 + parts.get(idx - 1).headerW / 2.0;
                            if (gaps[idx - 1] < need) {
                                gaps[idx - 1] = need;
                                changed = true;
                            }
                        }
                    }
                }
            } else if (ev instanceof SeqBlock block) {
                for (SeqBranch br : block.branches()) {
                    changed |= collectGapDeficits(br.events(), gaps);
                }
            } else if (ev instanceof SeqRect rect) {
                changed |= collectGapDeficits(rect.events(), gaps);
            }
        }
        return changed;
    }

    private boolean addSpanGap(double[] gaps, int lo, int hi, double needed) {
        int count = hi - lo;
        if (count <= 0) {
            return false;
        }
        double span = 0;
        for (int i = lo; i < hi; i++) {
            span += gaps[i];
        }
        if (span >= needed) {
            return false;
        }
        double deficit = (needed - span) / count;
        for (int i = lo; i < hi; i++) {
            gaps[i] += deficit;
        }
        return true;
    }

    // ---- vertical layout ----

    private static final class Cursor {
        double y;
    }

    private void layoutEvents(List<SeqEvent> events, int depth, Cursor cur) {
        for (SeqEvent ev : events) {
            ctx.checkDeadline();
            if (ev instanceof SeqMessage m) {
                layoutMessage(m, cur);
            } else if (ev instanceof SeqNote note) {
                layoutNote(note, cur);
            } else if (ev instanceof SeqActivation act) {
                if (act.activate()) {
                    activate(act.participantIndex(), cur.y);
                } else {
                    deactivate(act.participantIndex(), cur.y, act.line(), act.column(), false);
                }
            } else if (ev instanceof SeqBlock block) {
                layoutBlock(block, depth, cur);
            } else if (ev instanceof SeqRect rect) {
                layoutRect(rect, depth, cur);
            } else if (ev instanceof SeqDestroy destroy) {
                layoutDestroy(destroy, cur);
            }
        }
    }

    private void layoutRect(SeqRect rect, int depth, Cursor cur) {
        double inset = Math.min(depth * 8.0, 40.0);
        double baseLeft = centers[0] - 34.0;
        double baseRight = centers[n - 1] + 34.0;
        double left = baseLeft + inset;
        double right = baseRight - inset;
        if (right - left < 100.0) {
            left = baseLeft;
            right = baseRight;
        }
        RectRender rr = new RectRender();
        rr.rect = rect;
        rr.left = left;
        rr.right = right;
        rr.top = cur.y;
        rectRenders.add(rr);
        cur.y += 2.0;
        layoutEvents(rect.events(), depth + 1, cur);
        cur.y += 4.0;
        rr.bottom = Math.max(cur.y, rr.top + 4.0);
    }

    private void layoutDestroy(SeqDestroy destroy, Cursor cur) {
        int idx = destroy.participantIndex();
        PartLayout p = parts.get(idx);
        double y = cur.y + 6.0;
        if (p.created) {
            double halfH = p.actor ? p.actorH / 2.0 : p.boxH / 2.0;
            y = Math.max(y, p.createCenterY + halfH + 8.0);
        }
        p.destroyed = true;
        p.destroyY = y;
        while (!activeStacks.get(idx).isEmpty()) {
            deactivate(idx, y, destroy.line(), destroy.column(), true);
        }
        cur.y = y + 10.0;
    }

    private void layoutMessage(SeqMessage m, Cursor cur) {
        TextBlock block = messageBlocks.get(m);
        if (m.fromIndex() == m.toIndex()) {
            double top = cur.y + 6.0;
            double bottom = top + 26.0;
            double mid = (top + bottom) / 2.0;
            double labelX = centers[m.fromIndex()] + LOOP_WIDTH + 8.0;
            double labelTop = mid - block.height() / 2.0;
            if (m.activation() == '-') {
                deactivate(m.fromIndex(), mid, m.line(), m.column(), false);
            } else if (m.activation() == '+') {
                activate(m.toIndex(), mid);
            }
            MessageRender r = new MessageRender();
            r.message = m;
            r.self = true;
            r.block = block;
            r.loopTop = top;
            r.loopBottom = bottom;
            r.labelX = labelX;
            r.labelTop = labelTop;
            messageRenders.add(r);
            cur.y = Math.max(bottom + 8.0, labelTop + block.height() + 8.0);
            return;
        }
        double labelTop = cur.y + 4.0;
        double arrowY = labelTop + block.height() + 8.0;
        if (m.activation() == '-') {
            deactivate(m.fromIndex(), arrowY, m.line(), m.column(), false);
        } else if (m.activation() == '+') {
            activate(m.toIndex(), arrowY);
        }
        if (m.createsTarget()) {
            parts.get(m.toIndex()).createCenterY = arrowY;
        }
        MessageRender r = new MessageRender();
        r.message = m;
        r.self = false;
        r.block = block;
        r.y = arrowY;
        r.labelTop = labelTop;
        r.labelX = (centers[m.fromIndex()] + centers[m.toIndex()]) / 2.0;
        messageRenders.add(r);
        cur.y = arrowY + MESSAGE_ROW_BOTTOM;
    }

    private void layoutNote(SeqNote note, Cursor cur) {
        TextBlock block = noteBlocks.get(note);
        double boxW = block.width() + 20.0;
        double boxH = block.height() + 12.0;
        double top = cur.y + 6.0;
        double x;
        List<Integer> ids = note.participantIndices();
        if (note.placement() == NotePlacement.LEFT_OF) {
            x = centers[ids.get(0)] - 12.0 - boxW;
        } else if (note.placement() == NotePlacement.RIGHT_OF) {
            x = centers[ids.get(0)] + 12.0;
        } else if (ids.size() == 1) {
            x = centers[ids.get(0)] - boxW / 2.0;
        } else {
            int lo = Math.min(ids.get(0), ids.get(1));
            int hi = Math.max(ids.get(0), ids.get(1));
            double mid = (centers[lo] + centers[hi]) / 2.0;
            boxW = Math.max(boxW, centers[hi] - centers[lo] + 28.0);
            x = mid - boxW / 2.0;
        }
        NoteRender nr = new NoteRender();
        nr.note = note;
        nr.block = block;
        nr.box = new Rect(x, top, boxW, boxH);
        nr.textTop = top + 6.0;
        noteRenders.add(nr);
        cur.y = top + boxH + 10.0;
    }

    private void layoutBlock(SeqBlock block, int depth, Cursor cur) {
        FrameRender f = new FrameRender();
        f.block = block;
        frameRenders.add(f);
        double inset = Math.min(depth * 8.0, 40.0);
        double baseLeft = centers[0] - 34.0;
        double baseRight = centers[n - 1] + 34.0;
        double left = baseLeft + inset;
        double right = baseRight - inset;
        if (right - left < 100.0) {
            left = baseLeft;
            right = baseRight;
        }
        f.left = left;
        f.right = right;
        f.top = cur.y;
        double labelMaxWidth = Math.max(80.0, right - left - 24.0);
        List<SeqBranch> branches = block.branches();
        String headerLabel = block.kind().keyword() + (block.label().isEmpty() ? "" : " " + block.label());
        List<String> headerLines = LabelNormalizer.normalize(headerLabel, block.line(), block.column(), warnings,
                measurer, blockFont, labelMaxWidth);
        f.headerBlock = TextBlock.measure(measurer, blockFont, headerLines);
        f.headerTop = f.top + 5.0;
        f.headerLeft = f.left + 10.0;
        // ヘッダーが収まるよう右端を広げる（入れ子の外枠を超えない範囲で）
        double maxRight = baseRight - inset;
        double neededRight = f.headerLeft + f.headerBlock.width() + 12.0;
        if (neededRight > f.right) {
            f.right = Math.min(maxRight, neededRight);
            if (f.right < f.headerLeft + f.headerBlock.width()) {
                f.right = Math.max(f.right, neededRight);
            }
        }
        cur.y = f.top + 5.0 + f.headerBlock.height() + 9.0;
        for (int bi = 0; bi < branches.size(); bi++) {
            SeqBranch br = branches.get(bi);
            if (bi > 0) {
                String kw = block.kind().separatorKeyword();
                String sepText = kw + (br.label().isEmpty() ? "" : " " + br.label());
                List<String> sepLines = LabelNormalizer.normalize(sepText, block.line(), block.column(), warnings,
                        measurer, blockFont, Math.max(80.0, f.right - f.left - 24.0));
                TextBlock sepBlock = TextBlock.measure(measurer, blockFont, sepLines);
                SeparatorRender sep = new SeparatorRender();
                sep.textTop = cur.y + 2.0;
                sep.textBlock = sepBlock;
                sep.y = sep.textTop + sepBlock.height() + 4.0;
                f.separators.add(sep);
                cur.y = sep.y + 8.0;
            }
            layoutEvents(br.events(), depth + 1, cur);
            if (bi + 1 < branches.size()) {
                cur.y += 4.0;
            }
        }
        cur.y += 8.0;
        f.bottom = cur.y;
    }

    // ---- activation ----

    private static final class ActiveBar {
        final double startY;

        ActiveBar(double startY) {
            this.startY = startY;
        }
    }

    private void activate(int idx, double y) {
        activeStacks.get(idx).add(new ActiveBar(y));
    }

    private void deactivate(int idx, double y, int line, int col, boolean closing) {
        List<ActiveBar> stack = activeStacks.get(idx);
        if (stack.isEmpty()) {
            if (!closing) {
                warnings.add(new RenderWarning(WarningCodes.ACTIVATION_IGNORED, line, col,
                        "Deactivate ignored because participant is not active: " + model.participant(idx).id()));
            }
            return;
        }
        ActiveBar bar = stack.remove(stack.size() - 1);
        int depth = stack.size();
        ActivationRecord rec = new ActivationRecord();
        rec.participant = idx;
        rec.depth = depth;
        rec.startY = bar.startY;
        rec.endY = Math.max(bar.startY + 6.0, y);
        activationRecords.add(rec);
    }

    // ---- rendering ----

    private SceneNode renderFrameBackground(FrameRender f) {
        List<SceneNode> items = new ArrayList<>();
        Fill fill = Fill.of(palette.blockFill());
        Stroke border = new Stroke(palette.blockStroke(), 1.0, 1.2, List.of(), LineCap.ROUND, LineJoin.ROUND);
        items.add(RectNode.rounded(f.left, f.top, f.right - f.left, f.bottom - f.top, 4.0, fill, border));
        Stroke sepStroke = new Stroke(palette.blockStroke(), 1.0, 1.0, List.of(5.0, 4.0), LineCap.BUTT, LineJoin.MITER);
        for (SeparatorRender sep : f.separators) {
            Path p = Path.builder().moveTo(f.left, sep.y).lineTo(f.right, sep.y).build();
            items.add(new PathNode(p, null, sepStroke));
        }
        return Group.of(items);
    }

    private void renderFrameLabels(FrameRender f, List<SceneNode> target) {
        Fill textFill = Fill.of(palette.text());
        if (f.headerBlock != null) {
            target.add(Group.identified(List.of(TextNode.fromBlock(f.headerLeft, f.headerTop, Anchor.START,
                    f.headerBlock, blockFont, fontFamily, textFill))));
        }
        for (SeparatorRender sep : f.separators) {
            target.add(Group.identified(List.of(TextNode.fromBlock(f.left + 10.0, sep.textTop, Anchor.START,
                    sep.textBlock, blockFont, fontFamily, textFill))));
        }
    }

    private SceneNode renderMessage(MessageRender r) {
        SeqMessage m = r.message;
        List<SceneNode> items = new ArrayList<>();
        RgbaHolder line = new RgbaHolder(palette.line());
        Stroke stroke = new Stroke(line.color, 1.0, 1.5, m.arrow().dotted() ? List.of(5.0, 5.0) : List.of(),
                LineCap.ROUND, LineJoin.ROUND);
        if (r.self) {
            double center = centers[m.fromIndex()];
            double midY = (r.loopTop + r.loopBottom) / 2.0;
            double[] extent = activeExtent(m.fromIndex(), midY);
            double x = extent == null ? center : extent[1];
            double shift = x - center;
            double top = r.loopTop;
            double bottom = r.loopBottom;
            double ext = x + LOOP_WIDTH;
            Path raw = Path.builder().moveTo(x, top).cubicTo(ext, top, ext, bottom, x, bottom).build();
            Path linePath = raw;
            double endBackoff = markerBackoff(m.arrow().end());
            if (endBackoff > 0) {
                linePath = PathUtils.trimEnd(linePath, endBackoff);
            }
            double startBackoff = markerBackoff(m.arrow().start());
            if (startBackoff > 0) {
                linePath = PathUtils.trimStart(linePath, startBackoff);
            }
            items.add(new PathNode(linePath, null, stroke));
            if (m.arrow().start() != SeqEnd.NONE) {
                double[] ts = PathUtils.tangentAtStart(raw);
                items.addAll(markerNodes(new Pt(x, top), -ts[0], -ts[1], m.arrow().start(), stroke));
            }
            if (m.arrow().end() != SeqEnd.NONE) {
                double[] t = PathUtils.tangentAtEnd(raw);
                items.addAll(markerNodes(new Pt(x, bottom), t[0], t[1], m.arrow().end(), stroke));
            }
            if (hasText(r.block)) {
                items.add(TextNode.fromBlock(r.labelX + shift, r.labelTop, Anchor.START, r.block, msgFont, fontFamily,
                        Fill.of(palette.text())));
            }
        } else {
            double fromCenter = centers[m.fromIndex()];
            double toCenter = centers[m.toIndex()];
            double y = r.y;
            double dir = toCenter >= fromCenter ? 1.0 : -1.0;
            double x1 = fromCenter;
            double[] fromExtent = activeExtent(m.fromIndex(), y);
            if (fromExtent != null) {
                x1 = dir > 0 ? fromExtent[1] : fromExtent[0];
            }
            double x2 = toCenter;
            if (m.createsTarget()) {
                double halfW = parts.get(m.toIndex()).headerW / 2.0;
                x2 = dir > 0 ? toCenter - halfW : toCenter + halfW;
            } else {
                double[] toExtent = activeExtent(m.toIndex(), y);
                if (toExtent != null) {
                    x2 = dir > 0 ? toExtent[0] : toExtent[1];
                }
            }
            double lineStart = x1 + dir * markerBackoff(m.arrow().start());
            double lineEnd = x2 - dir * markerBackoff(m.arrow().end());
            Path lp = Path.builder().moveTo(lineStart, y).lineTo(lineEnd, y).build();
            items.add(new PathNode(lp, null, stroke));
            if (m.arrow().start() != SeqEnd.NONE) {
                items.addAll(markerNodes(new Pt(x1, y), -dir, 0.0, m.arrow().start(), stroke));
            }
            if (m.arrow().end() != SeqEnd.NONE) {
                items.addAll(markerNodes(new Pt(x2, y), dir, 0.0, m.arrow().end(), stroke));
            }
            if (hasText(r.block)) {
                items.add(TextNode.fromBlock(r.labelX, r.labelTop, Anchor.MIDDLE, r.block, msgFont, fontFamily,
                        Fill.of(palette.text())));
            }
        }
        return Group.identified(items);
    }

    /**
     * 指定した時点で有効なアクティベーションバーの左右端を返す。
     * 入れ子のバーがある場合は、その時点で有効な全バーの外接範囲を使う。
     *
     * @return {@code [left, right]}（有効なバーがなければ null）
     */
    private double[] activeExtent(int participant, double y) {
        double left = Double.POSITIVE_INFINITY;
        double right = Double.NEGATIVE_INFINITY;
        for (ActivationRecord a : activationRecords) {
            if (a.participant != participant) {
                continue;
            }
            if (y < a.startY - 1e-6 || y > a.endY + 1e-6) {
                continue;
            }
            double x = centers[participant] - ACT_BAR_WIDTH / 2.0 + a.depth * ACT_BAR_STEP;
            left = Math.min(left, x);
            right = Math.max(right, x + ACT_BAR_WIDTH);
        }
        if (!Double.isFinite(left)) {
            return null;
        }
        return new double[] {left, right};
    }

    private static final class RgbaHolder {
        final io.github.naofum.mermaid4j.internal.color.Rgba color;

        RgbaHolder(io.github.naofum.mermaid4j.internal.color.Rgba color) {
            this.color = color;
        }
    }

    private double markerBackoff(SeqEnd end) {
        return switch (end) {
            case CROSS -> 5.0;
            case OPEN -> 8.0;
            case ARROW, NONE -> 0.0;
        };
    }

    /**
     * メッセージの終端記号を描く。dirX, dirY は進行方向の単位ベクトル。
     */
    private List<SceneNode> markerNodes(Pt tip, double dirX, double dirY, SeqEnd end, Stroke baseStroke) {
        List<SceneNode> nodes = new ArrayList<>();
        if (end == SeqEnd.NONE) {
            return nodes;
        }
        double len = Math.hypot(dirX, dirY);
        if (len < 1e-9) {
            dirX = 1.0;
            dirY = 0.0;
        } else {
            dirX /= len;
            dirY /= len;
        }
        double px = -dirY;
        double py = dirX;
        Stroke markerStroke = new Stroke(baseStroke.color(), baseStroke.opacity(),
                Math.max(1.5, baseStroke.width()), List.of(), LineCap.ROUND, LineJoin.ROUND);
        if (end == SeqEnd.ARROW) {
            double bl = 9.0;
            double bw = 4.2;
            Pt base = new Pt(tip.x() - dirX * bl, tip.y() - dirY * bl);
            Path.Builder b = Path.builder();
            b.moveTo(tip.x(), tip.y());
            b.lineTo(base.x() + px * bw, base.y() + py * bw);
            b.lineTo(base.x() - px * bw, base.y() - py * bw);
            b.close();
            nodes.add(new PathNode(b.build(), Fill.of(baseStroke.color(), baseStroke.opacity()), null));
        } else if (end == SeqEnd.OPEN) {
            double bl = 9.0;
            double bw = 4.5;
            Pt base = new Pt(tip.x() - dirX * bl, tip.y() - dirY * bl);
            Path.Builder b = Path.builder();
            b.moveTo(base.x() + px * bw, base.y() + py * bw);
            b.lineTo(tip.x(), tip.y());
            b.lineTo(base.x() - px * bw, base.y() - py * bw);
            nodes.add(new PathNode(b.build(), null, markerStroke));
        } else { // CROSS
            Pt c = new Pt(tip.x() - dirX * 5.0, tip.y() - dirY * 5.0);
            double arm = 4.5;
            double inv = 1.0 / Math.sqrt(2.0);
            double ax = (dirX + px) * inv * arm;
            double ay = (dirY + py) * inv * arm;
            double bx = (dirX - px) * inv * arm;
            double by = (dirY - py) * inv * arm;
            Path.Builder b = Path.builder();
            b.moveTo(c.x() - ax, c.y() - ay).lineTo(c.x() + ax, c.y() + ay);
            b.moveTo(c.x() - bx, c.y() - by).lineTo(c.x() + bx, c.y() + by);
            nodes.add(new PathNode(b.build(), null, markerStroke));
        }
        return nodes;
    }

    private SceneNode renderNote(NoteRender nr) {
        List<SceneNode> items = new ArrayList<>();
        Fill fill = Fill.of(palette.noteFill());
        Stroke stroke = new Stroke(palette.noteStroke(), 1.0, 1.2, List.of(), LineCap.ROUND, LineJoin.ROUND);
        items.add(RectNode.rounded(nr.box.x(), nr.box.y(), nr.box.width(), nr.box.height(), 4.0, fill, stroke));
        items.add(TextNode.fromBlock(nr.box.centerX(), nr.textTop, Anchor.MIDDLE, nr.block, noteFont, fontFamily,
                Fill.of(palette.text())));
        return Group.identified(items);
    }

    private SceneNode renderParticipant(PartLayout p, double rowTop, double rowHeight) {
        return renderParticipantTop(p, rowTop + (rowHeight - p.headerH) / 2.0);
    }

    private SceneNode renderCreatedParticipant(PartLayout p) {
        return renderParticipantTop(p, p.createCenterY - p.headerH / 2.0);
    }

    private SceneNode renderParticipantTop(PartLayout p, double top) {
        List<SceneNode> items = new ArrayList<>();
        double cx = p.centerX;
        Stroke actorStroke = new Stroke(palette.actorStroke(), 1.0, 1.5, List.of(), LineCap.ROUND, LineJoin.ROUND);
        Fill actorFill = Fill.of(palette.actorFill());
        Fill textFill = Fill.of(palette.text());
        if (!p.actor) {
            double x = cx - p.boxW / 2.0;
            double y = top;
            items.add(RectNode.rounded(x, y, p.boxW, p.boxH, 4.0, actorFill, actorStroke));
            items.add(TextNode.fromBlock(cx, y + (p.boxH - p.nameBlock.height()) / 2.0, Anchor.MIDDLE,
                    p.nameBlock, baseFont, fontFamily, textFill));
        } else {
            double iconTop = top;
            items.add(new EllipseNode(cx, iconTop + 5.0, 5.0, 5.0, actorFill, actorStroke));
            Path body = Path.builder().moveTo(cx, iconTop + 10.0).lineTo(cx, iconTop + 20.0).build();
            items.add(new PathNode(body, null, actorStroke));
            Path arms = Path.builder().moveTo(cx - 8.0, iconTop + 14.0).lineTo(cx + 8.0, iconTop + 14.0).build();
            items.add(new PathNode(arms, null, actorStroke));
            Path legs = Path.builder().moveTo(cx, iconTop + 20.0).lineTo(cx - 7.0, iconTop + 30.0)
                    .moveTo(cx, iconTop + 20.0).lineTo(cx + 7.0, iconTop + 30.0).build();
            items.add(new PathNode(legs, null, actorStroke));
            items.add(TextNode.fromBlock(cx, iconTop + 34.0, Anchor.MIDDLE, p.nameBlock, baseFont, fontFamily,
                    textFill));
        }
        return Group.identified(items);
    }

    private static boolean hasText(TextBlock block) {
        for (String line : block.lines()) {
            if (!line.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    // ---- data classes ----

    private static final class PartLayout {
        Participant participant;
        List<String> nameLines;
        TextBlock nameBlock;
        boolean actor;
        double headerW;
        double headerH;
        double boxW;
        double boxH;
        double actorW;
        double actorH;
        double centerX;
        boolean created;
        boolean destroyed;
        double createCenterY;
        double destroyY;
    }

    private static final class RectRender {
        SeqRect rect;
        double left;
        double right;
        double top;
        double bottom;
    }

    private static final class BoxRender {
        SeqBox box;
        double left;
        double right;
        TextBlock titleBlock;
    }

    private static final class MessageRender {
        SeqMessage message;
        boolean self;
        TextBlock block;
        double y;
        double loopTop;
        double loopBottom;
        double labelX;
        double labelTop;
    }

    private static final class NoteRender {
        SeqNote note;
        TextBlock block;
        Rect box;
        double textTop;
    }

    private static final class FrameRender {
        SeqBlock block;
        double left;
        double right;
        double top;
        double bottom;
        TextBlock headerBlock;
        double headerTop;
        double headerLeft;
        final List<SeparatorRender> separators = new ArrayList<>();
    }

    private static final class SeparatorRender {
        double y;
        TextBlock textBlock;
        double textTop;
    }

    private static final class ActivationRecord {
        int participant;
        int depth;
        double startY;
        double endY;
    }
}
