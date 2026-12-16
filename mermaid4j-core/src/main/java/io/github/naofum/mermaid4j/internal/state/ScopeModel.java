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
package io.github.naofum.mermaid4j.internal.state;

import io.github.naofum.mermaid4j.internal.layout.LayoutDirection;

import java.util.List;

/**
 * 状態図のスコープ（トップレベルまたは複合状態の内部）。
 *
 * @param direction   レイアウト方向
 * @param states      このスコープに属する状態（出現順）
 * @param transitions このスコープの遷移（出現順）
 * @param hasStart    このスコープに開始疑似状態があるか
 * @param hasEnd      このスコープに終了疑似状態があるか
 */
public record ScopeModel(LayoutDirection direction, List<StateDef> states, List<StateTransition> transitions,
                         boolean hasStart, boolean hasEnd) {

    /** 開始疑似状態の内部 ID。 */
    public static final String START_ID = "\u0000start";
    /** 終了疑似状態の内部 ID。 */
    public static final String END_ID = "\u0000end";

    public ScopeModel {
        states = List.copyOf(states);
        transitions = List.copyOf(transitions);
    }
}
