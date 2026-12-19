# タスク一覧

凡例: `[x]` 完了 / `[ ]` 未着手。依存は原則として先行タスクの完了を意味します。タスクを完了したら、この表のチェックと、必要に応じて [SPEC.md](SPEC.md) / [SYNTAX.md](SYNTAX.md) / [DECISIONS.md](DECISIONS.md) を更新します。

## 完了済み（文書・ライセンス）

| 完了 | ID | タスク | 完了条件 |
|---|---|---|---|
| [x] | DOC-01 | 計画・仕様文書を作成する | `README.md`、`docs/PLAN.md`、`docs/SPEC.md`、`docs/SYNTAX.md`、`docs/ARCHITECTURE.md`、`docs/DECISIONS.md`、`docs/TODO.md` が揃い、相互に矛盾しない |
| [x] | DOC-02 | ライセンス文書を用意する | `LICENSE`（Apache-2.0 全文）、`NOTICE`、`license-header.txt` を置く |
| [x] | DOC-03 | 実装ルールを文書化する | `AGENTS.md` にライセンス、Java バージョン、依存、ドキュメント更新、検証コマンドを記載する |

## M0 基盤（v0.1）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M0-01 | Maven マルチモジュールの雛形を作る（親 POM、`mermaid4j-core`、Maven Wrapper、`.gitignore`、`.gitattributes`） | DOC-01 | `./mvnw verify`（Windows は `mvnw.cmd verify`）が成功し、core のコンパイル・実行時依存がゼロ。Java 17、UTF-8、JUnit Jupiter / AssertJ の test 依存を設定 |
| [x] | M0-02 | ビルド品質設定を入れる（license プラグイン、sources/javadoc、マニフェスト、`Automatic-Module-Name`） | M0-01 | ソースのヘッダー検査と整形ができ、`Implementation-Version` と `Automatic-Module-Name=io.github.naofum.mermaid4j.core` が jar に入り、Javadoc 生成が成功する |
| [x] | M0-03 | CI を追加する（GitHub Actions） | M0-01, M0-02 | Windows と Linux の Java 17、`-Djava.awt.headless=true` で `mvn verify` が成功する |
| [x] | M0-04 | 公開 API の型とビルダー検証を実装する（`MermaidRenderer`、`MermaidDiagram`、`Theme`、`DiagramType`、例外） | M0-01 | 各オプションの既定値・境界・不正値のテストがあり、`supportedTypes()` が 3 図種を返し、Javadoc が日本語で書かれている |
| [x] | M0-05 | 前処理・設定・図種判定を実装する | M0-04 | BOM、改行、コメント、Front Matter、init、設定の優先順位、未知キー警告、未対応構文警告、タイトル、図種判定、未対応図種例外、空入力のテストが通る |
| [x] | M0-06 | 共通ユーティリティを実装する（ジオメトリ、数値整形、XML エスケープ・文字サニタイズ、ソース位置） | M0-01 | 単体テストがあり、数値整形と XML エスケープがロケール非依存で、XML 1.0 の禁止文字を U+FFFD に置換する |
| [x] | M0-07 | 色・スタイル解析とテーマを実装する | M0-06 | 4 テーマの役割トークン、色の正規化（hex / rgb / hsl / 基本色名 / アルファ）、許可プロパティ検証、不正値の警告テストがある |
| [x] | M0-08 | シーングラフを実装する | M0-06, M0-07 | `Group`、`Rect`、`Ellipse`、`Line`、`Polyline`、`Polygon`、`Path`、`Text` とスタイル型が不変で、構築時の検証（有限座標など）のテストがある |
| [x] | M0-09 | テキスト計測を実装する（`TextMeasurer`、AWT 実装、フォント解決、テスト用スタブ、折り返し） | M0-06 | ASCII・CJK・太字・斜体の計測、フォントリスト解決、フォールバック警告、固定幅スタブ、折り返し（空白・CJK・長いトークン・明示改行）のテストがある |
| [x] | M0-10 | SVG ライターを実装する | M0-08 | XML 宣言、ルート、タイトル、背景、全プリミティブ、テキスト、ID 採番、エスケープ、数値整形のテストがあり、出力が整形式で禁止要素・属性を含まない |
| [x] | M0-11 | PNG ライターを実装する（Java2D） | M0-08, M0-09 | ヘッドレスで動作し、倍率・寸法・背景（不透明・透明）・図形の画素・破線・パス・テキストのテストがある。Batik への依存がない |
| [x] | M0-12 | 描画コンテキストとガードを実装する（警告収集、ID、期限、資源上限、割り込み） | M0-04, M0-05 | 期限切れ、入力長・要素数・キャンバス寸法超過、割り込みで `MermaidRenderException` になり、割り込み状態が復元されるテストがある |
| [x] | M0-13 | 共通のシーン合成を実装する（タイトル、余白、背景、最終寸法、SVG 生成まで） | M0-10, M0-11, M0-12 | 合成したテスト用シーンから SVG と PNG を生成でき、論理寸法と `viewBox` が一致し、タイトルと余白が寸法に反映される |
| [x] | M0-14 | テスト基盤を整える（フィクスチャ読込、ゴールデン SVG 更新、SVG 互換性リンター、ギャラリー出力ユーティリティ） | M0-10, M0-11 | スナップショット更新と検証ができ、SVG リンターが禁止要素・属性・外部参照・ID 重複を検出し、ギャラリーを `target/gallery` に出力できる |
| [x] | M0-15 | M0 のレビューを行う | M0-03, M0-13, M0-14 | `mvnw verify` と Javadoc が成功し、[SPEC.md](SPEC.md) §3・§4・§7〜§12 と実装の差異が解消されている |

## M1 Flowchart（v0.1）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M1-01 | Flowchart モデルと意味規則を定義する | M0-12 | ノード、エッジ、サブグラフ、クラス定義、リンクスタイルを出現順で保持するモデルと、再宣言・暗黙ノード・ID 重複・空グラフの規則をテストする |
| [x] | M1-02 | Flowchart の文スキャナーと基本パーサーを実装する | M1-01 | ヘッダー、方向、改行・セミコロン区切り、引用符・括弧を考慮した文分割、文種別の振り分け、未知構文の行・列付きエラーをテストする |
| [x] | M1-03 | ノード構文を実装する（14 図形、ラベル、改行、HTML 除去） | M1-02 | P0 の全図形、裸ラベル・引用符付きラベル、br タグ改行、再宣言、暗黙ノード、HTML タグ除去と警告、不正な図形記法の行・列付きエラーをテストする |
| [x] | M1-04 | エッジ構文を実装する（線種、終端、チェーン、`&`、ラベル） | M1-02, M1-03 | P0 の全エッジ演算子、パイプ記法・インライン記法のラベル、チェーン、`&`、自己ループ、多重エッジ、不可視エッジ、演算子の最長一致をテストする |
| [x] | M1-05 | フラットなサブグラフ構文を実装する | M1-04 | ID・タイトル・所属決定・またぐエッジ・空サブグラフ警告・ID 重複エラー・入れ子や `direction` など P1 構文の明示エラーをテストする |
| [x] | M1-06 | スタイル指定を実装する（`classDef`、`class`、`style`、`linkStyle`、`:::`） | M0-07, M1-04 | 適用順と後勝ち、色・プロパティの正規化、未知クラス・ノード・リンク番号の警告、未対応プロパティ警告、`click` 無視警告をテストする |
| [x] | M1-07 | 階層レイアウトのグラフ正規化・循環除去・層割り当て・ダミーノードを実装する | M0-06, M1-01 | チェーン、菱形、循環、非連結、自己ループ、フラットクラスタのテストで、層が単調で自己ループが層化から除外される |
| [x] | M1-08 | 交差削減と層内順序を実装する | M1-07, M1-05 | ダミーノードを含む重心スイープ、クラスタ内・クラスタ間の順序制約、タイブレーク、反復上限、交差数最小の選択をテストし、入力順を変えても同一モデルなら同一順序になる |
| [x] | M1-09 | 座標割当・クラスタ矩形・方向変換を実装する | M1-08, M0-09 | 4 方向で座標が有限、ノード矩形が重ならない、フラットクラスタ矩形が重ならず所属ノードとタイトルを内包する、ことを通常・ランダムグラフでテストする |
| [x] | M1-10 | エッジ経路とポートを実装する（5 曲線、自己ループ、多重・逆方向エッジ） | M1-09 | 5 曲線のパスが生成され、端点がノード境界上にあり、自己ループと多重エッジが分離され、エッジが端点以外のノードを貫通しないことをテストする |
| [x] | M1-11 | 矢印・円・クロス端と不可視エッジを実装する | M0-08, M1-10 | 全 P0 終端のパス形状、始点側の逆向き、線本体が印の先端を突き抜けないこと、不可視エッジが描画されないことをテストする |
| [x] | M1-12 | エッジラベルの配置を実装する | M1-11 | ラベルがノードと重ならない候補を選び、背景矩形が付き、衝突時のフォールバックとキャンバス拡張が決定的であることをテストする |
| [x] | M1-13 | ノードサイズ・図形形状・テキスト折り返しを実装する | M0-07, M0-09 | 14 図形の形状パスとサイズ計算、`wrappingWidth` の既定 200 と 0 無効、CJK や長いトークンを含むラベルが図形内に収まることをテストする |
| [x] | M1-14 | Flowchart のシーン構築を実装する | M0-13, M1-06, M1-12, M1-13 | 背景・クラスタ・エッジ・ノード・ラベルの描画順、テーマとスタイルの反映、全要素がキャンバス内に収まることがテストで確認できる |
| [x] | M1-15 | Flowchart の E2E フィクスチャとスナップショットを追加する | M0-14, M1-14 | P0 構文を網羅するフィクスチャ（図形、エッジ、方向、サブグラフ、スタイル、曲線、CJK、絵文字）で SVG スナップショットと PNG スモークが通る |
| [x] | M1-16 | 不変条件・決定性・並列性・性能を検証する | M1-15 | 固定シードのランダムグラフで不変条件が常に成立し、反復・並列描画の SVG が一致し、10 ノード・100 ノードの性能が目標内（または記録した上限内）に収まる |
| [x] | M1-17 | Flowchart の目視レビューと調整を行う | M1-15 | ギャラリーを Word またはブラウザで確認し、余白・交差・ラベル重なり・テーマの見やすさを調整してスナップショットを更新する |
| [x] | M1-18 | M1 のレビューと文書更新を行う | M1-16, M1-17 | [SPEC.md](SPEC.md) §5.1・§6・§9、[SYNTAX.md](SYNTAX.md) §2、[ARCHITECTURE.md](ARCHITECTURE.md) §6.1 と実装の差異を解消し、`mvnw verify` が成功する |

## M2 Sequence / Pie / md2doc4j（v0.1）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M2-01 | Sequence モデルと参加者パーサーを実装する | M0-12 | `title` 行、`participant` / `actor` / `as`、暗黙宣言、最初の出現順、再宣言の更新、空の図のエラーをテストする |
| [x] | M2-02 | メッセージとアクティベーションのパーサーを実装する | M2-01 | 8 種の矢印、自己メッセージ、ラベル内の追加の `:`、`+` / `-`、`activate` / `deactivate`、非アクティブ化の警告をテストする |
| [x] | M2-03 | ノートとブロックのパーサーを実装する | M2-02 | `Note left of` / `right of` / `over`（複数参加者）、`loop` / `alt` / `else` / `opt` / `par` / `and` の入れ子と対応検証、P1 ブロックの明示エラーをテストする |
| [x] | M2-04 | 自動採番と Sequence イベント列を実装する | M2-03 | `autonumber` / `autonumber off`、メッセージだけの採番、ブロックの入れ子深さ付きイベント列への変換をテストする |
| [x] | M2-05 | Sequence レイアウトを実装する | M2-04, M0-09 | 参加者列、列間隔の自動拡張、上端・下端の参加者行、メッセージ・ノート・自己メッセージ・アクティベーションバー・ブロック枠と区切り線の座標を計算し、[SPEC.md](SPEC.md) §5.2 の不変条件をテストする |
| [x] | M2-06 | Sequence のシーン構築・スナップショット・PNG を実装する | M2-05, M0-13, M0-14 | 全 P0 構文、入れ子ブロック、アクティベーション、ノート、自動採番、CJK、絵文字の SVG スナップショットと PNG スモークが通る |
| [x] | M2-07 | Pie パーサーとモデルを実装する | M0-12 | `pie`、`showData`、インライン・後続行の `title`、数値検証（0・負数・NaN・無限大・データなし）、重複ラベルをテストする |
| [x] | M2-08 | Pie レイアウト・シーン・スナップショット・PNG を実装する | M2-07, M0-13, M0-14 | 12 時開始・時計回り、360° スライス、最大剰余法、内外ラベルと引き出し線、`showData` 凡例、折り返し、色の循環、CJK の SVG スナップショットと PNG スモークが通る |
| [x] | M2-09 | `mermaid4j-md2doc4j` モジュールを作る | M0-02 | 親 POM にモジュールを追加し、core と `md2doc4j-core` にだけ依存し、`META-INF/services/io.github.naofum.md2doc4j.spi.DiagramRenderer` と `Automatic-Module-Name` を設定する |
| [x] | M2-10 | `Mermaid4jDiagramRenderer` を実装する | M2-09, M2-06, M2-08 | `name`、`supports`、`isAvailable`、`priority=50`、`prepare`、`cacheKey`、オプション変換とフォールバック、`timeout`、PNG 2 倍・SVG・論理サイズ返却、`DiagramRenderException` ラップを実装する |
| [x] | M2-11 | アダプターの単体テストを追加する | M2-10 | ServiceLoader 検出、`name` / `priority`、テーマ・フォント・サイズ・タイムアウトの変換、不正オプションのフォールバック、キャッシュキー、例外ラップをテストする |
| [x] | M2-12 | md2doc4j との統合テストを追加する | M2-11 | 3 図種を含む Markdown を docx に変換し、`word/media` に 2 倍 PNG と SVG が含まれ、表示サイズが論理サイズと一致し、GraalJS / Batik なしの Java 17 ヘッドレスで成功する |
| [x] | M2-13 | README と利用方法を更新する | M2-12 | core とアダプターの使い方、`--diagram-renderer mermaid4j` などの明示指定、`graaljs` / `mmdc` との共存と優先度、制限事項が記載されている |
| [x] | M2-14 | Sequence / Pie の目視レビューと調整を行う | M2-06, M2-08 | ギャラリーを確認し、列間隔、枠、ラベル、凡例、余白を調整してスナップショットを更新する |
| [x] | M2-15 | v0.1 受入確認と性能・サイズ計測を行う | M1-18, M2-13, M2-14 | [SPEC.md](SPEC.md) §13.2 の全項目を確認し、`docs/PERFORMANCE.md` に性能と jar サイズ（`mermaid4j-core`、`mermaid4j-md2doc4j`、比較として GraalJS 版）を記録する |
| [x] | M2-16 | v0.1.0 のリリース準備をする | M2-15 | バージョン、POM メタデータ、リリースプロファイル、sources/javadoc、ライセンス監査、変更履歴、タグ付け手順が整い、空のローカルリポジトリからのビルド確認ができる |
| [x] | M2-17 | v0.1.0 を公開する | M2-16 | Maven Central に `mermaid4j-core` と `mermaid4j-md2doc4j` の `0.1.0` を公開し、GitHub Release とタグを作成する（認証情報とリポジトリの準備が必要） |

### 進捗メモ（2026-12-16）

- **実装済み**: M0-01〜M0-15、M1-01〜M1-18、M2-01〜M2-14。`mvn verify` が成功し、core 94 テスト・アダプター 6 テストが通過している。
- **確認済み**: 3 図種の SVG/PNG 生成、スタイル・テーマ・CJK・絵文字、XML 互換性検査、4 件の固定メトリクス SVG スナップショット、並列描画の決定性、md2doc4j による 3 図種入り docx 生成（PNG 3 + SVG 3）。
- **Batik 確認**: 別途用意した Batik 1.20 の `PNGTranscoder` で、flowchart / sequence / pie の出力 SVG 10 件がすべてエラーなく PNG 化できることを確認した（Batik は実行時・テスト依存には含めていない）。
- **CI 確認**: GitHub Actions の `test (windows-latest)` と `test (ubuntu-latest)`（Java 17、ヘッドレス）で `./mvnw -B verify` が成功した（run 49707447942）。初回の Linux 失敗は `mvnw` に実行ビットがなかったためで、`git update-index --chmod=+x mvnw` で修正した。
- **性能・サイズ**: [PERFORMANCE.md](PERFORMANCE.md) に記録済み（core jar 約 301 KB、10 ノード flowchart の描画 約 1.2 ms など）。
- **M2-15 完了**: ユーザーによる Word での目視確認 OK。Batik 1.20 でのラスタライズ確認済み。`docs/PERFORMANCE.md` に性能・サイズを記録済み。GitHub Actions の Windows / Linux（Java 17）で CI 成功を確認した。
- **M2-16 完了**: バージョン `0.1.0`、POM の `scm` と `release` プロファイル（`maven-gpg-plugin` + `central-publishing-maven-plugin`、`autoPublish=false`）、jar の `META-INF/LICENSE` / `NOTICE`、`CHANGELOG.md`、`docs/RELEASE.md`、`.github/workflows/release.yml` を整備した。手動実行のドライラン（署名スキップ）で全 100 テストと Central バンドル生成を確認した。
- **M2-17 完了**: GitHub Secrets と release ワークフローで `0.1.0` に署名・アップロードし、Central Portal から Publish した。Maven Central の `mermaid4j-core` / `mermaid4j-md2doc4j` の `.pom` / `.jar` / `-sources.jar` / `-javadoc.jar` / `.asc` が取得可能であること、空のローカルリポジトリから取得した `0.1.0` で 3 図種の描画と md2doc4j による PNG + SVG 入り docx 生成ができることを確認した。タグ `0.1.0` と GitHub Release を作成し、次の開発版を `0.2.0-SNAPSHOT` にした。

## M3 Class / State / ER（v0.2）

各図種は「仕様追記 → パーサー → レイアウト・描画 → テスト・目視」の順で進めます。実装前に [SYNTAX.md](SYNTAX.md) の P0/P1 を確定してください。

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M3-01 | `classDiagram` の仕様を追記する | M2-17 | [SPEC.md](SPEC.md) と [SYNTAX.md](SYNTAX.md) にクラス、メンバー、可視性、関係、多重度、ラベルの P0/P1 を定義する |
| [x] | M3-02 | `classDiagram` のモデルとパーサーを実装する | M3-01 | クラス・インターフェース・列挙、メンバー（フィールド・メソッド・可視性）、関係記号、ラベル・多重度、注釈、名前空間（P1）をテストする |
| [x] | M3-03 | `classDiagram` のレイアウト・描画・テストを実装する | M3-02 | 区画付きクラス枠、関係線と矢印・菱形・三角印、多重度ラベルを描き、共通レイアウトの拡張部分をテストする |
| [x] | M3-04 | `stateDiagram-v2` の仕様を追記する | M2-17 | 状態、説明、開始・終了、遷移、複合状態、方向、ノートの P0/P1 を定義する |
| [x] | M3-05 | `stateDiagram-v2` のモデルとパーサーを実装する | M3-04 | 状態・複合状態の入れ子、`[*]`、遷移ラベル、方向、ノート、説明をテストする |
| [x] | M3-06 | `stateDiagram-v2` のレイアウト・描画・テストを実装する | M3-05 | 開始・終了の丸、角丸状態、複合状態のクラスタ、遷移線とラベルを描き、不変条件をテストする |
| [x] | M3-07 | `erDiagram` の仕様を追記する | M2-17 | エンティティ、属性（型、PK、FK、コメント）、関係とカーディナリティ（鳥の足）、ラベルの P0/P1 を定義する |
| [x] | M3-08 | `erDiagram` のモデルとパーサーを実装する | M3-07 | エンティティと属性リスト、関係記号の各組み合わせ、ラベル、引用符付き属性をテストする |
| [x] | M3-09 | `erDiagram` のレイアウト・描画・テストを実装する | M3-08 | 属性区画付きエンティティ、カーディナリティ記号、関係線を描き、共通レイアウトの拡張をテストする |
| [x] | M3-10 | v0.2.0 の回帰確認とリリース準備をする | M3-03, M3-06, M3-09 | 既存 3 図種の回帰、性能・ギャラリー確認、ドキュメント更新、受入確認、リリースノートを作成し、`0.2.0` を公開する |

### 進捗メモ（2026-12-17）

- **実装済み**: M3-01〜M3-09。`DiagramType` に `CLASS` / `STATE` / `ER` を追加し、`DiagramDetector` と `MermaidPipeline` で `classDiagram` / `classDiagram-v2`、`stateDiagram` / `stateDiagram-v2`、`erDiagram` を処理するようにした。
- **クラス図**: `internal.classdiagram` に `ClassParser`・`ClassModel`・`ClassLayout` を追加。注釈・属性・メソッド・可視性・ジェネリクス表記・全関係マーカー（継承・実現・集約・コンポジション・関連・依存）・多重度・ラベル・P1 エラー・上限を実装し、`ClassRenderingTest` と `ClassLayoutTest` で検証した。
- **状態図**: `internal.state` に `StateParser`・`StateModel`・`ScopeModel`・`StateLayout` を追加。状態説明・開始／終了疑似状態・自己遷移・遷移ラベル・入れ子複合状態・方向・左右ノート（インライン／ブロック、`<br>`）・P1 エラー・上限を実装し、`StateRenderingTest` と `StateLayoutTest` で不変条件（入れ子内包、ノート位置、自己ループ位置）を検証した。
- **ER 図**: `internal.er` に `ErParser`・`ErModel`・`ErLayout` を追加。裸／引用符付きエンティティ、属性型・キー（PK/FK/UK）・コメント、全基数表記（左右どちらでも受理）、実線／破線、引用符付きラベル、P1 エラー・上限を実装し、`ErRenderingTest` と `ErLayoutTest` で属性列と基数記号がエンティティ枠外にあることを検証した。
- **共通基盤**: `LayeredLayout` にノード間隔・層間隔の指定オーバーロードを追加（既存既定値は不変）。`EdgeGeometry`（ポート・法線・スタブ経路・滑らかなベジェ）と `PortSide`、`PlainText` を追加。新規 3 図種は既存 3 図種の出力を変えずに回帰確認した。
- **テスト・スナップショット**: `license:format` と `verify` が成功（core 120 テスト、アダプター 6 テスト）。スナップショットを `class-basic`・`state-basic`・`er-basic` の 3 件追加して計 7 件にし、ギャラリーに 3 図種を追加して `target/gallery` へ出力できることを確認した。並列描画・4 テーマも 6 図種に拡張して検証した。
- **追加修正**: シーケンス図のメッセージ矢印を、有効なアクティベーションバー全体の外形端から描くように修正（入れ子バー、`+` / `-`、自己メッセージとラベル位置を含む）。`SequenceActivationLayoutTest` を追加し、`sequence-advanced` スナップショットを更新した。
- **M3-10 完了**: バージョンを `0.2.0` に確定し、release ワークフローで GPG 署名・検証済みバンドルを Central Portal へアップロードして Publish した（deployment `5bd75200-f868-4149-b6ad-aa43b96f0ef3`）。Maven Central の `mermaid4j-core` / `mermaid4j-md2doc4j` / `mermaid4j-parent` の `0.2.0` 成果物（`.pom` / `.jar` / `-sources.jar` / `-javadoc.jar` / `.asc`）が取得可能であること、空のローカルリポジトリから取得した `0.2.0` で 6 図種の描画と md2doc4j による PNG + SVG 入り docx 生成ができることを確認した。`docs/PERFORMANCE.md` に追加図種の簡易計測と jar サイズ（core 約 410 KiB）、`README.md` / `CHANGELOG.md` に v0.2 の説明を反映し、タグ `0.2.0` と GitHub Release を作成した。

## M4 Gantt と主要 7 図種（v0.3）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M4-01 | `gantt` の仕様を追記する | M3-10 | 日付書式、セクション、タスク、依存関係、状態（done / active / crit / milestone）、軸書式、除外日の P0/P1 を定義する |
| [x] | M4-02 | `gantt` のモデルとパーサーを実装する | M4-01 | タスク ID、開始・終了・期間、`after` 依存、セクション、状態タグ、マイルストーン、日付書式、コメントをテストする |
| [x] | M4-03 | `gantt` のレイアウト・描画・テストを実装する | M4-02 | 時間軸、セクション帯、タスクバー、マイルストーン、依存矢印、完了・進行中・クリティカル表示、タイトル、CJK をテストし、スナップショットと PNG スモークを通す |
| [x] | M4-04 | 主要 7 図種の回帰・性能・目視確認を行う | M4-03 | `flowchart` / `sequence` / `class` / `state` / `er` / `gantt` / `pie` のフィクスチャが全て通り、性能と jar サイズを再計測し、ギャラリーを目視確認する |
| [x] | M4-05 | アダプターの優先度とフォールバックを再評価する | M4-04 | v0.3 時点の対応範囲で優先度を上げてよいか判断し、判断と理由を [DECISIONS.md](DECISIONS.md) に記録する。未対応図種が残る場合は明示指定を維持する |
| [x] | M4-06 | v0.3.0 のドキュメント更新とリリース準備をする | M4-05 | README、仕様、構文表、性能、変更履歴を更新し、受入確認のうえ `0.3.0` を公開する |

### 進捗メモ（2026-12-17）

- **実装済み**: M4-01〜M4-05。`DiagramType` に `GANTT` を追加し、`DiagramDetector` と `MermaidPipeline` で `gantt` を処理するようにした。
- **Gantt パーサー**: `internal.gantt` に `GanttParser`・`GanttDatePattern`・`GanttAxisFormat`・`WorkingCalendar`・`GanttModel` を追加。`title`、`dateFormat`、`axisFormat`、`excludes`（weekends・曜日・日付）、`section`、タスク ID・開始/終了日時・期間（`ms`/`s`/`m`/`h`/`d`/`w`）・`after` 依存・`done`/`active`/`crit`/`milestone`・行中コメントを実装し、P1 構文（`until`、`M`/`y`、`tickInterval`、`weekend`、`todayMarker`、`inclusiveEndDates`、`topAxis`、`displayMode`、`excludes weekdays`、`dateFormat X`、スタイル/リンク）を明示エラーにした。稼働時間軸は除外日を幅 0 に圧縮し、期間計算と目盛りに共有する（DECISIONS D-025）。
- **Gantt レイアウト**: `GanttLayout` が軸ラベル・目盛り線、セクション帯、交互行背景、タスクバー、マイルストーン菱形、状態別テーマ色（done / active / crit）、依存関係の折れ線＋開いた矢印を描画。`GanttRenderingTest`・`GanttParserTest`・`GanttLayoutTest` を追加し、スナップショット `gantt-basic` を追加（計 8 件）。ギャラリーの Gantt PNG を目視確認した。
- **回帰・検証**: `verify` が成功（core 134 テスト、アダプター 6 テスト）。既存 6 図種のテスト・スナップショットに回帰なし。7 図種の並列描画・4 テーマ、md2doc4j の 7 図種入り docx（PNG 7 + SVG 7）を確認。性能は `docs/PERFORMANCE.md` に Gantt（render 3.42 ms、2 倍 PNG 428.9 ms、論理 1556×533）と jar サイズ（core 約 453 KiB）を追記した。
- **M4-05 完了**: v0.3 でも未対応図種が残り、`DiagramRenderer.supports` が図種を判定できないため、アダプター優先度は 50 のまま維持する判断を DECISIONS D-026 に記録した。
- **M4-06 完了**: バージョンを `0.3.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.3.0` は Maven Central への公開をスキップし（DECISIONS D-027）、タグ `0.3.0` と GitHub Release で確定する。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.4.0-SNAPSHOT`。

## M5 Sequence P1 構文（v0.4）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M5-01 | Sequence の P1 仕様を追記する | M4-06 | `critical` / `option`、`break`、`rect`、`box`、`create` / `destroy`、双方向矢印、`autonumber` の開始値・増分、残る P1 の扱いを SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M5-02 | Sequence の P1 モデルとパーサーを実装する | M5-01 | 新ブロック・背景矩形・参加者グループ・生成/破棄・双方向矢印・小数付き自動採番を解析し、不正な組み合わせを明示エラーにする |
| [x] | M5-03 | Sequence の P1 レイアウトと描画を実装する | M5-02 | 背景矩形・グループ帯・生成位置のボックス・破棄の X 終端・双方向矢印・数値書式を描画し、P0 の出力を変えない |
| [x] | M5-04 | Sequence P1 のテスト・スナップショット・ドキュメントを更新する | M5-03 | 正常系・異常系・不変条件・決定性のテスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M5-05 | v0.4.0 を確定してリリースする | M5-04 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-17）

- **仕様**: `docs/SYNTAX.md` §3・`docs/SPEC.md` §5.2 に P1 の構文・挙動・レイアウト不変条件を先に追記し、`docs/DECISIONS.md` に D-028（P0 の出力を変えずに背景・ライフサイクル・矢印・小数採番を追加する判断）を記録した。
- **パーサー/モデル**: `BlockKind` に `CRITICAL` / `BREAK`、`SeqArrow` に `<<->>` / `<<-->>`、`Participant` に生成フラグ、`SeqMessage` に表示文字列の採番と生成メッセージフラグを追加。`SeqRect`・`SeqBox`・`SeqDestroy` を新設し、`SequenceParser` を共通コンテナスタックで再構成した。`box` 内の宣言制限、`create` 直後のメッセージ検証、破棄後の参照拒否、行中セミコロン・中央接続・半矢印の明示エラーを実装。
- **レイアウト/描画**: `SequenceLayout` に `box` タイトル帯と列範囲背景、フレーム背景の背面に重ねる `rect` 背景、生成位置の参加者ボックスと生成メッセージ端点、破棄位置の X 印と下端ヘッダー省略、双方向矢印の両端マーカーを実装。背景・破棄が存在しない P0 入力のシーン順・座標・既存 8 スナップショットは不変。
- **テスト・確認**: `SequenceRenderingTest`（P1 の正常系・異常系・リンク警告）と `SequenceP1LayoutTest`（生成/破棄位置・入れ子 `rect` の包含・背景の重なり順・両端矢印数）を追加し、`sequence-p1.svg` スナップショットを追加（計 9 件）。`verify` 成功（core 141 テスト、アダプター 6 テスト）。ギャラリーの `sequence-p1.png` を目視確認し、`docs/PERFORMANCE.md` に Sequence P1（render 3.19 ms、2 倍 PNG 59.6 ms、478×517）と jar サイズ（core 約 470 KiB）を追記した。
- **M5-05 完了**: バージョンを `0.4.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.4.0` は Maven Central への公開をスキップし（DECISIONS D-029）、タグ `0.4.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.5.0-SNAPSHOT`。

## M6 Flowchart P1 構文と入れ子サブグラフ（v0.5）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M6-01 | Flowchart の P1 仕様を追記する | M5-05 | 入れ子サブグラフ・`direction`・サブグラフ端点・スタイル、エッジ ID・最小長・追加終端・複数 `linkStyle`、エンティティコード・Markdown・`accTitle` / `accDescr` を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M6-02 | Flowchart の P1 モデルとパーサーを実装する | M6-01 | サブグラフ木・方向・スタイル、エッジ ID・最小長・一般化した演算子、`linkStyle` 複数対象、サブグラフ端点、`accTitle` / `accDescr` を解析し、不正入力を明示エラーにする |
| [x] | M6-03 | 入れ子サブグラフの階層クラスタレイアウトを実装する（B-03） | M6-02 | 再帰的な超ノードレイアウト、LCA によるエッジ帰属、入れ子の `direction`、境界コネクタ、空サブグラフ処理を実装し、フラットな P0 の出力を変えない |
| [x] | M6-04 | Flowchart P1 の描画を実装する | M6-03 | サブグラフスタイル、エッジ ID スタイル、最小長の層制約、追加終端、Markdown の太字・斜体断片、エンティティコード、`<desc>` を含むアクセシビリティ出力を描画する |
| [x] | M6-05 | Flowchart P1 のテスト・スナップショット・ドキュメントを更新する | M6-04 | 正常系・異常系・入れ子包含・非重複・決定性のテスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M6-06 | v0.5.0 を確定してリリースする | M6-05 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-17）

- **仕様**: `docs/SYNTAX.md` §2・`docs/SPEC.md` §5.1・§7.2・§9 に P1 の構文、入れ子サブグラフ、ラベル、スタイル、`<desc>` を先に追記し、`docs/DECISIONS.md` に D-030（入れ子クラスタの再帰レイアウトと LCA 帰属）と D-031（演算子・ラベル・アクセシビリティの安全なサブセット）を記録した。
- **パーサー/モデル**: `FlowSubgraph` を親子・方向・クラス付きに拡張し、`FlowEdge` に ID と最小長を追加。エッジ演算子を「左端 `[<ox]`・線・右端 `[>ox]`」の文法に一般化し、エッジ ID、`linkStyle` の複数番号・ID、サブグラフ・エッジの `class` / `style` 解決、`accTitle` / `accDescr`（`{}` 複数行）、エンティティコードを含む文境界（`#...;` のセミコロンを区切りにしない）を実装した。
- **レイアウト/描画**: サブグラフ木を内容の有無で絞り、再帰的な超ノードレイアウトと LCA によるエッジ帰属、入れ子の有効方向（`direction` または継承）、ノード・サブグラフ双方への境界コネクタを実装（D-030）。`FlowRichLabel` と `EntityCodes` を追加し、Markdown の太字・斜体断片、折り返し、エンティティコード、`accTitle` / `accDescr` の `<title>` / `<desc>` 出力を実装した（D-031）。`LayeredLayout.LEdge` の最小長を層割り当てとダミーノード挿入に反映した。
- **テスト・確認**: `FlowchartP1ParserTest`（5 件）、`FlowchartP1LayoutTest`（5 件）、`FlowchartRenderingTest` の P1 正常系・異常系、`LayeredLayoutTest` の最小長テストを追加し、`flowchart-p1.svg` スナップショットを追加（計 10 件）。`verify` 成功（core 158 テスト、アダプター 6 テスト）。既存 9 スナップショットは不変。ギャラリーの `flowchart-p1.png` を目視確認し、`docs/PERFORMANCE.md` に Flowchart P1（render 5.15 ms、2 倍 PNG 88.4 ms、487×297）と jar サイズ（core 約 497 KiB）を追記した。
- **M6-06 完了**: バージョンを `0.5.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.5.0` は Maven Central への公開をスキップし（DECISIONS D-032）、タグ `0.5.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.6.0-SNAPSHOT`。

## M7 Mindmap（v0.6）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M7-01 | `mindmap` の仕様を追記する | M6-06 | インデント階層、6 図形、ラベル、左右ツリー配置、枝色・太さ、P1 の明示エラー、上限を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M7-02 | `mindmap` のモデルとパーサーを実装する | M7-01 | インデント木、図形・ID・引用符付きラベル、重複 ID・ルート・深さ・ノード数エラー、P1 構文の明示エラー、`DiagramType.MINDMAP` と検出・パイプラインを実装する |
| [x] | M7-03 | `mindmap` のレイアウトと描画を実装する | M7-02 | 6 図形の計測とパス、左右交互の整列ツリー、枝色とコントラスト文字色、深さ別エッジ太さ、3 次ベジェ曲線、不変条件を実装する |
| [x] | M7-04 | `mindmap` のテスト・スナップショット・ドキュメントを更新する | M7-03 | 正常系・異常系・不変条件・決定性・テーマ・CJK・上限テスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M7-05 | v0.6.0 を確定してリリースする | M7-04 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-17）

- **仕様**: `docs/SYNTAX.md` §9・`docs/SPEC.md` §5.9・§11.5 にインデント階層・6 図形・左右交互ツリー・枝色・深さ別太さ・上限・P1 エラーを先に追記し、`docs/DECISIONS.md` に D-033（左右交互の整列ツリーとインデント解釈の決定）を記録した。
- **パーサー/モデル**: `internal.mindmap` に `MindmapModel`・`MindmapNode`・`MindmapShape`・`MindmapParser` を追加。`DiagramType.MINDMAP`、`DiagramDetector`、`MermaidPipeline`、`Limits`（ノード 1,000・深さ 100）を配線した。タブ 4 文字換算のインデント、浅い祖先への付け替え、明示 ID 重複・空ラベル・未閉鎖・余分な文字・不正図形・複数ルートを検証し、Markdown 文字列・`::icon`・`:::` を明示エラーにした。
- **レイアウト/描画**: `MindmapLayout` で深さ別フォント、6 図形の寸法とパス、左右交互の副木配置（18 px 縦間隔・56 px 水平間隔）、ルートのテーマ色と枝の `pieColors` 循環、相対輝度による白／濃灰の文字色選択、子の深さ別 4 / 3 / 2 px の 3 次ベジェエッジを実装した。
- **テスト・確認**: `MindmapRenderingTest`（6 件）、`MindmapParserTest`（5 件）、`MindmapLayoutTest`（3 件）を追加し、`RenderingRobustnessTest` を 8 図種・48 並列描画・4 テーマへ、`PublicApiTest` を 8 図種へ、`Mermaid4jDiagramRendererTest` を 8 図種の生成・docx 統合へ更新した。`mindmap-basic.svg` を追加（計 11 件）。`verify` 成功（core 172 テスト、アダプター 6 テスト）。ギャラリーの `mindmap.png` を目視確認し、`docs/PERFORMANCE.md` に Mindmap（render 2.78 ms、2 倍 PNG 312.2 ms、1085×262）と jar サイズ（core 約 519 KiB）を追記した。
- **M7-05 完了**: バージョンを `0.6.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.6.0` は Maven Central への公開をスキップし（DECISIONS D-034）、タグ `0.6.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.7.0-SNAPSHOT`。

## M8 Journey（v0.7）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M8-01 | `journey` の仕様を追記する | M7-05 | セクション・タスク・1〜5 のスコア・アクター・5 点の代替表示・折り返しカード配置・上限・P1/P2 を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M8-02 | `journey` のモデルとパーサーを実装する | M8-01 | タイトル・セクション・タスク・スコア整数検証・アクター検証、`DiagramType.JOURNEY` と検出・パイプライン、上限を実装する |
| [x] | M8-03 | `journey` のレイアウトと描画を実装する | M8-02 | セクション帯、タスクカード 3 段、5 点スコア、折り返し行、不変条件を実装する |
| [x] | M8-04 | `journey` のテスト・スナップショット・ドキュメントを更新する | M8-03 | 正常系・異常系・不変条件・決定性・テーマ・CJK・上限テスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M8-05 | v0.7.0 を確定してリリースする | M8-04 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-17）

- **仕様**: `docs/SYNTAX.md` §10・`docs/SPEC.md` §5.10・§11.5 にセクション・タスク・1〜5 の整数スコア・アクター・5 点表示・折り返しカード配置・上限・P1/P2 を先に追記し、`docs/DECISIONS.md` に D-035（顔アイコンの代わりに 5 点のスコア表示と折り返しカード）を記録した。
- **パーサー/モデル**: `internal.journey` に `JourneyModel`・`JourneySection`・`JourneyTask`・`JourneyParser` を追加。`DiagramType.JOURNEY`、`DiagramDetector`、`MermaidPipeline`、`Limits`（タスク 500・セクション 100）を配線した。タイトル（`title` / `title:`、空指定でタイトルなし）、既定セクション、空セクション、スコア整数検証、アクター検証を実装した。
- **レイアウト/描画**: `JourneyLayout` でセクション帯、カード 3 段（タイトル・5 点スコア・アクター）、スコア色 5 種、幅 960 px での行折り返し、カード非重複と文書順配置を実装した。
- **テスト・確認**: `JourneyRenderingTest`（6 件）、`JourneyParserTest`（4 件）、`JourneyLayoutTest`（3 件）を追加し、`RenderingRobustnessTest` を 9 図種・54 並列描画・4 テーマへ、`PublicApiTest` を 9 図種へ、`Mermaid4jDiagramRendererTest` を 9 図種の生成・docx 統合へ更新した。`journey-basic.svg` を追加（計 12 件）。`verify` 成功（core 185 テスト、アダプター 6 テスト）。ギャラリーの `journey.png` を目視確認し、`docs/PERFORMANCE.md` に Journey（render 3.99 ms、2 倍 PNG 190.1 ms、876×336）と jar サイズ（core 約 534 KiB）を追記した。
- **M8-05 完了**: バージョンを `0.7.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.7.0` は Maven Central への公開をスキップし（DECISIONS D-036）、タグ `0.7.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.8.0-SNAPSHOT`。

## M9 GitGraph（v0.8）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M9-01 | `gitGraph` の仕様を追記する | M8-05 | コミット・属性・決定的 ID、ブランチ、チェックアウト、マージ、タグ、チェリーピック、3 方向、図形・色、上限、P1/P2 を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M9-02 | `gitGraph` のモデルとパーサーを実装する | M9-01 | ヘッダー向き、属性付きコミット／マージ、ブランチ・チェックアウト・チェリーピック、ID 一意性、参照・親検証、`DiagramType.GITGRAPH` と検出・パイプライン、上限を実装する |
| [x] | M9-03 | `gitGraph` のレイアウトと描画を実装する | M9-02 | LR / TB / BT のレーン配置、自動間隔、コミット図形・タグ・ID・ブランチラベル、親子エッジとチェリー破線、色とコントラスト、不変条件を実装する |
| [x] | M9-04 | `gitGraph` のテスト・スナップショット・ドキュメントを更新する | M9-03 | 正常系・異常系・不変条件・決定性・テーマ・CJK・上限テスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M9-05 | v0.8.0 を確定してリリースする | M9-04 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-17）

- **仕様**: `docs/SYNTAX.md` §11・`docs/SPEC.md` §5.11・§11.5 に `gitGraph` のヘッダー向き・コミット属性・決定的 ID・ブランチ・チェックアウト / スイッチ・マージ・チェリーピック・3 方向・図形・色・自動間隔・上限・P1/P2 を先に追記し、`docs/DECISIONS.md` に D-037（作成順の等間隔レーンと決定的なコミット ID）を記録した。
- **パーサー/モデル**: `internal.gitgraph` に `GitGraphModel`・`GitBranch`・`GitCommit`・`GitGraphOrientation`・`GitCommitType`・`GitGraphParser` を追加。`DiagramType.GITGRAPH`、`DiagramDetector`、`MermaidPipeline`、`Limits`（コミット 1,000・ブランチ 100）を配線した。ヘッダー向き（`LR` / `TB` / `BT`）、`commit` / `merge` の属性（`id` / `tag` / `type`）と重複・未知属性エラー、`branch` / `checkout` / `switch`、`branch order:` の未対応エラー、ブランチ名の引用符・エスケープ、ID 一意性と決定的な `C0`, `C1`…（衝突時 `_`）、`cherry-pick` の参照・マージコミットの `parent` 必須と実親検証を実装した。
- **レイアウト/描画**: `GitGraphLayout` で LR / TB / BT のレーン配置、ラベル・タグ・ブランチ名の最大寸法による自動間隔（LR のブランチラベル縦間隔を含む）、`NORMAL` 円・`REVERSE` X 印・`HIGHLIGHT` 矩形・マージ二重円・チェリーピック菱形、ブランチ色（`pieColors` 循環）と暗色枠線、相対輝度によるコントラスト文字色、タグ淡色背景、ID 背景、親子エッジ（同一レーン直線・またぐ 3 次ベジェ）とチェリー破線、背面エッジと不変条件を実装した。
- **テスト・確認**: `GitGraphRenderingTest`（9 件）、`GitGraphParserTest`（4 件）、`GitGraphLayoutTest`（4 件）を追加し、`RenderingRobustnessTest` を 10 図種・60 並列描画・4 テーマへ、`PublicApiTest` を 10 図種へ、`Mermaid4jDiagramRendererTest` を 10 図種の生成・docx 統合へ更新した。`gitgraph-basic.svg` を追加（計 13 件）。`verify` 成功（core 202 テスト、アダプター 6 テスト）。ギャラリーの `gitgraph.png` と TB / BT 出力を目視確認し、`docs/PERFORMANCE.md` に GitGraph（render 2.81 ms、2 倍 PNG 116.6 ms、644×192）と jar サイズ（core 約 558 KiB）を追記した。
- **M9-05 完了**: バージョンを `0.8.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.8.0` は Maven Central への公開をスキップし（DECISIONS D-038）、タグ `0.8.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.9.0-SNAPSHOT`。

## M10 Timeline（v0.9）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M10-01 | `timeline` の仕様を追記する | M9-05 | 期間・イベント・継続行・セクション・タイトル・折り返し・LR/TD・色分け・上限・P1/P2 を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M10-02 | `timeline` のモデルとパーサーを実装する | M10-01 | ヘッダー向き、title、section、期間行・継続行のイベント分割、既定セクション、空セクション、エラー検証、`DiagramType.TIMELINE` と検出・パイプライン、上限を実装する |
| [x] | M10-03 | `timeline` のレイアウトと描画を実装する | M10-02 | LR / TD の期間カード・イベントカード・セクション帯の配置、折り返し、色分けとコントラスト文字色、自動寸法、不変条件を実装する |
| [x] | M10-04 | `timeline` のテスト・スナップショット・ドキュメントを更新する | M10-03 | 正常系・異常系・不変条件・決定性・テーマ・CJK・上限テスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M10-05 | v0.9.0 を確定してリリースする | M10-04 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-17）

- **仕様**: `docs/SYNTAX.md` §12・`docs/SPEC.md` §5.12・§11.5 に期間・イベント・継続行・セクション・タイトル・折り返し・LR / TD・色分け・上限・P1/P2 を先に追記し、`docs/DECISIONS.md` に D-039（期間カードとイベントカードのグリッド配置と色分け）を記録した。
- **パーサー/モデル**: `internal.timeline` に `TimelineModel`・`TimelineSection`・`TimelinePeriod`・`TimelineEvent`・`TimelineDirection`・`TimelineParser` を追加。`DiagramType.TIMELINE`、`DiagramDetector`、`MermaidPipeline`、`Limits`（期間 500・イベント 1,000・セクション 100）を配線した。ヘッダー向き（`LR` / `TD`、既定 `LR`）、`title` / `title:`、`section`、期間行と継続行の `:` 区切り、既定セクション、空セクション、エラー検証を実装した。
- **レイアウト/描画**: `TimelineLayout` で LR / TD の期間カード・イベントカード・セクション帯、折り返し（期間 160 px・イベント 200 px・セクション名 240 px）、`pieColors` 循環によるセクション / 期間色分け、相対輝度 0.58 のコントラスト文字色、テーマ背景色との 14% 混色、非重複とキャンバス内包を実装した。
- **テスト・確認**: `TimelineRenderingTest`（7 件）、`TimelineParserTest`（5 件）、`TimelineLayoutTest`（5 件）を追加し、`RenderingRobustnessTest` を 11 図種・66 並列描画・4 テーマへ、`PublicApiTest` を 11 図種へ、`Mermaid4jDiagramRendererTest` を 11 図種の生成・docx 統合へ更新した。`timeline-basic.svg` を追加（計 14 件）。`verify` 成功（core 219 テスト、アダプター 6 テスト）。ギャラリーの `timeline.png` と TD 出力を目視確認し、`docs/PERFORMANCE.md` に Timeline（render 1.56 ms、2 倍 PNG 24.0 ms、364×231）と jar サイズ（core 約 578 KiB）を追記した。
- **M10-05 完了**: バージョンを `0.9.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.9.0` は Maven Central への公開をスキップし（DECISIONS D-040）、タグ `0.9.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.10.0-SNAPSHOT`。

## M11 QuadrantChart（v0.10）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M11-01 | `quadrantChart` の仕様を追記する | M10-05 | 軸ラベル・象限ラベル・データ点・直接スタイル・クラススタイル・0〜1 座標・ラベル位置・上限・P1/P2 を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M11-02 | `quadrantChart` のモデルとパーサーを実装する | M11-01 | ヘッダー、title、x-axis / y-axis（引用符・両側指定）、quadrant-1〜4、データ点の座標・クラス・直接スタイル、classDef、警告とエラー、`DiagramType.QUADRANTCHART` と検出・パイプライン、上限を実装する |
| [x] | M11-03 | `quadrantChart` のレイアウトと描画を実装する | M11-02 | 480 px 以上のプロット領域、4 象限の塗り・外枠・十字線、リサイズと折り返し、軸ラベル・象限ラベル・点と点ラベル、色とスタイル優先順位、不変条件を実装する |
| [x] | M11-04 | `quadrantChart` のテスト・スナップショット・ドキュメントを更新する | M11-03 | 正常系・異常系・不変条件・決定性・テーマ・CJK・上限テスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M11-05 | v0.10.0 を確定してリリースする | M11-04 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-17）

- **仕様**: `docs/SYNTAX.md` §13・`docs/SPEC.md` §5.13・§11.5 に象限チャートの軸・象限・データ点・直接／クラススタイル・0〜1 座標・ラベル配置・上限・P1/P2 を先に追記し、`docs/DECISIONS.md` に D-041（480 px 以上のプロット領域への線形写像とスタイル優先順位）を記録した。
- **パーサー/モデル**: `internal.quadrant` に `QuadrantModel`・`QuadrantText`・`QuadrantPoint`・`QuadrantPointStyle`・`QuadrantParser` を追加。`DiagramType.QUADRANTCHART`、`DiagramDetector`、`MermaidPipeline`、`Limits`（データ点 1,000・クラス定義 200）を配線した。ヘッダー、`title` / `title:`、`x-axis` / `y-axis`（引用符・エスケープ・引用符外の `-->`）、`quadrant-1`〜`4`、`classDef` とデータ点の座標・クラス・直接スタイル、`STYLE_UNSUPPORTED` / `REFERENCE_UNKNOWN` 警告を実装した。
- **レイアウト/描画**: `QuadrantLayout` で 480×480 px 以上のプロット領域と折り返しによる自動拡張、`pieColors` 0〜3 の 14% 混色による 4 象限、外枠・十字線、左余白付きの水平軸ラベル、象限ラベル、点の座標写像とデフォルト色・直接／クラススタイル優先順位、点ラベルの上下フォールバックとプロット内クランプ、非重複とキャンバス内包を実装した。
- **テスト・確認**: `QuadrantChartRenderingTest`（7 件）、`QuadrantParserTest`（5 件）、`QuadrantLayoutTest`（4 件）を追加し、`RenderingRobustnessTest` を 12 図種・72 並列描画・4 テーマへ、`PublicApiTest` を 12 図種へ、`Mermaid4jDiagramRendererTest` を 12 図種の生成・docx 統合へ更新した。`quadrant-basic.svg` を追加（計 15 件）。`verify` 成功（core 235 テスト、アダプター 6 テスト）。ギャラリーの `quadrant.png` を目視確認し、`docs/PERFORMANCE.md` に QuadrantChart（render 1.71 ms、2 倍 PNG 46.5 ms、584×579）と jar サイズ（core 約 599 KiB）を追記した。
- **M11-05 完了**: バージョンを `0.10.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.10.0` は Maven Central への公開をスキップし（DECISIONS D-042）、タグ `0.10.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.11.0-SNAPSHOT`。

## M12 RequirementDiagram（v0.11）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M12-01 | `requirementDiagram` の仕様を追記する | M11-05 | 要件 6 種別・必須 4 項目、要素の任意項目、7 種の関係と両方向表記、direction、上限、スタイル / Markdown の P1 エラー、カードと矢印・ラベルの配置を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M12-02 | `requirementDiagram` のモデルとパーサーを実装する | M12-01 | ヘッダー、direction、要件・要素ブロックと項目検証、引用符・エスケープ、名前一意性、関係の 2 形式と端点解決・自己関係エラー、スタイル / Markdown の P1 エラー、`DiagramType.REQUIREMENT` と検出・パイプライン、上限を実装する |
| [x] | M12-03 | `requirementDiagram` のレイアウトと描画を実装する | M12-02 | `LayeredLayout` による 4 方向配置、要件・要素カード、ポート分散、矢印付きエッジ、関係ラベルと衝突回避、不変条件を実装する |
| [x] | M12-04 | `requirementDiagram` のテスト・スナップショット・ドキュメントを更新する | M12-03 | 正常系・異常系・不変条件・決定性・テーマ・CJK・上限テスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M12-05 | v0.11.0 を確定してリリースする | M12-04 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-17）

- **仕様**: `docs/SYNTAX.md` §14・`docs/SPEC.md` §5.14・§11.5 に要件 6 種別・必須 4 項目、要素の任意項目、7 種の関係と両形式、direction、上限、スタイル / Markdown の P1 エラー、カード・矢印・ラベルの不変条件を先に追記し、`docs/DECISIONS.md` に D-043（`LayeredLayout` 再利用と要件・要素カード、スタイル / Markdown の P1 エラー）を記録した。
- **パーサー/モデル**: `internal.requirement` に `RequirementModel`・`RequirementNode`・`RequirementDef`・`ElementDef`・`RequirementKind`・`RequirementRisk`・`VerificationMethod`・`RequirementRelation`・`RequirementRelationKind`・`RequirementParser` を追加。`DiagramType.REQUIREMENT`、`DiagramDetector`、`MermaidPipeline`、`Limits`（ノード 1,000・関係 2,000）を配線した。方向 4 種、要件・要素ブロックの項目検証、引用符・エスケープ、名前一意性、関係の正方向・逆方向と端点解決、自己関係・スタイル・Markdown の明示エラーを実装した。
- **レイアウト/描画**: `RequirementLayout` で `LayeredLayout` による 4 方向配置、要件カード（種別・名前・必須 4 項目）と要素カード（`element`・名前・任意の `type` / `docref`、`pieColors` 0 番目の 14% 混色）、ポートの偶数分散、矢印付き実線エッジ、`LabelPlacement` による関係ラベルと不変条件を実装した。
- **テスト・確認**: `RequirementRenderingTest`（6 件）、`RequirementParserTest`（4 件）、`RequirementLayoutTest`（4 件）を追加し、`RenderingRobustnessTest` を 13 図種・78 並列描画・4 テーマへ、`PublicApiTest` を 13 図種へ、`Mermaid4jDiagramRendererTest` を 13 図種の生成・docx 統合へ更新した。`requirement-basic.svg` を追加（計 16 件）。`verify` 成功（core 249 テスト、アダプター 6 テスト）。ギャラリーの `requirement.png` を目視確認し、`docs/PERFORMANCE.md` に RequirementDiagram（render 3.39 ms、2 倍 PNG 45.7 ms、551×298）と jar サイズ（core 約 632 KiB）を追記した。
- **M12-05 完了**: バージョンを `0.11.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.11.0` は Maven Central への公開をスキップし（DECISIONS D-044）、タグ `0.11.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.12.0-SNAPSHOT`。

## M13 C4 図（v0.12）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M13-01 | C4 図の仕様を追記する | M12-05 | 5 ヘッダー、要素 20 種別、境界と入れ子、関係マクロと方向ヒント・`RelIndex`、タイトル、P1 エラー、グリッド配置・色・矢印・ラベルの不変条件を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M13-02 | C4 図のモデルとパーサーを実装する | M13-01 | 5 ヘッダー、title、マクロ呼び出しと引数（引用符・エスケープ・名前付き引数エラー）、要素 20 種別、境界ブロックと入れ子・深さ、関係 3 形式・端点検証・自己関係エラー、P1 マクロの明示エラー、`DiagramType.C4` と検出・パイプライン、上限を実装する |
| [x] | M13-03 | C4 図のレイアウトと描画を実装する | M13-02 | 宣言順の行折り返しグリッド、境界の再帰計測と内包、カテゴリ色・外部破線、矢印・`BiRel`・ラベル配置、不変条件を実装する |
| [x] | M13-04 | C4 図のテスト・スナップショット・ドキュメントを更新する | M13-03 | 正常系・異常系・不変条件・決定性・テーマ・CJK・上限テスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M13-05 | v0.12.0 を確定してリリースする | M13-04 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-17）

- **仕様**: `docs/SYNTAX.md` §15・`docs/SPEC.md` §5.15・§11.5 に 5 ヘッダー、要素 20 種、境界と入れ子、関係マクロと方向ヒント・`RelIndex`、タイトル、行折り返しグリッド、カードと境界の色・破線、矢印・ラベル、上限、P1 マクロ・名前付き引数の明示エラーを先に追記し、`docs/DECISIONS.md` に D-045（宣言順グリッドと境界の再帰計測、カード・境界の色、ラベル探索、P1 エラー）を記録した。
- **パーサー/モデル**: `internal.c4` に `C4DiagramKind`・`C4Category`・`C4ElementKind`・`C4BoundaryKind`・`C4Item`・`C4Element`・`C4Boundary`・`C4Relation`・`C4Model`・`C4Parser` を追加。`DiagramType.C4`、`DiagramDetector`、`MermaidPipeline`、`Limits`（要素 500・境界 100・関係 1,000・深さ 20）を配線した。ヘッダー 5 種、`title`、引用符・エスケープ・名前付き引数エラー、要素 20 種、境界ブロックの入れ子、関係 3 形式と端点検証・自己関係エラー、P1 マクロエラーを実装した。
- **レイアウト/描画**: `C4Layout` で宣言順の行折り返しグリッド（最大行幅 920 px・項目間 24 px・行間 32 px）、境界の再帰計測と内包・水平中央、カテゴリ色 18% 混色カードと `_Ext` 破線、境界の 6% / 10% 混色と破線 / 実線、相対位置からの辺選択と同一辺ポート等分、3 次ベジェと `BiRel` 両端矢印、ラベル探索とフォールバックを実装した。
- **テスト・確認**: `C4RenderingTest`（5 件）、`C4ParserTest`（4 件）、`C4LayoutTest`（4 件）を追加し、`RenderingRobustnessTest` を 14 図種・84 並列描画・4 テーマへ、`PublicApiTest` を 14 図種へ、`Mermaid4jDiagramRendererTest` を 14 図種の生成・docx 統合へ更新した。`c4-basic.svg` を追加（計 17 件）。`verify` 成功（core 262 テスト、アダプター 6 テスト）。`c4` の PNG を目視確認し、`docs/PERFORMANCE.md` に C4（render 1.63 ms、2 倍 PNG 30.9 ms、730×271）と jar サイズ（core 約 675 KiB）を追記した。
- **M13-05 完了**: バージョンを `0.12.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.12.0` は Maven Central への公開をスキップし（DECISIONS D-046）、タグ `0.12.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.13.0-SNAPSHOT`。

## M14 Sankey 図（v0.13）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M14-01 | Sankey 図の仕様を追記する | M13-05 | `sankey-beta` / `sankey` ヘッダー、CSV 3 列・引用符・空行、DAG と閉路・自己リンク、Front Matter タイトル、値の検証、層別レイアウト・比例リボン・ラベル・不変条件、上限、P1/P2 を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M14-02 | Sankey 図のモデルとパーサーを実装する | M14-01 | 2 ヘッダー、CSV 解析（引用符・カンマ・`""`・改行・空白）、ノード初出順とリンク宣言順、値検証、自己リンク・閉路エラー、`DiagramType.SANKEY` と検出・パイプライン、上限を実装する |
| [x] | M14-03 | Sankey 図のレイアウトと描画を実装する | M14-02 | DAG の層化、比例スケールと層内配置、ノード・ラベル・リボンの色と形状、重なりの回避、不変条件を実装する |
| [x] | M14-04 | Sankey 図のテスト・スナップショット・ドキュメントを更新する | M14-03 | 正常系・異常系・不変条件・決定性・テーマ・CJK・上限テスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M14-05 | v0.13.0 を確定してリリースする | M14-04 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-17）

- **仕様**: `docs/SYNTAX.md` §16・`docs/SPEC.md` §5.16・§11.5 に `sankey-beta` / `sankey` ヘッダー、3 列 CSV と引用符・改行、DAG と自己リンク・閉路、Front Matter タイトル、値の検証、層別レイアウト、比例スケール、リボンとラベルの色・形状、上限、未知設定警告を先に追記し、`docs/DECISIONS.md` に D-047 を記録した。
- **パーサー/モデル**: `internal.sankey` に `SankeyNode`・`SankeyLink`・`SankeyModel`・`SankeyParser` を追加。`DiagramType.SANKEY`、`DiagramDetector`、`MermaidPipeline`、`Limits`（ノード 1,000・リンク 5,000）を配線した。CSV の引用符・`""`・複数行フィールド・空行、初出順ノード、宣言順リンク、正の有限数検証、自己リンク・閉路エラーを実装した。
- **レイアウト/描画**: `SankeyLayout` で最長経路層、最大層合計を 360 px とする比例スケール、footprint と層内 12 px 間隔、層 0 左・その他右のラベル、`pieColors` ノードと始点色 35% の 3 次ベジェリボン、値を含むラベル背景を実装した。
- **テスト・確認**: `SankeyRenderingTest`（4 件）、`SankeyParserTest`（4 件）、`SankeyLayoutTest`（4 件）を追加し、`RenderingRobustnessTest` を 15 図種・90 並列描画・4 テーマへ、`PublicApiTest` を 15 図種へ、`Mermaid4jDiagramRendererTest` を 15 図種の生成・docx 統合へ更新した。`sankey-basic.svg` を追加（計 18 件）。`verify` 成功（core 274 テスト、アダプター 6 テスト）。`sankey` の PNG を目視確認し、`docs/PERFORMANCE.md` に Sankey（render 1.05 ms、2 倍 PNG 35.3 ms、521×441）と jar サイズ（core 約 694 KiB）を追記した。
- **M14-05 完了**: バージョンを `0.13.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.13.0` は Maven Central への公開をスキップし（DECISIONS D-048）、タグ `0.13.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.14.0-SNAPSHOT`。

## M15 XY Chart（v0.14）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M15-01 | XY Chart の仕様を追記する | M14-05 | `xychart` / `xychart-beta`、向き、title、カテゴリ・数値 x 軸、y 軸範囲と自動範囲、bar / line と系列名、凡例、点ラベルの P1 エラー、未知設定警告、560×320 プロット・5 等分目盛り・色・ラベル間引き・不変条件、上限を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M15-02 | XY Chart のモデルとパーサーを実装する | M15-01 | 2 ヘッダーと向き、引用符付き／裸のテキスト、title、x-axis（カテゴリ・数値・自動）、y-axis（タイトル・範囲・自動）、bar / line と系列名・値検証・個数一致、点ラベルの P1 エラー、`DiagramType.XYCHART` と検出・パイプライン、上限を実装する |
| [x] | M15-03 | XY Chart のレイアウトと描画を実装する | M15-02 | 縦横 2 方向のプロット領域、5 等分目盛りとグリッド・軸線、数値／カテゴリ写像、棒と折れ線、カテゴリラベルの間引き・折り返し、凡例、不変条件を実装する |
| [x] | M15-04 | XY Chart のテスト・スナップショット・ドキュメントを更新する | M15-03 | 正常系・異常系・不変条件・決定性・テーマ・CJK・上限テスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M15-05 | v0.14.0 を確定してリリースする | M15-04 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-18）

- **仕様**: `docs/SYNTAX.md` §17・`docs/SPEC.md` §5.17・§11.5 に `xychart` / `xychart-beta`、向き、title、カテゴリ・数値 x 軸、y 軸範囲と自動範囲、bar / line と系列名、凡例、点ラベルの P1 エラー、未知設定警告、560×320 プロット・5 等分目盛り・ラベル間引き・不変条件、上限を先に追記し、`docs/DECISIONS.md` に D-049 を記録した。
- **パーサー/モデル**: `internal.xychart` に `XychartText`・`XychartPlotKind`・`XychartPlot`・`XychartModel`・`XychartParser` を追加。`DiagramType.XYCHART`、`DiagramDetector`、`MermaidPipeline`、`Limits`（カテゴリ 1,000・系列 100・データ点数合計 10,000）を配線した。引用符付き／裸のテキスト、カテゴリ・数値・自動 x 軸、y 軸のタイトル・範囲・自動範囲、bar / line、系列名、値検証、個数一致、点ラベルの P1 エラーを実装した。
- **レイアウト/描画**: `XychartLayout` で縦横 2 方向の 560×320 プロット、5 等分目盛りとグリッド、軸線と目盛り、数値／カテゴリ写像、ゼロ基準の棒グループ、折れ線、カテゴリラベルの間引きと折り返し、`pieColors` のプロット色、560 px 幅で折り返す凡例を実装した。
- **テスト・確認**: `XychartRenderingTest`（4 件）、`XychartParserTest`（4 件）、`XychartLayoutTest`（5 件）を追加し、`RenderingRobustnessTest` を 16 図種・96 並列描画・4 テーマへ、`PublicApiTest` を 16 図種へ、`Mermaid4jDiagramRendererTest` を 16 図種の生成・docx 統合へ更新した。`xychart-basic.svg` を追加（計 19 件）。`verify` 成功（core 287 テスト、アダプター 6 テスト）。縦向き・横向きの `xychart` PNG を目視確認し、`docs/PERFORMANCE.md` に XY Chart（render 1.00 ms、2 倍 PNG 34.5 ms、625×498）と jar サイズ（core 約 722 KiB）を追記した。
- **M15-05 完了**: バージョンを `0.14.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.14.0` は Maven Central への公開をスキップし（DECISIONS D-050）、タグ `0.14.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.15.0-SNAPSHOT`。

## M16 Radar 図（v0.15）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M16-01 | Radar 図の仕様を追記する | M15-05 | `radar` / `radar-beta`、title、axis、curve（位置指定・key-value）、showLegend / min / max / graticule / ticks、グリッド・軸・曲線・凡例・不変条件、上限、未知設定警告を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M16-02 | Radar 図のモデルとパーサーを実装する | M16-01 | 2 ヘッダー、title、複数 axis と ID 一意性、複数 curve の位置指定・key-value 解決と個数一致、オプション、`DiagramType.RADAR` と検出・パイプライン、上限を実装する |
| [x] | M16-03 | Radar 図のレイアウトと描画を実装する | M16-02 | 半径 150 px の円形プロット、円／多角形グリッド、軸線、軸ラベル位置、値クランプと閉曲線、`pieColors` 循環、凡例、不変条件を実装する |
| [x] | M16-04 | Radar 図のテスト・スナップショット・ドキュメントを更新する | M16-03 | 正常系・異常系・不変条件・決定性・テーマ・CJK・上限テスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M16-05 | v0.15.0 を確定してリリースする | M16-04 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-18）

- **仕様**: `docs/SYNTAX.md` §18・`docs/SPEC.md` §5.18・§11.5 に `radar` / `radar-beta`、axis、curve（位置指定・key-value）、showLegend / min / max / graticule / ticks、グリッド・軸・曲線・凡例・不変条件、上限、未知設定警告を先に追記し、`docs/DECISIONS.md` に D-051 を記録した。
- **パーサー/モデル**: `internal.radar` に `RadarText`・`RadarAxis`・`RadarCurve`・`RadarGraticule`・`RadarModel`・`RadarParser` を追加。`DiagramType.RADAR`、`DiagramDetector`、`MermaidPipeline`、`Limits`（軸 100・曲線 100・目盛り 50）を配線した。複数 axis と ID 一意性、curve の位置指定・key-value 解決、オプション検証を実装した。
- **レイアウト/描画**: `RadarLayout` で半径 150 px の円形プロット、同心円／正多角形グリッド、軸線、クランプした値に比例する閉曲線、`pieColors` の塗り 0.18・枠線 2 px、軸ラベル配置、420 px 折り返しの凡例を実装した。
- **テスト・確認**: `RadarRenderingTest`（4 件）、`RadarParserTest`（3 件）、`RadarLayoutTest`（4 件）を追加し、`RenderingRobustnessTest` を 17 図種・102 並列描画・4 テーマへ、`PublicApiTest` を 17 図種へ、`Mermaid4jDiagramRendererTest` を 17 図種の生成・docx 統合へ更新した。`radar-basic.svg` を追加（計 20 件）。`verify` 成功（core 298 テスト、アダプター 6 テスト）。`radar` の PNG を目視確認し、`docs/PERFORMANCE.md` に Radar（render 1.05 ms、2 倍 PNG 33.3 ms、454×484）と jar サイズ（core 約 746 KiB）を追記した。

## M17 Treemap 図（v0.15）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M17-01 | Treemap 図の仕様を追記する | M16-04 | `treemap` / `treemap-beta`、引用符付きラベル、セクションと葉、インデント階層、スクワリファイド配置と入れ子、色・ラベル、P1 スタイルエラー、未知設定警告、上限、不変条件を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M17-02 | Treemap 図のモデルとパーサーを実装する | M17-01 | 2 ヘッダー、引用符・エスケープ、インデント階層と親子検証、セクション／葉の検証、値検証、`:::` / `classDef` / `style` の P1 エラー、`DiagramType.TREEMAP` と検出・パイプライン、上限を実装する |
| [x] | M17-03 | Treemap 図のレイアウトと描画を実装する | M17-02 | 640×420 のスクワリファイド配置、セクションのヘッダーと再帰タイリング、色分け、収まるラベル・値だけの描画、不変条件を実装する |
| [x] | M17-04 | Treemap 図のテスト・スナップショット・ドキュメントを更新する | M17-03 | 正常系・異常系・不変条件・決定性・テーマ・CJK・上限テスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |

### 進捗メモ（2026-12-18）

- **仕様**: `docs/SYNTAX.md` §19・`docs/SPEC.md` §5.19・§11.5 に `treemap` / `treemap-beta`、引用符付きラベル、セクションと葉、インデント階層、スクワリファイド配置と入れ子、色・ラベル、P1 スタイルエラー、未知設定警告、上限、不変条件を追記し、`docs/DECISIONS.md` に D-052 を記録した。
- **パーサー/モデル**: `internal.treemap` に `TreemapNode`・`TreemapModel`・`TreemapParser` を追加。`DiagramType.TREEMAP`、`DiagramDetector`、`MermaidPipeline`、`Limits`（ノード 1,000・深さ 20）を配線した。引用符・エスケープ、インデント階層、セクション／葉の検証、値検証、スタイル P1 エラーを実装した。
- **レイアウト/描画**: `TreemapLayout` で 640×420 のスクワリファイド配置、セクションのヘッダーと再帰タイリング、トップレベルごとの `pieColors` 配色、深さ別の葉の混色、収まるラベル・値だけの描画、`Group.identified` の入れ子を実装した。
- **テスト・確認**: `TreemapRenderingTest`（4 件）、`TreemapParserTest`（3 件）、`TreemapLayoutTest`（4 件）を追加し、`RenderingRobustnessTest` を 18 図種・108 並列描画・4 テーマへ、`PublicApiTest` を 18 図種へ、`Mermaid4jDiagramRendererTest` を 18 図種の生成・docx 統合へ更新した。`treemap-basic.svg` を追加（計 21 件）。`verify` 成功（core 309 テスト、アダプター 6 テスト）。`treemap` の PNG を目視確認し、`docs/PERFORMANCE.md` に Treemap（render 1.34 ms、2 倍 PNG 36.9 ms、672×489）と jar サイズ（core 約 763 KiB）を追記した。
- **M16-05 完了**: バージョンを `0.15.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.15.0` は Radar 図と Treemap 図を含み、Maven Central への公開をスキップし（DECISIONS D-053）、タグ `0.15.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.16.0-SNAPSHOT`。

## M18 Block 図（v0.16）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M18-01 | Block 図の仕様を追記する | M16-05 | `block` / `block-beta`、columns、葉 12 形状・幅・space、複合ブロックと入れ子、リンク 3 形式、P1 スタイルエラー、グリッド計測・形状・色・矢印・ラベルの不変条件、上限を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M18-02 | Block 図のモデルとパーサーを実装する | M18-01 | 2 ヘッダー、columns、葉・space のトークン解析と形状・幅、複合ブロックの開始・終了と ID 一意性・深さ、リンク 3 形式と端点解決、P1 スタイル・ブロック矢印・未対応形状エラー、`DiagramType.BLOCK` と検出・パイプライン、上限を実装する |
| [x] | M18-03 | Block 図のレイアウトと描画を実装する | M18-02 | スコープごとのグリッド計測と行折り返し、複合ブロックの再帰配置とヘッダー、12 形状の描画と色、辺選択・ポート分散・ベジェ・矢印・リンク先ラベル、不変条件を実装する |
| [x] | M18-04 | Block 図のテスト・スナップショット・ドキュメントを更新する | M18-03 | 正常系・異常系・不変条件・決定性・テーマ・CJK・上限テスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M18-05 | v0.16.0 を確定してリリースする | M18-04 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-18、Block 図）

- **仕様**: `docs/SYNTAX.md` §20・`docs/SPEC.md` §5.20・§11.5 に `block` / `block-beta`、columns、葉 12 形状・幅・space、複合ブロックの入れ子、リンク 3 形式、P1 スタイル・ブロック矢印・台形エラー、グリッド計測・形状・色・矢印・ラベルの不変条件、上限を追記し、`docs/DECISIONS.md` に D-054 を記録した。
- **パーサー/モデル**: `internal.block` に `BlockShape`・`BlockItem`・`BlockLink`・`BlockModel`・`BlockParser` を追加。`DiagramType.BLOCK`、`DiagramDetector`、`MermaidPipeline`、`Limits`（ブロック 1,000・リンク 2,000・深さ 20・列数 100）を配線した。2 ヘッダー、columns（最後の指定を採用）、12 形状・幅・space、複合ブロックのスタック管理と ID 一意性、矢印・線・ラベル付き矢印と前方参照を含む端点解決、P1 スタイル・ブロック矢印・台形エラーを実装した。
- **レイアウト/描画**: `BlockShapes` と `BlockLayout` で、スコープごとの列幅・行折り返し・space 消費、複合ブロックの再帰配置・角丸コンテナ・太字ヘッダー、12 形状とテーマ色、相対位置による辺選択・同一辺のポート等分・外向き 24 px スタブの 3 次ベジェ・9 px 短縮の三角形矢印、ブロックと既存ラベルを避けるリンクラベルを実装した。
- **テスト・確認**: `BlockRenderingTest`（4 件）、`BlockParserTest`（3 件）、`BlockLayoutTest`（4 件）を追加し、`RenderingRobustnessTest` を 19 図種・114 並列描画・4 テーマへ、`PublicApiTest` を 19 図種へ、`Mermaid4jDiagramRendererTest` を 19 図種の生成・docx 統合へ更新した。`block-basic.svg` を追加（計 22 件）。`verify` 成功（core 320 テスト、アダプター 6 テスト）。`docs/PERFORMANCE.md` に Block（render 1.62 ms、2 倍 PNG 21.4 ms、436×246）と jar サイズ（core 約 809 KiB）を追記した。
- **M18-05 完了**: バージョンを `0.16.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.16.0` は Block 図を含み、Maven Central への公開をスキップし（DECISIONS D-055）、タグ `0.16.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.17.0-SNAPSHOT`。

## M19 Architecture 図（v0.17）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M19-01 | Architecture 図の仕様を追記する | M18-05 | `architecture` / `architecture-beta`、group / service / junction、アイコン 5 種、`in` の入れ子、辺 4 形式・辺の向き・`{group}`、P1 エラー、階層スコープ配置・形状・色・辺・ポート・矢印・不変条件、上限を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M19-02 | Architecture 図のモデルとパーサーを実装する | M19-01 | 2 ヘッダー、group / service / junction と任意アイコン・タイトル・`in` 親、ID 一意性・宣言順参照・深さ、辺の始点終点・辺の向き・矢印 4 形式・`{group}`、P1 align / スタイルエラー、`DiagramType.ARCHITECTURE` と検出・パイプライン、上限を実装する |
| [x] | M19-03 | Architecture 図のレイアウトと描画を実装する | M19-02 | 階層ごとのスコープ計測・BFS 層と棚詰め、グループの再帰配置とヘッダー、5 種の組み込みアイコン、辺のポート等分・ジャンクション固定ポート・3 次ベジェ・両端矢印、不変条件を実装する |
| [x] | M19-04 | Architecture 図のテスト・スナップショット・ドキュメントを更新する | M19-03 | 正常系・異常系・不変条件・決定性・テーマ・CJK・上限テスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M19-05 | v0.17.0 を確定してリリースする | M19-04 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-18、Architecture 図）

- **仕様**: `docs/SYNTAX.md` §21・`docs/SPEC.md` §5.21・§11.5 に `architecture` / `architecture-beta`、group / service / junction、アイコン 5 種、`in` の入れ子、`T/B/L/R` 辺・矢印 4 形式・`{group}`、P1 エラー、スコープ配置・形状・色・辺・ポート・矢印・不変条件、上限を追記し、`docs/DECISIONS.md` に D-056 を記録した。
- **パーサー/モデル**: `internal.architecture` に `ArchitectureIcon`・`ArchitectureSide`・`ArchitectureGroup`・`ArchitectureNode`・`ArchitectureEdge`・`ArchitectureModel`・`ArchitectureParser` を追加。`DiagramType.ARCHITECTURE`、`DiagramDetector`、`MermaidPipeline`、`Limits`（グループ 200・ノード 1,000・辺 2,000・深さ 20）を配線した。任意アイコン・タイトル、`in` 親の宣言順参照、辺の 4 形式・`{group}`、P1 の `align` / スタイルエラー、空図エラーを実装した。
- **レイアウト/描画**: `ArchitectureLayout` で階層ごとの自然サイズ計測、同一スコープ辺からの連結成分・BFS 層・縦積み・棚詰め、グループの再帰配置とヘッダー、5 種のベクターアイコン、サービスカード・ジャンクション、同一辺のポート等分・ジャンクション円周固定ポート・外向き 24 px スタブの 3 次ベジェ・両端矢印と 9 px 経路短縮を実装した。
- **テスト・確認**: `ArchitectureRenderingTest`（4 件）、`ArchitectureParserTest`（3 件）、`ArchitectureLayoutTest`（4 件）を追加し、`RenderingRobustnessTest` を 20 図種・120 並列描画・4 テーマへ、`PublicApiTest` を 20 図種へ、`Mermaid4jDiagramRendererTest` を 20 図種の生成・docx 統合へ更新した。`architecture-basic.svg` を追加（計 23 件）。`verify` 成功（core 331 テスト、アダプター 6 テスト）。Gallery で `architecture` の生成を確認し、`docs/PERFORMANCE.md` に Architecture（render 1.66 ms、2 倍 PNG 33.2 ms、952×297）と jar サイズ（core 約 849 KiB）を追記した。
- **M19-05 完了**: バージョンを `0.17.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.17.0` は Architecture 図を含み、Maven Central への公開をスキップし（DECISIONS D-057）、タグ `0.17.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.18.0-SNAPSHOT`。

## M20 Packet 図（v0.18）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M20-01 | Packet 図の仕様を追記する | M19-05 | `packet` / `packet-beta`、`title`、範囲・単一ビット・`+COUNT`、非重複・単調増加、固定 32 ビット行グリッド、ビット番号、行分割セグメント、ラベル収容規則、P1 エラー、未知設定警告、上限を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M20-02 | Packet 図のモデルとパーサーを実装する | M20-01 | 2 ヘッダー、行中 `%%` コメント、タイトル（引用符・裸・最終優先）、範囲・単一ビット・`+COUNT` と必須引用符ラベル、単調増加・非重複・隙間、P1 エラー、`DiagramType.PACKET` と検出・パイプライン、上限を実装する |
| [x] | M20-03 | Packet 図のレイアウトと描画を実装する | M20-02 | 32 ビット行グリッド、32 列のビット番号、行境界でのセグメント分割、`pieColors` 循環、1 回正規化・セグメント折り返し・収容時のみ描画するラベル、不変条件を実装する |
| [x] | M20-04 | Packet 図のテスト・スナップショット・ドキュメントを更新する | M20-03 | 正常系・異常系・不変条件・決定性・テーマ・CJK・上限テスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M20-05 | v0.18.0 を確定してリリースする | M20-04 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-18、Packet 図）

- **仕様**: `docs/SYNTAX.md` §22・`docs/SPEC.md` §5.22・§11.5 に `packet` / `packet-beta`、`title`、範囲・単一ビット・`+COUNT`、単調増加・非重複・隙間、固定 32 ビット行グリッド、ビット番号、行分割セグメント、ラベル収容規則、P1 エラー、未知設定警告、上限を追記し、`docs/DECISIONS.md` に D-058 を記録した。
- **パーサー/モデル**: `internal.packet` に `PacketField`・`PacketModel`・`PacketParser` を追加。`DiagramType.PACKET`、`DiagramDetector`、`MermaidPipeline`、`Limits`（フィールド 1,000・ビット数 4,096）を配線した。行中 `%%` コメント、タイトル、3 形式のビット指定、必須引用符ラベルとエスケープ、P1 エラー、空図・上限エラーを実装した。
- **レイアウト/描画**: `PacketLayout` で 32 ビット行グリッド、32 列のビット番号、行境界でのセグメント分割、`pieColors` 循環（塗り 0.25・枠線 1.2 px）、フィールドごとに 1 回の正規化とセグメント幅での折り返し、収容時のみ描くラベルを実装した。
- **テスト・確認**: `PacketRenderingTest`（4 件）、`PacketParserTest`（3 件）、`PacketLayoutTest`（4 件）を追加し、`RenderingRobustnessTest` を 21 図種・126 並列描画・4 テーマへ、`PublicApiTest` を 21 図種へ、`Mermaid4jDiagramRendererTest` を 21 図種の生成・docx 統合へ更新した。`packet-basic.svg` を追加（計 24 件）。`verify` 成功（core 342 テスト、アダプター 6 テスト）。Gallery で `packet` の生成を確認し、`docs/PERFORMANCE.md` に Packet（render 2.68 ms、2 倍 PNG 30.3 ms、1051×205）と jar サイズ（core 約 861 KiB）を追記した。
- **M20-05 完了**: バージョンを `0.18.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.18.0` は Packet 図を含み、Maven Central への公開をスキップし（DECISIONS D-059）、タグ `0.18.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.19.0-SNAPSHOT`。

## M21 Kanban 図（v0.19）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M21-01 | Kanban 図の仕様を追記する | M20-05 | `kanban` / `kanban-beta`、2 階層インデント、列・タスク形式、任意 ID、メタデータ 3 キーと priority 正規化、P1 エラー、未知設定警告、固定幅ボード・カード・ラベル収容・不変条件、上限を SPEC / SYNTAX / DECISIONS に定義する |
| [x] | M21-02 | Kanban 図のモデルとパーサーを実装する | M21-01 | 2 ヘッダー、行中 `%%` コメント、列・タスクのインデント階層、列 3 形式・タスク 2 形式、メタデータ解析と priority 検証、ID 重複許容、P1 エラー、`DiagramType.KANBAN` と検出・パイプライン、上限を実装する |
| [x] | M21-03 | Kanban 図のレイアウトと描画を実装する | M21-02 | 固定列幅 280 px・列間 24 px、列コンテナ・タイトル・区切り線、タスクカードの説明・メタデータ折り返し、ラベル収容・非重複・内包の不変条件を実装する |
| [x] | M21-04 | Kanban 図のテスト・スナップショット・ドキュメントを更新する | M21-03 | 正常系・異常系・不変条件・決定性・テーマ・CJK・上限テスト、スナップショット、ギャラリー、性能・サイズ、README / CHANGELOG / ARCHITECTURE / PERFORMANCE を更新し `verify` が通る |
| [x] | M21-05 | v0.19.0 を確定してリリースする | M21-04 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-18、Kanban 図）

- **仕様**: `docs/SYNTAX.md` §23・`docs/SPEC.md` §5.23・§11.5 に `kanban` / `kanban-beta`、2 階層インデント、列 3 形式・タスク 2 形式、任意 ID、メタデータ 3 キーと priority 正規化、P1 エラー、固定幅ボード・カード・ラベル収容・不変条件、上限を追記し、`docs/DECISIONS.md` に D-060 を記録した。
- **パーサー/モデル**: `internal.kanban` に `KanbanMetadata`・`KanbanTask`・`KanbanColumn`・`KanbanModel`・`KanbanParser` を追加。`DiagramType.KANBAN`、`DiagramDetector`、`MermaidPipeline`、`Limits`（列 100・タスク 1,000）を配線した。列・タスクのインデント階層、行中 `%%` コメント、引用符・エスケープ付きメタデータ、priority 正規化、重複 ID 許容、P1 エラーを実装した。
- **レイアウト/描画**: `KanbanLayout` で固定列幅 280 px・列間 24 px、最大列高揃え、列コンテナ・太字タイトル・区切り線、説明と `key: value` メタデータの折り返しカード、非重複・内包の不変条件を実装した。
- **テスト・確認**: `KanbanRenderingTest`（4 件）、`KanbanParserTest`（3 件）、`KanbanLayoutTest`（4 件）を追加し、`RenderingRobustnessTest` を 22 図種・132 並列描画・4 テーマへ、`PublicApiTest` を 22 図種へ、`Mermaid4jDiagramRendererTest` を 22 図種の生成・docx 統合へ更新した。`kanban-basic.svg` を追加（計 25 件）。`verify` 成功（core 353 テスト、アダプター 6 テスト）。Gallery で `kanban` の生成を確認し、`docs/PERFORMANCE.md` に Kanban（render 2.23 ms、2 倍 PNG 36.8 ms、920×288）と jar サイズ（core 約 878 KiB）を追記した。
- **M21-05 完了**: バージョンを `0.19.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.19.0` は Kanban 図を含み、Maven Central への公開をスキップし（DECISIONS D-061）、タグ `0.19.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.20.0-SNAPSHOT`。

## M22 CLI（v0.20）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M22-01 | CLI の仕様を追記する | M21-05 | `mermaid4j-cli` の引数、入出力、オプション、終了コード、警告出力、picocli を使わない方針、テスト方針を SPEC / ARCHITECTURE / DECISIONS に定義する |
| [x] | M22-02 | CLI モジュールとコマンドを実装する | M22-01 | 親 POM に `mermaid4j-cli` を追加し、core のみに依存させ、`Main`・引数解析・SVG / PNG 変換・オプション検証・警告・エラー出力・終了コード・jar の `Main-Class` を実装する |
| [x] | M22-03 | CLI のテスト・ドキュメントを更新する | M22-02 | 正常系・オプション・エラー・警告・終了コード・PNG 倍率のテストを追加し、README / CHANGELOG / SPEC / ARCHITECTURE / PLAN / PERFORMANCE / TODO を更新して `verify` が通る |
| [x] | M22-04 | v0.20.0 を確定してリリースする | M22-03 | バージョン・タグ・GitHub Release を確定する（Maven Central 公開の要否はユーザーの指示に従う） |

### 進捗メモ（2026-12-18、CLI）

- **仕様**: `docs/SPEC.md` §15・§11.2・§13.1 に `mermaid4j-cli` のコマンド形式、オプション、終了コード、警告・エラー出力、制限を追記し、`docs/ARCHITECTURE.md` §1・§11・§14 にモジュール構成と処理フローを追記し、`docs/DECISIONS.md` に D-062 を記録した。
- **実装**: 親 POM に `mermaid4j-cli` を追加。`Main`（公開エントリーポイント）、`CliArguments`（picocli を使わない自前の引数解析・検証）、`Cli`（描画・ファイル入出力・警告・エラー・終了コード）、`maven-jar-plugin` の `Main-Class` / `Automatic-Module-Name` を実装した。コマンドは `mermaid4j <input.mmd> -o <output.svg|output.png>` で、`--theme` / `--font-family` / `--font-size` / `--background` / `--scale` / `--help` / `--version` に対応する。リポジトリ直下に Windows 用ランチャー `mermaid4j.bat` を追加し、`mermaid4j-cli\target` / `mermaid4j-core\target` のビルド済み jar を自動検出して `Main` を起動する（jar がない場合はビルドコマンドを表示して終了コード 1）。
- **テスト・確認**: `CliTest`（10 件）を追加し、SVG / PNG 変換、PNG 倍率、オプションの反映、警告の標準エラー出力、構文エラー・未対応図種、I/O 失敗、利用法エラー、ヘルプ・バージョン表示、終了コード 0 / 1 / 2 を一時ディレクトリで検証した。`verify` 成功（core 353 テスト、アダプター 6 テスト、CLI 10 テスト）。`docs/PERFORMANCE.md` に CLI の jar サイズとテスト数を追記した。
- **M22-04 完了**: バージョンを `0.20.0` に確定し、README / SPEC / SYNTAX / ARCHITECTURE / PERFORMANCE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.20.0` は CLI モジュール `mermaid4j-cli` と Architecture 図のローカル Iconify JSON アイコンパック・枠なし拡大表示・フォールバックを含み、Maven Central への公開をスキップし（DECISIONS D-068）、タグ `0.20.0` と GitHub Release で確定した。Maven Central の最新公開版は `0.2.0` のまま。次の開発版は `0.21.0-SNAPSHOT`。

## v0.21.0 リリース（2026-12-18）

- **機能**: バックログの B-15（D-069〜D-071: `redux` / `redux-dark`、`wrappingWidth` API、`base` テーマと `themeVariables` の安全な色サブセット）と B-22（D-072: 決定的な `handDrawn` ルック、`flowchart` / `class` / `state` / `er` / `sequence`）を実装した。
- **テスト**: `verify` 成功（core 392 テスト、アダプター 6 テスト、CLI 15 テスト）。ゴールデン SVG は既存 25 件を維持し、`flowchart-handdrawn` / `sequence-handdrawn` の 2 件を追加した。
- **リリース**: バージョンを `0.21.0` に確定し、Maven Central（Sonatype Central Portal）へ `mermaid4j-parent` / `mermaid4j-core` / `mermaid4j-md2doc4j` / `mermaid4j-cli` を公開した（D-073、deployment `457340c6-d84b-4e53-a4d4-51204a47a2af`、2026-12-18）。`repo.maven.apache.org` で各 0.21.0 成果物を確認し、空のローカルリポジトリから 4 成果物を取得して core の SVG / PNG 描画、md2doc4j アダプターの PNG / SVG 描画、CLI の `Main` による SVG 変換をスモークテストした。タグ `0.21.0` と GitHub Release を作成し、次の開発版を `0.22.0-SNAPSHOT` とする。

## M23 ASCII テキスト出力・セキュリティ修正（v0.22）

| 完了 | ID | タスク | 依存 | 完了条件 |
|---|---|---|---|---|
| [x] | M23-01 | ASCII テキスト出力の仕様を追記する | M22-04 | `MermaidRenderer.renderAscii`、`AsciiDiagram`、`AsciiOptions`、`AsciiCharset`、対象図種、文字セット、表示幅、各図種の出力規則と制限、CLI の `.txt` / `-o -` / `--charset` を SPEC / ARCHITECTURE / DECISIONS に定義する |
| [x] | M23-02 | 文字グリッド基盤と公開 API・CLI を実装する | M23-01 | `DisplayWidth`、`TextCanvas`、`AsciiCharset`、`AsciiOptions`、`AsciiDiagram`、`renderAscii`、ASCII 用パイプライン、CLI の `.txt` / `-o -` / `--charset` と描画専用オプションの利用法エラーを実装する |
| [x] | M23-03 | `sequenceDiagram` と `flowchart` の ASCII レイアウト・テスト・ドキュメントを更新する | M23-02 | 両図種の ASCII レイアウト、単体・機能・ゴールデンテキスト・CLI テスト、README / CHANGELOG / ARCHITECTURE / SPEC / TODO を更新し `verify` が通る |
| [x] | M23-04 | v0.22.0 を確定し Maven Central へ公開する | M23-03 | バージョン・タグ・Maven Central・GitHub Release を確定する（D-076） |

### 進捗メモ（2026-12-18、ASCII テキスト出力）

- **仕様**: `docs/SPEC.md` §3.1・§3.2・§3.4・§8.3・§11.4・§11.5・§12.1・§13.1・§15、`docs/ARCHITECTURE.md` §1・§2・§3・§8.3・§9・§11・§14、`docs/DECISIONS.md` D-074 を更新し、`README.md` / `CHANGELOG.md` に利用方法と変更を追記した。
- **実装**: `mermaid4j-core` に `AsciiCharset`・`AsciiOptions`・`AsciiDiagram`・`MermaidRenderer.renderAscii` と `internal.ascii`（`DisplayWidth`、`TextCanvas`、`SequenceAsciiLayout`、`FlowchartAsciiLayout`）を追加した。`MermaidPipeline.renderAscii` は既存の前処理・設定解決・図種判定・パーサーを共有し、AWT テキスト計測器を生成しない。`UnsupportedDiagramException` に任意メッセージのコンストラクタを追加し、`FlowRichLabel` の `isMarkdown` / `unwrapEdgeLabel` / `plainLines` を内部公開した。`mermaid4j-cli` は `.txt` と `-o -` で ASCII を選び、`--charset unicode|ascii` を追加し、ASCII 出力では描画専用オプションを利用法エラーにする。
- **テスト・確認**: `DisplayWidthTest` 3 件、`TextCanvasTest` 8 件、`AsciiRenderingTest` 11 件、`AsciiSnapshotTest` 1 件（ゴールデン 6 件: `flowchart-basic`、`flowchart-subgraphs-lr`、`flowchart-styles-ascii`、`sequence-basic`、`sequence-blocks`、`sequence-create-box-ascii`）、`CliTest` 4 件を追加。`verify` 成功（core 415 テスト、アダプター 6 テスト、CLI 19 テスト）。
- **依存・セキュリティ（2026-12-19、D-075）**: `md2doc4j-core` を `0.3.2` に上げて `commons-codec 1.23.0` を解決し（CVE-2026-119078）、AssertJ を `3.27.7` に上げた（CVE-2026-24400）。`verify` と依存ツリーを確認する。
- **M23-04 完了**: バージョンを `0.22.0` に確定し、README / SPEC / ARCHITECTURE / CHANGELOG / PLAN / RELEASE / DECISIONS を更新した。`0.22.0` は ASCII テキスト出力と脆弱性修正を含み、Maven Central（D-076）と GitHub Release / タグで公開した。

## v0.22.0 リリース（2026-12-19）

- **機能・修正**: M23 の ASCII テキスト出力（D-074）とセキュリティ修正（D-075: `md2doc4j-core 0.3.2` / AssertJ 3.27.7）を `0.22.0` として確定した。
- **テスト**: `verify` 成功（core 415 テスト、アダプター 6 テスト、CLI 19 テスト）。ASCII ゴールデン 6 件を含むゴールデン ASCII/ SVG を確認した。
- **リリース**: バージョンを `0.22.0` に確定し、Maven Central（Sonatype Central Portal）へ `mermaid4j-parent` / `mermaid4j-core` / `mermaid4j-md2doc4j` / `mermaid4j-cli` を公開した（D-076、deployment `fac554d4-a04b-4fb4-b793-a66223150f41`、2026-12-19）。`repo.maven.apache.org` で各 0.22.0 成果物を確認し、空のローカルリポジトリから 4 成果物を取得して core の SVG / PNG / ASCII テキスト描画、md2doc4j アダプターの PNG / SVG 描画（`md2doc4j-core 0.3.2` / `commons-codec 1.23.0` 解決）、CLI の `Main` による SVG / PNG / ASCII 変換をスモークテストした。タグ `0.22.0` と GitHub Release を作成し、次の開発版を `0.23.0-SNAPSHOT` とする。

## バックログ（v0.4 以降）

| 完了 | ID | タスク | 内容・完了条件 |
|---|---|---|---|
| [x] | B-01 | Flowchart の P1 構文を追加する | M6-01〜M6-05 で実装（入れ子サブグラフ、サブグラフ内 `direction`、サブグラフ ID へのエッジ、サブグラフのスタイル、エッジ ID、最小長、追加の双方向・円端・クロス端、複数 `linkStyle`、エンティティコード、Markdown 文字列、`accTitle` / `accDescr`） |
| [x] | B-02 | Sequence の P1 構文を追加する | M5-01〜M5-04 で実装（`critical` / `option`、`break`、`rect`、`box`、`create` / `destroy`、双方向矢印、`autonumber` の開始値・増分） |
| [x] | B-03 | 入れ子サブグラフ用の階層クラスタレイアウトを設計・実装する | M6-03 で実装（クラスタの入れ子、方向、またぐエッジ、スタイル、[ARCHITECTURE.md](ARCHITECTURE.md) とテスト更新） |
| [x] | B-04 | `mindmap` を追加する | M7-01〜M7-04 で実装（仕様追記、ツリー／左右レイアウト、6 図形、枝色と太さ、アイコンなしの P0、スナップショット） |
| [x] | B-05 | `journey` を追加する | M8-01〜M8-04 で実装（セクション、タスク、スコア 5 点の代替表示、アクター、顔アイコンなしの P0、仕様とテスト） |
| [x] | B-06 | `gitGraph` を追加する | M9-01〜M9-04 で実装（コミット、ブランチ、マージ、タグ、チェリーピック、3 方向、決定的 ID、図形・色、スナップショット） |
| [x] | B-07 | `timeline` を追加する | M10-01〜M10-04 で実装（期間、イベント、継続行、セクション、LR / TD、色分け、折り返し、スナップショット） |
| [x] | B-08 | `quadrantChart` を追加する | M11-01〜M11-04 で実装（軸ラベル、象限ラベル、データ点、直接スタイル・クラススタイル、0〜1 座標、折り返し、スナップショット） |
| [x] | B-09 | `requirementDiagram` を追加する | M12-01〜M12-04 で実装（要件 6 種別、要素、7 種の関係、4 方向、カード、矢印エッジ、関係ラベル、仕様とテスト） |
| [x] | B-10 | C4 図（`C4Context` など）を追加する | 人、システム、コンテナ、コンポーネント、関係、境界、仕様とテスト |
| [x] | B-11 | データ・グラフ系の図を追加する | `sankey-beta` は M14（v0.13）、`xychart-beta` は M15（v0.14）、`radar-beta` は M16、`treemap-beta` は M17（v0.15）。 |
| [x] | B-12 | ブロック・アーキテクチャ系の図を追加する | `block-beta` は M18 で実装（v0.16）。`architecture-beta` / `architecture` は M19 で実装（v0.17）。`packet-beta` / `packet` は M20 で実装（v0.18）。`kanban` / `kanban-beta` は M21 で実装（v0.19）。B-12 の対象図種をすべて実装した |
| [x] | B-13 | CLI モジュール `mermaid4j-cli` を追加する | M22 で実装（v0.20）。`.mmd` ファイルを SVG / PNG に変換する単一ファイルコマンド。picocli は使わず core のみに依存する自前の引数解析にした |
| [ ] | B-14 | md2doc4j のソース対応フォールバックを提案・実装する | 未対応図種のときに別レンダラーへ委譲できる SPI 拡張を md2doc4j 側で検討し、実現したらアダプターの優先度を再評価する |
| [x] | B-15 | テーマと設定の拡張を検討する | `0.21.0` でモノクロテーマ `redux` / `redux-dark`（D-069）、`wrappingWidth` API オプション（D-070）、`base` テーマと `themeVariables` の安全な色サブセット（D-071）を実装した。手書き風ルック `handDrawn` は B-22（D-072）として実装済み。`BaseThemeTest`（6 件）、`HandDrawnRenderingTest`（5 件）、`CliTest` の `base` / `--look` 検証、アダプターテストの `base` / `look` 検証を追加し、`verify` 成功（core 392 テスト、アダプター 6 テスト、CLI 15 テスト） |
| [ ] | B-16 | 性能・品質の継続改善を行う | 計測に基づくレイアウト改善、ラベル衝突削減、SVG サイズ削減、テストカバレッジ向上 |
| [x] | B-17 | Architecture 図の見た目を第 1 段階で Mermaid に近づける | サービスを `64×64 px` の正方形の枠・中央 `32×32 px` アイコン・枠外下の名称（幅 140 px 折り返し）に変更し、辺を直線／直角折れ線（`M` / `L` のみ）にした。配置は現状の BFS 列＋棚詰めを維持し、辺の向きに応じた配置と一般的な障害物回避は第 2 段階として先送りした（D-063）。`ArchitectureLayoutTest` に全 16 辺の組み合わせの直交ルーティング検証を追加し、`architecture-basic.svg` を更新した（core 354 テスト） |
| [x] | B-18 | Architecture 図の第 2 段階として辺の向きに応じた配置と障害物回避を実装する | 辺の `T/B/L/R` ヒントから列・行の同値グループと順序制約を作る格子配置、名称下余白 16 px・グループ内容間隔 16 px、全サービスの枠・名称・ジャンクション・グループヘッダー・端点を含まないグループ境界を 4 px クリアランスで避ける再帰的直角ルーティングを実装した（D-064）。辺の向き配置・障害物回避のテストを追加し、`architecture-basic.svg` を更新した（core 356 テスト） |
| [x] | B-19 | Architecture 図のサービス名称を枠の下 4 px に近づけ、障害物扱いしない | サービスの名称下余白を 4 px に縮小し、名称矩形をルーティングの障害物から除外した。名称は辺より後に描画されて線の上に重なることをテストとゴールデンで確認した（D-065） |
| [x] | B-20 | Architecture 図でローカル Iconify JSON アイコンパックを使えるようにする | `Builder.iconPack(String)`、CLI `--icon-pack <file>`（複数回指定可）、`prefix:name` 参照、`IconifyJsonParser`・`IconSvgParser`・`IconGraphic` による安全な SVG ボディ変換（図形・パス・円弧・変換・色・`currentColor`・エイリアス・`viewBox`）、`ICON_UNSUPPORTED` 警告、行・列付きエラーを実装した（D-066）。`IconifyJsonParserTest`（5 件）、`IconSvgParserTest`（7 件）、`ArchitectureIconPackTest`（4 件）、`ArchitectureIconPackRenderingTest`（4 件）と `CliTest` の 2 件を追加し、`verify` 成功（core 376 テスト、アダプター 6 テスト、CLI 12 テスト）。仕様・ドキュメントを更新し、サードパーティのアイコンデータは同梱していない |
| [x] | B-21 | アイコンパックのサービスアイコンを枠なし・64×64 px 表示にし、未解決時は枠付きの既定アイコンへフォールバックする | 外部アイコンを使うサービスの枠矩形を消してアイコンを `64×64 px` に拡大し、未登録パック・不在アイコンは `ICON_FALLBACK` 警告を出して組み込み `cloud` / `server` の枠付き既定アイコンへフォールバックした（D-067）。`ArchitectureIconPackTest` を 5 件に更新し、`ArchitectureIconPackRenderingTest` でフォールバックと枠の有無を検証、`verify` 成功（core 377 テスト、アダプター 6 テスト、CLI 12 テスト） |
| [x] | B-22 | 手書き風 `handDrawn` ルックを追加する | `Look`（`classic` / `handDrawn`）を API・ソース内設定・CLI に追加し、レイアウト後の共有シーンを `HandDrawnScene` で固定シードのスケッチ輪郭に変換した（D-072）。対象は `flowchart` / `class` / `state` / `er` / `sequence`。塗り・テキスト・矢印先端・小アイコンはスケッチせず、SVG/PNG 共通のシーンで描画する。未対応図種は `CONFIG_VALUE_IGNORED` 警告で `classic`。スパイクで SVG サイズ約 2.2〜3.3 倍・寸法不変を確認し、`HandDrawnRenderingTest` 5 件、`CliTest` の `--look` 検証、`flowchart-handdrawn` / `sequence-handdrawn` ゴールデン 2 件を追加して `verify` 成功（core 392 テスト、アダプター 6 テスト、CLI 15 テスト） |

## 更新ルール

- タスクを完了したら、そのタスクの行を `[x]` にし、完了条件を満たした根拠（テスト名や確認方法）をコミットメッセージまたは変更履歴に残す。
- 仕様にない機能を実装した、または仕様を変えた場合は、同じ変更で [SPEC.md](SPEC.md) / [SYNTAX.md](SYNTAX.md) / [DECISIONS.md](DECISIONS.md) を更新する。
- バックログから着手するときは、先に仕様を追記し、この文書にマイルストーンとタスクを追加する。
