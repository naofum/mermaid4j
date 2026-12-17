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
package io.github.naofum.mermaid4j.internal.layout;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.text.AwtTextMeasurer;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class LayeredLayoutTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new AwtTextMeasurer("sans-serif"), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static LayeredLayout.LNode node(String id, double w, double h) {
        return new LayeredLayout.LNode(id, w, h);
    }

    private static LayeredLayout.LEdge edge(int idx, String from, String to) {
        return new LayeredLayout.LEdge(idx, from, to);
    }

    private static void assertNoOverlap(LayeredLayout.Result r) {
        List<Rect> rects = new ArrayList<>(r.rects().values());
        for (int i = 0; i < rects.size(); i++) {
            Rect a = rects.get(i);
            assertThat(Double.isFinite(a.x()) && Double.isFinite(a.y()) && a.width() > 0 && a.height() > 0).isTrue();
            for (int j = i + 1; j < rects.size(); j++) {
                assertThat(a.intersects(rects.get(j))).as("rect %s intersects %s", a, rects.get(j)).isFalse();
            }
        }
    }

    @Test
    void minLengthExpandsRanksAndInsertsVias() {
        List<LayeredLayout.LNode> nodes = List.of(node("A", 80, 40), node("B", 80, 40), node("C", 80, 40));
        LayeredLayout.Result normal = LayeredLayout.layout(nodes,
                List.of(edge(0, "A", "B"), edge(1, "B", "C")), LayoutDirection.TB, ctx());
        LayeredLayout.Result spaced = LayeredLayout.layout(nodes,
                List.of(edge(0, "A", "B"), new LayeredLayout.LEdge(1, "B", "C", 3)), LayoutDirection.TB, ctx());
        double normalGap = normal.rects().get("C").centerY() - normal.rects().get("B").centerY();
        double spacedGap = spaced.rects().get("C").centerY() - spaced.rects().get("B").centerY();
        assertThat(spacedGap).isGreaterThan(normalGap * 2.0);
        assertThat(spaced.edges().get(1).vias()).hasSize(2);
        assertThat(spaced.edges().get(1).forward()).isTrue();
        assertNoOverlap(spaced);
    }

    @Test
    void chainRespectsAllFourDirections() {
        List<LayeredLayout.LNode> nodes = List.of(node("A", 80, 40), node("B", 80, 40), node("C", 80, 40));
        List<LayeredLayout.LEdge> edges = List.of(edge(0, "A", "B"), edge(1, "B", "C"));

        LayeredLayout.Result tb = LayeredLayout.layout(nodes, edges, LayoutDirection.TB, ctx());
        assertThat(tb.rects().get("A").centerY()).isLessThan(tb.rects().get("B").centerY());
        assertThat(tb.rects().get("B").centerY()).isLessThan(tb.rects().get("C").centerY());
        assertThat(tb.edges().get(0).forward()).isTrue();
        assertThat(tb.edges().get(0).vias()).isEmpty();
        assertNoOverlap(tb);

        LayeredLayout.Result bt = LayeredLayout.layout(nodes, edges, LayoutDirection.BT, ctx());
        assertThat(bt.rects().get("A").centerY()).isGreaterThan(bt.rects().get("B").centerY());
        assertThat(bt.rects().get("B").centerY()).isGreaterThan(bt.rects().get("C").centerY());
        assertNoOverlap(bt);

        LayeredLayout.Result lr = LayeredLayout.layout(nodes, edges, LayoutDirection.LR, ctx());
        assertThat(lr.rects().get("A").centerX()).isLessThan(lr.rects().get("B").centerX());
        assertThat(lr.rects().get("B").centerX()).isLessThan(lr.rects().get("C").centerX());
        // LR でもノードの見た目の幅・高さは入れ替えない
        assertThat(lr.rects().get("A").width()).isEqualTo(80);
        assertThat(lr.rects().get("A").height()).isEqualTo(40);
        assertNoOverlap(lr);

        LayeredLayout.Result rl = LayeredLayout.layout(nodes, edges, LayoutDirection.RL, ctx());
        assertThat(rl.rects().get("A").centerX()).isGreaterThan(rl.rects().get("B").centerX());
        assertThat(rl.rects().get("B").centerX()).isGreaterThan(rl.rects().get("C").centerX());
        assertNoOverlap(rl);
    }

    @Test
    void diamondPlacesBranchesSideBySideInSameLayer() {
        List<LayeredLayout.LNode> nodes = List.of(node("A", 80, 40), node("B", 80, 40), node("C", 80, 40), node("D", 80, 40));
        List<LayeredLayout.LEdge> edges = List.of(edge(0, "A", "B"), edge(1, "A", "C"), edge(2, "B", "D"), edge(3, "C", "D"));
        LayeredLayout.Result r = LayeredLayout.layout(nodes, edges, LayoutDirection.TB, ctx());
        Rect b = r.rects().get("B");
        Rect c = r.rects().get("C");
        assertThat(b.centerY()).isEqualTo(c.centerY());
        assertThat(Math.abs(b.centerX() - c.centerX())).isGreaterThanOrEqualTo(80.0);
        assertThat(r.rects().get("D").centerY()).isGreaterThan(b.centerY());
        assertThat(r.rects().get("A").centerX()).isCloseTo((b.centerX() + c.centerX()) / 2.0, org.assertj.core.data.Offset.offset(40.0));
        assertNoOverlap(r);
        for (LayeredLayout.EdgePath ep : r.edges().values()) {
            assertThat(ep.forward()).isTrue();
        }
    }

    @Test
    void cyclesAreBrokenAndBackEdgesFlaggedWithVias() {
        List<LayeredLayout.LNode> nodes = List.of(node("A", 80, 40), node("B", 80, 40), node("C", 80, 40));
        List<LayeredLayout.LEdge> edges = List.of(edge(0, "A", "B"), edge(1, "B", "C"), edge(2, "C", "A"));
        LayeredLayout.Result r = LayeredLayout.layout(nodes, edges, LayoutDirection.TB, ctx());
        assertThat(r.edges().get(0).forward()).isTrue();
        assertThat(r.edges().get(1).forward()).isTrue();
        assertThat(r.edges().get(2).forward()).isFalse();
        assertThat(r.edges().get(2).vias()).hasSize(1);
        assertThat(r.rects().get("A").centerY()).isLessThan(r.rects().get("C").centerY());
        assertNoOverlap(r);
    }

    @Test
    void longEdgeGetsDummyViasBetweenEndpoints() {
        List<LayeredLayout.LNode> nodes = List.of(node("A", 80, 40), node("B", 80, 40), node("C", 80, 40), node("D", 80, 40));
        List<LayeredLayout.LEdge> edges = List.of(edge(0, "A", "B"), edge(1, "B", "C"), edge(2, "C", "D"), edge(3, "A", "D"));
        LayeredLayout.Result r = LayeredLayout.layout(nodes, edges, LayoutDirection.TB, ctx());
        LayeredLayout.EdgePath longEdge = r.edges().get(3);
        assertThat(longEdge.forward()).isTrue();
        assertThat(longEdge.vias()).hasSize(2);
        double ay = r.rects().get("A").centerY();
        double dy = r.rects().get("D").centerY();
        for (var via : longEdge.vias()) {
            assertThat(via.y()).isGreaterThan(ay).isLessThan(dy);
        }
        // 逆向き（D→A）の長エッジでは via が逆順になる
        LayeredLayout.Result rev = LayeredLayout.layout(nodes,
                List.of(edge(0, "A", "B"), edge(1, "B", "C"), edge(2, "C", "D"), edge(3, "D", "A")),
                LayoutDirection.TB, ctx());
        LayeredLayout.EdgePath back = rev.edges().get(3);
        assertThat(back.forward()).isFalse();
        assertThat(back.vias()).hasSize(2);
        assertThat(back.vias().get(0).y()).isGreaterThan(back.vias().get(1).y());
        assertNoOverlap(r);
        assertNoOverlap(rev);
    }

    @Test
    void selfLoopsAreExcludedFromRanking() {
        List<LayeredLayout.LNode> nodes = List.of(node("A", 80, 40), node("B", 80, 40));
        List<LayeredLayout.LEdge> edges = List.of(edge(0, "A", "A"), edge(1, "A", "B"));
        LayeredLayout.Result r = LayeredLayout.layout(nodes, edges, LayoutDirection.TB, ctx());
        assertThat(r.edges().get(0).forward()).isFalse();
        assertThat(r.edges().get(0).vias()).isEmpty();
        assertThat(r.edges().get(1).forward()).isTrue();
        assertThat(r.rects().get("A").centerY()).isLessThan(r.rects().get("B").centerY());
        assertNoOverlap(r);
    }

    @Test
    void multipleEdgesAndDisconnectedComponentsAreSupported() {
        List<LayeredLayout.LNode> nodes = List.of(node("A", 100, 40), node("B", 60, 50), node("C", 70, 30), node("D", 50, 30));
        List<LayeredLayout.LEdge> edges = List.of(edge(0, "A", "B"), edge(1, "A", "B"), edge(2, "A", "B"),
                edge(3, "C", "D"));
        LayeredLayout.Result r = LayeredLayout.layout(nodes, edges, LayoutDirection.TB, ctx());
        assertThat(r.rects()).hasSize(4);
        assertThat(r.edges()).hasSize(4);
        assertNoOverlap(r);
        // 決定性
        LayeredLayout.Result r2 = LayeredLayout.layout(nodes, edges, LayoutDirection.TB, ctx());
        assertThat(r2.rects()).isEqualTo(r.rects());
        assertThat(r2.edges()).isEqualTo(r.edges());
    }

    @Test
    void randomGraphsHaveNoOverlappingNodesAndAreDeterministic() {
        Random rnd = new Random(20261216L);
        for (int round = 0; round < 5; round++) {
            int n = 24;
            List<LayeredLayout.LNode> nodes = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                nodes.add(node("n" + i, 60 + rnd.nextInt(50), 36 + rnd.nextInt(20)));
            }
            List<LayeredLayout.LEdge> edges = new ArrayList<>();
            for (int e = 0; e < 45; e++) {
                int a = rnd.nextInt(n);
                int b = rnd.nextInt(n);
                edges.add(edge(e, "n" + a, "n" + b));
            }
            LayoutDirection dir = LayoutDirection.values()[round % 4];
            LayeredLayout.Result r = LayeredLayout.layout(nodes, edges, dir, ctx());
            assertThat(r.rects()).hasSize(n);
            assertThat(r.edges()).hasSize(edges.size());
            assertNoOverlap(r);
            for (Rect rect : r.rects().values()) {
                assertThat(rect.x()).isGreaterThanOrEqualTo(-1e-6);
                assertThat(rect.y()).isGreaterThanOrEqualTo(-1e-6);
            }
            LayeredLayout.Result again = LayeredLayout.layout(nodes, edges, dir, ctx());
            assertThat(again.rects()).isEqualTo(r.rects());
            assertThat(again.edges()).isEqualTo(r.edges());
        }
    }
}
