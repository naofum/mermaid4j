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

import io.github.naofum.mermaid4j.internal.icon.IconDefinition;

import java.util.Locale;
import java.util.Objects;

/**
 * Architecture 図のアイコン指定。組み込みアイコンまたは外部アイコンパックの定義のどちらかを持つ。
 *
 * @param builtin   組み込みアイコン（外部アイコンでは null）
 * @param external  外部アイコンの定義（組み込みでは null）
 * @param reference ソース上の参照名（外部アイコンでは {@code prefix:name}）
 */
public record ArchitectureIconSpec(ArchitectureIcon builtin, IconDefinition external, String reference) {

    public ArchitectureIconSpec {
        if ((builtin == null) == (external == null)) {
            throw new IllegalArgumentException("Exactly one of builtin or external must be set");
        }
        reference = Objects.requireNonNull(reference, "reference");
    }

    /** 組み込みアイコンから指定を作る。 */
    public static ArchitectureIconSpec ofBuiltin(ArchitectureIcon icon) {
        Objects.requireNonNull(icon, "icon");
        return new ArchitectureIconSpec(icon, null, icon.name().toLowerCase(Locale.ROOT));
    }

    /** 外部アイコンパックの定義から指定を作る。 */
    public static ArchitectureIconSpec ofExternal(String reference, IconDefinition external) {
        Objects.requireNonNull(reference, "reference");
        Objects.requireNonNull(external, "external");
        return new ArchitectureIconSpec(null, external, reference);
    }

    public boolean isBuiltin() {
        return builtin != null;
    }
}
