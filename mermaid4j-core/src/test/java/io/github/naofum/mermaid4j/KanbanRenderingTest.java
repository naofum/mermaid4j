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
package io.github.naofum.mermaid4j;

import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KanbanRenderingTest {

    private static final String SAMPLE = """
            ---
            title: 開発ボード
            ---
            kanban
              todo[Todo]
                docs[Create Documentation]@{ assigned: 'knsv', priority: 'High' }
                [Review specification]@{ ticket: MC-2037 }
              progress[In Progress]
                dev[Implement layout]@{ assigned: '山田', priority: 'Very High' }
              done[Done]
                release[Release]
            """;

    @Test
    void rendersColumnsTasksMetadataCjkAndPng() throws Exception {
        MermaidDiagram diagram = MermaidRenderer.create().render(SAMPLE);
        assertThat(diagram.type()).isEqualTo(DiagramType.KANBAN);
        assertThat(diagram.warnings()).isEmpty();
        var doc = TestSupport.parse(diagram.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent())
                .isEqualTo("開発ボード");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("Todo", "In Progress", "Done", "Create Documentation",
                "assigned: knsv", "priority: High", "Review specification", "ticket: MC-2037",
                "Implement layout", "assigned: 山田", "priority: Very High", "Release");
        assertThat(TestSupport.elementsByLocalName(doc, "path")).isNotEmpty();
        TestSupport.assertCompatibleSvg(diagram);
        TestSupport.assertPng(diagram.png(2.0), diagram.width() * 2, diagram.height() * 2);
    }

    @Test
    void bothHeadersShareOutputAndFrontMatterTitleIsUsed() throws Exception {
        String source = """
                kanban
                  todo[Todo]
                    task[Task]
                """;
        MermaidRenderer renderer = MermaidRenderer.create();
        MermaidDiagram plain = renderer.render(source);
        MermaidDiagram beta = renderer.render(source.replaceFirst("kanban", "KANBAN-BETA;"));
        assertThat(plain.type()).isEqualTo(DiagramType.KANBAN);
        assertThat(beta.type()).isEqualTo(DiagramType.KANBAN);
        assertThat(plain.svg()).isEqualTo(beta.svg());
        assertThat(plain.warnings()).isEmpty();
        TestSupport.assertCompatibleSvg(plain);
        TestSupport.assertPng(plain.png(1.0), plain.width(), plain.height());

        MermaidDiagram titled = renderer.render("---\ntitle: フロント\n---\n" + source);
        var doc = TestSupport.parse(titled.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent())
                .isEqualTo("フロント");
    }

    @Test
    void unknownConfigAndHtmlWarningsAreHandled() throws Exception {
        String plain = "---\ntitle: T\n---\nkanban\ntodo[Todo]\n  task[Task]\n";
        MermaidRenderer renderer = MermaidRenderer.create();
        MermaidDiagram configured = renderer.render("""
                ---
                title: T
                config:
                  kanban:
                    ticketBaseUrl: 'https://example.test/#TICKET#'
                  themeVariables:
                    kanbanColor: "#ff0000"
                ---
                kanban
                todo[Todo]
                  task[Task]
                """);
        assertThat(configured.warnings()).extracting(RenderWarning::code)
                .contains(WarningCodes.CONFIG_UNKNOWN_KEY);
        assertThat(configured.svg()).isEqualTo(renderer.render(plain).svg());

        MermaidDiagram html = renderer.render("""
                kanban
                col[列 <b>Bold</b>]
                  task[Task <i>Italic</i>]@{ assigned: '担当 <b>者</b>' }
                """);
        assertThat(html.warnings()).extracting(RenderWarning::code)
                .containsExactly(WarningCodes.HTML_IGNORED, WarningCodes.HTML_IGNORED,
                        WarningCodes.HTML_IGNORED);
        String text = TestSupport.allText(TestSupport.parse(html.svg()));
        assertThat(text).contains("列 Bold", "Task Italic", "assigned: 担当 者");
        assertThat(html.svg()).doesNotContain("<b>").doesNotContain("<i>");
        TestSupport.assertCompatibleSvg(html);
        TestSupport.assertPng(html.png(1.0), html.width(), html.height());
    }

    @Test
    void invalidSyntaxMetadataStylingAndLimitsAreReported() {
        List<String> invalid = List.of(
                "kanban extra\ncol\n",
                "kanban\n",
                "kanban\n    [Col]\n  [Less]\n",
                "kanban\ncol[Title\n",
                "kanban\ncol[]\n",
                "kanban\ncol @{priority: High}\n",
                "kanban\ncol\n  Task without brackets\n",
                "kanban\ncol\n  id[]\n",
                "kanban\ncol\n  id[Task] extra\n",
                "kanban\ncol\n  t[Task]@{}\n",
                "kanban\ncol\n  t[Task]@{ due: today }\n",
                "kanban\ncol\n  t[Task]@{ priority: urgent }\n",
                "kanban\ncol\n  t[Task]@{ assigned: a, assigned: b }\n",
                "kanban\ncol\n  t[Task]@{ assigned: 'abc }\n",
                "kanban\ncol\nstyle x fill:#fff\n",
                "kanban\ncol\nclick a\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(MermaidParseException.class);
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render("kanban\n  [Col]\n      [Deep]\n    [Mid]\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("indentation")
                .hasMessageContaining("line 4");
        assertThatThrownBy(() -> MermaidRenderer.create().render("kanban\ncol\n  t[Task]@{ due: today }\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unsupported kanban metadata key")
                .hasMessageContaining("line 3");
        assertThatThrownBy(() -> MermaidRenderer.create().render("kanban\ncol\nstyle x fill:#fff\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("style")
                .hasMessageContaining("line 3");
        assertThatThrownBy(() -> MermaidRenderer.create().render("kanban\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("no columns");

        StringBuilder columns = new StringBuilder("kanban\n");
        for (int i = 0; i < 101; i++) {
            columns.append("col").append(i).append('\n');
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(columns.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum column count");

        StringBuilder tasks = new StringBuilder("kanban\ncol\n");
        for (int i = 0; i < 1001; i++) {
            tasks.append("  t").append(i).append("[T").append(i).append("]\n");
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(tasks.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum task count");
    }
}
