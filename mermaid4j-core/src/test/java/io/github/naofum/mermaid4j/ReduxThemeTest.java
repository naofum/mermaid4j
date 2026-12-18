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
package io.github.naofum.mermaid4j;

import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.style.Themes;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.lang.reflect.RecordComponent;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReduxThemeTest {

    private static void assertGrayscale(String what, Rgba color) {
        assertThat(color.r()).as("%s R=G", what).isEqualTo(color.g());
        assertThat(color.g()).as("%s G=B", what).isEqualTo(color.b());
    }

    private static void assertPaletteGrayscale(Theme theme) throws Exception {
        ThemePalette palette = Themes.of(theme);
        for (RecordComponent component : ThemePalette.class.getRecordComponents()) {
            Object value = component.getAccessor().invoke(palette);
            if (value instanceof Rgba color) {
                assertGrayscale(theme + "." + component.getName(), color);
            } else if (value instanceof List<?> colors) {
                assertThat(colors).as(theme + "." + component.getName()).isNotEmpty();
                for (Object color : colors) {
                    assertThat(color).isInstanceOf(Rgba.class);
                    assertGrayscale(theme + "." + component.getName(), (Rgba) color);
                }
            } else {
                throw new AssertionError("Unexpected palette component: " + component.getName());
            }
        }
    }

    @Test
    void reduxPalettesAreStrictlyMonochromeAndPreserveExistingJourneyScores() throws Exception {
        assertPaletteGrayscale(Theme.REDUX);
        assertPaletteGrayscale(Theme.REDUX_DARK);
        assertThat(Themes.of(Theme.REDUX).background().hex()).isEqualTo("#ffffff");
        assertThat(Themes.of(Theme.REDUX_DARK).background().hex()).isEqualTo("#1c1c1c");
        assertThat(Themes.of(Theme.REDUX).journeyScoreColors()).hasSize(5);
        assertThat(Themes.of(Theme.REDUX_DARK).journeyScoreColors()).hasSize(5);
        for (Theme existing : List.of(Theme.DEFAULT, Theme.NEUTRAL, Theme.FOREST, Theme.DARK)) {
            assertThat(Themes.of(existing).journeyScoreColors())
                    .extracting(Rgba::hex)
                    .containsExactly("#e15759", "#f28e2b", "#edc948", "#8cd17d", "#59a14f");
        }
    }

    @Test
    void reduxThemesRenderMonochromeDiagramsAndKeepExplicitStyles() throws Exception {
        String source = """
                flowchart LR
                  A[開始] --> B{判定}
                  B -->|Yes| C((完了))
                  subgraph G[グループ]
                    D[処理] --> E[(DB)]
                  end
                """;
        for (Theme theme : List.of(Theme.REDUX, Theme.REDUX_DARK)) {
            MermaidDiagram d = MermaidRenderer.builder().theme(theme).build().render(source);
            assertThat(d.warnings()).isEmpty();
            TestSupport.assertCompatibleSvg(d);
            TestSupport.assertGrayscaleSvg(d.svg());
            TestSupport.assertPng(d.png(1.0), d.width(), d.height());
        }
        MermaidDiagram dark = MermaidRenderer.builder().theme(Theme.REDUX_DARK).build().render(source);
        assertThat(new Color(ImageIO.read(new ByteArrayInputStream(dark.png(1.0))).getRGB(0, 0)))
                .isEqualTo(new Color(0x1c1c1c));

        MermaidDiagram journey = MermaidRenderer.builder().theme(Theme.REDUX).build()
                .render("journey\n  section S\n    仕事: 5: 自分\n");
        assertThat(journey.warnings()).isEmpty();
        TestSupport.assertGrayscaleSvg(journey.svg());

        String styled = """
                flowchart LR
                  classDef accent fill:#ff0000,stroke:#00ff00,color:#0000ff
                  A[明示]:::accent --> B[通常]
                  style B fill:#00ffff
                  linkStyle 0 stroke:#ff00ff
                """;
        MermaidDiagram colored = MermaidRenderer.builder().theme(Theme.REDUX).build().render(styled);
        assertThat(colored.warnings()).isEmpty();
        assertThat(colored.svg())
                .contains("fill=\"#ff0000\"", "stroke=\"#00ff00\"", "fill=\"#0000ff\"",
                        "fill=\"#00ffff\"", "stroke=\"#ff00ff\"");
    }

    @Test
    void reduxThemeNamesResolveThroughApiFrontMatterAndInit() {
        assertThat(Theme.fromName("redux")).isEqualTo(Theme.REDUX);
        assertThat(Theme.fromName("REDUX")).isEqualTo(Theme.REDUX);
        assertThat(Theme.fromName("redux-dark")).isEqualTo(Theme.REDUX_DARK);
        assertThat(Theme.fromName("REDUX-DARK")).isEqualTo(Theme.REDUX_DARK);

        String frontMatter = "---\ntitle: T\nconfig:\n  theme: redux\n---\nflowchart LR\n  A --> B\n";
        MermaidDiagram configured = MermaidRenderer.create().render(frontMatter);
        assertThat(configured.warnings()).isEmpty();
        assertThat(configured.svg())
                .contains("fill=\"#ffffff\"")
                .isEqualTo(MermaidRenderer.builder().theme(Theme.REDUX).build().render(frontMatter).svg());

        String init = "%%{init: {'theme': 'redux-dark'}}%%\nflowchart LR\n  A --> B\n";
        MermaidDiagram initialized = MermaidRenderer.create().render(init);
        assertThat(initialized.warnings()).isEmpty();
        assertThat(initialized.svg())
                .contains("fill=\"#1c1c1c\"")
                .isEqualTo(MermaidRenderer.builder().theme(Theme.REDUX_DARK).build()
                        .render("flowchart LR\n  A --> B\n").svg());
    }
}
