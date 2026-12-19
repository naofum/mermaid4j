# mermaid4j

Mermaid 図を **Java だけで** 解析・レイアウトし、SVG と PNG を出力するライブラリです。JavaScript エンジン、Node.js、ブラウザ、外部コマンド、Batik は使いません。Apache License 2.0 で公開します。

> **状態**: v0.22.0 は 2026-12-19 に確定しました。主要 22 図種（`flowchart` / `sequenceDiagram` / `pie` / `classDiagram` / `stateDiagram-v2` / `erDiagram` / `gantt` / `mindmap` / `journey` / `gitGraph` / `timeline` / `quadrantChart` / `requirementDiagram` / C4 図 / Sankey 図 / XY Chart / Radar 図 / Treemap 図 / Block 図 / Architecture 図 / Packet 図 / Kanban 図）に対応し、`flowchart` の P1 構文・入れ子サブグラフ、`sequenceDiagram` の P1 構文、`mindmap`、`journey`、`gitGraph`、`timeline`、`quadrantChart`、`requirementDiagram`、C4 図、Sankey 図、XY Chart、Radar 図、Treemap 図、Block 図、Architecture 図、Packet 図、Kanban 図を実装しています。v0.20.0 では CLI モジュール `mermaid4j-cli` と Architecture 図のローカル Iconify JSON アイコンパック対応、v0.21.0 ではモノクロテーマ `redux` / `redux-dark`、`base` テーマと `themeVariables`、`wrappingWidth` API、手書き風ルック `handDrawn` を追加しました。v0.22.0 では `flowchart` / `graph` と `sequenceDiagram` の ASCII テキスト出力を追加し、`md2doc4j-core` 0.3.2 と AssertJ 3.27.7 への更新で依存関係の脆弱性（CVE-2026-119078 / CVE-2026-24400）を修正しています。Maven Central と GitHub Release / タグ `0.22.0` で配布しています（`mermaid4j-parent` / `mermaid4j-core` / `mermaid4j-md2doc4j` / `mermaid4j-cli`）。`0.3.0`〜`0.20.0` は Maven Central 公開をスキップし GitHub Release / タグ配布、`0.2.0` と `0.21.0` は Maven Central で公開しています。

## 特徴（v0.22.0）

- **Pure Java**: Java 17 以降。`mermaid4j-core` の実行時依存はゼロ（JDK の `java.desktop` のみ使用）
- **SVG 出力**: Word 2016 以降や Batik で扱いやすい SVG 1.1 寄りのマークアップ。`foreignObject`、スクリプト、`style` 属性、CSS 変数、フィルター、SVG マーカーを使わない
- **PNG 出力**: SVG を解析し直さず、同じシーングラフから Java2D で直接描画。ヘッドレス環境で動作
- **テーマ**: `default` / `neutral` / `forest` / `dark` / `base` と色相を持たないグレースケールの `redux` / `redux-dark` を API・ソース内設定・CLI から選択可能（明示スタイルの色は保持）。`base` はソース内 `themeVariables` の安全な色許可リスト（不透明色のみ、未対応・不正値は警告して無視）でカスタマイズ可能
- **手書き風ルック**: `look: handDrawn`（API `Look.HAND_DRAWN`、CLI `--look handDrawn`）で `flowchart` / `classDiagram` / `stateDiagram` / `erDiagram` / `sequenceDiagram` の輪郭を固定シードの決定的なスケッチ線に変換。塗り・テキスト・矢印先端・小アイコンはそのまま、SVG / PNG 共通シーンで描画
- **対応図種**:
  - `flowchart` / `graph`（14 図形、P0 エッジ一式、入れ子サブグラフ・サブグラフ内 `direction`・サブグラフ端点・スタイル、エッジ ID・最小長・追加終端、複数 `linkStyle`、エンティティコード、Markdown 文字列、`accTitle` / `accDescr`）
  - `sequenceDiagram`（参加者、10 種の矢印（双方向含む）、アクティベーション、ノート、`loop` / `alt` / `opt` / `par` / `critical` / `option` / `break`、`rect`、`box`、`create` / `destroy`、自動採番の開始値・増分）
  - `pie`（`showData`、タイトル、最大剰余法のパーセント、凡例、小さいスライスの外側ラベル）
  - `classDiagram` / `classDiagram-v2`（クラス・注釈・属性／メソッド・可視性・関係マーカー・多重度・ラベル）
  - `stateDiagram-v2` / `stateDiagram`（状態説明・開始／終了・遷移・自己遷移・入れ子複合状態・方向・ノート）
  - `erDiagram`（エンティティ・属性の型／PK・FK・UK／コメント・識別／非識別関係・カーディナリティ記号）
  - `gantt`（日付書式・軸書式・除外日・セクション・タスク・依存関係・`done` / `active` / `crit` / `milestone`・完了／進行中／クリティカル表示）
  - `mindmap`（インデント階層、四角・角丸・円・雲・バースト・六角形の 6 図形、左右交互ツリー配置、枝ごとの色とコントラスト文字色、深さ別のエッジ太さ）
  - `journey`（セクション、タスク、1〜5 のスコアを 5 点で表示、アクター、折り返しカード配置、顔アイコンなしの代替表示）
  - `gitGraph`（`commit` / `branch` / `checkout` / `merge` / `cherry-pick`、タグ・ID・図形種別、LR / TB / BT の 3 方向、決定的 ID、ブランチ色・レーン配置）
  - `timeline`（期間、複数イベントと継続行、セクション、LR / TD の 2 方向、折り返しカード、セクション・期間ごとの色分け）
  - `quadrantChart`（0〜1 座標のデータ点、x / y 軸ラベル、4 象限ラベル、直接スタイルと `classDef`、固定 480 px 以上のプロット領域と自動拡張）
  - `requirementDiagram`（要件 6 種別・必須 4 項目、要素の任意の `type` / `docref`、7 種の関係、TB / BT / LR / RL、矢印付きエッジと関係ラベル）
  - C4 図（`C4Context` / `C4Container` / `C4Component` / `C4Dynamic` / `C4Deployment`、要素 20 種別、入れ子境界、`Rel` / `BiRel` / 方向ヒント別名 / `RelIndex`、カード・境界・矢印・ラベル）
  - Sankey 図（`sankey-beta` / `sankey`、3 列 CSV、引用符・カンマ・改行、DAG の層別レイアウト、値に比例したリボン、ノード名と値のラベル）
  - XY Chart（`xychart` / `xychart-beta`、縦横 2 方向、title、カテゴリ・数値 x 軸、y 軸範囲と自動範囲、bar / line と系列名、凡例、一定間隔の目盛りとラベル間引き）
  - Radar 図（`radar` / `radar-beta`、axis / curve、位置指定・key-value 値、showLegend / min / max / graticule circle・polygon / ticks、円形グリッド・軸線・凡例）
  - Treemap 図（`treemap` / `treemap-beta`、引用符付きラベルのインデント階層、セクションと葉の値、値比例のスクワリファイド配置、入れ子矩形、CJK ラベル）
  - Block 図（`block` / `block-beta`、`columns`、12 形状・幅指定・`space`、複合ブロックの入れ子とヘッダー、矢印・線・ラベル付きリンク、辺の等分ポートとリンクラベル）
  - Architecture 図（`architecture` / `architecture-beta`、group / service / junction、組み込みアイコン 5 種とローカル Iconify JSON アイコンパックの `prefix:name` 参照、外部アイコンはサービスの枠を消して `64×64 px` で表示・未解決時は `ICON_FALLBACK` 警告で枠付き既定アイコンへフォールバック、正方形の枠・枠外すぐ下の名称、`in` による入れ子、`T/B/L/R` 辺・矢印・`{group}` 指定の辺、辺の向きに応じた格子配置と障害物回避の直線／直角折れ線）
  - Packet 図（`packet` / `packet-beta`、ビット範囲・単一ビット・`+COUNT`、`title`、32 ビット行グリッド、ビット番号、行分割セグメントと `pieColors` 配色、収容時のみ描くラベル）
  - Kanban 図（`kanban` / `kanban-beta`、2 階層インデントの列・タスク、任意 ID、`@{...}` メタデータ（assigned / ticket / priority）、固定列幅ボード、タスクカード）
- **ASCII テキスト出力**: `MermaidRenderer.renderAscii` で `flowchart` / `graph` と `sequenceDiagram` を等幅プレーンテキストに変換。Unicode 罫線（既定）と ASCII 文字集合（`AsciiCharset.ASCII`）を選択でき、CJK は 2 セル幅、AWT フォント計測は不使用で出力は決定的
- **md2doc4j 連携**: `mermaid4j-md2doc4j` が `DiagramRenderer` 実装（名前 `mermaid4j`）を提供し、2 倍解像度の PNG と SVG を docx に埋め込む
- **CLI**: `mermaid4j-cli` が単一の Mermaid ファイル（`.mmd`）を SVG / PNG / ASCII テキスト（`.txt` または `-o -` の標準出力）に変換する。テーマ・フォント・背景・PNG 倍率・ローカル Iconify JSON アイコンパック・`--charset` を指定でき、警告は標準エラー出力、結果は終了コードで返す（picocli などの追加依存なし）
- **安全で決定的**: core はネットワーク・ファイルアクセスなし（アイコンパックは呼び出し側がローカルファイルから文字列で渡す）。ラベルは常にエスケープし、同じ入力からは同じ SVG を生成
- **軽量・高速**: core の jar は v0.22.0 で約 1039 KiB（v0.21.0 は約 971 KiB、v0.20.0 は約 951 KiB、v0.19.0 は約 878 KiB、v0.18.0 は約 861 KiB、v0.17.0 は約 849 KiB、v0.16.0 は約 809 KiB、v0.15.0 は約 763 KiB、v0.14.0 は約 722 KiB、v0.13.0 は約 694 KiB、v0.12.0 は約 675 KiB、v0.11.0 は約 632 KiB、v0.10.0 は約 599 KiB、v0.9.0 は約 578 KiB、v0.8.0 は約 558 KiB、v0.7.0 は約 534 KiB、v0.6.0 は約 519 KiB、v0.5.0 は約 497 KiB、v0.4.0 は約 470 KiB、v0.3.0 は約 453 KiB、v0.2.0 は約 410 KiB、v0.1.0 は約 298 KiB）。暖機後の描画は 10 要素規模で約 1〜5 ms（[docs/PERFORMANCE.md](docs/PERFORMANCE.md)）

Mermaid.js とピクセル単位で同じ見た目にはなりません。構文の互換性と、文書に埋め込んだときの読みやすさを優先しています。未対応の構文は、行・列付きの `MermaidParseException` で明示的に失敗します。対応範囲は [docs/SYNTAX.md](docs/SYNTAX.md) を参照してください。

## Maven 座標

Maven Central から取得できる最新版は `0.22.0` です。`0.3.0`〜`0.20.0` は Maven Central への公開をスキップしたため、GitHub Release（タグ `0.20.0` / `0.19.0` / `0.18.0` / `0.17.0` / `0.16.0` / `0.15.0` / `0.14.0` / `0.13.0` / `0.12.0` / `0.11.0` / `0.10.0` / `0.9.0` / `0.8.0` / `0.7.0` / `0.6.0` / `0.5.0` / `0.4.0` / `0.3.0`）からソースを取得してビルドして使います（例: `git checkout 0.20.0` のうえ `.\mvnw.cmd -DskipTests install`）。`0.21.0` と `0.22.0` は Maven Central の成果物（`mermaid4j-parent` / `mermaid4j-core` / `mermaid4j-md2doc4j` / `mermaid4j-cli`）をそのまま利用できます。

```xml
<dependency>
  <groupId>io.github.naofum.mermaid4j</groupId>
  <artifactId>mermaid4j-core</artifactId>
  <version>0.22.0</version>
</dependency>
```

md2doc4j の描画エンジンとして使う場合は `mermaid4j-md2doc4j` を追加します（`md2doc4j-core` 0.3.2 に依存）。

```xml
<dependency>
  <groupId>io.github.naofum.mermaid4j</groupId>
  <artifactId>mermaid4j-md2doc4j</artifactId>
  <version>0.22.0</version>
</dependency>
```

CLI は `mermaid4j-cli` を追加します（依存は `mermaid4j-core` のみ）。

```xml
<dependency>
  <groupId>io.github.naofum.mermaid4j</groupId>
  <artifactId>mermaid4j-cli</artifactId>
  <version>0.22.0</version>
</dependency>
```

v0.22.0 の CLI は `mermaid4j-cli` モジュールとして Maven Central と GitHub Release / タグ `0.22.0` で配布しています（jar の `Main-Class` は `io.github.naofum.mermaid4j.cli.Main`）。

## 使い方

```java
import io.github.naofum.mermaid4j.MermaidDiagram;
import io.github.naofum.mermaid4j.MermaidRenderer;
import io.github.naofum.mermaid4j.RenderWarning;

import java.util.List;

MermaidRenderer renderer = MermaidRenderer.builder()
        .fontFamily("Meiryo, sans-serif")
        .build();

MermaidDiagram diagram = renderer.render("""
        flowchart LR
          A[Markdown] --> B[mermaid4j]
          B --> C[SVG / PNG]
        """);

String svg = diagram.svg();
byte[] pngAt2x = diagram.png(2.0);
int displayWidth = diagram.width();
int displayHeight = diagram.height();
List<RenderWarning> warnings = diagram.warnings();
```

`MermaidRenderer` と `MermaidDiagram` は不変かつスレッドセーフです。`MermaidRenderer.builder().wrappingWidth(px)` でフローチャートとマインドマップのラベル折り返し幅（CSS px）を指定できます（`0` で折り返し無効、既定 `200`、有効範囲は `0` または `40`〜`2000`）。

`theme` を `base` にして Front Matter の `config.themeVariables` または init の `themeVariables` に色トークン（`primaryColor`、`lineColor`、`background` など）を書くとテーマ色を上書きできます（例: `%%{init: {'theme': 'base', 'themeVariables': {'primaryColor': '#eef2ff'}}}%%`）。詳細は [docs/SPEC.md](docs/SPEC.md) §9.1.1 を参照してください。

手書き風に描く場合は Front Matter の `config.look` または init の `look` に `handDrawn` を指定するか、`MermaidRenderer.builder().look(Look.HAND_DRAWN)` を使います（例: `---\nconfig:\n  look: handDrawn\n---\nflowchart LR\n  A --> B`）。対象は `flowchart` / `classDiagram` / `stateDiagram` / `erDiagram` / `sequenceDiagram` で、他の図種では警告して通常の `classic` で描画します。詳細は [docs/SPEC.md](docs/SPEC.md) §9.5 を参照してください。

README や設計書のコードブロック、ターミナル確認用に ASCII テキスト（等幅プレーンテキスト）で描画することもできます（`flowchart` / `graph` と `sequenceDiagram` に対応）。

```java
String source = """
        flowchart LR
          A[開始] --> B{判定}
          B -->|Yes| C[完了]
        """;
AsciiDiagram diagram = renderer.renderAscii(source);
String unicodeText = diagram.text(); // Unicode 罫線
AsciiDiagram asciiDiagram = renderer.renderAscii(source,
        AsciiOptions.builder().charset(AsciiCharset.ASCII).build()); // 罫線・矢印を ASCII に
```

AWT のフォント計測やテーマ色を使わないため、環境に依存しない決定的な出力になります。詳細と制限は [docs/SPEC.md](docs/SPEC.md) §8.3 を参照してください。

Architecture 図でローカルの Iconify JSON アイコンパックを使う場合、JSON ファイルを文字列として読み、`iconPack` に渡します。図では `prefix:name` で参照します。

```java
import java.nio.file.Files;
import java.nio.file.Path;

String awsPack = Files.readString(Path.of("aws.json"));
MermaidRenderer withIcons = MermaidRenderer.builder()
        .iconPack(awsPack)
        .build();
MermaidDiagram d = withIcons.render("""
        architecture-beta
          service lambda(aws:lambda)[Lambda]
          service db(aws:rds)[RDS]
          lambda:R -- L:db
        """);
```

アイコンデータ自体は同梱しません。読み込むパックのライセンス・商標（AWS などのブランドアイコンを含む）は利用者が確認してください。

### CLI で使う

`mermaid4j-cli` は単一の Mermaid ファイルを SVG / PNG / ASCII テキストに変換します。

```powershell
# リポジトリからビルドして実行
.\mvnw.cmd -q -pl mermaid4j-cli -am -DskipTests package
.\mermaid4j.bat diagram.mmd -o diagram.svg
.\mermaid4j.bat diagram.mmd -o diagram.png --scale 2 --theme dark
.\mermaid4j.bat diagram.mmd -o diagram.txt
.\mermaid4j.bat diagram.mmd -o diagram.txt --charset ascii
.\mermaid4j.bat diagram.mmd -o - --charset ascii
```

- `mermaid4j.bat` はリポジトリ直下のランチャーで、`mermaid4j-cli\target` と `mermaid4j-core\target` のビルド済み jar を自動検出して CLI を実行します（先にビルドしてください）。`JAVA_HOME` が設定されていればその `java.exe` を使います。
- Linux / macOS では同じ jar を `java -cp` で実行します（クラスパスの区切りは `:`）。
- 入力は UTF-8、出力形式は出力ファイルの拡張子（`.svg` / `.png` / `.txt`）で決まります。`-o -` は ASCII テキストを標準出力へ出します（対応図種は `flowchart` / `graph` と `sequenceDiagram` のみ）。
- オプション: `--charset`（`unicode` / `ascii`、`.txt` と `-o -` のみ）、`--theme`（default / neutral / forest / dark / redux / redux-dark / base）、`--look`（classic / handDrawn）、`--font-family`、`--font-size`（6〜72）、`--background`（`#rrggbb` / `transparent`）、`--icon-pack`（ローカル Iconify JSON ファイル、複数回指定可）、`--scale`（PNG のみ、0.25〜4.0、既定 `1.0`）、`-h` / `--help`、`--version`。ASCII 出力では描画専用オプション（`--theme` など）を指定すると利用法エラーになります。
- 終了コードは成功 0、描画・I/O 失敗 1、引数誤り 2 です。警告は標準エラー出力へ出ます。詳細は [docs/SPEC.md](docs/SPEC.md) §15 を参照してください。

### md2doc4j で使う

描画エンジンを `mermaid4j` として明示します。

- CLI: `--diagram-renderer mermaid4j`
- Maven プラグイン: `-Dmd2doc4j.diagramRenderer=mermaid4j`（または `<diagramRenderer>mermaid4j</diagramRenderer>`）
- Java API: `Md2Docx.builder().diagramRenderer("mermaid4j").build()`

現在のアダプター優先度は 50（`mmdc` の 10 より高く、`graaljs` の 100 より低い）です。v0.22.0 でも 22 図種に対応しますが、Mermaid の未対応図種が残るため優先度は 50 のままです（[DECISIONS.md](docs/DECISIONS.md) の D-026）。`md2doc4j-mermaid-graaljs` と同居する場合は `graaljs` が自動選択されるため、`graaljs` を外すか明示指定してください。未対応図種への自動フォールバックは行いません。詳細は [docs/SPEC.md](docs/SPEC.md) の「md2doc4j アダプター」を参照してください。

## ビルド

Java 17 以上と Maven Wrapper を使います。

```powershell
# Windows
.\mvnw.cmd verify

# Linux / macOS
./mvnw verify
```

- テストは `-Djava.awt.headless=true` で実行されます。
- ゴールデン SVG / ASCII テキストの更新: `.\mvnw.cmd -pl mermaid4j-core test -Dmermaid4j.snapshot.update=true`（差分を確認してからコミットしてください）
- ライセンスヘッダーの整形: `.\mvnw.cmd license:format`

## 既知の制限（v0.22.0）

- CLI は単一ファイル変換のみです。stdin パイプ、複数ファイルの一括変換、監視モードは未対応です。出力形式は拡張子で決まり、`--scale` は PNG 専用、`--timeout` / `--idPrefix` は提供しません。標準出力は ASCII テキストの `-o -` だけに対応します。
- ASCII テキスト出力（`renderAscii` / `.txt` / `-o -`）は `flowchart` / `graph` と `sequenceDiagram` のみ対応します。他の図種は `UnsupportedDiagramException` になります。形状は矩形（一部は角丸）に簡略化し、サブグラフの `direction` は無視、サブグラフ ID へのエッジは最初の内包ノードへ接続します。水平フローの複数行エッジラベルは空白で連結します。自動折り返しや幅上限はなく、長いラベルは線や枠の外へはみ出したり、横方向フローのサブグラフタイトルが隣接レイヤーと重なったりすることがあります。詳細は [docs/SPEC.md](docs/SPEC.md) §8.3 を参照してください。
- 対応図種は `flowchart` / `graph`、`sequenceDiagram`、`pie`、`classDiagram` / `classDiagram-v2`、`stateDiagram-v2` / `stateDiagram`、`erDiagram`、`gantt`、`mindmap`、`journey`、`gitGraph`、`timeline`、`quadrantChart`、`requirementDiagram`、C4 図（`C4Context` / `C4Container` / `C4Component` / `C4Dynamic` / `C4Deployment`）、Sankey 図（`sankey-beta` / `sankey`）、XY Chart（`xychart` / `xychart-beta`）、Radar 図（`radar` / `radar-beta`）、Treemap 図（`treemap` / `treemap-beta`）、Block 図（`block` / `block-beta`）、Architecture 図（`architecture` / `architecture-beta`）、Packet 図（`packet` / `packet-beta`）、Kanban 図（`kanban` / `kanban-beta`）です。`flowchart-elk` などは `UnsupportedDiagramException` になります。
- フローチャートの生 HTML ラベル、`<b>` などのインライン書式タグ、アイコン、`@{ shape: ... }` の新図形構文、collapsible subgraph は未対応です（`click` ライブラリ指定は警告して無視）。Markdown 文字列は太字・斜体・改行・折り返しの範囲に対応し、表やリンクなどは対象外です。
- シーケンス図のセミコロンで区切った複数文、半矢印・中央接続などの新しい矢印は未対応です（明示的な構文エラーになります）。`link` / `links` は警告して無視します。
- Mindmap の Markdown 文字列、`::icon(...)`、`:::` クラスは未対応です（明示的な構文エラーになります）。`mindmap.colorBy` や追加レイアウト設定は未知設定として警告して無視します。
- Journey は顔アイコン（絵文字）やアクターアイコンの代わりに 5 点のスコア表示を使います。スコアは 1〜5 の整数のみで、`click` / リンクは対象外です。
- GitGraph の `branch order:` は明示的な構文エラー、`config.gitGraph`（`showBranches` / `showCommitLabel` / `mainBranchName` / `mainBranchOrder` / `parallelCommits` / `rotateCommitLabel`）は未知設定、`themeVariables` の `git*` 上書きは許可リスト外として警告して無視します。`click` / リンクは対象外です。コミット ID は省略時に作成順の `C0`, `C1`, … と決定的に発番します。
- Timeline は期間・イベント・セクションと `<br>` による改行・折り返しに対応します。向きは `LR`（既定）と `TD` で、未知の向きはエラーです。`:` は常に区切りとして扱います。`config.timeline.disableMulticolor` と `themeVariables` の `cScale*` 上書きは許可リスト外として警告して無視し、`click` / リンクは対象外です。
- QuadrantChart は `config.quadrantChart` の全設定と `themeVariables` の `quadrant*` 上書き（`CONFIG_UNKNOWN_KEY`）、複数クラス指定、`click` / リンクは対象外です。未知のスタイルキー・不正値は `STYLE_UNSUPPORTED`、未定義クラスは `REFERENCE_UNKNOWN` を警告して無視します。
- RequirementDiagram はスタイル指定（`style` / `classDef` / `class` / `:::`）、Markdown リッチテキスト（`*` やバッククォート）、自己関係は未対応です（明示的な構文エラーになります）。`click` / リンクとテーマ変数の詳細指定は対象外です。
- C4 図は `UpdateElementStyle` / `UpdateRelStyle` / `UpdateLayoutConfig` / `AddElementTag` / `AddRelTag` / `Lay_*` などのマクロと `$tags` / `$link` / `$sprite` などの名前付き引数、自己関係が未対応です（明示的な構文エラーになります）。`config.c4` と許可リスト（[docs/SPEC.md](docs/SPEC.md) §9.1.1）外の `themeVariables` 変数は `CONFIG_UNKNOWN_KEY` 警告で無視し、`click` / リンクは対象外です。
- Sankey 図は `config.sankey`（`showValues` / `width` / `height` / `linkColor` / `nodeAlignment` / `labelStyle` / `nodeWidth` / `nodePadding` / `nodeColors` など）と `themeVariables` の許可リスト外変数を `CONFIG_UNKNOWN_KEY` 警告で無視します。`accTitle` / `accDescr`、`click` / リンク、スタイル指定は対象外です。value は正の有限数のみ受理し、0 以下・非数・自己リンク・閉路は明示的な構文エラーになります。
- XY Chart は各点のテキストラベル（`540 "PaLM"` など）と `bar` の点ラベルが未対応です（明示的な構文エラーになります）。`config.xyChart`（`width` / `height` / `showDataLabel` など）と `themeVariables` の許可リスト外変数は `CONFIG_UNKNOWN_KEY` 警告で無視し、`accTitle` / `accDescr`、`click` / リンク、スタイル指定は対象外です。
- Radar 図は曲線の滑らかな補間（`curveTension`）と `config.radar` / 許可リスト外の `themeVariables` 変数を `CONFIG_UNKNOWN_KEY` 警告で無視します。`accTitle` / `accDescr`、`click` / リンク、スタイル指定は対象外です。軸は 3 個以上、値は key-value の場合は全軸を明示する必要があります。
- Treemap 図は `:::` / `classDef` / `style` によるスタイル指定が未対応です（明示的な構文エラーになります）。`config.treemap`（`showValues` / `padding` / `diagramPadding` / `valueFormat` など）と `themeVariables` の許可リスト外変数は `CONFIG_UNKNOWN_KEY` 警告で無視し、`accTitle` / `accDescr`、`click` / リンクは対象外です。空のセクション・子を持つ葉・正の有限数以外の値はエラーになります。
- Block 図は `style` / `classDef` / `class`、ブロック矢印 `<[...]>(dir)`、台形などの未対応形状が P1 の明示エラーです。`config.block` と許可リスト外の `themeVariables` 変数は `CONFIG_UNKNOWN_KEY` 警告で無視し、`accTitle` / `accDescr`、`click` / リンクは対象外です。未定義 ID・自己関係・`space` 参照・列数を超える幅はエラーになります。
- Architecture 図は `align row|column`、`style` / `classDef` / `class` が P1 の明示エラーです。組み込みアイコンは `cloud` / `database` / `disk` / `internet` / `server` の 5 種です。ローカルの Iconify JSON アイコンパックを `Builder.iconPack(String)` または CLI `--icon-pack <file>` で読み込み、`prefix:name` で参照できます。外部アイコンを使うサービスは枠矩形を消し、アイコンを `64×64 px` のサービス領域いっぱいに拡大して表示します。未登録のパックや存在しないアイコン名は `ICON_FALLBACK` 警告を出し、グループは `cloud`、サービスは枠付きの `server` 既定アイコンへフォールバックします。アイコンパックはローカルファイルの範囲だけで、CDN 取得や `plugin-icons` の JavaScript 連携、アイコン・エイリアスの回転・反転は対象外です。SVG ボディの未対応要素・属性・色は `ICON_UNSUPPORTED` 警告を出して無視し、グラデーションは最初の色で近似します。アイコンデータは同梱せず、ライセンス・商標の確認は利用者の責任です。形式不正なアイコン参照、`accTitle` / `accDescr` / `click` / リンクは対象外です。`config.architecture` と許可リスト外の `themeVariables` 変数は `CONFIG_UNKNOWN_KEY` 警告で無視します。未定義の親・重複 ID・自己辺・グループ ID への辺・`{group}` の不正使用・欠落した辺の向きはエラーになります。
- Packet 図は `style` / `classDef` / `class` / `click` / `accTitle` / `accDescr` が P1 の明示エラーです。`config.packet`（`rowHeight` / `bitWidth` / `bitsPerRow` / `showBits` / `bitOrder` / `paddingX` / `paddingY`）と `themeVariables` の許可リスト外変数は `CONFIG_UNKNOWN_KEY` 警告で無視します。固定 32 ビット行グリッドのため、逆順ビット表示・ビット番号非表示・カスタム寸法は対象外です。重なり・逆順のビット範囲と収まらないラベルは描画規則に従います。
- Kanban 図は `style` / `classDef` / `class` / `click` / `accTitle` / `accDescr` が P1 の明示エラーです。`config.kanban`（`ticketBaseUrl`）と `themeVariables` の許可リスト外変数は `CONFIG_UNKNOWN_KEY` 警告で無視し、チケットの外部リンクは対象外です。未知のメタデータキー・不正な priority・列やタスクのインデックス違反はエラーになります。
- クラス図の `namespace`・クラスエイリアス・`note`・ロリポップ関係・`cssClass` / `style` / `classDef`・自己関係、状態図の別スコープ間の遷移・`<<choice>>` / `<<fork>>` / `<<join>>`・並行状態・`note over`・状態スタイル・行末コメント、ER 図のエンティティエイリアス・基数の単語別名・`to` / `optionally to`・Markdown 書式・`:::class`・自己関係は未対応です（明示的な構文エラーになります）。
- Gantt の `until`、期間単位 `M` / `y`、前方参照、`tickInterval`、`weekend` 設定、`todayMarker`、`inclusiveEndDates`、`topAxis`、`displayMode`、スタイルクラス・リンクは未対応です（明示的な構文エラーになります）。
- フォントは同梱しません。SVG の見た目は閲覧環境のフォントに依存し、レイアウトの座標は Java2D が利用できるフォントに依存します。
- 手書き風ルック `handDrawn` は `flowchart` / `classDiagram` / `stateDiagram` / `erDiagram` / `sequenceDiagram` の輪郭スケッチだけに対応します（塗りは通常の単色、対象外の図種は警告して `classic` 描画）。ハッチング塗りやラフな文字・矢印先端・アイコンのスケッチは行いません。SVG サイズは `classic` の約 2.2〜3.3 倍になります。
- 資源上限（入力 1,048,576 文字、ノード 2,000、クラス 1,000・関係 5,000、状態 1,000・遷移 5,000、エンティティ 1,000・関係 5,000、Gantt タスク 1,000・稼働日数換算 36,500 日、Journey タスク 500・セクション 100、GitGraph コミット 1,000・ブランチ 100、Timeline 期間 500・イベント 1,000・セクション 100、QuadrantChart データ点 1,000・クラス定義 200、RequirementDiagram ノード 1,000・関係 2,000、C4 要素 500・境界 100・関係 1,000・入れ子深さ 20、Sankey ノード 1,000・リンク 5,000、XY Chart カテゴリ 1,000・系列 100・データ点数合計 10,000、Radar 軸 100・曲線 100・目盛り 50、Treemap ノード 1,000・深さ 20、Block ブロック 1,000・リンク 2,000・入れ子深さ 20・列数 100、Architecture グループ 200・ノード 1,000・辺 2,000・入れ子深さ 20、アイコンパック JSON 33,554,432 文字・ボディ 65,536 文字・要素 4,096・パスセグメント 16,384、Packet フィールド 1,000・ビット数 4,096、Kanban 列 100・タスク 1,000 など）とタイムアウト（既定 30 秒）があります。詳細は [docs/SPEC.md](docs/SPEC.md) §11 を参照してください。

## ドキュメント

| 文書 | 内容 |
|---|---|
| [docs/PLAN.md](docs/PLAN.md) | 目的、スコープ、リリース計画、リスク |
| [docs/SPEC.md](docs/SPEC.md) | 機能・非機能仕様、公開 API、SVG/PNG、CLI、アダプター仕様、受入基準 |
| [docs/SYNTAX.md](docs/SYNTAX.md) | 対応する Mermaid 構文の範囲（P0/P1/P2） |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | モジュール、パッケージ、パイプライン、レイアウト、テスト設計 |
| [docs/DECISIONS.md](docs/DECISIONS.md) | 設計判断の記録 |
| [docs/PERFORMANCE.md](docs/PERFORMANCE.md) | 計測した描画性能と jar サイズ |
| [docs/RELEASE.md](docs/RELEASE.md) | Maven Central へのリリース手順 |
| [CHANGELOG.md](CHANGELOG.md) | 変更履歴 |
| [docs/TODO.md](docs/TODO.md) | マイルストーン別タスク一覧と完了条件 |

## ライセンス

[Apache License 2.0](LICENSE)。Mermaid のコードや JavaScript バンドルは同梱しません。
