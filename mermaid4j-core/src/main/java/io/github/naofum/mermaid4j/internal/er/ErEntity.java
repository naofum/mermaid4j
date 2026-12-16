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

import java.util.List;

/**
 * エンティティ。
 *
 * @param id         エンティティ名
 * @param attributes 属性（出現順）
 * @param line       最初の出現行
 * @param column     最初の出現列
 */
public record ErEntity(String id, List<ErAttribute> attributes, int line, int column) {

    public ErEntity {
        attributes = List.copyOf(attributes);
    }
}
