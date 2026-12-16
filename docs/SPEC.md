# mermaid4j 仕様

この文書は `mermaid4j` v0.1 の機能・非機能仕様です。構文の細目は [SYNTAX.md](SYNTAX.md)、内部構造は [ARCHITECTURE.md](ARCHITECTURE.md) を参照してください。

## 1. 適用範囲

- 対象バージョン: `0.1.0`（開発版 `0.1.0-SNAPSHOT`）
- 対象モジュール: `mermaid4j-core`、`mermaid4j-md2doc4j`
- 対象図種: `flowchart` / `graph`、`sequenceDiagram`、`pie`
- 将来の図種（`classDiagram`、`stateDiagram-v2`、`erDiagram`、`gantt` など）は §14 で概要のみ示す

## 2. 用語と適合レベル

| 用語 | 意味 |
|---|---|
| P0 | v0.1 の必須機能。未実装ならリリースしない |
| P1 | v0.2 以降で対応する拡張。v0.1 では未対応として明示的に失敗させてよい |
| P2 | 当面対象外。構文として認識しても無視・警告・失敗のいずれかにする |
| 論理サイズ | SVG の `width` / `height`、および表示上の寸法（CSS px）。PNG の実ピクセル数とは倍率で区別する |
| シーングラフ | レイアウト結果を描画プリミティブ（矩形、パス、テキストなど）で表した不変のツリー。SVG と PNG の共通の入力 |
| ソース内設定 | Front Matter または `%%{init: ...}%%` で書かれた設定 |

仕様内の「必須」「してはならない」は P0 の要件です。「推奨」「してよい」は実装の裁量を含みます。

## 3. 公開 API

### 3.1 パッケージとクラス

公開 API はパッケージ `io.github.naofum.mermaid4j` に置きます。構文木、レイアウト、シーングラフ、テキスト計測器は内部 API とし、公開しません。

| 型 | 種別 | 役割 |
|---|---|---|
| `MermaidRenderer` | final class | 描画の入口。不変かつスレッドセーフ |
| `MermaidRenderer.Builder` | static final class | オプションの指定と `MermaidRenderer` の生成 |
| `MermaidDiagram` | final class | 描画結果。SVG、PNG 生成、論理サイズ、図種、警告を提供 |
| `Theme` | enum | `DEFAULT`、`NEUTRAL`、`FOREST`、`DARK` |
| `DiagramType` | enum | `FLOWCHART`、`SEQUENCE`、`PIE`。将来のバージョンで値が追加され得る |
| `RenderWarning` | record | 警告（コード、行、列、メッセージ） |
| `MermaidException` | RuntimeException | 描画失敗の基底例外 |
| `MermaidParseException` | MermaidException | 図の構文エラー。`line`、`column`（1 始まり）を持つ |
| `UnsupportedDiagramException` | MermaidException | 対応していない図種。検出したキーワードを持つ |
| `MermaidRenderException` | MermaidException | タイムアウト、上限超過、PNG 書き出し失敗など |

### 3.2 `MermaidRenderer`

```java
public final class MermaidRenderer {
    public static MermaidRenderer create();
    public static Builder builder();

    public MermaidDiagram render(String source);
    public Set<DiagramType> supportedTypes(); // 不変セット

    public static final class Builder {
        public Builder theme(Theme theme);
        public Builder fontFamily(String cssFontFamilyList);
        public Builder fontSize(double pixels);
        public Builder backgroundColor(String color);
        public Builder idPrefix(String prefix);
        public Builder timeout(Duration timeout);
        public MermaidRenderer build();
    }
}
```

- `create()` はすべて既定値のレンダラーを返す。
- `render(source)` は `null` に対して `NullPointerException` を投げる。空文字や図種のない入力は `MermaidParseException` とする。
- `MermaidRenderer` は不変かつスレッドセーフで、複数スレッドから同時に `render` を呼んでよい。
- `Builder` はスレッドセーフであることを保証しない。`build()` 後の変更は生成済みレンダラーに影響しない。

#### ビルダーオプション

| メソッド | 既定値 | 検証 | 意味 |
|---|---|---|---|
| `theme(Theme)` | 未指定（解決後は `DEFAULT`） | null 不可 | API で明示したテーマ。ソース内設定より優先 |
| `fontFamily(String)` | 未指定（解決後は `sans-serif`） | null・空・制御文字・256 文字超は不可 | CSS の `font-family` リスト。SVG にそのまま出力し、計測には最初に利用可能なフォントを使う |
| `fontSize(double)` | 未指定（解決後は `16`） | 6 以上 72 以下、有限値 | 基本フォントサイズ（CSS px） |
| `backgroundColor(String)` | 未指定（解決後はテーマの `background`） | `#rrggbb` または `transparent` | キャンバス背景。API からのみ指定可能。`DEFAULT` / `NEUTRAL` / `FOREST` の `background` は白、`DARK` は暗色 |
| `idPrefix(String)` | `m4j` | `[A-Za-z_][A-Za-z0-9_-]{0,31}` | SVG 内の ID 接頭辞。API からのみ指定可能 |
| `timeout(Duration)` | 30 秒 | null 不可、0 より大きい | `render` の協調的タイムアウト |

不正な値は `IllegalArgumentException` で拒否します。`theme`、`fontFamily`、`fontSize` を API で明示しなかった場合に限り、ソース内設定を採用します（§4.3）。

### 3.3 `MermaidDiagram`

```java
public final class MermaidDiagram {
    public String svg();                 // 完全な SVG 文書（UTF-8 文字列）
    public byte[] png(double scale);     // Java2D で生成した PNG。呼ぶたびに新しい配列
    public int width();                  // 論理幅（正の整数、CSS px）
    public int height();                 // 論理高さ（正の整数、CSS px）
    public DiagramType type();
    public List<RenderWarning> warnings(); // 不変リスト
}
```

- `MermaidDiagram` は不変かつスレッドセーフ。`png` は複数スレッドから同時に呼んでよい。
- `svg()` は XML 宣言を含む完全な SVG 文書を返す。末尾は改行で終わる。
- `width()` / `height()` は SVG の `width` / `height` 属性と一致する。
- `png(scale)` の `scale` は 0.25 以上 4.0 以下の有限値。範囲外は `IllegalArgumentException`。PNG のピクセル寸法は `ceil(width * scale)` × `ceil(height * scale)`（最低 1）で、上限は §11.5。
- `render` は PNG を生成しない。`png()` を呼んだときに初めてラスタライズする。
- 生成に失敗した場合、`png()` は `MermaidRenderException` を投げる。

## 4. 入力前処理と設定

### 4.1 正規化

1. 先頭の UTF-8 BOM（`\uFEFF`）を 1 つだけ除去する。
2. 改行を LF に統一する（CRLF、CR）。
3. 行番号は元の入力を基準に 1 始まりで保持する。正規化後も行数は変えない。

### 4.2 コメント、Front Matter、init ディレクティブ

- **コメント**: 行の先頭の空白を除いて `%%` で始まる行はコメント。ただし `%%{` で始まる行は、`}%%` で終わる行までのブロック（1 行でも複数行でもよい）を init ディレクティブとして扱う。`}%%` で閉じられない場合は `MermaidParseException`。行の途中の `%%` はコメントではない（ラベル内の `%` を壊さないため）。
- **Front Matter**: 入力が `---` 行で始まる場合、次の `---` 行までを Front Matter として解析する。閉じる `---` がなければ `MermaidParseException`。対応するのは次の形だけ。
  - `title: 文字列`（引用符付きまたは裸のスカラー）
  - `config:` 配下の入れ子マップ（深さ 2 まで）
- **init ディレクティブ**: `%%{init: { ... }}%%` のオブジェクトリテラルを専用の限定パーサーで読む。文字列（単一引用符・二重引用符）、数値、真偽値、入れ子オブジェクト、キーの引用符に対応する。変数、関数呼び出し、テンプレートリテラル、JavaScript 式は解釈しない。
- 複数の init ディレクティブは出現順にマージする。Front Matter の `config` を先に、init を後に適用する。
- 未知のキーは無視して `CONFIG_UNKNOWN_KEY` 警告を出す。
- YAML のアンカー・エイリアス・複数行スカラーなど、解釈できない Front Matter に遭遇した場合は、Front Matter 全体（`title` を含む）を無視して `CONFIG_UNSUPPORTED` 警告を出す。
- 解釈できない init ディレクティブに遭遇した場合は、そのディレクティブだけを無視して `CONFIG_UNSUPPORTED` 警告を出す。
- いずれの場合も図の描画自体は続ける（Front Matter の閉じる `---` がない場合は除く）。
- 対応する設定キーは §4.3 の表だけとする。

### 4.3 対応設定キーと優先順位

| キー | 値 | 既定値 | 備考 |
|---|---|---|---|
| `title`（Front Matter のトップレベル） | 文字列 | なし | 図の上部に表示。`pie` のタイトルが優先 |
| `theme` | `default` / `neutral` / `forest` / `dark` | `default` | 大文字小文字を無視。それ以外は `THEME_FALLBACK` 警告で `default` |
| `fontFamily` | 文字列 | `sans-serif` | API で未指定のときだけ採用 |
| `fontSize` | 数値（px） | `16` | 6〜72。範囲外は警告して既定値 |
| `flowchart.curve` | `basis` / `linear` / `step` / `stepBefore` / `stepAfter` | `basis` | それ以外は `CONFIG_VALUE_IGNORED` 警告で `basis` |
| `flowchart.wrappingWidth` | 数値（px） | `200` | `0` で折り返し無効。40〜2000 または 0。範囲外は警告して 200 |
| `flowchart.htmlLabels` | `false` のみ対応 | `false` | `true` は `CONFIG_VALUE_IGNORED` 警告。常に SVG の `<text>` で描く |
| `layout` | `dagre` のみ対応 | `dagre` | `elk` などは `CONFIG_VALUE_IGNORED` 警告で自前レイアウト |

優先順位は **API で明示した値 > ソース内設定 > 既定値** です。ソース内設定は Front Matter より init ディレクティブが後勝ちです。

### 4.4 図種の判定

Front Matter、コメント、init ディレクティブを除いた最初の非空行で判定します。

- `flowchart` または `graph`（大文字小文字を無視）→ `FLOWCHART`
- `sequenceDiagram`（大文字小文字を無視）→ `SEQUENCE`
- `pie`（大文字小文字を無視）→ `PIE`
- 代表的な未対応図種キーワード（`classDiagram`、`stateDiagram`、`stateDiagram-v2`、`erDiagram`、`gantt`、`journey`、`gitGraph`、`mindmap`、`timeline`、`quadrantChart`、`requirementDiagram`、`C4Context`、`sankey-beta`、`xychart-beta`、`block-beta`、`architecture-beta`、`packet-beta`、`kanban`、`radar-beta`、`treemap-beta`、`flowchart-elk` など）→ `UnsupportedDiagramException`
- それ以外 → `MermaidParseException`（図種を認識できない）

### 4.5 タイトル

- `title` があれば図の上部中央に表示し、SVG の `<title>` 要素にも設定する。
- `pie` の `title` 行・`pie title`、および `sequenceDiagram` の `title` 行がある場合は、それを Front Matter の `title` より優先する。
- タイトルはキャンバスの寸法計算に含める。

## 5. 図種別仕様

構文の詳細と例は [SYNTAX.md](SYNTAX.md) を参照してください。

### 5.1 Flowchart（`flowchart` / `graph`）

#### 必須構文（P0）

- ヘッダーと方向: `TB` / `TD`（同じ意味）、`BT`、`LR`、`RL`。方向省略時は `TB`。
- ノード: 通常の 14 図形（四角、角丸、スタジアム、サブルーチン、円柱、円、二重円、菱形、六角形、平行四辺形 2 種、台形 2 種、非対称）。
- ノード ID とラベル: 裸のラベル、引用符付きラベル、`<br>` 系による改行。同一 ID の再宣言はラベルと図形を更新し、最初の出現位置と既存スタイルを保つ。
- エッジ: 実線・点線・太線の矢印／線、双方向、円端、クロス端、不可視エッジ。チェーン（`A --> B --> C`）と `&` による複数指定。エッジラベルの `|...|` 記法とインライン記法（`-- text -->` など）。
- エッジの重複指定は別々の多重エッジとして描く。自己ループを描ける。
- 不可視エッジはレイアウトに参加するが描画しない。
- サブグラフ: **入れ子なしのフラットなサブグラフ**。ID、タイトル、所属ノード、サブグラフをまたぐエッジに対応。所属は、そのノードが最後にサブグラフ内で参照・宣言されたサブグラフとなる。外で宣言済みのノードを内で参照すると、そのサブグラフに移る。
- ノードを持たないサブグラフは描画せず `DIRECTIVE_IGNORED` 警告を出す。
- スタイル: `classDef`、`class`、`style`、`linkStyle`（`default` と単一インデックス）、`:::class` 記法。
- `click` などのリンク指定は無視して `DIRECTIVE_IGNORED` 警告を出す。`<a>` やイベント属性は出力しない。
- 曲線: §9.4 の 5 種類。ノードラベルの自動折り返し（既定 200 px、`wrappingWidth=0` で無効）。

#### 挙動の規定

- ノードが 1 つもないフローチャートは `MermaidParseException`。
- エッジが参照する未宣言ノードは、その出現位置で暗黙に宣言する（ラベルは ID と同じ）。暗黙宣言の図形は四角。
- サブグラフ ID はノード ID と重複してはならない（重複は `MermaidParseException`）。
- 入れ子サブグラフ、サブグラフ内の `direction`、サブグラフ ID を端点にするエッジは v0.1 では未対応の構文エラーとする（P1）。
- レイアウトは次の不変条件を満たす。
  - ノードの矩形は互いに重ならない。
  - フラットなサブグラフの矩形は互いに重ならず、所属ノードとタイトルを内包する。
  - エッジは端点ノード以外のノードを貫通しない。
  - すべての座標は有限で、全要素がキャンバス内に収まる。
- 図形の内部に収まらないラベルは、折り返しまたは図形の拡大で対応する。テキストがあふれてはならない。

#### v0.1 の対象外（P1/P2）

- 入れ子サブグラフ、サブグラフの方向指定、サブグラフ ID へのエッジ、サブグラフへのスタイル適用（P1）
- エッジ ID（`A e1@--> B`）、エッジの最小長（余分なダッシュ）、双方向・円端・クロス端の追加組み合わせ、`linkStyle` の複数インデックス（P1）
- `accTitle` / `accDescr`、エンティティコード（`#quot;` など）、Markdown 文字列（P1）
- 生 HTML ラベル、インライン書式（太字など）、アイコン、`@{ shape: ... }` の新図形構文（P2）
- `flowchart-elk`、ELK レイアウト（対象外）

### 5.2 Sequence Diagram（`sequenceDiagram`）

#### 必須構文（P0）

- タイトル: `title <テキスト>` または `title: <テキスト>` 行。Front Matter の `title` より優先する。
- 参加者: `participant`、`actor`、`as` による別名。明示宣言とメッセージ・ノートでの暗黙宣言。列順は最初の出現順。
- メッセージ: `->`、`-->`、`->>`、`-->>`、`-x`、`--x`、`-)`、`--)`。ラベルは最初の `:` 以降の文字列（ラベル内の追加の `:` を許す）。
- 自己メッセージ（`A->>A: ...`）。
- アクティベーション: メッセージ矢印直後の `+` / `-`、および `activate` / `deactivate`。
  - `+` はメッセージ到着時に対象の参加者をアクティブにする。
  - `-` はメッセージ送信時（そのメッセージの高さ）に送信元の参加者を非アクティブにする。
  - `activate` は現在位置から、`deactivate` は現在位置まで。入れ子のアクティブ化はバーの横方向のオフセットで表す。
  - アクティブでない参加者の `deactivate` は無視して `ACTIVATION_IGNORED` 警告を出す。
  - 図の終端でアクティブなままのバーは、最後のイベント位置で閉じる。
- ノート: `Note left of`、`Note right of`、`Note over`。複数参加者にまたがる `Note over A,B:` を含む。`<br>` 系で改行。
- ブロック: `loop`、`alt` / `else`、`opt`、`par` / `and`。入れ子と複数の `else` を許す。`end` で閉じる。
- 自動採番: `autonumber` で有効化、`autonumber off` で無効化。1 から始まりメッセージごとに 1 増える。メッセージラベルの先頭に番号を表示する。
- 参加者の図形は上下両端に描く（四角、または actor の棒人間＋ラベル）。

#### 挙動の規定

- 参加者が 1 人もいない図は `MermaidParseException`。
- 宣言済み参加者の再宣言は別名と種別を更新し、列位置は変えない。
- ノート・メッセージで参照した未宣言の参加者は、その出現位置で暗黙に宣言する。
- 対応するブロックのない `else` / `and`、対応する開始のない `end`、閉じられていないブロックは `MermaidParseException`。
- レイアウトは次の不変条件を満たす。
  - 参加者の列は最初の出現順に左から右へ並ぶ。
  - イベントは入力順に上から下へ並び、各メッセージは水平である。
  - v0.1 ではブロック枠は図の参加者全体の範囲を囲み、入れ子の枠は外側の枠の内側に収まる。フレームの見出し・区切りラベルはライフラインやアクティベーションバーより前面に描かれ、隠れない。
  - ラベル、ノート、アクティベーションバー、枠が重なって読めなくならないよう、列間・上下の余白を必要な分だけ広げる。
  - 全要素がキャンバス内に収まる。

#### v0.1 の対象外（P1/P2）

- `critical` / `option`、`break`、`rect`（P1）
- `box` による参加者グループ、`create` / `destroy`、双方向矢印（`<<->>`）、`autonumber` の開始値・増分指定（P1）
- `link` / `links` によるクリックリンク、`properties`（P2。リンクは警告して無視）

### 5.3 Pie Chart（`pie`）

#### 必須構文（P0）

- `pie` ヘッダー。`pie showData`、`pie title <タイトル>`、および後続行の `title <タイトル>`。
- データ行: `"ラベル" : 値`。値は有限の正数（整数・小数）。引用符付きラベルを必須とする。
- 0、負数、非数値、NaN、無限大、データ行がない場合は `MermaidParseException`。
- 同じラベルの複数行は別々のスライスとして扱う。

#### 挙動の規定

- 円グラフは 12 時方向から時計回りに、データ行の順で描く。角度は値の合計に対する比率で決める。
- スライス内に収まる場合はスライス内にパーセントを表示する。収まらない場合は外側に引き出し線付きで表示する。表示する整数パーセントは最大剰余法で丸め、正の値のスライスの合計が 100% になるようにする。
- 凡例を円の右側に置く。収まらない場合は列を増やして折り返す。`showData` のときは凡例に元の値も表示する。
- タイトルは上部中央。`pie title` / 単独 `title` が Front Matter の `title` より優先する。
- スライス数がテーマのパレット数を超えたら先頭から循環する。
- 全要素がキャンバス内に収まり、凡例・ラベル同士が重ならない。

#### v0.1 の対象外（P1/P2）

- Mermaid の `pie` 設定（`textPosition` など）、スライス個別の色指定、アニメーション

## 6. 共通レイアウト・描画仕様

- 座標系は左上原点、x 右方向、y 下方向の CSS px。出力のルートはコンテンツの外接矩形に共通余白（既定 16 px）を加えたもの。
- 図の内容はすべてキャンバス内に収まる。`width` / `height` は外接矩形の幅・高さを切り上げた正の整数。
- 描画順は「背景 → サブグラフ／ブロック背景 → エッジ → ノード／参加者 → ノード上のラベル → エッジラベル／ノート」を基本とし、ラベルが線に隠れないようにする。
- 矢印・円端・クロス端は SVG の `<marker>` を使わず、シーングラフ上のパスとして描く。始点側の印は進行方向と逆向きにしたパスで描く。
- エッジラベルはテーマのラベル背景色の矩形を背にして描き、線と重なっても読めるようにする。
- テキストは次の規則で正規化する。
  - 明示的な改行（`<br>`、`<br/>`、`<br />`、および引用符付きラベル内の改行）以外では、連続する空白・タブを 1 つの空白にまとめ、前後の空白を除く。
  - `<br>` 系以外の HTML タグは表示せず、内側のテキストを残して `HTML_IGNORED` 警告を出す。
  - XML 1.0 で許されない制御文字や単独サロゲートは U+FFFD に置き換える。
- フォントは埋め込まない。SVG には指定された `font-family` を出力し、Java2D の計測・PNG 描画では CSS フォントリストのうち最初に利用可能なファミリを使う。見つからなければ論理フォント `SansSerif` を使い、`FONT_FALLBACK` 警告を出す（SVG の `font-family` は指定値を保持する）。
- 数値の書式はロケール非依存（小数点は `.`）とし、SVG 属性の座標・寸法は小数 2 桁に丸める。

## 7. SVG 出力仕様

### 7.1 ルート要素

```xml
<?xml version="1.0" encoding="UTF-8"?>
<svg xmlns="http://www.w3.org/2000/svg" width="420" height="260" viewBox="0 0 420 260">
  <title>...</title> <!-- タイトルがある場合のみ -->
  ...
</svg>
```

- `width` / `height` は単位なしの正の整数（CSS px）。`viewBox` は `0 0 width height`。
- 背景色は `backgroundColor` の指定値、未指定ならテーマの `background` とする。`transparent` でなければ、最初の図形としてキャンバス全体の矩形を背景色で塗る。
- XML 宣言を含み、UTF-8 でエンコードした文字列を返す。BOM は付けない。

### 7.2 使用してよい要素と属性

- 要素: `svg`、`title`、`g`、`rect`、`circle`、`ellipse`、`line`、`polyline`、`polygon`、`path`、`text`、`tspan` のみ。
- スタイルは `<style>` や `style` 属性ではなく、プレゼンテーション属性で直接指定する。主な属性は `fill`、`fill-opacity`、`stroke`、`stroke-opacity`、`stroke-width`、`stroke-dasharray`、`stroke-linecap`、`stroke-linejoin`、`font-family`、`font-size`、`font-weight`、`font-style`、`text-anchor`、`opacity`。
- 色は `#rrggbb` に正規化し、透明度は `fill-opacity` / `stroke-opacity` に分離する。`rgb()` / `rgba()` / `hsl()` / `hsla()` や CSS 名前色は入力時に正規化する。
- テキストは `<text>` と `<tspan>` で表現し、ベースラインは計測値から明示的に `y` 座標へ反映する。`dominant-baseline` や `alignment-baseline` に依存しない。
- フォントファミリは XML エスケープし、`font-family` 属性にそのまま入れる。
- ID 対象として印を付けたグループには `${idPrefix}-${連番}` を付ける。連番は描画ごとに 1 から始め、文書順で決定的に割り当てる。元の Mermaid のノード ID は SVG の `id` 属性に使わない。

### 7.3 禁止事項

- `<foreignObject>`、`<script>`、`<style>`、`<a>`、`<image>`、`<iframe>`、`<animate>`、`<filter>`、`<mask>`、`<clipPath>`、`<use>`、`<marker>`
- `href`、`xlink:href`、イベント属性（`on*`）、`style` 属性
- CSS 変数（`var(--...)`）、`color-mix()`、`currentColor`、`context-fill` などの文脈依存の色
- 外部 URL、データ URI、`url(...)` 参照
- スクリプト実行につながる文字列（生の `<` や `&` は常にエスケープする）

出力は XML として整形式で、Word 2016 以降および Batik 1.20 で解釈できる SVG 1.1 の範囲に収めます。

## 8. PNG 出力仕様

- 同一のシーングラフを Java2D で直接描画する。SVG をパースしたり、Batik を使ったりしない。
- 描画先は `BufferedImage`。背景が `transparent` なら ARGB、それ以外は RGB を基本とする。
- 倍率 `scale` を論理座標の全寸法に掛け、ピクセル寸法は `ceil(width * scale)` × `ceil(height * scale)`（最低 1）とする。
- 背景色を塗った後、シーングラフを描画順に描く。アンチエイリアスを有効にし、線幅・破線・線端・線結合・塗り・ストローク・透明度・パス（直線、2 次／3 次ベジェ、円弧、閉路）・テキスト（複数行、アンカー、太字・斜体）を SVG と同等に表現する。
- テキストは計測に使ったフォントと同じ解決済みフォントで、計測したベースラインに描く。
- PNG は `ImageIO` の `png` ライターで書き出す。書き出し結果が `false` の場合は `MermaidRenderException`。
- ヘッドレスモードで動作し、`Toolkit` や GUI コンポーネントを初期化しない。
- メタデータやタイムスタンプは埋め込まない。

## 9. テーマ・スタイル

### 9.1 テーマ

組み込みテーマは `default`、`neutral`、`forest`、`dark` の 4 つです。各テーマは次の役割トークンに具体的な色を持ちます。

| 役割 | 用途 |
|---|---|
| `background` | キャンバス背景（`backgroundColor` 未指定時の既定） |
| `text` | 基本テキスト |
| `nodeFill` / `nodeStroke` / `nodeText` | ノードの既定色 |
| `line` | エッジ・枠線 |
| `edgeLabelBackground` | エッジラベルの背景 |
| `clusterFill` / `clusterStroke` / `clusterText` | サブグラフ |
| `noteFill` / `noteStroke` | シーケンス図のノート |
| `actorFill` / `actorStroke` / `activationFill` | シーケンス図の参加者・アクティベーション |
| `blockFill` / `blockStroke` | シーケンス図のブロック枠 |
| `pieColors` | 円グラフのスライス色（12 色以上） |
| `title` | タイトル文字 |

### 9.2 ノード・エッジのスタイル指定

- 指定できるプロパティは `fill`、`stroke`、`stroke-width`、`stroke-dasharray`、`color`、`font-weight`、`font-size`、`font-style`、`opacity`、`fill-opacity`、`stroke-opacity` のみ。
- 色は `#rgb`、`#rrggbb`、`#rgba`、`#rrggbbaa`、`rgb()`、`rgba()`、`hsl()`、`hsla()`、CSS の基本色名（`black`、`white`、`red`、`green`、`blue`、`gray`、`orange`、`yellow`、`purple`、`pink`、`brown`、`transparent` など）を受け付ける。
- `stroke-width` と `font-size` は負でない数値（`px` 接尾辞可）。`font-weight` は `normal` / `bold` / 100〜900。`opacity` 系は 0〜1。
- 未対応のプロパティや解釈できない値は無視して `STYLE_UNSUPPORTED` 警告を出す。`url()`、計算式のような値、CSS 変数は常に拒否する。
- 適用順は「テーマの既定 → `classDef` → `style`（インライン）」の順で、後勝ち。`classDef` の同名再定義は後勝ち。存在しないクラス・ノードへの指定は `REFERENCE_UNKNOWN` 警告。

### 9.3 エッジスタイル

- `linkStyle default ...` は全エッジの既定スタイル、`linkStyle <番号> ...` はエッジの出現順（0 始まり）に対する上書き。
- ノードと同様のプロパティのうち、線に意味のある `stroke`、`stroke-width`、`stroke-dasharray`、`opacity`、`stroke-opacity`、`color` を適用する。

### 9.4 曲線

`flowchart.curve` に応じてエッジの経路を描く。

| 値 | 形状 |
|---|---|
| `basis` | 制御点を通る滑らかな 3 次ベジェ（既定） |
| `linear` | 折れ線または直線 |
| `step` | 水平・垂直のみの階段状 |
| `stepBefore` | 曲がり角を始点寄りに置く階段状 |
| `stepAfter` | 曲がり角を終点寄りに置く階段状 |

## 10. md2doc4j アダプター

### 10.1 モジュールと登録

- モジュール: `mermaid4j-md2doc4j`
- 公開クラス: `io.github.naofum.mermaid4j.md2doc4j.Mermaid4jDiagramRenderer`（`io.github.naofum.md2doc4j.spi.DiagramRenderer` の実装、引数なしコンストラクタ）
- サービス登録: `META-INF/services/io.github.naofum.md2doc4j.spi.DiagramRenderer` に上記クラス名を記載
- 依存: `mermaid4j-core` と `io.github.naofum.md2doc4j:md2doc4j-core`（0.3.x 系）。GraalJS、Batik、mermaid-cli には依存しない
- Java 17 で動作する

### 10.2 SPI の実装

| メソッド | 値・挙動 |
|---|---|
| `name()` | `"mermaid4j"` |
| `supports(String language)` | `"mermaid"` と大文字小文字を無視して一致したら `true` |
| `isAvailable()` | 常に `true` |
| `priority()` | `50`（`mmdc` の 10 より高く、`graaljs` の 100 より低い） |
| `prepare()` | 何もしない |
| `cacheKey()` | `mermaid4j/<coreVersion>/<rendererRevision>/png@2`。`coreVersion` は jar の `Implementation-Version`（取得できなければ `dev`）、`rendererRevision` は出力仕様を変えたときに上げる定数 |
| `render(DiagramRequest)` | 下記のとおり |

### 10.3 オプションの対応

`DiagramRequest.options()` のうち次のキーだけを解釈し、それ以外は無視します。

| キー | 既定値 | 変換 |
|---|---|---|
| `theme`（`DiagramRequest.THEME`） | `default` | 4 テーマ名を大文字小文字を無視して `Theme` に変換。未対応名は `DEFAULT` にフォールバック |
| `fontFamily`（`DiagramRequest.FONT_FAMILY`） | `sans-serif` | そのまま `MermaidRenderer.Builder.fontFamily` に渡す。不正値は `sans-serif` にフォールバック |
| `fontSize`（`DiagramRequest.FONT_SIZE`） | `16` | 数値として解釈し 6〜72 の範囲なら採用。それ以外は 16 にフォールバック |
| `timeout`（`DiagramRequest.timeout()`） | リクエストの値 | 正の値なら `Builder.timeout` に渡す。0 以下または null は 30 秒にフォールバックする |

- 背景色は API で上書きせず、テーマの `background` に従う（`default` / `neutral` / `forest` は白、`dark` は暗色）。PNG 倍率は常に 2.0 とする。
- アダプターは `idPrefix` を指定せず、core の既定値 `m4j` を使う。
- フォールバックが発生した場合は `System.Logger` で DEBUG レベルに記録する。md2doc4j の `DiagramRenderer` には警告を返す口がないため、変換全体の警告にはしない。

### 10.4 描画と戻り値

1. `MermaidRenderer` で 1 回だけ `render(source)` を呼ぶ。
2. `MermaidDiagram.png(2.0)` で 2 倍解像度の PNG を生成する。
3. `new RenderedDiagram(png, svg, diagram.width(), diagram.height())` を返す。
   - PNG のピクセル寸法は論理サイズの約 2 倍。
   - `width` / `height` は **論理サイズ**（SVG の `width` / `height` と同じ値）。
   - SVG は常に非 null。
4. `MermaidException` は `DiagramRenderException` にラップし、元の例外を cause に保持する。メッセージには図種、行・列、原因を含める。
5. スレッドセーフティは `MermaidRenderer` と `MermaidDiagram` に委ねる。

### 10.5 他エンジンとの共存

`md2doc4j` の `DiagramRenderer.supports` は言語名しか見ないため、v0.1 のアダプターは未対応の図種を事前に判別できません。

- `graaljs` と同居する場合、優先度 50 では `graaljs`（100）が自動選択される。`mermaid4j` を使うには描画エンジンを明示する（CLI は `--diagram-renderer mermaid4j`、Maven は `md2doc4j.diagramRenderer=mermaid4j`、Java API は `Md2Docx.builder().diagramRenderer("mermaid4j")`）か、`md2doc4j-mermaid-graaljs` をクラスパスから外す。
- `mmdc` と同居する場合、`mermaid4j`（50）が自動選択される。未対応図種では `Mermaid4jDiagramRenderer` が例外を投げ、`mmdc` への自動フォールバックは起きない。
- 図種に応じた自動フォールバックが必要になったら、md2doc4j 側の SPI 拡張を別途検討する。v0.1 では優先度を上げない。
- 対応図種が十分に増えた後も、未対応図種が残る間は優先度を上げない。上げる場合は [DECISIONS.md](DECISIONS.md) を更新する。

## 11. 非機能要件

### 11.1 動作環境

- Java 17 以降（コンパイルは `--release 17`）。プレビュー機能は使わない。
- モジュール `java.desktop` を使用する。ヘッドレス環境（`-Djava.awt.headless=true`）で動作する。
- OS 非依存。Windows と Linux の CI で検証する。

### 11.2 依存とライセンス

- `mermaid4j-core` のコンパイル・実行時依存はゼロ（JDK 以外に依存しない）。
- `mermaid4j-md2doc4j` の実行時依存は `mermaid4j-core` と `md2doc4j-core` のみ。
- テスト依存（JUnit Jupiter、AssertJ）は配布物に含めない。
- すべてのソースファイルに Apache-2.0 のヘッダーを付ける。ライセンス検査を `mvn verify` に含める。
- EPL / LGPL など Apache-2.0 と非互換なコードを実行時に含めない。ELK は使わない。

### 11.3 セキュリティ

- ネットワーク、ファイルシステム、環境変数、外部プロセス、リフレクション、スクリプトエンジンを使用しない。
- 入力中の HTML / SVG / CSS をそのまま出力しない。すべてのテキストを XML エスケープし、スタイルは許可リストで検証する。
- 出力にリンク（`<a>`、`href`）を含めない。

### 11.4 決定性・スレッドセーフティ

- 同一バージョン・同一入力・同一オプション・同一フォント環境では、SVG 文字列をバイト単位で同一にする。PNG も同一環境・同一 JDK で同一バイト列を目標とする。
- 出力順は出現順と明示的なタイブレーク（ID、出現インデックス）だけで決め、`HashMap` / `HashSet` の反復順や `Object.hashCode` に依存しない。
- レンダラーと `MermaidDiagram` は複数スレッドから同時に使える。描画ごとの可変状態はコンテキスト内に閉じ込める。
- フォント環境が異なると計測幅が変わり、座標や改行位置が変わることを許容する。SVG はテキストとフォント指定を保持するため、閲覧環境のフォントでも表示できる。

### 11.5 資源上限とタイムアウト

上限を超えた場合は `MermaidRenderException` を投げます。上限値は v0.1 では固定です。

| 対象 | 上限 |
|---|---|
| 入力長 | 1,048,576 文字 |
| フローチャートのノード数 | 2,000 |
| フローチャートのエッジ数 | 10,000 |
| シーケンス図の参加者数 | 500 |
| シーケンス図のイベント数（メッセージ、ノート、ブロック、アクティベーション指令の合計） | 10,000 |
| 円グラフのスライス数 | 1,000 |
| 論理キャンバス寸法 | 各辺 32,768 px |
| PNG ピクセル寸法 | 各辺 16,384 px、総ピクセル数 64,000,000 |
| デフォルトタイムアウト | 30 秒（`timeout` で変更可） |

- タイムアウトは `render` の開始から SVG 生成完了までに適用する。レイアウトや描画ループの安全なチェックポイントで期限を確認し、超過したら `MermaidRenderException` を投げる。
- 割り込み（`Thread.interrupt`）を検出した場合も `MermaidRenderException` を投げ、割り込み状態を復元する。

### 11.6 性能目標

暖機後の目安です。CI の合否は環境差を考慮した緩い上限で判定します。

| 処理 | 目標 |
|---|---|
| 10 ノード・15 エッジの flowchart の `render` | 25 ms 以下 |
| 100 ノード・150 エッジの flowchart の `render` | 300 ms 以下 |
| 50 メッセージの sequenceDiagram の `render` | 25 ms 以下 |
| 10 スライスの pie の `render` | 5 ms 以下 |
| 典型的な図（400×300 論理 px）の `png(2.0)` | 100 ms 以下 |

## 12. エラーと警告

### 12.1 例外

| 例外 | 発生条件 |
|---|---|
| `NullPointerException` | `render(null)` など、API 契約で null が許されない引数 |
| `IllegalArgumentException` | ビルダーの不正値、`png(scale)` の範囲外 |
| `MermaidParseException` | 構文エラー、未閉鎖ブロック、不正な数値、図種が認識できない、v0.1 未対応の構文 |
| `UnsupportedDiagramException` | 既知だが v0.1 で未対応の図種 |
| `MermaidRenderException` | タイムアウト、資源上限超過、キャンバス寸法超過、PNG 書き出し失敗 |

- `MermaidParseException` のメッセージは英語で、`line N, column M: ...` の形で位置を含める。`line` / `column` は 1 始まり。
- 例外メッセージの文面は厳密な互換性を保証しない。テストでは例外種別、行・列、必要な部分文字列を確認する。

### 12.2 警告

警告は描画を止めず、`MermaidDiagram.warnings()` に出現順で返します。行・列が特定できない場合は 0 とします。メッセージは英語です。

| コード | 意味 |
|---|---|
| `CONFIG_UNSUPPORTED` | 設定ブロックまたは構文を解釈できず無視した |
| `CONFIG_UNKNOWN_KEY` | 未知の設定キーを無視した |
| `CONFIG_VALUE_IGNORED` | 対応していない、または範囲外の設定値（`layout: elk`、`htmlLabels: true`、範囲外の `fontSize` など）を無視して既定値に戻した |
| `THEME_FALLBACK` | 未対応のテーマ名を既定テーマに置き換えた |
| `STYLE_UNSUPPORTED` | 未対応または不正なスタイルプロパティ・値を無視した |
| `HTML_IGNORED` | `<br>` 以外の HTML タグを除去した |
| `DIRECTIVE_IGNORED` | `click` や空のサブグラフなど、描画しない指定を無視した |
| `REFERENCE_UNKNOWN` | 存在しないノード・クラス・エッジ番号へのスタイル指定を無視した |
| `FONT_FALLBACK` | Java2D で指定フォントを利用できず代替フォントを使った |
| `ACTIVATION_IGNORED` | アクティブでない参加者の非アクティブ化を無視した |

## 13. テストと受入基準

### 13.1 テストの種類

- **単体テスト**: 前処理、設定、色・スタイル解析、各パーサー、テキスト計測、シーングラフ、SVG ライター、PNG ライター、アダプター。
- **構文テスト**: [SYNTAX.md](SYNTAX.md) の P0 構文を 1 項目以上カバーし、未対応構文・不正構文が失敗することを確認する。
- **レイアウト不変条件テスト**: 図種ごとの不変条件（§5）を通常ケースと固定シードのランダム生成グラフで確認する。
- **SVG スナップショット**: 固定メトリクスのダミー計測器を使い、ゴールデン SVG と比較する。更新はシステムプロパティ `-Dmermaid4j.snapshot.update=true` で行う。
- **SVG 互換性検査**: XML パース、許可要素・属性の確認、禁止要素・属性・外部参照・イベント属性の不在、ID の一意性、`width`/`height`/`viewBox` の一致。
- **PNG テスト**: ヘッドレス実行、倍率、寸法、背景色・透明、単純図形の画素、破線・パス・テキストのスモーク。
- **統合テスト**: `md2doc4j` で 3 図種を含む Markdown を docx に変換し、PNG と SVG の埋め込みを確認する。
- **決定性・スレッドセーフティ**: 同じ入力を複数回・並列に描画して SVG の一致を確認する。
- **目視確認**: 開発用ギャラリー（`target/gallery`）に SVG/PNG を出力し、Word またはブラウザで確認する。テストの合否には使わない。

### 13.2 v0.1 受入基準

以下をすべて満たしたとき `0.1.0` をリリースします。

- [ ] `mvn verify` が Windows / Linux の Java 17（ヘッドレス）で成功する（現状: Windows + JDK 21 の `--release 17` ビルドで確認。Linux CI と実 Java 17 での実行は未確認）
- [x] `mermaid4j-core` にコンパイル・実行時依存がない
- [x] ソースのライセンスヘッダー検査、Javadoc 生成、sources jar 生成が成功する
- [x] §3 の公開 API と §12 の例外・警告が実装され、Javadoc がある
- [x] 前処理・設定・優先順位・図種判定のテストが通る
- [x] `flowchart` の P0 構文、レイアウト不変条件、SVG スナップショット、PNG スモークが通る
- [x] `sequenceDiagram` の P0 構文、レイアウト不変条件、SVG スナップショット、PNG スモークが通る
- [x] `pie` の P0 構文、レイアウト不変条件、SVG スナップショット、PNG スモークが通る
- [x] 日本語・中国語などの CJK ラベルと絵文字を含む入力で、SVG が整形式で文字化けしない
- [x] 出力 SVG が §7 の禁止事項を含まず、Word と Batik で表示できる（Batik 1.20 でのラスタライズと Word での目視確認済み）
- [x] PNG がヘッドレス環境で生成でき、論理サイズと倍率が正しい
- [x] `mermaid4j-md2doc4j` が ServiceLoader で検出され、docx に PNG + SVG が埋め込まれる
- [x] `mermaid4j-md2doc4j` の描画に GraalJS / Batik / Node.js / 外部プロセスが不要である
- [x] 未対応図種と未対応構文が、行・列付きの明確な例外で失敗する
- [x] 同じ入力の反復・並列描画で SVG が一致する
- [ ] リリースノートと README の使い方が最新である（README は更新済み。バージョン `0.1.0` のリリースノートは未作成）

## 14. 将来拡張（概要）

| バージョン | 図種 | 主な機能 |
|---|---|---|
| `0.2.0` | `classDiagram` | クラス・インターフェース・列挙、メンバー、可視性、関係（継承・実現・集約・コンポジション・依存）、多重度、ラベル |
| `0.2.0` | `stateDiagram-v2` | 状態、説明、開始・終了、遷移ラベル、複合状態、並行状態は P1 |
| `0.2.0` | `erDiagram` | エンティティ、属性（型、PK、FK）、関係とカーディナリティ（鳥の足） |
| `0.3.0` | `gantt` | セクション、タスク、日付、依存関係、完了・進行中・クリティカル・マイルストーン、軸の日付書式 |
| 以降 | その他 | `mindmap`、`journey`、`gitGraph`、`timeline`、`quadrantChart`、`requirementDiagram`、`C4`、`sankey-beta`、`xychart-beta`、`block-beta`、`architecture-beta`、`packet-beta`、`kanban` など |

各図種を追加する前に、[SYNTAX.md](SYNTAX.md) と本仕様の該当節を更新し、P0/P1 を確定します。
