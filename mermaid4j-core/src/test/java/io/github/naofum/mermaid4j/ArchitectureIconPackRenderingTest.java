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

import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.style.Themes;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ArchitectureIconPackRenderingTest {

    private static final String PACK = """
            {
              "prefix": "demo",
              "width": 24,
              "height": 24,
              "icons": {
                "flat": {
                  "body": "<rect x='2' y='2' width='20' height='20' fill='currentColor' stroke='currentColor' stroke-width='2'/>"
                },
                "colored": {
                  "body": "<g transform='translate(2 2)'><path d='M0 0h10v10H0z' fill='#ff0000' stroke='#00ff00' stroke-width='1'/></g>"
                }
              },
              "aliases": {
                "flatAlias": {"parent": "flat"}
              }
            }
            """;

    private static final String ARCH_SOURCE = """
            architecture-beta
              group g(demo:flat)[Group]
              service a(demo:colored)[A] in g
              service b(demo:flatAlias)[B] in g
              service c(demo:flat)[C]
              a:R -- L:b
            """;

    @Test
    void rendersExternalIconsWithThemesPngDeterminismAndConcurrency() throws Exception {
        MermaidRenderer renderer = MermaidRenderer.builder()
                .fontFamily("sans-serif")
                .iconPack(PACK)
                .build();
        MermaidDiagram diagram = renderer.render(ARCH_SOURCE);
        assertThat(diagram.type()).isEqualTo(DiagramType.ARCHITECTURE);
        assertThat(diagram.warnings()).isEmpty();
        TestSupport.assertCompatibleSvg(diagram);
        TestSupport.assertPng(diagram.png(1.5),
                (int) Math.ceil(diagram.width() * 1.5), (int) Math.ceil(diagram.height() * 1.5));
        String svg = diagram.svg();
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(svg)
                .contains(palette.nodeStroke().hex(), palette.clusterStroke().hex(), "#ff0000", "#00ff00")
                .contains("Group", ">A<", ">B<", ">C<")
                .doesNotContain("rx=\"8\"", "style=", "<style", "<use", "<defs", "linearGradient", "url(",
                        "href=", "foreignObject", "<image", "javascript:", "data:");
        assertThat(TestSupport.allText(TestSupport.parse(svg))).contains("Group", "A", "B", "C");

        MermaidRenderer darkRenderer = MermaidRenderer.builder()
                .fontFamily("sans-serif")
                .theme(Theme.DARK)
                .iconPack(PACK)
                .build();
        MermaidDiagram dark = darkRenderer.render(ARCH_SOURCE);
        assertThat(dark.warnings()).isEmpty();
        TestSupport.assertCompatibleSvg(dark);
        ThemePalette darkPalette = Themes.of(Theme.DARK);
        assertThat(dark.svg())
                .contains(darkPalette.nodeStroke().hex(), darkPalette.clusterStroke().hex(), "#ff0000", "#00ff00")
                .doesNotContain("rx=\"8\"")
                .isNotEqualTo(svg);
        TestSupport.assertPng(dark.png(1.0), dark.width(), dark.height());

        String expected = renderer.render(ARCH_SOURCE).svg();
        assertThat(expected).isEqualTo(svg);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<String>> tasks = new ArrayList<>();
            for (int i = 0; i < 24; i++) {
                tasks.add(() -> renderer.render(ARCH_SOURCE).svg());
            }
            for (Future<String> future : pool.invokeAll(tasks)) {
                assertThat(future.get()).isEqualTo(svg);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void warnsForUnsupportedFeaturesWithoutRawMarkup() throws Exception {
        String pack = """
                {
                  "prefix": "warn",
                  "width": 24,
                  "height": 24,
                  "icons": {
                    "icon": {
                      "body": "<path d='M2 2h20v20H2z' style='fill:red' fill-rule='evenodd'/><use href='#x'/>"
                    },
                    "grad": {
                      "body": "<path d='M2 2h20v20H2z' fill='url(#g)'/><defs><linearGradient id='g'><stop stop-color='#112233'/></linearGradient></defs>"
                    }
                  }
                }
                """;
        String source = """
                architecture
                service a(warn:icon)[A]
                service b(warn:grad)[B]
                """;
        MermaidRenderer renderer = MermaidRenderer.builder()
                .fontFamily("sans-serif")
                .iconPack(pack)
                .build();
        MermaidDiagram first = renderer.render(source);
        TestSupport.assertCompatibleSvg(first);
        TestSupport.assertPng(first.png(1.0), first.width(), first.height());
        assertThat(first.warnings()).extracting(RenderWarning::code)
                .containsOnly(WarningCodes.ICON_UNSUPPORTED);
        assertThat(first.warnings())
                .extracting(RenderWarning::line)
                .containsOnly(2, 3);
        assertThat(first.warnings().stream().map(RenderWarning::message).toList())
                .containsExactly(
                        "Icon 'warn:icon': style attribute is ignored",
                        "Icon 'warn:icon': fill-rule is not supported and is ignored",
                        "Icon 'warn:icon': unsupported SVG element '<use>' ignored",
                        "Icon 'warn:grad': gradient 'g' approximated with its first stop color");
        assertThat(first.svg())
                .contains("#112233")
                .doesNotContain("<use", "<defs", "linearGradient", "url(", "href=", "style=", "<style")
                .doesNotContain("foreignObject", "<image", "data:", "javascript:");

        MermaidDiagram second = renderer.render(source);
        assertThat(second.warnings()).isEqualTo(first.warnings());
        assertThat(second.svg()).isEqualTo(first.svg());
    }

    @Test
    void fallsBackToFramedDefaultIconsForUnknownPacksAndIcons() throws Exception {
        String pack = """
                {
                  "prefix": "demo",
                  "icons": {
                    "box": {"body": "<rect x='2' y='2' width='12' height='12' fill='currentColor'/>"},
                    "broken": {"body": "<path d='M0 0 L'/>"}
                  }
                }
                """;
        MermaidRenderer renderer = MermaidRenderer.builder()
                .fontFamily("sans-serif")
                .iconPack(pack)
                .build();
        MermaidRenderer defaults = MermaidRenderer.builder().fontFamily("sans-serif").build();

        MermaidDiagram unknownPack = renderer.render("architecture\nservice a(nope:box)[A]\n");
        assertThat(unknownPack.warnings()).hasSize(1);
        assertThat(unknownPack.warnings().get(0).code()).isEqualTo(WarningCodes.ICON_FALLBACK);
        assertThat(unknownPack.warnings().get(0).line()).isEqualTo(2);
        assertThat(unknownPack.warnings().get(0).column()).isEqualTo(1);
        assertThat(unknownPack.warnings().get(0).message())
                .isEqualTo("Unknown architecture icon pack: nope; using default server icon");
        TestSupport.assertCompatibleSvg(unknownPack);
        assertThat(unknownPack.svg()).contains("rx=\"8\"");
        assertThat(unknownPack.svg())
                .isEqualTo(defaults.render("architecture\nservice a(server)[A]\n").svg());

        MermaidDiagram unknownIcon = renderer.render("architecture\nservice b(demo:missing)[B]\n");
        assertThat(unknownIcon.warnings()).hasSize(1);
        assertThat(unknownIcon.warnings().get(0).code()).isEqualTo(WarningCodes.ICON_FALLBACK);
        assertThat(unknownIcon.warnings().get(0).line()).isEqualTo(2);
        assertThat(unknownIcon.warnings().get(0).column()).isEqualTo(1);
        assertThat(unknownIcon.warnings().get(0).message())
                .isEqualTo("Unknown architecture icon 'missing' in icon pack 'demo'; using default server icon");
        TestSupport.assertCompatibleSvg(unknownIcon);
        assertThat(unknownIcon.svg()).contains("rx=\"8\"");
        assertThat(unknownIcon.svg())
                .isEqualTo(defaults.render("architecture\nservice b(server)[B]\n").svg());

        MermaidDiagram unknownGroup = renderer.render("architecture\ngroup g(other:box)[G]\n");
        assertThat(unknownGroup.warnings()).hasSize(1);
        assertThat(unknownGroup.warnings().get(0).code()).isEqualTo(WarningCodes.ICON_FALLBACK);
        assertThat(unknownGroup.warnings().get(0).line()).isEqualTo(2);
        assertThat(unknownGroup.warnings().get(0).message())
                .isEqualTo("Unknown architecture icon pack: other; using default cloud icon");
        TestSupport.assertCompatibleSvg(unknownGroup);
        assertThat(unknownGroup.svg())
                .isEqualTo(defaults.render("architecture\ngroup g(cloud)[G]\n").svg());

        MermaidDiagram noPack = MermaidRenderer.create().render("architecture\nservice a(demo:box)[A]\n");
        assertThat(noPack.warnings()).hasSize(1);
        assertThat(noPack.warnings().get(0).code()).isEqualTo(WarningCodes.ICON_FALLBACK);
        assertThat(noPack.warnings().get(0).line()).isEqualTo(2);
        assertThat(noPack.warnings().get(0).message())
                .isEqualTo("Unknown architecture icon pack: demo; using default server icon");
        TestSupport.assertCompatibleSvg(noPack);
        assertThat(noPack.svg()).contains("rx=\"8\"");
        TestSupport.assertPng(noPack.png(1.0), noPack.width(), noPack.height());

        assertParseError(renderer, "architecture\n  service a(demo:)[A]\n", 2, 3,
                "Invalid architecture icon reference: demo:");
        assertParseError(renderer, "architecture\ngroup g\nservice a(demo:broken)[A]\n", 3, 1,
                "Invalid architecture icon 'demo:broken'");

        // An unused malformed icon body does not prevent rendering diagrams that do not reference it.
        MermaidDiagram flow = renderer.render("flowchart LR\n  A --> B\n");
        TestSupport.assertCompatibleSvg(flow);
        assertThat(flow.type()).isEqualTo(DiagramType.FLOWCHART);
        MermaidDiagram architecture = renderer.render("architecture\nservice a(demo:box)[A]\n");
        assertThat(architecture.warnings()).isEmpty();
        TestSupport.assertCompatibleSvg(architecture);
        assertThat(architecture.svg()).doesNotContain("rx=\"8\"");
    }

    private static void assertParseError(MermaidRenderer renderer, String source, int line, int column,
                                         String message) {
        assertThatThrownBy(() -> renderer.render(source))
                .as(source)
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining(message)
                .satisfies(e -> {
                    MermaidParseException parse = (MermaidParseException) e;
                    assertThat(parse.line()).isEqualTo(line);
                    assertThat(parse.column()).isEqualTo(column);
                });
    }

    @Test
    void builderValidatesPacksIsolatesStateAndSupportsMultiplePacks() throws Exception {
        assertThatThrownBy(() -> MermaidRenderer.builder().iconPack(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().iconPack("{"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("position");
        assertThatThrownBy(() -> MermaidRenderer.builder().iconPack("{\"prefix\":\"p\"}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("icons");
        assertThatThrownBy(() -> MermaidRenderer.builder().iconPack("""
                {"prefix":"p","icons":{"a":{"body":"<path d='M0 0h1v1z'/>","rotate":1}}}
                """))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported icon transform");
        assertThatThrownBy(() -> MermaidRenderer.builder().iconPack(PACK).iconPack(PACK))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Duplicate icon pack prefix: demo");

        String alpha = """
                {"prefix":"alpha","icons":{"a":{"body":"<rect x='2' y='2' width='12' height='12' fill='currentColor'/>"}}}
                """;
        String beta = """
                {"prefix":"beta","icons":{"b":{"body":"<circle cx='8' cy='8' r='6' fill='#abcdef'/>"}}}
                """;
        MermaidRenderer.Builder builder = MermaidRenderer.builder()
                .fontFamily("sans-serif")
                .iconPack(alpha);
        MermaidRenderer first = builder.build();
        builder.iconPack(beta);
        MermaidRenderer second = builder.build();
        String mixed = """
                architecture
                service a(alpha:a)[A]
                service b(beta:b)[B]
                """;
        MermaidDiagram combined = second.render(mixed);
        assertThat(combined.warnings()).isEmpty();
        TestSupport.assertCompatibleSvg(combined);
        assertThat(combined.svg()).contains("#abcdef");
        MermaidDiagram firstMixed = first.render(mixed);
        assertThat(firstMixed.warnings()).hasSize(1);
        assertThat(firstMixed.warnings().get(0).code()).isEqualTo(WarningCodes.ICON_FALLBACK);
        assertThat(firstMixed.warnings().get(0).message())
                .isEqualTo("Unknown architecture icon pack: beta; using default server icon");
        assertThat(firstMixed.svg()).doesNotContain("#abcdef").contains("rx=\"8\"");
        TestSupport.assertCompatibleSvg(firstMixed);
        TestSupport.assertCompatibleSvg(first.render("architecture\nservice a(alpha:a)[A]\n"));

        // Packs do not alter diagrams that do not use them.
        String flowSource = "flowchart LR\n  A[開始] --> B[終了]\n";
        MermaidRenderer plain = MermaidRenderer.builder().fontFamily("sans-serif").build();
        assertThat(second.render(flowSource).svg()).isEqualTo(plain.render(flowSource).svg());
    }
}
