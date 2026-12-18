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
package io.github.naofum.mermaid4j.internal.common;

/**
 * 警告コードの定数。
 */
public final class WarningCodes {

    public static final String CONFIG_UNSUPPORTED = "CONFIG_UNSUPPORTED";
    public static final String CONFIG_UNKNOWN_KEY = "CONFIG_UNKNOWN_KEY";
    public static final String CONFIG_VALUE_IGNORED = "CONFIG_VALUE_IGNORED";
    public static final String THEME_FALLBACK = "THEME_FALLBACK";
    public static final String STYLE_UNSUPPORTED = "STYLE_UNSUPPORTED";
    public static final String HTML_IGNORED = "HTML_IGNORED";
    public static final String DIRECTIVE_IGNORED = "DIRECTIVE_IGNORED";
    public static final String REFERENCE_UNKNOWN = "REFERENCE_UNKNOWN";
    public static final String FONT_FALLBACK = "FONT_FALLBACK";
    public static final String ACTIVATION_IGNORED = "ACTIVATION_IGNORED";
    public static final String ICON_UNSUPPORTED = "ICON_UNSUPPORTED";
    public static final String ICON_FALLBACK = "ICON_FALLBACK";

    private WarningCodes() {
    }
}
