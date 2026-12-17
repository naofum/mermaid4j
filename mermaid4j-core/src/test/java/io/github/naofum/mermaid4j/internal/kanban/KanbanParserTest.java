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

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KanbanParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static KanbanModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return KanbanParser.parse(pre, ctx());
    }

    @Test
    void parsesColumnsTasksMetadataCommentsIndentAndDuplicates() {
        KanbanModel model = parse("""
                KANBAN-BETA;
                  todo[Todo] %% column comment
                    docs[Create Documentation]@{ assigned: 'knsv', priority: 'High' } %% task comment
                    [Review specification]@{ ticket: MC-2037 }
                  [In progress]
                    id6[Long description]@{ priority: 'very low', assigned: "K.S" }
                  Done
                    id5[define getData]
                    id3[Update DB function]@{ ticket: 'MC-2037', assigned: knsv, priority: HIGH }
                  id12[Can't reproduce]
                    id3[Weird flickering in Firefox]
                """);
        assertThat(model.columns()).hasSize(4);
        KanbanColumn todo = model.columns().get(0);
        assertThat(todo.id()).isEqualTo("todo");
        assertThat(todo.title()).isEqualTo("Todo");
        assertThat(todo.line()).isEqualTo(2);
        assertThat(todo.column()).isEqualTo(3);
        assertThat(todo.tasks()).hasSize(2);
        KanbanTask docs = todo.tasks().get(0);
        assertThat(docs.id()).isEqualTo("docs");
        assertThat(docs.title()).isEqualTo("Create Documentation");
        assertThat(docs.metadata()).containsExactly(
                new KanbanMetadata("assigned", "knsv"),
                new KanbanMetadata("priority", "High"));
        KanbanTask review = todo.tasks().get(1);
        assertThat(review.id()).isNull();
        assertThat(review.title()).isEqualTo("Review specification");
        assertThat(review.metadata()).containsExactly(new KanbanMetadata("ticket", "MC-2037"));

        KanbanColumn progress = model.columns().get(1);
        assertThat(progress.id()).isNull();
        assertThat(progress.title()).isEqualTo("In progress");
        assertThat(progress.tasks().get(0).metadata()).containsExactly(
                new KanbanMetadata("priority", "Very Low"),
                new KanbanMetadata("assigned", "K.S"));

        KanbanColumn done = model.columns().get(2);
        assertThat(done.id()).isNull();
        assertThat(done.title()).isEqualTo("Done");
        assertThat(done.tasks()).hasSize(2);
        assertThat(done.tasks().get(1).metadata()).containsExactly(
                new KanbanMetadata("ticket", "MC-2037"),
                new KanbanMetadata("assigned", "knsv"),
                new KanbanMetadata("priority", "High"));

        KanbanColumn cant = model.columns().get(3);
        assertThat(cant.id()).isEqualTo("id12");
        assertThat(cant.title()).isEqualTo("Can't reproduce");
        assertThat(cant.tasks().get(0).id()).isEqualTo("id3");
        assertThat(model.columns().get(0).tasks().get(0).line()).isEqualTo(3);
        assertThat(model.columns().get(0).tasks().get(0).column()).isEqualTo(5);

        KanbanModel tabs = parse("kanban\n\tcol[Col]\n\t\ttask[Task]\n");
        assertThat(tabs.columns().get(0).title()).isEqualTo("Col");
        assertThat(tabs.columns().get(0).tasks().get(0).title()).isEqualTo("Task");

        KanbanModel quotes = parse("""
                kanban
                col
                  t[T]@{ assigned: 'O\\'Brien', ticket: "A\\\\B" }
                """);
        assertThat(quotes.columns().get(0).tasks().get(0).metadata()).containsExactly(
                new KanbanMetadata("assigned", "O'Brien"),
                new KanbanMetadata("ticket", "A\\B"));

        KanbanModel comments = parse("""
                kanban
                col[Title %% kept] %% removed
                  t[Task] %% removed
                """);
        assertThat(comments.columns().get(0).title()).isEqualTo("Title %% kept");
        assertThat(comments.columns().get(0).tasks().get(0).title()).isEqualTo("Task");

        KanbanModel emptyColumn = parse("kanban\ncol[Empty]\n");
        assertThat(emptyColumn.columns()).hasSize(1);
        assertThat(emptyColumn.columns().get(0).tasks()).isEmpty();
    }

    @Test
    void rejectsInvalidSyntaxMetadataAndStyling() {
        List<String> invalid = List.of(
                "kanban extra\ncol\n",
                "other\ncol\n",
                "kanban\n",
                "kanban\n    [Col]\n  [Less]\n",
                "kanban\n  [Col]\n      [Deep]\n    [Mid]\n",
                "kanban\n  [Col]\n    [Task]\n      [Deeper]\n",
                "kanban\ncol[Title\n",
                "kanban\ncol[]\n",
                "kanban\n[   ]\n",
                "kanban\ncol[Title] extra\n",
                "kanban\ncol[Title]@{ priority: High }\n",
                "kanban\ncol @{priority: High}\n",
                "kanban\ncol\n  Task without brackets\n",
                "kanban\ncol\n  id[]\n",
                "kanban\ncol\n  id[Task] extra\n",
                "kanban\ncol\n  my id[Task]\n",
                "kanban\nmy id[Col]\n",
                "kanban\ncol\n  t[Task]@{}\n",
                "kanban\ncol\n  t[Task]@{ assigned: x\n",
                "kanban\ncol\n  t[Task]@{ assigned: x, }\n",
                "kanban\ncol\n  t[Task]@{ assigned x }\n",
                "kanban\ncol\n  t[Task]@{ : x }\n",
                "kanban\ncol\n  t[Task]@{ assigned: }\n",
                "kanban\ncol\n  t[Task]@{ due: today }\n",
                "kanban\ncol\n  t[Task]@{ assigned: a, assigned: b }\n",
                "kanban\ncol\n  t[Task]@{ priority: urgent }\n",
                "kanban\ncol\n  t[Task]@{ assigned: 'abc }\n",
                "kanban\ncol\n  t[Task]@{ ticket: \"MC-1 }\n",
                "kanban\ncol\n  t[Task]@{ assigned: 'a' b }\n",
                "kanban\ncol\n  t[Task]@{ assigned: '' }\n",
                "kanban\ncol\n  t[Task]@{ assigned: a } extra\n",
                "kanban\ncol\nstyle x fill:#fff\n",
                "kanban\ncol\n  t[Task]@{ assigned: a }\nclassDef c fill:#fff\n",
                "kanban\ncol\n  t[Task]@{ assigned: a }\nclick a\n",
                "kanban\naccTitle: X\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> parse(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(InternalParseException.class);
        }
        assertThatThrownBy(() -> parse("kanban\n  col\nstyle x fill:#fff\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("style")
                .satisfies(e -> {
                    assertThat(((InternalParseException) e).line()).isEqualTo(3);
                    assertThat(((InternalParseException) e).column()).isEqualTo(1);
                });
        assertThatThrownBy(() -> parse("kanban\n  [Col]\n      [Deep]\n    [Mid]\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("indentation")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(4));
        assertThatThrownBy(() -> parse("kanban\ncol\n  t[Task]@{ due: today }\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unsupported kanban metadata key")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> parse("kanban\ncol\n  t[Task]@{ priority: urgent }\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Kanban priority");
    }

    @Test
    void limitsAreEnforced() {
        StringBuilder columns = new StringBuilder("kanban\n");
        for (int i = 0; i < 100; i++) {
            columns.append("col").append(i).append('\n');
        }
        assertThat(parse(columns.toString()).columns()).hasSize(100);
        assertThatThrownBy(() -> parse(columns + "extra\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum column count");

        StringBuilder tasks = new StringBuilder("kanban\ncol\n");
        for (int i = 0; i < 1000; i++) {
            tasks.append("  t").append(i).append("[T").append(i).append("]\n");
        }
        assertThat(parse(tasks.toString()).columns().get(0).tasks()).hasSize(1000);
        assertThatThrownBy(() -> parse(tasks + "  extra[T]\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum task count");
    }
}
