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
package io.github.naofum.mermaid4j.internal.timeline;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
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
 * Timeline のレイアウトとシーン構築。
 */
public final class TimelineLayout {

    private static final double PERIOD_WRAP = 160.0;
    private static final double EVENT_WRAP = 200.0;
    private static final double SECTION_WRAP = 240.0;
    private static final double CARD_PAD_X = 12.0;
    private static final double CARD_PAD_Y = 8.0;
    private static final double MIN_CARD_WIDTH = 96.0;
    private static final double SECTION_PAD_X = 12.0;
    private static final double SECTION_PAD_Y = 6.0;
    private static final double COLUMN_GAP = 16.0;
    private static final double SECTION_GAP = 28.0;
    private static final double HEADER_EVENT_GAP_LR = 10.0;
    private static final double EVENT_GAP_LR = 8.0;
    private static final double HEADER_EVENT_GAP_TD = 12.0;
    private static final double EVENT_GAP_TD = 8.0;
    private static final double ROW_GAP_TD = 10.0;
    private static final double BAND_CONTENT_GAP = 10.0;
    private static final Rgba DARK_TEXT = Rgba.fromHex("#1a1a1a");
    private static final Rgba LIGHT_TEXT = Rgba.fromHex("#ffffff");

    private TimelineLayout() {
    }

    /**
     * Timeline をレイアウトする。
     */
    public static DiagramLayout layout(TimelineModel model, RenderContext ctx) {
        return new Impl(model, ctx).run();
    }

    private static final class EventLayout {
        TimelineEvent event;
        TextBlock block;
        double width;
        double height;
    }

    private static final class PeriodLayout {
        TimelinePeriod period;
        TextBlock block;
        Rgba color;
        List<EventLayout> events;
        double cardW;
        double cardH;
        double rowH;
    }

    private static final class SectionLayout {
        TimelineSection section;
        TextBlock headerBlock;
        boolean named;
        double headerH;
        double blockW;
        List<PeriodLayout> periods;
    }

    private static final class Impl {
        private final TimelineModel model;
        private final RenderContext ctx;
        private final RenderConfig config;
        private final ThemePalette palette;
        private final TextMeasurer measurer;
        private final List<RenderWarning> warnings;
        private final String fontFamily;
        private final FontSpec periodFont;
        private final FontSpec sectionFont;
        private final FontSpec eventFont;
        private final List<SectionLayout> sections = new ArrayList<>();

        Impl(TimelineModel model, RenderContext ctx) {
            this.model = model;
            this.ctx = ctx;
            this.config = ctx.config();
            this.palette = ctx.palette();
            this.measurer = ctx.measurer();
            this.warnings = ctx.warnings();
            this.fontFamily = config.fontFamily();
            this.periodFont = new FontSpec(config.fontSize(), true, false);
            this.sectionFont = new FontSpec(config.fontSize(), true, false);
            this.eventFont = new FontSpec(Math.max(10.0, config.fontSize() - 2.0), false, false);
        }

        DiagramLayout run() {
            prepare();
            return model.direction().horizontal() ? layoutLr() : layoutTd();
        }

        private void prepare() {
            boolean hasNamedSection = model.sections().stream().anyMatch(s -> !s.name().isEmpty());
            int periodOrder = 0;
            for (int si = 0; si < model.sections().size(); si++) {
                ctx.checkDeadline();
                TimelineSection section = model.sections().get(si);
                SectionLayout sl = new SectionLayout();
                sl.section = section;
                sl.named = !section.name().isEmpty();
                if (sl.named) {
                    List<String> headerLines = LabelNormalizer.normalize(section.name(), section.line(),
                            section.column(), warnings, measurer, sectionFont, SECTION_WRAP, true);
                    sl.headerBlock = TextBlock.measure(measurer, sectionFont, headerLines);
                    sl.headerH = sl.headerBlock.height() + 2.0 * SECTION_PAD_Y;
                }
                Rgba sectionColor = hasNamedSection ? palette.pieColor(si) : null;
                List<PeriodLayout> periods = new ArrayList<>();
                for (TimelinePeriod period : section.periods()) {
                    ctx.checkDeadline();
                    PeriodLayout pl = new PeriodLayout();
                    pl.period = period;
                    pl.color = hasNamedSection ? sectionColor : palette.pieColor(periodOrder);
                    periodOrder++;
                    List<String> periodLines = LabelNormalizer.normalize(period.label(), period.line(),
                            period.column(), warnings, measurer, periodFont, PERIOD_WRAP, true);
                    pl.block = TextBlock.measure(measurer, periodFont, periodLines);
                    pl.cardH = pl.block.height() + 2.0 * CARD_PAD_Y;
                    List<EventLayout> events = new ArrayList<>();
                    for (TimelineEvent event : period.events()) {
                        ctx.checkDeadline();
                        EventLayout el = new EventLayout();
                        el.event = event;
                        List<String> eventLines = LabelNormalizer.normalize(event.text(), event.line(),
                                event.column(), warnings, measurer, eventFont, EVENT_WRAP, true);
                        el.block = TextBlock.measure(measurer, eventFont, eventLines);
                        el.height = el.block.height() + 2.0 * CARD_PAD_Y;
                        events.add(el);
                    }
                    pl.events = events;
                    periods.add(pl);
                }
                sl.periods = periods;
                sections.add(sl);
            }
        }

        private DiagramLayout layoutLr() {
            double maxBandH = 0.0;
            for (SectionLayout sl : sections) {
                if (sl.named) {
                    maxBandH = Math.max(maxBandH, sl.headerH);
                }
            }
            double topOffset = maxBandH > 0.0 ? maxBandH + BAND_CONTENT_GAP : 0.0;
            for (SectionLayout sl : sections) {
                ctx.checkDeadline();
                double contentW = 0.0;
                for (int pi = 0; pi < sl.periods.size(); pi++) {
                    PeriodLayout pl = sl.periods.get(pi);
                    double maxEventW = 0.0;
                    for (EventLayout el : pl.events) {
                        maxEventW = Math.max(maxEventW, el.block.width());
                    }
                    double colW = Math.max(MIN_CARD_WIDTH,
                            Math.max(pl.block.width(), maxEventW) + 2.0 * CARD_PAD_X);
                    pl.cardW = colW;
                    for (EventLayout el : pl.events) {
                        el.width = colW;
                    }
                    contentW += (pi > 0 ? COLUMN_GAP : 0.0) + colW;
                }
                double bandW = sl.named ? sl.headerBlock.width() + 2.0 * SECTION_PAD_X : 0.0;
                sl.blockW = Math.max(contentW, bandW);
            }
            List<SceneNode> scene = new ArrayList<>();
            double x = 0.0;
            for (int si = 0; si < sections.size(); si++) {
                ctx.checkDeadline();
                SectionLayout sl = sections.get(si);
                if (sl.named) {
                    scene.add(renderSectionBand(sl, x, 0.0));
                }
                double colX = x;
                for (PeriodLayout pl : sl.periods) {
                    ctx.checkDeadline();
                    double y = topOffset;
                    scene.add(renderPeriod(pl, colX, y));
                    y += pl.cardH + HEADER_EVENT_GAP_LR;
                    for (int ei = 0; ei < pl.events.size(); ei++) {
                        EventLayout el = pl.events.get(ei);
                        scene.add(renderEvent(pl, el, colX, y));
                        y += el.height + (ei + 1 < pl.events.size() ? EVENT_GAP_LR : 0.0);
                    }
                    colX += pl.cardW + COLUMN_GAP;
                }
                x += sl.blockW + (si + 1 < sections.size() ? SECTION_GAP : 0.0);
            }
            return SceneOps.normalize(scene);
        }

        private DiagramLayout layoutTd() {
            double maxPeriodContent = 0.0;
            double maxEventContent = 0.0;
            for (SectionLayout sl : sections) {
                for (PeriodLayout pl : sl.periods) {
                    maxPeriodContent = Math.max(maxPeriodContent, pl.block.width());
                    for (EventLayout el : pl.events) {
                        maxEventContent = Math.max(maxEventContent, el.block.width());
                    }
                }
            }
            double periodCardW = Math.max(MIN_CARD_WIDTH, maxPeriodContent + 2.0 * CARD_PAD_X);
            double eventCardW = Math.max(MIN_CARD_WIDTH, maxEventContent + 2.0 * CARD_PAD_X);
            for (SectionLayout sl : sections) {
                ctx.checkDeadline();
                double maxRowW = 0.0;
                for (PeriodLayout pl : sl.periods) {
                    pl.cardW = periodCardW;
                    double rowW = periodCardW;
                    double rowH = pl.cardH;
                    for (int ei = 0; ei < pl.events.size(); ei++) {
                        EventLayout el = pl.events.get(ei);
                        el.width = eventCardW;
                        rowH = Math.max(rowH, el.height);
                        rowW += HEADER_EVENT_GAP_TD + el.width
                                + (ei + 1 < pl.events.size() ? EVENT_GAP_TD : 0.0);
                    }
                    pl.rowH = rowH;
                    maxRowW = Math.max(maxRowW, rowW);
                }
                double bandW = sl.named ? sl.headerBlock.width() + 2.0 * SECTION_PAD_X : 0.0;
                sl.blockW = Math.max(maxRowW, bandW);
            }
            List<SceneNode> scene = new ArrayList<>();
            double y = 0.0;
            for (int si = 0; si < sections.size(); si++) {
                ctx.checkDeadline();
                SectionLayout sl = sections.get(si);
                boolean hasRows = !sl.periods.isEmpty();
                if (sl.named) {
                    scene.add(renderSectionBand(sl, 0.0, y));
                    y += sl.headerH;
                    if (hasRows) {
                        y += BAND_CONTENT_GAP;
                    }
                }
                if (hasRows) {
                    for (PeriodLayout pl : sl.periods) {
                        ctx.checkDeadline();
                        scene.add(renderPeriod(pl, 0.0, y));
                        double ex = periodCardW + HEADER_EVENT_GAP_TD;
                        for (EventLayout el : pl.events) {
                            scene.add(renderEvent(pl, el, ex, y));
                            ex += el.width + EVENT_GAP_TD;
                        }
                        y += pl.rowH + ROW_GAP_TD;
                    }
                    y -= ROW_GAP_TD;
                }
                if (si + 1 < sections.size() && (hasRows || sl.named)) {
                    y += SECTION_GAP;
                }
            }
            return SceneOps.normalize(scene);
        }

        private SceneNode renderPeriod(PeriodLayout pl, double x, double y) {
            List<SceneNode> items = new ArrayList<>();
            Fill fill = Fill.of(pl.color);
            Stroke stroke = new Stroke(darken(pl.color), 1.0, 1.2, List.of(), LineCap.ROUND, LineJoin.ROUND);
            items.add(RectNode.rounded(x, y, pl.cardW, pl.cardH, 6.0, fill, stroke));
            items.add(TextNode.fromBlock(x + pl.cardW / 2.0, y + CARD_PAD_Y, Anchor.MIDDLE, pl.block,
                    periodFont, fontFamily, Fill.of(contrastText(pl.color))));
            return Group.identified(items);
        }

        private SceneNode renderEvent(PeriodLayout pl, EventLayout el, double x, double y) {
            List<SceneNode> items = new ArrayList<>();
            Fill fill = Fill.of(mix(pl.color, palette.background(), 0.14));
            Stroke stroke = new Stroke(darken(pl.color), 1.0, 1.0, List.of(), LineCap.ROUND, LineJoin.ROUND);
            items.add(RectNode.rounded(x, y, el.width, el.height, 5.0, fill, stroke));
            items.add(TextNode.fromBlock(x + el.width / 2.0, y + CARD_PAD_Y, Anchor.MIDDLE, el.block,
                    eventFont, fontFamily, Fill.of(palette.text())));
            return Group.identified(items);
        }

        private SceneNode renderSectionBand(SectionLayout sl, double x, double y) {
            List<SceneNode> items = new ArrayList<>();
            Stroke stroke = new Stroke(palette.clusterStroke(), 1.0, 1.2, List.of(), LineCap.ROUND,
                    LineJoin.ROUND);
            items.add(RectNode.rounded(x, y, sl.blockW, sl.headerH, 4.0,
                    Fill.of(palette.clusterFill()), stroke));
            items.add(TextNode.fromBlock(x + SECTION_PAD_X, y + SECTION_PAD_Y, Anchor.START, sl.headerBlock,
                    sectionFont, fontFamily, Fill.of(palette.clusterText())));
            return Group.identified(items);
        }

        private static Rgba darken(Rgba c) {
            return new Rgba((int) Math.round(c.r() * 0.72), (int) Math.round(c.g() * 0.72),
                    (int) Math.round(c.b() * 0.72), c.alpha());
        }

        private static Rgba mix(Rgba color, Rgba background, double colorRatio) {
            double bgRatio = 1.0 - colorRatio;
            return new Rgba(
                    (int) Math.round(color.r() * colorRatio + background.r() * bgRatio),
                    (int) Math.round(color.g() * colorRatio + background.g() * bgRatio),
                    (int) Math.round(color.b() * colorRatio + background.b() * bgRatio),
                    1.0);
        }

        private static Rgba contrastText(Rgba background) {
            double luma = (0.2126 * background.r() + 0.7152 * background.g()
                    + 0.0722 * background.b()) / 255.0;
            return luma >= 0.58 ? DARK_TEXT : LIGHT_TEXT;
        }
    }
}
