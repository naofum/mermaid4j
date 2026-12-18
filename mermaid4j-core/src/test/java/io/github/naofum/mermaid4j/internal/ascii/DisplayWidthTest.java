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
package io.github.naofum.mermaid4j.internal.ascii;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DisplayWidthTest {

    @Test
    void measuresAsciiAndEastAsianCharacters() {
        assertThat(DisplayWidth.of("Hello")).isEqualTo(5);
        assertThat(DisplayWidth.of("太郎")).isEqualTo(4);
        assertThat(DisplayWidth.of("Ａ")).isEqualTo(2);
        assertThat(DisplayWidth.of("日本語A")).isEqualTo(7);
        assertThat(DisplayWidth.of("│─┌")).isEqualTo(3);
        assertThat(DisplayWidth.of("▶")).isEqualTo(1);
        assertThat(DisplayWidth.of("😀")).isEqualTo(2);
    }

    @Test
    void treatsCombiningAndFormatCharactersAsZeroWidth() {
        assertThat(DisplayWidth.of("e\u0301")).isEqualTo(1);
        assertThat(DisplayWidth.of("a\u200Db")).isEqualTo(2);
        assertThat(DisplayWidth.of("\uFE0F")).isZero();
        assertThat(DisplayWidth.of("👨\u200D👩\u200D👧")).isEqualTo(6);
    }

    @Test
    void treatsControlsAsZeroAndNullAsEmpty() {
        assertThat(DisplayWidth.of(null)).isZero();
        assertThat(DisplayWidth.of("")).isZero();
        assertThat(DisplayWidth.of("a\nb\tc")).isEqualTo(3);
        assertThat(DisplayWidth.codePointWidth(0x7F)).isZero();
    }
}
