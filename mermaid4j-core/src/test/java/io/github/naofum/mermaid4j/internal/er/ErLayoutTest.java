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
package io.github.naofum.mermaid4j.internal.er;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneBounds;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ErLayoutTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static ErModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return ErParser.parse(pre, ctx());
    }

    private static List<Rect> entityRects(DiagramLayout layout, int entityCount) {
        List<Rect> rects = new ArrayList<>();
        for (int i = 0; i < entityCount; i++) {
            Group group = (Group) layout.nodes().get(i);
            RectNode r = (RectNode) group.children().get(0);
            rects.add(new Rect(r.x(), r.y(), r.width(), r.height()));
        }
        return rects;
    }

    private static int markerCount(ErCardinality cardinality) {
        return switch (cardinality) {
            case ONE, ZERO_OR_ONE -> 2;
            case ZERO_OR_MANY, ONE_OR_MANY -> 4;
        };
    }

    private static boolean overlapsInterior(Rect a, Rect b, double eps) {
        double w = Math.min(a.right(), b.right()) - Math.max(a.x(), b.x());
        double h = Math.min(a.bottom(), b.bottom()) - Math.max(a.y(), b.y());
        return w > eps && h > eps;
    }

    @Test
    void entityBoxesDoNotOverlapAndCardinalityMarkersStayOutsideEntities() {
        String source = """
                erDiagram
                  direction %s
                  CUSTOMER ||--o{ ORDER : places
                  ORDER ||--|{ LINE_ITEM : contains
                  CUSTOMER }|..|{ ADDRESS : uses
                  LINE_ITEM |o--o| PRODUCT : has
                  CUSTOMER {
                    string name PK
                    string email UK
                  }
                  ORDER {
                    int id PK
                    int customerId FK
                    string note "memo"
                  }
                """;
        for (String dir : List.of("TB", "BT", "LR", "RL")) {
            ErModel model = parse(source.formatted(dir));
            RenderContext ctx = ctx();
            DiagramLayout layout = ErLayout.layout(model, ctx);
            int entityCount = model.entities().size();
            assertThat(entityCount).isEqualTo(5);
            List<Rect> entityRects = entityRects(layout, entityCount);
            for (int i = 0; i < entityRects.size(); i++) {
                Rect a = entityRects.get(i);
                assertThat(a.x()).isGreaterThanOrEqualTo(-1e-6);
                assertThat(a.y()).isGreaterThanOrEqualTo(-1e-6);
                assertThat(a.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
                assertThat(a.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
                for (int j = i + 1; j < entityRects.size(); j++) {
                    assertThat(a.intersects(entityRects.get(j))).as("entity overlap %s / %s", a,
                            entityRects.get(j)).isFalse();
                }
            }
            assertThat(model.relationships()).hasSize(4);
            for (ErRelationship rel : model.relationships()) {
                Group edge = (Group) layout.nodes().get(entityCount + rel.index());
                PathNode stroke = (PathNode) edge.children().get(0);
                assertThat(stroke.stroke().dash().isEmpty()).isEqualTo(rel.identifying());
                int expectedMarkers = markerCount(rel.leftCardinality()) + markerCount(rel.rightCardinality());
                assertThat(edge.children()).hasSize(1 + expectedMarkers);
                for (int i = 1; i < edge.children().size(); i++) {
                    SceneNode marker = edge.children().get(i);
                    SceneBounds.Bounds b = SceneBounds.of(marker);
                    Rect markerRect = new Rect(b.minX(), b.minY(), b.width(), b.height());
                    for (Rect entity : entityRects) {
                        assertThat(overlapsInterior(markerRect, entity, 0.01))
                                .as("marker %s overlaps entity %s (%s)", markerRect, entity, rel)
                                .isFalse();
                    }
                }
            }
            RenderContext ctx2 = ctx();
            DiagramLayout again = ErLayout.layout(parse(source.formatted(dir)), ctx2);
            assertThat(entityRects(again, entityCount)).isEqualTo(entityRects);
            assertThat(again.width()).isEqualTo(layout.width());
            assertThat(again.height()).isEqualTo(layout.height());
        }
    }
}
