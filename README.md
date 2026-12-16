# mermaid4j

Mermaid 図を **Java だけで** 解析・レイアウトし、SVG と PNG を出力するライブラリです。JavaScript エンジン、Node.js、ブラウザ、外部コマンド、Batik は使いません。Apache License 2.0 で公開します。

> **状態**: v0.1.0 の実装・受入確認・CI（Windows / Linux、Java 17）まで完了し、Maven Central への公開手続き中です（[docs/RELEASE.md](docs/RELEASE.md)）。

## 特徴（v0.1）

- **Pure Java**: Java 17 以降。`mermaid4j-core` の実行時依存はゼロ（JDK の `java.desktop` のみ使用）
- **SVG 出力**: Word 2016 以降や Batik で扱いやすい SVG 1.1 寄りのマークアップ。`foreignObject`、スクリプト、`style` 属性、CSS 変数、フィルター、SVG マーカーを使わない
- **PNG 出力**: SVG を解析し直さず、同じシーングラフから Java2D で直接描画。ヘッドレス環境で動作
- **対応図種**:
  - `flowchart` / `graph`（14 図形、P0 エッジ一式、フラットなサブグラフ、`classDef` / `style` / `linkStyle`）
  - `sequenceDiagram`（参加者、8 種の矢印、アクティベーション、ノート、`loop` / `alt` / `opt` / `par`、自動採番）
  - `pie`（`showData`、タイトル、最大剰余法のパーセント、凡例、小さいスライスの外側ラベル）
- **md2doc4j 連携**: `mermaid4j-md2doc4j` が `DiagramRenderer` 実装（名前 `mermaid4j`）を提供し、2 倍解像度の PNG と SVG を docx に埋め込む
- **安全で決定的**: ネットワーク・ファイルアクセスなし。ラベルは常にエスケープし、同じ入力からは同じ SVG を生成
- **軽量・高速**: core の jar は約 300 KB。暖機後の描画は 10 ノードのフローチャートで約 1 ms（[docs/PERFORMANCE.md](docs/PERFORMANCE.md)）

Mermaid.js とピクセル単位で同じ見た目にはなりません。構文の互換性と、文書に埋め込んだときの読みやすさを優先しています。v0.1 で未対応の構文は、行・列付きの `MermaidParseException` で明示的に失敗します。対応範囲は [docs/SYNTAX.md](docs/SYNTAX.md) を参照してください。

## Maven 座標（公開予定）

まだ Maven Central には公開していません。ローカルでは `mvn install` して使えます。

```xml
<dependency>
  <groupId>io.github.naofum.mermaid4j</groupId>
  <artifactId>mermaid4j-core</artifactId>
  <version>0.1.0</version>
</dependency>
```

md2doc4j の描画エンジンとして使う場合は `mermaid4j-md2doc4j` を追加します（`md2doc4j-core` 0.3.1 に依存）。

```xml
<dependency>
  <groupId>io.github.naofum.mermaid4j</groupId>
  <artifactId>mermaid4j-md2doc4j</artifactId>
  <version>0.1.0</version>
</dependency>
```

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

`MermaidRenderer` と `MermaidDiagram` は不変かつスレッドセーフです。

### md2doc4j で使う

描画エンジンを `mermaid4j` として明示します。

- CLI: `--diagram-renderer mermaid4j`
- Maven プラグイン: `-Dmd2doc4j.diagramRenderer=mermaid4j`（または `<diagramRenderer>mermaid4j</diagramRenderer>`）
- Java API: `Md2Docx.builder().diagramRenderer("mermaid4j").build()`

v0.1 のアダプター優先度は 50（`mmdc` の 10 より高く、`graaljs` の 100 より低い）です。`md2doc4j-mermaid-graaljs` と同居する場合は `graaljs` が自動選択されるため、`graaljs` を外すか明示指定してください。未対応図種への自動フォールバックは行いません。詳細は [docs/SPEC.md](docs/SPEC.md) の「md2doc4j アダプター」を参照してください。

## ビルド

Java 17 以上と Maven Wrapper を使います。

```powershell
# Windows
.\mvnw.cmd verify

# Linux / macOS
./mvnw verify
```

- テストは `-Djava.awt.headless=true` で実行されます。
- ゴールデン SVG の更新: `.\mvnw.cmd -pl mermaid4j-core test -Dmermaid4j.snapshot.update=true`（差分を確認してからコミットしてください）
- ライセンスヘッダーの整形: `.\mvnw.cmd license:format`

## 既知の制限（v0.1）

- 対応図種は `flowchart` / `graph`、`sequenceDiagram`、`pie` のみです。`classDiagram`、`stateDiagram-v2`、`erDiagram`、`gantt` などは `UnsupportedDiagramException` になります。
- 入れ子サブグラフ、サブグラフ内の `direction`、サブグラフ ID を端点とするエッジ、`click` リンク、HTML ラベル、Markdown 書式付きラベルは未対応です（`click` は警告して無視）。
- フォントは同梱しません。SVG の見た目は閲覧環境のフォントに依存し、レイアウトの座標は Java2D が利用できるフォントに依存します。
- 資源上限（入力 1,048,576 文字、ノード 2,000 など）とタイムアウト（既定 30 秒）があります。詳細は [docs/SPEC.md](docs/SPEC.md) §11 を参照してください。

## ドキュメント

| 文書 | 内容 |
|---|---|
| [docs/PLAN.md](docs/PLAN.md) | 目的、スコープ、リリース計画、リスク |
| [docs/SPEC.md](docs/SPEC.md) | 機能・非機能仕様、公開 API、SVG/PNG、アダプター仕様、受入基準 |
| [docs/SYNTAX.md](docs/SYNTAX.md) | 対応する Mermaid 構文の範囲（P0/P1/P2） |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | モジュール、パッケージ、パイプライン、レイアウト、テスト設計 |
| [docs/DECISIONS.md](docs/DECISIONS.md) | 設計判断の記録 |
| [docs/PERFORMANCE.md](docs/PERFORMANCE.md) | 計測した描画性能と jar サイズ |
| [docs/RELEASE.md](docs/RELEASE.md) | Maven Central へのリリース手順 |
| [CHANGELOG.md](CHANGELOG.md) | 変更履歴 |
| [docs/TODO.md](docs/TODO.md) | マイルストーン別タスク一覧と完了条件 |

## ライセンス

[Apache License 2.0](LICENSE)。Mermaid のコードや JavaScript バンドルは同梱しません。
