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
package io.github.naofum.mermaid4j.internal.classdiagram;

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
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ClassLayoutTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static ClassModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return ClassParser.parse(pre, ctx());
    }

    private static List<Rect> classRects(DiagramLayout layout, int count) {
        List<Rect> rects = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Group group = (Group) layout.nodes().get(i);
            SceneNode first = group.children().get(0);
            assertThat(first).isInstanceOf(RectNode.class);
            RectNode r = (RectNode) first;
            rects.add(new Rect(r.x(), r.y(), r.width(), r.height()));
        }
        return rects;
    }

    @Test
    void layoutInvariantsHoldForAllDirectionsAndCycles() {
        String source = """
                classDiagram
                  direction %s
                  class A {
                    +int x
                    +run() void
                  }
                  class B {
                    -String name
                  }
                  class C
                  class D
                  A <|-- B
                  B --> C : has
                  C --> A
                  D "1" ..> C : uses: more
                """;
        for (String dir : List.of("TB", "BT", "LR", "RL")) {
            ClassModel model = parse(source.formatted(dir));
            RenderContext ctx = ctx();
            DiagramLayout layout = ClassLayout.layout(model, ctx);
            assertThat(layout.width()).isGreaterThan(0);
            assertThat(layout.height()).isGreaterThan(0);
            List<Rect> rects = classRects(layout, model.classes().size());
            assertThat(rects).hasSize(4);
            for (int i = 0; i < rects.size(); i++) {
                Rect a = rects.get(i);
                assertThat(a.x()).isGreaterThanOrEqualTo(-1e-6);
                assertThat(a.y()).isGreaterThanOrEqualTo(-1e-6);
                assertThat(a.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
                assertThat(a.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
                for (int j = i + 1; j < rects.size(); j++) {
                    assertThat(a.intersects(rects.get(j))).as("%s intersects %s", a, rects.get(j)).isFalse();
                }
            }
            int relationCount = model.relations().size();
            for (int i = 0; i < relationCount; i++) {
                Group edge = (Group) layout.nodes().get(model.classes().size() + i);
                assertThat(edge.children()).isNotEmpty();
                assertThat(edge.children().get(0)).isInstanceOf(PathNode.class);
            }
            ClassModel model2 = parse(source.formatted(dir));
            DiagramLayout layout2 = ClassLayout.layout(model2, ctx());
            assertThat(classRects(layout2, model2.classes().size())).isEqualTo(rects);
            assertThat(layout2.width()).isEqualTo(layout.width());
            assertThat(layout2.height()).isEqualTo(layout.height());
        }
    }

    @Test
    void markersAndDashedLinesAreRenderedExplicitly() {
        String source = """
                classDiagram
                  class A
                  class B
                  class C
                  class D
                  class E
                  class F
                  class G
                  A <|-- B
                  A *-- C
                  A o-- D
                  A --> E
                  A -- F
                  A ..> G
                """;
        ClassModel model = parse(source);
        DiagramLayout layout = ClassLayout.layout(model, ctx());
        int base = model.classes().size();
        int[][] expectedChildren = {{2}, {2}, {2}, {2}, {1}, {2}};
        boolean[] dashed = {false, false, false, false, false, true};
        for (int i = 0; i < expectedChildren.length; i++) {
            Group edge = (Group) layout.nodes().get(base + i);
            assertThat(edge.children()).hasSize(expectedChildren[i][0]);
            PathNode strokePath = (PathNode) edge.children().get(0);
            assertThat(strokePath.stroke().dash().isEmpty()).isEqualTo(!dashed[i]);
        }
    }
}
