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

class TimelineParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static TimelineModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return TimelineParser.parse(pre, ctx());
    }

    @Test
    void parsesDirectionsTitleSectionsAndContinuationEvents() {
        assertThat(parse("timeline\n  p : e\n").direction()).isEqualTo(TimelineDirection.LR);
        assertThat(parse("timeline LR\n  p : e\n").direction()).isEqualTo(TimelineDirection.LR);
        assertThat(parse("TIMELINE td;\n  p : e\n").direction()).isEqualTo(TimelineDirection.TD);

        TimelineModel model = parse("""
                timeline TD
                  title 最初
                  title: 最後
                  pre : e0
                  section 2000年代
                    2002 : A : B
                         : C
                    2004 : D
                  section empty
                  section 2010年代
                    2015 : E
                """);
        assertThat(model.direction()).isEqualTo(TimelineDirection.TD);
        assertThat(model.title()).isEqualTo("最後");
        assertThat(model.sections()).extracting(TimelineSection::name)
                .containsExactly("", "2000年代", "empty", "2010年代");
        TimelineSection defaultSection = model.sections().get(0);
        assertThat(defaultSection.periods()).hasSize(1);
        assertThat(defaultSection.periods().get(0).label()).isEqualTo("pre");
        assertThat(defaultSection.periods().get(0).events()).extracting(TimelineEvent::text)
                .containsExactly("e0");
        TimelineSection first = model.sections().get(1);
        assertThat(first.periods()).extracting(TimelinePeriod::label).containsExactly("2002", "2004");
        assertThat(first.periods().get(0).events()).extracting(TimelineEvent::text)
                .containsExactly("A", "B", "C");
        assertThat(first.periods().get(0).line()).isEqualTo(6);
        assertThat(first.periods().get(0).column()).isEqualTo(5);
        assertThat(first.periods().get(0).events().get(2).line()).isEqualTo(7);
        assertThat(first.periods().get(0).events().get(2).column()).isEqualTo(10);
        assertThat(first.periods().get(1).events()).extracting(TimelineEvent::text).containsExactly("D");
        assertThat(model.sections().get(2).periods()).isEmpty();
        assertThat(model.sections().get(3).periods().get(0).events()).extracting(TimelineEvent::text)
                .containsExactly("E");
    }

    @Test
    void parsesTitleFormsAndDefaults() {
        assertThat(parse("timeline\n  2002 : a\n").title()).isNull();
        assertThat(parse("timeline\n  title 年表\n  2002 : a\n").title()).isEqualTo("年表");
        assertThat(parse("timeline\n  title: 年表\n  2002 : a\n").title()).isEqualTo("年表");
        assertThat(parse("timeline\n  title:年表\n  2002 : a\n").title()).isEqualTo("年表");
        assertThat(parse("timeline\n  title : 年表\n  2002 : a\n").title()).isEqualTo("年表");
        assertThat(parse("timeline\n  title\n  2002 : a\n").title()).isEmpty();
        assertThat(parse("timeline\n  title:\n  2002 : a\n").title()).isEmpty();
        TimelineModel multi = parse("""
                timeline
                  title 一つ目
                  title 二つ目
                  2002 : a
                """);
        assertThat(multi.title()).isEqualTo("二つ目");
    }

    @Test
    void continuationLinesAddMultipleEventsAndKeepSectionBoundaries() {
        TimelineModel model = parse("""
                timeline LR
                  section S
                    2002 : a
                         : b : c
                  section T
                    2004 : d
                """);
        assertThat(model.sections().get(0).periods().get(0).events()).extracting(TimelineEvent::text)
                .containsExactly("a", "b", "c");
        assertThat(model.sections().get(1).periods().get(0).events()).extracting(TimelineEvent::text)
                .containsExactly("d");
    }

    @Test
    void invalidInputsAreRejectedWithPosition() {
        assertThatThrownBy(() -> parse("timeline\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("no time periods");
        assertThatThrownBy(() -> parse("timeline TB\n  p : e\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unknown timeline direction");
        assertThatThrownBy(() -> parse("timeline LR extra\n  p : e\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unexpected token");
        assertThatThrownBy(() -> parse("timeline\n  section\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("section requires a name");
        assertThatThrownBy(() -> parse("timeline\n  : event\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("continuation requires a preceding time period");
        assertThatThrownBy(() -> parse("timeline\n  section s\n  : event\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("continuation requires a preceding time period");
        assertThatThrownBy(() -> parse("timeline\n  2002 : a\n  2004\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("requires ':' and event")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> parse("timeline\n  2002 :\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("event is empty");
        assertThatThrownBy(() -> parse("timeline\n  2002 : a :\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("event is empty");
        assertThatThrownBy(() -> parse("timeline\n  2002 : a\n  :\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("event is empty");
    }

    @Test
    void limitsAreEnforcedAndBoundariesAccepted() {
        StringBuilder periods = new StringBuilder("timeline\n");
        for (int i = 0; i < 500; i++) {
            periods.append("  p").append(i).append(" : e\n");
        }
        assertThat(parse(periods.toString()).sections().get(0).periods()).hasSize(500);
        periods.append("  p500 : e\n");
        assertThatThrownBy(() -> parse(periods.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum period count");

        StringBuilder events = new StringBuilder("timeline\n  p : e");
        for (int i = 0; i < 999; i++) {
            events.append(" : e");
        }
        assertThat(parse(events + "\n").sections().get(0).periods().get(0).events()).hasSize(1_000);
        assertThatThrownBy(() -> parse(events + " : e\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum event count");

        StringBuilder sections = new StringBuilder("timeline\n");
        for (int i = 0; i < 100; i++) {
            sections.append("  section s").append(i).append('\n');
        }
        sections.append("  p : e\n");
        assertThat(parse(sections.toString()).sections()).hasSize(100);
        assertThatThrownBy(() -> parse("timeline\n" + "  section s\n".repeat(101)))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum section count");
    }
}
