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
 * 固定幅のダミー計測器を使った SVG ゴールデンテスト。
 * 更新は {@code -Dmermaid4j.snapshot.update=true}。
 */
class SvgSnapshotTest {

    private static final boolean UPDATE = Boolean.getBoolean("mermaid4j.snapshot.update");

    private static Map<String, String> fixtures() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("flowchart-basic", """
                flowchart TD
                  A[開始] --> B{条件は?}
                  B -->|Yes| C[処理1]
                  B -->|No| D[処理2]
                  C --> E[終了]
                  D --> E
                  E -.->|再試行| B
                """);
        map.put("flowchart-subgraph-style", """
                ---
                title: スタイルとサブグラフ
                config:
                  flowchart:
                    curve: linear
                ---
                flowchart LR
                  Start([開始]) --> A
                  subgraph front [フロントエンド]
                    A[画面]:::important --> B[状態管理]
                  end
                  classDef important fill:#ffe0b2,stroke:#e65100,stroke-width:2px,color:#000000
                  B -->|HTTP| C[(DB)]
                  C --> End([終了])
                """);
        map.put("flowchart-p1", """
                flowchart TB
                  accTitle: Flowchart P1
                  accDescr {
                    Nested clusters and labels
                  }
                  subgraph outer [外側]
                    direction LR
                    subgraph left [左]
                      A["`**開始**`"] --> B[処理]
                    end
                    subgraph right [右]
                      C{判定}
                    end
                    left --> right
                  end
                  B e1@--->|OK| C
                  D[(DB)]
                  classDef accent fill:#e3f2fd,stroke:#1565c0,stroke-width:2px,color:#0d47a1
                  class outer accent
                  style left stroke:#d32f2f
                  C -->|"`**Yes**`"| D
                  D -.->|#9829;| A
                  linkStyle e1 stroke:#2e7d32,stroke-width:2px
                """);
        map.put("sequence-advanced", """
                sequenceDiagram
                  autonumber
                  actor U as ユーザー
                  participant W as Web
                  participant A as API
                  U->>W: 注文
                  activate W
                  W->>+A: POST /orders
                  alt OK
                    A-->>W: 201
                  else NG
                    A--xW: 409
                  end
                  deactivate A
                  Note right of U: 再試行する
                  loop 最大3回
                    W->>W: リトライ判定
                  end
                  deactivate W
                """);
        map.put("pie-showdata", """
                pie showData
                  title 割合
                  "A" : 30
                  "B" : 45
                  "C" : 25
                """);
        map.put("class-basic", """
                ---
                title: クラス図サンプル
                ---
                classDiagram
                  direction LR
                  class Animal {
                    +String name
                    +eat() void
                  }
                  <<abstract>> Animal
                  class Duck {
                    +swim()
                  }
                  Animal <|-- Duck
                  Order "1" --> "*" LineItem : contains
                """);
        map.put("state-basic", """
                ---
                title: 状態図サンプル
                ---
                stateDiagram-v2
                  [*] --> Idle
                  Idle --> Running : start
                  Running --> Running : tick
                  state Processing {
                    direction LR
                    [*] --> Work
                    Work --> [*]
                  }
                  Running --> Processing : submit
                  Processing --> [*]
                  note right of Running : memo
                """);
        map.put("er-basic", """
                ---
                title: ER サンプル
                ---
                erDiagram
                  CUSTOMER ||--o{ ORDER : places
                  CUSTOMER {
                    string name PK
                    string email UK
                  }
                  ORDER {
                    int id PK
                    int customerId FK
                    string note "memo"
                  }
                """);
        map.put("sequence-p1", """
                sequenceDiagram
                  autonumber 10 2.5
                  box rgba(100, 149, 237, 0.2) フロントエンド
                    participant A as 画面
                    participant B as API
                  end
                  participant S as サービス
                  rect rgba(0, 255, 0, 0.1)
                    critical 接続確立
                      A<<->>+B: 開始
                    option タイムアウト
                      B-->>A: エラー
                    end
                    break 中断
                      A->>A: 通知
                    end
                  end
                  create participant W as Worker
                  B->>W: 生成
                  destroy W
                  B->>S: 完了
                """);
        map.put("mindmap-basic", """
                ---
                title: マインドマップサンプル
                ---
                mindmap
                  root((プロジェクト計画))
                    scope[範囲]
                      features(機能一覧)
                      limits((制約))
                    schedule{{スケジュール}}
                      phase1[設計]
                      phase2[実装]
                    risks)リスク(
                    note))注意((
                """);
        map.put("journey-basic", """
                ---
                title: ジャーニーサンプル
                ---
                journey
                  title ある一日
                  section 出社
                    お茶を入れる: 5: 自分
                    二階へ上がる: 3: 自分
                    仕事をする: 1: 自分, 猫
                    同僚と話す: 4: 自分, 同僚
                    会議に出席する: 2: 自分, 上司
                  section 帰宅
                    二階を降りる: 5: 自分
                    座る: 5: 自分
                """);
        map.put("gitgraph-basic", """
                ---
                title: GitGraph サンプル
                ---
                gitGraph LR:
                  commit id: "init"
                  commit id: "feature" type: HIGHLIGHT tag: "v0.1"
                  branch develop
                  commit id: "dev-1"
                  commit id: "dev-2" type: REVERSE
                  checkout main
                  commit id: "main-1"
                  merge develop id: "merge-1" tag: "v0.2"
                  cherry-pick id: "dev-1"
                """);
        map.put("timeline-basic", """
                ---
                title: タイムラインサンプル
                ---
                timeline LR
                  title 技術の歩み
                  section 2000年代
                    2002 : ブログ : RSS
                    2004 : SNS
                         : 動画共有
                  section 2010年代
                    2015 : モバイル : クラウド
                """);
        map.put("quadrant-basic", """
                ---
                title: Quadrant サンプル
                ---
                quadrantChart
                  title キャンペーンの到達度と反応
                  x-axis 低い到達度 --> 高い到達度
                  y-axis 低い反応 --> 高い反応
                  quadrant-1 拡大すべき
                  quadrant-2 宣伝が必要
                  quadrant-3 再評価
                  quadrant-4 改善の余地
                  Campaign A: [0.30, 0.60]
                  Campaign B:::boost: [0.45, 0.23]
                  Campaign C: [0.57, 0.69] radius: 8
                  Campaign D:::accent: [0.78, 0.34] color: #ff3300
                  classDef boost color: #109060, radius: 7, stroke-color: #310085, stroke-width: 2px
                  classDef accent color: #908342
                """);
        map.put("requirement-basic", """
                ---
                title: 要件図サンプル
                ---
                requirementDiagram
                  direction LR
                  requirement test_req {
                    id: 1
                    text: the test text.
                    risk: high
                    verifymethod: test
                  }
                  functionalRequirement perf_req {
                    id: 1.1
                    text: 高速に応答する
                    risk: medium
                    verifymethod: demonstration
                  }
                  element test_entity {
                    type: simulation
                    docRef: reqs/test_entity
                  }
                  element test_suite {
                    type: "test suite"
                  }
                  test_entity - satisfies -> test_req
                  test_req <- traces - perf_req
                  test_suite - verifies -> perf_req
                """);
        map.put("kanban-basic", """
                ---
                title: 開発ボード
                ---
                kanban
                  todo[Todo]
                    docs[Create Documentation]@{ assigned: 'knsv', priority: 'High' }
                    [Review specification]@{ ticket: MC-2037 }
                  progress[In Progress]
                    dev[Implement layout]@{ assigned: '山田', priority: 'Very High' }
                  done[Done]
                    release[Release]
                """);
        map.put("packet-basic", """
                ---
                title: UDP パケット
                ---
                packet-beta
                  title UDP Packet
                  +16: "送信元ポート"
                  +16: "宛先ポート"
                  32-47: "長さ"
                  +16: "チェックサム"
                  +2: "フラグ"
                """);
        map.put("architecture-basic", """
                ---
                title: システム構成
                ---
                architecture-beta
                  group api(cloud)[API]
                  group data(database)[データ層]
                  service web(server)[Web] in api
                  service app(server)[App] in api
                  service db(database)[DB] in data
                  service cache(disk)[Cache] in data
                  service gateway(internet)[Gateway]
                  junction j1 in api
                  web:R -- L:app
                  app:B --> T:j1
                  j1:B --> T:db
                  cache:R --> L:app{group}
                """);
        map.put("block-basic", """
                ---
                title: ブロック構成
                ---
                block-beta
                  columns 4
                  a["開始"] b("処理") c(["判断"]) d{{"共通"}}
                  block:sub:2
                    columns 2
                    e[("DB")] f>"入力"]
                  end
                  space:2
                  a -- "データ" --> b
                  b --> c
                  c --- d
                  b --> e
                  e --> f
                """);
        map.put("treemap-basic", """
                ---
                title: 製品構成比
                ---
                treemap
                "製品"
                    "電子機器"
                        "スマートフォン": 50
                        "パソコン": 30
                        "アクセサリ": 20
                    "衣類"
                        "メンズ": 40
                        "レディース": 40
                """);
        map.put("radar-basic", """
                ---
                title: スキル評価
                ---
                radar
                  axis speed["速度"], quality["品質"], cost["コスト"], ease["使いやすさ"]
                  curve a["案 A"]{80, 70, 90, 60}
                  curve b["案 B"]{60, 85, 70, 80}
                  max 100
                  min 0
                  ticks 4
                """);
        map.put("xychart-basic", """
                ---
                title: 売上推移
                ---
                xychart
                  x-axis "四半期" [Q1, Q2, Q3, Q4]
                  y-axis "売上 (百万円)" 0 --> 100
                  bar "売上" [20, 45, 70, 90]
                  line "傾向" [15, 40, 65, 95]
                """);
        map.put("sankey-basic", """
                ---
                title: エネルギー流
                ---
                sankey-beta

                %% source,target,value
                石炭, 発電, 40.5
                石炭, 暖房, 10
                発電, 産業, 30.5
                発電, "家庭, 冷暖房", 10
                暖房, "家庭, 冷暖房", 6
                産業, 損失, 30.5
                """);
        map.put("c4-basic", """
                ---
                title: C4 サンプル
                ---
                C4Context
                  title インターネットバンキング
                  Enterprise_Boundary(bank, "銀行") {
                    Person(customer, "顧客", "口座を持つ利用者")
                    System_Boundary(core, "基幹") {
                      System(banking, "インターネットバンキング", "残高照会と振込")
                      SystemDb_Ext(mainframe, "メインフレーム", "勘定系")
                    }
                  }
                  Rel(customer, banking, "利用する", "HTTPS")
                  BiRel(banking, mainframe, "照会する")
                  RelIndex(1, mainframe, customer, "通知を送る", "SMTP")
                """);
        map.put("gantt-basic", """
                gantt
                  title ガントサンプル
                  dateFormat YYYY-MM-DD
                  axisFormat %m/%d
                  excludes weekends
                  section 設計
                  要件定義 :done, req, 2026-01-05, 3d
                  設計 :active, des, after req, 5d
                  section 実装
                  コーディング :crit, coding, after des, 8d
                  リリース :milestone, rel, after coding, 0d
                """);
        map.put("flowchart-handdrawn", """
                ---
                title: 手書きフローチャート
                config:
                  look: handDrawn
                ---
                flowchart LR
                  A[開始] --> B{判定}
                  B -->|Yes| C((完了))
                  subgraph G[グループ]
                    D[処理] --> E[(DB)]
                  end
                """);
        map.put("sequence-handdrawn", """
                ---
                config:
                  look: handDrawn
                ---
                sequenceDiagram
                  participant A as Alice
                  actor B as Bob
                  A->>+B: Hello
                  Note over A,B: Memo
                  alt ok
                    B-->>-A: OK
                  else ng
                    B--xA: Fail
                  end
                """);
        return map;
    }

    @Test
    void matchesGoldenSvgFilesWithFixedMetrics() throws Exception {
        MermaidRenderer renderer = MermaidRenderer.builder().fontFamily("sans-serif").idPrefix("m4j").build();
        Path dir = Path.of("src", "test", "resources", "golden");
        if (UPDATE) {
            Files.createDirectories(dir);
        }
        for (Map.Entry<String, String> e : fixtures().entrySet()) {
            MermaidDiagram diagram = MermaidPipeline.render(renderer, e.getValue(), new StubTextMeasurer());
            String actual = diagram.svg();
            assertThat(diagram.warnings()).isEmpty();
            Path file = dir.resolve(e.getKey() + ".svg");
            if (UPDATE) {
                Files.writeString(file, actual, StandardCharsets.UTF_8);
            }
            assertThat(Files.exists(file)).as("golden file %s (run with -Dmermaid4j.snapshot.update=true)", file).isTrue();
            String expected = Files.readString(file, StandardCharsets.UTF_8);
            assertThat(actual).as("golden SVG %s", e.getKey()).isEqualTo(expected);
            TestSupport.assertCompatibleSvg(diagram);
        }
    }
}
