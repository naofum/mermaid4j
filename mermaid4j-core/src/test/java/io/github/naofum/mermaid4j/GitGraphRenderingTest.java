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
import org.w3c.dom.Document;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GitGraphRenderingTest {

    private static final String SAMPLE = """
            ---
            title: Git 履歴
            ---
            gitGraph LR:
              commit id: "init"
              commit id: "feature" type: HIGHLIGHT tag: "v0.1"
              branch develop
              commit id: "dev-1"
              commit id: "dev-2" type: REVERSE
              checkout main
              commit id: "main-1"
              merge develop id: "merge-1" tag: "v0.2"
              cherry-pick id: "dev-1"
            """;

    @Test
    void rendersCommitsBranchesMergeTagsAndCherryPick() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render(SAMPLE);
        assertThat(d.type()).isEqualTo(DiagramType.GITGRAPH);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent()).isEqualTo("Git 履歴");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("main", "develop", "init", "feature", "v0.1", "dev-1", "dev-2", "main-1",
                "merge-1", "v0.2");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void supportsAllThreeOrientationsAndDefaultIsLr() throws Exception {
        String body = """
                  commit id: "a"
                  branch dev
                  commit id: "b"
                  checkout main
                  commit id: "c"
                """;
        MermaidDiagram lr = MermaidRenderer.create().render("gitGraph LR:\n" + body);
        MermaidDiagram tb = MermaidRenderer.create().render("gitGraph TB:\n" + body);
        MermaidDiagram bt = MermaidRenderer.create().render("gitGraph BT:\n" + body);
        MermaidDiagram def = MermaidRenderer.create().render("gitGraph\n" + body);
        assertThat(lr.width()).isGreaterThan(lr.height());
        assertThat(tb.height()).isGreaterThan(tb.width());
        assertThat(bt.height()).isGreaterThan(bt.width());
        assertThat(lr.svg()).isEqualTo(def.svg());
        for (MermaidDiagram d : List.of(lr, tb, bt)) {
            assertThat(d.warnings()).isEmpty();
            assertThat(TestSupport.allText(TestSupport.parse(d.svg()))).contains("main", "dev", "a", "b", "c");
            TestSupport.assertCompatibleSvg(d);
            TestSupport.assertPng(d.png(1.0), d.width(), d.height());
        }
    }

    @Test
    void defaultIdsAndAttributeOrderWork() throws Exception {
        String source = """
                gitGraph
                  commit tag: "v1" type: HIGHLIGHT id: "alpha"
                  commit
                  commit id:"C3"
                  commit
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("alpha", "C1", "C3", "C3_", "v1");
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void quotedNamesCjkAndEntityCodesAreHandled() throws Exception {
        String source = """
                gitGraph TB:
                  commit id: "開始" tag: "v1 #9829;"
                  branch "開発ブランチ"
                  commit id: "<b>太字</b>"
                  checkout main
                  merge "開発ブランチ"
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("開始", "v1 ♥", "開発ブランチ", "太字");
        assertThat(d.svg()).doesNotContain("<b>");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void cherryPickOfMergeCommitRequiresAndUsesParent() throws Exception {
        String base = """
                gitGraph
                  commit id: "a"
                  branch dev
                  commit id: "b"
                  branch feature
                  commit id: "f1"
                  checkout dev
                  merge feature id: "m"
                  commit id: "d2"
                  checkout main
                  commit id: "c"
                  cherry-pick id: "m"
                """;
        assertThatThrownBy(() -> MermaidRenderer.create().render(base))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("parent");
        MermaidDiagram ok = MermaidRenderer.create().render(
                base.replace("cherry-pick id: \"m\"", "cherry-pick id: \"m\" parent: \"b\""));
        assertThat(ok.warnings()).isEmpty();
        TestSupport.assertCompatibleSvg(ok);
        assertThat(TestSupport.allText(TestSupport.parse(ok.svg()))).contains("m");
    }

    @Test
    void invalidGitGraphInputsReportErrors() {
        List<String> invalid = List.of(
                "gitGraph\n",
                "gitGraph XX:\n  commit\n",
                "gitGraph LR: extra\n  commit\n",
                "gitGraph\n  commit type: MERGE\n",
                "gitGraph\n  commit foo: \"x\"\n",
                "gitGraph\n  commit id: \"a\"\n  commit id: \"a\"\n",
                "gitGraph\n  branch develop\n",
                "gitGraph\n  commit\n  branch develop\n  branch develop\n",
                "gitGraph\n  commit\n  checkout unknown\n",
                "gitGraph\n  commit\n  merge main\n",
                "gitGraph\n  commit\n  merge unknown\n",
                "gitGraph\n  commit\n  branch develop\n  merge develop\n",
                "gitGraph\n  commit\n  cherry-pick id: \"nope\"\n",
                "gitGraph\n  commit id: \"a\"\n  cherry-pick id: \"a\"\n",
                "gitGraph\n  commit\n  branch develop order: 1\n",
                "gitGraph\n  commit id: \"a\"\n  branch dev\n  commit id: \"b\"\n  checkout main\n  cherry-pick id: \"b\" parent: \"a\"\n",
                "gitGraph\n  commit\n  commit id: \"x\" id: \"y\"\n",
                "gitGraph\n  commit tag: \"v1\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(MermaidParseException.class);
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render("gitGraph\n  commit id: \"a\"\n  commit id: \"a\"\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Duplicate commit id")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> MermaidRenderer.create().render("gitGraph\n  commit\n  branch develop order: 1\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unsupported syntax");
    }

    @Test
    void minimalGitGraphWithSingleCommitRenders() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render("gitGraph\n  commit\n");
        assertThat(d.type()).isEqualTo(DiagramType.GITGRAPH);
        assertThat(d.warnings()).isEmpty();
        assertThat(TestSupport.allText(TestSupport.parse(d.svg()))).contains("main", "C0");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void unsupportedConfigKeysWarnAndAreIgnored() throws Exception {
        String plain = "gitGraph LR:\n  commit id: \"a\"\n  commit id: \"b\"\n";
        String configured = """
                ---
                config:
                  gitGraph:
                    showBranches: false
                    showCommitLabel: false
                  themeVariables:
                    git0: "#ff0000"
                ---
                """ + plain;
        MermaidRenderer renderer = MermaidRenderer.create();
        MermaidDiagram d = renderer.render(configured);
        assertThat(d.warnings()).extracting(RenderWarning::code)
                .contains(WarningCodes.CONFIG_UNKNOWN_KEY);
        assertThat(d.svg()).isEqualTo(renderer.render(plain).svg());
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void commitAndBranchLimitsAreEnforced() {
        StringBuilder commits = new StringBuilder("gitGraph\n");
        for (int i = 0; i < 1001; i++) {
            commits.append("  commit\n");
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(commits.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum commit count");

        StringBuilder branches = new StringBuilder("gitGraph\n  commit\n");
        for (int i = 0; i < 100; i++) {
            branches.append("  branch b").append(i).append('\n');
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(branches.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum branch count");
    }
}
