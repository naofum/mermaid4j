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
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PreprocessAndConfigTest {

    private static List<String> codes(MermaidDiagram d) {
        return d.warnings().stream().map(RenderWarning::code).toList();
    }

    @Test
    void handlesBomCrLfCommentsAndInitDirective() throws Exception {
        String source = "\uFEFF%% comment\r\n%%{init: {'theme': 'forest'}}%%\r\nflowchart LR\r\n  A --> B\r\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        assertThat(d.svg()).contains("fill=\"#cde498\""); // forest node fill
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void frontMatterTitleIsRenderedAndInSvgTitle() throws Exception {
        String source = "---\ntitle: 処理の流れ\nconfig:\n  theme: neutral\n---\nflowchart LR\n  A --> B\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        var doc = TestSupport.parse(d.svg());
        var titles = TestSupport.elementsByLocalName(doc, "title");
        assertThat(titles).hasSize(1);
        assertThat(titles.get(0).getTextContent()).isEqualTo("処理の流れ");
        assertThat(TestSupport.allText(doc)).contains("処理の流れ");
    }

    @Test
    void sequenceAndPieTitlesOverrideFrontMatterTitle() throws Exception {
        String seq = "---\ntitle: Front\n---\nsequenceDiagram\n  title 図のタイトル\n  A->>B: hi\n";
        var d1 = MermaidRenderer.create().render(seq);
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(d1.svg()), "title").get(0).getTextContent())
                .isEqualTo("図のタイトル");
        String pie = "---\ntitle: Front\n---\npie title 円のタイトル\n  \"A\" : 1\n  \"B\" : 2\n";
        var d2 = MermaidRenderer.create().render(pie);
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(d2.svg()), "title").get(0).getTextContent())
                .isEqualTo("円のタイトル");
    }

    @Test
    void sourceConfigCanSetFontAndFlowchartOptions() throws Exception {
        String source = "---\nconfig:\n  fontFamily: 'Meiryo, sans-serif'\n  fontSize: 20\n  flowchart:\n    curve: linear\n    wrappingWidth: 0\n---\n"
                + "flowchart LR\n  A[長いラベル] --> B\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        assertThat(d.svg()).contains("font-family=\"Meiryo, sans-serif\"").contains("font-size=\"20\"");
    }

    @Test
    void apiOptionsOverrideSourceConfig() throws Exception {
        String source = "%%{init: {'theme': 'forest'}}%%\nflowchart LR\n  A --> B\n";
        MermaidDiagram d = MermaidRenderer.builder().theme(Theme.DEFAULT).build().render(source);
        assertThat(d.svg()).contains("fill=\"#ececff\"").doesNotContain("fill=\"#cde498\"");
    }

    @Test
    void apiWrappingWidthAffectsWrappingAndOverridesSourceConfig() throws Exception {
        String label = "This is a very long label with many words that should wrap under a narrow width";
        String source = "flowchart LR\n  A[" + label + "] --> B\n";
        String sourceNoWrap = "---\nconfig:\n  flowchart:\n    wrappingWidth: 0\n---\n" + source;
        String sourceNarrow = "---\nconfig:\n  flowchart:\n    wrappingWidth: 40\n---\n" + source;
        MermaidDiagram unwrapped = MermaidRenderer.builder().wrappingWidth(0).build().render(source);
        MermaidDiagram narrow = MermaidRenderer.builder().wrappingWidth(40).build().render(source);
        MermaidDiagram defaultWidth = MermaidRenderer.create().render(source);
        assertThat(unwrapped.warnings()).isEmpty();
        assertThat(narrow.warnings()).isEmpty();
        assertThat(defaultWidth.warnings()).isEmpty();
        assertThat(narrow.svg()).isNotEqualTo(unwrapped.svg());
        assertThat(narrow.width()).isLessThan(unwrapped.width());
        assertThat(narrow.height()).isGreaterThan(unwrapped.height());
        assertThat(defaultWidth.width()).isLessThan(unwrapped.width());
        TestSupport.assertCompatibleSvg(narrow);
        TestSupport.assertCompatibleSvg(unwrapped);

        MermaidDiagram apiNoWrapOverridesConfig = MermaidRenderer.builder().wrappingWidth(0).build().render(sourceNarrow);
        assertThat(apiNoWrapOverridesConfig.warnings()).isEmpty();
        assertThat(apiNoWrapOverridesConfig.svg()).isEqualTo(unwrapped.svg());
        MermaidDiagram apiNarrowOverridesConfig = MermaidRenderer.builder().wrappingWidth(40).build().render(sourceNoWrap);
        assertThat(apiNarrowOverridesConfig.warnings()).isEmpty();
        assertThat(apiNarrowOverridesConfig.svg()).isEqualTo(narrow.svg());

        String mindmap = "mindmap\n  root[" + label + "]\n";
        MermaidDiagram mindUnwrapped = MermaidRenderer.builder().wrappingWidth(0).build().render(mindmap);
        MermaidDiagram mindNarrow = MermaidRenderer.builder().wrappingWidth(40).build().render(mindmap);
        assertThat(mindNarrow.svg()).isNotEqualTo(mindUnwrapped.svg());
        assertThat(mindNarrow.height()).isGreaterThan(mindUnwrapped.height());
    }

    @Test
    void unknownAndInvalidConfigProduceWarnings() {
        String source = "---\ntitle: T\nunknownTop: 1\nconfig:\n  unknownKey: 1\n  theme: purple\n  fontSize: 200\n  flowchart:\n    curve: wiggle\n    wrappingWidth: 5\n    htmlLabels: true\n    mystery: 1\n  layout: elk\n---\nflowchart LR\n  A --> B\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        List<String> codes = codes(d);
        assertThat(codes).contains(WarningCodes.CONFIG_UNKNOWN_KEY, WarningCodes.THEME_FALLBACK,
                WarningCodes.CONFIG_VALUE_IGNORED);
        long unknownCount = d.warnings().stream().filter(w -> w.code().equals(WarningCodes.CONFIG_UNKNOWN_KEY)).count();
        assertThat(unknownCount).isGreaterThanOrEqualTo(3);
        assertThat(d.svg()).contains("fill=\"#ececff\""); // fallback default theme
    }

    @Test
    void unsupportedFrontMatterIsIgnoredWithWarning() throws Exception {
        String source = "---\ntitle: Lost\nconfig:\n  anchors: &x\n    - a\n---\nflowchart LR\n  A --> B\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(codes(d)).contains(WarningCodes.CONFIG_UNSUPPORTED);
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(d.svg()), "title")).isEmpty();
    }

    @Test
    void unsupportedInitDirectiveIsIgnoredWithWarning() throws Exception {
        String source = "%%{init: someFunction({theme: 'dark'})}%%\nflowchart LR\n  A --> B\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(codes(d)).contains(WarningCodes.CONFIG_UNSUPPORTED);
        assertThat(d.svg()).contains("fill=\"#ececff\""); // default theme applied
    }

    @Test
    void multilineInitDirectiveIsSupported() throws Exception {
        String source = "%%{init: {\n  'theme': 'dark',\n  'flowchart': {'curve': 'step'}\n}}%%\nflowchart LR\n  A --> B\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        assertThat(d.svg()).contains("fill=\"#1f2020\"");
    }

    @Test
    void unterminatedFrontMatterAndInitAreParseErrors() {
        assertThatThrownBy(() -> MermaidRenderer.create().render("---\ntitle: X\nflowchart LR\n  A --> B\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("line 1");
        assertThatThrownBy(() -> MermaidRenderer.create().render("%%{init: {'theme': 'dark'}\nflowchart LR\n  A --> B\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("line 1");
    }
}
