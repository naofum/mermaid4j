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

import java.util.List;

/**
 * クラス定義。
 *
 * @param id           クラス ID（生の表記）
 * @param stereotype   注釈（{@code <<...>>} の中身、なければ null）
 * @param attributes   属性メンバー（出現順）
 * @param methods      メソッドメンバー（出現順）
 * @param line         最初の出現行
 * @param column       最初の出現列
 */
public record ClassDef(String id, String stereotype, List<ClassMember> attributes, List<ClassMember> methods,
                       int line, int column) {

    public ClassDef {
        attributes = List.copyOf(attributes);
        methods = List.copyOf(methods);
    }
}
