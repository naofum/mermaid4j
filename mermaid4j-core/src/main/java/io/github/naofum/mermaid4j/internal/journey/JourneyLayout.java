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
package io.github.naofum.mermaid4j.internal.journey;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.EllipseNode;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.LineCap;
import io.github.naofum.mermaid4j.internal.scene.LineJoin;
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
import java.util.List;

/**
 * ユーザージャーニーのレイアウトとシーン構築。
 */
public final class JourneyLayout {

    private static final double MAX_ROW_WIDTH = 960.0;
    private static final double MIN_CONTENT_WIDTH = 240.0;
    private static final double CARD_MIN_WIDTH = 156.0;
    private static final double CARD_GAP_X = 16.0;
    private static final double CARD_GAP_Y = 12.0;
    private static final double CARD_PAD = 12.0;
    private static final double TITLE_WRAP = 160.0;
    private static final double ACTOR_WRAP = 160.0;
    private static final double SECTION_HEADER_PAD_X = 12.0;
    private static final double SECTION_HEADER_PAD_Y = 6.0;
    private static final double SECTION_HEADER_GAP = 8.0;
    private static final double SECTION_GAP = 18.0;
    private static final double SECTION_TITLE_WRAP = 360.0;
    private static final double STAGE_GAP = 8.0;
    private static final double DOT_RADIUS = 4.0;
    private static final double DOT_STEP = 14.0;
    private static final double DOTS_WIDTH = DOT_STEP * 4.0 + 2.0 * DOT_RADIUS;
    private static final Rgba[] SCORE_COLORS = {
            Rgba.fromHex("#e15759"), Rgba.fromHex("#f28e2b"), Rgba.fromHex("#edc948"),
            Rgba.fromHex("#8cd17d"), Rgba.fromHex("#59a14f")
    };

    private JourneyLayout() {
    }

    /**
     * ユーザージャーニーをレイアウトする。
     */
    public static DiagramLayout layout(JourneyModel model, RenderContext ctx) {
        return new Impl(model, ctx).run();
    }

    private static final class TaskLayout {
        JourneyTask task;
        TextBlock titleBlock;
        TextBlock actorBlock;
        double width;
        double height;
    }

    private static final class RowLayout {
        final List<TaskLayout> cards = new ArrayList<>();
        double width;
    }

    private static final class SectionLayout {
        JourneySection section;
        TextBlock headerBlock;
        double headerHeight;
        final List<RowLayout> rows = new ArrayList<>();
    }

    private static final class Impl {
        private final JourneyModel model;
        private final RenderContext ctx;
        private final RenderConfig config;
        private final ThemePalette palette;
        private final TextMeasurer measurer;
        private final List<RenderWarning> warnings;
        private final String fontFamily;
        private final FontSpec baseFont;
        private final FontSpec sectionFont;
        private final FontSpec actorFont;

        Impl(JourneyModel model, RenderContext ctx) {
            this.model = model;
            this.ctx = ctx;
            this.config = ctx.config();
            this.palette = ctx.palette();
            this.measurer = ctx.measurer();
            this.warnings = ctx.warnings();
            this.fontFamily = config.fontFamily();
            this.baseFont = ctx.baseFont();
            this.sectionFont = new FontSpec(config.fontSize(), true, false);
            this.actorFont = new FontSpec(Math.max(10.0, config.fontSize() - 2.0), false, false);
        }

        DiagramLayout run() {
            List<SectionLayout> sections = prepare();
            double contentWidth = MIN_CONTENT_WIDTH;
            for (SectionLayout s : sections) {
                if (s.headerBlock != null) {
                    contentWidth = Math.max(contentWidth, s.headerBlock.width() + 2.0 * SECTION_HEADER_PAD_X);
                }
                for (RowLayout row : s.rows) {
                    contentWidth = Math.max(contentWidth, row.width);
                }
            }
            List<SceneNode> scene = new ArrayList<>();
            double y = 0.0;
            Stroke headerStroke = new Stroke(palette.clusterStroke(), 1.0, 1.2, List.of(), LineCap.ROUND,
                    LineJoin.ROUND);
            for (int si = 0; si < sections.size(); si++) {
                ctx.checkDeadline();
                SectionLayout section = sections.get(si);
                if (section.headerBlock != null) {
                    List<SceneNode> headerItems = new ArrayList<>();
                    headerItems.add(RectNode.rounded(0.0, y, contentWidth, section.headerHeight, 4.0,
                            Fill.of(palette.clusterFill()), headerStroke));
                    headerItems.add(TextNode.fromBlock(SECTION_HEADER_PAD_X, y + SECTION_HEADER_PAD_Y, Anchor.START,
                            section.headerBlock, sectionFont, fontFamily, Fill.of(palette.clusterText())));
                    scene.add(Group.identified(headerItems));
                    y += section.headerHeight + SECTION_HEADER_GAP;
                }
                for (RowLayout row : section.rows) {
                    double rowHeight = 0.0;
                    for (TaskLayout card : row.cards) {
                        rowHeight = Math.max(rowHeight, card.height);
                    }
                    double x = 0.0;
                    for (TaskLayout card : row.cards) {
                        scene.add(renderCard(card, x, y));
                        x += card.width + CARD_GAP_X;
                    }
                    y += rowHeight + CARD_GAP_Y;
                }
                if (!section.rows.isEmpty()) {
                    y -= CARD_GAP_Y;
                }
                if (si + 1 < sections.size()) {
                    y += SECTION_GAP;
                }
            }
            return SceneOps.normalize(scene);
        }

        private List<SectionLayout> prepare() {
            List<SectionLayout> result = new ArrayList<>();
            for (JourneySection section : model.sections()) {
                ctx.checkDeadline();
                SectionLayout sl = new SectionLayout();
                sl.section = section;
                if (!section.name().isEmpty()) {
                    List<String> headerLines = LabelNormalizer.normalize(section.name(), section.line(),
                            section.column(), warnings, measurer, sectionFont, SECTION_TITLE_WRAP, true);
                    sl.headerBlock = TextBlock.measure(measurer, sectionFont, headerLines);
                    sl.headerHeight = sl.headerBlock.height() + 2.0 * SECTION_HEADER_PAD_Y;
                }
                RowLayout row = new RowLayout();
                for (JourneyTask task : section.tasks()) {
                    ctx.checkDeadline();
                    TaskLayout tl = prepareTask(task);
                    double needed = row.cards.isEmpty() ? tl.width : row.width + CARD_GAP_X + tl.width;
                    if (!row.cards.isEmpty() && needed > MAX_ROW_WIDTH) {
                        sl.rows.add(row);
                        row = new RowLayout();
                        row.cards.add(tl);
                        row.width = tl.width;
                    } else {
                        row.cards.add(tl);
                        row.width = needed;
                    }
                }
                if (!row.cards.isEmpty()) {
                    sl.rows.add(row);
                }
                result.add(sl);
            }
            return result;
        }

        private TaskLayout prepareTask(JourneyTask task) {
            TaskLayout tl = new TaskLayout();
            tl.task = task;
            List<String> titleLines = LabelNormalizer.normalize(task.title(), task.line(), task.column(), warnings,
                    measurer, baseFont, TITLE_WRAP, true);
            tl.titleBlock = TextBlock.measure(measurer, baseFont, titleLines);
            String actorsText = String.join(", ", task.actors());
            List<String> actorLines = LabelNormalizer.normalize(actorsText, task.line(), task.column(), warnings,
                    measurer, actorFont, ACTOR_WRAP, true);
            tl.actorBlock = TextBlock.measure(measurer, actorFont, actorLines);
            double contentW = Math.max(tl.titleBlock.width(), Math.max(tl.actorBlock.width(), DOTS_WIDTH));
            tl.width = Math.max(CARD_MIN_WIDTH, contentW + 2.0 * CARD_PAD);
            tl.height = CARD_PAD + tl.titleBlock.height() + STAGE_GAP + 2.0 * DOT_RADIUS + STAGE_GAP
                    + tl.actorBlock.height() + CARD_PAD;
            return tl;
        }

        private SceneNode renderCard(TaskLayout card, double x, double y) {
            List<SceneNode> items = new ArrayList<>();
            Stroke cardStroke = new Stroke(palette.nodeStroke(), 1.0, 1.2, List.of(), LineCap.ROUND, LineJoin.ROUND);
            items.add(RectNode.rounded(x, y, card.width, card.height, 6.0, Fill.of(palette.nodeFill()), cardStroke));
            double cx = x + card.width / 2.0;
            double titleTop = y + CARD_PAD;
            items.add(TextNode.fromBlock(cx, titleTop, Anchor.MIDDLE, card.titleBlock, baseFont, fontFamily,
                    Fill.of(palette.text())));
            double dotsTop = titleTop + card.titleBlock.height() + STAGE_GAP;
            double dotCy = dotsTop + DOT_RADIUS;
            double startCx = cx - DOTS_WIDTH / 2.0 + DOT_RADIUS;
            Fill filledFill = Fill.of(SCORE_COLORS[card.task.score() - 1]);
            Stroke hollowStroke = new Stroke(palette.line(), 1.0, 1.2, List.of(), LineCap.ROUND, LineJoin.ROUND);
            for (int i = 0; i < 5; i++) {
                double dotCx = startCx + i * DOT_STEP;
                if (i < card.task.score()) {
                    items.add(new EllipseNode(dotCx, dotCy, DOT_RADIUS, DOT_RADIUS, filledFill, null));
                } else {
                    items.add(new EllipseNode(dotCx, dotCy, DOT_RADIUS, DOT_RADIUS, null, hollowStroke));
                }
            }
            double actorsTop = dotsTop + 2.0 * DOT_RADIUS + STAGE_GAP;
            items.add(TextNode.fromBlock(cx, actorsTop, Anchor.MIDDLE, card.actorBlock, actorFont, fontFamily,
                    Fill.of(palette.text())));
            return Group.identified(items);
        }
    }
}
