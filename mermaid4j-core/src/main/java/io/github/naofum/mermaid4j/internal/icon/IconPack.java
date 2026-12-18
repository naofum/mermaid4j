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
package io.github.naofum.mermaid4j.internal.icon;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 1 つの Iconify JSON アイコンパック。
 */
public final class IconPack {

    private final String prefix;
    private final Map<String, IconDefinition> icons;

    IconPack(String prefix, Map<String, IconDefinition> icons) {
        this.prefix = prefix;
        this.icons = Collections.unmodifiableMap(new LinkedHashMap<>(icons));
    }

    public String prefix() {
        return prefix;
    }

    /** アイコン名から定義を返す。存在しなければ null。 */
    public IconDefinition icon(String name) {
        return icons.get(name);
    }

    public boolean hasIcon(String name) {
        return icons.containsKey(name);
    }

    public int size() {
        return icons.size();
    }

    public Map<String, IconDefinition> icons() {
        return icons;
    }
}
