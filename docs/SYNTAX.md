# 対応する Mermaid 構文

対象は Mermaid 12.x の一般的な構文です。v0.1 の 3 図種（`flowchart` / `graph`、`sequenceDiagram`、`pie`）、v0.2 の 3 図種（`classDiagram`（`classDiagram-v2` を含む）、`stateDiagram-v2`（`stateDiagram` を含む）、`erDiagram`）、v0.3 の `gantt`、v0.4 の `sequenceDiagram` P1 構文に加え、v0.5 開発版では `flowchart` の P1 構文（入れ子サブグラフ、サブグラフ内 `direction`、サブグラフ ID へのエッジ、サブグラフ / エッジ ID のスタイル、最小長、追加の矢印組み合わせ、複数 `linkStyle`、エンティティコード、Markdown 文字列、`accTitle` / `accDescr`）を実装します。

v0.1〜v0.4 の構文はそのまま維持します。

## 0. 凡例

| 区分 | 意味 |
|---|---|
| P0 | v0.1 で対応する必須構文 |
| P1 | v0.2 以降で対応する拡張。v0.1 では未対応の構文エラーになる |
| P2 | 当面対象外。無視・警告・エラーのいずれかになる |

Mermaid の構文として妥当でも、P0 にないものを黙って別の意味に解釈することはありません。未対応の構文は、原則として該当行・列を示す `MermaidParseException` になります。

## 1. 共通構文

### 1.1 コメントと空行

行頭（空白を除く）が `%%` の行はコメントです。`%%{ ... }%%` は init ディレクティブです（1 行でも複数行でも可）。行の途中の `%%` はコメントになりません。

```mermaid
%% これはコメント
flowchart LR
  A --> B
```

### 1.2 Front Matter

入力の先頭が `---` 行で始まる場合、次の `---` 行までを Front Matter として扱います。

```mermaid
---
title: 処理の流れ
config:
  theme: forest
  flowchart:
    curve: linear
---
flowchart LR
  A --> B
```

- 対応するトップレベルキーは `title` と `config` のみです（P0）。
- `config` の対応キーは §1.4 の表のとおりです。
- 未知のキーは警告、解釈できない Front Matter はブロック全体を無視して警告になります。
- 閉じる `---` がない場合は `MermaidParseException`。

### 1.3 init ディレクティブ

```mermaid
%%{init: {'theme': 'dark', 'flowchart': {'curve': 'stepBefore'}}}%%
flowchart TB
  A --> B
```

- オブジェクトリテラルのサブセット（文字列、数値、真偽値、入れ子オブジェクト）のみ解釈します（P0）。
- キーは単一引用符・二重引用符・引用符なしのいずれも可。
- 変数、関数呼び出し、テンプレートリテラル、式は解釈しません。該当するブロックは無視して `CONFIG_UNSUPPORTED` 警告を出します。
- 複数の init ディレクティブは出現順にマージします。

### 1.4 設定キー（P0）

| キー | 値 | 既定値 |
|---|---|---|
| `title`（Front Matter） | 文字列 | なし |
| `theme` | `default` / `neutral` / `forest` / `dark` | `default` |
| `fontFamily` | フォントファミリのリスト | `sans-serif` |
| `fontSize` | 6〜72 | `16` |
| `flowchart.curve` | `basis` / `linear` / `step` / `stepBefore` / `stepAfter` | `basis` |
| `flowchart.wrappingWidth` | 0 または 40〜2000 | `200` |
| `flowchart.htmlLabels` | `false` のみ | `false` |
| `layout` | `dagre` のみ | `dagre` |

API で明示したテーマ・フォント・フォントサイズは、ソース内設定より優先されます。`layout: elk` や `flowchart.htmlLabels: true` は無視して警告を出します。

### 1.5 改行とテキスト

- ラベル内の `<br>`、`<br/>`、`<br />` は改行として扱います（P0）。
- 引用符付きラベル内の実際の改行も改行として扱います（P0）。
- `<br>` 以外の HTML タグは表示せず、内側のテキストを残して `HTML_IGNORED` 警告を出します（P0）。
- 連続する空白・タブは 1 つの空白にまとめます（P0）。

## 2. Flowchart / Graph

### 2.1 ヘッダーと方向

```
flowchart LR
graph TD
```

| 方向 | 意味 |
|---|---|
| `TB` / `TD` | 上から下 |
| `BT` | 下から上 |
| `LR` | 左から右 |
| `RL` | 右から左 |

- ヘッダーは `flowchart` または `graph`（大文字小文字を無視）。
- 方向を省略した場合は `TB`。
- ヘッダー行の後は、改行または引用符・括弧の外の `;` で文を区切ります。

### 2.2 ノード

```
flowchart LR
  id[ラベル]
  plainLabel
  quoted["括弧や記号を含むラベル"]
```

- ノード ID は英数字、`_`、`-` などを含む Mermaid の通常の識別子です。エッジ記号と曖昧になる ID は避けてください。
- ラベルは裸の文字列または二重引用符で囲んだ文字列です。引用符付きラベルでは `[`、`]`、`(`、`)`、`{`、`}` などをラベル内に含められます。
- 同じ ID を再宣言すると、ラベルと図形を更新します。出現順は最初の宣言のままです。

#### 図形（P0）

| 記法 | 図形 |
|---|---|
| `A[テキスト]` | 四角 |
| `A(テキスト)` | 角丸四角 |
| `A([テキスト])` | スタジアム形 |
| `A[[テキスト]]` | サブルーチン（左右に二重線） |
| `A[(テキスト)]` | 円柱（データベース） |
| `A((テキスト))` | 円 |
| `A(((テキスト)))` | 二重円 |
| `A{テキスト}` | 菱形 |
| `A{{テキスト}}` | 六角形 |
| `A[/テキスト/]` | 平行四辺形（右傾斜） |
| `A[\テキスト\]` | 平行四辺形（左傾斜） |
| `A[/テキスト\]` | 台形（上辺が短い） |
| `A[\テキスト/]` | 台形（下辺が短い） |
| `A>テキスト]` | 非対称（左が尖った旗形） |

上記の表で、テキスト部分は実際のラベルに置き換えてください。`A[/テキスト\]` と `A[\テキスト/]` のように見た目が似た記法は、開始と終了のスラッシュの向きで区別されます。

### 2.3 エッジ

#### 線と終端（P0）

| 記法 | 線 | 終端 |
|---|---|---|
| `-->` | 実線 | 矢印 |
| `---` | 実線 | なし |
| `-.->` | 点線 | 矢印 |
| `-.-` | 点線 | なし |
| `==>` | 太線 | 矢印 |
| `===` | 太線 | なし |
| `--o` | 実線 | 円 |
| `--x` | 実線 | クロス |
| `<-->` | 実線 | 両端に矢印 |
| `o--o` | 実線 | 両端に円 |
| `x--x` | 実線 | 両端にクロス |
| `~~~` | 不可視 | なし（レイアウトにのみ参加） |

#### 追加の終端と最小長（P1）

- 左端の記号 `<`（矢印）、`o`（円）、`x`（クロス）と、右端の記号 `>`（矢印）、`o`（円）、`x`（クロス）を、実線 `-`・太線 `=`・点線 `-.` と自由に組み合わせられます（例: `<-.->`、`o-->`、`x==x`、`o-.->`、`<==>`）。左端だけ（`<--`）、右端だけ（`--o`）、両端なし（`---`）も書けます。
- 線の記号を余分に重ねると、そのエッジの最小長（層の数）を指定できます。長さは 1〜10 です。`--->` / `---->` は 2 / 3、`-..->` は 2、`===>` は 2 です。長さ 1 を超える長さは 10 を上限とし、超える場合は `MermaidParseException` になります。
- インラインラベルでは、閉じる側の記号で長さを指定します（例: `B -- No ----> E`）。

#### エッジ ID（P1）

```mermaid
flowchart LR
  A e1@--> B
  B e2@-- ラベル --> C
  linkStyle e1 stroke:#d32f2f,stroke-width:2px
  style e2 stroke:#1565c0
```

- 送信元ノードの後に `エッジID@` を置いて演算子を続けます。エッジ ID は `[A-Za-z_][A-Za-z0-9_-]*` で、図全体で一意かつノード・サブグラフ ID と重複しない必要があります。
- エッジ ID は `linkStyle` / `style` / `class` の対象にできます（後述）。

#### ラベル

```mermaid
flowchart LR
  A -->|パイプ記法| B
  B -.->|点線| C
  C ==>|太線| D
  D -- インライン記法 --> E
  E -. 点線のラベル .-> F
  F == 太線のラベル ==> G
```

- エッジ演算子の直後に `|ラベル|` を書く記法と、線の途中にラベルを挟むインライン記法に対応します。
- ラベル内の `<br>` は改行になります。

#### チェーン、複数ノード、自己ループ

```mermaid
flowchart LR
  A --> B --> C
  A --> B & C
  A & B --> C & D
  C --> C
```

- チェーンは左から右へ順にエッジを作ります。
- `&` で区切ったノード群は、組み合わせごとにエッジを作ります。
- 同じノード対への複数のエッジ宣言は、別々の多重エッジとして描きます。
- 自己ループ（`A --> A`）に対応します。

### 2.4 サブグラフ

```mermaid
flowchart TB
  subgraph front [フロントエンド]
    direction LR
    subgraph ui [UI]
      A[画面] --> B[状態管理]
    end
    subgraph logic [ロジック]
      C[検証]
    end
    B --> C
  end
  subgraph back [バックエンド]
    D[API] --> E[(DB)]
  end
  front --> back
  C --> D
```

- 書式は `subgraph ID [タイトル]`、`subgraph ID`、`subgraph タイトル`。`end` で閉じます。サブグラフは任意の深さに入れ子にできます。
- サブグラフ内で参照・宣言されたノードは、その時点で最も内側のサブグラフに属します。外側のサブグラフで再参照すると外側に移り、トップレベルで再参照しても所属は変わりません（P0 のフラットなサブグラフと同じ規則）。
- サブグラフ ID はノード ID と重複してはならず、図全体で一意です（重複は `MermaidParseException`）。
- サブグラフ内では `direction TB` / `TD` / `BT` / `LR` / `RL` を指定できます。指定しないサブグラフは親の方向（トップレベルはヘッダーの方向）を引き継ぎます。`direction` はサブグラフ内でのみ書けます。
- サブグラフをまたぐエッジ、入れ子のサブグラフをまたぐエッジを描けます。サブグラフの外側にあるノードは、最も外側のサブグラフの境界に接続し、内部のノードへは境界からコネクタで結びます。
- サブグラフ ID をエッジの端点にできます（例: `front --> back`、`front --> D`）。サブグラフを端点にするには、そのサブグラフを先に宣言しておく必要があります。サブグラフ自体を自分の子孫（自分自身を含む）に接続するエッジは `MermaidParseException` です。入れ子のサブグラフを外から指す場合も、外側のサブグラフ境界から対象サブグラフの境界へコネクタを描きます。
- 空のサブグラフ（直接のノードも、内容のある子サブグラフも持たないサブグラフ）は描画せず、`DIRECTIVE_IGNORED` 警告を出します。空のサブグラフを端点とするエッジは `REFERENCE_UNKNOWN` 警告を出して無視します。
- サブグラフには `style サブグラフID プロパティ...` と `class` / `classDef` を適用できます（塗り・枠線・タイトル文字の色とフォント）。指定できるプロパティは §2.5 と [SPEC.md](SPEC.md) §9.2 の許可リストのみです。

### 2.5 スタイル

```mermaid
flowchart LR
  A[通常]:::important --> B[注意]
  classDef important fill:#ffe0b2,stroke:#e65100,stroke-width:2px,color:#000000
  class A,B important
  style B fill:#fff9c4,stroke:#f9a825
  linkStyle default stroke:#555555,stroke-width:1.5px
  linkStyle 0 stroke:#d32f2f,stroke-width:2px
```

| 構文 | 意味 |
|---|---|
| `classDef 名前 プロパティ...` | クラスを定義。同名は後勝ち |
| `class ノード[,ノード...] 名前` | ノードにクラスを適用 |
| `ノード:::名前` | ノード宣言・参照時にクラスを適用 |
| `style ノード プロパティ...` | ノードにインラインスタイルを適用（クラスより優先） |
| `linkStyle default プロパティ...` | 全エッジの既定スタイル |
| `linkStyle 番号 プロパティ...` | 番号（0 始まり、宣言順）のエッジに適用 |
| `linkStyle 番号[,番号...] プロパティ...` | 複数の番号・エッジ ID をカンマ区切りで指定して適用（P1） |
| `linkStyle エッジID[,エッジID...] プロパティ...` | エッジ ID で指定して適用（P1） |
| `style サブグラフID プロパティ...` | サブグラフのインラインスタイルを適用（P1） |
| `class サブグラフID 名前` | サブグラフにクラスを適用（P1） |
| `style エッジID プロパティ...` | エッジ ID にインラインスタイルを適用（P1） |
| `class エッジID 名前` | エッジ ID にクラスを適用（P1） |

- 指定できるプロパティは [SPEC.md](SPEC.md) §9.2 の許可リストのみです。エッジに適用するプロパティは [SPEC.md](SPEC.md) §9.3 の範囲だけを使い、それ以外は `STYLE_UNSUPPORTED` 警告で無視します。
- プロパティはカンマ区切りで、`rgb(255, 0, 0)` のような括弧内のカンマは区切りとして扱いません。
- 存在しないクラス・ノード・サブグラフ・エッジ番号・エッジ ID への指定は無視して `REFERENCE_UNKNOWN` 警告を出します。
- エッジのスタイル適用順は「テーマ → `linkStyle default` → `class` で付けたクラス（指定順） → `style`（インライン） → `linkStyle` の個別指定（後勝ち）」です。サブグラフは「テーマ → `class`（指定順） → `style`（インライン）」で、後勝ちです。
- `classDef` をエッジに適用した場合、エッジに意味のあるプロパティだけを使います。

### 2.6 無視するディレクティブ

```mermaid
click A "https://example.com" "説明"
```

- `click` によるリンク、コールバック、`href`、`call` は出力せず、`DIRECTIVE_IGNORED` 警告を出します（P0）。

### 2.7 Markdown 文字列とエンティティコード（P1）

```mermaid
flowchart LR
  A["`**太字**と*斜体*の
  2 行目`"] -->|"`**エッジ**`"| B["A #quot;quoted#quot; / #9829;"]
  subgraph s ["`サブグラフの **名前**`"]
    B
  end
```

- Markdown 文字列は二重引用符で囲み、その内容をさらにバッククォート 1 個で囲んだ文字列です（ノード・エッジ・サブグラフタイトルで使えます）。エッジの `|...|` やインラインラベルでは `"`...`"` のように書きます。
- 内容の実際の改行と `<br>` 系は改行として扱い、長い行は `flowchart.wrappingWidth` で折り返します。`**太字**`、`*斜体*`、`_斜体_` を解釈し、SVG では太字・斜体のテキスト断片として描きます。`\*`、`\_`、`\\` はエスケープです。対応しない記号や閉じていないマーカーはそのまま表示します。
- エンティティコードは `#名前;` または 10 進数の `#番号;` で、ラベル・サブグラフタイトル・Markdown 文字列の中に書けます。名前は `quot` / `amp` / `lt` / `gt` / `apos`、`nbsp` / `copy` / `reg` / `trade` / `hellip` / `mdash` / `ndash` / `lsquo` / `rsquo` / `ldquo` / `rdquo` / `bull` / `times` / `divide` / `deg` / `plusmn` / `hearts` / `spades` / `clubs` / `diams` / `larr` / `rarr` / `uarr` / `darr` / `harr` / `infin` / `le` / `ge` / `ne` / `middot` / `laquo` / `raquo` / `euro` / `pound` / `yen` / `cent` / `sect` / `para` / `micro` に対応します。
- エンティティコードは HTML タグ除去の後に 1 回だけ文字へ変換され、マークアップとして再解釈されません。未知の名前や XML 1.0 で許されない番号はそのまま表示します。

### 2.8 アクセシビリティ（`accTitle` / `accDescr`）（P1）

```mermaid
flowchart LR
  accTitle: 処理の流れ
  accDescr {
    2 行目の説明も書けます。
  }
  A --> B
```

- `accTitle: テキスト` / `accTitle テキスト` と `accDescr: テキスト` / `accDescr テキスト` を指定できます。`{` ... `}` で複数行のテキストを囲むこともできます（複数行は改行を保ちます）。空のテキストはエラーです。
- 複数回指定した場合は最後のものを採用します。
- `accTitle` は SVG の `<title>`、`accDescr` は SVG の `<desc>` に出力します。図の上部に描くタイトル（Front Matter の `title`）とは独立で、視覚的なタイトルはそのまま描画されます。`accTitle` がない場合は従来どおり図のタイトルを `<title>` に使います。

### 2.9 flowchart の P1 / P2 構文

| 区分 | 構文 |
|---|---|
| P1（実装済み） | 入れ子サブグラフ、サブグラフ内の `direction`、サブグラフ ID へのエッジ、サブグラフへの `style` / `class`、エッジ ID、最小長（1〜10）、追加の双方向・円端・クロス端の組み合わせ、`linkStyle` の複数番号・エッジ ID、エンティティコード、Markdown 文字列、`accTitle` / `accDescr` |
| P2 | 生 HTML ラベル、`<b>` などのインライン書式、アイコン、FontAwesome、`@{ shape: ... }` の新図形構文、collapsible subgraph、`flowchart-elk` |

## 3. Sequence Diagram

### タイトル

```mermaid
sequenceDiagram
  title 注文処理の流れ
  Alice->>Bob: 注文
```

- `title <テキスト>` または `title: <テキスト>` の行でタイトルを指定できます（P0）。
- Front Matter の `title` より優先します。
- タイトルは 1 図につき 1 つで、複数指定した場合は最後のものを採用します。

### 3.1 参加者

```mermaid
sequenceDiagram
  participant A as Alice
  actor B as Bob
  participant C
```

| 構文 | 意味 |
|---|---|
| `participant ID` | 四角の参加者。表示名は ID |
| `participant ID as 表示名` | 四角の参加者。表示名を指定 |
| `actor ID` | 棒人間の参加者 |
| `actor ID as 表示名` | 棒人間の参加者。表示名を指定 |

- 列順は最初の出現順です。メッセージやノートで先に登場した参加者は、その時点で暗黙に宣言されます。
- 宣言済みの参加者を再宣言すると、別名と種別を更新します。列位置は変わりません。

### 3.2 メッセージ

```mermaid
sequenceDiagram
  Alice->>Bob: 同期呼び出し
  Bob-->>Alice: 応答
  Alice-)Bob: 非同期メッセージ
  Bob--)Alice: 非同期応答
  Bob->Alice: 矢印なしの実線
  Alice-->Bob: 矢印なしの点線
  Bob-xAlice: クロス終端
  Alice--xBob: 点線のクロス終端
  Bob->>Bob: 自己メッセージ
```

| 演算子 | 線 | 終端 |
|---|---|---|
| `->` | 実線 | なし |
| `-->` | 点線 | なし |
| `->>` | 実線 | 塗りつぶし矢印 |
| `-->>` | 点線 | 塗りつぶし矢印 |
| `-x` | 実線 | クロス |
| `--x` | 点線 | クロス |
| `-)` | 実線 | 開いた矢印（非同期） |
| `--)` | 点線 | 開いた矢印（非同期） |
| `<<->>` | 実線 | 両端に塗りつぶし矢印 |
| `<<-->>` | 点線 | 両端に塗りつぶし矢印 |

- 形式は `送信元 演算子 送信先 : ラベル`。ラベルは最初の `:` 以降の残り全体で、ラベル内の追加の `:` はそのまま表示します。
- ラベルは空でもかまいません。
- 自己メッセージは送信元と送信先が同じです。右側に小さな往復ループを描き、ラベルをその右に置きます。
- 双方向矢印（`<<->>` / `<<-->>`）は送信先側に加えて送信元側にも矢印を描きます。自己メッセージではループ開始点にも矢印を描きます。
- 行中の `;` による複数文（1 行に複数の命令を書く形式）は未対応です（P1 として明示エラー）。

### 3.3 アクティベーション

```mermaid
sequenceDiagram
  Alice->>+Bob: リクエスト
  Bob->>+DB: 問い合わせ
  DB-->>-Bob: 結果
  Bob-->>-Alice: 応答
```

- `+` をメッセージ演算子の直後に付けると、メッセージ到着時に対象の参加者をアクティブにします。
- `-` を付けると、メッセージ送信時に送信元の参加者を非アクティブにします。上の例の `DB-->>-Bob` は DB を、`Bob-->>-Alice` は Bob を非アクティブにします。
- 明示的に `activate 参加者` / `deactivate 参加者` を書くこともできます。`activate` はその位置から、`deactivate` はその位置までバーを伸ばします。
- 入れ子のアクティブ化は、バーの横方向のオフセットで表します。
- アクティブでない参加者を `deactivate` した場合は無視して `ACTIVATION_IGNORED` 警告を出します。

### 3.4 ノート

```mermaid
sequenceDiagram
  participant A as Alice
  participant B as Bob
  Note right of A: 右側のメモ
  Note left of A: 左側のメモ<br>2 行目
  Note over A,B: 2 人の間にまたがるメモ
```

| 構文 | 配置 |
|---|---|
| `Note left of 参加者: テキスト` | 参加者のライフラインの左 |
| `Note right of 参加者: テキスト` | 参加者のライフラインの右 |
| `Note over 参加者: テキスト` | 参加者のライフラインの上に中央揃え |
| `Note over 参加者1,参加者2: テキスト` | 2 人（間の全参加者）にまたがる |

- `Note` の大文字小文字は区別しません。
- テキスト内の `<br>` は改行になります。

### 3.5 ブロック

```mermaid
sequenceDiagram
  participant A as Alice
  participant B as Bob
  loop 毎分
    A->>B: 状態を問い合わせ
  end
  alt 正常
    B-->>A: OK
  else 異常
    B-->>A: エラー
  end
  opt 必要なら再試行
    A->>B: 再送
  end
  par 並列処理
    A->>B: 処理 1
  and 別の処理
    B->>B: 処理 2
  end
```

| 開始 | 区切り | 終了 | 表示 |
|---|---|---|---|
| `loop ラベル` | なし | `end` | 左上に `loop` とラベル |
| `alt ラベル` | `else ラベル`（複数可） | `end` | 破線で代替区間を区切る |
| `opt ラベル` | なし | `end` | `opt` とラベル |
| `par ラベル` | `and ラベル`（複数可） | `end` | 並列区間を破線で区切る |
| `critical ラベル` | `option ラベル`（複数可） | `end` | 破線で `option` 区間を区切る |
| `break ラベル` | なし | `end` | `break` とラベル |

- ブロックは入れ子にできます。
- ラベルは省略できます。
- 対応しない `else` / `and` / `option`、閉じられていないブロック、対応する開始のない `end` はエラーです。

### 3.6 背景矩形（`rect`）と参加者グループ（`box`）

```mermaid
sequenceDiagram
  box rgba(100, 149, 237, 0.15) フロントエンド
    participant A as 画面
    participant B as API クライアント
  end
  box バックエンド
    participant S as サービス
  end
  rect rgba(0, 255, 0, 0.1)
    A->>S: リクエスト
    rect rgba(0, 0, 255, 0.1)
      S->>S: 処理
    end
  end
```

- `rect <色>` から `end` までを色付きの背景矩形で囲みます。色は `rgb()` / `rgba()` / `hsl()` / `hsla()`、`#rrggbb` などの 16 進表記、CSS 基本色名、`transparent` を [SPEC.md](SPEC.md) §9.2 の色規則で解釈します。解釈できない色はエラーです。
- `rect` はメッセージ・ノート・ブロック・`rect` を内包できます。入れ子の `rect` は外側より左右を 8 px ずつ内側に描きます。`rect` 自体はラベルを持たず、背景のみを描きます。
- `box [色] [タイトル]` から `end` までに宣言した `participant` / `actor` を 1 つの参加者グループにまとめます。先頭トークン（空白まで）が色として解釈できる場合は色とし、残りをタイトルとします。色として解釈できない場合は全体をタイトルとします。`box transparent Aqua` のように色を明示すると、色名と同じタイトルのグループを作れます。
- `box` の中に書けるのは `participant` / `actor` 宣言だけです。入れ子の `box`、`box` 内のメッセージ・ブロック・`rect`、`participant` 宣言内の別の `box` への所属はエラーです。参加者を 1 人も含まない `box` もエラーです。
- グループの背景は参加者の列範囲を図の上端から下端まで覆い、タイトルは左上に置きます。タイトルがある場合はヘッダー行の上にタイトル分の帯を確保します。色未指定のグループは塗りなしの破線枠とタイトルだけを描きます。色指定時は指定色で塗ります（アルファは指定どおり）。
- `box` は参加者宣言の外側（ブロック・`rect` の外）でのみ開けます。`box` 内で宣言した参加者がすでに宣言済みの場合はエラーです。

### 3.7 参加者の生成と破棄（`create` / `destroy`）

```mermaid
sequenceDiagram
  participant A as Alice
  A->>B: 依頼
  create participant C as Worker
  A->>C: 起動
  C->>C: 処理
  destroy C
  A-xC: 破棄
  destroy B
```

- `create participant ID [as 表示名]` または `create actor ID [as 表示名]` は、直後のメッセージの送信先になる参加者を新たに宣言します。`ID` はそれ以前に宣言・参照されていてはなりません。`create` の直後がメッセージでない場合、送信先が `ID` でない場合、送信元も `ID` 自身である場合はエラーです。
- 生成された参加者は列順を `create` 時点で確保し、上端のヘッダーを描かず、生成メッセージの高さに参加者ボックス（または actor）を描きます。生成メッセージの矢印はそのボックスの左右端で止まり、ライフラインはボックスの下端から始まります。
- `destroy ID` は既存の参加者を破棄します。二重の破棄、未知の参加者の破棄、破棄後のメッセージ・ノート・アクティベーションでの参照はエラーです。
- 破棄された参加者のライフラインは `destroy` 時点で終端し、終端に X 印を描きます。アクティベーション中の場合は `destroy` 時点でバーを閉じます。破棄された参加者の下端ヘッダーは描きません。
- 生成された参加者を破棄することもできます。破棄されていない生成参加者には通常どおり下端ヘッダーを描きます。

### 3.8 自動採番

```mermaid
sequenceDiagram
  autonumber 10 5
  A->>B: 最初のメッセージ
  B-->>A: 2 番目のメッセージ
  autonumber off
  A->>B: 番号なし
```

- `autonumber` で有効化し、`autonumber off` で無効化します。
- 番号は 1 から始まり、メッセージごとに 1 増えます。ノート、ブロック、アクティベーション指令は番号の対象外です。
- `autonumber <開始値>` または `autonumber <開始値> <増分>` で開始値と増分を指定できます。どちらも 0 以上の有限の小数（小数点以下 2 桁まで）で、増分は 0 より大きくなければなりません。省略時は開始値 1・増分 1 です。
- `autonumber` を実行するたびに開始値へリセットします。表示は小数点以下の末尾 0 を省略します（例: `1.5`, `10`）。
- 描画ではメッセージラベルの先頭に番号と `. ` を付けます。

### 3.9 sequenceDiagram の P1 / P2 構文

| 区分 | 構文 |
|---|---|
| P1（実装済み） | `critical` / `option`、`break`、`rect`、`box`、`create` / `destroy`、双方向矢印（`<<->>` / `<<-->>`）、`autonumber` の開始値・増分 |
| P1（未対応） | セミコロンで区切った複数文（1 行に複数の命令を書く形式）、半矢印・中央接続などの新しい矢印（明示的な構文エラー） |
| P2 | `link` / `links`、クリック可能な参加者、`properties`、テーマ変数の詳細指定 |

## 4. Pie Chart

### 4.1 基本構文

```mermaid
pie showData
  title 製品に含まれる元素
  "カルシウム" : 42.96
  "カリウム" : 50.05
  "マグネシウム" : 10.01
  "鉄" : 5
```

```mermaid
pie title 担当割合
  "A さん" : 30
  "B さん" : 45
  "C さん" : 25
```

- ヘッダーは `pie`。オプションで `showData` と `title <タイトル>` を同じ行に書けます。
- 後続行に `showData` だけ、または `title <タイトル>` だけを書く形式も対応します。
- データ行は `"ラベル" : 値`。ラベルは二重引用符で囲みます。
- 値は整数または小数の正数（0 より大きい有限値）です。

### 4.2 挙動

| 入力 | 扱い |
|---|---|
| 値が 0、負数、非数値、NaN、無限大 | `MermaidParseException` |
| データ行がない | `MermaidParseException` |
| 同じラベルの複数行 | 別々のスライスとして描画 |
| `showData` | 凡例にラベルと元の値を表示 |

- 12 時方向から時計回りに、データ行の順でスライスを描きます。
- スライス内に収まるときはパーセントを内側に、収まらないときは外側に引き出し線付きで表示します。
- 整数パーセントは最大剰余法で丸めます。
- タイトルは `pie` の `title` が Front Matter の `title` より優先します。

P1 以降: `textPosition` などの pie 設定、スライス個別の色。

## 5. Class Diagram

### 5.1 基本構文

```mermaid
classDiagram
  direction LR
  class Animal {
    +String name
    #int age
    +eat() void
  }
  class Duck {
    +swim()
    +quack()
  }
  Animal <|-- Duck
  Animal : +mate()
```

- ヘッダーは `classDiagram` または `classDiagram-v2`（大文字小文字を無視）。
- `direction TB` / `BT` / `LR` / `RL`（省略時は `TB`）。
- クラスは `class Name`、`class Name { ... }`、`Name : メンバー`、関係やメンバーの暗黙参照で宣言します。
- ジェネリクス表記 `Square~Shape~` や `List~int~` は文字列としてそのまま扱います。
- クラスが 1 つもない図はエラーです。

### 5.2 メンバーと可視性

| 先頭記号 | 可視性 |
|---|---|
| `+` | public |
| `-` | private |
| `#` | protected |
| `~` | package |

- `(` を含む行はメソッド、それ以外は属性として区別し、別々の区画に表示します。
- 先頭の可視性記号より後ろ（型、名前、引数、戻り値、分類子 `*` / `$`、ジェネリクスなど）は文字列として表示します。
- クラス本体は複数行の `{ ... }` と、単一行の `{ メンバー }` に対応します。`Name : メンバー` 形式も同じ規則で追加します。

```mermaid
classDiagram
  class BankAccount {
    +String owner
    -BigDecimal balance
    +deposit(amount) bool
    +withdrawal(amount) int
  }
  BankAccount : +String accountNumber
```

### 5.3 注釈

```mermaid
classDiagram
  class Shape
  <<interface>> Shape
  class Shape2 {
    <<interface>>
    +area() double
  }
```

- トップレベルでは `<<注釈>> クラス名`、クラス本体内では `<<注釈>>` の行。
- 任意の `<<...>>` を受け付け、クラス枠の上部に `«...»` として表示します。

### 5.4 関係

関係は `左クラス [左マーカー] ("--" | "..") [右マーカー] 右クラス` の形です。

| マーカー | 意味 |
|---|---|
| `<|` / `|>` | 空心三角（継承・実現） |
| `*` | 塗りつぶし菱形（コンポジション） |
| `o` | 空心菱形（集約） |
| `<` / `>` | 開いた矢印（関連・依存） |

- 線は `--`（実線）または `..`（破線）。左右にマーカーを組み合わせられます。
- 主な記法: `<|--`、`*--`、`o--`、`-->`、`--`、`..>`、`..|>`、`..`、`--|>`、`--*`、`--o`、`<--`、`<..`、`<|..`、`<|--|>`、`<-->`。
- 多重度は左クラスの後ろ（`"1"` など）と、関係演算子の後ろ・右クラスの前（`"*"` など）に任意で書けます。
- ラベルは `: ラベル`。追加の `:` もラベルに含まれます。

```mermaid
classDiagram
  Customer "1" --> "*" Order : places
  Order "1" *-- "*" LineItem : contains
  Order --> Payment : settled by
  Vehicle <|-- Car
```

- 関係は宣言順に保持し、同じクラス対の複数関係も別々に描きます。
- クラス名・メンバー・ラベルはプレーンテキストとして扱い、`<` や `>` を HTML タグとして除去しません。

### 5.5 classDiagram の P1 / P2 構文

| 区分 | 構文 |
|---|---|
| P1 | `namespace`、クラスエイリアス `class A["Label"]`、`note`、ロリポップ `()--`、`cssClass` / `style` / `classDef`、自己関係 |
| P2 | 関係ラベルの Markdown 書式、`click` / `link` / `callback` などのインタラクティブ指定 |

## 6. State Diagram

### 6.1 状態と遷移

```mermaid
stateDiagram-v2
  direction LR
  [*] --> Idle
  Idle --> Running : start
  Running --> Running : tick
  Running --> Idle : stop
  Idle --> [*]
  state "待機中" as Idle
```

- ヘッダーは `stateDiagram-v2` または `stateDiagram`（大文字小文字を無視）。
- `direction TB` / `BT` / `LR` / `RL`（省略時は `TB`）。トップレベルと複合状態の内部で指定できます。
- 状態の宣言方法:
  - 遷移に現れた ID は暗黙に宣言されます。
  - `state Id`
  - `state "説明" as Id`（表示名付き）
  - `Id : 説明`（表示名を説明に更新。宣言前でも可）
- 状態 ID は図全体で一意です。重複はエラーです。
- 遷移は `送信元 --> 送信先 [: ラベル]`。ラベルは最初の `:` 以降の残り全体です。
- 遷移は同じスコープ（トップレベルまたは同じ複合状態の内部）の状態間でのみ結べます。別スコープの状態を参照した場合は P1 の未対応構文エラーです。
- 自己遷移 `Running --> Running : tick` と、同じ状態対への複数遷移に対応します。

### 6.2 開始・終了

- `[*] --> 状態` は、そのスコープの開始疑似状態（塗りつぶし円）を作ります。
- `状態 --> [*]` は、そのスコープの終了疑似状態（二重円）を作ります。
- 同じスコープの複数の `[*]` は、開始・終了それぞれ 1 つの疑似状態を共有します。

### 6.3 複合状態と入れ子

```mermaid
stateDiagram-v2
  [*] --> First
  First --> Second
  state First {
    direction LR
    [*] --> fir
    fir --> [*]
  }
  state Second {
    [*] --> sec
    sec --> [*]
  }
  state NamedComposite : 名前付き複合状態
  state NamedComposite {
    [*] --> child
  }
```

- `state Id { ... }` で内部に状態・遷移・入れ子の複合状態・`direction` を書けます。`}` で閉じます。
- 事前に `Id : 説明` や `state "説明" as Id` を書いて表示名を付けてから複合状態を宣言できます。
- 入れ子は任意の深さに対応します。
- 親スコープでは複合状態を 1 つのノードとして扱い、親スコープの遷移は複合状態の境界に接続します。
- 内部状態と外部状態を直接結ぶ遷移は P1 です。

### 6.4 ノート

```mermaid
stateDiagram-v2
  State1: ノート付きの状態
  note right of State1
    重要な情報です。
    複数行書けます。
  end note
  State1 --> State2
  note left of State2 : 左側のノート
```

- `note right of 状態ID : テキスト` と `note left of 状態ID : テキスト` のインライン形式。
- `note right of 状態ID` または `note left of 状態ID` の後に本文行を書き、`end note` で閉じるブロック形式。
- 対象の状態は現在のスコープに存在しなければ暗黙に宣言します。
- ノートは対象状態の右または左に 14 px の間隔で置き、状態と重ならないよう占有幅を確保します。
- テキストの `<br>` とブロック内の改行は複数行として描画します。

### 6.5 stateDiagram の P1 / P2 構文

| 区分 | 構文 |
|---|---|
| P1 | 複合状態の境界をまたぐ遷移、`<<choice>>` / `<<fork>>` / `<<join>>`、並行状態（`--` 区切り）、`note over`、状態のスタイル指定、行末コメント |

## 7. ER Diagram

### 7.1 エンティティと属性

```mermaid
erDiagram
  direction TB
  CUSTOMER ||--o{ ORDER : places
  CUSTOMER {
    string name
    string custNumber UK
  }
  ORDER {
    int id PK
    int customerId FK
    string note "任意のメモ"
  }
  "LINE ITEM" {
    string productCode PK, FK
    int quantity
  }
  ORDER ||--|{ "LINE ITEM" : contains
```

- ヘッダーは `erDiagram`。
- `direction TB` / `BT` / `LR` / `RL`（省略時は `TB`）。
- エンティティ名は英数字・Unicode・`_`・`-` を含む裸の名前、または空白や記号を含められる二重引用符付きの名前です。
- 単独行 `Entity` または属性ブロック `Entity { ... }` で宣言し、関係に現れた名前も暗黙に宣言します。
- 属性は 1 行に `型 名前 [キー] ["コメント"]` を書きます。
  - 型は英字で始まり、英数字・`_`・`-`・`()`・`[]`・末尾の `?` を含められます。名前も同様です。
  - キーは `PK` / `FK` / `UK` をカンマ区切りで複数指定できます。
  - コメントは行末の二重引用符付き文字列で、内部に二重引用符は書けません。
  - 型と名前が 2 つ未満の行、不正なキー、閉じられていないコメントはエラーです。
- エンティティが 1 つもない図はエラーです。

### 7.2 関係と基数

```mermaid
erDiagram
  CUSTOMER ||--o{ ORDER : places
  ORDER ||--|{ LINE_ITEM : contains
  CUSTOMER }|..|{ DELIVERY_ADDRESS : uses
```

関係は `左エンティティ <左基数><線><右基数> 右エンティティ [: ラベル]` の形です。

| 意味 | 左側の表記 | 右側の表記 |
|---|---|---|
| 0 または 1 | `|o` | `o|` |
| ちょうど 1 | `||` | `||` |
| 0 以上 | `}o` | `o{` |
| 1 以上 | `}|` | `|{` |

- 線は `--`（識別、実線）または `..`（非識別、破線）。
- ラベルは省略可能。`:` 以降の残り全体をラベルとし、前後を二重引用符で囲んだ場合は外側の引用符を除いて表示します。追加の `:` は保持します。
- 同じエンティティ対の複数関係は別々に描きます。
- 自己関係（左右が同じエンティティ）は P1 として未対応エラーになります。
- 属性行は「型」「名前」「キー」「コメント」を列として整列して表示します。キーはカンマと空白で区切って指定順に表示します。

### 7.3 erDiagram の P1 / P2 構文

| 区分 | 構文 |
|---|---|
| P1 | エンティティエイリアス `p[Person]` / `a["Customer Account"]`、基数の単語別名（`only one`、`zero or more`、`many(0)`、`1+` など）、`to` / `optionally to` の識別・非識別キーワード、Markdown 書式、`:::class` によるスタイル、自己関係 |

## 8. Gantt

### 8.1 基本構文

```mermaid
gantt
  title リリース計画
  dateFormat YYYY-MM-DD
  axisFormat %m/%d
  excludes weekends
  section 設計
  要件定義 :done, req, 2026-01-05, 3d
  設計 :active, des, after req, 5d
  section 実装
  コーディング :crit, coding, after des, 10d
  テスト :testing, after coding, 4d
  リリース :milestone, rel, after testing, 0d
```

- ヘッダーは `gantt`（大文字小文字を無視）。追加トークンは書けません。
- 行頭 `%%` のコメントに加え、本文では `axisFormat` 行を除き行中の最初の `%%` 以降もコメントとして無視します（`axisFormat` の `%%` は `%` リテラルです）。
- `title <テキスト>` は Front Matter のタイトルより優先します。空ならタイトルなしです。
- `dateFormat <形式>` は省略時 `YYYY-MM-DD`。`YYYY` / `YY` / `MM` / `M` / `DD` / `D` / `HH` / `mm` / `ss` と非英字リテラルを使えます。年・月・日のトークンが必須で、時刻を省略した場合は 00:00:00 です。
- `axisFormat <形式>` は省略時 `%Y-%m-%d`。`%Y` / `%y` / `%m` / `%d` / `%e` / `%b` / `%B` / `%a` / `%H` / `%M` / `%S` / `%%` を使えます。月名・曜日は英語です。
- 重複した `dateFormat` / `axisFormat` は最後の指定を全体に適用します。

### 8.2 セクションとタスク

| タグ | 表示 |
|---|---|
| `done` | 完了色で塗る |
| `active` | 進行中色で塗る |
| `crit` | クリティカル色で塗り、ストロークを強調する |
| `milestone` | 開始位置に菱形を描く（期間 0 を許可） |

- `section <名前>` で以降のタスクをグループ化します。名前は空にできません。最初の `section` より前のタスクは名前なしの既定セクションに入ります。
- タスクは `タイトル : メタデータ` の 1 行です。最初の `:` を区切りとし、タイトルは空にできません。メタデータは `,` 区切りの空でない項目です。
- タグは省略可能で、指定する場合はメタデータの先頭に置きます。複数指定できます。
- タグの後ろの項目数と意味は次のとおりです。

| 項目数 | 形式 | 意味 |
|---|---|---|
| 1 | `<終了>` | 開始は直前のタスクの終了（タスクがなければエラー） |
| 2 | `<開始>`, `<終了>` | 開始と終了を指定 |
| 3 | `<タスクID>`, `<開始>`, `<終了>` | ID 付きで開始と終了を指定。ID は `[A-Za-z_][A-Za-z0-9_-]*`、重複不可 |

- `<開始>` は `dateFormat` に従う日時、または `after <ID> [<ID>...]`。`after` はすでに宣言済みのタスク ID だけを参照でき、開始は参照タスクの終了の最大値です。
- `<終了>` は期間（`ms` / `s` / `m` / `h` / `d` / `w`、小数可。例: `3d`、`1.5d`、`4h`）、または `dateFormat` に従う日時です。
- 開始を省略したタスクはセクションをまたいだ直前のタスクの終了から始まります。終了は開始より後でなければエラーです（`milestone` の 0 期間のみ例外）。
- タスクは 1 つ以上必要です。

### 8.3 除外日と稼働時間軸

```mermaid
gantt
  dateFormat YYYY-MM-DD
  excludes weekends 2026-01-01
  excludes friday
  section 作業
  A :a1, 2026-01-05, 5d
  B :after a1, 2d
```

- `excludes <トークン>...` は複数行書け、内容を加算します。`weekends`（土日）、英語曜日名 `sunday`〜`saturday`、`dateFormat` に従う日付を使えます。全 7 曜日の除外はエラーです。
- 除外日は時間軸上で幅 0 に圧縮され、期間は稼働時間軸で計算します。1 日 = 24 稼働時間、1 週 = 7 日です。
- 除外日にあたる開始日時は、時刻を保って次の稼働日へ進めます。
- 明示的な終了日時はそのまま稼働時間軸に写像します。

### 8.4 gantt の P1 / P2 構文

| 区分 | 構文 |
|---|---|
| P1 | `until <ID>`、期間単位 `M` / `y`、未定義 ID への前方参照、`tickInterval`、`weekend friday` / `weekend saturday`、`todayMarker`、`inclusiveEndDates`、`topAxis`、`displayMode`、`excludes weekdays`、`dateFormat X` |
| P2 | `classDef` / `class` / `style` / `:::` / `click` / リンク、アニメーション |

## 9. v0.3 で未対応の図種

次の図種は `UnsupportedDiagramException` になります。

`journey`、`gitGraph`、`mindmap`、`timeline`、`quadrantChart`、`requirementDiagram`、`C4Context` / `C4Container` / `C4Component` / `C4Dynamic` / `C4Deployment`、`sankey-beta`、`xychart-beta`、`block-beta`、`architecture-beta`、`packet-beta`、`kanban`、`radar-beta`、`treemap-beta`、`flowchart-elk`

## 10. 対応構文の更新ルール

- 新しい構文や図種を実装するときは、先にこの文書の P0/P1 を更新します。
- P1 から P0 に昇格した構文は、最低 1 つの正常系テストと 1 つの異常系または境界テストを持ちます。
- Mermaid のバージョンアップに追従するときは、対象バージョンと差分（新規構文、非推奨構文）を [DECISIONS.md](DECISIONS.md) に記録します。
