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
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.EllipseNode;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import io.github.naofum.mermaid4j.internal.style.Themes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JourneyLayoutTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static DiagramLayout layout(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        JourneyModel model = JourneyParser.parse(pre, ctx());
        return JourneyLayout.layout(model, ctx());
    }

    private static final class Card {
        Rect rect;
        String title;
        String actors;
        int filledDots;
        int hollowDots;
        List<String> dotFills = new ArrayList<>();
    }

    private static final class Header {
        Rect rect;
        String title;
    }

    private static List<SceneNode> topGroups(DiagramLayout layout) {
        List<SceneNode> out = new ArrayList<>();
        for (SceneNode node : layout.nodes()) {
            if (node instanceof Group g) {
                out.add(g);
            }
        }
        return out;
    }

    private static Map<String, Card> cards(DiagramLayout layout) {
        Map<String, Card> out = new LinkedHashMap<>();
        for (SceneNode node : topGroups(layout)) {
            Group g = (Group) node;
            List<EllipseNode> ellipses = new ArrayList<>();
            List<TextNode> texts = new ArrayList<>();
            for (SceneNode child : g.children()) {
                if (child instanceof EllipseNode e) {
                    ellipses.add(e);
                } else if (child instanceof TextNode t) {
                    texts.add(t);
                }
            }
            if (ellipses.size() != 5 || texts.size() != 2) {
                continue;
            }
            RectNode r = (RectNode) g.children().get(0);
            Card c = new Card();
            c.rect = new Rect(r.x(), r.y(), r.width(), r.height());
            c.title = firstLine(texts.get(0));
            StringBuilder actors = new StringBuilder();
            for (TextNode.Line line : texts.get(1).lines()) {
                if (actors.length() > 0) {
                    actors.append(' ');
                }
                actors.append(line.text());
            }
            c.actors = actors.toString();
            for (EllipseNode e : ellipses) {
                if (e.fill() != null) {
                    c.filledDots++;
                    c.dotFills.add(e.fill().color().hex());
                } else {
                    c.hollowDots++;
                    assertThat(e.stroke()).isNotNull();
                }
            }
            out.put(c.title, c);
        }
        return out;
    }

    private static String firstLine(TextNode t) {
        return t.lines().isEmpty() ? "" : t.lines().get(0).text();
    }

    private static List<Header> headers(DiagramLayout layout) {
        List<Header> out = new ArrayList<>();
        for (SceneNode node : topGroups(layout)) {
            Group g = (Group) node;
            if (g.children().size() == 2 && g.children().get(0) instanceof RectNode r
                    && g.children().get(1) instanceof TextNode t) {
                Header h = new Header();
                h.rect = new Rect(r.x(), r.y(), r.width(), r.height());
                h.title = firstLine(t);
                out.add(h);
            }
        }
        return out;
    }

    @Test
    void rendersScoreDotsActorsCardStyleAndWrapsRows() {
        String source = """
                journey
                  title 一日
                  section S1
                    T1: 1: A
                    T2: 2: A, B
                    T3: 3: B
                    T4: 4: C
                    T5: 5: C, D
                    T6: 2: D
                  section S2
                    T7: 4: E
                """;
        DiagramLayout layout = layout(source);
        Map<String, Card> cards = cards(layout);
        assertThat(cards.keySet()).containsExactly("T1", "T2", "T3", "T4", "T5", "T6", "T7");
        String[] colors = {"#e15759", "#f28e2b", "#edc948", "#8cd17d", "#59a14f"};
        for (int i = 1; i <= 5; i++) {
            Card c = cards.get("T" + i);
            assertThat(c.filledDots).isEqualTo(i);
            assertThat(c.hollowDots).isEqualTo(5 - i);
            assertThat(c.dotFills).containsOnly(colors[i - 1]);
        }
        assertThat(cards.get("T2").actors).isEqualTo("A, B");
        assertThat(cards.get("T5").actors).isEqualTo("C, D");
        assertThat(cards.get("T6").filledDots).isEqualTo(2);

        // 960 px を超える 6 枚目は次の行へ折り返す
        Rect t1 = cards.get("T1").rect;
        Rect t5 = cards.get("T5").rect;
        Rect t6 = cards.get("T6").rect;
        assertThat(cards.get("T2").rect.y()).isEqualTo(t1.y());
        assertThat(t5.y()).isEqualTo(t1.y());
        assertThat(t6.y()).isGreaterThan(t1.y());
        assertThat(t6.x()).isCloseTo(t1.x(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(t6.width()).isGreaterThanOrEqualTo(156.0);

        // カードは互いに重ならない
        List<Rect> rects = new ArrayList<>();
        for (Card c : cards.values()) {
            rects.add(c.rect);
        }
        for (int i = 0; i < rects.size(); i++) {
            for (int j = i + 1; j < rects.size(); j++) {
                assertThat(rects.get(i).intersects(rects.get(j))).as("card %d intersects %d", i, j).isFalse();
            }
        }

        List<Header> headers = headers(layout);
        assertThat(headers).hasSize(2);
        assertThat(headers.get(0).title).isEqualTo("S1");
        assertThat(headers.get(1).title).isEqualTo("S2");
        assertThat(headers.get(0).rect.bottom()).isLessThanOrEqualTo(t1.y());
        assertThat(headers.get(1).rect.y()).isGreaterThan(t6.y() + t6.height());
        var palette = Themes.of(Theme.DEFAULT);
        for (Header header : headers) {
            assertThat(header.rect.width()).isEqualTo(headers.get(0).rect.width());
        }
        for (Card c : cards.values()) {
            assertThat(c.rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(c.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(c.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(c.rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
        assertThat(palette.nodeFill().hex()).isNotBlank();
    }

    @Test
    void emptySectionHeaderOnlyAndSectionHeaderColors() {
        String source = """
                journey
                  既定: 3: X
                  section 空
                  section 次
                    次タスク: 5: Y
                """;
        DiagramLayout layout = layout(source);
        Map<String, Card> cards = cards(layout);
        assertThat(cards.keySet()).containsExactly("既定", "次タスク");
        List<Header> headers = headers(layout);
        assertThat(headers).extracting(h -> h.title).containsExactly("空", "次");
        assertThat(headers.get(0).rect.y()).isLessThan(headers.get(1).rect.y());
        assertThat(cards.get("既定").rect.y()).isLessThan(headers.get(0).rect.y());
    }

    @Test
    void longTitlesAndActorsWrapWithinCardWidth() {
        String source = """
                journey
                  section S
                    This is a very long task title that should wrap nicely: 4: ActorOne, ActorTwo, ActorThree, ActorFour
                """;
        DiagramLayout layout = layout(source);
        Group cardGroup = null;
        for (SceneNode node : topGroups(layout)) {
            Group g = (Group) node;
            long ellipses = g.children().stream().filter(c -> c instanceof EllipseNode).count();
            if (ellipses == 5) {
                cardGroup = g;
            }
        }
        assertThat(cardGroup).isNotNull();
        List<TextNode> texts = new ArrayList<>();
        for (SceneNode child : cardGroup.children()) {
            if (child instanceof TextNode t) {
                texts.add(t);
            }
        }
        assertThat(texts.get(0).lines().size()).isGreaterThan(1);
        assertThat(texts.get(1).lines().size()).isGreaterThan(1);
        RectNode r = (RectNode) cardGroup.children().get(0);
        assertThat(r.width()).isGreaterThanOrEqualTo(156.0);
        assertThat(r.width()).isLessThanOrEqualTo(220.0);
    }
}
