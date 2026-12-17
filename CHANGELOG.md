# 変更履歴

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
