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
package io.github.naofum.mermaid4j.md2doc4j;

import io.github.naofum.md2doc4j.spi.DiagramRenderException;
import io.github.naofum.md2doc4j.spi.DiagramRenderer;
import io.github.naofum.md2doc4j.spi.DiagramRequest;
import io.github.naofum.md2doc4j.spi.RenderedDiagram;
import io.github.naofum.mermaid4j.MermaidDiagram;
import io.github.naofum.mermaid4j.MermaidException;
import io.github.naofum.mermaid4j.MermaidRenderer;
import io.github.naofum.mermaid4j.Theme;

import java.time.Duration;

/**
 * mermaid4j を md2doc4j の {@link DiagramRenderer} として使うアダプター。
 *
 * <p>名前は {@code mermaid4j}、優先度は 50。v0.1 では {@code mmdc} より優先され、
 * {@code graaljs} より低い。未対応図種への自動フォールバックは行わない。</p>
 */
public final class Mermaid4jDiagramRenderer implements DiagramRenderer {

    /** 描画エンジン名。 */
    public static final String NAME = "mermaid4j";
    /** 出力仕様を変えたときに上げる改訂番号。 */
    static final int RENDERER_REVISION = 1;
    private static final double PNG_SCALE = 2.0;
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);
    private static final System.Logger LOG = System.getLogger(Mermaid4jDiagramRenderer.class.getName());

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public boolean supports(String language) {
        return language != null && language.equalsIgnoreCase("mermaid");
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public int priority() {
        return 50;
    }

    @Override
    public String cacheKey() {
        String version = null;
        Package pkg = MermaidRenderer.class.getPackage();
        if (pkg != null) {
            version = pkg.getImplementationVersion();
        }
        if (version == null || version.isBlank()) {
            version = "dev";
        }
        return "mermaid4j/" + version + "/" + RENDERER_REVISION + "/png@2";
    }

    @Override
    public void prepare() {
        // 事前読み込みは不要
    }

    @Override
    public RenderedDiagram render(DiagramRequest request) throws DiagramRenderException {
        if (request == null) {
            throw new DiagramRenderException("request must not be null");
        }
        Theme theme = Theme.fromName(request.option(DiagramRequest.THEME, "default"));
        if (theme == null) {
            logDebug("Unknown theme option '" + request.option(DiagramRequest.THEME, "default") + "'; using default");
            theme = Theme.DEFAULT;
        }
        String fontFamily = request.option(DiagramRequest.FONT_FAMILY, "sans-serif");
        try {
            MermaidRenderer.builder().fontFamily(fontFamily);
        } catch (IllegalArgumentException e) {
            logDebug("Invalid fontFamily option; using sans-serif");
            fontFamily = "sans-serif";
        }
        double fontSize = 16.0;
        String sizeText = request.option(DiagramRequest.FONT_SIZE, "16");
        try {
            double parsed = Double.parseDouble(sizeText.trim());
            if (Double.isFinite(parsed) && parsed >= 6.0 && parsed <= 72.0) {
                fontSize = parsed;
            } else {
                logDebug("fontSize option out of range; using 16");
            }
        } catch (NumberFormatException e) {
            logDebug("Invalid fontSize option; using 16");
        }
        Duration timeout = request.timeout();
        if (timeout == null || timeout.isZero() || timeout.isNegative()) {
            logDebug("Non-positive timeout option; using 30s");
            timeout = DEFAULT_TIMEOUT;
        }
        try {
            MermaidRenderer renderer = MermaidRenderer.builder()
                    .theme(theme)
                    .fontFamily(fontFamily)
                    .fontSize(fontSize)
                    .timeout(timeout)
                    .build();
            MermaidDiagram diagram = renderer.render(request.source());
            for (io.github.naofum.mermaid4j.RenderWarning warning : diagram.warnings()) {
                logDebug("mermaid4j warning " + warning.code() + ": " + warning.message());
            }
            byte[] png = diagram.png(PNG_SCALE);
            return new RenderedDiagram(png, diagram.svg(), diagram.width(), diagram.height());
        } catch (MermaidException e) {
            throw new DiagramRenderException("mermaid4j failed (" + e.getClass().getSimpleName() + "): "
                    + e.getMessage(), e);
        } catch (IllegalArgumentException e) {
            throw new DiagramRenderException("mermaid4j failed: " + e.getMessage(), e);
        }
    }

    private static void logDebug(String message) {
        LOG.log(System.Logger.Level.DEBUG, message);
    }
}
