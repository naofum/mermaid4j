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
package io.github.naofum.mermaid4j.internal.color;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class ColorParserTest {

    @Test
    void parsesHexForms() {
        assertThat(ColorParser.parse("#f0a").hex()).isEqualTo("#ff00aa");
        assertThat(ColorParser.parse("#123456").hex()).isEqualTo("#123456");
        Rgba four = ColorParser.parse("#f0a8");
        assertThat(four.hex()).isEqualTo("#ff00aa");
        assertThat(four.alpha()).isCloseTo(0x88 / 255.0, within(1e-9));
        Rgba eight = ColorParser.parse("#11223380");
        assertThat(eight.hex()).isEqualTo("#112233");
        assertThat(eight.alpha()).isCloseTo(128 / 255.0, within(1e-9));
    }

    @Test
    void parsesRgbRgbaAndPercentages() {
        assertThat(ColorParser.parse("rgb(255, 0, 128)").hex()).isEqualTo("#ff0080");
        assertThat(ColorParser.parse("RGB(100%, 0%, 50%)").hex()).isEqualTo("#ff0080");
        Rgba rgba = ColorParser.parse("rgba(10, 20, 30, 0.5)");
        assertThat(rgba.hex()).isEqualTo("#0a141e");
        assertThat(rgba.alpha()).isCloseTo(0.5, within(1e-9));
        Rgba slash = ColorParser.parse("rgb(10 20 30 / 25%)");
        assertThat(slash.hex()).isEqualTo("#0a141e");
        assertThat(slash.alpha()).isCloseTo(0.25, within(1e-9));
    }

    @Test
    void parsesHslAndHsl() {
        assertThat(ColorParser.parse("hsl(0, 100%, 50%)").hex()).isEqualTo("#ff0000");
        assertThat(ColorParser.parse("hsl(120deg, 100%, 50%)").hex()).isEqualTo("#00ff00");
        assertThat(ColorParser.parse("hsl(0.5turn, 100%, 50%)").hex()).isEqualTo("#00ffff");
        Rgba hsla = ColorParser.parse("hsla(240, 100%, 50%, 0.25)");
        assertThat(hsla.hex()).isEqualTo("#0000ff");
        assertThat(hsla.alpha()).isCloseTo(0.25, within(1e-9));
    }

    @Test
    void parsesNamedColorsAndSpecialValues() {
        assertThat(ColorParser.parse("Red").hex()).isEqualTo("#ff0000");
        assertThat(ColorParser.parse("rebeccapurple").hex()).isEqualTo("#663399");
        assertThat(ColorParser.parse("transparent").alpha()).isZero();
        assertThat(ColorParser.parse("none").alpha()).isZero();
    }

    @Test
    void rejectsInvalidColors() {
        for (String bad : new String[] {"", " ", "#12", "#gggggg", "rgb(1,2)", "rgb(1,2,3,4,5)",
                "hsl(1, 2)", "notacolor", "rgb(a,b,c)", "url(#x)", "var(--x)"}) {
            assertThatThrownBy(() -> ColorParser.parse(bad)).as(bad).isInstanceOf(IllegalArgumentException.class);
            assertThat(ColorParser.isValid(bad)).isFalse();
        }
        assertThat(ColorParser.isValid("#abc")).isTrue();
    }
}
