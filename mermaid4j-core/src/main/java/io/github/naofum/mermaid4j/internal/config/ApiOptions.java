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
package io.github.naofum.mermaid4j.internal.config;

import io.github.naofum.mermaid4j.Look;
import io.github.naofum.mermaid4j.Theme;

import java.time.Duration;

/**
 * API のビルダーで明示されたオプション。null は未指定。
 */
public record ApiOptions(Theme theme, String fontFamily, Double fontSize, Double wrappingWidth, Look look,
                         String backgroundColor, String idPrefix, Duration timeout) {
}
