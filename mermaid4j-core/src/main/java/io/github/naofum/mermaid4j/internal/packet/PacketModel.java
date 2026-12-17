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

import java.util.List;

/**
 * Packet 図の確定モデル。
 */
public final class PacketModel {

    private final String title;
    private final List<PacketField> fields;

    PacketModel(String title, List<PacketField> fields) {
        this.title = title;
        this.fields = List.copyOf(fields);
    }

    /** 本文のタイトル（未指定なら null）。 */
    public String title() {
        return title;
    }

    /** フィールド（宣言順）。 */
    public List<PacketField> fields() {
        return fields;
    }
}
