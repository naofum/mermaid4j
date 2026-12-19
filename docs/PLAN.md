# mermaid4j 開発計画

Mermaid 図を Pure Java で解析・レイアウトし、SVG / PNG を生成する Apache-2.0 ライブラリの計画です。

> **進捗（2026-12-19）**: v0.2.0、v0.21.0、v0.22.0 を Maven Central に公開しました（`0.3.0`〜`0.20.0` は Maven Central への公開をスキップし、GitHub Release / タグで配布）。M0〜M23・B-15・B-22 の全タスクが完了し、`0.22.0` を確定しました。次の開発版は `0.23.0-SNAPSHOT`、次は B-14（md2doc4j のソース対応フォールバック）と B-16（性能・品質の継続改善）です。

## 1. 目的

`md2doc4j-mermaid-graaljs` は GraalJS と mermaid.js を同梱するため、配布サイズが大きく、初回ロードに数秒かかり、Java 21 以降が必要です。これを置き換えられる Pure Java 実装を作ります。

| # | 目標 | 内容 |
|---|---|---|
| G1 | Pure Java | JavaScript エンジン、Node.js、ブラウザ、外部プロセスを使わない |
| G2 | 軽量 | `mermaid4j-core` の実行時依存はゼロ。Java 17 以降で動く |
| G3 | 文書向けの SVG | Word 2016 以降と Batik で扱いやすい SVG を出力する |
| G4 | PNG も単独で生成 | 同じシーングラフから Java2D で PNG を生成する。Batik 不要 |
| G5 | 段階的な図種拡充 | よく使う図から順に、構文互換とレイアウト品質を高める |
| G6 | 安全・決定的 | 入力をエスケープし、外部参照やスクリプトを出力せず、同じ入力から同じ出力を得る |
| G7 | Apache-2.0 | 実行時依存なし、コピーレフトなコードを持ち込まない |

## 2. 対象と非対象

### v0.1 の対象

- `flowchart` / `graph`（基本図形、エッジ、ラベル、フラットなサブグラフ、スタイル指定）
- `sequenceDiagram`（参加者、メッセージ、アクティベーション、ノート、主要ブロック、自動採番）
- `pie`（タイトル、`showData`、スライス、凡例）
- SVG 出力、Java2D による PNG 出力
- `md2doc4j` 用アダプター `mermaid4j-md2doc4j`
- 4 テーマ（`default` / `neutral` / `forest` / `dark`）、フォント指定、タイトル、基本的な設定

### v0.1 の非対象

- Mermaid 全 23 図種の同時対応
- Mermaid.js とのピクセル一致
- `foreignObject`、生 HTML ラベル、Markdown 書式付きラベル、アイコン、絵文字ライブラリ
- `click` によるリンク、JavaScript コールバック、アニメーション
- ELK レイアウト、Batik、Node.js、外部コマンド、ネットワークアクセス
- 完全な YAML / JavaScript 設定の解釈
- 公開 AST や独自図種を追加するための拡張 SPI
- CLI のバッチ変換、stdin / stdout パイプ、監視モード（v0.20 の CLI は単一ファイル変換のみ）

## 3. 確定した方針

| 項目 | 決定 |
|---|---|
| 座標 | `groupId=io.github.naofum.mermaid4j`、ルートパッケージ `io.github.naofum.mermaid4j` |
| モジュール | `mermaid4j-core`、`mermaid4j-md2doc4j`、`mermaid4j-cli` |
| Java | Java 17（全モジュール） |
| v0.1 の図種 | `flowchart`、`sequenceDiagram`、`pie` |
| レイアウト | 自前実装。階層グラフレイアウトを共通化し、図種ごとの専用レイアウトを併用 |
| SVG | プレゼンテーション属性中心。`<style>`、`foreignObject`、スクリプト、フィルター、SVG マーカーを使わない。矢印はパスで描く |
| PNG | 同じシーングラフから Java2D で直接描画。Batik 不使用 |
| md2doc4j | 別モジュールの `DiagramRenderer` 実装。PNG は 2 倍解像度、SVG と論理サイズを返す。v0.1 の優先度は 50 |
| 設定の優先順位 | API で明示した値 > ソース内の設定 > 既定値 |
| ライセンス | Apache-2.0。Mermaid のコード・JS バンドルは同梱しない |

設計判断の理由は [DECISIONS.md](DECISIONS.md) を参照してください。

## 4. リリース計画

| バージョン | マイルストーン | 内容 | 完了条件 |
|---|---|---|---|
| `0.1.0` | M0〜M2 | 基盤、`flowchart`、`sequenceDiagram`、`pie`、SVG/PNG、md2doc4j アダプター | [SPEC.md](SPEC.md) の v0.1 受入基準を満たし、docx に 3 図種が PNG + SVG で埋め込まれる |
| `0.2.0` | M3 | `classDiagram`、`stateDiagram-v2`、`erDiagram` | 3 図種の主要構文が描画でき、共通レイアウトの回帰テストが通る |
| `0.3.0` | M4 | `gantt`、主要 7 図種の仕上げ、性能・互換性の確認 | `flowchart` / `sequence` / `class` / `state` / `er` / `gantt` / `pie` を描画できる |
| `0.4.0` | M5 | `sequenceDiagram` の P1 構文 | `critical` / `option`、`break`、`rect`、`box`、`create` / `destroy`、双方向矢印、小数付き `autonumber` が描画でき、P0 の出力が変わらない |
| `0.5.0` | M6 | `flowchart` の P1 構文と入れ子サブグラフ | 入れ子サブグラフ・方向・サブグラフ端点・スタイル、エッジ ID・最小長・終端組み合わせ・複数 `linkStyle`、Markdown・エンティティコード・`accTitle` / `accDescr` が描画でき、P0 の出力が変わらない |
| `0.6.0` | M7 | `mindmap` | インデント階層、6 図形、左右ツリー配置、枝色と深さ別のエッジ太さが描画できる |
| `0.7.0` | M8 | `journey` | セクション、タスク、1〜5 のスコア 5 点表示、アクター、折り返しカードが描画できる |
| `0.8.0` | M9 | `gitGraph` | コミット、ブランチ、マージ、タグ、チェリーピック、3 方向が描画できる |
| `0.9.0` | M10 | `timeline` | 期間、イベント、セクション、複数行イベント、LR / TD が描画できる |
| `0.10.0` | M11 | `quadrantChart` | 軸ラベル、象限ラベル、データ点、直接スタイル・クラススタイルが描画できる |
| `0.11.0` | M12 | `requirementDiagram` | 要件・要素・7 種の関係・4 方向が描画できる |
| `0.12.0` | M13 | C4 図 | 5 ヘッダー、要素 20 種、境界の入れ子、関係、矢印、ラベルが描画できる |
| `0.13.0` | M14 | Sankey 図 | `sankey-beta` / `sankey`、CSV 3 列、DAG の層別レイアウト、値に比例したリボン、ノードラベルが描画できる |
| `0.14.0` | M15 | XY Chart | `xychart` / `xychart-beta`、カテゴリ・数値 x 軸、y 軸範囲、bar / line、凡例、縦横 2 方向が描画できる |
| `0.15.0` | M16, M17 | Radar 図・Treemap 図 | `radar` / `radar-beta`（軸・曲線・オプション・凡例）、`treemap` / `treemap-beta`（インデント階層・葉の値・入れ子矩形）が描画できる |
| `0.16.0` | M18 | Block 図 | `block` / `block-beta`、columns、葉 12 形状、space、複合ブロック、矢印・線・ラベル付きリンクが描画できる |
| `0.17.0` | M19 | Architecture 図 | `architecture` / `architecture-beta`、group / service / junction、アイコン 5 種、入れ子グループ、`T/B/L/R` 辺・矢印・`{group}` 指定の辺が描画できる |
| `0.18.0` | M20 | Packet 図 | `packet` / `packet-beta`、`title`、ビット範囲・単一ビット・`+COUNT`、32 ビット行グリッド、ビット番号、行分割セグメントとラベルが描画できる |
| `0.19.0` | M21 | Kanban 図 | `kanban` / `kanban-beta`、列・タスクのインデント階層、任意 ID、メタデータ 3 キー、固定列幅ボードとタスクカードが描画できる |
| `0.20.0` | M22 | CLI | `mermaid4j-cli` が単一の Mermaid ファイルを SVG / PNG に変換でき、引数検証・終了コード・警告出力がテストされている |
| `0.21.0` | バックログ（テーマ・設定・描画） | 7 テーマ（`redux` / `redux-dark` / `base`）、`themeVariables`、`wrappingWidth`、`handDrawn` | `base` と `themeVariables` の安全な色サブセット、`wrappingWidth` API、5 図種の決定的な `handDrawn` が描画でき、Maven Central と GitHub Release で配布する |
| `0.22.0` | M23（ASCII テキスト出力・セキュリティ修正） | ASCII テキスト出力（`flowchart` / `sequenceDiagram`）、CLI `.txt` / `--charset` / `-o -`、脆弱性修正 | `renderAscii` で Unicode / ASCII の等幅テキストを決定的に生成でき、`md2doc4j-core 0.3.2` と AssertJ 3.27.7 で脆弱性を解消し、Maven Central と GitHub Release で配布する |
| 以降 | バックログ | その他の図種、P1 構文、md2doc4j のソース対応フォールバック | 利用頻度と要望に応じて個別に仕様化する |

バージョン番号は `0.x` の間、公開 API の変更を許容します。ただし変更時は [DECISIONS.md](DECISIONS.md) とリリースノートに記録します。

### マイルストーンの進め方

1. **M0 基盤**: シーングラフ、SVG ライター、PNG ライター、前処理、設定、フォント計測を先に固める。図種に依存しない部分をテストで担保する。
2. **M1 縦切り**: `flowchart` を最初の図種として、パーサーからレイアウト、SVG、PNG まで通す。レイアウトエンジンの品質をここで確立する。
3. **M2 横展開と接続**: 専用レイアウトの `sequenceDiagram` と `pie` を追加し、`md2doc4j` アダプターで docx 変換まで検証する。ここで `0.1.0` をリリースする。
4. **M3 以降**: M1 の階層レイアウトを `class` / `state` / `er` に再利用し、その後 `gantt` とその他の図種へ広げる。

各マイルストーンは独立してビルド・テストできる状態を保ちます。大きな設計変更は、実装前に該当する仕様書と [DECISIONS.md](DECISIONS.md) を更新します。

## 5. 品質方針

- **パーサー**: 図種ごとの専用パーサー。構文エラーは必ず行・列を付けて返す。Mermaid の構文を黙って誤解釈しない。
- **レイアウト**: ノードの重なりなし、端点が図形の境界上にある、キャンバス内に全要素が収まる、などの不変条件をテストする。座標は入力順と明示的なタイブレークだけで決め、`HashMap` の反復順や識別ハッシュに依存しない。
- **SVG**: XML として妥当であること、禁止要素・禁止属性・外部参照がないことをテストで検査する。
- **PNG**: ヘッドレス環境で動作し、指定倍率・背景・寸法をテストする。SVG と PNG は同じシーングラフから生成する。
- **md2doc4j 統合**: 3 図種を含む Markdown を docx に変換し、PNG と SVG の埋め込みを確認する。GraalJS を含まないクラスパスと Java 17 で実行する。
- **決定性**: 同じバージョン、同じ入力、同じオプション、同じフォント環境では、SVG をバイト単位で同一にする。フォントが異なる環境間では座標が変わり得るため、テストは固定メトリクスのダミー計測器で行う。

テストの詳細は [SPEC.md](SPEC.md) と [ARCHITECTURE.md](ARCHITECTURE.md) を参照してください。

## 6. リスクと対策

| リスク | 影響 | 対策 |
|---|---|---|
| 階層グラフレイアウトの品質不足（交差、ラベル重なり、サブグラフ） | 図が読みにくく、差し替えの魅力が下がる | レイアウトを最初のマイルストーンの中心に置く。不変条件テストとランダムグラフ、生成ギャラリーの目視確認を組み合わせる |
| Mermaid 構文の広さとバージョン差 | 「Mermaid が通るのに失敗する」が増える | 対応構文を P0/P1/P2 に分けて [SYNTAX.md](SYNTAX.md) で明示する。未対応構文は行付きで失敗させる。図種ごとに構文テストを追加する |
| 全 23 図種への期待 | スコープ膨張でリリースが遅れる | v0.1 は 3 図種に固定。図種追加は 1 図種ずつ仕様に追記してから実装する |
| フォント差異によるレイアウト崩れ | 環境によって文字幅が変わり、はみ出しが起きる | Java2D の計測結果を唯一の基準にし、SVG は同じフォント指定を出力する。PNG は計測と同じフォントで描画する。CJK を含む固定メトリクスと実フォントの両方でテストする |
| Word / Batik の SVG 非対応機能 | 図が欠ける、崩れる | 使用する SVG 要素・属性を制限し、互換性チェックをテストに組み込む。SVG マーカーや CSS 変数を使わない |
| md2doc4j の自動フォールバックができない | 未対応図種で変換が失敗する | v0.1 は明示指定を基本とし、優先度を GraalJS より低くする。必要なら md2doc4j 側のソース対応 SPI を別途検討する |
| 大きな入力によるメモリ・時間の消費 | サービス停止やタイムアウト | 入力長、要素数、出力寸法の上限と協調的タイムアウトを設ける |
| ライセンス混入 | Apache-2.0 で配布できない | 実行時依存ゼロを維持する。ELK など EPL のコードを使わない。テスト依存は配布物に含めない |

## 7. 関連文書

- 仕様: [SPEC.md](SPEC.md)
- 構文対応表: [SYNTAX.md](SYNTAX.md)
- アーキテクチャ: [ARCHITECTURE.md](ARCHITECTURE.md)
- 設計判断: [DECISIONS.md](DECISIONS.md)
- 性能・サイズ: [PERFORMANCE.md](PERFORMANCE.md)
- タスク: [TODO.md](TODO.md)
