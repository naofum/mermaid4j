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
package io.github.naofum.mermaid4j.internal.quadrant;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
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

class QuadrantParserTest {

    private static RenderContext ctx(List<RenderWarning> warnings) {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), warnings, Long.MAX_VALUE);
    }

    private static QuadrantModel parse(String source) {
        return parse(source, new ArrayList<>());
    }

    private static QuadrantModel parse(String source, List<RenderWarning> warnings) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return QuadrantParser.parse(pre, ctx(warnings));
    }

    @Test
    void parsesTitleAxesQuadrantsPointsAndClassDefs() {
        QuadrantModel model = parse("""
                quadrantChart
                  title 最初
                  title: 最後
                  x-axis 低い --> 高い
                  y-axis 下 --> "上 ❤"
                  quadrant-1 右上
                  quadrant-2 左上
                  quadrant-2 左上2
                  quadrant-3 左下
                  quadrant-4 右下
                  Point A: [0.25, 0.75]
                  Point B:::cls: [0.75, 0.25] color: #ff3300, radius: 12px, stroke-color: rgb(1, 2, 3), stroke-width: 2
                  Point C:::cl: [0, 1]
                  classDef cls color: #109060, radius: 7, stroke-color: #310085, stroke-width: 2px
                  classDef cl color: #0000ff
                """);
        assertThat(model.title()).isEqualTo("最後");
        assertThat(model.xLeft().text()).isEqualTo("低い");
        assertThat(model.xRight().text()).isEqualTo("高い");
        assertThat(model.yBottom().text()).isEqualTo("下");
        assertThat(model.yTop().text()).isEqualTo("上 ❤");
        assertThat(model.quadrant1().text()).isEqualTo("右上");
        assertThat(model.quadrant2().text()).isEqualTo("左上2");
        assertThat(model.quadrant3().text()).isEqualTo("左下");
        assertThat(model.quadrant4().text()).isEqualTo("右下");
        assertThat(model.points()).hasSize(3);
        QuadrantPoint a = model.points().get(0);
        assertThat(a.label()).isEqualTo("Point A");
        assertThat(a.x()).isEqualTo(0.25);
        assertThat(a.y()).isEqualTo(0.75);
        assertThat(a.className()).isNull();
        assertThat(a.directStyle()).isSameAs(QuadrantPointStyle.EMPTY);
        assertThat(a.line()).isEqualTo(11);
        assertThat(a.column()).isEqualTo(3);
        QuadrantPoint b = model.points().get(1);
        assertThat(b.className()).isEqualTo("cls");
        assertThat(b.directStyle().fill().hex()).isEqualTo("#ff3300");
        assertThat(b.directStyle().radius()).isEqualTo(12.0);
        assertThat(b.directStyle().strokeColor().hex()).isEqualTo("#010203");
        assertThat(b.directStyle().strokeWidth()).isEqualTo(2.0);
        assertThat(model.points().get(2).className()).isEqualTo("cl");
        assertThat(model.points().get(2).x()).isEqualTo(0.0);
        assertThat(model.points().get(2).y()).isEqualTo(1.0);
        assertThat(model.classDefs()).containsOnlyKeys("cls", "cl");
        assertThat(model.classDefs().get("cls").fill().hex()).isEqualTo("#109060");
        assertThat(model.classDefs().get("cls").radius()).isEqualTo(7.0);
        assertThat(model.classDefs().get("cls").strokeColor().hex()).isEqualTo("#310085");
        assertThat(model.classDefs().get("cls").strokeWidth()).isEqualTo(2.0);
        assertThat(model.classDefs().get("cl").fill().hex()).isEqualTo("#0000ff");
    }

    @Test
    void parsesAxisFormsQuotesDuplicatesAndDefaults() {
        QuadrantModel escaped = parse("""
                quadrantChart
                  x-axis "Left \\"A\\"" --> Right
                  y-axis OnlyBottom
                """);
        assertThat(escaped.title()).isNull();
        assertThat(escaped.xLeft().text()).isEqualTo("Left \"A\"");
        assertThat(escaped.xRight().text()).isEqualTo("Right");
        assertThat(escaped.yBottom().text()).isEqualTo("OnlyBottom");
        assertThat(escaped.yTop()).isNull();
        assertThat(escaped.quadrant1()).isNull();
        assertThat(escaped.points()).isEmpty();

        QuadrantModel duplicate = parse("""
                quadrantChart
                  x-axis A --> B
                  x-axis C
                  y-axis D --> E
                  y-axis F
                  title
                """);
        assertThat(duplicate.xLeft().text()).isEqualTo("C");
        assertThat(duplicate.xRight()).isNull();
        assertThat(duplicate.yBottom().text()).isEqualTo("F");
        assertThat(duplicate.yTop()).isNull();
        assertThat(duplicate.title()).isEmpty();

        QuadrantModel minimal = parse("quadrantChart\n");
        assertThat(minimal.xLeft()).isNull();
        assertThat(minimal.points()).isEmpty();
    }

    @Test
    void styleWarningsAndUnknownClassAreReported() {
        List<RenderWarning> warnings = new ArrayList<>();
        QuadrantModel model = parse("""
                quadrantChart
                  Point A: [0.5, 0.5] color: notacolor, radius: 0, stroke-width: -1, unknown: x, radius: 10,
                  Point B:::missing: [0.2, 0.3]
                  classDef empty
                """, warnings);
        assertThat(model.points().get(0).directStyle().radius()).isEqualTo(10.0);
        assertThat(model.points().get(0).directStyle().fill()).isNull();
        assertThat(model.points().get(0).directStyle().strokeWidth()).isNull();
        assertThat(model.classDefs()).containsKey("empty");
        assertThat(warnings).extracting(RenderWarning::code)
                .contains(WarningCodes.STYLE_UNSUPPORTED, WarningCodes.REFERENCE_UNKNOWN);
        assertThat(warnings.stream().filter(w -> w.code().equals(WarningCodes.STYLE_UNSUPPORTED)).count())
                .isGreaterThanOrEqualTo(5);
    }

    @Test
    void invalidInputsAreRejectedWithPosition() {
        List<String> invalid = List.of(
                "quadrantChart extra\n",
                "quadrantChart\n  x-axis\n",
                "quadrantChart\n  x-axis --> Right\n",
                "quadrantChart\n  x-axis Left -->\n",
                "quadrantChart\n  x-axis \"unterminated\n",
                "quadrantChart\n  x-axis \"Left\" extra\n",
                "quadrantChart\n  y-axis \"unterminated --> Top\n",
                "quadrantChart\n  quadrant-5 Unknown\n",
                "quadrantChart\n  quadrant-10 Unknown\n",
                "quadrantChart\n  quadrant-1\n",
                "quadrantChart\n  Point A [0.5, 0.5]\n",
                "quadrantChart\n  : [0.5, 0.5]\n",
                "quadrantChart\n  Point A: 0.5, 0.5\n",
                "quadrantChart\n  Point A: [0.5]\n",
                "quadrantChart\n  Point A: [0.5, 0.5\n",
                "quadrantChart\n  Point A: [ , 0.5]\n",
                "quadrantChart\n  Point A: [abc, 0.5]\n",
                "quadrantChart\n  Point A: [-0.1, 0.5]\n",
                "quadrantChart\n  Point A: [0.5, 1.1]\n",
                "quadrantChart\n  Point A: [NaN, 0.5]\n",
                "quadrantChart\n  Point A: [Infinity, 0.5]\n",
                "quadrantChart\n  Point::: : [0.5, 0.5]\n",
                "quadrantChart\n  Point:::a b: [0.5, 0.5]\n",
                "quadrantChart\n  classDef\n",
                "quadrantChart\n  unknown line\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> parse(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(InternalParseException.class);
        }
        assertThatThrownBy(() -> parse("""
                quadrantChart
                  Point A: [0.5, 0.5]
                  Point B: [1.5, 0.5]
                """))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("between 0 and 1")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(3));
    }

    @Test
    void limitsAreEnforcedAndBoundariesAccepted() {
        StringBuilder points = new StringBuilder("quadrantChart\n");
        for (int i = 0; i < 1_000; i++) {
            points.append("  P").append(i).append(": [0.5, 0.5]\n");
        }
        assertThat(parse(points.toString()).points()).hasSize(1_000);
        assertThatThrownBy(() -> parse(points + "  P1000: [0.5, 0.5]\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum point count");

        StringBuilder classes = new StringBuilder("quadrantChart\n");
        for (int i = 0; i < 200; i++) {
            classes.append("  classDef c").append(i).append(" color: #109060\n");
        }
        assertThat(parse(classes.toString()).classDefs()).hasSize(200);
        assertThatThrownBy(() -> parse(classes + "  classDef c200 color: #109060\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum class definition count");
    }
}
