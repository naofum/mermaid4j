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
package io.github.naofum.mermaid4j.internal.preprocess;

import io.github.naofum.mermaid4j.RenderWarning;

import java.util.List;
import java.util.Map;

/**
 * 前処理済みの入力。
 *
 * @param title     Front Matter のタイトル（なければ null）
 * @param config    Front Matter と init ディレクティブをマージした設定
 * @param lines     本文行（空行を含む。コメント・Front Matter・init は除く）
 * @param warnings  前処理で発生した警告
 */
public record PreprocessedSource(String title, Map<String, Object> config, List<SourceLine> lines,
                                 List<RenderWarning> warnings) {

    public PreprocessedSource {
        config = java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(config));
        lines = List.copyOf(lines);
        warnings = List.copyOf(warnings);
    }
}
