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
package io.github.naofum.mermaid4j.internal.common;

import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.SceneBounds;
import io.github.naofum.mermaid4j.internal.scene.SceneOps;
import io.github.naofum.mermaid4j.internal.scene.Stroke;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class XmlAndNumberTest {

    @Test
    void numberFormattingIsLocaleIndependentAndRoundsToTwoDecimals() {
        java.util.Locale previous = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY);
            assertThat(NumFmt.coord(1.234)).isEqualTo("1.23");
            assertThat(NumFmt.coord(1.235)).isEqualTo("1.24");
            assertThat(NumFmt.coord(2.0)).isEqualTo("2");
            assertThat(NumFmt.coord(-0.001)).isEqualTo("0");
            assertThat(NumFmt.coord(1234567.891)).isEqualTo("1234567.89");
            assertThat(NumFmt.opacity(0.5)).isEqualTo("0.5");
            assertThat(NumFmt.opacity(1.0)).isEqualTo("1");
            assertThat(NumFmt.opacity(-1)).isEqualTo("0");
            assertThatThrownBy(() -> NumFmt.coord(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
        } finally {
            java.util.Locale.setDefault(previous);
        }
    }

    private static String chars(int... codeUnits) {
        StringBuilder sb = new StringBuilder();
        for (int c : codeUnits) {
            sb.append((char) c);
        }
        return sb.toString();
    }

    @Test
    void xmlSanitizeAndEscapeWorkAsSpecified() {
        String input = "a" + chars(0) + "b" + chars(1) + "c" + chars(9) + "d" + chars(10) + "e";
        String expected = "a" + chars(0xFFFD) + "b" + chars(0xFFFD) + "c" + chars(9) + "d" + chars(10) + "e";
        assertThat(XmlUtil.sanitize(input)).isEqualTo(expected);
        assertThat(XmlUtil.sanitize("😀")).isEqualTo("😀");
        assertThat(XmlUtil.sanitize("x" + chars(0xD800) + "y")).isEqualTo("x" + chars(0xFFFD) + "y");
        assertThat(XmlUtil.escape("<a & \"b\" 'c'>\n")).isEqualTo("&lt;a &amp; &quot;b&quot; &apos;c&apos;&gt;&#10;");
    }

    @Test
    void invalidNumberOrBlankSourcePathsAreHandled() {
        assertThat(NumFmt.coord(0.0)).isEqualTo("0");
        assertThat(XmlUtil.sanitize(null)).isEmpty();
        assertThat(XmlUtil.isXmlChar(0x1F)).isFalse();
        assertThat(XmlUtil.isXmlChar(0x20)).isTrue();
        assertThat(XmlUtil.isXmlChar(0x10FFFF)).isTrue();
    }

    @Test
    void pathAndSceneBoundsCanBeTranslated() {
        Path p = Path.builder().moveTo(0, 0).lineTo(10, 5).cubicTo(20, 5, 30, 15, 40, 10).build();
        PathNode node = new PathNode(p, null, Stroke.of(Rgba.of(0, 0, 0), 1));
        SceneBounds.Bounds b = SceneBounds.of(node);
        assertThat(b.minX()).isEqualTo(0);
        assertThat(b.minY()).isEqualTo(0);
        assertThat(b.maxX()).isEqualTo(40);
        assertThat(b.maxY()).isEqualTo(15);
        Path moved = SceneOps.translate(p, 5, 7);
        SceneBounds.Bounds b2 = SceneBounds.of(new PathNode(moved, null, null));
        assertThat(b2.minX()).isEqualTo(5);
        assertThat(b2.minY()).isEqualTo(7);
        var layout = SceneOps.normalize(List.of(SceneOps.translate(node, -10, -20)));
        assertThat(layout.width()).isEqualTo(40.0);
        assertThat(layout.height()).isEqualTo(15.0);
    }
}
