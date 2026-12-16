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
 * タイムアウト、資源上限、PNG 書き出し失敗など、描画時の失敗を表す例外。
 */
public class MermaidRenderException extends MermaidException {

    private static final long serialVersionUID = 1L;

    public MermaidRenderException(String message) {
        super(message);
    }

    public MermaidRenderException(String message, Throwable cause) {
        super(message, cause);
    }
}
