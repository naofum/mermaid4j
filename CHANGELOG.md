# 変更履歴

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
