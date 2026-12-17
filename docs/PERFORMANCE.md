# 性能とサイズ

計測日: 2026-12-16（v0.1.0）、2026-12-17（v0.2.0 の追加図種、v0.3.0 の Gantt、v0.4.0-SNAPSHOT の Sequence P1）

## 計測環境

- Windows 11、Amazon Corretto 21.0.11（`--release 17` でビルドした成果物を実行）
- Maven 3.9.11、`-Djava.awt.headless=true`
- フォント: `Yu Gothic, Meiryo, sans-serif`
- 各処理をウォームアップ後に複数回実行し、中央値を採用
- 計測用の小さな Java プログラム（リポジトリ外）から公開 API を呼び出し

## 描画性能

暖機後（フォント解決キャッシュ済み）の中央値です。

| 処理 | 計測値 | 仕様の目標（SPEC §11.6） |
|---|---|---|
| flowchart 10 ノード・15 エッジ（`flowchart TD`）の `render` | 1.16 ms | 25 ms 以下 |
| flowchart 100 ノード・150 エッジ（`flowchart TD`）の `render` | 7.31 ms | 300 ms 以下 |
| sequenceDiagram 50 メッセージ（6 参加者）の `render` | 1.65 ms | 25 ms 以下 |
| pie 10 スライスの `render` | 0.34 ms | 5 ms 以下 |
| pie 10 スライス（論理 425×278、PNG 850×556）の `png(2.0)` | 72.7 ms | 100 ms 以下（400×300 論理 px の目安） |
| sequenceDiagram 10 メッセージ（論理 699×553、PNG 1398×1106）の `png(2.0)` | 41.5 ms | — |
| flowchart 10 ノード（論理 232×915、PNG 464×1830）の `png(2.0)` | 93.3 ms | — |

### v0.2.0 追加図種（2026-12-17、同じ環境・フォント指定）

| 処理 | 計測値 | 論理サイズ | PNG 2 倍 |
|---|---|---|---|
| `classDiagram` 10 クラス・12 関係（属性・メソッド付き）の `render` | 1.25 ms | 215×1614 | 45.9 ms |
| `stateDiagram-v2` 10 状態・15 遷移（自己遷移・開始／終了付き）の `render` | 1.03 ms | 199×1170 | 33.1 ms |
| `erDiagram` 10 エンティティ・12 関係（属性付き）の `render` | 1.05 ms | 235×1764 | 76.4 ms |
| 参考: `flowchart TD` 10 ノード・13 エッジの `render` | 1.73 ms | 152×915 | 26.2 ms |

これらは追加図種の回帰確認用の簡易チェックであり、v0.1.0 の計測値とは入力形状が異なるため直接比較しません。v0.2 でも `render` は 10 要素規模で 1〜2 ms 台、PNG 化は 2 倍解像度で数十 ms 台に収まっています。

### v0.3.0 追加図種（2026-12-17、同じ環境・フォント指定）

| 処理 | 計測値 | 論理サイズ | PNG 2 倍 |
|---|---|---|---|
| `gantt` 12 タスク（2 セクション、除外週末、依存・状態タグ付き）の `render` | 3.42 ms | 1556×533 | 428.9 ms |

Gantt は横長（1556×533 論理 px、2 倍 PNG で 3112×1066 px）のため PNG 化の時間は大きくなりますが、`render` は 3.4 ms 程度です。`render` の性能目標（典型的な入力で 25 ms 以下）を満たしています。

### v0.4.0-SNAPSHOT Sequence P1（2026-12-17、同じ環境・フォント指定）

| 処理 | 計測値 | 論理サイズ | PNG 2 倍 |
|---|---|---|---|
| `sequenceDiagram` 5 メッセージ（3 参加者 + 生成/破棄 1、`box`・`rect`・`critical`/`option`・`break`・双方向矢印付き）の `render` | 3.19 ms | 478×517 | 59.6 ms |

背景矩形・参加者グループ・生成位置のボックスを含む標準的な入力で、`render` は 3.2 ms 程度、2 倍 PNG は約 60 ms です。`render` の性能目標（典型的な入力で 25 ms 以下）を満たしています。

補足:

- JVM で最初の 1 回だけ、インストール済みフォントの列挙に約 200 ms かかります（`AwtTextMeasurer` が静的にキャッシュ）。2 回目以降の `MermaidRenderer` 生成・描画では発生しません。
- `mermaid4j-md2doc4j` は PNG を 2 倍解像度で生成するため、図の論理サイズが大きいほど PNG 化の時間とメモリが支配的になります。
- `LayeredLayout` は 100 ノード・150 エッジ程度では層化・交差削減・座標調整を合わせても数 ms で完了します。
- 出力 PNG は、不透明な背景矩形がある場合は `TYPE_INT_RGB`、透明背景の場合は `TYPE_INT_ARGB` で生成します。

## jar サイズ

| 成果物 | サイズ | 備考 |
|---|---|---|
| `mermaid4j-core-0.1.0.jar` | 305,553 バイト（約 298 KiB） | 実行時依存なし。`META-INF/LICENSE` / `NOTICE` を含む |
| `mermaid4j-md2doc4j-0.1.0.jar` | 10,294 バイト（約 10 KiB） | 依存は core と `md2doc4j-core` のみ。`META-INF/LICENSE` / `NOTICE` を含む |
| `mermaid4j-core-0.2.0.jar` | 420,226 バイト（約 410 KiB） | クラス図・状態図・ER 図の追加による増加。実行時依存は引き続きゼロ |
| `mermaid4j-md2doc4j-0.2.0.jar` | 10,294 バイト（約 10 KiB） | アダプター本体のサイズはほぼ不変 |
| `mermaid4j-core-0.3.0.jar` | 463,697 バイト（約 453 KiB） | Gantt の追加による増加。実行時依存は引き続きゼロ |
| `mermaid4j-md2doc4j-0.3.0.jar` | 10,294 バイト（約 10 KiB） | アダプター本体のサイズはほぼ不変 |
| `mermaid4j-core-0.4.0-SNAPSHOT.jar` | 480,872 バイト（約 470 KiB） | Sequence P1 の追加による増加。実行時依存は引き続きゼロ |
| `mermaid4j-md2doc4j-0.4.0-SNAPSHOT.jar` | 10,321 バイト（約 10 KiB） | アダプター本体のサイズはほぼ不変 |
| 参考: `md2doc4j-mermaid-graaljs-0.3.1.jar` | 1,362,596 バイト | 別途 GraalJS / Truffle / ICU / Batik などの依存が必要 |

## テスト実行時間

`mvn verify`（Windows、Corretto 21、ヘッドレス）での目安:

- `mermaid4j-core`: 94 テスト（v0.1.0）、120 テスト（v0.2.0）、134 テスト（v0.3.0）、141 テスト（v0.4.0-SNAPSHOT）、約 10〜20 秒（初回フォント列挙と PNG 生成を含む）
- `mermaid4j-md2doc4j`: 6 テスト、約 5〜11 秒（docx 生成を含む）

## 再計測の目安

性能を変更した場合は、次の条件で再計測してこの文書を更新します。

- 暖機後の中央値で比較する
- フォントは計測環境で利用可能な同一のフォント指定にする
- PNG は論理サイズと倍率も併記する
- 条件や環境が異なる数値は比較せず、環境を明記する
