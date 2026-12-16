# mermaid4j

Mermaid 図を **Java だけで** 解析・レイアウトし、SVG と PNG を出力するライブラリです。JavaScript エンジン、Node.js、ブラウザ、外部コマンド、Batik は使いません。Apache License 2.0 で公開します。

> **状態**: 仕様・設計・タスクを策定済みで、実装前です（目標バージョン `0.1.0-SNAPSHOT`）。

## 特徴（v0.1 で実装予定）

- **Pure Java**: Java 17 以降。`mermaid4j-core` の実行時依存はゼロ（JDK の `java.desktop` のみ使用）
- **SVG 出力**: Word 2016 以降や Batik で扱いやすい SVG 1.1 寄りのマークアップ。`foreignObject`、スクリプト、CSS 変数、フィルター、SVG マーカーを使わない
- **PNG 出力**: SVG を解析し直さず、同じシーングラフから Java2D で直接描画
- **対応図種（v0.1）**: `flowchart` / `graph`、`sequenceDiagram`、`pie`
- **md2doc4j 連携**: `md2doc4j-mermaid-graaljs` の置き換え候補になる `mermaid4j-md2doc4j` モジュールを提供
- **安全で決定的**: ネットワーク・ファイルアクセスなし。ラベルは常にエスケープし、同じ入力からは同じ SVG を生成

Mermaid.js とピクセル単位で同じ見た目にはなりません。構文の互換性と、文書に埋め込んだときの読みやすさを優先します。

## 予定している Maven 座標

まだ Maven Central には公開していません。

```xml
<dependency>
  <groupId>io.github.naofum.mermaid4j</groupId>
  <artifactId>mermaid4j-core</artifactId>
  <version>0.1.0</version>
</dependency>
```

md2doc4j の描画エンジンとして使う場合は `mermaid4j-md2doc4j` を追加します。

```xml
<dependency>
  <groupId>io.github.naofum.mermaid4j</groupId>
  <artifactId>mermaid4j-md2doc4j</artifactId>
  <version>0.1.0</version>
</dependency>
```

## 予定している使い方

```java
import io.github.naofum.mermaid4j.MermaidDiagram;
import io.github.naofum.mermaid4j.MermaidRenderer;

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
```

md2doc4j では描画エンジンを明示して使います（CLI: `--diagram-renderer mermaid4j`、Maven: `md2doc4j.diagramRenderer=mermaid4j`、Java API: `Md2Docx.builder().diagramRenderer("mermaid4j")`）。v0.1 のアダプター優先度は 50（`mmdc` の 10 より高く、`graaljs` の 100 より低い）です。両方がクラスパスにある場合は、`graaljs` を外すか明示指定してください。詳細は [docs/SPEC.md](docs/SPEC.md) の「md2doc4j アダプター」を参照してください。

## ドキュメント

| 文書 | 内容 |
|---|---|
| [docs/PLAN.md](docs/PLAN.md) | 目的、スコープ、リリース計画、リスク |
| [docs/SPEC.md](docs/SPEC.md) | 機能・非機能仕様、公開 API、SVG/PNG、アダプター仕様、受入基準 |
| [docs/SYNTAX.md](docs/SYNTAX.md) | 対応する Mermaid 構文の範囲（P0/P1/P2） |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | モジュール、パッケージ、パイプライン、レイアウト、テスト設計 |
| [docs/DECISIONS.md](docs/DECISIONS.md) | 設計判断の記録 |
| [docs/TODO.md](docs/TODO.md) | マイルストーン別タスク一覧と完了条件 |

## ライセンス

[Apache License 2.0](LICENSE)。Mermaid のコードや JavaScript バンドルは同梱しません。
