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

class JourneyParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static JourneyModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return JourneyParser.parse(pre, ctx());
    }

    @Test
    void parsesTitleSectionsTasksActorsAndDefaultSection() {
        JourneyModel model = parse("""
                journey
                  title 最初のタイトル
                  subject: 5: 自分
                  section 出社
                    お茶を入れる: 5: 自分
                    仕事をする: 1: 自分, 猫
                  section 空
                  section 帰宅
                    title: 最後のタイトル
                    座る: 4: 自分, 同僚, 上司
                """);
        assertThat(model.title()).isEqualTo("最後のタイトル");
        assertThat(model.sections()).hasSize(4);
        JourneySection def = model.sections().get(0);
        assertThat(def.name()).isEmpty();
        assertThat(def.tasks()).hasSize(1);
        assertThat(def.tasks().get(0).title()).isEqualTo("subject");
        assertThat(def.tasks().get(0).score()).isEqualTo(5);
        assertThat(def.tasks().get(0).actors()).containsExactly("自分");
        JourneySection first = model.sections().get(1);
        assertThat(first.name()).isEqualTo("出社");
        assertThat(first.tasks()).hasSize(2);
        assertThat(first.tasks().get(1).title()).isEqualTo("仕事をする");
        assertThat(first.tasks().get(1).score()).isEqualTo(1);
        assertThat(first.tasks().get(1).actors()).containsExactly("自分", "猫");
        assertThat(model.sections().get(2).name()).isEqualTo("空");
        assertThat(model.sections().get(2).tasks()).isEmpty();
        JourneySection last = model.sections().get(3);
        assertThat(last.name()).isEqualTo("帰宅");
        assertThat(last.tasks().get(0).actors()).containsExactly("自分", "同僚", "上司");
    }

    @Test
    void emptyTitleLineSuppressesTitleAndAbsentTitleIsNull() {
        JourneyModel absent = parse("journey\n  A: 1: X\n");
        assertThat(absent.title()).isNull();
        JourneyModel empty = parse("journey\n  title:\n  A: 1: X\n");
        assertThat(empty.title()).isEqualTo("");
        JourneyModel spaced = parse("journey\n  title   \n  A: 1: X\n");
        assertThat(spaced.title()).isEqualTo("");
    }

    @Test
    void invalidJourneyStructureIsRejectedWithLine() {
        assertThatThrownBy(() -> parse("journey\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("no tasks");
        assertThatThrownBy(() -> parse("journey\n  T: 3\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("score and actors");
        assertThatThrownBy(() -> parse("journey\n  T: 6: A\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("between 1 and 5");
        assertThatThrownBy(() -> parse("journey\n  T: 1: A, , B\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("actor is empty");
        assertThatThrownBy(() -> parse("journey\n  section \n    T: 1: A\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("section requires a name");
    }

    @Test
    void limitsThrowRenderExceptions() {
        StringBuilder tasks = new StringBuilder("journey\n");
        for (int i = 0; i < 501; i++) {
            tasks.append("  T").append(i).append(": 1: A\n");
        }
        assertThatThrownBy(() -> parse(tasks.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum task count");
    }
}
