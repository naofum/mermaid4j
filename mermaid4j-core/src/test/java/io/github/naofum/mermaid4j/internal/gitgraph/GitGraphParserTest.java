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
package io.github.naofum.mermaid4j.internal.gitgraph;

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

class GitGraphParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static GitGraphModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return GitGraphParser.parse(pre, ctx());
    }

    @Test
    void parsesOrientationsAndCommitGraph() {
        assertThat(parse("gitGraph\n  commit\n").orientation()).isEqualTo(GitGraphOrientation.LR);
        assertThat(parse("gitGraph LR:\n  commit\n").orientation()).isEqualTo(GitGraphOrientation.LR);
        assertThat(parse("gitGraph TB\n  commit\n").orientation()).isEqualTo(GitGraphOrientation.TB);
        assertThat(parse("gitGraph BT:\n  commit\n").orientation()).isEqualTo(GitGraphOrientation.BT);

        GitGraphModel model = parse("""
                gitGraph TB:
                  commit id: "a" tag: "v1"
                  commit type: HIGHLIGHT
                  branch dev
                  commit id: "b" type: REVERSE
                  checkout main
                  commit
                  merge dev id: "m" tag: "v2" type: HIGHLIGHT
                """);
        assertThat(model.branches()).extracting(GitBranch::name).containsExactly("main", "dev");
        assertThat(model.branches()).extracting(GitBranch::index).containsExactly(0, 1);
        List<GitCommit> commits = model.commits();
        assertThat(commits).hasSize(5);
        assertThat(commits.get(0).id()).isEqualTo("a");
        assertThat(commits.get(0).branchIndex()).isZero();
        assertThat(commits.get(0).parents()).isEmpty();
        assertThat(commits.get(0).tag()).isEqualTo("v1");
        assertThat(commits.get(0).type()).isEqualTo(GitCommitType.NORMAL);
        assertThat(commits.get(1).id()).isEqualTo("C1");
        assertThat(commits.get(1).parents()).containsExactly(0);
        assertThat(commits.get(1).type()).isEqualTo(GitCommitType.HIGHLIGHT);
        assertThat(commits.get(2).id()).isEqualTo("b");
        assertThat(commits.get(2).branchIndex()).isEqualTo(1);
        assertThat(commits.get(2).parents()).containsExactly(1);
        assertThat(commits.get(2).type()).isEqualTo(GitCommitType.REVERSE);
        assertThat(commits.get(3).id()).isEqualTo("C3");
        assertThat(commits.get(3).branchIndex()).isZero();
        assertThat(commits.get(3).parents()).containsExactly(1);
        GitCommit merge = commits.get(4);
        assertThat(merge.id()).isEqualTo("m");
        assertThat(merge.branchIndex()).isZero();
        assertThat(merge.parents()).containsExactly(3, 2);
        assertThat(merge.tag()).isEqualTo("v2");
        assertThat(merge.type()).isEqualTo(GitCommitType.HIGHLIGHT);
        assertThat(merge.line()).isEqualTo(8);
        assertThat(commits.get(0).line()).isEqualTo(2);
    }

    @Test
    void defaultIdsAvoidCollisionsAndQuotedEscapesWork() {
        GitGraphModel model = parse("""
                gitGraph
                  commit id: "C1"
                  commit
                  commit id:"C2"
                  commit
                  commit id: "a \\"b\\" \\\\ c"
                  branch "feature/one"
                  commit
                """);
        assertThat(model.commits()).extracting(GitCommit::id)
                .containsExactly("C1", "C1_", "C2", "C3", "a \"b\" \\ c", "C5");
        assertThat(model.branches()).extracting(GitBranch::name).containsExactly("main", "feature/one");
    }

    @Test
    void cherryPickNormalAndMergeParentRules() {
        GitGraphModel model = parse("""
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
                  cherry-pick id: "b"
                  cherry-pick id: "m" parent: "f1"
                """);
        List<GitCommit> commits = model.commits();
        GitCommit cp1 = commits.get(commits.size() - 2);
        assertThat(cp1.type()).isEqualTo(GitCommitType.CHERRY_PICK);
        assertThat(cp1.id()).isEqualTo("C6");
        assertThat(cp1.parents()).containsExactly(5);
        assertThat(cp1.cherrySourceIndex()).isEqualTo(1);
        GitCommit cp2 = commits.get(commits.size() - 1);
        assertThat(cp2.type()).isEqualTo(GitCommitType.CHERRY_PICK);
        assertThat(cp2.cherrySourceIndex()).isEqualTo(3);
        assertThat(cp2.parents()).containsExactly(6);

        String base = """
                gitGraph
                  commit id: "a"
                  branch dev
                  commit id: "b"
                  branch feature
                  commit id: "f1"
                  checkout dev
                  merge feature id: "m"
                  checkout main
                  commit id: "c"
                """;
        assertThatThrownBy(() -> parse(base + "  cherry-pick id: \"m\" parent: \"c\"\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("not a parent");
        assertThatThrownBy(() -> parse(base + "  cherry-pick id: \"m\" parent: \"zzz\"\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unknown parent");
        assertThatThrownBy(() -> parse(base + "  cherry-pick id: \"b\" parent: \"a\"\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("only valid");
        assertThatThrownBy(() -> parse(base + "  cherry-pick id: \"c\"\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("current branch");
        GitGraphModel picked = parse(base + "  cherry-pick id: \"b\"\n");
        GitCommit pickedCommit = picked.commits().get(picked.commits().size() - 1);
        assertThat(pickedCommit.type()).isEqualTo(GitCommitType.CHERRY_PICK);
        assertThat(pickedCommit.cherrySourceIndex()).isEqualTo(1);
    }

    @Test
    void invalidStatementsAndLimitsAreRejected() {
        assertThatThrownBy(() -> parse("gitGraph\n  commit\n  branch \"unterminated\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unterminated");
        assertThatThrownBy(() -> parse("gitGraph\n  commit id: \"\"\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("id is empty");
        assertThatThrownBy(() -> parse("gitGraph\n  commit tag: \"\"\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("tag is empty");
        assertThatThrownBy(() -> parse("gitGraph\n  commit\n  merge\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("source branch");
        assertThatThrownBy(() -> parse("gitGraph\n  commit\n  cherry-pick\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("requires id");
        assertThatThrownBy(() -> parse("gitGraph\n  unknown\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Invalid gitGraph statement");

        StringBuilder commits = new StringBuilder("gitGraph\n");
        for (int i = 0; i < 1001; i++) {
            commits.append("  commit\n");
        }
        assertThatThrownBy(() -> parse(commits.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum commit count");
    }
}
