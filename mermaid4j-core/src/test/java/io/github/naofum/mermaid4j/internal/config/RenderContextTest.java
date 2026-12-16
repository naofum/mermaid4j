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
package io.github.naofum.mermaid4j.internal.config;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.text.AwtTextMeasurer;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RenderContextTest {

    private static RenderConfig config() {
        return new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j", Duration.ofSeconds(30),
                Curve.BASIS, 200.0);
    }

    @Test
    void expiredDeadlineThrowsRenderException() {
        RenderContext ctx = new RenderContext(config(), new AwtTextMeasurer("sans-serif"),
                new ArrayList<RenderWarning>(), System.nanoTime() - 1_000_000L);
        assertThatThrownBy(ctx::checkDeadline).isInstanceOf(MermaidRenderException.class).hasMessageContaining("timed out");
    }

    @Test
    void futureDeadlinePasses() {
        RenderContext ctx = new RenderContext(config(), new AwtTextMeasurer("sans-serif"),
                new ArrayList<RenderWarning>(), Long.MAX_VALUE);
        ctx.checkDeadline();
        assertThat(ctx.baseFont().size()).isEqualTo(16.0);
        assertThat(ctx.palette().background().hex()).isEqualTo("#ffffff");
    }

    @Test
    void interruptedThreadThrowsAndKeepsInterruptFlag() {
        RenderContext ctx = new RenderContext(config(), new AwtTextMeasurer("sans-serif"),
                new ArrayList<RenderWarning>(), Long.MAX_VALUE);
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(ctx::checkDeadline).isInstanceOf(MermaidRenderException.class)
                    .hasMessageContaining("interrupted");
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }
}
