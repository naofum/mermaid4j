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

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ASCII テキスト出力のゴールデンテスト。
 * 更新は {@code -Dmermaid4j.snapshot.update=true}。
 */
class AsciiSnapshotTest {

    private static final boolean UPDATE = Boolean.getBoolean("mermaid4j.snapshot.update");

    private record Fixture(String source, AsciiCharset charset) {
    }

    private static Map<String, Fixture> fixtures() {
        Map<String, Fixture> map = new LinkedHashMap<>();
        map.put("flowchart-basic", new Fixture("""
                flowchart TD
                  A[開始] --> B{条件は?}
                  B -->|Yes| C[処理1]
                  B -->|No| D[処理2]
                  C --> E[終了]
                  D --> E
                """, AsciiCharset.UNICODE));
        map.put("flowchart-subgraphs-lr", new Fixture("""
                flowchart LR
                  subgraph front [フロントエンド]
                    A[画面] --> B[状態管理]
                  end
                  subgraph back [バックエンド]
                    C[API] --> D[(DB)]
                  end
                  B -->|HTTP| C
                """, AsciiCharset.UNICODE));
        map.put("flowchart-styles-ascii", new Fixture("""
                flowchart TD
                  A([Start]) -.-> B{Check}
                  B ==> C[OK]
                  C --o D[End]
                """, AsciiCharset.ASCII));
        map.put("sequence-basic", new Fixture("""
                sequenceDiagram
                  participant U as ユーザー
                  participant S as サーバー
                  U->>+S: 要求
                  S-->>-U: 応答
                """, AsciiCharset.UNICODE));
        map.put("sequence-blocks", new Fixture("""
                sequenceDiagram
                  title 注文処理
                  participant A as Alice
                  participant B as Bob
                  A->>B: request
                  alt success
                    B-->>A: 200 OK
                  else failure
                    B-->>A: 404
                  end
                  Note over A,B: ログ出力
                """, AsciiCharset.UNICODE));
        map.put("sequence-create-box-ascii", new Fixture("""
                sequenceDiagram
                  box Team
                    participant A as Alice
                    participant B as Bob
                  end
                  create participant C as Carol
                  A->>C: create
                  C->>B: hi
                  destroy C
                  A<<->>B: done
                """, AsciiCharset.ASCII));
        return map;
    }

    @Test
    void matchesGoldenAsciiFiles() throws Exception {
        Path dir = Path.of("src", "test", "resources", "golden", "ascii");
        if (UPDATE) {
            Files.createDirectories(dir);
        }
        MermaidRenderer renderer = MermaidRenderer.create();
        for (Map.Entry<String, Fixture> entry : fixtures().entrySet()) {
            AsciiDiagram diagram = renderer.renderAscii(entry.getValue().source(),
                    AsciiOptions.builder().charset(entry.getValue().charset()).build());
            String actual = diagram.text().replace("\r\n", "\n");
            Path file = dir.resolve(entry.getKey() + ".txt");
            if (UPDATE) {
                Files.writeString(file, actual, StandardCharsets.UTF_8);
            }
            assertThat(Files.exists(file))
                    .as("golden file %s (run with -Dmermaid4j.snapshot.update=true)", file)
                    .isTrue();
            String expected = Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n");
            assertThat(actual).as("golden ASCII %s", entry.getKey()).isEqualTo(expected);
        }
    }
}
