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

class ArchitectureParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static ArchitectureModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return ArchitectureParser.parse(pre, ctx());
    }

    @Test
    void parsesGroupsServicesJunctionsIconsAndEdges() {
        ArchitectureModel model = parse("""
                ARCHITECTURE-BETA;
                group api(cloud)[API]
                group data(database)[データ層] in api
                service web(server)[Web] in api
                service app(server)[App] in api
                service db(database)[DB] in data
                service cache(disk)[Cache] in data
                service gateway(internet)[Gateway]
                junction j1 in api
                junction j2
                web:R -- L:app
                app:B --> T:j1
                j1:B <--> T:db
                cache:R <-- L:app{group}
                gateway:R -- L:app
                """);
        assertThat(model.groups()).hasSize(2);
        assertThat(model.nodes()).hasSize(7);
        assertThat(model.edges()).hasSize(5);

        ArchitectureGroup api = model.groups().get(0);
        assertThat(api.id()).isEqualTo("api");
        assertThat(api.icon().builtin()).isEqualTo(ArchitectureIcon.CLOUD);
        assertThat(api.title()).isEqualTo("API");
        assertThat(api.parentId()).isNull();
        assertThat(api.line()).isEqualTo(2);
        assertThat(api.column()).isEqualTo(1);
        ArchitectureGroup data = model.groups().get(1);
        assertThat(data.id()).isEqualTo("data");
        assertThat(data.icon().builtin()).isEqualTo(ArchitectureIcon.DATABASE);
        assertThat(data.title()).isEqualTo("データ層");
        assertThat(data.parentId()).isEqualTo("api");

        ArchitectureNode web = model.nodes().get(0);
        assertThat(web.id()).isEqualTo("web");
        assertThat(web.kind()).isEqualTo(ArchitectureNode.Kind.SERVICE);
        assertThat(web.icon().builtin()).isEqualTo(ArchitectureIcon.SERVER);
        assertThat(web.title()).isEqualTo("Web");
        assertThat(web.parentGroupId()).isEqualTo("api");
        ArchitectureNode db = model.nodes().get(2);
        assertThat(db.icon().builtin()).isEqualTo(ArchitectureIcon.DATABASE);
        assertThat(db.parentGroupId()).isEqualTo("data");
        ArchitectureNode cache = model.nodes().get(3);
        assertThat(cache.icon().builtin()).isEqualTo(ArchitectureIcon.DISK);
        ArchitectureNode gateway = model.nodes().get(4);
        assertThat(gateway.icon().builtin()).isEqualTo(ArchitectureIcon.INTERNET);
        assertThat(gateway.parentGroupId()).isNull();
        ArchitectureNode j1 = model.nodes().get(5);
        assertThat(j1.kind()).isEqualTo(ArchitectureNode.Kind.JUNCTION);
        assertThat(j1.isService()).isFalse();
        assertThat(j1.icon()).isNull();
        assertThat(j1.title()).isNull();
        assertThat(j1.parentGroupId()).isEqualTo("api");
        assertThat(model.nodes().get(6).parentGroupId()).isNull();

        ArchitectureEdge first = model.edges().get(0);
        assertThat(first.sourceId()).isEqualTo("web");
        assertThat(first.targetId()).isEqualTo("app");
        assertThat(first.sourceSide()).isEqualTo(ArchitectureSide.RIGHT);
        assertThat(first.targetSide()).isEqualTo(ArchitectureSide.LEFT);
        assertThat(first.sourceArrow()).isFalse();
        assertThat(first.targetArrow()).isFalse();
        assertThat(first.sourceGroup()).isFalse();
        assertThat(first.targetGroup()).isFalse();
        ArchitectureEdge second = model.edges().get(1);
        assertThat(second.sourceSide()).isEqualTo(ArchitectureSide.BOTTOM);
        assertThat(second.targetSide()).isEqualTo(ArchitectureSide.TOP);
        assertThat(second.sourceArrow()).isFalse();
        assertThat(second.targetArrow()).isTrue();
        ArchitectureEdge third = model.edges().get(2);
        assertThat(third.sourceArrow()).isTrue();
        assertThat(third.targetArrow()).isTrue();
        ArchitectureEdge fourth = model.edges().get(3);
        assertThat(fourth.sourceArrow()).isTrue();
        assertThat(fourth.targetArrow()).isFalse();
        assertThat(fourth.targetGroup()).isTrue();
        assertThat(fourth.line()).isEqualTo(14);

        ArchitectureModel defaults = parse("""
                architecture;
                GROUP g
                SERVICE s[Title] IN g
                junction j in g
                s:R -- L:j
                """);
        assertThat(defaults.groups().get(0).icon().builtin()).isEqualTo(ArchitectureIcon.CLOUD);
        assertThat(defaults.groups().get(0).title()).isEqualTo("g");
        ArchitectureNode s = defaults.nodes().get(0);
        assertThat(s.icon().builtin()).isEqualTo(ArchitectureIcon.SERVER);
        assertThat(s.title()).isEqualTo("Title");
        assertThat(s.parentGroupId()).isEqualTo("g");
        assertThat(defaults.edges().get(0).targetId()).isEqualTo("j");
    }

    @Test
    void rejectsInvalidSyntaxStylingAndEdges() {
        List<String> invalid = List.of(
                "architecture extra\ngroup g\n",
                "other\ngroup g\n",
                "architecture\n",
                "architecture\nup\n",
                "architecture\ngroup\n",
                "architecture\ngroup g()\n",
                "architecture\ngroup g(unknown)[T]\n",
                "architecture\ngroup g(cloud\n",
                "architecture\ngroup g[Title\n",
                "architecture\ngroup g[]\n",
                "architecture\ngroup g[   ]\n",
                "architecture\ngroup g[Title] extra\n",
                "architecture\ngroup g in missing\n",
                "architecture\ngroup a\ngroup b in a extra\n",
                "architecture\nservice\n",
                "architecture\nservice s(server)[T] in\n",
                "architecture\nservice s(cloud)[T] extra\n",
                "architecture\nservice s(cloud)[T] in missing\n",
                "architecture\njunction\n",
                "architecture\njunction j(server)\n",
                "architecture\njunction j[T]\n",
                "architecture\njunction j in missing\n",
                "architecture\njunction j extra\n",
                "architecture\ngroup g\nservice g\n",
                "architecture\nservice a\njunction a\n",
                "architecture\ngroup g\nservice a in g\nservice a\n",
                "architecture\nservice a\na:R -- L:b\n",
                "architecture\ngroup g\ngroup h\ng:R -- L:h\n",
                "architecture\nservice a\nservice b\na{group}:R -- L:b\n",
                "architecture\ngroup g\njunction j in g\nservice a in g\na:R -- L:j{group}\n",
                "architecture\nservice a\na:R -- R:a\n",
                "architecture\nservice a\nservice b\na:r -- L:b\n",
                "architecture\nservice a\nservice b\na:X -- L:b\n",
                "architecture\nservice a\nservice b\na:R -- b\n",
                "architecture\nservice a\nservice b\na -- L:b\n",
                "architecture\nservice a\nservice b\na:R --- L:b\n",
                "architecture\nservice a\nservice b\na:R -.-> L:b\n",
                "architecture\nservice a\nservice b\na:R -> L:b\n",
                "architecture\nservice a\nservice b\na:R -- L:b extra\n",
                "architecture\nservice a\nservice b\na{groups}:R -- L:b\n",
                "architecture\nservice a\nservice b\na:R -- L:b{group} extra\n",
                "architecture\nalign row a b\n",
                "architecture\ngroup g\nstyle g fill:#fff\n",
                "architecture\nclassDef c fill:#fff\n",
                "architecture\nclass a c\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> parse(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(InternalParseException.class);
        }
        assertThatThrownBy(() -> parse("architecture\ngroup g(unknown)[T]\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unsupported architecture icon")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(2));
        assertThatThrownBy(() -> parse("architecture\ngroup g[Title\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unterminated architecture title");
        assertThatThrownBy(() -> parse("architecture\nservice a\na:R -- L:b\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unknown architecture node")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> parse("architecture\nservice a\na:R -- R:a\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("itself");
        assertThatThrownBy(() -> parse("architecture\ngroup g\nstyle g fill:#fff\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("styling")
                .satisfies(e -> {
                    assertThat(((InternalParseException) e).line()).isEqualTo(3);
                    assertThat(((InternalParseException) e).column()).isEqualTo(1);
                });
        assertThatThrownBy(() -> parse("architecture\nalign row a b\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("align");
        assertThat(parse("architecture\nservice a(server)\nservice b\njunction j\n"))
                .satisfies(model -> {
                    assertThat(model.nodes().get(0).title()).isEqualTo("a");
                    assertThat(model.nodes().get(0).icon().builtin()).isEqualTo(ArchitectureIcon.SERVER);
                    assertThat(model.nodes().get(1).title()).isEqualTo("b");
                    assertThat(model.nodes().get(2).kind()).isEqualTo(ArchitectureNode.Kind.JUNCTION);
                });
    }

    @Test
    void limitsAreEnforced() {
        StringBuilder groups = new StringBuilder("architecture\n");
        for (int i = 0; i < 200; i++) {
            groups.append("group g").append(i).append('\n');
        }
        assertThat(parse(groups.toString()).groups()).hasSize(200);
        assertThatThrownBy(() -> parse(groups + "group extra\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum group count");

        StringBuilder deep = new StringBuilder("architecture\n");
        deep.append("group g0\n");
        for (int i = 1; i < 20; i++) {
            deep.append("group g").append(i).append(" in g").append(i - 1).append('\n');
        }
        assertThat(parse(deep.toString()).groups()).hasSize(20);
        assertThatThrownBy(() -> parse(deep + "group deep in g19\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("nesting depth");

        StringBuilder nodes = new StringBuilder("architecture\n");
        for (int i = 0; i < 1000; i++) {
            nodes.append("service s").append(i).append('\n');
        }
        assertThat(parse(nodes.toString()).nodes()).hasSize(1000);
        assertThatThrownBy(() -> parse(nodes + "service extra\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum node count");

        StringBuilder edges = new StringBuilder("architecture\nservice a\nservice b\n");
        for (int i = 0; i < 2000; i++) {
            edges.append("a:R -- L:b\n");
        }
        assertThat(parse(edges.toString()).edges()).hasSize(2000);
        assertThatThrownBy(() -> parse(edges + "a:R -- L:b\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum edge count");
    }
}
