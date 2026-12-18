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

import java.util.List;

/**
 * ASCII テキスト出力の結果。不変かつスレッドセーフである。
 */
public final class AsciiDiagram {

    private final String text;
    private final DiagramType type;
    private final List<RenderWarning> warnings;

    AsciiDiagram(String text, DiagramType type, List<RenderWarning> warnings) {
        this.text = text;
        this.type = type;
        this.warnings = List.copyOf(warnings);
    }

    /**
     * プレーンテキストの図を返す。
     *
     * @return 改行で区切られたテキスト（末尾は改行）
     */
    public String text() {
        return text;
    }

    /**
     * 描画した図の種類を返す。
     *
     * @return 図種
     */
    public DiagramType type() {
        return type;
    }

    /**
     * 描画を止めなかった警告の不変リストを返す。
     *
     * @return 警告（出現順）
     */
    public List<RenderWarning> warnings() {
        return warnings;
    }
}
