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
package io.github.naofum.mermaid4j.internal.kanban;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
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

class KanbanLayoutTest {

    private static RenderContext ctx(List<RenderWarning> warnings) {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), warnings, Long.MAX_VALUE);
    }

    private static DiagramLayout layout(String source) {
        return layout(source, new ArrayList<>());
    }

    private static DiagramLayout layout(String source, List<RenderWarning> warnings) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        RenderContext ctx = ctx(warnings);
        KanbanModel model = KanbanParser.parse(pre, ctx);
        return KanbanLayout.layout(model, ctx);
    }

    private static final class CardVis {
        Rect rect;
        RectNode node;
        TextNode title;
        final List<TextNode> metadata = new ArrayList<>();
    }

    private static final class ColumnVis {
        Rect rect;
        RectNode node;
        TextNode title;
        PathNode separator;
        final List<CardVis> cards = new ArrayList<>();
    }

    private static final class BoardVis {
        final List<ColumnVis> columns = new ArrayList<>();
    }

    private static String joinText(TextNode text) {
        StringBuilder sb = new StringBuilder();
        for (TextNode.Line line : text.lines()) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(line.text());
        }
        return sb.toString();
    }

    private static Rect textBounds(TextNode text) {
        double top = Double.POSITIVE_INFINITY;
        double bottom = Double.NEGATIVE_INFINITY;
        double left = Double.POSITIVE_INFINITY;
        double right = Double.NEGATIVE_INFINITY;
        for (TextNode.Line line : text.lines()) {
            top = Math.min(top, line.baselineY() - text.fontSize());
            bottom = Math.max(bottom, line.baselineY() + text.fontSize() * 0.25);
            left = Math.min(left, text.leftX(line));
            right = Math.max(right, text.leftX(line) + line.width());
        }
        return new Rect(left, top, right - left, bottom - top);
    }

    private static BoardVis inspect(DiagramLayout layout) {
        BoardVis board = new BoardVis();
        ColumnVis current = null;
        for (SceneNode node : layout.nodes()) {
            if (!(node instanceof Group group)) {
                continue;
            }
            RectNode rounded = null;
            TextNode firstText = null;
            PathNode path = null;
            List<TextNode> texts = new ArrayList<>();
            for (SceneNode child : group.children()) {
                if (child instanceof RectNode rect) {
                    rounded = rect;
                } else if (child instanceof TextNode text) {
                    texts.add(text);
                    if (firstText == null) {
                        firstText = text;
                    }
                } else if (child instanceof PathNode p) {
                    path = p;
                }
            }
            if (rounded == null) {
                continue;
            }
            if (rounded.rx() == 10.0 && rounded.ry() == 10.0) {
                ColumnVis column = new ColumnVis();
                column.node = rounded;
                column.rect = new Rect(rounded.x(), rounded.y(), rounded.width(), rounded.height());
                column.title = firstText;
                column.separator = path;
                board.columns.add(column);
                current = column;
            } else if (rounded.rx() == 6.0 && rounded.ry() == 6.0 && current != null) {
                CardVis card = new CardVis();
                card.node = rounded;
                card.rect = new Rect(rounded.x(), rounded.y(), rounded.width(), rounded.height());
                card.title = firstText;
                for (int i = 1; i < texts.size(); i++) {
                    card.metadata.add(texts.get(i));
                }
                current.cards.add(card);
            }
        }
        return board;
    }

    private static boolean contains(Rect outer, Rect inner) {
        return outer.x() <= inner.x() + 1e-6 && outer.y() <= inner.y() + 1e-6
                && outer.right() + 1e-6 >= inner.right() && outer.bottom() + 1e-6 >= inner.bottom();
    }

    private static boolean overlaps(Rect a, Rect b) {
        return a.x() < b.right() - 1e-6 && b.x() < a.right() - 1e-6
                && a.y() < b.bottom() - 1e-6 && b.y() < a.bottom() - 1e-6;
    }

    @Test
    void laysOutColumnsTasksAndMetadataWithFixedGeometry() {
        DiagramLayout layout = layout("""
                kanban
                  todo[Todo]
                    docs[Create Documentation]@{ assigned: 'knsv', priority: 'High' }
                    [Review specification]@{ ticket: MC-2037 }
                  progress[In Progress]
                    dev[Implement layout]@{ ticket: MC-2037 }
                  done[Done]
                    release[Release]@{ priority: 'Very Low' }
                """);
        BoardVis board = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(board.columns).hasSize(3);
        assertThat(layout.width()).isCloseTo(888.0, offset(1e-6));
        assertThat(layout.height()).isCloseTo(200.0, offset(1e-6));

        ColumnVis todo = board.columns.get(0);
        ColumnVis progress = board.columns.get(1);
        ColumnVis done = board.columns.get(2);
        assertThat(joinText(todo.title)).isEqualTo("Todo");
        assertThat(joinText(progress.title)).isEqualTo("In Progress");
        assertThat(joinText(done.title)).isEqualTo("Done");
        for (int i = 0; i < board.columns.size(); i++) {
            ColumnVis column = board.columns.get(i);
            assertThat(column.rect.x()).isCloseTo(i * 304.0, offset(1e-6));
            assertThat(column.rect.y()).isCloseTo(0.0, offset(1e-6));
            assertThat(column.rect.width()).isCloseTo(280.0, offset(1e-6));
            assertThat(column.rect.height()).isCloseTo(200.0, offset(1e-6));
            assertThat(column.node.fill().color().hex()).isEqualTo(palette.clusterFill().hex());
            assertThat(column.node.stroke().color().hex()).isEqualTo(palette.clusterStroke().hex());
            assertThat(column.node.stroke().width()).isCloseTo(1.2, offset(1e-9));
            assertThat(column.title.bold()).isTrue();
            assertThat(column.title.fill().color().hex()).isEqualTo(palette.clusterText().hex());
            assertThat(column.separator).isNotNull();
            assertThat(column.separator.stroke().color().hex()).isEqualTo(palette.clusterStroke().hex());
            assertThat(column.separator.stroke().width()).isCloseTo(1.0, offset(1e-9));
            assertThat(column.separator.path().segments()).hasSize(2);
            Path.MoveTo start = (Path.MoveTo) column.separator.path().segments().get(0);
            Path.LineTo end = (Path.LineTo) column.separator.path().segments().get(1);
            assertThat(start.x()).isCloseTo(column.rect.x() + 12.0, offset(1e-6));
            assertThat(end.x()).isCloseTo(column.rect.x() + 268.0, offset(1e-6));
            assertThat(start.y()).isCloseTo(36.0, offset(1e-6));
            assertThat(end.y()).isCloseTo(36.0, offset(1e-6));
            assertThat(contains(column.rect, textBounds(column.title))).isTrue();
        }
        assertThat(todo.cards).hasSize(2);
        assertThat(progress.cards).hasSize(1);
        assertThat(done.cards).hasSize(1);
        CardVis docs = todo.cards.get(0);
        CardVis review = todo.cards.get(1);
        CardVis dev = progress.cards.get(0);
        CardVis release = done.cards.get(0);
        assertThat(joinText(docs.title)).isEqualTo("Create Documentation");
        assertThat(docs.metadata).extracting(KanbanLayoutTest::joinText)
                .containsExactly("assigned: knsv", "priority: High");
        assertThat(joinText(review.title)).isEqualTo("Review specification");
        assertThat(review.metadata).extracting(KanbanLayoutTest::joinText)
                .containsExactly("ticket: MC-2037");
        assertThat(joinText(dev.title)).isEqualTo("Implement layout");
        assertThat(release.metadata).extracting(KanbanLayoutTest::joinText)
                .containsExactly("priority: Very Low");

        assertThat(docs.rect.x()).isCloseTo(12.0, offset(1e-6));
        assertThat(docs.rect.y()).isCloseTo(48.0, offset(1e-6));
        assertThat(docs.rect.width()).isCloseTo(256.0, offset(1e-6));
        assertThat(docs.rect.height()).isCloseTo(72.0, offset(1e-6));
        assertThat(review.rect.y()).isCloseTo(docs.rect.bottom() + 12.0, offset(1e-6));
        assertThat(review.rect.height()).isCloseTo(56.0, offset(1e-6));
        assertThat(dev.rect.x()).isCloseTo(progress.rect.x() + 12.0, offset(1e-6));
        assertThat(dev.rect.y()).isCloseTo(48.0, offset(1e-6));
        assertThat(dev.rect.height()).isCloseTo(56.0, offset(1e-6));
        assertThat(release.rect.x()).isCloseTo(done.rect.x() + 12.0, offset(1e-6));

        for (ColumnVis column : board.columns) {
            for (CardVis card : column.cards) {
                assertThat(contains(column.rect, card.rect)).isTrue();
                assertThat(card.node.fill().color().hex()).isEqualTo(palette.nodeFill().hex());
                assertThat(card.node.stroke().color().hex()).isEqualTo(palette.nodeStroke().hex());
                assertThat(card.node.stroke().width()).isCloseTo(1.2, offset(1e-9));
                assertThat(card.title.fill().color().hex()).isEqualTo(palette.nodeText().hex());
                assertThat(card.title.fontSize()).isCloseTo(16.0, offset(1e-9));
                assertThat(card.title.bold()).isFalse();
                Rect titleBounds = textBounds(card.title);
                assertThat(contains(card.rect, titleBounds)).isTrue();
                assertThat(overlaps(titleBounds, textBounds(column.title))).isFalse();
                double separatorY = column.separator.path().segments().get(0) instanceof Path.MoveTo move
                        ? move.y() : 0.0;
                assertThat(titleBounds.y()).isGreaterThanOrEqualTo(separatorY - 1e-6);
                assertThat(textBounds(column.title).bottom()).isLessThanOrEqualTo(separatorY + 1e-6);
                double previousBottom = titleBounds.bottom();
                for (TextNode meta : card.metadata) {
                    assertThat(meta.fill().color().hex()).isEqualTo(palette.text().hex());
                    assertThat(meta.fontSize()).isCloseTo(12.0, offset(1e-9));
                    Rect metaBounds = textBounds(meta);
                    assertThat(contains(card.rect, metaBounds)).isTrue();
                    assertThat(metaBounds.y()).isGreaterThanOrEqualTo(previousBottom - 1e-6);
                    previousBottom = metaBounds.bottom();
                }
            }
            for (int i = 0; i < column.cards.size(); i++) {
                for (int j = i + 1; j < column.cards.size(); j++) {
                    assertThat(overlaps(column.cards.get(i).rect, column.cards.get(j).rect)).isFalse();
                }
            }
        }
        for (int i = 0; i < board.columns.size(); i++) {
            for (int j = i + 1; j < board.columns.size(); j++) {
                assertThat(overlaps(board.columns.get(i).rect, board.columns.get(j).rect)).isFalse();
            }
        }
    }

    @Test
    void wrapsLongColumnAndTaskTitlesWithCjk() {
        DiagramLayout layout = layout("""
                kanban
                  colA[とても長い列タイトルでカードの折り返しと列高さの増加を確認するためのタイトル]
                    task1[長い説明文をカード幅で折り返して高さが増えることを確認するためのタスクの説明です。さらに長い文章を追加して複数行になるようにします。]
                    task2[短い]@{ assigned: '山田 太郎', ticket: 'チケット-123' }
                  colB[Empty]
                """);
        BoardVis board = inspect(layout);
        assertThat(board.columns).hasSize(2);
        ColumnVis colA = board.columns.get(0);
        ColumnVis colB = board.columns.get(1);
        assertThat(colA.title.lines()).hasSizeGreaterThan(1);
        assertThat(colA.rect.height()).isGreaterThan(colB.rect.height() - 1e-9);
        assertThat(colA.rect.height()).isCloseTo(colB.rect.height(), offset(1e-6));
        assertThat(colA.cards).hasSize(2);
        CardVis task1 = colA.cards.get(0);
        CardVis task2 = colA.cards.get(1);
        assertThat(task1.title.lines()).hasSizeGreaterThan(1);
        assertThat(task1.rect.height()).isGreaterThan(task2.rect.height());
        assertThat(joinText(task2.metadata.get(0))).isEqualTo("assigned: 山田 太郎");
        assertThat(joinText(task2.metadata.get(1))).isEqualTo("ticket: チケット-123");
        for (ColumnVis column : board.columns) {
            assertThat(contains(column.rect, textBounds(column.title))).isTrue();
            for (CardVis card : column.cards) {
                assertThat(contains(column.rect, card.rect)).isTrue();
                assertThat(contains(card.rect, textBounds(card.title))).isTrue();
                for (TextNode meta : card.metadata) {
                    assertThat(contains(card.rect, textBounds(meta))).isTrue();
                }
                assertThat(card.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
                assertThat(card.rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
            }
        }
    }

    @Test
    void normalizesHtmlCjkWarningsAndKeepsDeterminism() {
        String source = """
                kanban
                  col[列 <b>見出し</b>]
                    task[タスク <i>説明</i>]@{ assigned: '担当 <b>者</b>', priority: 'Low' }
                    [別タスク]
                """;
        List<RenderWarning> warnings = new ArrayList<>();
        DiagramLayout first = layout(source, warnings);
        assertThat(warnings).extracting(RenderWarning::code)
                .containsExactly(WarningCodes.HTML_IGNORED, WarningCodes.HTML_IGNORED,
                        WarningCodes.HTML_IGNORED);
        BoardVis board = inspect(first);
        ColumnVis column = board.columns.get(0);
        assertThat(joinText(column.title)).isEqualTo("列 見出し");
        CardVis task = column.cards.get(0);
        assertThat(joinText(task.title)).isEqualTo("タスク 説明");
        assertThat(task.metadata).extracting(KanbanLayoutTest::joinText)
                .containsExactly("assigned: 担当 者", "priority: Low");
        assertThat(joinText(column.cards.get(1).title)).isEqualTo("別タスク");
        for (CardVis card : column.cards) {
            assertThat(contains(column.rect, card.rect)).isTrue();
            assertThat(contains(card.rect, textBounds(card.title))).isTrue();
            for (TextNode meta : card.metadata) {
                assertThat(contains(card.rect, textBounds(meta))).isTrue();
            }
        }
        DiagramLayout second = layout(source, new ArrayList<>());
        assertThat(second.width()).isEqualTo(first.width());
        assertThat(second.height()).isEqualTo(first.height());
        BoardVis secondBoard = inspect(second);
        assertThat(secondBoard.columns).hasSameSizeAs(board.columns);
        assertThat(secondBoard.columns.get(0).rect).isEqualTo(column.rect);
        assertThat(secondBoard.columns.get(0).cards).hasSameSizeAs(column.cards);
        for (int i = 0; i < column.cards.size(); i++) {
            assertThat(secondBoard.columns.get(0).cards.get(i).rect).isEqualTo(column.cards.get(i).rect);
            assertThat(joinText(secondBoard.columns.get(0).cards.get(i).title))
                    .isEqualTo(joinText(column.cards.get(i).title));
        }
    }

    @Test
    void handlesEmptyColumnsAndTabIndentation() {
        DiagramLayout layout = layout("""
                kanban
                	empty[Tabs]
                	done[Done]
                		task[Task]
                """);
        BoardVis board = inspect(layout);
        assertThat(board.columns).hasSize(2);
        ColumnVis empty = board.columns.get(0);
        ColumnVis done = board.columns.get(1);
        assertThat(joinText(empty.title)).isEqualTo("Tabs");
        assertThat(empty.cards).isEmpty();
        assertThat(done.cards).hasSize(1);
        assertThat(joinText(done.cards.get(0).title)).isEqualTo("Task");
        assertThat(empty.rect.x()).isCloseTo(0.0, offset(1e-6));
        assertThat(done.rect.x()).isCloseTo(304.0, offset(1e-6));
        assertThat(empty.rect.height()).isCloseTo(100.0, offset(1e-6));
        assertThat(done.rect.height()).isCloseTo(100.0, offset(1e-6));
        assertThat(layout.width()).isCloseTo(584.0, offset(1e-6));
        assertThat(layout.height()).isCloseTo(100.0, offset(1e-6));
        assertThat(contains(done.rect, done.cards.get(0).rect)).isTrue();
        assertThat(empty.separator).isNotNull();
        assertThat(done.separator).isNotNull();
    }
}
