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

/**
 * クラスのメンバー（属性またはメソッド）。
 *
 * @param visibility 可視性記号（{@code + - # ~}、なければ 0）
 * @param text       可視性記号を除いた表示テキスト
 * @param method     true ならメソッド
 */
public record ClassMember(char visibility, String text, boolean method) {

    /** ボックスに表示する 1 行（可視性記号を含む）。 */
    public String displayText() {
        return visibility == 0 ? text : visibility + text;
    }
}
