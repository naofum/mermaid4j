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
package io.github.naofum.mermaid4j.internal.xychart;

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

class XychartParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static XychartModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return XychartParser.parse(pre, ctx());
    }

    @Test
    void parsesHeadersAxesSeriesTitlesAndOrientations() {
        XychartModel model = parse("""
                xychart
                  title "Sales Revenue"
                  x-axis "Quarter" [Q1, "Q2, Spring", Q3]
                  y-axis "Revenue (in $)" 4000 --> 11000
                  bar "Sales" [5000, 6000, 7500]
                  line [5000, 6000, 7500]
                """);
        assertThat(model.horizontal()).isFalse();
        assertThat(model.title().text()).isEqualTo("Sales Revenue");
        assertThat(model.xTitle().text()).isEqualTo("Quarter");
        assertThat(model.xNumeric()).isFalse();
        assertThat(model.categories()).extracting(XychartText::text)
                .containsExactly("Q1", "Q2, Spring", "Q3");
        assertThat(model.yTitle().text()).isEqualTo("Revenue (in $)");
        assertThat(model.yMin()).isEqualTo(4000.0);
        assertThat(model.yMax()).isEqualTo(11000.0);
        assertThat(model.plots()).hasSize(2);
        XychartPlot bar = model.plots().get(0);
        assertThat(bar.kind()).isEqualTo(XychartPlotKind.BAR);
        assertThat(bar.name().text()).isEqualTo("Sales");
        assertThat(bar.values()).containsExactly(5000.0, 6000.0, 7500.0);
        assertThat(bar.line()).isEqualTo(5);
        XychartPlot line = model.plots().get(1);
        assertThat(line.kind()).isEqualTo(XychartPlotKind.LINE);
        assertThat(line.name()).isNull();
        assertThat(line.values()).containsExactly(5000.0, 6000.0, 7500.0);

        XychartModel numeric = parse("""
                XYCHART-BETA horizontal;
                  title "Trend"
                  x-axis "Time" 0 --> 10
                  line "A" [+1.3, .6, 2.4, -.34]
                """);
        assertThat(numeric.horizontal()).isTrue();
        assertThat(numeric.title().text()).isEqualTo("Trend");
        assertThat(numeric.xNumeric()).isTrue();
        assertThat(numeric.xTitle().text()).isEqualTo("Time");
        assertThat(numeric.xMin()).isEqualTo(0.0);
        assertThat(numeric.xMax()).isEqualTo(10.0);
        assertThat(numeric.categories()).isEmpty();
        assertThat(numeric.yTitle()).isNull();
        assertThat(numeric.yMin()).isCloseTo(-0.34, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(numeric.yMax()).isCloseTo(2.4, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(numeric.plots().get(0).values()).containsExactly(1.3, 0.6, 2.4, -0.34);

        XychartModel auto = parse("""
                xychart
                  y-axis Values
                  line [0, 0]
                """);
        assertThat(auto.categories()).extracting(XychartText::text).containsExactly("1", "2");
        assertThat(auto.yTitle().text()).isEqualTo("Values");
        assertThat(auto.yMin()).isEqualTo(0.0);
        assertThat(auto.yMax()).isEqualTo(1.0);

        XychartModel escaped = parse("""
                xychart vertical
                  title "A \\"B\\" \\\\ C"
                  x-axis ["a\\"b", "c\\\\d"]
                  y-axis -1 --> 5
                  bar [1, 2]
                """);
        assertThat(escaped.horizontal()).isFalse();
        assertThat(escaped.title().text()).isEqualTo("A \"B\" \\ C");
        assertThat(escaped.categories()).extracting(XychartText::text).containsExactly("a\"b", "c\\d");
        assertThat(escaped.xTitle()).isNull();
        assertThat(escaped.yTitle()).isNull();
        assertThat(escaped.yMin()).isEqualTo(-1.0);
        assertThat(escaped.yMax()).isEqualTo(5.0);
        assertThat(parse("xychart\ntitle \"\"\nline [1]\n").title().text()).isEmpty();
        assertThat(parse("xychart\nx-axis -1 --> 5\nline [1, 2]\n").xMin()).isEqualTo(-1.0);
    }

    @Test
    void invalidHeadersStatementsAxesPlotsAndValuesAreRejected() {
        List<String> invalid = List.of(
                "xychart extra\nline [1]\n",
                "xychart diagonal\nline [1]\n",
                "other\nline [1]\n",
                "xychart\n",
                "xychart\nx-axis [a,b]\n",
                "xychart\nfoo [1]\n",
                "xychart\nx-axis [a]\nx-axis [b]\nline [1]\n",
                "xychart\ny-axis A\ny-axis B\nline [1]\n",
                "xychart\nx-axis [a]\nline [1]\nbar [1,2]\n",
                "xychart\nx-axis [a,b]\nline [1]\n",
                "xychart\nx-axis []\nline [1]\n",
                "xychart\nx-axis [a,,b]\nline [1,2]\n",
                "xychart\nx-axis [\"\"]\nline [1]\n",
                "xychart\nx-axis [a b]\nline [1]\n",
                "xychart\nx-axis 0 --> 0\nline [1]\n",
                "xychart\nx-axis 5 --> 1\nline [1]\n",
                "xychart\nx-axis --> 10\nline [1]\n",
                "xychart\nx-axis 0 -->\nline [1]\n",
                "xychart\nx-axis \"bad 1 --> 10\nline [1]\n",
                "xychart\ny-axis\nline [1]\n",
                "xychart\ny-axis Revenue in $\nline [1]\n",
                "xychart\ny-axis \"\"\nline [1]\n",
                "xychart\ny-axis 1 --> 1\nline [1]\n",
                "xychart\ny-axis 5 --> 1\nline [1]\n",
                "xychart\ny-axis A NaN --> 1\nline [1]\n",
                "xychart\ntitle Sales Revenue\nline [1]\n",
                "xychart\ntitle \"abc\nline [1]\n",
                "xychart\nbar 1,2\n",
                "xychart\nbar []\n",
                "xychart\nbar [1,,2]\n",
                "xychart\nbar [1,x]\n",
                "xychart\nbar [1,NaN]\n",
                "xychart\nbar [1,Infinity]\n",
                "xychart\nbar [1,1e999]\n",
                "xychart\nbar [\"5\"]\n",
                "xychart\nbar \"\" [1]\n",
                "xychart\nbar Sales Q [1]\n",
                "xychart\nbar [1] extra\n",
                "xychart\nline [540 \"PaLM\", 100]\n",
                "xychart\nbar [12 \"Books\", 2]\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> parse(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(InternalParseException.class);
        }
        assertThatThrownBy(() -> parse("xychart\nline [540 \"PaLM\", 100]\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("per-point");
        assertThatThrownBy(() -> parse("xychart\nline [1, 2]\nbar [1]\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("same number")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> parse("xychart\nx-axis [a, b]\nline [1]\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("does not match")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(3));
    }

    @Test
    void csvLikeQuotesAndFloatingValuesAreAccepted() {
        XychartModel model = parse("""
                xychart-beta
                  title "CJK グラフ"
                  x-axis "項目" ["売上", "利益", "費用"]
                  y-axis "金額" -10 --> 100
                  bar "系列 A" [10.5, -2, 1e2]
                  line "系列 B" [-3.25, 0, +5]
                """);
        assertThat(model.title().text()).isEqualTo("CJK グラフ");
        assertThat(model.xTitle().text()).isEqualTo("項目");
        assertThat(model.yTitle().text()).isEqualTo("金額");
        assertThat(model.categories()).extracting(XychartText::text).containsExactly("売上", "利益", "費用");
        assertThat(model.plots().get(0).name().text()).isEqualTo("系列 A");
        assertThat(model.plots().get(1).name().text()).isEqualTo("系列 B");
        assertThat(model.plots().get(0).values()).containsExactly(10.5, -2.0, 100.0);
        assertThat(model.plots().get(1).values()).containsExactly(-3.25, 0.0, 5.0);
    }

    @Test
    void limitsAreEnforced() {
        StringBuilder categories = new StringBuilder("xychart\nx-axis [");
        StringBuilder values = new StringBuilder("line [");
        for (int i = 0; i < 1_000; i++) {
            if (i > 0) {
                categories.append(',');
                values.append(',');
            }
            categories.append('c').append(i);
            values.append('1');
        }
        categories.append("]\n").append(values).append("]\n");
        assertThat(parse(categories.toString()).categories()).hasSize(1_000);
        assertThatThrownBy(() -> parse("xychart\nx-axis [c0," + "c1,".repeat(1_000) + "c2]\nline [1]\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum category count");

        StringBuilder series = new StringBuilder("xychart\n");
        for (int i = 0; i < 100; i++) {
            series.append("bar [1]\n");
        }
        assertThat(parse(series.toString()).plots()).hasSize(100);
        assertThatThrownBy(() -> parse(series + "bar [1]\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum series count");

        StringBuilder points = new StringBuilder("xychart\nx-axis 0 --> 100\nline [");
        points.append("1,".repeat(9_999)).append("1]\n");
        assertThat(parse(points.toString()).plots().get(0).values()).hasSize(10_000);
        assertThatThrownBy(() -> parse(points.toString().replace("1]\n", "1,1]\n")))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum data point count");
        assertThatThrownBy(() -> parse("xychart\nline [" + "1,".repeat(1_000) + "1]\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum category count");
    }
}
