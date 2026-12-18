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
package io.github.naofum.mermaid4j.internal.ascii;

import io.github.naofum.mermaid4j.AsciiCharset;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.ascii.TextCanvas.LineStyle;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.sequence.NotePlacement;
import io.github.naofum.mermaid4j.internal.sequence.Participant;
import io.github.naofum.mermaid4j.internal.sequence.SeqActivation;
import io.github.naofum.mermaid4j.internal.sequence.SeqBlock;
import io.github.naofum.mermaid4j.internal.sequence.SeqBox;
import io.github.naofum.mermaid4j.internal.sequence.SeqBranch;
import io.github.naofum.mermaid4j.internal.sequence.SeqDestroy;
import io.github.naofum.mermaid4j.internal.sequence.SeqEnd;
import io.github.naofum.mermaid4j.internal.sequence.SeqEvent;
import io.github.naofum.mermaid4j.internal.sequence.SeqMessage;
import io.github.naofum.mermaid4j.internal.sequence.SeqNote;
import io.github.naofum.mermaid4j.internal.sequence.SeqRect;
import io.github.naofum.mermaid4j.internal.sequence.SequenceModel;
import io.github.naofum.mermaid4j.internal.text.LabelNormalizer;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * sequenceDiagram を等幅セル上に描画する。
 */
public final class SequenceAsciiLayout {

    private static final int MESSAGE_MARGIN = 4;

    private final SequenceModel model;
    private final String title;
    private final AsciiCharset charset;
    private final RenderContext ctx;
    private final List<RenderWarning> warnings;

    private final int n;
    private final List<List<String>> nameLines = new ArrayList<>();
    private final int[] boxW;
    private final Map<SeqMessage, List<String>> messageLines = new IdentityHashMap<>();
    private final Map<SeqNote, List<String>> noteLines = new IdentityHashMap<>();
    private final Map<SeqBlock, List<String>> blockHeaderLines = new IdentityHashMap<>();
    private final Map<SeqBranch, List<String>> branchSepLines = new IdentityHashMap<>();
    private final Map<SeqBox, String> boxTitles = new IdentityHashMap<>();
    private final int[] gap;
    private final int[] centers;
    private final Map<SeqNote, int[]> noteGeom = new IdentityHashMap<>();
    private final Map<SeqBlock, int[]> blockFrames = new IdentityHashMap<>();
    private final Map<SeqBox, int[]> boxFrames = new IdentityHashMap<>();
    private final List<String> titleLines;

    private int maxBlockDepth = -1;
    private int shiftX;
    private int finalWidth;
    private int diagramTop;

    private SequenceAsciiLayout(SequenceModel model, String title, AsciiCharset charset, RenderContext ctx) {
        this.model = model;
        this.title = title;
        this.charset = charset;
        this.ctx = ctx;
        this.warnings = ctx.warnings();
        this.n = model.participants().size();
        this.boxW = new int[n];
        this.gap = new int[Math.max(0, n - 1)];
        this.centers = new int[n];
        this.createBoxY = new int[n];
        this.destroyRow = new int[n];
        java.util.Arrays.fill(createBoxY, -1);
        java.util.Arrays.fill(destroyRow, -1);
        for (int i = 0; i < n; i++) {
            activeStacks.add(new ArrayDeque<>());
        }
        this.titleLines = title == null ? List.of() : normalizeLabel(title, 0, 0);
    }

    public static String render(SequenceModel model, String title, AsciiCharset charset, RenderContext ctx) {
        return new SequenceAsciiLayout(model, title, charset, ctx).run();
    }

    private String run() {
        prepareLabels();
        layoutColumns();
        computeBoundsAndShift();
        return draw();
    }

    // ---- labels ----

    private List<String> normalizeLabel(String raw, int line, int column) {
        return LabelNormalizer.normalize(raw, line, column, warnings, null, null, 0, false);
    }

    private void prepareLabels() {
        for (Participant p : model.participants()) {
            ctx.checkDeadline();
            nameLines.add(normalizeLabel(p.displayName(), p.line(), p.column()));
        }
        prepareEventLabels(model.events());
        for (SeqBox box : model.boxes()) {
            ctx.checkDeadline();
            List<String> lines = normalizeLabel(box.title(), box.line(), box.column());
            boxTitles.put(box, String.join(" ", lines));
        }
    }

    private void prepareEventLabels(List<SeqEvent> events) {
        for (SeqEvent ev : events) {
            ctx.checkDeadline();
            if (ev instanceof SeqMessage m) {
                List<String> lines = normalizeLabel(m.label(), m.line(), m.column());
                if (m.sequenceNumber() != null) {
                    List<String> withNumber = new ArrayList<>(lines);
                    String first = withNumber.get(0);
                    withNumber.set(0, first.isEmpty() ? m.sequenceNumber() + "." : m.sequenceNumber() + ". " + first);
                    lines = withNumber;
                }
                messageLines.put(m, lines);
            } else if (ev instanceof SeqNote note) {
                noteLines.put(note, normalizeLabel(note.label(), note.line(), note.column()));
            } else if (ev instanceof SeqBlock block) {
                String header = block.kind().keyword()
                        + (block.label().isEmpty() ? "" : " " + block.label());
                blockHeaderLines.put(block, normalizeLabel(header, block.line(), block.column()));
                List<SeqBranch> branches = block.branches();
                for (int bi = 0; bi < branches.size(); bi++) {
                    SeqBranch br = branches.get(bi);
                    if (bi > 0) {
                        String kw = block.kind().separatorKeyword();
                        String sep = (kw == null ? "" : kw) + (br.label().isEmpty() ? "" : " " + br.label());
                        branchSepLines.put(br, normalizeLabel(sep, block.line(), block.column()));
                    }
                    prepareEventLabels(br.events());
                }
            } else if (ev instanceof SeqRect rect) {
                prepareEventLabels(rect.events());
            }
        }
    }

    private static int maxWidth(List<String> lines) {
        int w = 0;
        for (String line : lines) {
            w = Math.max(w, DisplayWidth.of(line));
        }
        return w;
    }

    // ---- horizontal layout ----

    private void layoutColumns() {
        for (int i = 0; i < n; i++) {
            int w = Math.max(0, maxWidth(nameLines.get(i))) + 4;
            if ((w & 1) == 0) {
                w++;
            }
            boxW[i] = Math.max(5, w);
        }
        for (int i = 0; i + 1 < n; i++) {
            gap[i] = boxW[i] / 2 + boxW[i + 1] / 2 + 4;
        }
        for (int pass = 0; pass < 12; pass++) {
            computeCenters();
            boolean changed = relaxGaps(model.events());
            if (!changed) {
                break;
            }
        }
        computeCenters();
        maxBlockDepth = computeBlockDepth(model.events(), 0) - 1;
        layoutNoteGeometry(model.events());
        layoutFrames(model.events(), 0);
    }

    private void computeCenters() {
        centers[0] = 0;
        for (int i = 0; i + 1 < n; i++) {
            centers[i + 1] = centers[i] + gap[i];
        }
    }

    private boolean relaxGaps(List<SeqEvent> events) {
        boolean changed = false;
        for (SeqEvent ev : events) {
            if (ev instanceof SeqMessage m) {
                List<String> lines = messageLines.get(m);
                int maxW = maxWidth(lines);
                if (m.fromIndex() == m.toIndex()) {
                    int i = m.fromIndex();
                    if (i + 1 < n && maxW > 0) {
                        int need = maxW + 6;
                        if (gap[i] < need) {
                            gap[i] = need;
                            changed = true;
                        }
                    }
                } else {
                    int lo = Math.min(m.fromIndex(), m.toIndex());
                    int hi = Math.max(m.fromIndex(), m.toIndex());
                    int need = Math.max(5, maxW + MESSAGE_MARGIN);
                    changed |= growSpan(lo, hi, need);
                }
            } else if (ev instanceof SeqNote note) {
                List<String> lines = noteLines.get(note);
                int boxWidth = maxWidth(lines) + 4;
                List<Integer> ids = note.participantIndices();
                if (note.placement() == NotePlacement.LEFT_OF) {
                    int i = ids.get(0);
                    if (i > 0) {
                        int need = boxWidth + 3;
                        if (gap[i - 1] < need) {
                            gap[i - 1] = need;
                            changed = true;
                        }
                    }
                } else if (note.placement() == NotePlacement.RIGHT_OF) {
                    int i = ids.get(0);
                    if (i + 1 < n) {
                        int need = boxWidth + 3;
                        if (gap[i] < need) {
                            gap[i] = need;
                            changed = true;
                        }
                    }
                } else {
                    int lo = ids.stream().min(Integer::compareTo).orElse(0);
                    int hi = ids.stream().max(Integer::compareTo).orElse(0);
                    int span = centers[hi] - centers[lo];
                    int width = Math.max(boxWidth, span + 4);
                    int extra = width - span;
                    if (lo > 0) {
                        int gapNeed = (extra + 1) / 2 + 2;
                        if (gap[lo - 1] < gapNeed) {
                            gap[lo - 1] = gapNeed;
                            changed = true;
                        }
                    }
                    if (hi + 1 < n) {
                        int gapNeed = extra / 2 + 2;
                        if (gap[hi] < gapNeed) {
                            gap[hi] = gapNeed;
                            changed = true;
                        }
                    }
                }
            } else if (ev instanceof SeqBlock block) {
                for (SeqBranch br : block.branches()) {
                    changed |= relaxGaps(br.events());
                }
            } else if (ev instanceof SeqRect rect) {
                changed |= relaxGaps(rect.events());
            }
        }
        return changed;
    }

    private boolean growSpan(int lo, int hi, int need) {
        int span = centers[hi] - centers[lo];
        if (span >= need) {
            return false;
        }
        int count = hi - lo;
        int deficit = need - span;
        int each = deficit / count;
        int extra = deficit % count;
        for (int i = 0; i < count; i++) {
            gap[lo + i] += each + (i < extra ? 1 : 0);
        }
        return true;
    }

    private int computeBlockDepth(List<SeqEvent> events, int depth) {
        int max = depth;
        for (SeqEvent ev : events) {
            if (ev instanceof SeqBlock block) {
                max = Math.max(max, depth);
                for (SeqBranch br : block.branches()) {
                    max = Math.max(max, computeBlockDepth(br.events(), depth + 1));
                }
            } else if (ev instanceof SeqRect rect) {
                max = Math.max(max, computeBlockDepth(rect.events(), depth));
            }
        }
        return max;
    }

    private int[] noteRectLocal(SeqNote note) {
        List<String> lines = noteLines.get(note);
        int width = maxWidth(lines) + 4;
        List<Integer> ids = note.participantIndices();
        int x;
        if (note.placement() == NotePlacement.LEFT_OF) {
            int i = ids.get(0);
            x = centers[i] - width - 1;
        } else if (note.placement() == NotePlacement.RIGHT_OF) {
            int i = ids.get(0);
            x = centers[i] + 2;
        } else if (ids.size() == 1) {
            int i = ids.get(0);
            x = centers[i] - width / 2;
        } else {
            int lo = ids.stream().min(Integer::compareTo).orElse(0);
            int hi = ids.stream().max(Integer::compareTo).orElse(0);
            int span = centers[hi] - centers[lo];
            width = Math.max(width, span + 4);
            x = centers[lo] - (width - span) / 2;
        }
        return new int[] {x, width};
    }

    private void layoutNoteGeometry(List<SeqEvent> events) {
        for (SeqEvent ev : events) {
            if (ev instanceof SeqNote note) {
                noteGeom.put(note, noteRectLocal(note));
            } else if (ev instanceof SeqBlock block) {
                for (SeqBranch br : block.branches()) {
                    layoutNoteGeometry(br.events());
                }
            } else if (ev instanceof SeqRect rect) {
                layoutNoteGeometry(rect.events());
            }
        }
    }

    private record FrameBounds(int left, int right) {
    }

    private void layoutFrames(List<SeqEvent> events, int depth) {
        for (SeqEvent ev : events) {
            if (ev instanceof SeqBlock block) {
                // 子ブロックの枠を先に計算し、親の枠が子を内包するよう広げる
                for (SeqBranch br : block.branches()) {
                    layoutFrames(br.events(), depth + 1);
                }
                FrameBounds b = blockFrameBounds(block, depth, events);
                blockFrames.put(block, new int[] {b.left, b.right});
            } else if (ev instanceof SeqRect rect) {
                layoutFrames(rect.events(), depth);
            }
        }
    }

    private FrameBounds blockFrameBounds(SeqBlock block, int depth, List<SeqEvent> siblings) {
        int baseLeft = Integer.MAX_VALUE;
        int baseRight = Integer.MIN_VALUE;
        for (int i = 0; i < n; i++) {
            baseLeft = Math.min(baseLeft, centers[i] - boxW[i] / 2);
            baseRight = Math.max(baseRight, centers[i] + boxW[i] / 2);
        }
        int margin = 2 + 2 * Math.max(0, maxBlockDepth - depth);
        int left = baseLeft - margin;
        int right = baseRight + margin;
        int maxText = maxWidth(blockHeaderLines.get(block));
        for (SeqBranch br : block.branches()) {
            List<String> sep = branchSepLines.get(br);
            if (sep != null) {
                maxText = Math.max(maxText, maxWidth(sep));
            }
        }
        right = Math.max(right, left + maxText + 4);
        for (SeqBranch br : block.branches()) {
            for (SeqEvent child : br.events()) {
                if (child instanceof SeqBlock cb) {
                    int[] childBounds = blockFrames.get(cb);
                    if (childBounds != null) {
                        left = Math.min(left, childBounds[0] - 2);
                        right = Math.max(right, childBounds[1] + 2);
                    }
                } else if (child instanceof SeqRect rect) {
                    FrameBounds rb = rectChildBounds(rect, depth);
                    left = Math.min(left, rb.left);
                    right = Math.max(right, rb.right);
                }
            }
        }
        return new FrameBounds(left, right);
    }

    private FrameBounds rectChildBounds(SeqRect rect, int depth) {
        int left = Integer.MAX_VALUE;
        int right = Integer.MIN_VALUE;
        for (SeqEvent ev : rect.events()) {
            if (ev instanceof SeqBlock cb) {
                int[] b = blockFrames.get(cb);
                if (b != null) {
                    left = Math.min(left, b[0] - 2);
                    right = Math.max(right, b[1] + 2);
                }
            } else if (ev instanceof SeqRect nested) {
                FrameBounds b = rectChildBounds(nested, depth);
                left = Math.min(left, b.left);
                right = Math.max(right, b.right);
            }
        }
        if (left == Integer.MAX_VALUE) {
            return new FrameBounds(Integer.MAX_VALUE, Integer.MIN_VALUE);
        }
        return new FrameBounds(left, right);
    }

    // ---- bounds ----

    private void computeBoundsAndShift() {
        int baseLeft = Integer.MAX_VALUE;
        int baseRight = Integer.MIN_VALUE;
        for (int i = 0; i < n; i++) {
            baseLeft = Math.min(baseLeft, centers[i] - boxW[i] / 2);
            baseRight = Math.max(baseRight, centers[i] + boxW[i] / 2);
        }
        int minX = baseLeft;
        int maxX = baseRight;
        for (int[] frame : blockFrames.values()) {
            minX = Math.min(minX, frame[0]);
            maxX = Math.max(maxX, frame[1]);
        }
        // 参加者グループ（box）の枠
        boolean hasBoxes = !model.boxes().isEmpty();
        int outerMargin = maxBlockDepth >= 0 ? 2 + 2 * maxBlockDepth : 0;
        for (SeqBox box : model.boxes()) {
            int groupLeft = Integer.MAX_VALUE;
            int groupRight = Integer.MIN_VALUE;
            int minIdx = Integer.MAX_VALUE;
            int maxIdx = Integer.MIN_VALUE;
            for (int idx : box.participantIndices()) {
                groupLeft = Math.min(groupLeft, centers[idx] - boxW[idx] / 2);
                groupRight = Math.max(groupRight, centers[idx] + boxW[idx] / 2);
                minIdx = Math.min(minIdx, idx);
                maxIdx = Math.max(maxIdx, idx);
            }
            int left = minIdx == 0 ? baseLeft - outerMargin - 2 : groupLeft - 2;
            int right = maxIdx == n - 1 ? baseRight + outerMargin + 2 : groupRight + 2;
            String titleText = boxTitles.getOrDefault(box, "");
            right = Math.max(right, left + DisplayWidth.of(titleText) + 4);
            boxFrames.put(box, new int[] {left, right});
            minX = Math.min(minX, left);
            maxX = Math.max(maxX, right);
        }
        for (Map.Entry<SeqNote, int[]> e : noteGeom.entrySet()) {
            minX = Math.min(minX, e.getValue()[0]);
            maxX = Math.max(maxX, e.getValue()[0] + e.getValue()[1] - 1);
        }
        // エッジのラベル（自己メッセージは右へ伸びる）
        for (SeqEvent ev : model.events()) {
            // 再帰走査のため下のメソッドで別途処理する
        }
        int[] extra = messageHorizontalExtents(model.events());
        minX = Math.min(minX, extra[0]);
        maxX = Math.max(maxX, extra[1]);
        int contentWidth = maxX - minX + 1;
        int titleMax = maxWidth(titleLines);
        int extraLeft = titleMax > contentWidth ? (titleMax - contentWidth) / 2 : 0;
        shiftX = -minX + extraLeft;
        finalWidth = Math.max(contentWidth, titleMax);
        diagramTop = titleLines.isEmpty() ? 0 : titleLines.size() + 1;
    }

    private int[] messageHorizontalExtents(List<SeqEvent> events) {
        int[] bounds = {Integer.MAX_VALUE, Integer.MIN_VALUE};
        for (SeqEvent ev : events) {
            if (ev instanceof SeqMessage m) {
                List<String> lines = messageLines.get(m);
                for (String line : lines) {
                    int w = DisplayWidth.of(line);
                    if (m.fromIndex() == m.toIndex()) {
                        int x = centers[m.fromIndex()] + 5;
                        bounds[0] = Math.min(bounds[0], x);
                        bounds[1] = Math.max(bounds[1], x + Math.max(1, w) - 1);
                    } else {
                        int x = centeredX(centers[m.fromIndex()], centers[m.toIndex()], w);
                        bounds[0] = Math.min(bounds[0], x);
                        bounds[1] = Math.max(bounds[1], x + Math.max(1, w) - 1);
                    }
                }
            } else if (ev instanceof SeqBlock block) {
                for (SeqBranch br : block.branches()) {
                    int[] child = messageHorizontalExtents(br.events());
                    bounds[0] = Math.min(bounds[0], child[0]);
                    bounds[1] = Math.max(bounds[1], child[1]);
                }
            } else if (ev instanceof SeqRect rect) {
                int[] child = messageHorizontalExtents(rect.events());
                bounds[0] = Math.min(bounds[0], child[0]);
                bounds[1] = Math.max(bounds[1], child[1]);
            }
        }
        return bounds;
    }

    private static int centeredX(int a, int b, int width) {
        return Math.floorDiv(a + b, 2) - width / 2;
    }

    // ---- vertical layout and drawing ----

    private static final class MessagePlan {
        SeqMessage message;
        List<String> lines;
        boolean self;
        int labelTop;
        int arrowRow;
        int loopTop;
        int loopMid;
        int loopBottom;
    }

    private static final class NotePlan {
        SeqNote note;
        List<String> lines;
        int x;
        int y;
        int w;
        int h;
    }

    private static final class SepPlan {
        int row;
        List<String> lines;
    }

    private static final class BlockPlan {
        SeqBlock block;
        int left;
        int right;
        int top;
        int bottom;
        List<String> headerLines;
        List<SepPlan> separators = new ArrayList<>();
    }

    private record ActivationSpan(int index, int start, int end) {
    }

    private final List<MessagePlan> messagePlans = new ArrayList<>();
    private final List<NotePlan> notePlans = new ArrayList<>();
    private final List<BlockPlan> blockPlans = new ArrayList<>();
    private final List<ActivationSpan> activationSpans = new ArrayList<>();
    private final List<Deque<Integer>> activeStacks = new ArrayList<>();
    private final int[] createBoxY;
    private final int[] destroyRow;

    private int curY;
    private int topPad;
    private int headerRows;
    private int footerTop;
    private int footerBottom;

    private String draw() {
        topPad = model.boxes().isEmpty() ? 0 : 1;
        headerRows = 0;
        for (int i = 0; i < n; i++) {
            Participant p = model.participants().get(i);
            if (!p.created()) {
                headerRows = Math.max(headerRows, nameLines.get(i).size() + 2);
            }
        }
        curY = topPad + headerRows + (headerRows > 0 ? 1 : 0);
        layoutEvents(model.events(), 0);
        footerTop = curY;
        footerBottom = footerTop - 1;
        for (int i = 0; i < n; i++) {
            if (destroyRow[i] < 0) {
                footerBottom = Math.max(footerBottom, footerTop + nameLines.get(i).size() + 2 - 1);
            }
        }
        int bodyBottom = Math.max(footerBottom, footerTop);
        int boxFrameBottom = -1;
        if (!model.boxes().isEmpty()) {
            boxFrameBottom = bodyBottom + 1;
            bodyBottom = boxFrameBottom;
        }
        TextCanvas canvas = new TextCanvas(charset);
        drawBoxFrames(canvas, boxFrameBottom);
        drawBlockFrames(canvas);
        drawLifelines(canvas);
        drawHeaderAndFooterBoxes(canvas);
        drawCreateBoxes(canvas);
        drawMessages(canvas);
        drawNotes(canvas);
        drawBlockLabels(canvas);
        drawDestroyMarks(canvas);
        drawTitle(canvas);
        return canvas.render();
    }

    private void layoutEvents(List<SeqEvent> events, int depth) {
        for (SeqEvent ev : events) {
            ctx.checkDeadline();
            if (ev instanceof SeqMessage m) {
                layoutMessage(m);
            } else if (ev instanceof SeqNote note) {
                layoutNote(note);
            } else if (ev instanceof SeqActivation act) {
                if (act.activate()) {
                    activate(act.participantIndex(), curY);
                } else {
                    deactivate(act.participantIndex(), curY, act.line(), act.column());
                }
            } else if (ev instanceof SeqBlock block) {
                layoutBlock(block, depth);
            } else if (ev instanceof SeqRect rect) {
                layoutEvents(rect.events(), depth);
            } else if (ev instanceof SeqDestroy destroy) {
                layoutDestroy(destroy);
            }
        }
    }

    private void layoutMessage(SeqMessage m) {
        List<String> lines = messageLines.get(m);
        MessagePlan plan = new MessagePlan();
        plan.message = m;
        plan.lines = lines;
        if (m.fromIndex() == m.toIndex()) {
            plan.self = true;
            plan.labelTop = curY;
            plan.loopTop = curY + lines.size();
            plan.loopMid = plan.loopTop + 1;
            plan.loopBottom = plan.loopTop + 2;
            int mid = plan.loopMid;
            if (m.activation() == '-') {
                deactivate(m.fromIndex(), mid, m.line(), m.column());
            } else if (m.activation() == '+') {
                activate(m.toIndex(), mid);
            }
            messagePlans.add(plan);
            curY = plan.loopBottom + 2;
            return;
        }
        plan.self = false;
        plan.labelTop = curY;
        plan.arrowRow = curY + lines.size();
        if (m.activation() == '-') {
            deactivate(m.fromIndex(), plan.arrowRow, m.line(), m.column());
        } else if (m.activation() == '+') {
            activate(m.toIndex(), plan.arrowRow);
        }
        messagePlans.add(plan);
        if (m.createsTarget()) {
            createBoxY[m.toIndex()] = plan.arrowRow + 1;
            int boxH = nameLines.get(m.toIndex()).size() + 2;
            curY = plan.arrowRow + 1 + boxH + 1;
        } else {
            curY = plan.arrowRow + 2;
        }
    }

    private void layoutNote(SeqNote note) {
        List<String> lines = noteLines.get(note);
        int[] geom = noteGeom.get(note);
        NotePlan plan = new NotePlan();
        plan.note = note;
        plan.lines = lines;
        plan.x = geom[0];
        plan.w = geom[1];
        plan.y = curY;
        plan.h = lines.size() + 2;
        notePlans.add(plan);
        curY = plan.y + plan.h + 1;
    }

    private void layoutDestroy(SeqDestroy destroy) {
        int idx = destroy.participantIndex();
        int y = curY;
        if (createBoxY[idx] >= 0) {
            int boxBottom = createBoxY[idx] + nameLines.get(idx).size() + 2 - 1;
            y = Math.max(y, boxBottom + 2);
        }
        destroyRow[idx] = y;
        while (!activeStacks.get(idx).isEmpty()) {
            int start = activeStacks.get(idx).removeLast();
            activationSpans.add(new ActivationSpan(idx, start, y));
        }
        curY = y + 2;
    }

    private void layoutBlock(SeqBlock block, int depth) {
        int[] frame = blockFrames.get(block);
        BlockPlan plan = new BlockPlan();
        plan.block = block;
        plan.left = frame[0];
        plan.right = frame[1];
        plan.headerLines = blockHeaderLines.get(block);
        plan.top = curY;
        int y = curY + plan.headerLines.size();
        List<SeqBranch> branches = block.branches();
        for (int bi = 0; bi < branches.size(); bi++) {
            SeqBranch br = branches.get(bi);
            if (bi > 0) {
                List<String> sepLines = branchSepLines.get(br);
                SepPlan sep = new SepPlan();
                sep.row = y;
                sep.lines = sepLines;
                plan.separators.add(sep);
                y += sepLines.size();
            }
            curY = y;
            layoutEvents(br.events(), depth + 1);
            y = curY;
        }
        int bottom = Math.max(y, plan.top + 2);
        plan.bottom = bottom;
        blockPlans.add(plan);
        curY = bottom + 2;
    }

    private void activate(int idx, int row) {
        activeStacks.get(idx).addLast(row);
    }

    private void deactivate(int idx, int row, int line, int column) {
        Deque<Integer> stack = activeStacks.get(idx);
        if (stack.isEmpty()) {
            warnings.add(new RenderWarning(WarningCodes.ACTIVATION_IGNORED, line, column,
                    "Deactivate ignored because participant is not active: "
                            + model.participant(idx).id()));
            return;
        }
        int start = stack.removeLast();
        activationSpans.add(new ActivationSpan(idx, start, row));
    }

    // ---- drawing ----

    private int x(int localX) {
        return localX + shiftX;
    }

    private int y(int localY) {
        return localY + diagramTop;
    }

    private void drawBoxFrames(TextCanvas canvas, int bottomRow) {
        if (model.boxes().isEmpty()) {
            return;
        }
        for (SeqBox box : model.boxes()) {
            int[] frame = boxFrames.get(box);
            int left = x(frame[0]);
            int right = x(frame[1]);
            canvas.drawBox(left, y(0), right - left + 1, bottomRow + 1, LineStyle.SOLID);
            String titleText = boxTitles.getOrDefault(box, "");
            if (!titleText.isEmpty()) {
                canvas.put(left + 2, y(0), " " + titleText + " ");
            }
        }
    }

    private void drawBlockFrames(TextCanvas canvas) {
        List<BlockPlan> plans = new ArrayList<>(blockPlans);
        plans.sort((a, b) -> Integer.compare(a.top, b.top));
        for (BlockPlan plan : plans) {
            int left = x(plan.left);
            int right = x(plan.right);
            int top = y(plan.top);
            int bottom = y(plan.bottom);
            canvas.drawBox(left, top, right - left + 1, bottom - top + 1, LineStyle.SOLID);
            for (SepPlan sep : plan.separators) {
                canvas.hline(left, right, y(sep.row), LineStyle.SOLID);
            }
        }
    }

    private void drawLifelines(TextCanvas canvas) {
        for (int i = 0; i < n; i++) {
            Participant p = model.participants().get(i);
            int col = x(centers[i]);
            int start;
            if (p.created()) {
                if (createBoxY[i] < 0) {
                    continue;
                }
                int boxH = nameLines.get(i).size() + 2;
                start = createBoxY[i] + boxH;
            } else {
                start = topPad + headerRows;
            }
            int end;
            if (destroyRow[i] >= 0) {
                end = destroyRow[i] - 1;
            } else {
                end = footerTop - 1;
            }
            if (start <= end) {
                canvas.vline(col, y(start), y(end), LineStyle.SOLID);
            }
        }
        for (ActivationSpan span : activationSpans) {
            Participant p = model.participants().get(span.index);
            int lifeStart;
            if (p.created()) {
                if (createBoxY[span.index] < 0) {
                    continue;
                }
                lifeStart = createBoxY[span.index] + nameLines.get(span.index).size() + 2;
            } else {
                lifeStart = topPad + headerRows;
            }
            int lifeEnd = destroyRow[span.index] >= 0 ? destroyRow[span.index] - 1 : footerTop - 1;
            int start = Math.max(span.start, lifeStart);
            int end = Math.min(span.end - 1, lifeEnd);
            if (start <= end) {
                canvas.vline(x(centers[span.index]), y(start), y(end), LineStyle.THICK);
            }
        }
    }

    private void drawHeaderAndFooterBoxes(TextCanvas canvas) {
        for (int i = 0; i < n; i++) {
            Participant p = model.participants().get(i);
            if (!p.created()) {
                drawParticipantBox(canvas, i, topPad + headerRows - (nameLines.get(i).size() + 2), true);
            }
            if (destroyRow[i] < 0) {
                drawParticipantBox(canvas, i, footerTop, false);
            }
        }
    }

    private void drawCreateBoxes(TextCanvas canvas) {
        for (int i = 0; i < n; i++) {
            if (createBoxY[i] >= 0) {
                drawParticipantBox(canvas, i, createBoxY[i], true);
            }
        }
    }

    private void drawParticipantBox(TextCanvas canvas, int idx, int row, boolean topBox) {
        int w = boxW[idx];
        int h = nameLines.get(idx).size() + 2;
        int left = x(centers[idx] - w / 2);
        int top = y(row);
        canvas.clearRect(left, top, w, h);
        canvas.drawBox(left, top, w, h, LineStyle.SOLID);
        List<String> lines = nameLines.get(idx);
        for (int li = 0; li < lines.size(); li++) {
            String line = lines.get(li);
            if (line.isEmpty()) {
                continue;
            }
            int lw = DisplayWidth.of(line);
            canvas.put(left + (w - lw) / 2, top + 1 + li, line);
        }
        int borderRow = topBox ? top + h - 1 : top;
        canvas.addLine(x(centers[idx]), borderRow, topBox ? TextCanvas.D : TextCanvas.U, LineStyle.SOLID);
    }

    private void drawMessages(TextCanvas canvas) {
        for (MessagePlan plan : messagePlans) {
            SeqMessage m = plan.message;
            if (plan.self) {
                drawSelfMessage(canvas, plan);
            } else {
                drawMessage(canvas, plan);
            }
        }
    }

    private void drawMessage(TextCanvas canvas, MessagePlan plan) {
        SeqMessage m = plan.message;
        int s = x(centers[m.fromIndex()]);
        int t = x(centers[m.toIndex()]);
        int dir = t > s ? 1 : -1;
        // ラベル
        for (int li = 0; li < plan.lines.size(); li++) {
            String line = plan.lines.get(li);
            if (line.isEmpty()) {
                continue;
            }
            int lw = DisplayWidth.of(line);
            int lx = centeredX(s, t, lw);
            canvas.put(lx, y(plan.labelTop + li), line);
        }
        LineStyle style = m.arrow().dotted() ? LineStyle.DOTTED : LineStyle.SOLID;
        int row = y(plan.arrowRow);
        canvas.addLine(s, row, dir > 0 ? TextCanvas.R : TextCanvas.L, style);
        int startCell = s + dir;
        int endCell = t - dir;
        String startGlyph = arrowGlyph(m.arrow().start(), dir < 0);
        String endGlyph = arrowGlyph(m.arrow().end(), dir > 0);
        int lineStart = startCell;
        int lineEnd = endCell;
        if (startGlyph != null) {
            lineStart = startCell + dir;
        }
        if (endGlyph != null) {
            lineEnd = endCell - dir;
        }
        if (startGlyph != null) {
            canvas.putGlyph(startCell, row, startGlyph);
        }
        if (endGlyph != null) {
            canvas.putGlyph(endCell, row, endGlyph);
        }
        if (lineStart <= lineEnd && dir > 0 || lineStart >= lineEnd && dir < 0) {
            canvas.hline(lineStart, lineEnd, row, style);
        }
    }

    private void drawSelfMessage(TextCanvas canvas, MessagePlan plan) {
        SeqMessage m = plan.message;
        int a = x(centers[m.fromIndex()]);
        int xRight = a + 3;
        for (int li = 0; li < plan.lines.size(); li++) {
            String line = plan.lines.get(li);
            if (!line.isEmpty()) {
                canvas.put(a + 5, y(plan.labelTop + li), line);
            }
        }
        LineStyle style = m.arrow().dotted() ? LineStyle.DOTTED : LineStyle.SOLID;
        int topRow = y(plan.loopTop);
        int midRow = y(plan.loopMid);
        int bottomRow = y(plan.loopBottom);
        canvas.addLine(a, topRow, TextCanvas.R, style);
        String startGlyph = arrowGlyph(m.arrow().start(), true);
        if (startGlyph != null) {
            canvas.putGlyph(a + 1, topRow, startGlyph);
            canvas.hline(a + 2, xRight, topRow, style);
        } else {
            canvas.hline(a + 1, xRight, topRow, style);
        }
        canvas.addLine(xRight, topRow, TextCanvas.D, style);
        canvas.vline(xRight, midRow, midRow, style);
        canvas.addLine(xRight, bottomRow, TextCanvas.U, style);
        String endGlyph = arrowGlyph(m.arrow().end(), false);
        if (endGlyph != null) {
            canvas.putGlyph(a + 1, bottomRow, endGlyph);
            canvas.hline(a + 2, xRight, bottomRow, style);
        } else {
            canvas.hline(a + 1, xRight, bottomRow, style);
        }
    }

    private String arrowGlyph(SeqEnd end, boolean right) {
        boolean ascii = charset == AsciiCharset.ASCII;
        return switch (end) {
            case NONE -> null;
            case ARROW -> right ? (ascii ? ">" : "▶") : (ascii ? "<" : "◀");
            case CROSS -> ascii ? "x" : "✕";
            case OPEN -> right ? ")" : "(";
        };
    }

    private void drawNotes(TextCanvas canvas) {
        for (NotePlan plan : notePlans) {
            int left = x(plan.x);
            int top = y(plan.y);
            canvas.clearRect(left, top, plan.w, plan.h);
            canvas.drawBox(left, top, plan.w, plan.h, LineStyle.SOLID);
            for (int li = 0; li < plan.lines.size(); li++) {
                String line = plan.lines.get(li);
                if (!line.isEmpty()) {
                    canvas.put(left + 2, top + 1 + li, line);
                }
            }
        }
    }

    private void drawBlockLabels(TextCanvas canvas) {
        List<BlockPlan> plans = new ArrayList<>(blockPlans);
        plans.sort((a, b) -> Integer.compare(b.top, a.top));
        for (BlockPlan plan : plans) {
            int left = x(plan.left);
            int top = y(plan.top);
            for (int li = 0; li < plan.headerLines.size(); li++) {
                String line = plan.headerLines.get(li);
                if (line.isEmpty()) {
                    continue;
                }
                if (li == 0) {
                    canvas.put(left + 2, top, " " + line + " ");
                } else {
                    canvas.put(left + 2, top + li, line);
                }
            }
            for (SepPlan sep : plan.separators) {
                int row = y(sep.row);
                for (int li = 0; li < sep.lines.size(); li++) {
                    String line = sep.lines.get(li);
                    if (line.isEmpty()) {
                        continue;
                    }
                    if (li == 0) {
                        canvas.put(left + 2, row, " " + line + " ");
                    } else {
                        canvas.put(left + 2, row + li, line);
                    }
                }
            }
        }
    }

    private void drawDestroyMarks(TextCanvas canvas) {
        String glyph = charset == AsciiCharset.ASCII ? "X" : "✕";
        for (int i = 0; i < n; i++) {
            if (destroyRow[i] >= 0) {
                canvas.putGlyph(x(centers[i]), y(destroyRow[i]), glyph);
            }
        }
    }

    private void drawTitle(TextCanvas canvas) {
        for (int i = 0; i < titleLines.size(); i++) {
            String line = titleLines.get(i);
            if (line.isEmpty()) {
                continue;
            }
            int lw = DisplayWidth.of(line);
            canvas.put((finalWidth - lw) / 2, i, line);
        }
    }
}
