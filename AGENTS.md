# AGENTS.md

## プロジェクト

Mermaid 図を Pure Java で解析・レイアウトし、SVG / PNG を出力する Apache-2.0 ライブラリです。`md2doc4j` の Mermaid 描画エンジン（GraalJS 版）を置き換えることを目標にしています。

- 座標: `io.github.naofum.mermaid4j`。モジュールは `mermaid4j-core`、`mermaid4j-md2doc4j`、`mermaid4j-cli`
- Java 17。`mermaid4j-core` のコンパイル・実行時依存はゼロ（JDK の `java.desktop` のみ）
- v0.1 の実装・テスト済み（M0〜M2-14）。残タスクと進捗は [docs/TODO.md](docs/TODO.md) を参照する

## 必ず読む文書

1. [docs/SPEC.md](docs/SPEC.md) — 公開 API、機能・非機能仕様、受入基準
2. [docs/SYNTAX.md](docs/SYNTAX.md) — 対応構文の P0/P1/P2
3. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — パッケージ、パイプライン、レイアウト、テスト設計
4. [docs/DECISIONS.md](docs/DECISIONS.md) — 確定済みの設計判断
5. [docs/TODO.md](docs/TODO.md) — タスクと完了条件

## ルール

- ライセンスは Apache-2.0。Java ソースには `license-header.txt` のヘッダーを付ける。新規 Java ファイルは `mvn license:format`（導入後）で追加し、`mvn verify` の検査を通す。
- JavaScript エンジン、mermaid.js、Batik、ELK（EPL-2.0）、Node.js、ブラウザ、外部プロセスを実行時・テスト実行時に使わない。テスト依存は JUnit Jupiter と AssertJ のみ（test スコープ）。
- `mermaid4j-core` にコンパイル・実行時依存を追加しない。`mermaid4j-md2doc4j` の依存は core と `md2doc4j-core` だけにする。`mermaid4j-cli` の依存は core だけにし、picocli などのサードパーティ依存を追加しない。
- 公開 API は `io.github.naofum.mermaid4j` のファサード・結果・列挙・警告・例外に限る（CLI は `io.github.naofum.mermaid4j.cli.Main` のみ公開する）。AST、レイアウト、シーングラフ、テキスト計測器は `internal` に置き、公開型に含めない。
- Mermaid の JS コードやアセットをコピーしない。テストフィクスチャは自作する。dagre などのコードを翻訳した場合は帰属表示を追加する。
- 仕様を変える・新しい構文や図種を実装する場合は、先に `docs/SPEC.md`、`docs/SYNTAX.md`、必要なら `docs/DECISIONS.md` を更新する。
- 作業後は `docs/TODO.md` の該当タスクを更新する。未対応の P1 構文を黙って解釈しない（行・列付きで失敗させる）。未知の設定や安全でない指定は警告して無視する。
- 出力 SVG は `SvgWriter` の許可要素・プレゼンテーション属性だけを使う。`<style>`、`style` 属性、`<foreignObject>`、`<marker>`、スクリプト、リンク、外部参照を加えない。
- 描画結果は決定的にする。`HashMap` / `HashSet` の反復順や識別ハッシュを出力順に使わない。座標・色・数値整形はロケール非依存。
- ドキュメントと公開 Javadoc は日本語。例外・警告メッセージは英語。テストのスナップショットは固定幅のダミー計測器で生成する。
- タスクの範囲外の変更を混ぜない。設計判断を追加・変更したら `docs/DECISIONS.md` に記録する。

## 検証

変更ごとに次を実行します。

- Windows: `.\mvnw.cmd verify`
- Linux / macOS: `./mvnw verify`
- テスト JVM は `-Djava.awt.headless=true` で動かす。
- ゴールデン SVG の更新は `.\mvnw.cmd -pl mermaid4j-core test -Dmermaid4j.snapshot.update=true`（または `-Dmermaid4j.snapshot.update=true` を付けて `verify`）。差分を目視確認してからコミットする。
- ライセンスヘッダーの整形は `.\mvnw.cmd license:format`。
- 目視用ギャラリーはテストクラスの `io.github.naofum.mermaid4j.Gallery` を main として実行すると `target/gallery` に出力できる。
- Batik や Word での確認は手動で行い、Batik / GraalJS / Node.js を POM の依存に追加しない。
