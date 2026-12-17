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
package io.github.naofum.mermaid4j.internal.packet;

/**
 * Packet 図の 1 フィールド（ビット範囲とラベル）。
 */
public final class PacketField {

    private final int startBit;
    private final int endBit;
    private final String label;
    private final int line;
    private final int column;

    PacketField(int startBit, int endBit, String label, int line, int column) {
        this.startBit = startBit;
        this.endBit = endBit;
        this.label = label;
        this.line = line;
        this.column = column;
    }

    /** 開始ビット位置（0 始まり、含む）。 */
    public int startBit() {
        return startBit;
    }

    /** 終了ビット位置（含む）。 */
    public int endBit() {
        return endBit;
    }

    /** ビット数（終了 - 開始 + 1）。 */
    public int bitCount() {
        return endBit - startBit + 1;
    }

    /** 正規化前のラベル。 */
    public String label() {
        return label;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }
}
