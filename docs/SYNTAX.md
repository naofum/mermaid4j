# 対応する Mermaid 構文

対象は Mermaid 12.x の一般的な構文です。v0.1 では次の 3 図種を P0 として実装します。

- `flowchart` / `graph`
- `sequenceDiagram`
- `pie`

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

### 2.4 サブグラフ（P0: フラットのみ）

```mermaid
flowchart TB
  subgraph front [フロントエンド]
    A[画面] --> B[状態管理]
  end
  subgraph back [バックエンド]
    C[API] --> D[(DB)]
  end
  B --> C
```

- 書式は `subgraph ID [タイトル]`、`subgraph ID`、`subgraph タイトル`。`end` で閉じます。
- サブグラフ内で参照・宣言されたノードは、そのサブグラフに属します。
- 外で宣言済みのノードをサブグラフ内で参照すると、そのサブグラフに移ります。複数のサブグラフ内で参照された場合は、最後に参照されたサブグラフに属します。
- サブグラフをまたぐエッジを描けます。
- ノードを持たないサブグラフは描画せず、`DIRECTIVE_IGNORED` 警告を出します。
- サブグラフ ID とノード ID の重複はエラーです。

P1 以降: 入れ子サブグラフ、`direction` によるサブグラフ内の方向指定、サブグラフ ID を端点とするエッジ、サブグラフへのスタイル適用。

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

- 指定できるプロパティは [SPEC.md](SPEC.md) §9.2 の許可リストのみです。
- プロパティはカンマ区切りで、`rgb(255, 0, 0)` のような括弧内のカンマは区切りとして扱いません。
- 存在しないクラス・ノード・エッジ番号への指定は無視して `REFERENCE_UNKNOWN` 警告を出します。
- P1: `linkStyle` の複数番号指定。

### 2.6 無視するディレクティブ

```mermaid
click A "https://example.com" "説明"
```

- `click` によるリンク、コールバック、`href`、`call` は出力せず、`DIRECTIVE_IGNORED` 警告を出します（P0）。
- `accTitle`、`accDescr` は P1。

### 2.7 flowchart の P1 / P2 構文

| 区分 | 構文 |
|---|---|
| P1 | 入れ子サブグラフ、サブグラフ内の `direction`、サブグラフ ID へのエッジ、サブグラフへの `style` / `class` |
| P1 | エッジ ID（`A e1@--> B`）、エッジの最小長（`---->` などの余分なダッシュ）、追加の双方向・円端・クロス端の組み合わせ、`linkStyle` の複数番号 |
| P1 | エンティティコード（`#quot;`、`#9829;` など）、Markdown 文字列（`` "`**太字**`" ``）、`accTitle` / `accDescr` |
| P2 | 生 HTML ラベル、`<b>` などのインライン書式、アイコン、FontAwesome、`@{ shape: ... }` の新図形構文、`flowchart-elk` |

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

- 形式は `送信元 演算子 送信先 : ラベル`。ラベルは最初の `:` 以降の残り全体で、ラベル内の追加の `:` はそのまま表示します。
- ラベルは空でもかまいません。
- 自己メッセージは送信元と送信先が同じです。右側に小さな往復ループを描き、ラベルをその右に置きます。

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

- ブロックは入れ子にできます。
- ラベルは省略できます。
- 対応しない `else` / `and`、閉じられていないブロック、対応する開始のない `end` はエラーです。

P1 以降: `critical` / `option`、`break`、`rect`。

### 3.6 自動採番

```mermaid
sequenceDiagram
  autonumber
  A->>B: 最初のメッセージ
  B-->>A: 2 番目のメッセージ
  autonumber off
  A->>B: 番号なし
```

- `autonumber` で有効化し、`autonumber off` で無効化します（P0）。
- 番号は 1 から始まり、メッセージごとに 1 増えます。ノート、ブロック、アクティベーション指令は番号の対象外です。
- 描画ではメッセージラベルの先頭に番号を付けます。
- P1: 開始値・増分の指定（`autonumber 10 10` など）。

### 3.7 sequenceDiagram の P1 / P2 構文

| 区分 | 構文 |
|---|---|
| P1 | `critical` / `option`、`break`、`rect`、`box` による参加者グループ、`create` / `destroy`、双方向矢印（`<<->>` / `<<-->>`）、`autonumber` の開始値・増分 |
| P1 | セミコロンで区切った複数文（1 行に複数の命令を書く形式）、半矢印・中央接続などの新しい矢印 |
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

## 5. v0.1 で未対応の図種

次の図種は、v0.1 では `UnsupportedDiagramException` になります。

`classDiagram`、`classDiagram-v2`、`stateDiagram`、`stateDiagram-v2`、`erDiagram`、`gantt`、`journey`、`gitGraph`、`mindmap`、`timeline`、`quadrantChart`、`requirementDiagram`、`C4Context` / `C4Container` / `C4Component` / `C4Dynamic` / `C4Deployment`、`sankey-beta`、`xychart-beta`、`block-beta`、`architecture-beta`、`packet-beta`、`kanban`、`radar-beta`、`treemap-beta`、`flowchart-elk`

## 6. 対応構文の更新ルール

- 新しい構文や図種を実装するときは、先にこの文書の P0/P1 を更新します。
- P1 から P0 に昇格した構文は、最低 1 つの正常系テストと 1 つの異常系または境界テストを持ちます。
- Mermaid のバージョンアップに追従するときは、対象バージョンと差分（新規構文、非推奨構文）を [DECISIONS.md](DECISIONS.md) に記録します。
