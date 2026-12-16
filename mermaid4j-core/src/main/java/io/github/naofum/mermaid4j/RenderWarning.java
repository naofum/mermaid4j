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

/**
 * 描画を止めない警告。
 *
 * @param code    警告コード（例: {@code CONFIG_UNKNOWN_KEY}）
 * @param line    行番号（1 始まり）。特定できない場合は 0
 * @param column  列番号（1 始まり）。特定できない場合は 0
 * @param message 英語の警告メッセージ
 */
public record RenderWarning(String code, int line, int column, String message) {

    public RenderWarning {
        if (code == null) {
            throw new NullPointerException("code");
        }
        if (message == null) {
            throw new NullPointerException("message");
        }
    }
}
