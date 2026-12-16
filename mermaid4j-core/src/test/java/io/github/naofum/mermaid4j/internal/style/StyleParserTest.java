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
package io.github.naofum.mermaid4j.internal.style;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StyleParserTest {

    @Test
    void parsesAllAllowedNodeProperties() {
        List<RenderWarning> warnings = new ArrayList<>();
        StyleOverrides s = StyleParser.parse(
                "fill:#ffe0b2, stroke:rgb(230, 81, 0), stroke-width:2px, stroke-dasharray:4 2, color:#123456, "
                        + "font-weight:bold, font-size:18px, font-style:italic, opacity:0.8, fill-opacity:.5, stroke-opacity:1",
                0, 0, warnings);
        assertThat(warnings).isEmpty();
        assertThat(s.fill().hex()).isEqualTo("#ffe0b2");
        assertThat(s.stroke().hex()).isEqualTo("#e65100");
        assertThat(s.strokeWidth()).isEqualTo(2.0);
        assertThat(s.dashArray()).containsExactly(4.0, 2.0);
        assertThat(s.color().hex()).isEqualTo("#123456");
        assertThat(s.bold()).isTrue();
        assertThat(s.italic()).isTrue();
        assertThat(s.fontSize()).isEqualTo(18.0);
        assertThat(s.opacity()).isEqualTo(0.8);
        assertThat(s.fillOpacity()).isEqualTo(0.5);
        assertThat(s.strokeOpacity()).isEqualTo(1.0);
    }

    @Test
    void supportsEscapedCommaInDashArrayAndNoneValues() {
        List<RenderWarning> warnings = new ArrayList<>();
        StyleOverrides s = StyleParser.parse("stroke-dasharray:9\\,5,fill:none,stroke:transparent", 0, 0, warnings);
        assertThat(warnings).isEmpty();
        assertThat(s.dashArray()).containsExactly(9.0, 5.0);
        assertThat(s.fill().alpha()).isZero();
        assertThat(s.stroke().alpha()).isZero();
        StyleOverrides solid = StyleParser.parse("stroke-dasharray:none", 0, 0, warnings);
        assertThat(solid.dashArray()).isEmpty();
    }

    @Test
    void unknownPropertiesInvalidValuesAndUrlsWarn() {
        List<RenderWarning> warnings = new ArrayList<>();
        StyleOverrides s = StyleParser.parse(
                "unknown:1, fill:url(http://evil), stroke-width:-2, opacity:2, font-weight:weird, "
                        + "font-size:0, stroke-dasharray:abc, broken, color:", 7, 3, warnings);
        assertThat(s.fill()).isNull();
        assertThat(s.strokeWidth()).isNull();
        assertThat(warnings).hasSizeGreaterThanOrEqualTo(8);
        assertThat(warnings).allMatch(w -> w.code().equals(WarningCodes.STYLE_UNSUPPORTED) && w.line() == 7 && w.column() == 3);
    }

    @Test
    void edgeModeRejectsFillAndFontProperties() {
        List<RenderWarning> warnings = new ArrayList<>();
        StyleOverrides s = StyleParser.parse("stroke:#ff0000,stroke-width:3px,fill:#00ff00,font-size:20px",
                true, 0, 0, warnings);
        assertThat(s.stroke().hex()).isEqualTo("#ff0000");
        assertThat(s.strokeWidth()).isEqualTo(3.0);
        assertThat(s.fill()).isNull();
        assertThat(s.fontSize()).isNull();
        assertThat(warnings).hasSize(2);
    }

    @Test
    void fontWeightsMapToBoldAndInheritedFieldsMerge() {
        List<RenderWarning> w = new ArrayList<>();
        assertThat(StyleParser.parse("font-weight:600", 0, 0, w).bold()).isTrue();
        assertThat(StyleParser.parse("font-weight:500", 0, 0, w).bold()).isFalse();
        assertThat(StyleParser.parse("font-weight:normal", 0, 0, w).bold()).isFalse();
        assertThat(StyleParser.parse("font-style:oblique", 0, 0, w).italic()).isTrue();
        StyleOverrides base = StyleParser.parse("fill:#111111,stroke:#222222", 0, 0, w);
        StyleOverrides over = StyleParser.parse("fill:#333333,stroke-width:4px", 0, 0, w);
        StyleOverrides merged = base.copy();
        merged.applyFrom(over);
        assertThat(merged.fill().hex()).isEqualTo("#333333");
        assertThat(merged.stroke().hex()).isEqualTo("#222222");
        assertThat(merged.strokeWidth()).isEqualTo(4.0);
    }

    @Test
    void emptyOrBlankPropertiesProduceEmptyOverrides() {
        List<RenderWarning> warnings = new ArrayList<>();
        StyleOverrides s = StyleParser.parse(" , ,", 0, 0, warnings);
        assertThat(warnings).isEmpty();
        assertThat(s.fill()).isNull();
    }
}
