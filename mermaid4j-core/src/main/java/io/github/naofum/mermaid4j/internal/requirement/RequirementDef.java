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
package io.github.naofum.mermaid4j.internal.requirement;

/**
 * 要件定義。
 *
 * @param name        名前
 * @param kind        種別
 * @param id          ID
 * @param text        テキスト
 * @param risk        リスク
 * @param verifyMethod 検証方法
 * @param line        宣言行
 * @param column      宣言列
 */
public record RequirementDef(String name, RequirementKind kind, String id, String text, RequirementRisk risk,
                             VerificationMethod verifyMethod, int line, int column) implements RequirementNode {
}
