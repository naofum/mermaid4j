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

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 開発用の目視確認ギャラリー。テストからは実行せず、必要に応じて main から実行する。
 *
 * <pre>{@code
 * java -cp target/test-classes;target/classes io.github.naofum.mermaid4j.Gallery [outputDir]
 * }</pre>
 */
public final class Gallery {

    private Gallery() {
    }

    public static void main(String[] args) throws Exception {
        Path outDir = Path.of(args.length > 0 ? args[0] : "target/gallery");
        Files.createDirectories(outDir);
        MermaidRenderer renderer = MermaidRenderer.builder().fontFamily("Meiryo, Yu Gothic, sans-serif").build();
        Map<String, String> samples = new LinkedHashMap<>();
        samples.put("flowchart", """
                flowchart TD
                  A[開始] --> B{判定}
                  B -->|Yes| C[処理1]
                  B -->|No| D[処理2]
                  C --> E([終了])
                  D --> E
                """);
        samples.put("flowchart-subgraph", """
                flowchart TB
                  Start([開始]) --> A
                  subgraph front [フロントエンド]
                    A[画面] --> B[状態管理]
                  end
                  subgraph back [バックエンド]
                    C[API] --> D[(DB)]
                  end
                  B -->|HTTP| C
                  D --> End([終了])
                """);
        samples.put("sequence", """
                sequenceDiagram
                  autonumber
                  actor U as ユーザー
                  participant W as Web
                  participant A as API
                  U->>W: 注文
                  activate W
                  W->>+A: POST /orders
                  alt 在庫あり
                    A-->>W: 201 Created
                  else 在庫なし
                    A-->>W: 409 Conflict
                  end
                  deactivate A
                  Note right of U: 再試行する
                  deactivate W
                """);
        samples.put("flowchart-p1", """
                flowchart TB
                  accTitle: Flowchart P1 サンプル
                  accDescr: 入れ子サブグラフと P1 構文の例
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
        samples.put("sequence-p1", """
                sequenceDiagram
                  autonumber 10 5
                  box rgba(100, 149, 237, 0.2) フロントエンド
                    participant A as 画面
                    participant B as API
                  end
                  participant S as サービス
                  rect rgba(0, 255, 0, 0.1)
                    critical 接続確立
                      A<<->>+B: 開始
                    option タイムアウト
                      B-->>-A: エラー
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
        samples.put("mindmap", """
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
        samples.put("journey", """
                journey
                  title ある一日
                  section 出社
                    お茶を入れる: 5: 自分
                    二階へ上がる: 3: 自分
                    仕事をする: 1: 自分, 猫
                  section 帰宅
                    二階を降りる: 5: 自分
                    座る: 5: 自分
                """);
        samples.put("pie", """
                pie showData
                  title 割合
                  "A" : 30
                  "B" : 45
                  "C" : 25
                """);
        samples.put("class", """
                classDiagram
                  direction LR
                  class Animal {
                    +String name
                    #int age
                    +eat() void
                  }
                  <<abstract>> Animal
                  class Duck {
                    +swim()
                  }
                  Animal <|-- Duck
                  Order "1" --> "*" LineItem : contains
                """);
        samples.put("state", """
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
                  note right of Running : メモ
                """);
        samples.put("er", """
                erDiagram
                  CUSTOMER ||--o{ ORDER : places
                  CUSTOMER {
                    string name PK
                    string email UK
                  }
                  ORDER {
                    int id PK
                    int customerId FK
                    string note "任意のメモ"
                  }
                """);
        samples.put("gitgraph", """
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
        samples.put("timeline", """
                timeline LR
                  title 技術の歩み
                  section 2000年代
                    2002 : ブログ : RSS
                    2004 : SNS
                         : 動画共有
                  section 2010年代
                    2015 : モバイル : クラウド
                """);
        samples.put("quadrant", """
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
        samples.put("requirement", """
                requirementDiagram
                  direction LR
                  requirement test_req {
                    id: 1
                    text: 応答時間は 200ms 以内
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
                  }
                  test_entity - satisfies -> test_req
                  test_req <- traces - perf_req
                """);
        samples.put("treemap", """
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
        samples.put("kanban", """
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
        samples.put("packet", """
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
        samples.put("architecture", """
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
        samples.put("block", """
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
        samples.put("radar", """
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
        samples.put("xychart", """
                ---
                title: 売上推移
                ---
                xychart
                  x-axis "四半期" [Q1, Q2, Q3, Q4]
                  y-axis "売上 (百万円)" 0 --> 100
                  bar "売上" [20, 45, 70, 90]
                  line "傾向" [15, 40, 65, 95]
                """);
        samples.put("sankey", """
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
        samples.put("c4", """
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
        samples.put("gantt", """
                gantt
                  title リリース計画
                  dateFormat YYYY-MM-DD
                  axisFormat %m/%d
                  excludes weekends
                  section 設計
                  要件定義 :done, req, 2026-01-05, 3d
                  設計 :active, des, after req, 5d
                  section 実装
                  コーディング :crit, coding, after des, 10d
                  テスト :testing, after coding, 4d
                  リリース :milestone, rel, after testing, 0d
                """);
        StringBuilder html = new StringBuilder("<!doctype html><meta charset=\"utf-8\"><title>mermaid4j gallery</title><body>");
        for (Map.Entry<String, String> e : samples.entrySet()) {
            MermaidDiagram d = renderer.render(e.getValue());
            Files.writeString(outDir.resolve(e.getKey() + ".svg"), d.svg(), StandardCharsets.UTF_8);
            Files.write(outDir.resolve(e.getKey() + ".png"), d.png(2.0));
            html.append("<h2>").append(e.getKey()).append("</h2><img src=\"").append(e.getKey()).append(".svg\">");
            System.out.println(e.getKey() + ": " + d.width() + "x" + d.height() + " warnings=" + d.warnings());
        }
        Files.writeString(outDir.resolve("index.html"), html.append("</body>").toString(), StandardCharsets.UTF_8);
        System.out.println("wrote " + outDir.toAbsolutePath());
    }
}
