# 変更履歴

## 0.22.0（2026-12-19）

`flowchart` / `graph` と `sequenceDiagram` の ASCII テキスト出力を追加し、依存関係の脆弱性を修正しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: Maven Central / GitHub Release / タグ `0.22.0`（`mermaid4j-parent`、`mermaid4j-core`、`mermaid4j-md2doc4j`、`mermaid4j-cli` を公開）
- Maven Central: `io.github.naofum.mermaid4j:mermaid4j-core:0.22.0` / `io.github.naofum.mermaid4j:mermaid4j-md2doc4j:0.22.0` / `io.github.naofum.mermaid4j:mermaid4j-cli:0.22.0`
- 依存: `md2doc4j-core 0.3.2` は `commons-codec 1.23.0` を直接依存に持ち、`mermaid4j` の CVE-2026-119078 を解消します

### 追加

- `mermaid4j-core`
  - `MermaidRenderer.renderAscii(String)` / `renderAscii(String, AsciiOptions)`、`AsciiDiagram`（`text()` / `type()` / `warnings()`）、`AsciiOptions`（`Builder.charset`）、`AsciiCharset`（`UNICODE` / `ASCII`、既定 `UNICODE`）を追加
  - AWT フォント計測を使わない文字セル専用レイアウト（`DisplayWidth`・`TextCanvas`・`SequenceAsciiLayout`・`FlowchartAsciiLayout`）を追加。CJK は 2 セル、結合文字・書式文字は 0 セルとして罫線と色・テーマ・手書きルックなしで決定的に描画
  - `flowchart` は 4 方向（`TD` は `TB` の別名）、ノード・形状の矩形簡略化、分岐・合流・ラベル・複数行・Markdown 装飾除去・HTML 警告・点線/太線・端点記号・自己ループ・循環・最小長・サブグラフ（入れ子・横方向）・不可視エッジに対応
  - `sequenceDiagram` は参加者・アクター、矢印 10 種、自己メッセージ、アクティベーション、ノート、`loop` / `alt` / `opt` / `par` / `critical` / `break` ブロックと区切り、`box`、`rect` 無視、`create` / `destroy`、`autonumber`、タイトル、CJK 幅に対応
  - 未対応図種は ASCII 用メッセージの `UnsupportedDiagramException`。描画専用オプションは無視し、`FONT_FALLBACK` 警告を出さない
- `mermaid4j-cli`
  - 出力ファイル `.txt` で ASCII テキスト、`-o -` で ASCII テキストを標準出力（UTF-8）へ出力
  - `--charset unicode|ascii` を追加。ASCII 出力で `--theme` / `--look` / `--font-family` / `--font-size` / `--background` / `--icon-pack` / `--scale` を指定すると利用法エラー（終了コード 2）
- テスト・ドキュメント
  - `DisplayWidthTest`（3 件）、`TextCanvasTest`（8 件）、`AsciiRenderingTest`（11 件）、`AsciiSnapshotTest`（ゴールデン 6 件）、`CliTest`（4 件追加）を追加（core 415 テスト、アダプター 6 テスト、CLI 19 テスト）
  - `docs/SPEC.md` §3・§8.3・§11〜§15、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`（D-074）、`docs/TODO.md`、`README.md` を更新

### セキュリティ

- `mermaid4j-md2doc4j` が依存する `md2doc4j-core` を `0.3.2` に更新。`poi-ooxml` 経由で `commons-codec` 1.19.0 が解決されていた問題を解消するため、`0.3.2` が直接依存する `commons-codec` 1.23.0 を解決する（CVE-2026-119078、CVSS 9.1）
- テスト依存の AssertJ を `3.27.7` に更新（CVE-2026-24400、`isXmlEqualTo` の XXE、CVSS 8.2）。配布物には含まれない

### 既知の制限

- ASCII は `flowchart` / `graph` と `sequenceDiagram` のみ。ノード形状は矩形（一部角丸）、サブグラフの `direction` は無視、サブグラフ ID へのエッジは最初の内包ノードへ接続
- 自動折り返し・幅上限・色・手書き風ルックは非対応。水平フローの複数行エッジラベルは空白で連結する

## 0.21.0（2026-12-18）

モノクロテーマ `redux` / `redux-dark`、`base` テーマと `themeVariables` の安全な色サブセット、`wrappingWidth` API オプション、手書き風ルック `handDrawn` を追加しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: Maven Central / GitHub Release / タグ `0.21.0`（`mermaid4j-parent`、`mermaid4j-core`、`mermaid4j-md2doc4j`、`mermaid4j-cli` を公開）
- Maven Central: `io.github.naofum.mermaid4j:mermaid4j-core:0.21.0` / `io.github.naofum.mermaid4j:mermaid4j-md2doc4j:0.21.0` / `io.github.naofum.mermaid4j:mermaid4j-cli:0.21.0`
- 補足: `0.3.0`〜`0.20.0` は Maven Central 公開をスキップし GitHub Release / タグで配布しています

### 追加

- `mermaid4j-core`
  - 組み込みテーマに `redux`（ライト）と `redux-dark`（ダーク）を追加。背景・文字・ノード・線・円グラフ・Gantt・Journey のスコア点を含む全テーマ色をグレースケール（`R=G=B`）にし、明示スタイルの色は保持
  - `ThemePalette` に Journey のスコア色トークン `journeyScoreColors` を追加し、`JourneyLayout` のハードコード色をテーマ由来に変更（既存 4 テーマの既定色は維持）
  - `MermaidRenderer.Builder.wrappingWidth(double)` を追加。`0`（無効）または `40`〜`2000` px を受理し、API 明示値 > ソース内設定 `flowchart.wrappingWidth` > 既定値 200 の順でフローチャート・マインドマップの折り返しへ適用
  - 組み込みテーマに `base`（`Theme.BASE`）を追加。`themeVariables` によるカスタマイズの出発点になるライトテーマ（背景 `#f4f4f4`、ノード塗り `#fff4dd`、ノード枠 `#d4a017`）
  - `themeVariables` の安全な色サブセットを追加。Front Matter の `config.themeVariables` と init ディレクティブの `themeVariables` から、許可リストの色トークン（`background`、`primaryColor` / `mainBkg`、`primaryBorderColor` / `nodeBorder`、`primaryTextColor` / `nodeTextColor`、`secondaryColor` / `clusterBkg`、`lineColor`、`textColor`、`titleColor`、`actorBkg` / `actorBorder`、`noteBkgColor` / `noteBorderColor`、`labelBoxBkgColor` / `labelBoxBorderColor`、Gantt の `done*` / `active*` / `crit*`、`pie1`〜`pie12` など）を不透明色に限って適用。許可外の変数名は `CONFIG_UNKNOWN_KEY`、不正値・アルファ付き・`transparent`・マップ以外は `CONFIG_VALUE_IGNORED` 警告で無視。テーマ既定 → `themeVariables` → `classDef` / `style` / `linkStyle` の順で上書きし、API の `backgroundColor` は `themeVariables.background` より優先
  - 描画ルック `Look`（`CLASSIC` / `HAND_DRAWN`）と `MermaidRenderer.Builder.look(Look)` を追加。Front Matter / init の `look` と API で指定でき、対象は `flowchart` / `classDiagram` / `stateDiagram` / `erDiagram` / `sequenceDiagram`。`HandDrawnScene` が共有シーンの輪郭だけを固定シードの決定的なスケッチ線（閉図形は主線＋薄い副線、開いた線は 1 本）に変換し、塗り・テキスト・矢印先端・小アイコンは保持。SVG/PNG 共通、論理寸法不変。未対応値・対象外図種は `CONFIG_VALUE_IGNORED` 警告で `classic`
- `mermaid4j-cli`
  - `--theme` に `redux` / `redux-dark` と `base` を追加
  - `--look`（`classic` / `handDrawn`）を追加
- テスト・ドキュメント
  - `ReduxThemeTest`（3 件）を追加し、`RenderingRobustnessTest` の全テーマ検証を 7 テーマ・22 図種へ拡張（redux テーマはグレースケール検証）、`CliTest` とアダプターテストに redux テーマの検証を追加
  - `PreprocessAndConfigTest` に `wrappingWidth` API の折り返し反映・ソース内設定上書き・マインドマップ適用のテストを追加し、`PublicApiTest` に範囲検証を追加
  - `BaseThemeTest`（6 件）を追加し、`base` テーマの解決、`themeVariables` の全許可トークン対応・エイリアス・複数図種への適用・優先順位・警告、Front Matter と init のマージを検証。`CliTest` に `base` テーマ検証、アダプターテストに `base` 検証を追加
  - `HandDrawnRenderingTest`（5 件）を追加し、5 図種へのスケッチ適用、塗り・テキスト・矢印先端・端点マーカー・シーケンスのアクター像の保持、`look` の設定・API 優先順位と警告、未対応図種のフォールバック、テーマ色・PNG、決定性を検証。`CliTest` に `--look` 検証、アダプターテストに `look` 検証、ゴールデン SVG に `flowchart-handdrawn` / `sequence-handdrawn` を追加（core 392 テスト、アダプター 6 テスト、CLI 15 テスト）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`（D-069〜D-072）、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- `handDrawn` は対象 5 図種の輪郭スケッチのみで、ハッチング塗りや文字・矢印先端・アイコンのスケッチは行わない

## 0.20.0（2026-12-18）

CLI モジュール `mermaid4j-cli` と Architecture 図のローカル Iconify JSON アイコンパック対応を追加し、Architecture 図の見た目を改善しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.20.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - Architecture 図の外部アイコンとして、ローカルの Iconify JSON アイコンパックを `prefix:name` 形式で参照できるようにした。`MermaidRenderer.Builder.iconPack(String)` にパックの JSON 文字列を渡し、複数の `prefix` を登録できる（同じ `prefix` の重複・不正な JSON・未対応の回転 / 反転は `IllegalArgumentException`）
  - `IconifyJsonParser`・`IconPack`・`IconDefinition` で `prefix` / `icons` / `aliases`（連鎖解決）/ `width` / `height` / `left` / `top` / `viewBox` を解析し、`IconDefinition` の解析結果をレンダラー内でスレッドセーフにキャッシュする
  - `IconSvgParser`・`IconPathData`・`IconGraphic` でアイコンの SVG ボディを安全なサブセット（`g` / `svg` / `path` / `rect` / `circle` / `ellipse` / `line` / `polyline` / `polygon`、変換、色・不透明度・線スタイル、パスコマンドと円弧の 3 次ベジェ変換）に限定してシーンの `PathNode` へ変換する。生の SVG 断片や `<defs>`・`<style>`・`style` 属性・外部参照は出力しない
  - アイコンの `currentColor` はサービスのアイコンでは `nodeStroke`、グループヘッダーでは `clusterStroke` に解決し、明示色とアルファを保持する。外部アイコンを使うサービスは枠矩形を消し、アイコンを `64×64 px` のサービス領域いっぱいにアスペクト比を保って中央揃えで描画する（グループヘッダーは `18×18 px`）
  - 未登録のパックや存在しないアイコン名は `ICON_FALLBACK` 警告（宣言の行・列付き）を出し、グループは組み込み `cloud`、サービスは枠付きの組み込み `server`（`64×64 px` 枠・中央 `32×32 px` アイコン）へフォールバックする（DECISIONS D-067）
  - 未対応の SVG 要素・属性・色・変換とグラデーション近似は `ICON_UNSUPPORTED` 警告（宣言の行・列付き）を出して無視・近似し、不正な SVG ボディは宣言の行・列付きの `MermaidParseException` にする
  - サードパーティのアイコンデータは同梱しない。AWS などのアイコン素材のライセンス・商標確認は利用者の責任とする
- `mermaid4j-cli`
  - `mermaid4j <input.mmd> -o <output.svg|output.png>` の単一ファイル変換コマンド
  - 入力は UTF-8 の Mermaid ファイル、出力形式は拡張子（`.svg` / `.png`、大文字小文字を区別しない）で選択
  - オプション: `--theme`（default / neutral / forest / dark）、`--font-family`、`--font-size`（6〜72）、`--background`（`#rrggbb` / `transparent`）、`--icon-pack <file>`（UTF-8 の Iconify JSON、複数回指定可）、`--scale`（PNG のみ、0.25〜4.0、既定 1.0）、`-h` / `--help`、`--version`
  - 未指定の項目はソース内設定に従う。警告は標準エラー出力へ出し、終了コードは成功 0・描画 / I/O 失敗 1・利用法エラー 2（アイコンパックファイルの読み込み・解釈失敗と `prefix` 重複は 1、空の値や値欠落は 2）
  - 依存は `mermaid4j-core` のみで、picocli などのサードパーティ依存は使わない。jar の `Main-Class` に `io.github.naofum.mermaid4j.cli.Main` を設定
  - リポジトリ直下の Windows 用ランチャー `mermaid4j.bat`（ビルド済みの `mermaid4j-cli` / `mermaid4j-core` jar を自動検出して実行）
- テスト・ドキュメント
  - アイコンパックのテスト 21 件（`IconifyJsonParserTest` 5 件、`IconSvgParserTest` 7 件、`ArchitectureIconPackTest` 5 件、`ArchitectureIconPackRenderingTest` 4 件）
  - CLI 12 テスト（`CliTest`）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`docs/PLAN.md`、`docs/RELEASE.md`、`README.md` を更新

### 変更

- `mermaid4j-core`
  - Architecture 図のサービスを `64×64 px` の正方形の枠・中央 `32×32 px` アイコン・枠外下の名称（幅 140 px 折り返し）に変更
  - Architecture 図の辺を 3 次ベジェから指定辺のポートを使った直線・直角折れ線（`M` / `L` のみ、外向き 24 px スタブ）に変更
  - Architecture 図の配置を辺の `T/B/L/R` 指定から求めた水平・垂直ヒントによる格子配置に変更（同じ列・行の整列、決定的な循環解消と最長経路、項目間 36 px・列間 80 px）
  - Architecture 図のグループヘッダーと内容の間隔を 16 px に広げ、全サービスの枠・ジャンクション・グループヘッダー・端点を含まないグループ境界を 4 px クリアランスで避ける再帰的な直角ルーティング（深さ 6・結果 64 件・探索 512 回上限、候補なし時は L 字フォールバック）を実装（DECISIONS D-064）
  - Architecture 図のサービス名称を枠の下 4 px に近づけ、ルーティングの障害物から外して辺より後に描画し線の上に重ねる（DECISIONS D-065）
- テスト・ドキュメント
  - Architecture のテストを更新し、`ArchitectureLayoutTest` に正方形枠・枠外下ラベル、全 16 辺の組み合わせの直交ルーティング、辺の向きに応じた格子配置、障害物回避、名称が障害物でなく辺の上に描画されることの検証を追加（core 377 テスト、アダプター 6 テスト、CLI 12 テスト）
  - Architecture のテスト・ゴールデン `architecture-basic.svg` と `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- CLI は単一ファイル変換のみです。複数ファイルの一括変換、stdin / stdout パイプ、監視モード、`timeout` / `idPrefix` オプションは対象外です。
- 出力形式は拡張子で決まり、`--format` はありません。`--scale` は PNG 専用で、SVG に指定すると利用法エラーになります。
- CLI の jar は `mermaid4j-core` をクラスパスに含めて実行します（core を同梱した単一実行可能 jar は作りません）。
- Architecture 図は候補ベースの決定的な障害物回避を行うため、大域的な最短経路や直角コーナーの丸めは保証しません。候補探索の上限に達した場合は単純な L 字へフォールバックし、障害物を横切ることがあります。サービスの名称は障害物扱いしないため、B 辺の辺や矢印が名称の下を通る場合があります。
- Architecture のアイコンパックはローカルの Iconify JSON のサブセットだけに対応します。CDN やネットワーク取得、`plugin-icons` の JavaScript 連携、アイコン・エイリアスの回転 / 反転（`rotate` / `hFlip` / `vFlip`）は対象外です。SVG ボディの未対応要素・属性・色は警告して無視し、グラデーションは最初のストップ色で近似するため、元の SVG と見た目が一致しない場合があります。サードパーティのアイコンデータは同梱しないため、利用するパックのライセンス・商標確認は利用者が行ってください。外部アイコンのサービス表示は枠なし・64 px になり、未登録パック・不在アイコンは警告付きで枠付き既定アイコンへフォールバックします。

## 0.19.0（2026-12-18）

Kanban 図を追加し、主要 22 図種に対応しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.19.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `DiagramType` に `KANBAN` を追加し、`kanban` / `kanban-beta` を検出・描画
  - Kanban 図: 2 階層インデントの列・タスク、列 3 形式（`ID[タイトル]` / `[タイトル]` / 裸タイトル）、タスク 2 形式（`[説明]` / `ID[説明]`）、任意 ID
  - タスクメタデータ `@{ key: value, ... }`（`assigned` / `ticket` / `priority`、priority の 4 値正規化、引用符・エスケープ）
  - 固定列幅 280 px・列間 24 px・最大列高揃えのボード、列コンテナ・太字タイトル・区切り線、角丸タスクカード、説明・メタデータの折り返し
  - 行中 `%%` コメント、P1 の `style` / `classDef` / `class` / `click` / `accTitle` / `accDescr` エラー、`config.kanban` と `themeVariables` は未知設定として警告して無視
  - 資源上限: Kanban 列 100・タスク 1,000
- テスト・ドキュメント
  - core 353 テスト、アダプター 6 テスト。`KanbanRenderingTest`、`KanbanParserTest`、`KanbanLayoutTest` と 22 図種の並列描画・docx 統合テストを追加
  - 固定メトリクスの SVG スナップショットに `kanban-basic` を追加（計 25 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`docs/PLAN.md`、`README.md` を更新

### 既知の制限

- Kanban 図は `style` / `classDef` / `class` / `click` / `accTitle` / `accDescr` が P1 の明示エラーです。`config.kanban`（`ticketBaseUrl`）と `themeVariables` の上書きは未知設定として警告して無視し、チケットの外部リンクは対象外です。未知のメタデータキー・不正な priority・インデント違反はエラーになります。
- 未対応図種（`flowchart-elk` など）は引き続き `UnsupportedDiagramException` になります。

## 0.18.0（2026-12-18）

Packet 図を追加し、主要 21 図種に対応しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.18.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `DiagramType` に `PACKET` を追加し、`packet` / `packet-beta` を検出・描画
  - Packet 図: `title`（本文・引用符付き・裸テキスト・最終優先）、ビット範囲 `START-END`、単一ビット `START`、ビット数 `+COUNT`、必須引用符付きラベル、行中 `%%` コメント
  - 固定 32 ビット行グリッド（1 ビット 32 px、行幅 1,024 px、行間隔 48 px、ブロック高 27 px）と 32 列のビット番号
  - 行境界でのセグメント分割、`pieColors` 循環（塗り不透明度 0.25・枠線 1.2 px）、フィールドごとの 1 回正規化と収容時のみ描くラベル
  - `style` / `classDef` / `class` / `click` / `accTitle` / `accDescr` は P1 の明示エラー、`config.packet` と `themeVariables` の上書きは未知設定として警告して無視
  - 資源上限: Packet フィールド 1,000・ビット数 4,096
- テスト・ドキュメント
  - core 342 テスト、アダプター 6 テスト。`PacketRenderingTest`、`PacketParserTest`、`PacketLayoutTest` と 21 図種の並列描画・docx 統合テストを追加
  - 固定メトリクスの SVG スナップショットに `packet-basic` を追加（計 24 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`docs/PLAN.md`、`README.md` を更新

### 既知の制限

- Packet 図は固定 32 ビット行グリッドのみで、`config.packet`（`bitsPerRow` / `bitWidth` / `rowHeight` / `showBits` / `bitOrder` / `paddingX` / `paddingY`）と `themeVariables` の上書きは未知設定として警告して無視します。`style` / `classDef` / `class` / `click` / `accTitle` / `accDescr` は P1 の明示エラーです。
- 未対応図種（`kanban` など）は引き続き `UnsupportedDiagramException` になります。

## 0.17.0（2026-12-18）

Architecture 図を追加し、主要 20 図種に対応しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.17.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `DiagramType` に `ARCHITECTURE` を追加し、`architecture` / `architecture-beta` を検出・描画
  - Architecture 図: `group` / `service` / `junction`、`in` による入れ子グループ、任意の組み込みアイコン 5 種（`cloud` / `database` / `disk` / `internet` / `server`）とタイトル
  - `T` / `B` / `L` / `R` の辺指定、`--` / `<--` / `-->` / `<-->` の 4 形式、`{group}` による親グループ境界の端点
  - 階層スコープの BFS 層配置・棚詰め、5 種のベクターアイコン、辺の等分ポート・ジャンクション固定ポート・3 次ベジェ・両端矢印
  - `align` / `style` / `classDef` / `class` は P1 の明示エラー、`config.architecture` と `themeVariables` の上書きは未知設定として警告して無視
  - 資源上限: Architecture グループ 200・ノード 1,000・辺 2,000・入れ子深さ 20
- テスト・ドキュメント
  - core 331 テスト、アダプター 6 テスト。`ArchitectureRenderingTest`、`ArchitectureParserTest`、`ArchitectureLayoutTest` と 20 図種の並列描画・docx 統合テストを追加
  - 固定メトリクスの SVG スナップショットに `architecture-basic` を追加（計 23 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`docs/PLAN.md`、`README.md` を更新

### 既知の制限

- Architecture 図は `align row|column`、`style` / `classDef` / `class` が P1 の明示エラーです。組み込み外のアイコン名・カスタムアイコンパックはエラー、`config.architecture` と `themeVariables` の上書きは未知設定として警告して無視します。`accTitle` / `accDescr`、`click` / リンクは対象外です。
- 未対応図種（`packet-beta` など）は引き続き `UnsupportedDiagramException` になります。

## 0.16.0（2026-12-18）

Block 図を追加し、主要 19 図種に対応しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.16.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `DiagramType` に `BLOCK` を追加し、`block` / `block-beta` を検出・描画
  - Block 図: `columns`、葉ブロック 12 形状・幅指定、`space`、複合ブロックの入れ子（`block[:ID][:幅] ... end`）、矢印 `-->`・線 `---`・ラベル付き矢印 `-- "ラベル" -->`
  - スコープごとの列グリッド計測・行折り返し、複合ブロックの再帰配置と太字ヘッダー、12 形状、テーマ色
  - 辺選択・同一辺の等分ポート、外向き 24 px スタブの 3 次ベジェ、塗りつぶし三角形矢印、ブロック・既存ラベルを避けるリンクラベル
  - `style` / `classDef` / `class`、ブロック矢印、台形は P1 の明示エラー、`config.block` と `themeVariables` の上書きは未知設定として警告して無視
  - 資源上限: Block ブロック 1,000・リンク 2,000・入れ子深さ 20・列数 100
- テスト・ドキュメント
  - core 320 テスト、アダプター 6 テスト。`BlockRenderingTest`、`BlockParserTest`、`BlockLayoutTest` と 19 図種の並列描画・docx 統合テストを追加
  - 固定メトリクスの SVG スナップショットに `block-basic` を追加（計 22 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- Block 図は `style` / `classDef` / `class`、ブロック矢印 `<[...]>(dir)`、台形などの未対応形状が P1 の明示エラーです。`config.block` と `themeVariables` の上書きは未知設定として警告して無視します。`accTitle` / `accDescr`、`click` / リンクは対象外です。
- 未対応図種（`architecture-beta` など）は引き続き `UnsupportedDiagramException` になります。

## 0.15.0（2026-12-18）

Radar 図と Treemap 図を追加し、主要 18 図種に対応しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.15.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `DiagramType` に `RADAR` を追加し、`radar` / `radar-beta` を検出・描画
  - Radar 図: `title`、複数行 `axis`（ID・任意ラベル）、複数行 `curve`（ID・任意ラベル、位置指定または `軸ID: 値` の完全一致マップ）
  - `showLegend` / `min` / `max` / `graticule circle|polygon` / `ticks` オプション
  - 半径 150 px の円形プロット、同心円／正多角形グリッド、軸線、クランプした値に比例する閉じた折れ線、`pieColors` 循環の塗り 0.18・枠線 2 px、軸ラベル、420 px 折り返しの凡例
  - `DiagramType` に `TREEMAP` を追加し、`treemap` / `treemap-beta` を検出・描画
  - Treemap 図: 二重引用符付きラベルのインデント階層、セクションと葉の正の有限数値、`:::` / `classDef` / `style` の P1 エラー
  - 640×420 px のスクワリファイド配置、値比例の面積、セクションのヘッダーと再帰タイリング、`pieColors` の基準色と深さ別の葉の混色、収まるラベル・値だけの描画
  - `config.radar` / `config.treemap` と `themeVariables` の上書きは未知設定として警告して無視
  - 資源上限: Radar 軸 100・曲線 100・目盛り 50、Treemap ノード 1,000・深さ 20
- テスト・ドキュメント
  - core 309 テスト、アダプター 6 テスト。`RadarRenderingTest`、`RadarParserTest`、`RadarLayoutTest`、`TreemapRenderingTest`、`TreemapParserTest`、`TreemapLayoutTest` と 18 図種の並列描画・docx 統合テストを追加
  - 固定メトリクスの SVG スナップショットに `radar-basic`、`treemap-basic` を追加（計 21 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- Radar 図は曲線の滑らかな補間と `config.radar` / `themeVariables` の上書きを未知設定として警告して無視します。`accTitle` / `accDescr`、`click` / リンク、スタイル指定は対象外です。軸は 3 個以上、key-value の値は全軸を明示する必要があります。
- Treemap 図は `:::` / `classDef` / `style` が未対応です（明示的な構文エラー）。`config.treemap` と `themeVariables` の上書きは未知設定として警告して無視します。`accTitle` / `accDescr`、`click` / リンクは対象外です。空のセクション・子を持つ葉・正の有限数以外の値はエラーになります。
- 未対応図種（`block-beta` など）は引き続き `UnsupportedDiagramException` になります。

## 0.14.0（2026-12-18）

XY Chart を追加し、主要 16 図種に対応しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.14.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `DiagramType` に `XYCHART` を追加し、`xychart` / `xychart-beta` を検出・描画
  - XY Chart: `vertical` / `horizontal`、`title`、カテゴリ・数値 x 軸（省略時は `1`〜`N` を自動生成）、y 軸のタイトル・範囲・自動範囲、`bar` / `line` と系列名、引用符付きテキスト
  - 560×320 px のプロット領域、5 等分の値目盛りとグリッド、軸線、数値／カテゴリの写像、棒のグループ化、折れ線、カテゴリラベルの間引き・折り返し、`pieColors` によるプロット色、系列名のあるプロットの凡例
  - 各点のテキストラベルは P1 として明示エラー、`config.xyChart` と `themeVariables` の上書きは未知設定として警告して無視
  - 資源上限: XY Chart カテゴリ 1,000、系列 100、データ点数合計 10,000
- テスト・ドキュメント
  - core 287 テスト、アダプター 6 テスト。`XychartRenderingTest`、`XychartParserTest`、`XychartLayoutTest` と 16 図種の並列描画・docx 統合テストを追加
  - 固定メトリクスの SVG スナップショットに `xychart-basic` を追加（計 19 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- XY Chart は各点のテキストラベルと `bar` の点ラベルが未対応です（明示的な構文エラー）。`config.xyChart` と `themeVariables` の上書きは未知設定として警告して無視します。`accTitle` / `accDescr`、`click` / リンク、スタイル指定は対象外です。
- 未対応図種（`block-beta` など）は引き続き `UnsupportedDiagramException` になります。

## 0.13.0（2026-12-17）

Sankey 図を追加し、主要 15 図種に対応しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.13.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `DiagramType` に `SANKEY` を追加し、`sankey-beta` / `sankey` を検出・描画
  - Sankey 図: 3 列 CSV（`source,target,value`）、空行、`%%` コメント、二重引用符内のカンマ・改行・`""` エスケープ
  - ノード初出順・リンク宣言順、正の有限数の値検証、自己リンク・閉路の行・列付きエラー、Front Matter の `title`
  - DAG の最長経路による層分け、値を 360 px に正規化したノード高とリボン太さ、層内の垂直中央配置、ノード左（層 0）/右（その他）のラベル、`pieColors` によるノード色と始点色 35% の 3 次ベジェリボン
  - `config.sankey` と `themeVariables` の上書きは未知設定として警告して無視
  - 資源上限: Sankey ノード 1,000、リンク 5,000
- テスト・ドキュメント
  - core 274 テスト、アダプター 6 テスト。`SankeyRenderingTest`、`SankeyParserTest`、`SankeyLayoutTest` と 15 図種の並列描画・docx 統合テストを追加
  - 固定メトリクスの SVG スナップショットに `sankey-basic` を追加（計 18 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- Sankey 図は `config.sankey` と `themeVariables` の上書きを未知設定として警告して無視します。`accTitle` / `accDescr`、`click` / リンク、スタイル指定は対象外です。0 以下の値、非数、自己リンク、閉路は明示的な構文エラーになります。
- 未対応図種（`xychart-beta` など）は引き続き `UnsupportedDiagramException` になります。

## 0.12.0（2026-12-17）

C4 図を追加し、主要 14 図種に対応しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.12.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `DiagramType` に `C4` を追加し、`C4Context` / `C4Container` / `C4Component` / `C4Dynamic` / `C4Deployment` を検出・描画
  - C4 図: 5 ヘッダー、`title`、要素 20 種別（Person / System / Container / Component の 4 カテゴリ×データベース・キュー・外部）、境界 8 種と `{ ... }` の入れ子、`Rel` / `BiRel` / 方向ヒント別名 / `RelIndex`
  - 名前・値の引用符と `\"` / `\\` エスケープ、共通テキスト正規化（`<br>`、HTML タグ除去と警告、CJK、エンティティコード）
  - 宣言順の行折り返しグリッド、境界の再帰計測と内包、カテゴリ色の 18% 混色カードと `_Ext` 破線、境界の混色と破線 / 実線、3 次ベジェの矢印・`BiRel` 両端矢印、衝突回避した関係ラベル
  - スタイル・タグ・レイアウトマクロと名前付き引数、自己関係は明示的な構文エラー
  - 資源上限: C4 要素 500、境界 100、関係 1,000、境界の入れ子深さ 20
- テスト・ドキュメント
  - core 262 テスト、アダプター 6 テスト。`C4RenderingTest`、`C4ParserTest`、`C4LayoutTest` と 14 図種の並列描画・docx 統合テストを追加
  - 固定メトリクスの SVG スナップショットに `c4-basic` を追加（計 17 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- C4 図は `UpdateElementStyle` / `UpdateRelStyle` / `UpdateLayoutConfig` / `AddElementTag` / `AddRelTag` / `Lay_*` などのマクロと `$tags` / `$link` / `$sprite` などの名前付き引数、自己関係が未対応です（明示的な構文エラー）。`config.c4` と `themeVariables` の上書きは未知設定として警告して無視します。`click` / リンクは対象外です。
- 未対応図種（`sankey-beta` など）は引き続き `UnsupportedDiagramException` になります。

## 0.11.0（2026-12-17）

`requirementDiagram` を追加し、主要 13 図種に対応しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.11.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `DiagramType` に `REQUIREMENT` を追加し、`requirementDiagram` を検出・描画
  - `requirementDiagram`: 要件 6 種別（`requirement` / `functionalRequirement` / `interfaceRequirement` / `performanceRequirement` / `physicalRequirement` / `designConstraint`）と必須 4 項目（`id` / `text` / `risk` / `verifymethod`）、要素の任意の `type` / `docref`
  - 7 種の関係（`contains` / `copies` / `derives` / `satisfies` / `verifies` / `refines` / `traces`）を `A - type -> B` と `B <- type - A` の両形式で受理し、始点と終点を正規化
  - 名前・値の引用符と `\"` / `\\` エスケープ、共通テキスト正規化（`<br>`、HTML タグ除去と警告、CJK、エンティティコード）
  - `direction` の `TB`（既定、`TD` は別名）・`BT`・`LR`・`RL`、`LayeredLayout` による層化レイアウト、要件カードと要素カード（`pieColors` 0 番目を 14% 混色）、ポート分散、矢印付きエッジ、衝突回避した関係ラベル
  - スタイル指定（`style` / `classDef` / `class` / `:::`）、Markdown リッチテキスト、自己関係は明示的な構文エラー
  - 資源上限: RequirementDiagram ノード 1,000、関係 2,000
- テスト・ドキュメント
  - core 249 テスト、アダプター 6 テスト。`RequirementRenderingTest`、`RequirementParserTest`、`RequirementLayoutTest` と 13 図種の並列描画・docx 統合テストを追加
  - 固定メトリクスの SVG スナップショットに `requirement-basic` を追加（計 16 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- RequirementDiagram のスタイル指定（`style` / `classDef` / `class` / `:::`）、Markdown リッチテキスト（`*` やバッククォート）、自己関係は未対応です（明示的な構文エラー）。`click` / リンクとテーマ変数の詳細指定は対象外です。
- 未対応図種（`C4Context` など）は引き続き `UnsupportedDiagramException` になります。

## 0.10.0（2026-12-17）

`quadrantChart` を追加し、主要 12 図種に対応しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.10.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `DiagramType` に `QUADRANTCHART` を追加し、`quadrantChart` を検出・描画
  - `quadrantChart`: `title` / `title:`、`x-axis 左 --> 右` / `y-axis 下 --> 上`（片側指定・引用符・エスケープ・引用符外の `-->`）、`quadrant-1`〜`quadrant-4`
  - データ点 `ラベル [::: クラス] : [x, y] [スタイル列]`（0〜1 の有限座標）、直接スタイル `color` / `radius` / `stroke-color` / `stroke-width`、`classDef`、直接 > クラス > テーマの優先順位
  - 未知のスタイルキー・不正値の `STYLE_UNSUPPORTED` 警告、未定義クラスの `REFERENCE_UNKNOWN` 警告
  - 480×480 px 以上のプロット領域とラベル折り返しによる自動拡張、4 象限（`pieColors` 0〜3 の 14% 混色）、外枠・十字線、軸ラベル、象限ラベル、点と点ラベル
  - 共通テキスト正規化（`<br>`、HTML タグ除去と警告、CJK、エンティティコード）
  - 資源上限: QuadrantChart データ点 1,000、クラス定義 200
- テスト・ドキュメント
  - core 235 テスト、アダプター 6 テスト。`QuadrantChartRenderingTest`、`QuadrantParserTest`、`QuadrantLayoutTest` と 12 図種の並列描画・docx 統合テストを追加
  - 固定メトリクスの SVG スナップショットに `quadrant-basic` を追加（計 15 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- QuadrantChart の `config.quadrantChart` の全設定、`themeVariables` の `quadrant*` 上書き、複数クラスの同時指定、`click` / リンクは未対応です。未知のスタイルキー・不正値や未定義クラスは警告して無視します。
- 未対応図種（`requirementDiagram` など）は引き続き `UnsupportedDiagramException` になります。

## 0.9.0（2026-12-17）

`timeline` を追加し、主要 11 図種に対応しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.9.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `DiagramType` に `TIMELINE` を追加し、`timeline` を検出・描画
  - `timeline`: `timeline [LR|TD]` ヘッダー（既定 `LR`）、`title` / `title:`、`section`、既定セクション、空セクションのヘッダー帯
  - 期間行 `{期間} : {イベント} [: {イベント} ...]` と継続行 `: {イベント}`、複数イベント・複数行イベント、`: ` 区切り
  - 共通テキスト正規化（`<br>`、HTML タグ除去と警告、CJK、エンティティコード）
  - 折り返し（期間 160 px、イベント 200 px、セクション名 240 px）と内容に応じたカード寸法
  - 期間カード・イベントカード・セクション帯、`pieColors` 循環による色分け（セクション宣言時はセクション順、未宣言時は期間順）、相対輝度によるコントラスト文字色、テーマ色との混色
  - LR / TD のレイアウトと非重複・キャンバス内包
  - 資源上限: Timeline 期間 500、イベント 1,000、セクション 100
- テスト・ドキュメント
  - core 219 テスト、アダプター 6 テスト。`TimelineRenderingTest`、`TimelineParserTest`、`TimelineLayoutTest` と 11 図種の並列描画・docx 統合テストを追加
  - 固定メトリクスの SVG スナップショットに `timeline-basic` を追加（計 14 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- Timeline の `config.timeline.disableMulticolor`（未知設定として警告）、`themeVariables` の `cScale0`〜`cScale11` / `cScaleLabel0`〜`cScaleLabel11` 上書き、`click` / リンクは未対応です。向きは `LR` / `TD` のみで、未知の向きはエラーです。
- 未対応図種（`quadrantChart` など）は引き続き `UnsupportedDiagramException` になります。

## 0.8.0（2026-12-17）

`gitGraph` を追加し、主要 10 図種に対応しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.8.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `DiagramType` に `GITGRAPH` を追加し、`gitGraph` を検出・描画
  - `gitGraph`: `gitGraph [LR:|TB:|BT:]` ヘッダー、任意向き 3 種（既定 `LR`）
  - `commit`: 現在のブランチにコミットを作成。属性 `id` / `tag` / `type: NORMAL|REVERSE|HIGHLIGHT` を任意順で指定。未知属性・重複属性・未知 type はエラー
  - コミット ID は明示指定を優先し、省略時は作成順から `C0`, `C1`, …（衝突時は末尾に `_`）。図全体で一意
  - `branch`: 現在のブランチの先頭から新ブランチを作成して切替。引用符付き名前・エスケープに対応。`order:` は未対応の構文エラー
  - `checkout` / `switch`: 既存ブランチへ切替
  - `merge`: 別ブランチを現在のブランチへマージ。先頭コミットの存在・相違を検証し、`id` / `tag` / `type` を受理。既定図形は二重円
  - `cherry-pick id: "..." [parent: "..."]`: 別ブランチの既存コミットを現在のブランチへ取り込み。マージコミットでは `parent` 必須・実親を検証。菱形と元コミットからの破線で描画
  - 図形と色: ブランチ色は `pieColors` 循環、`NORMAL` 円、`REVERSE` X 印、`HIGHLIGHT` 矩形、マージ二重円、チェリーピック菱形。ブランチラベル・ID・タグの背景と相対輝度によるコントラスト文字色
  - レイアウト: 作成順の等間隔時間軸 × ブランチ宣言順のレーン（LR / TB / BT）。ラベル・タグ・ブランチ名の最大寸法による自動間隔、同一レーン直線・レーンをまたぐ 3 次ベジェの親子エッジ、チェリー破線
  - 共通テキスト正規化（`<br>`、HTML タグ除去と警告、CJK、エンティティコード）
  - 資源上限: GitGraph コミット 1,000、ブランチ 100
- テスト・ドキュメント
  - core 202 テスト、アダプター 6 テスト。`GitGraphRenderingTest`、`GitGraphParserTest`、`GitGraphLayoutTest` と 10 図種の並列描画・docx 統合テストを追加
  - 固定メトリクスの SVG スナップショットに `gitgraph-basic` を追加（計 13 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- GitGraph の `branch order:`、`config.gitGraph`（`showBranches` / `showCommitLabel` / `mainBranchName` / `mainBranchOrder` / `parallelCommits` / `rotateCommitLabel`）、`themeVariables` の `git*` 上書き、`click` / リンクは未対応です（`order:` は明示的な構文エラー、設定は警告して無視します）。
- 未対応図種（`timeline` など）は引き続き `UnsupportedDiagramException` になります。

## 0.7.0（2026-12-17）

`journey` を追加し、主要 9 図種に対応しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.7.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `DiagramType` に `JOURNEY` を追加し、`journey` を検出・描画
  - `journey`: `title` / `title:`、`section`、タスク `タイトル: スコア: アクター[, ...]`、最初の `section` より前の既定セクション、空セクションのヘッダーのみ描画
  - スコアは 1〜5 の整数のみ受理。アクターはカンマ区切りの空でない項目を 1 人以上
  - 顔アイコンなしの代替表示: タスクカードの 3 段（タイトル、5 点のスコア表示、アクター名）、点はスコアの数だけ `#e15759` / `#f28e2b` / `#edc948` / `#8cd17d` / `#59a14f` で塗り、残りは枠線のみ
  - タスクカードを幅 960 px で折り返す行配置、セクション帯、カード非重複・文書順配置
  - 共通テキスト正規化（`<br>`、HTML タグ除去と警告、CJK、エンティティコード）
  - 資源上限: Journey タスク 500、セクション 100
- テスト・ドキュメント
  - core 185 テスト、アダプター 6 テスト。`JourneyRenderingTest`、`JourneyParserTest`、`JourneyLayoutTest` と 9 図種の並列描画・docx 統合テストを追加
  - 固定メトリクスの SVG スナップショットに `journey-basic` を追加（計 12 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- Journey の顔アイコン（絵文字）、アクターアイコン、`click` / リンクは未対応です（5 点のスコア表示による代替のみ）。
- 未対応図種（`gitGraph`、`timeline` など）は引き続き `UnsupportedDiagramException` になります。

## 0.6.0（2026-12-17）

`mindmap` を追加し、主要 8 図種に対応しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.6.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `DiagramType` に `MINDMAP` を追加し、`mindmap` を検出・描画
  - `mindmap`: 空白（タブは 4）によるインデント階層、不揃いなインデントの祖先解決、明示 ID と重複検証、引用符付きラベルと `\"` / `\\` エスケープ、エンティティコード、共通テキスト正規化
  - 図形: 四角 `id[...]`、角丸 `id(...)`、円 `id((...))`、雲 `id)...(`、バースト `id))...((`、六角形 `id{{...}}`、既定の角丸
  - 左右交互ツリー配置（ルート中央、直下の子を宣言順に偶数=右・奇数=左、副木の高さと 18 px 間隔、親子間 56 px、子孫は同じ側）
  - ルートはテーマのノード色、第 1 階層の枝は `pieColors` 循環、子孫は枝色を継承。枝ノードは暗くした枠線と背景輝度に応じた白／濃灰の文字色
  - エッジは水平接線の 3 次ベジェ曲線、太さは子の深さ 1 / 2 / 3 以上で 4 / 3 / 2 px
  - P1 構文（Markdown 文字列、`::icon(...)`、`:::` クラス）を行・列付きエラー、複数ルート・空ラベル・不正図形・上限超過も明示エラー
  - 資源上限: Mindmap ノード 1,000、深さ 100
- テスト・ドキュメント
  - core 172 テスト、アダプター 6 テスト。`MindmapRenderingTest`、`MindmapParserTest`、`MindmapLayoutTest` と 8 図種の並列描画・docx 統合テストを追加
  - 固定メトリクスの SVG スナップショットに `mindmap-basic` を追加（計 11 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- Mindmap の Markdown 文字列、`::icon(...)`、`:::` クラスは未対応です（明示的な構文エラー）。
- `mindmap.colorBy`、`layout: tidy-tree`、放射配置などの追加設定・レイアウトは未対応です。
- 未対応図種（`journey`、`gitGraph`、`timeline` など）は引き続き `UnsupportedDiagramException` になります。

## 0.5.0（2026-12-17）

`flowchart` の P1 構文と入れ子サブグラフを追加しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.5.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - 入れ子サブグラフ（任意の深さ）とサブグラフ内 `direction`（未指定は親から継承）
  - サブグラフ ID を端点とするエッジ（先に宣言されたサブグラフ、入れ子は境界コネクタ、サブグラフ自身・子孫への接続はエラー、空サブグラフは警告して無視）
  - サブグラフへの `classDef` / `class` / `style`
  - エッジ ID（`A e1@--> B`）と `class` / `style` / `linkStyle` のエッジ ID 指定、`linkStyle` の複数番号・ID 指定
  - 追加の終端組み合わせ（左端 `[<ox]`・右端 `[>ox]` と実線・点線・太線）と最小長 1〜10（`LayeredLayout.LEdge` の最小長対応）
  - エンティティコード（`#name;` / `#10進;`。HTML タグ除去後に 1 回変換）
  - Markdown 文字列（`` "`**太字** *斜体*`" ``、`_斜体_`、エスケープ、改行、折り返し、太字・斜体の SVG テキスト断片）
  - `accTitle` / `accDescr`（`{}` 複数行対応）と SVG `<desc>` 出力
  - 既存のフラットな P0 入力のシーン順・座標・既存 9 スナップショットは不変（D-030 / D-031）
- テスト・ドキュメント
  - core 158 テスト、アダプター 6 テスト。`FlowchartP1ParserTest`、`FlowchartP1LayoutTest`、`FlowchartRenderingTest` の P1 正常系・異常系、`LayeredLayoutTest` の最小長テストを追加
  - 固定メトリクスの SVG スナップショットに `flowchart-p1` を追加（計 10 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- フローチャートの生 HTML ラベル、インライン書式タグ、アイコン、`@{ shape: ... }`、collapsible subgraph は未対応です。
- Markdown 文字列は太字・斜体・改行・折り返しの範囲に対応し、表やリンクは対象外です。
- 未対応図種（`journey`、`gitGraph`、`mindmap`、`timeline` など）は引き続き `UnsupportedDiagramException` になります。

## 0.4.0（2026-12-17）

`sequenceDiagram` の P1 構文を追加しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.4.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `sequenceDiagram`: `critical` / `option`、`break` ブロック
  - `rect` による色付き背景矩形（入れ子は 8 px ずつ内側、`rgb()` / `rgba()` / `hsl()` / `hsla()` / 16 進 / CSS 基本色名 / `transparent`）
  - `box` による参加者グループ（色・タイトル・上端のタイトル帯・背面の列範囲背景）
  - `create participant` / `create actor` と `destroy`（生成位置の参加者ボックス、生成メッセージの端点、破棄位置の X 印、下端ヘッダーの省略、破棄後の参照エラー）
  - 双方向矢印 `<<->>` / `<<-->>`（両端の矢印、自己メッセージの開始点矢印）
  - `autonumber <開始値> [<増分>]`（小数 2 桁まで、`BigDecimal` で計算し末尾 0 を省略）
  - セミコロンで区切った複数文・中央接続・半矢印を明示エラー
  - 既存の P0 入力（`box` / `rect` / `create` / `destroy` なし）のシーン順・座標・SVG は不変（D-028）
- テスト・ドキュメント
  - core 141 テスト、アダプター 6 テスト。`SequenceRenderingTest` に P1 の正常系・異常系、`SequenceP1LayoutTest` に生成/破棄・背景・双方向矢印のレイアウト検証を追加
  - 固定メトリクスの SVG スナップショットに `sequence-p1` を追加（計 9 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- `sequenceDiagram` のセミコロン複数文、半矢印・中央接続などの新しい矢印は未対応です（明示的な構文エラー）。
- 未対応図種（`journey`、`gitGraph`、`mindmap`、`timeline` など）は引き続き `UnsupportedDiagramException` になります。
- Mermaid.js とのピクセル単位の一致は保証しません。フォントは同梱しません。

## 0.3.0（2026-12-17）

`gantt` を追加し、主要 7 図種に対応しました。

- リポジトリ: https://github.com/naofum/mermaid4j
- 配布: GitHub Release / タグ `0.3.0`（Maven Central への公開は行っていません。Maven Central の最新公開版は `0.2.0` です）

### 追加

- `mermaid4j-core`
  - `DiagramType` に `GANTT` を追加し、`gantt` を検出・描画
  - `gantt`: `title`、`dateFormat`（`YYYY` / `YY` / `MM` / `M` / `DD` / `D` / `HH` / `mm` / `ss`）、`axisFormat`（`%Y` / `%y` / `%m` / `%d` / `%e` / `%b` / `%B` / `%a` / `%H` / `%M` / `%S` / `%%`）、`excludes`（`weekends`・曜日名・日付、複数行加算）、`section`、タスク（ID・開始日時・`after` 依存・期間 `ms`/`s`/`m`/`h`/`d`/`w`・終了日時・`done`/`active`/`crit`/`milestone`）
  - 稼働時間軸 `WorkingCalendar`（1 日 = 24 稼働時間、除外日は幅 0 に圧縮、開始日の除外日の翌稼働日への正規化、期間の稼働時間加算）
  - Gantt レイアウト: 時間軸目盛り、左ラベル列、セクション帯、タスクバー、マイルストーン菱形、状態別テーマ色、依存関係の折れ線と矢印
  - Gantt の P1 構文（`until`、`M`/`y` 期間、`tickInterval`、`weekend` 設定、`todayMarker`、`inclusiveEndDates`、`topAxis`、`displayMode`、`excludes weekdays`、`dateFormat X`、スタイル/リンク）を明示エラー
  - 資源上限: Gantt タスク 1,000、稼働日数換算 36,500 日
- `mermaid4j-md2doc4j`
  - 7 図種すべてを 2 倍 PNG + SVG で docx に埋め込めることを統合テストで確認（アダプター優先度は 50 のまま。理由は DECISIONS D-026）
- テスト・ドキュメント
  - core 134 テスト、アダプター 6 テスト。Gantt のパーサー・稼働時間軸・レイアウト不変条件・描画・異常系・上限テストを追加
  - 固定メトリクスの SVG スナップショットを `gantt-basic` として追加（計 8 件）
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/TODO.md`、`README.md` を更新

### 既知の制限

- 未対応図種（`journey`、`gitGraph`、`mindmap`、`timeline` など）は引き続き `UnsupportedDiagramException` になります。
- Gantt の P1/P2 構文は未対応です（`docs/SYNTAX.md` を参照）。
- Mermaid.js とのピクセル単位の一致は保証しません。
- フォントは同梱しません。SVG の表示とレイアウト座標は利用環境のフォントに依存します。

## 0.2.0（2026-12-17）

`classDiagram`、`stateDiagram-v2`、`erDiagram` を追加し、6 図種に対応しました。

- Maven Central: `io.github.naofum.mermaid4j:mermaid4j-core:0.2.0` / `io.github.naofum.mermaid4j:mermaid4j-md2doc4j:0.2.0`
- リポジトリ: https://github.com/naofum/mermaid4j

### 追加

- `mermaid4j-core`
  - `DiagramType` に `CLASS` / `STATE` / `ER` を追加し、`classDiagram` / `classDiagram-v2`、`stateDiagram` / `stateDiagram-v2`、`erDiagram` を検出・描画
  - `classDiagram`: クラス・注釈（`<<interface>>` / `<<abstract>>` など）・属性／メソッド区画・可視性・ジェネリクス表記・関係マーカー（継承・実現・集約・コンポジション・関連・依存）・多重度・ラベル・4 方向
  - `stateDiagram-v2`: 状態と表示名・遷移ラベル・自己遷移・開始／終了疑似状態・入れ子複合状態・スコープごとの方向・左右ノート（インライン／ブロック、`<br>`）・4 方向
  - `erDiagram`: 裸／引用符付きエンティティ・属性（型・名前・PK／FK／UK・コメント）・識別／非識別関係・左右どちらの表記も受理する基数・ラベル・4 方向
  - 共通レイアウト基盤: `LayeredLayout` の図種別間隔指定、`EdgeGeometry`（ポート・法線・スタブ経路・滑らかなベジェ）、`PortSide`、`PlainText`、3 図種の資源上限
  - 3 図種の P1/P2 構文は行・列付き `MermaidParseException` で明示的に失敗
- `mermaid4j-md2doc4j`
  - 6 図種すべてを 2 倍 PNG + SVG で docx に埋め込めることを統合テストで確認（アダプターの優先度は 50 のまま）
- テスト・ドキュメント
  - core 120 テスト、アダプター 6 テスト。クラス図・状態図・ER 図の構文・描画・不変条件・上限テストとシーケンス図のアクティベーション端点テストを追加
  - 固定メトリクスの SVG スナップショットを 3 件追加（計 7 件）。4 テーマ・6 図種の並列描画決定性も検証
  - `docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/TODO.md`、`README.md` を更新

### 修正

- シーケンス図でメッセージの矢印が参加者の中心から描かれてアクティベーションバーと重なっていた問題を修正。アクティベーション中は有効なバー全体の外形の端から描き、入れ子のバー、自己メッセージ、ループのラベル位置も追従させた。

### 既知の制限

- `gantt`、`journey`、`gitGraph`、`mindmap`、`timeline` などの図種は引き続き `UnsupportedDiagramException` になります。
- クラス図・状態図・ER 図の P1/P2 構文（各図種の仕様書を参照）は未対応です。
- Mermaid.js とのピクセル単位の一致は保証しません。
- フォントは同梱しません。SVG の表示とレイアウト座標は利用環境のフォントに依存します。

## 0.1.0（2026-12-16）

最初の公開版です。Pure Java で Mermaid 図を解析・レイアウトし、SVG と PNG を生成します。

- Maven Central: `io.github.naofum.mermaid4j:mermaid4j-core:0.1.0` / `io.github.naofum.mermaid4j:mermaid4j-md2doc4j:0.1.0`
- リポジトリ: https://github.com/naofum/mermaid4j

### 追加

- `mermaid4j-core`
  - `MermaidRenderer`、`MermaidDiagram`、`Theme`、`DiagramType`、`RenderWarning`、例外クラスからなる公開 API
  - `flowchart` / `graph`（14 図形、実線・点線・太線・不可視エッジ、矢印・円・クロス・双方向端、チェーン、`&`、自己ループ、多重エッジ、フラットなサブグラフ、`classDef` / `class` / `style` / `linkStyle`、5 曲線、4 方向）
  - `sequenceDiagram`（参加者・アクター、8 種の矢印、アクティベーション、ノート、`loop` / `alt` / `opt` / `par` の入れ子、自動採番、タイトル）
  - `pie`（`showData`、タイトル、最大剰余法のパーセント表示、円外ラベルの重なり回避、複数列凡例）
  - 階層グラフレイアウト（循環除去、最長パス層化、ダミーノード、重心法による交差削減、座標緩和）と、シーケンス図・円グラフの専用レイアウト
  - Word / Batik 互換の SVG 1.1 寄り出力（プレゼンテーション属性のみ、`foreignObject` / スクリプト / `style` 属性 / SVG マーカーなし）
  - 同じシーングラフから Java2D で生成する PNG 出力（ヘッドレス対応、2 倍などの倍率指定）
  - 4 テーマ（`default` / `neutral` / `forest` / `dark`）、フォント指定、Front Matter / init ディレクティブの限定サブセット
  - 行・列付き構文エラー、警告コード、資源上限、協調的タイムアウト
- `mermaid4j-md2doc4j`
  - md2doc4j 用 `DiagramRenderer` 実装 `Mermaid4jDiagramRenderer`（名前 `mermaid4j`、優先度 50）
  - 2 倍解像度 PNG、SVG、論理サイズを返却。ServiceLoader 登録済み
- テスト・開発基盤
  - core 94 テスト、アダプター 6 テスト（docx への PNG + SVG 埋め込みを含む）
  - 固定メトリクスによる SVG スナップショット 4 件、SVG 互換性検査、PNG テスト、開発用ギャラリー
  - Maven Wrapper、ライセンスヘッダー検査、sources / Javadoc jar、GitHub Actions（Windows / Linux、Java 17）
- ドキュメント
  - `README.md`、`docs/PLAN.md`、`docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/PERFORMANCE.md`、`docs/RELEASE.md`、`docs/TODO.md`

### 既知の制限

- 対応図種は `flowchart` / `graph`、`sequenceDiagram`、`pie` のみです。`classDiagram`、`stateDiagram-v2`、`erDiagram`、`gantt` などは `UnsupportedDiagramException` になります。
- 入れ子サブグラフ、サブグラフ内の `direction`、サブグラフ ID を端点とするエッジ、`click` リンク、HTML ラベル、Markdown 書式付きラベルは未対応です。
- Mermaid.js とのピクセル単位の一致は保証しません。
- フォントは同梱しません。SVG の表示とレイアウト座標は利用環境のフォントに依存します。
