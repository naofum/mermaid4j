# mermaid4j 仕様

この文書は `mermaid4j` の機能・非機能仕様です。v0.1 の仕様は `0.1.0`、v0.2 の仕様は `0.2.0` で公開しています。v0.3（`0.3.0`）では `gantt` を追加し、`0.3.0` は Maven Central への公開をスキップしています。v0.4（`0.4.0`）では `sequenceDiagram` の P1 構文を追加し、`0.4.0` も Maven Central への公開をスキップしています。v0.5（`0.5.0`）では `flowchart` の P1 構文と入れ子サブグラフを追加し、`0.5.0` も Maven Central への公開をスキップしています。構文の細目は [SYNTAX.md](SYNTAX.md)、内部構造は [ARCHITECTURE.md](ARCHITECTURE.md) を参照してください。

## 1. 適用範囲

- 対象バージョン: `0.5.0`
- 対象モジュール: `mermaid4j-core`、`mermaid4j-md2doc4j`
- 対象図種: `flowchart` / `graph`、`sequenceDiagram`、`pie`、`classDiagram`、`stateDiagram-v2`、`erDiagram`、`gantt`
- 将来の図種（`journey`、`gitGraph` など）は §14 で概要のみ示す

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
| `DiagramType` | enum | `FLOWCHART`、`SEQUENCE`、`PIE`、`CLASS`、`STATE`、`ER`、`GANTT`。将来のバージョンで値が追加され得る |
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
| `title`（Front Matter のトップレベル） | 文字列 | なし | 図の上部に表示。`pie` のタイトル行、`sequenceDiagram` の `title` 行、`gantt` の `title` 行が優先 |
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
- `classDiagram` / `classDiagram-v2` → `CLASS`、`stateDiagram` / `stateDiagram-v2` → `STATE`、`erDiagram` → `ER`、`gantt` → `GANTT`（いずれも大文字小文字を無視）
- 代表的な未対応図種キーワード（`journey`、`gitGraph`、`mindmap`、`timeline`、`quadrantChart`、`requirementDiagram`、`C4Context`、`sankey-beta`、`xychart-beta`、`block-beta`、`architecture-beta`、`packet-beta`、`kanban`、`radar-beta`、`treemap-beta`、`flowchart-elk` など）→ `UnsupportedDiagramException`
- それ以外 → `MermaidParseException`（図種を認識できない）

### 4.5 タイトル

- `title` があれば図の上部中央に表示し、SVG の `<title>` 要素にも設定する。
- `pie` の `title` 行・`pie title`、`sequenceDiagram` の `title` 行、`gantt` の `title` 行がある場合は、それを Front Matter の `title` より優先する。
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

#### v0.5 で追加した P1 構文

- **入れ子サブグラフ**: 任意の深さのサブグラフ。所属はその時点で最も内側のサブグラフ、外側での再参照は外側へ移動、トップレベルでの再参照では変えない。空のサブグラフ（直接ノードも内容のある子サブグラフもない）は `DIRECTIVE_IGNORED` 警告で描画しない。
- **サブグラフ内 `direction`**: `TB` / `TD` / `BT` / `LR` / `RL`。指定したサブグラフの内部レイアウトだけに適用し、指定のないサブグラフは親の方向を引き継ぐ。
- **サブグラフ ID を端点とするエッジ**: 先に宣言されたサブグラフをエッジの端点にできる。サブグラフ自身とその子孫を結ぶエッジはエラー。入れ子のサブグラフを外側から指すエッジは、外側の境界から対象サブグラフの境界へコネクタで結ぶ。空のサブグラフを端点とするエッジは `REFERENCE_UNKNOWN` 警告で無視する。
- **サブグラフのスタイル**: サブグラフに `classDef` / `class` / `style` を適用できる。適用順はテーマ → クラス（指定順） → インラインスタイル。
- **エッジ ID**: `送信元 エッジID@ 演算子 送信先`。ID は図全体で一意で、ノード・サブグラフ ID と重複できない。`class` / `style` / `linkStyle` の対象にできる。
- **最小長**: 線の記号を重ねて層の最小長を 1〜10 で指定できる。10 を超える場合は `MermaidParseException`。
- **追加の終端の組み合わせ**: 左端 `[<ox]`、右端 `[>ox]` と実線・点線・太線のすべての組み合わせ。
- **複数 `linkStyle`**: カンマ区切りの複数番号とエッジ ID を指定できる。適用順はテーマ → `linkStyle default` → エッジのクラス → エッジの `style` → 個別 `linkStyle`。
- **エンティティコード**: `#名前;` / `#10 進番号;` を HTML タグ除去後に文字へ変換する。未知の名前・不正な番号はそのまま表示する。
- **Markdown 文字列**: 二重引用符内のバッククォート囲み文字列で、`**太字**`、`*斜体*`、`_斜体_`、エスケープ、実際の改行と `<br>`、自動折り返しに対応する。太字・斜体は別々の `<text>` 断片としてフォント属性で描く。
- **アクセシビリティ**: `accTitle` / `accDescr`（インラインまたは `{}` の複数行）。`accTitle` は SVG の `<title>`、`accDescr` は `<desc>` に出力し、視覚的なタイトルとは独立。

#### 挙動の規定

- ノードが 1 つもないフローチャートは `MermaidParseException`。
- エッジが参照する未宣言ノードは、その出現位置で暗黙に宣言する（ラベルは ID と同じ）。暗黙宣言の図形は四角。
- サブグラフ ID はノード ID と重複してはならず、図全体で一意（重複は `MermaidParseException`）。
- サブグラフを端点とするエッジは、そのサブグラフが宣言済みである必要がある。未宣言 ID は暗黙のノードとして扱われるため、後から同じ ID のサブグラフを宣言すると重複エラーになる。
- レイアウトは次の不変条件を満たす。
  - ノードの矩形は互いに重ならない。
  - サブグラフの矩形は入れ子の親子で内側に収まり、兄弟・無関係なサブグラフと重ならない。各サブグラフは直接属するノードとタイトルを内包する。
  - エッジは端点ノード以外のノードを貫通しない。
  - サブグラフを端点とするエッジは、対象サブグラフの境界（または入れ子の境界へ至るコネクタ）に接続する。
  - すべての座標は有限で、全要素がキャンバス内に収まる。
- 図形の内部に収まらないラベルは、折り返しまたは図形の拡大で対応する。テキストがあふれてはならない。

#### v0.5 の対象外（P1/P2）

- 生 HTML ラベル、インライン書式タグ（`<b>` など）、アイコン、FontAwesome、`@{ shape: ... }` の新図形構文、collapsible subgraph（P2）
- `flowchart-elk`、ELK レイアウト（対象外）

### 5.2 Sequence Diagram（`sequenceDiagram`）

#### 必須構文（P0）

- タイトル: `title <テキスト>` または `title: <テキスト>` 行。Front Matter の `title` より優先する。
- 参加者: `participant`、`actor`、`as` による別名。明示宣言とメッセージ・ノートでの暗黙宣言。列順は最初の出現順。
- メッセージ: `->`、`-->`、`->>`、`-->>`、`-x`、`--x`、`-)`、`--)`、`<<->>`、`<<-->>`。ラベルは最初の `:` 以降の文字列（ラベル内の追加の `:` を許す）。双方向矢印 `<<->>` / `<<-->>` は両端に塗りつぶし矢印を描く。
- 自己メッセージ（`A->>A: ...`）。双方向の自己メッセージはループ開始点にも矢印を描く。
- アクティベーション: メッセージ矢印直後の `+` / `-`、および `activate` / `deactivate`。
  - `+` はメッセージ到着時に対象の参加者をアクティブにする。
  - `-` はメッセージ送信時（そのメッセージの高さ）に送信元の参加者を非アクティブにする。
  - `activate` は現在位置から、`deactivate` は現在位置まで。入れ子のアクティブ化はバーの横方向のオフセットで表す。
  - アクティブでない参加者の `deactivate` は無視して `ACTIVATION_IGNORED` 警告を出す。
  - 図の終端または参加者の破棄位置でアクティブなままのバーは、その位置で閉じる。
- メッセージの矢印は、送信元・送信先がその時点でアクティベーション中なら、有効なアクティベーションバー全体の外形のうち相手側を向く端を端点にする（相手が右なら送信元の右端・送信先の左端、相手が左なら送信元の左端・送信先の右端）。入れ子のバーがある場合は、その時点で有効な全バーの外接範囲を使う。自己メッセージは有効なバーの右端から右へループし、ラベルもそれに合わせて右へ移動する。
- ノート: `Note left of`、`Note right of`、`Note over`。複数参加者にまたがる `Note over A,B:` を含む。`<br>` 系で改行。
- ブロック: `loop`、`alt` / `else`、`opt`、`par` / `and`、`critical` / `option`、`break`。入れ子と複数の `else` / `and` / `option` を許す。`end` で閉じる。
- 背景矩形: `rect <色>` ... `end`。色付き背景を参加者列全体（入れ子は 8 px ずつ内側）に描画し、`rect` はメッセージ・ノート・ブロック・`rect` を内包できる。
- 参加者グループ: `box [色] [タイトル]` ... `end`。`box` 内で宣言した `participant` / `actor` をグループ化し、列範囲を覆う背景とタイトルを描く。`box` は入れ子にできず、参加者宣言のみを含む。
- 生成と破棄: `create participant|actor ID [as 表示名]` の直後のメッセージで参加者を生成し、上端ヘッダーの代わりに生成メッセージの位置へ参加者ボックスを描く。`destroy ID` でライフラインを終端し X 印を描き、下端ヘッダーを省略する。破棄後の参照はエラー。
- 自動採番: `autonumber` で有効化、`autonumber off` で無効化。`autonumber <開始値> [<増分>]` で 0 以上（増分は正）の小数 2 桁までの開始値・増分を指定できる。開始値は既定 1、増分は既定 1。メッセージラベルの先頭に番号を表示し、`autonumber` の再実行で開始値にリセットする。
- 参加者の図形は上下両端に描く（四角、または actor の棒人間＋ラベル）。生成された参加者は上端を生成位置に描き、破棄された参加者は下端を描かない。

#### 挙動の規定

- 参加者が 1 人もいない図は `MermaidParseException`。
- 宣言済み参加者の再宣言は別名と種別を更新し、列位置は変えない。
- ノート・メッセージで参照した未宣言の参加者は、その出現位置で暗黙に宣言する。
- 対応するブロックのない `else` / `and` / `option`、対応する開始のない `end`、閉じられていないブロックは `MermaidParseException`。
- `create` の直後が対象を送信先とするメッセージでない場合、送信元と送信先が同じ生成メッセージ、既存参加者の再生成、未知の参加者・破棄済み参加者への参照は `MermaidParseException`。
- `box` の入れ子、`box` 内の参加者宣言以外の文、色として解釈できない `rect`、閉じられていない `rect` / `box` は `MermaidParseException`。
- レイアウトは次の不変条件を満たす。
  - 参加者の列は最初の出現順に左から右へ並ぶ。
  - イベントは入力順に上から下へ並び、各メッセージは水平である。
  - ブロック枠（`loop` / `alt` / `opt` / `par` / `critical` / `break`）は図の参加者全体の範囲を囲み、入れ子の枠は外側の枠の内側に収まる。フレームの見出し・区切りラベルはライフラインやアクティベーションバーより前面に描かれ、隠れない。
  - `rect` の背景矩形は対応するイベント範囲を含み、入れ子の `rect` は外側の `rect` の内側に収まる。描画順は `box` 背景 → フレーム背景 → `rect` 背景 → ライフライン → アクティベーションバー → メッセージ → ノート → フレームラベル → 参加者ヘッダーとし、背景同士が隠れないようにする。
  - `box` の背景矩形は所属参加者の列範囲とヘッダー行を含み、最も背面に描く。`box` のタイトルは上端のタイトル帯に収まり、ライフラインと重ならない。
  - 生成された参加者のボックスは生成メッセージの高さにあり、矢印はボックスの端で止まる。破棄された参加者のライフラインは破棄位置で終わり、X 印が描かれる。
  - ラベル、ノート、アクティベーションバー、枠、`rect`、`box` が重なって読めなくならないよう、列間・上下の余白を必要な分だけ広げる。
  - 全要素がキャンバス内に収まる。

#### v0.4 の対象外（P1/P2）

- セミコロンで区切った複数文、半矢印・中央接続などの新しい矢印（P1。明示的な構文エラー）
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

### 5.4 Class Diagram（`classDiagram`）

#### 必須構文（P0）

- ヘッダー: `classDiagram` または `classDiagram-v2`（大文字小文字を無視）。
- 方向: `direction TB` / `BT` / `LR` / `RL`。省略時は `TB`。
- クラス宣言: `class Name`、`class Name { ... }`（複数行の本体）、単一行の `class Name { メンバー }`。`Name : メンバー` 形式でもクラスを暗黙に宣言する。関係やメンバーで暗黙に現れたクラスも宣言済みとして扱う。
- クラス名は識別子。ジェネリクス表記（`Square~Shape~`）は文字列としてそのまま扱う。
- 注釈: `<<interface>> Name` の行、またはクラス本体内の `<<interface>>` 行。`<<enumeration>>`、`<<abstract>>` など任意の `<<...>>` を注釈として受け付け、クラス枠の上部に `«...»` として表示する。
- メンバー:
  - 先頭の可視性記号 `+`（public）、`-`（private）、`#`（protected）、`~`（package）を認識する。
  - `(` を含むメンバーはメソッド、それ以外は属性として区別し、それぞれ属性区画・メソッド区画に表示する。
  - 可視性記号を除いた残り（型、名前、引数、戻り値、`$` / `*` の分類子、`~T~` のジェネリクスを含む）は文字列として表示する。
  - 属性・メソッドの区画は、その区画に 1 つ以上メンバーがある場合だけ描く。
- 関係: `左クラス [左マーカー] ("--" | "..") [右マーカー] 右クラス` の形。
  - マーカーは `<|` / `|>`（空心三角）、`*`（塗りつぶし菱形）、`o`（空心菱形）、`<` / `>`（開いた矢印）で、左右の有無を組み合わせられる。
  - 標準的な関係（`<|--`、`*--`、`o--`、`-->`、`--`、`..>`、`..|>`、`..`）と、その逆方向・双方向の書き方（`--|>`、`--*`、`--o`、`<--`、`<..`、`<|..`、`<|--|>`、`<-->` など）を同じ規則で扱う。
  - 多重度: 左クラスの後ろと、関係演算子の後ろ・右クラスの前に、二重引用符付きの文字列（例: `"1"`、`"0..*"`、`"many"`）を任意で書ける。
  - ラベル: 右クラスの後ろに `: ラベル` を任意で書ける。ラベル内の追加の `:` は保持する。
  - 関係は宣言順に保持し、同じクラス対の複数関係も別々に描く。
- すべてのクラス・関係・多重度・ラベルは出現順を保ち、入力を省略しても暗黙クラスを作る。クラスが 1 つもない図は `MermaidParseException`。

#### 挙動の規定

- クラス枠は「注釈（あれば）＋クラス名」「属性区画（あれば）」「メソッド区画（あれば）」を水平線で区切って描く。クラス名は太字中央揃え、メンバーは左揃え。
- 関係線は左右のクラス端点間を滑らかな曲線で結び、左マーカーは左端点、右マーカーは右端点の境界上に描く。空心三角・菱形はテーマの背景色で塗り、塗りつぶし菱形は線色で塗る。関係線はマーカーの内側で止める。
- 多重度と関係ラベルは背景付き（多重度は小さな背景）で経路に沿って配置し、クラス枠と重ならない候補を選ぶ。
- レイアウトは次の不変条件を満たす。
  - クラス枠は互いに重ならない。
  - 関係線の端点はクラス枠の境界上にあり、マーカーは端点の内側に収まる。
  - すべてのクラス・関係・ラベルがキャンバス内に収まる。
- クラス名・メンバー・ラベルはプレーンテキストとして扱い、XML エスケープだけを行う（`List<String>` のようなジェネリクスを HTML タグとして除去しない）。

#### v0.2 の対象外（P1/P2）

- `namespace`、クラスエイリアス（`class A["Label"]`）、`note`、ルーロップ（`()--`）、`cssClass` / `style` / `classDef`、自己関係（P1）
- 関係ラベル内の Markdown 書式、`click` / `link` / `callback` などのインタラクティブ指定（P2。明示エラーまたは警告）

### 5.5 State Diagram（`stateDiagram-v2`）

#### 必須構文（P0）

- ヘッダー: `stateDiagram-v2` または `stateDiagram`（大文字小文字を無視）。
- 方向: `direction TB` / `BT` / `LR` / `RL`。トップレベルと複合状態の内部で指定でき、省略時は `TB`。
- 状態:
  - 遷移に現れた ID は暗黙に宣言される。
  - `state Id` で明示宣言する。
  - `state "説明" as Id` で表示名付きの状態を宣言する。
  - `Id : 説明` で状態の表示名を説明に更新する（宣言前でもよく、その場合は状態を宣言して表示名を設定する）。
  - 状態 ID は図全体で一意でなければならない。重複は `MermaidParseException`。
- 遷移: `送信元 --> 送信先 [: ラベル]`。送信元・送信先は状態 ID または `[*]`。ラベルは最初の `:` 以降の残り全体で、追加の `:` を保持する。
  - 遷移は同じスコープ（トップレベルまたは同じ複合状態の内部）に属する状態間でのみ結べる。別スコープの状態を参照した場合は未対応の構文エラーとする（P1）。
  - 自己遷移（`Id --> Id`）を描ける。
  - 同じ状態対への複数遷移は別々に描く。
- 開始・終了: 各スコープで `[*]` を遷移の送信元に書くと塗りつぶし円の開始疑似状態、送信先に書くと二重円の終了疑似状態を 1 つずつ必要に応じて作る。`[*] --> A` と `B --> [*]` は同じスコープの開始・終了を共有する。
- 複合状態: `state Id { ... }` で内部に状態・遷移・入れ子の複合状態・`direction` を書ける。`}` で閉じる。説明（`Id : 説明` や `state "説明" as Id`）を事前に付けてから複合状態を宣言できる。入れ子は任意の深さに対応する。
- ノート: 次の 2 形式を `note right of 状態ID` と `note left of 状態ID` にだけ対応する。
  - インライン形式: `note right of State : テキスト`
  - ブロック形式: `note right of State` の後に本文行を書き、`end note` で閉じる。
  - 対象の状態は現在のスコープに存在しなければ暗黙に宣言する。ノートのテキストは `<br>` 系とブロック内の改行で複数行にできる。
- コメントは前処理で行全体の `%%` コメントを除去する（v0.1 と同じ。行末コメントは未対応）。

#### 挙動の規定

- 通常の状態は角丸の矩形、複合状態はタイトル帯を持つ外枠で描く。開始は小さな塗りつぶし円、終了は外円と内側の塗りつぶし円で描く。
- 遷移は送信元・送信先の境界上を端点とする滑らかな曲線で描き、送信先側に矢印を付ける。自己遷移は状態の右側（横方向の図では下側）にループを描き、ラベルを外側に置く。
- 複合状態は、その内部の状態・遷移・ノートを再帰的にレイアウトした結果をタイトル帯の下に内包する。親スコープでは複合状態を 1 つのノードとして扱い、親スコープの遷移は複合状態の境界に接続する。別スコープ間の遷移は P1 のためコネクタは描かない。
- ノートは対象状態の左右に 14 px の間隔で置き、状態と同じ高さ方向の中央に揃える。ノートがはみ出す場合はレイアウト上のノード占有幅・高さを広げて隣の状態と重ならないようにする。
- レイアウトは次の不変条件を満たす。
  - 同じスコープの状態（複合状態を含む）の枠は互いに重ならない。
  - 入れ子の複合状態の枠は外側の枠の内側に収まる。
  - 遷移の端点は状態の境界上にあり、全要素がキャンバス内に収まる。

#### v0.2 の対象外（P1/P2）

- 複合状態の境界をまたぐ遷移（内部状態から外部状態へ、またはその逆）、`<<choice>>` / `<<fork>>` / `<<join>>`、並行状態（`--` 区切り）、`note over`、状態のスタイル指定、行末コメント（P1）

### 5.6 ER Diagram（`erDiagram`）

#### 必須構文（P0）

- ヘッダー: `erDiagram`。方向: `direction TB` / `BT` / `LR` / `RL`（省略時 `TB`）。
- エンティティ: 英数字・Unicode・`_`・`-` を含む裸の名前、または空白や記号を含められる二重引用符付きの名前。単独行 `Entity` または属性ブロック `Entity { ... }` で宣言し、関係に現れた名前も暗黙に宣言する。
- 属性: 属性ブロック内の 1 行に `型 名前 [キー] ["コメント"]` を書く。
  - 型は英字で始まり、英数字・`_`・`-`・`()`・`[]`・末尾の `?` を含められる。名前も同様の形式とする。
  - キーは `PK`、`FK`、`UK` をカンマ区切りで複数指定できる（例: `PK, FK`）。
  - コメントは行末の二重引用符付き文字列。コメント内に二重引用符は書けない。
  - 型と名前が 2 つ未満の行、不正なキー、閉じられていないコメントは `MermaidParseException`。
- 関係: `左エンティティ <左基数><線><右基数> 右エンティティ [: ラベル]`。
  - 基数（左側の標準表記 / 右側の標準表記）: `|o` / `o|`（0 または 1）、`||` / `||`（ちょうど 1）、`}o` / `o{`（0 以上）、`}|` / `|{`（1 以上）。左右いずれの表記も各辺で受理し、意味は表記から決める。
  - 線: `--`（識別、実線）、`..`（非識別、破線）。
  - ラベルは省略可能。`:` 以降の残り全体をラベルとし、前後を二重引用符で囲んだ場合は外側の引用符を除いて表示する。追加の `:` は保持する。
  - 同じエンティティ対の複数関係は別々に描く。自己関係（左右が同じエンティティ）は P1 として未対応エラーにする。
- 属性ブロックは複数行で `}` までを本体とする。ブロック内の空行は無視する。閉じられていないブロックは `MermaidParseException`。
- エンティティが 1 つもない図は `MermaidParseException`。

#### 挙動の規定

- エンティティ枠は、タイトル（エンティティ名、太字中央揃え）と、属性がある場合は区切り線の下に属性行を左揃えで並べる。エンティティのエイリアスや属性の Markdown 書式は扱わない。
- 属性行は「型」「名前」「キー（あれば）」「コメント（あれば）」を列として整列する。キーはカンマと空白で区切って指定順に表示し、コメントは外側の二重引用符を除いて表示する。
- 関係線は左右のエンティティ端点を滑らかな曲線で結び、`--` は実線、`..` は破線にする。関係ラベルは背景付きで経路に沿って配置し、エンティティ枠と重ならない候補を選ぶ。
- 基数記号は端点の外側（エンティティと線の間）に、端点へ向かう接線方向に沿って描く。
  - ちょうど 1: 2 本の垂直の刻み線
  - 0 または 1: 小さな空心円と 1 本の刻み線
  - 0 以上: 鳥の足（3 本の枝）と小さな空心円
  - 1 以上: 鳥の足（3 本の枝）と 1 本の刻み線
  - 線本体は基数記号の内側で止める。
- レイアウトは次の不変条件を満たす。
  - エンティティ枠は互いに重ならない。
  - 関係線の端点はエンティティ枠の境界上にあり、基数記号は端点の外側に収まる。
  - すべてのエンティティ・関係・ラベルがキャンバス内に収まる。

#### v0.2 の対象外（P1/P2）

- エンティティエイリアス（`p[Person]`、`a["Customer Account"]`）、基数の単語別名（`only one`、`zero or more`、`many(0)`、`1+` など）、`to` / `optionally to` の識別・非識別キーワード、Markdown 書式、エンティティのスタイル指定（`:::class`）、自己関係（P1）

### 5.7 新図種の共通仕様（v0.2）

- 3 図種とも、Front Matter の `title` を図の上部に表示し、SVG の `<title>` 要素に設定する。図固有のタイトル行は持たない。
- テーマ、フォント、背景色、SVG ID 接頭辞、タイムアウト、SVG/PNG 出力、警告・例外の枠組みは v0.1 と共通とする。
- 図固有の追加スタイル指定（クラス図の `cssClass`、状態図のクラス、ER の `:::class` など）は v0.2 では未対応とし、該当する構文は明示的なエラーにする。
- 資源上限（v0.2 で追加）: クラス図はクラス 1,000・関係 5,000、状態図は状態 1,000・遷移 5,000、ER 図はエンティティ 1,000・関係 5,000。上限超過は `MermaidRenderException`。

### 5.8 Gantt（`gantt`、v0.3）

#### 必須構文（P0）

- ヘッダー: `gantt`（大文字小文字を無視、追加トークンなし）。
- コメント: 前処理で除去される行頭の `%%` 行に加え、`gantt` の本文では `axisFormat` 行を除き、行中の最初の `%%` 以降をコメントとして無視する（`axisFormat` の `%%` は `%` リテラル）。
- タイトル: `title <テキスト>` 行。Front Matter の `title` より優先する。空ならタイトルなし。
- `dateFormat <形式>`: タスクの開始・終了・除外日付の入力形式。省略時は `YYYY-MM-DD`。トークンは `YYYY`（4 桁年）、`YY`（2 桁年、2000+YY）、`MM` / `M`（2 桁 / 1〜2 桁月）、`DD` / `D`（2 桁 / 1〜2 桁日）、`HH`（時）、`mm`（分）、`ss`（秒）。その他の文字はリテラル。`YYYY` / `YY` のいずれか、月、日のトークンがそれぞれ 1 つ必須で、時は省略時に 00:00:00 とみなす。重複指定は最後の指定を全体に適用する。
- `axisFormat <形式>`: 軸ラベルの書式。省略時は `%Y-%m-%d`。トークンは `%Y`（4 桁年）、`%y`（2 桁年）、`%m`（2 桁月）、`%d`（2 桁日）、`%e`（空白詰め日）、`%b`（英語短縮月名）、`%B`（英語月名）、`%a`（英語短縮曜日）、`%H`（時）、`%M`（分）、`%S`（秒）、`%%`（`%` リテラル）。その他の `%X` は未対応構文エラー。月名・曜日は英語ロケールで固定する。重複指定は最後の指定を全体に適用する。
- 除外日: `excludes <トークン>...` 行を複数指定でき、内容を加算する。トークンは `weekends`（土日）、英語の曜日名 `sunday`〜`saturday`（大文字小文字を無視）、`dateFormat` に従う日付。全 7 曜日を除外するとエラー。除外日は時間軸から幅 0 として圧縮され、曜日・日付の除外を反映した「稼働時間軸」でタスク期間と目盛りを計算する。
  - 期間の単位は `ms` / `s` / `m` / `h` / `d` / `w`。小数点以下も可（ミリ秒へ四捨五入）。1 日 = 24 稼働時間、1 週 = 7 日。`M` / `y` は P1 として未対応エラー。
  - タスク開始が除外日にあたる場合は、時刻を保ったまま次の稼働日へ進める。
  - 期間は稼働時間軸の経過時間として加算する。明示的な終了日時はそのまま稼働時間軸へ写像する。
- セクション: `section <名前>` で以降のタスクをグループ化する。名前は空にできない。最初の `section` より前のタスクは名前なしの既定セクションに属する。セクションは宣言順を保ち、タスクを持たないセクションもヘッダー行だけ描く。
- タスク: `タイトル : メタデータ` を 1 行で書く。`:` は最初の 1 個を区切りとし、タイトルは空にできない。メタデータは `,` 区切りの空でない項目列。
  - 先頭に任意でタグを複数指定できる（`done`、`active`、`crit`、`milestone`、大文字小文字を無視、任意の順・組み合わせ）。タグは他のメタデータより前に置く必要がある。
  - タグの後ろの項目数は 1〜3。
    - 1 項目: `<終了>`。開始は直前のタスクの終了（直前タスクがなければエラー）。
    - 2 項目: `<開始>`、`<終了>`。
    - 3 項目: `<タスクID>`、`<開始>`、`<終了>`。ID は `[A-Za-z_][A-Za-z0-9_-]*` で、同じ ID の重複はエラー。
  - `<開始>` は `dateFormat` に従う明示日時、または `after <ID> [<ID>...]`。`after` はすでに宣言済みのタスク ID のみ参照でき、開始は参照タスクの終了の最大値になる（同じ ID の重複参照は最初の 1 回だけ依存関係に残す）。
  - `<終了>` は期間（例: `3d`、`1.5d`、`4h`）、`dateFormat` に従う明示日時。`until <ID>` は P1 として未対応エラー。
  - タスクはセクションをまたいで文書順に解決され、直前タスクはセクションをまたいだ直前のタスクとする。
  - 期間が 0 のタスクは `milestone` タグがある場合だけ許す。マイルストーン以外は終了が開始より後でなければエラー。明示終了日時も同様。
  - `after` による参照は依存矢印として描く。順序だけを暗黙に決める直前タスク由来の依存矢印は描かない。
- タスクが 1 つもない図は `MermaidParseException`。

#### 挙動の規定

- 内容は上段の時間軸、左列のラベル列、右側のタイムラインで構成する。左列幅はタスク名・セクション名の最大幅 + 左右 12 px、最小 120 px。タイムライン幅は稼働日数 × 34 px を 360〜1400 px に収めた値とし、時間軸の両端に 24 px の内側余白を取る。
- 行は文書順に、名前付きセクションのヘッダー行（セクション名を太字左揃え、テーマのクラスタ色の帯）とタスク行（タスク名を左揃え、行背景を交互に薄く塗る）を並べる。行の高さはテキストブロックに応じてタスクは最小 30 px、セクションは最小 24 px。
- 時間軸は稼働時間軸上の等間隔な目盛りを自動選択し（ラベル幅とプロット幅から間隔を決め、最大 12 個程度）、目盛り線をタイムライン全体へ引き、`axisFormat` で整形したラベルを上段に置く。目盛りラベルはプロット領域からはみ出さないよう左右端で寄せる。
- タスクバーは開始・終了を稼働時間軸で写像した位置に描く。通常はテーマのノード色、`done` は完了色、`active` は進行中色、`crit` はクリティカル色（未指定の塗りを置き換え、ストロークを強調）。`milestone` は開始位置（明示終了が同じでない場合も開始位置）に菱形を描く。
- 依存矢印は先行タスクの終了位置（通常バーは右端、マイルストーンは菱形の右端）から後続タスクの開始位置（通常バーは左端、マイルストーンは菱形の左端）へ直角の折れ線で引き、後続側に開いた矢印を付ける。後続の開始が先行の終了直後の場合は後続バーの左上に回り込む。先行が複数あればそれぞれ描く。
- レイアウトは次の不変条件を満たす。
  - タスクバー・マイルストーン・軸ラベルを含む全要素がキャンバス内に収まる。
  - タスクバーの左右端は開始・終了の写像位置と一致し、マイルストーンの中心は開始位置と一致する。
  - タスク行・セクション行の矩形は互いに重ならず、タスクバーは対応する行の内側に収まる。
- タスク名・セクション名は共通のテキスト正規化（`<br>` 改行、HTML タグ除去と警告、CJK・絵文字、XML エスケープ）に従う。
- 資源上限（v0.3 で追加）: タスク数 1,000、稼働時間軸の日数換算で 36,500 日（100 年）。上限超過は `MermaidRenderException`。

#### v0.3 の対象外（P1/P2）

- `until` 依存、期間単位 `M` / `y`、未定義のタスク ID への前方参照（P1）
- `tickInterval`、`weekend friday` / `weekend saturday`、`todayMarker`、`inclusiveEndDates`、`topAxis`、`displayMode`、`excludes weekdays`、`dateFormat X`（Unix 時刻）（P1）
- タスク・セクションの CSS クラス／スタイル指定（`classDef`、`class`、`style`、`:::`、`click`、リンク）、インタラクティブ機能、アニメーション（P2）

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

- 要素: `svg`、`title`、`desc`、`g`、`rect`、`circle`、`ellipse`、`line`、`polyline`、`polygon`、`path`、`text`、`tspan` のみ。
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
- 適用順は「テーマの既定 → `classDef`（クラス指定順） → `style`（インライン）」の順で、後勝ち。`classDef` の同名再定義は後勝ち。存在しないクラス・ノード・サブグラフ・エッジへの指定は `REFERENCE_UNKNOWN` 警告。
- サブグラフにも同じ規則でスタイルを適用できる（`fill`、`stroke`、`stroke-width`、`stroke-dasharray`、`color`、`font-*`、`opacity` 系）。

### 9.3 エッジスタイル

- `linkStyle default ...` は全エッジの既定スタイル、`linkStyle <対象>[,<対象>...] ...` は 0 始まりのエッジ番号またはエッジ ID に対する上書きです。
- エッジに適用する順序は「テーマ → `linkStyle default` → `class`（指定順） → `style`（インライン） → 個別 `linkStyle`」で、後勝ちです。
- ノードと同様のプロパティのうち、線に意味のある `stroke`、`stroke-width`、`stroke-dasharray`、`opacity`、`stroke-opacity`、`color` を適用します。`classDef` 経由で他のプロパティが書かれていても無視します。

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
| クラス図のクラス数・関係数 | 1,000・5,000 |
| 状態図の状態数・遷移数 | 1,000・5,000 |
| ER 図のエンティティ数・関係数 | 1,000・5,000 |
| Gantt のタスク数 | 1,000 |
| Gantt の稼働時間軸の日数換算 | 36,500 日（100 年） |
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
- **統合テスト**: `md2doc4j` で 7 図種を含む Markdown を docx に変換し、PNG と SVG の埋め込みを確認する。
- **決定性・スレッドセーフティ**: 同じ入力を複数回・並列に描画して SVG の一致を確認する。
- **目視確認**: 開発用ギャラリー（`target/gallery`）に SVG/PNG を出力し、Word またはブラウザで確認する。テストの合否には使わない。

### 13.2 v0.1 受入基準

以下をすべて満たしたとき `0.1.0` をリリースします。

- [x] `mvn verify` が Windows / Linux の Java 17（ヘッドレス）で成功する（GitHub Actions の Windows / Linux・Java 17 で成功）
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
- [x] リリースノートと README の使い方が最新である

## 14. 将来拡張（概要）

| バージョン | 図種 | 主な機能 |
|---|---|---|
| `0.2.0` | `classDiagram` | クラス・インターフェース・列挙、メンバー、可視性、関係（継承・実現・集約・コンポジション・依存）、多重度、ラベル |
| `0.2.0` | `stateDiagram-v2` | 状態、説明、開始・終了、遷移ラベル、複合状態、並行状態は P1 |
| `0.2.0` | `erDiagram` | エンティティ、属性（型、PK、FK）、関係とカーディナリティ（鳥の足） |
| `0.3.0` | `gantt` | セクション、タスク、日付、依存関係、完了・進行中・クリティカル・マイルストーン、軸の日付書式 |
| 以降 | その他 | `mindmap`、`journey`、`gitGraph`、`timeline`、`quadrantChart`、`requirementDiagram`、`C4`、`sankey-beta`、`xychart-beta`、`block-beta`、`architecture-beta`、`packet-beta`、`kanban` など |

各図種を追加する前に、[SYNTAX.md](SYNTAX.md) と本仕様の該当節を更新し、P0/P1 を確定します。
