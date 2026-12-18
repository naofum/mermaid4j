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
package io.github.naofum.mermaid4j.internal.architecture;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.icon.IconPack;
import io.github.naofum.mermaid4j.internal.icon.IconifyJsonParser;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneBounds;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.style.Themes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.data.Offset.offset;

class ArchitectureIconPackTest {

    private static final String PACK = """
            {
              "prefix": "demo",
              "width": 24,
              "height": 24,
              "icons": {
                "box": {"body": "<rect x='0' y='0' width='24' height='24' fill='currentColor'/>"},
                "colored": {"body": "<path d='M2 2h20v20H2z' fill='#ff0000' stroke='#00ff00' stroke-width='2'/>"},
                "warn": {"body": "<path d='M2 2h20v20H2z' style='fill:red'/><use href='#x'/>"},
                "broken": {"body": "<path d='M0 0 L'/>"}
              },
              "aliases": {
                "aliasBox": {"parent": "box"}
              }
            }
            """;

    private static RenderContext ctx(List<RenderWarning> warnings, Map<String, IconPack> packs) {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), warnings, Long.MAX_VALUE, packs);
    }

    private static ArchitectureModel parse(String source, RenderContext ctx) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return ArchitectureParser.parse(pre, ctx);
    }

    @Test
    void parserResolvesPacksAliasesAndReportsWarningsAtDeclarations() {
        IconPack pack = IconifyJsonParser.parse(PACK);
        List<RenderWarning> warnings = new ArrayList<>();
        RenderContext ctx = ctx(warnings, Map.of("demo", pack));
        ArchitectureModel model = parse("""
                architecture
                group g(demo:box)[G]
                service s(demo:aliasBox)[S] in g
                service w(demo:warn)[W]
                """, ctx);
        ArchitectureGroup group = model.groups().get(0);
        assertThat(group.icon().isBuiltin()).isFalse();
        assertThat(group.icon().reference()).isEqualTo("demo:box");
        assertThat(group.icon().external()).isSameAs(pack.icon("box"));
        ArchitectureNode aliasService = model.nodes().get(0);
        assertThat(aliasService.icon().isBuiltin()).isFalse();
        assertThat(aliasService.icon().reference()).isEqualTo("demo:aliasBox");
        assertThat(aliasService.icon().external()).isSameAs(pack.icon("box"));
        ArchitectureNode warningService = model.nodes().get(1);
        assertThat(warningService.icon().reference()).isEqualTo("demo:warn");
        assertThat(warningService.icon().external()).isSameAs(pack.icon("warn"));

        assertThat(warnings).hasSize(2);
        RenderWarning first = warnings.get(0);
        assertThat(first.code()).isEqualTo(WarningCodes.ICON_UNSUPPORTED);
        assertThat(first.line()).isEqualTo(4);
        assertThat(first.column()).isEqualTo(1);
        assertThat(first.message()).isEqualTo("Icon 'demo:warn': style attribute is ignored");
        RenderWarning second = warnings.get(1);
        assertThat(second.code()).isEqualTo(WarningCodes.ICON_UNSUPPORTED);
        assertThat(second.line()).isEqualTo(4);
        assertThat(second.column()).isEqualTo(1);
        assertThat(second.message()).isEqualTo("Icon 'demo:warn': unsupported SVG element '<use>' ignored");

        ArchitectureModel defaults = parse("""
                architecture
                group g
                service s
                """, ctx);
        assertThat(defaults.groups().get(0).icon().builtin()).isEqualTo(ArchitectureIcon.CLOUD);
        assertThat(defaults.nodes().get(0).icon().builtin()).isEqualTo(ArchitectureIcon.SERVER);
    }

    @Test
    void parserFallsBackForUnknownPacksAndIconsAndRejectsBrokenDefinitions() {
        Map<String, IconPack> packs = Map.of("demo", IconifyJsonParser.parse(PACK));
        List<RenderWarning> warnings = new ArrayList<>();
        RenderContext ctx = ctx(warnings, packs);
        ArchitectureModel model = parse("""
                architecture
                service a(other:box)[A]
                group g(demo:missing)[G]
                """, ctx);
        ArchitectureNode fallbackService = model.nodes().get(0);
        assertThat(fallbackService.icon().isBuiltin()).isTrue();
        assertThat(fallbackService.icon().builtin()).isEqualTo(ArchitectureIcon.SERVER);
        assertThat(fallbackService.icon().reference()).isEqualTo("server");
        ArchitectureGroup fallbackGroup = model.groups().get(0);
        assertThat(fallbackGroup.icon().isBuiltin()).isTrue();
        assertThat(fallbackGroup.icon().builtin()).isEqualTo(ArchitectureIcon.CLOUD);
        assertThat(warnings).hasSize(2);
        assertThat(warnings.get(0).code()).isEqualTo(WarningCodes.ICON_FALLBACK);
        assertThat(warnings.get(0).line()).isEqualTo(2);
        assertThat(warnings.get(0).column()).isEqualTo(1);
        assertThat(warnings.get(0).message())
                .isEqualTo("Unknown architecture icon pack: other; using default server icon");
        assertThat(warnings.get(1).code()).isEqualTo(WarningCodes.ICON_FALLBACK);
        assertThat(warnings.get(1).line()).isEqualTo(3);
        assertThat(warnings.get(1).column()).isEqualTo(1);
        assertThat(warnings.get(1).message())
                .isEqualTo("Unknown architecture icon 'missing' in icon pack 'demo'; using default cloud icon");

        List<RenderWarning> emptyWarnings = new ArrayList<>();
        ArchitectureModel unloaded = parse("architecture\nservice a(demo:box)[A]\n", ctx(emptyWarnings, Map.of()));
        assertThat(unloaded.nodes().get(0).icon().builtin()).isEqualTo(ArchitectureIcon.SERVER);
        assertThat(emptyWarnings).hasSize(1);
        assertThat(emptyWarnings.get(0).code()).isEqualTo(WarningCodes.ICON_FALLBACK);
        assertThat(emptyWarnings.get(0).line()).isEqualTo(2);
        assertThat(emptyWarnings.get(0).message())
                .isEqualTo("Unknown architecture icon pack: demo; using default server icon");

        for (String raw : List.of("demo:", ":box", "demo:bo:x", "demo:bad/name", "demo:box*")) {
            assertParseError("architecture\nservice a(" + raw + ")[A]\n", packs, 2,
                    "Invalid architecture icon reference");
        }
        assertParseError("architecture\nservice a(unknown)[A]\n", packs, 2,
                "Unsupported architecture icon");
        assertParseError("architecture\nservice a(demo:broken)[A]\n", packs, 2,
                "Invalid architecture icon 'demo:broken'");
        assertParseError("architecture\n  service a(demo:broken)[A]\n", packs, 2,
                "Invalid architecture icon 'demo:broken'");
    }

    private static void assertParseError(String source, Map<String, IconPack> packs, int line, String message) {
        List<RenderWarning> warnings = new ArrayList<>();
        RenderContext ctx = ctx(warnings, packs);
        assertThatThrownBy(() -> parse(source, ctx))
                .as(source)
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining(message)
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(line));
    }

    @Test
    void parserWarningsAreEmittedForEachDeclarationAtItsOwnLine() {
        IconPack pack = IconifyJsonParser.parse(PACK);
        List<RenderWarning> warnings = new ArrayList<>();
        RenderContext ctx = ctx(warnings, Map.of("demo", pack));
        parse("""
                architecture
                service a(demo:warn)[A]
                service b(demo:warn)[B]
                """, ctx);
        assertThat(warnings).hasSize(4);
        assertThat(warnings.get(0).line()).isEqualTo(2);
        assertThat(warnings.get(1).line()).isEqualTo(2);
        assertThat(warnings.get(2).line()).isEqualTo(3);
        assertThat(warnings.get(3).line()).isEqualTo(3);
        assertThat(warnings.get(0).message()).isEqualTo("Icon 'demo:warn': style attribute is ignored");
        assertThat(warnings.get(2).message()).isEqualTo("Icon 'demo:warn': style attribute is ignored");
    }

    @Test
    void layoutDrawsFramelessEnlargedExternalServiceIconsAndHeaderIcons() {
        IconPack pack = IconifyJsonParser.parse(PACK);
        List<RenderWarning> warnings = new ArrayList<>();
        RenderContext ctx = ctx(warnings, Map.of("demo", pack));
        ArchitectureModel model = parse("""
                architecture
                group g(demo:box)[Group]
                service s(demo:box)[Svc] in g
                service c(demo:colored)[Colored] in g
                """, ctx);
        DiagramLayout layout = ArchitectureLayout.layout(model, ctx);
        assertThat(warnings).isEmpty();

        ThemePalette palette = Themes.of(Theme.DEFAULT);
        List<RectNode> cards = new ArrayList<>();
        List<PathNode> headerIcons = new ArrayList<>();
        List<PathNode> serviceIcons = new ArrayList<>();
        List<TextNode> serviceLabels = new ArrayList<>();
        Rect groupContainer = null;
        for (SceneNode node : layout.nodes()) {
            if (!(node instanceof Group group)) {
                continue;
            }
            RectNode card = null;
            RectNode container = null;
            PathNode path = null;
            TextNode text = null;
            for (SceneNode child : group.children()) {
                if (child instanceof RectNode rect) {
                    if (rect.rx() == 8.0 && rect.ry() == 8.0) {
                        card = rect;
                    } else if (rect.rx() == 10.0 && rect.ry() == 10.0) {
                        container = rect;
                    }
                } else if (child instanceof PathNode pathNode) {
                    path = pathNode;
                } else if (child instanceof TextNode textNode) {
                    text = textNode;
                }
            }
            if (card != null) {
                cards.add(card);
            } else if (container != null) {
                groupContainer = new Rect(container.x(), container.y(), container.width(), container.height());
            } else if (path != null && text != null) {
                SceneBounds.Bounds bounds = SceneBounds.ofPath(path.path());
                if (bounds.width() <= 18.0 + 1e-6) {
                    headerIcons.add(path);
                } else {
                    serviceIcons.add(path);
                    serviceLabels.add(text);
                }
            }
        }
        assertThat(cards).as("external service icons have no frame").isEmpty();
        assertThat(headerIcons).hasSize(1);
        assertThat(serviceIcons).hasSize(2);
        assertThat(serviceLabels).hasSize(2);
        assertThat(groupContainer).isNotNull();

        PathNode headerIcon = headerIcons.get(0);
        assertThat(headerIcon.fill().color().hex()).isEqualTo(palette.clusterStroke().hex());
        assertThat(headerIcon.stroke()).isNull();
        SceneBounds.Bounds headerBounds = SceneBounds.ofPath(headerIcon.path());
        assertThat(headerBounds.width()).isCloseTo(18.0, offset(1e-6));
        assertThat(headerBounds.height()).isCloseTo(18.0, offset(1e-6));
        assertThat(headerBounds.minX()).isGreaterThanOrEqualTo(groupContainer.x() - 1e-6);
        assertThat(headerBounds.minY()).isGreaterThanOrEqualTo(groupContainer.y() - 1e-6);
        assertThat(headerBounds.maxX()).isLessThanOrEqualTo(groupContainer.right() + 1e-6);
        assertThat(headerBounds.maxY()).isLessThanOrEqualTo(groupContainer.bottom() + 1e-6);

        PathNode boxIcon = serviceIcons.stream()
                .filter(p -> p.fill() != null && p.fill().color().hex().equals(palette.nodeStroke().hex()))
                .findFirst().orElseThrow();
        PathNode coloredIcon = serviceIcons.stream()
                .filter(p -> p.fill() != null && p.fill().color().hex().equals("#ff0000"))
                .findFirst().orElseThrow();
        assertThat(boxIcon.stroke()).isNull();
        SceneBounds.Bounds boxBounds = SceneBounds.ofPath(boxIcon.path());
        assertThat(boxBounds.width()).isCloseTo(64.0, offset(1e-6));
        assertThat(boxBounds.height()).isCloseTo(64.0, offset(1e-6));
        assertThat(coloredIcon.stroke()).isNotNull();
        assertThat(coloredIcon.stroke().color().hex()).isEqualTo("#00ff00");
        assertThat(coloredIcon.stroke().width()).isCloseTo(2.0 * (64.0 / 24.0), offset(1e-6));
        SceneBounds.Bounds coloredBounds = SceneBounds.ofPath(coloredIcon.path());
        assertThat(coloredBounds.width()).isCloseTo(20.0 / 24.0 * 64.0, offset(1e-6));
        assertThat(coloredBounds.height()).isCloseTo(20.0 / 24.0 * 64.0, offset(1e-6));

        for (PathNode icon : serviceIcons) {
            SceneBounds.Bounds bounds = SceneBounds.ofPath(icon.path());
            double centerX = (bounds.minX() + bounds.maxX()) / 2.0;
            double centerY = (bounds.minY() + bounds.maxY()) / 2.0;
            TextNode label = serviceLabels.stream()
                    .filter(text -> Math.abs(text.anchorX() - centerX) < 1e-6)
                    .findFirst().orElseThrow();
            assertThat(label.anchor()).isEqualTo(Anchor.MIDDLE);
            assertThat(label.lines().get(0).baselineY()).isGreaterThan(centerY + 32.0);
            assertThat(bounds.width()).isLessThanOrEqualTo(64.0 + 1e-6);
            assertThat(bounds.height()).isLessThanOrEqualTo(64.0 + 1e-6);
        }
    }

    @Test
    void layoutKeepsFramesForFallbackDefaultIcons() {
        IconPack pack = IconifyJsonParser.parse(PACK);
        List<RenderWarning> warnings = new ArrayList<>();
        RenderContext ctx = ctx(warnings, Map.of("demo", pack));
        ArchitectureModel model = parse("""
                architecture
                group g(demo:missing)[G]
                service a(other:icon)[A] in g
                """, ctx);
        assertThat(model.groups().get(0).icon().builtin()).isEqualTo(ArchitectureIcon.CLOUD);
        assertThat(model.nodes().get(0).icon().builtin()).isEqualTo(ArchitectureIcon.SERVER);
        assertThat(warnings).extracting(RenderWarning::code)
                .containsExactly(WarningCodes.ICON_FALLBACK, WarningCodes.ICON_FALLBACK);

        DiagramLayout layout = ArchitectureLayout.layout(model, ctx);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        List<RectNode> cards = new ArrayList<>();
        List<PathNode> headerIcons = new ArrayList<>();
        Rect groupContainer = null;
        List<SceneNode> serviceIconNodes = new ArrayList<>();
        for (SceneNode node : layout.nodes()) {
            if (!(node instanceof Group group)) {
                continue;
            }
            RectNode card = null;
            RectNode container = null;
            PathNode headerPath = null;
            boolean hasText = false;
            for (SceneNode child : group.children()) {
                if (child instanceof RectNode rect) {
                    if (rect.rx() == 8.0 && rect.ry() == 8.0) {
                        card = rect;
                    } else if (rect.rx() == 10.0 && rect.ry() == 10.0) {
                        container = rect;
                    }
                } else if (child instanceof PathNode path) {
                    headerPath = path;
                } else if (child instanceof TextNode) {
                    hasText = true;
                }
            }
            if (card != null) {
                cards.add(card);
                for (SceneNode child : group.children()) {
                    if (child != card && !(child instanceof TextNode)) {
                        serviceIconNodes.add(child);
                    }
                }
            } else if (container != null) {
                groupContainer = new Rect(container.x(), container.y(), container.width(), container.height());
            } else if (hasText && headerPath != null) {
                headerIcons.add(headerPath);
            }
        }
        assertThat(cards).hasSize(1);
        assertThat(headerIcons).hasSize(1);
        assertThat(groupContainer).isNotNull();
        RectNode card = cards.get(0);
        assertThat(card.width()).isCloseTo(64.0, offset(1e-6));
        assertThat(card.height()).isCloseTo(64.0, offset(1e-6));
        assertThat(card.fill().color().hex()).isEqualTo(palette.nodeFill().hex());
        assertThat(card.stroke().color().hex()).isEqualTo(palette.nodeStroke().hex());
        assertThat(serviceIconNodes).isNotEmpty();
        SceneBounds.Bounds iconBounds = SceneBounds.ofAll(serviceIconNodes);
        assertThat(iconBounds.width()).isLessThanOrEqualTo(32.0 + 1e-6);
        assertThat(iconBounds.height()).isLessThanOrEqualTo(32.0 + 1e-6);
        assertThat(iconBounds.minX()).isGreaterThanOrEqualTo(card.x() - 1e-6);
        assertThat(iconBounds.minY()).isGreaterThanOrEqualTo(card.y() - 1e-6);
        assertThat(iconBounds.maxX()).isLessThanOrEqualTo(card.x() + card.width() + 1e-6);
        assertThat(iconBounds.maxY()).isLessThanOrEqualTo(card.y() + card.height() + 1e-6);

        PathNode headerIcon = headerIcons.get(0);
        assertThat(headerIcon.fill().color().hex()).isEqualTo(palette.clusterStroke().hex());
        SceneBounds.Bounds headerBounds = SceneBounds.ofPath(headerIcon.path());
        assertThat(headerBounds.width()).isLessThanOrEqualTo(18.0 + 1e-6);
        assertThat(headerBounds.height()).isLessThanOrEqualTo(18.0 + 1e-6);
        assertThat(headerBounds.minX()).isGreaterThanOrEqualTo(groupContainer.x() - 1e-6);
        assertThat(headerBounds.minY()).isGreaterThanOrEqualTo(groupContainer.y() - 1e-6);
        assertThat(headerBounds.maxX()).isLessThanOrEqualTo(groupContainer.right() + 1e-6);
        assertThat(headerBounds.maxY()).isLessThanOrEqualTo(groupContainer.bottom() + 1e-6);
    }
}
