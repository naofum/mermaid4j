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
package io.github.naofum.mermaid4j.internal.radar;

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

class RadarParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static RadarModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return RadarParser.parse(pre, ctx());
    }

    @Test
    void parsesAxesCurvesOptionsTitlesAndBothHeaders() {
        RadarModel model = parse("""
                radar
                  title Restaurant Comparison
                  axis food["Food Quality"], service["Service"], price["Price"]
                  axis ambiance["Ambiance"]
                  curve a["Restaurant A"]{4, 3, 2, 4}
                  curve b["Restaurant B"]{3, 4, 3, 3}, c{food: 1, service: 2, price: 3, ambiance: 4}
                  showLegend false
                  max 5
                  min 0
                  graticule polygon
                  ticks 4
                """);
        assertThat(model.title().text()).isEqualTo("Restaurant Comparison");
        assertThat(model.axes()).extracting(RadarAxis::id)
                .containsExactly("food", "service", "price", "ambiance");
        assertThat(model.axes()).extracting(a -> a.label().text())
                .containsExactly("Food Quality", "Service", "Price", "Ambiance");
        assertThat(model.curves()).hasSize(3);
        RadarCurve a = model.curves().get(0);
        assertThat(a.id()).isEqualTo("a");
        assertThat(a.label().text()).isEqualTo("Restaurant A");
        assertThat(a.values()).containsExactly(4.0, 3.0, 2.0, 4.0);
        assertThat(a.line()).isEqualTo(5);
        RadarCurve c = model.curves().get(2);
        assertThat(c.id()).isEqualTo("c");
        assertThat(c.label()).isNull();
        assertThat(c.values()).containsExactly(1.0, 2.0, 3.0, 4.0);
        assertThat(model.showLegend()).isFalse();
        assertThat(model.min()).isEqualTo(0.0);
        assertThat(model.max()).isEqualTo(5.0);
        assertThat(model.graticule()).isEqualTo(RadarGraticule.POLYGON);
        assertThat(model.ticks()).isEqualTo(4);

        RadarModel defaults = parse("""
                RADAR-BETA;
                  title "売上"
                  axis A, B, C
                  curve c1{1, 2, 3}
                """);
        assertThat(defaults.title().text()).isEqualTo("売上");
        assertThat(defaults.axes()).extracting(RadarAxis::id).containsExactly("A", "B", "C");
        assertThat(defaults.axes()).extracting(RadarAxis::label).containsOnlyNulls();
        assertThat(defaults.curves().get(0).values()).containsExactly(1.0, 2.0, 3.0);
        assertThat(defaults.showLegend()).isTrue();
        assertThat(defaults.min()).isEqualTo(0.0);
        assertThat(defaults.max()).isEqualTo(3.0);
        assertThat(defaults.graticule()).isEqualTo(RadarGraticule.CIRCLE);
        assertThat(defaults.ticks()).isEqualTo(5);

        RadarModel forward = parse("""
                radar
                  curve c{axis2: 2, axis1: 1, axis3: 3}
                  axis axis1["A"], axis2["B"], axis3["C"]
                """);
        assertThat(forward.curves().get(0).values()).containsExactly(1.0, 2.0, 3.0);
        assertThat(parse("radar\ntitle\naxis A, B, C\ncurve c{1,2,3}\n").title().text()).isEmpty();
        RadarModel escaped = parse("""
                radar
                  title "A \\"B\\" \\\\ C"
                  axis a["x\\"y"], b["p\\\\q"], c
                  curve c["n\\"m"]{1, 2, 3}
                """);
        assertThat(escaped.title().text()).isEqualTo("A \"B\" \\ C");
        assertThat(escaped.axes().get(0).label().text()).isEqualTo("x\"y");
        assertThat(escaped.axes().get(1).label().text()).isEqualTo("p\\q");
        assertThat(escaped.curves().get(0).label().text()).isEqualTo("n\"m");
    }

    @Test
    void invalidHeadersStatementsAxesCurvesAndOptionsAreRejected() {
        List<String> invalid = List.of(
                "radar extra\naxis A,B,C\ncurve c{1,2,3}\n",
                "other\naxis A,B,C\ncurve c{1,2,3}\n",
                "radar\naxis A,B\ncurve c{1,2}\n",
                "radar\naxis A,B,C\n",
                "radar\ncurve c{1,2,3}\n",
                "radar\naxis\ncurve c{1,2,3}\n",
                "radar\naxis A,,B,C\ncurve c{1,2,3}\n",
                "radar\naxis A,B,C,A\ncurve c{1,2,3}\n",
                "radar\naxis A[\"\"],B,C\ncurve c{1,2,3}\n",
                "radar\naxis A[\"x\"] trailing,B,C\ncurve c{1,2,3}\n",
                "radar\naxis A, B C, D\ncurve c{1,2,3}\n",
                "radar\naxis A,B,C\ncurve c{1,2}\n",
                "radar\naxis A,B,C\ncurve c{1,2,3}, c{4,5,6}\n",
                "radar\naxis A,B,C\ncurve c{}\n",
                "radar\naxis A,B,C\ncurve c{1,,3}\n",
                "radar\naxis A,B,C\ncurve c{1,x,3}\n",
                "radar\naxis A,B,C\ncurve c{1,NaN,3}\n",
                "radar\naxis A,B,C\ncurve c{1,Infinity,3}\n",
                "radar\naxis A,B,C\ncurve c{A: 1, B: 2}\n",
                "radar\naxis A,B,C\ncurve c{A: 1, B: 2, D: 3}\n",
                "radar\naxis A,B,C\ncurve c{A: 1, A: 2, B: 3}\n",
                "radar\naxis A,B,C\ncurve c{A: 1, B: 2, C: 3, 4}\n",
                "radar\naxis A,B,C\ncurve c{A: 1, B: 2, C: x}\n",
                "radar\naxis A,B,C\ncurve c{1,2,3} extra\n",
                "radar\naxis A,B,C\ncurve c[1,2,3]\n",
                "radar\naxis A,B,C\ncurve [\"L\"]{1,2,3}\n",
                "radar\naxis A,B,C\ncurve c{1,2,3}\nshowLegend maybe\n",
                "radar\naxis A,B,C\ncurve c{1,2,3}\ngraticule square\n",
                "radar\naxis A,B,C\ncurve c{1,2,3}\nticks 0\n",
                "radar\naxis A,B,C\ncurve c{1,2,3}\nticks x\n",
                "radar\naxis A,B,C\ncurve c{1,2,3}\nmin 5\nmax 1\n",
                "radar\naxis A,B,C\ncurve c{1,2,3}\nmin NaN\n",
                "radar\naxis A,B,C\ncurve c{1,2,3}\nmax 1,2\n",
                "radar\naxis A,B,C\ncurve c{1,2,3}\nunknown 1\n",
                "radar\naxis A,B,C\ncurve \"bad\"{1,2,3}\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> parse(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(InternalParseException.class);
        }
        assertThatThrownBy(() -> parse("radar\naxis A,B,C\ncurve c{1,2}\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("does not match")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> parse("radar\naxis A,B,C\ncurve c{A: 1, B: 2}\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("missing axis: C");
        assertThatThrownBy(() -> parse("radar\naxis A,B,C\ncurve c{1,2,3}\nticks 51\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum tick count");
    }

    @Test
    void limitsAreEnforced() {
        StringBuilder axes = new StringBuilder("radar\naxis ");
        for (int i = 0; i < 100; i++) {
            if (i > 0) {
                axes.append(',');
            }
            axes.append('a').append(i);
        }
        axes.append("\ncurve c{");
        axes.append("1,".repeat(99)).append("1}\n");
        RadarModel atLimit = parse(axes.toString());
        assertThat(atLimit.axes()).hasSize(100);
        assertThat(atLimit.curves().get(0).values()).hasSize(100);
        StringBuilder tooManyAxes = new StringBuilder("radar\naxis ");
        for (int i = 0; i < 101; i++) {
            if (i > 0) {
                tooManyAxes.append(',');
            }
            tooManyAxes.append('a').append(i);
        }
        tooManyAxes.append("\ncurve c{1}\n");
        String tooManySource = tooManyAxes.toString();
        assertThatThrownBy(() -> parse(tooManySource))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum axis count");

        StringBuilder curves = new StringBuilder("radar\naxis A,B,C\n");
        for (int i = 0; i < 100; i++) {
            curves.append("curve c").append(i).append("{1,2,3}\n");
        }
        assertThat(parse(curves.toString()).curves()).hasSize(100);
        assertThatThrownBy(() -> parse(curves + "curve extra{1,2,3}\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum curve count");
        assertThat(parse("radar\naxis A,B,C\ncurve c{1,2,3}\nticks 50\n").ticks()).isEqualTo(50);
    }
}
