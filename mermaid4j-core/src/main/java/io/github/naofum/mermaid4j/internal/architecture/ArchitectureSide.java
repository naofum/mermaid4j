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
package io.github.naofum.mermaid4j.internal.architecture;

/**
 * Architecture 図のサービス／グループ境界の辺。
 */
public enum ArchitectureSide {
    TOP,
    BOTTOM,
    LEFT,
    RIGHT;

    /**
     * 1 文字の辺指定を解決する。未知なら null。
     */
    public static ArchitectureSide fromChar(char c) {
        return switch (c) {
            case 'T' -> TOP;
            case 'B' -> BOTTOM;
            case 'L' -> LEFT;
            case 'R' -> RIGHT;
            default -> null;
        };
    }
}
