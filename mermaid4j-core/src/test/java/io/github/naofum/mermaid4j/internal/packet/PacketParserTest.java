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
package io.github.naofum.mermaid4j.internal.packet;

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

class PacketParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static PacketModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return PacketParser.parse(pre, ctx());
    }

    @Test
    void parsesTitleRangesSingleBitsBitCountsCommentsAndEscapes() {
        PacketModel model = parse("""
                PACKET-BETA;
                title "UDP Packet"
                +16: "Source Port" %% trailing comment
                +16: "Destination Port"
                32-47: "Length"
                +16: "Checksum"
                +1: "Flag \\"A\\" \\\\ B"
                """);
        assertThat(model.title()).isEqualTo("UDP Packet");
        assertThat(model.fields()).hasSize(5);
        PacketField first = model.fields().get(0);
        assertThat(first.startBit()).isEqualTo(0);
        assertThat(first.endBit()).isEqualTo(15);
        assertThat(first.bitCount()).isEqualTo(16);
        assertThat(first.label()).isEqualTo("Source Port");
        assertThat(first.line()).isEqualTo(3);
        assertThat(first.column()).isEqualTo(1);
        PacketField second = model.fields().get(1);
        assertThat(second.startBit()).isEqualTo(16);
        assertThat(second.endBit()).isEqualTo(31);
        PacketField third = model.fields().get(2);
        assertThat(third.startBit()).isEqualTo(32);
        assertThat(third.endBit()).isEqualTo(47);
        assertThat(third.label()).isEqualTo("Length");
        PacketField fourth = model.fields().get(3);
        assertThat(fourth.startBit()).isEqualTo(48);
        assertThat(fourth.endBit()).isEqualTo(63);
        PacketField fifth = model.fields().get(4);
        assertThat(fifth.startBit()).isEqualTo(64);
        assertThat(fifth.endBit()).isEqualTo(64);
        assertThat(fifth.label()).isEqualTo("Flag \"A\" \\ B");

        PacketModel mixed = parse("""
                packet
                title UDP Packet
                0: "A"
                +1: "B"
                2-3: "C"
                10-12: "Gap"
                """);
        assertThat(mixed.title()).isEqualTo("UDP Packet");
        assertThat(mixed.fields()).extracting(PacketField::startBit).containsExactly(0, 1, 2, 10);
        assertThat(mixed.fields()).extracting(PacketField::endBit).containsExactly(0, 1, 3, 12);

        PacketModel titleDefaults = parse("""
                packet
                title First
                title: "Second \\"T\\""
                0: "A"
                """);
        assertThat(titleDefaults.title()).isEqualTo("Second \"T\"");
        assertThat(parse("packet\n0: \"A\"\n").title()).isNull();
        assertThat(parse("packet\ntitle\n0: \"A\"\n").title()).isEmpty();
        assertThat(parse("packet\ntitle: \"\"\n0: \"A\"\n").title()).isEmpty();
        PacketModel inlineComment = parse("packet\n0-1: \"A %% B\" %% comment\n");
        assertThat(inlineComment.fields().get(0).label()).isEqualTo("A %% B");
    }

    @Test
    void rejectsInvalidFieldsStylingAndTitles() {
        List<String> invalid = List.of(
                "packet extra\n0: \"A\"\n",
                "other\n0: \"A\"\n",
                "packet\n",
                "packet\ntitle Only\n",
                "packet\n0-: \"A\"\n",
                "packet\n-5: \"A\"\n",
                "packet\n5-3: \"A\"\n",
                "packet\n0-1 \"A\"\n",
                "packet\n0-1: A\n",
                "packet\n0-1: \"\"\n",
                "packet\n0-1: \"A\n",
                "packet\n0-1: \"A\" extra\n",
                "packet\n+0: \"A\"\n",
                "packet\n+: \"A\"\n",
                "packet\n+X: \"A\"\n",
                "packet\nx: \"A\"\n",
                "packet\n0-15: \"A\"\n8-20: \"B\"\n",
                "packet\n10-12: \"A\"\n0-4: \"B\"\n",
                "packet\n0-15: \"A\"\n+1: \"B\"\n16-20: \"C\"\n",
                "packet\n0-1: \"A\"\n0-1: \"B\"\n",
                "packet\nstyle x fill:#fff\n",
                "packet\n0: \"A\"\nclassDef c fill:#fff\n",
                "packet\n0: \"A\"\nclass x c\n",
                "packet\nclick a\n",
                "packet\naccTitle: X\n",
                "packet\naccDescr: X\n",
                "packet\n0: \"A\"\nunknown\n",
                "packet\ntitle \"X\" extra\n0: \"A\"\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> parse(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(InternalParseException.class);
        }
        assertThatThrownBy(() -> parse("packet\n0-15: \"A\"\n8-20: \"B\"\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("non-overlapping")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> parse("packet\n0: \"A\"\nstyle x fill:#fff\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("style")
                .satisfies(e -> {
                    assertThat(((InternalParseException) e).line()).isEqualTo(3);
                    assertThat(((InternalParseException) e).column()).isEqualTo(1);
                });
        assertThatThrownBy(() -> parse("packet\n  0-1: A\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("quoted")
                .satisfies(e -> {
                    assertThat(((InternalParseException) e).line()).isEqualTo(2);
                    assertThat(((InternalParseException) e).column()).isEqualTo(3);
                });
        assertThatThrownBy(() -> parse("packet\n999999999999999999999: \"A\"\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Invalid packet bit position");
    }

    @Test
    void limitsAreEnforced() {
        StringBuilder fields = new StringBuilder("packet\n");
        for (int i = 0; i < 1000; i++) {
            fields.append("+1: \"F").append(i).append("\"\n");
        }
        assertThat(parse(fields.toString()).fields()).hasSize(1000);
        assertThatThrownBy(() -> parse(fields + "+1: \"extra\"\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum field count");

        PacketModel max = parse("packet\n+4096: \"All\"\n");
        assertThat(max.fields().get(0).endBit()).isEqualTo(4095);
        assertThat(parse("packet\n0-4095: \"All\"\n").fields().get(0).bitCount()).isEqualTo(4096);
        assertThat(parse("packet\n4095: \"Last\"\n").fields().get(0).startBit()).isEqualTo(4095);
        assertThatThrownBy(() -> parse("packet\n+4097: \"Too big\"\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum size");
        assertThatThrownBy(() -> parse("packet\n0-4096: \"Too big\"\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum size");
        assertThatThrownBy(() -> parse("packet\n4096: \"Too big\"\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum size");
    }
}
