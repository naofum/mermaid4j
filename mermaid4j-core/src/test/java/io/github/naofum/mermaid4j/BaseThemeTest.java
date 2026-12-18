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
import io.github.naofum.mermaid4j.internal.style.ThemeVariables;
import io.github.naofum.mermaid4j.internal.style.Themes;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class BaseThemeTest {

    private static final String FLOW = "flowchart LR\n  A[開始] --> B{判定}\n";

    private static List<String> codes(MermaidDiagram d) {
        return d.warnings().stream().map(RenderWarning::code).toList();
    }

    private static int cornerPixel(MermaidDiagram d) throws Exception {
        var img = ImageIO.read(new ByteArrayInputStream(d.png(1.0)));
        return img.getRGB(0, 0) & 0xffffff;
    }

    @Test
    void baseThemePaletteAndResolutionThroughApiFrontMatterAndInit() throws Exception {
        assertThat(Theme.fromName("base")).isEqualTo(Theme.BASE);
        assertThat(Theme.fromName("BASE")).isEqualTo(Theme.BASE);
        assertThat(Theme.BASE.configName()).isEqualTo("base");

        ThemePalette base = Themes.of(Theme.BASE);
        assertThat(base.background().hex()).isEqualTo("#f4f4f4");
        assertThat(base.nodeFill().hex()).isEqualTo("#fff4dd");
        assertThat(base.nodeStroke().hex()).isEqualTo("#d4a017");
        assertThat(base.clusterFill().hex()).isEqualTo("#e8e8e8");
        assertThat(Themes.of(Theme.DEFAULT).background().hex()).isEqualTo("#ffffff");
        assertThat(Themes.of(Theme.DEFAULT).nodeFill().hex()).isEqualTo("#ececff");

        MermaidDiagram api = MermaidRenderer.builder().theme(Theme.BASE).build().render(FLOW);
        assertThat(api.warnings()).isEmpty();
        assertThat(api.svg())
                .contains("fill=\"#f4f4f4\"", "fill=\"#fff4dd\"", "stroke=\"#d4a017\"")
                .doesNotContain("fill=\"#ececff\"");
        assertThat(cornerPixel(api)).isEqualTo(0xf4f4f4);
        TestSupport.assertCompatibleSvg(api);
        TestSupport.assertPng(api.png(1.0), api.width(), api.height());

        String init = "%%{init: {'theme': 'BASE'}}%%\n" + FLOW;
        MermaidDiagram initialized = MermaidRenderer.create().render(init);
        assertThat(initialized.warnings()).isEmpty();
        assertThat(initialized.svg()).isEqualTo(api.svg());

        String frontMatter = "---\ntitle: T\nconfig:\n  theme: base\n---\n" + FLOW;
        MermaidDiagram configured = MermaidRenderer.create().render(frontMatter);
        MermaidDiagram expected = MermaidRenderer.builder().theme(Theme.BASE).build()
                .render("---\ntitle: T\n---\n" + FLOW);
        assertThat(configured.warnings()).isEmpty();
        assertThat(configured.svg()).isEqualTo(expected.svg());
    }

    @Test
    void themeVariablesOverrideFlowchartPaletteAndBackground() throws Exception {
        String source = """
                ---
                config:
                  theme: base
                  themeVariables:
                    background: "#fafafa"
                    primaryColor: "#112233"
                    primaryBorderColor: "#445566"
                    primaryTextColor: "#778899"
                    lineColor: "#aabbcc"
                    textColor: "#123456"
                    edgeLabelBackground: "#f0f0f0"
                ---
                flowchart LR
                  A[開始] -->|ラベル| B[完了]
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        assertThat(d.svg())
                .contains("fill=\"#fafafa\"", "fill=\"#112233\"", "stroke=\"#445566\"", "fill=\"#778899\"",
                        "stroke=\"#aabbcc\"", "fill=\"#123456\"", "fill=\"#f0f0f0\"");
        assertThat(cornerPixel(d)).isEqualTo(0xfafafa);
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());

        String styled = """
                ---
                config:
                  theme: base
                  themeVariables:
                    primaryColor: "#112233"
                    primaryBorderColor: "#445566"
                    primaryTextColor: "#778899"
                    lineColor: "#aabbcc"
                ---
                flowchart LR
                  classDef accent fill:#ff0000,stroke:#00ff00,color:#0000ff
                  A[開始]:::accent --> B[通常]
                  style B fill:#00ffff
                  linkStyle 0 stroke:#ff00ff
                """;
        MermaidDiagram explicit = MermaidRenderer.create().render(styled);
        assertThat(explicit.warnings()).isEmpty();
        assertThat(explicit.svg())
                .contains("fill=\"#ff0000\"", "stroke=\"#00ff00\"", "fill=\"#0000ff\"",
                        "fill=\"#00ffff\"", "stroke=\"#ff00ff\"");

        MermaidDiagram apiBackground = MermaidRenderer.builder().backgroundColor("#000000").build().render(source);
        assertThat(apiBackground.warnings()).isEmpty();
        assertThat(apiBackground.svg()).doesNotContain("fill=\"#fafafa\"").contains("fill=\"#000000\"");

        MermaidDiagram apiTheme = MermaidRenderer.builder().theme(Theme.DARK).build().render(source);
        assertThat(apiTheme.warnings()).isEmpty();
        assertThat(apiTheme.svg())
                .contains("fill=\"#fafafa\"", "fill=\"#112233\"")
                .doesNotContain("fill=\"#1f2020\"");
    }

    @Test
    void themeVariablesMergeFrontMatterAndInitInOrder() throws Exception {
        String source = """
                ---
                config:
                  theme: base
                  themeVariables:
                    primaryColor: "#112233"
                    lineColor: "#223344"
                ---
                %%{init: {'themeVariables': {'primaryColor': '#334455', 'lineColor': '#445566'}}}%%
                flowchart LR
                  A --> B
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        assertThat(d.svg())
                .contains("fill=\"#334455\"", "stroke=\"#445566\"")
                .doesNotContain("fill=\"#112233\"", "stroke=\"#223344\"");
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void themeVariablesMapToEveryAllowlistedPaletteToken() {
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("background", "#010101");
        vars.put("textColor", "#020202");
        vars.put("titleColor", "#030303");
        vars.put("lineColor", "#040404");
        vars.put("edgeLabelBackground", "#050505");
        vars.put("primaryColor", "#060606");
        vars.put("primaryBorderColor", "#070707");
        vars.put("primaryTextColor", "#080808");
        vars.put("secondaryColor", "#090909");
        vars.put("secondaryBorderColor", "#0a0a0a");
        vars.put("secondaryTextColor", "#0b0b0b");
        vars.put("tertiaryColor", "#0c0c0c");
        vars.put("tertiaryBorderColor", "#0d0d0d");
        vars.put("actorBkg", "#0e0e0e");
        vars.put("actorBorder", "#0f0f0f");
        vars.put("activationBkgColor", "#101010");
        vars.put("labelBoxBkgColor", "#111111");
        vars.put("labelBoxBorderColor", "#121212");
        vars.put("doneTaskBkgColor", "#131313");
        vars.put("doneTaskBorderColor", "#141414");
        vars.put("activeTaskBkgColor", "#151515");
        vars.put("activeTaskBorderColor", "#161616");
        vars.put("critBkgColor", "#171717");
        vars.put("critBorderColor", "#181818");
        vars.put("pie1", "#191919");
        vars.put("pie12", "#1a1a1a");
        List<RenderWarning> warnings = new ArrayList<>();
        ThemePalette p = ThemeVariables.resolve(Themes.of(Theme.BASE), vars, warnings);
        assertThat(warnings).isEmpty();
        assertThat(p.background().hex()).isEqualTo("#010101");
        assertThat(p.text().hex()).isEqualTo("#020202");
        assertThat(p.title().hex()).isEqualTo("#030303");
        assertThat(p.line().hex()).isEqualTo("#040404");
        assertThat(p.edgeLabelBackground().hex()).isEqualTo("#050505");
        assertThat(p.nodeFill().hex()).isEqualTo("#060606");
        assertThat(p.nodeStroke().hex()).isEqualTo("#070707");
        assertThat(p.nodeText().hex()).isEqualTo("#080808");
        assertThat(p.clusterFill().hex()).isEqualTo("#090909");
        assertThat(p.clusterStroke().hex()).isEqualTo("#0a0a0a");
        assertThat(p.clusterText().hex()).isEqualTo("#0b0b0b");
        assertThat(p.noteFill().hex()).isEqualTo("#0c0c0c");
        assertThat(p.noteStroke().hex()).isEqualTo("#0d0d0d");
        assertThat(p.actorFill().hex()).isEqualTo("#0e0e0e");
        assertThat(p.actorStroke().hex()).isEqualTo("#0f0f0f");
        assertThat(p.activationFill().hex()).isEqualTo("#101010");
        assertThat(p.blockFill().hex()).isEqualTo("#111111");
        assertThat(p.blockStroke().hex()).isEqualTo("#121212");
        assertThat(p.ganttDoneFill().hex()).isEqualTo("#131313");
        assertThat(p.ganttDoneStroke().hex()).isEqualTo("#141414");
        assertThat(p.ganttActiveFill().hex()).isEqualTo("#151515");
        assertThat(p.ganttActiveStroke().hex()).isEqualTo("#161616");
        assertThat(p.ganttCritFill().hex()).isEqualTo("#171717");
        assertThat(p.ganttCritStroke().hex()).isEqualTo("#181818");
        assertThat(p.pieColors()).hasSize(12);
        assertThat(p.pieColors().get(0).hex()).isEqualTo("#191919");
        assertThat(p.pieColors().get(11).hex()).isEqualTo("#1a1a1a");
        assertThat(p.pieColors().get(1).hex()).isEqualTo(Themes.of(Theme.BASE).pieColors().get(1).hex());
        assertThat(p.journeyScoreColors()).isEqualTo(Themes.of(Theme.BASE).journeyScoreColors());

        Map<String, Object> aliases = new LinkedHashMap<>();
        aliases.put("mainBkg", "#212121");
        aliases.put("nodeBorder", "#222222");
        aliases.put("nodeTextColor", "#232323");
        aliases.put("clusterBkg", "#242424");
        aliases.put("clusterBorder", "#252525");
        aliases.put("noteBkgColor", "#262626");
        aliases.put("noteBorderColor", "#272727");
        List<RenderWarning> aliasWarnings = new ArrayList<>();
        ThemePalette a = ThemeVariables.resolve(Themes.of(Theme.BASE), aliases, aliasWarnings);
        assertThat(aliasWarnings).isEmpty();
        assertThat(a.nodeFill().hex()).isEqualTo("#212121");
        assertThat(a.nodeStroke().hex()).isEqualTo("#222222");
        assertThat(a.nodeText().hex()).isEqualTo("#232323");
        assertThat(a.clusterFill().hex()).isEqualTo("#242424");
        assertThat(a.clusterStroke().hex()).isEqualTo("#252525");
        assertThat(a.noteFill().hex()).isEqualTo("#262626");
        assertThat(a.noteStroke().hex()).isEqualTo("#272727");
    }

    @Test
    void themeVariablesApplyToSequencePieAndGantt() throws Exception {
        String sequence = """
                ---
                config:
                  theme: base
                  themeVariables:
                    actorBkg: "#112233"
                    actorBorder: "#223344"
                    activationBkgColor: "#334455"
                    noteBkgColor: "#445566"
                    noteBorderColor: "#556677"
                    labelBoxBkgColor: "#667788"
                    labelBoxBorderColor: "#778899"
                    textColor: "#8899aa"
                ---
                sequenceDiagram
                  participant A as Alice
                  participant B as Bob
                  A->>+B: Hello
                  Note over A,B: Memo
                  alt ok
                    B-->>-A: OK
                  end
                """;
        MermaidDiagram seq = MermaidRenderer.create().render(sequence);
        assertThat(seq.warnings()).isEmpty();
        assertThat(seq.svg())
                .contains("fill=\"#112233\"", "stroke=\"#223344\"", "fill=\"#334455\"",
                        "fill=\"#445566\"", "stroke=\"#556677\"", "fill=\"#667788\"",
                        "stroke=\"#778899\"", "fill=\"#8899aa\"");
        TestSupport.assertCompatibleSvg(seq);

        String pie = """
                ---
                config:
                  theme: base
                  themeVariables:
                    pie1: "#112233"
                    pie2: "#445566"
                ---
                pie
                  "A" : 1
                  "B" : 1
                """;
        MermaidDiagram pieDiagram = MermaidRenderer.create().render(pie);
        assertThat(pieDiagram.warnings()).isEmpty();
        assertThat(pieDiagram.svg()).contains("fill=\"#112233\"", "fill=\"#445566\"");
        TestSupport.assertCompatibleSvg(pieDiagram);

        String gantt = """
                ---
                config:
                  theme: base
                  themeVariables:
                    doneTaskBkgColor: "#112233"
                    doneTaskBorderColor: "#223344"
                    activeTaskBkgColor: "#334455"
                    activeTaskBorderColor: "#445566"
                    critBkgColor: "#556677"
                    critBorderColor: "#667788"
                ---
                gantt
                  dateFormat YYYY-MM-DD
                  section S
                  Done :done, a, 2026-01-01, 2d
                  Active :active, b, after a, 2d
                  Crit :crit, c, after b, 2d
                """;
        MermaidDiagram ganttDiagram = MermaidRenderer.create().render(gantt);
        assertThat(ganttDiagram.warnings()).isEmpty();
        assertThat(ganttDiagram.svg())
                .contains("fill=\"#112233\"", "stroke=\"#223344\"", "fill=\"#334455\"",
                        "stroke=\"#445566\"", "fill=\"#556677\"", "stroke=\"#667788\"");
        TestSupport.assertCompatibleSvg(ganttDiagram);
    }

    @Test
    void unknownAndInvalidThemeVariablesWarnAndAreIgnored() throws Exception {
        String plain = "flowchart LR\n  A[開始] --> B[完了]\n";
        MermaidDiagram base = MermaidRenderer.builder().theme(Theme.BASE).build().render(plain);

        String invalid = """
                ---
                config:
                  theme: base
                  themeVariables:
                    mystery: "#ff0000"
                    darkMode: true
                    fontSize: 30
                    primaryColor: "not-a-color"
                    primaryBorderColor: 123
                    lineColor: "rgba(255, 0, 0, 0.5)"
                    secondaryColor: "transparent"
                ---
                """ + plain;
        MermaidDiagram ignored = MermaidRenderer.create().render(invalid);
        List<String> ignoredCodes = codes(ignored);
        assertThat(ignoredCodes.stream().filter(c -> c.equals(WarningCodes.CONFIG_UNKNOWN_KEY)).count())
                .isEqualTo(3);
        assertThat(ignoredCodes.stream().filter(c -> c.equals(WarningCodes.CONFIG_VALUE_IGNORED)).count())
                .isEqualTo(4);
        assertThat(ignored.svg()).isEqualTo(base.svg());
        TestSupport.assertCompatibleSvg(ignored);

        String notMap = "---\nconfig:\n  theme: base\n  themeVariables: \"#ff0000\"\n---\n" + plain;
        MermaidDiagram badShape = MermaidRenderer.create().render(notMap);
        assertThat(codes(badShape)).containsExactly(WarningCodes.CONFIG_VALUE_IGNORED);
        assertThat(badShape.svg()).isEqualTo(base.svg());

        String mixed = """
                ---
                config:
                  theme: base
                  themeVariables:
                    primaryColor: "#112233"
                    bogus: "#445566"
                    lineColor: "rgba(0, 0, 0, 0.5)"
                ---
                flowchart LR
                  A --> B
                """;
        MermaidDiagram partial = MermaidRenderer.create().render(mixed);
        assertThat(codes(partial)).contains(WarningCodes.CONFIG_UNKNOWN_KEY, WarningCodes.CONFIG_VALUE_IGNORED);
        assertThat(partial.svg()).contains("fill=\"#112233\"").doesNotContain("stroke=\"#445566\"");
        TestSupport.assertCompatibleSvg(partial);
    }
}
