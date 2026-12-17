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
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.style.Themes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

class TimelineLayoutTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static DiagramLayout layout(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        TimelineModel model = TimelineParser.parse(pre, ctx());
        return TimelineLayout.layout(model, ctx());
    }

    private static final class Card {
        String text;
        Rect rect;
        String fillHex;
        String textFillHex;
        String strokeHex;
        boolean bold;
        Anchor anchor;
    }

    private static final class Infos {
        final List<Card> sections = new ArrayList<>();
        final List<Card> periods = new ArrayList<>();
        final List<Card> events = new ArrayList<>();

        List<Rect> allRects() {
            List<Rect> rects = new ArrayList<>();
            for (Card c : sections) {
                rects.add(c.rect);
            }
            for (Card c : periods) {
                rects.add(c.rect);
            }
            for (Card c : events) {
                rects.add(c.rect);
            }
            return rects;
        }
    }

    private static Infos inspect(DiagramLayout layout) {
        Infos info = new Infos();
        for (SceneNode node : layout.nodes()) {
            if (!(node instanceof Group group)) {
                continue;
            }
            RectNode rect = null;
            TextNode text = null;
            for (SceneNode child : group.children()) {
                if (child instanceof RectNode r) {
                    rect = r;
                } else if (child instanceof TextNode t) {
                    text = t;
                }
            }
            if (rect == null || text == null) {
                continue;
            }
            Card card = new Card();
            card.text = text.lines().isEmpty() ? "" : text.lines().get(0).text();
            card.rect = new Rect(rect.x(), rect.y(), rect.width(), rect.height());
            card.fillHex = rect.fill().color().hex();
            card.textFillHex = text.fill().color().hex();
            card.strokeHex = rect.stroke() == null ? null : rect.stroke().color().hex();
            card.bold = text.bold();
            card.anchor = text.anchor();
            if (text.anchor() == Anchor.START) {
                info.sections.add(card);
            } else if (text.bold()) {
                info.periods.add(card);
            } else {
                info.events.add(card);
            }
        }
        return info;
    }

    private static void assertNoOverlap(List<Rect> rects, String label) {
        for (int i = 0; i < rects.size(); i++) {
            for (int j = i + 1; j < rects.size(); j++) {
                assertThat(rects.get(i).intersects(rects.get(j)))
                        .as("%s %d intersects %d: %s vs %s", label, i, j, rects.get(i), rects.get(j))
                        .isFalse();
            }
        }
    }

    private static void assertInsideCanvas(List<Rect> rects, DiagramLayout layout) {
        for (Rect r : rects) {
            assertThat(r.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(r.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
    }

    private static final String LR_SECTIONS = """
            timeline LR
              title 技術の歩み
              section 2000年代
                2002 : ブログ : RSS
                2004 : SNS
                     : 動画共有
              section 2010年代
                2015 : モバイル : クラウド
            """;

    @Test
    void lrLayoutPlacesPeriodColumnsEventsVerticallyAndSectionBands() {
        DiagramLayout layout = layout(LR_SECTIONS);
        Infos info = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);

        assertThat(info.sections).extracting(c -> c.text).containsExactly("2000年代", "2010年代");
        assertThat(info.periods).extracting(c -> c.text).containsExactly("2002", "2004", "2015");
        assertThat(info.events).extracting(c -> c.text)
                .containsExactly("ブログ", "RSS", "SNS", "動画共有", "モバイル", "クラウド");
        Card p2002 = info.periods.get(0);
        Card p2004 = info.periods.get(1);
        Card p2015 = info.periods.get(2);
        assertThat(p2004.rect.x()).isGreaterThan(p2002.rect.right());
        assertThat(p2015.rect.x()).isGreaterThan(p2004.rect.right());
        assertThat(p2002.rect.y()).isCloseTo(p2004.rect.y(), offset(1e-6));
        assertThat(p2015.rect.y()).isCloseTo(p2002.rect.y(), offset(1e-6));

        Card e2002a = info.events.get(0);
        Card e2002b = info.events.get(1);
        Card e2004a = info.events.get(2);
        Card e2004b = info.events.get(3);
        Card e2015a = info.events.get(4);
        Card e2015b = info.events.get(5);
        assertThat(e2002a.rect.x()).isCloseTo(p2002.rect.x(), offset(1e-6));
        assertThat(e2002a.rect.width()).isCloseTo(p2002.rect.width(), offset(1e-6));
        assertThat(e2002a.rect.y() - p2002.rect.bottom()).isCloseTo(10.0, offset(1e-6));
        assertThat(e2002b.rect.y() - e2002a.rect.bottom()).isCloseTo(8.0, offset(1e-6));
        assertThat(e2004a.rect.y() - p2004.rect.bottom()).isCloseTo(10.0, offset(1e-6));
        assertThat(e2004b.rect.y() - e2004a.rect.bottom()).isCloseTo(8.0, offset(1e-6));
        assertThat(e2015a.rect.y() - p2015.rect.bottom()).isCloseTo(10.0, offset(1e-6));
        assertThat(e2015b.rect.y() - e2015a.rect.bottom()).isCloseTo(8.0, offset(1e-6));
        assertThat(e2004a.rect.x()).isCloseTo(p2004.rect.x(), offset(1e-6));

        Card s2000 = info.sections.get(0);
        Card s2010 = info.sections.get(1);
        assertThat(s2000.rect.x()).isLessThanOrEqualTo(p2002.rect.x());
        assertThat(s2000.rect.right()).isGreaterThanOrEqualTo(p2004.rect.right());
        assertThat(p2002.rect.y() - s2000.rect.bottom()).isGreaterThanOrEqualTo(10.0 - 1e-6);
        assertThat(s2010.rect.x()).isLessThanOrEqualTo(p2015.rect.x());
        assertThat(s2010.rect.right()).isGreaterThanOrEqualTo(p2015.rect.right());
        assertThat(p2015.rect.y() - s2010.rect.bottom()).isGreaterThanOrEqualTo(10.0 - 1e-6);

        assertThat(p2002.fillHex).isEqualTo(palette.pieColor(0).hex());
        assertThat(p2004.fillHex).isEqualTo(palette.pieColor(0).hex());
        assertThat(p2015.fillHex).isEqualTo(palette.pieColor(1).hex());
        assertThat(p2002.textFillHex).isEqualTo("#ffffff");
        assertThat(p2015.textFillHex).isEqualTo("#1a1a1a");
        assertThat(e2002a.fillHex).isEqualTo(e2004b.fillHex);
        assertThat(e2002a.fillHex).isNotEqualTo(e2015a.fillHex);
        assertThat(e2002a.fillHex).isNotEqualTo(palette.background().hex());
        assertThat(e2002a.textFillHex).isEqualTo(palette.text().hex());
        assertThat(s2000.fillHex).isEqualTo(palette.clusterFill().hex());
        assertThat(s2000.textFillHex).isEqualTo(palette.clusterText().hex());

        List<Rect> rects = info.allRects();
        assertNoOverlap(rects, "lr");
        assertInsideCanvas(rects, layout);
    }

    @Test
    void lrWithoutSectionsColorsEachPeriodAndStartsAtTop() {
        DiagramLayout layout = layout("""
                timeline
                  2002 : a
                  2004 : b
                  2006 : c
                """);
        Infos info = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(info.sections).isEmpty();
        assertThat(info.periods).hasSize(3);
        assertThat(info.events).hasSize(3);
        assertThat(info.periods.get(0).fillHex).isEqualTo(palette.pieColor(0).hex());
        assertThat(info.periods.get(1).fillHex).isEqualTo(palette.pieColor(1).hex());
        assertThat(info.periods.get(2).fillHex).isEqualTo(palette.pieColor(2).hex());
        for (Card c : info.periods) {
            assertThat(c.rect.y()).isCloseTo(0.0, offset(1e-6));
        }
        assertThat(info.periods.get(1).rect.x()).isGreaterThan(info.periods.get(0).rect.right());
        assertThat(info.periods.get(2).rect.x()).isGreaterThan(info.periods.get(1).rect.right());
        List<Rect> rects = info.allRects();
        assertNoOverlap(rects, "lr-no-section");
        assertInsideCanvas(rects, layout);
    }

    @Test
    void lrDefaultSectionBeforeNamedSectionAlignsAndSharesGroupColor() {
        DiagramLayout layout = layout("""
                timeline LR
                  1990 : 前
                  section 2000年代
                    2002 : 後
                """);
        Infos info = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(info.sections).hasSize(1);
        assertThat(info.sections.get(0).text).isEqualTo("2000年代");
        assertThat(info.periods).extracting(c -> c.text).containsExactly("1990", "2002");
        Card p1990 = info.periods.get(0);
        Card p2002 = info.periods.get(1);
        assertThat(p1990.rect.y()).isCloseTo(p2002.rect.y(), offset(1e-6));
        assertThat(p1990.fillHex).isEqualTo(palette.pieColor(0).hex());
        assertThat(p2002.fillHex).isEqualTo(palette.pieColor(1).hex());
        Card band = info.sections.get(0);
        assertThat(band.rect.x()).isGreaterThanOrEqualTo(p1990.rect.right());
        assertThat(band.rect.x()).isLessThanOrEqualTo(p2002.rect.x());
        assertThat(band.rect.right()).isGreaterThanOrEqualTo(p2002.rect.right());
        assertThat(p2002.rect.y() - band.rect.bottom()).isGreaterThanOrEqualTo(10.0 - 1e-6);
        List<Rect> rects = info.allRects();
        assertNoOverlap(rects, "lr-default-section");
        assertInsideCanvas(rects, layout);
    }

    @Test
    void tdLayoutPlacesPeriodRowsEventsHorizontallyAndUniformWidths() {
        DiagramLayout layout = layout("""
                timeline TD
                  section S1
                    LongPeriodLabelOne : LongEventAlphaText : LongEventBetaText
                    LongPeriodLabelTwo : LongEventGammaText
                  section S2
                    LongPeriodLabelThree : LongEventDeltaText
                """);
        Infos info = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(info.sections).extracting(c -> c.text).containsExactly("S1", "S2");
        assertThat(info.periods).hasSize(3);
        assertThat(info.events).hasSize(4);
        Card p0 = info.periods.get(0);
        Card p1 = info.periods.get(1);
        Card p2 = info.periods.get(2);
        assertThat(p0.rect.width()).isGreaterThan(96.0);
        for (Card c : info.periods) {
            assertThat(c.rect.width()).isCloseTo(p0.rect.width(), offset(1e-6));
        }
        for (Card c : info.events) {
            assertThat(c.rect.width()).isCloseTo(info.events.get(0).rect.width(), offset(1e-6));
        }
        assertThat(p0.rect.y()).isLessThan(p1.rect.y());
        assertThat(p1.rect.y()).isLessThan(p2.rect.y());
        assertThat(p0.rect.x()).isCloseTo(p1.rect.x(), offset(1e-6));
        assertThat(p1.rect.x()).isCloseTo(p2.rect.x(), offset(1e-6));

        Card e0 = info.events.get(0);
        Card e1 = info.events.get(1);
        Card e2 = info.events.get(2);
        Card e3 = info.events.get(3);
        assertThat(e0.rect.x() - p0.rect.right()).isCloseTo(12.0, offset(1e-6));
        assertThat(e1.rect.x() - e0.rect.right()).isCloseTo(8.0, offset(1e-6));
        assertThat(e0.rect.y()).isCloseTo(p0.rect.y(), offset(1e-6));
        assertThat(e1.rect.y()).isCloseTo(p0.rect.y(), offset(1e-6));
        assertThat(e2.rect.x() - p1.rect.right()).isCloseTo(12.0, offset(1e-6));
        assertThat(e2.rect.y()).isCloseTo(p1.rect.y(), offset(1e-6));
        assertThat(e3.rect.x() - p2.rect.right()).isCloseTo(12.0, offset(1e-6));
        assertThat(e3.rect.y()).isCloseTo(p2.rect.y(), offset(1e-6));
        assertThat(p1.rect.y() - p0.rect.bottom()).isGreaterThanOrEqualTo(10.0 - 1e-6);

        Card s1 = info.sections.get(0);
        Card s2 = info.sections.get(1);
        assertThat(s1.rect.x()).isLessThanOrEqualTo(p0.rect.x());
        assertThat(s1.rect.right()).isGreaterThanOrEqualTo(e1.rect.right());
        assertThat(s1.rect.right()).isGreaterThanOrEqualTo(e0.rect.right());
        assertThat(p0.rect.y() - s1.rect.bottom()).isGreaterThanOrEqualTo(10.0 - 1e-6);
        assertThat(s2.rect.x()).isLessThanOrEqualTo(p2.rect.x());
        assertThat(s2.rect.right()).isGreaterThanOrEqualTo(e3.rect.right());
        assertThat(p2.rect.y() - s2.rect.bottom()).isGreaterThanOrEqualTo(10.0 - 1e-6);

        assertThat(p0.fillHex).isEqualTo(palette.pieColor(0).hex());
        assertThat(p1.fillHex).isEqualTo(palette.pieColor(0).hex());
        assertThat(p2.fillHex).isEqualTo(palette.pieColor(1).hex());
        List<Rect> rects = info.allRects();
        assertNoOverlap(rects, "td");
        assertInsideCanvas(rects, layout);
    }

    @Test
    void longLabelsWrapAndEmptyNamedSectionRendersInsideCanvasForBothDirections() {
        for (String direction : new String[] {"LR", "TD"}) {
            String source = """
                    timeline %s
                      section とても長いセクション名のテキストで折り返しを確認します
                        Long period label with many words that wraps : 長いイベントのテキストをここに書いて折り返しを確認するために十分な長さにします
                        2004 : short
                      section 空のセクション
                    """.formatted(direction);
            DiagramLayout layout = layout(source);
            Infos info = inspect(layout);
            assertThat(info.sections).hasSize(2);
            assertThat(info.sections.get(0).text).startsWith("とても長い");
            assertThat(info.sections.get(1).text).isEqualTo("空のセクション");
            assertThat(info.periods).hasSize(2);
            assertThat(info.events).hasSize(2);
            assertThat(info.events.get(0).text).isNotEqualTo("short");
            assertThat(info.events.get(1).text).isEqualTo("short");
            assertThat(info.events.get(0).rect.height()).isGreaterThan(info.events.get(1).rect.height());
            List<Rect> rects = info.allRects();
            assertNoOverlap(rects, "long-" + direction);
            assertInsideCanvas(rects, layout);
        }
    }
}
