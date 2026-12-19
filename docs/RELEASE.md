# リリース手順

> **注記（0.3.0〜0.20.0）**: `0.3.0`・`0.4.0`・`0.5.0`・`0.6.0`・`0.7.0`・`0.8.0`・`0.9.0`・`0.10.0`・`0.11.0`・`0.12.0`・`0.13.0`・`0.14.0`・`0.15.0`・`0.16.0`・`0.17.0`・`0.18.0`・`0.19.0`・`0.20.0` は Maven Central への公開をスキップし、バージョン確定・タグ付け・GitHub Release のみ行いました。`0.21.0` と `0.22.0` は Maven Central へ公開しています（D-073 / D-076）。Maven Central の最新公開版は `0.22.0` です。以下の手順は Central 公開を行うリリース向けです（D-027 / D-029 / D-032 / D-034 / D-036 / D-038 / D-040 / D-042 / D-044 / D-046 / D-048 / D-050 / D-053 / D-055 / D-057 / D-059 / D-061 / D-068 / D-073 / D-076）。

Maven Central（Sonatype Central Portal）への公開手順です。`mermaid4j` は `io.github.naofum.mermaid4j` 配下の 3 モジュール（`mermaid4j-core`、`mermaid4j-md2doc4j`、`mermaid4j-cli`）を公開します。

## 1. 前提

- Sonatype Central Portal で namespace `io.github.naofum` が確認済みであること（md2doc4j の公開で確認済み）。
- GPG の秘密鍵が `gpg --list-secret-keys` で見えること。公開鍵は鍵サーバーに登録済みであること。
- `~/.m2/settings.xml` に Central Portal のユーザートークンが `<server><id>central</id>...</server>` として設定されていること。
- リリース作業者は `gpg` のパスフレーズを入力できること。パスフレーズをリポジトリやチャットに書かないこと。

この環境では `gpg` が Git for Windows に同梱されています。Maven から見えるよう PATH の先頭に追加します。

```powershell
$env:PATH = "C:\Program Files\Git\usr\bin;$env:PATH"
gpg --list-secret-keys --keyid-format LONG
```

## 2. GitHub Actions でリリースする（推奨）

`.github/workflows/release.yml` は手動実行（`workflow_dispatch`）専用のリリースワークフローです。署名鍵とパスフレーズ、Central Portal のトークンを GitHub のリポジトリ Secrets に置き、GitHub 上で署名・テスト・アップロードまで実行します。

### 2.1 登録する Secrets

リポジトリの **Settings → Secrets and variables → Actions → New repository secret** に次を登録します。

| Secret 名 | 内容 |
|---|---|
| `MAVEN_GPG_PRIVATE_KEY` | GPG 秘密鍵の ASCII armor テキスト（`-----BEGIN PGP PRIVATE KEY BLOCK-----` で始まる全体） |
| `MAVEN_GPG_PASSPHRASE` | 秘密鍵のパスフレーズ |
| `MAVEN_CENTRAL_USERNAME` | Central Portal のユーザートークンのユーザー名（`~/.m2/settings.xml` の server `central` の username） |
| `MAVEN_CENTRAL_PASSWORD` | Central Portal のユーザートークンのパスワード（同じく server `central` の password） |

秘密鍵を画面やログに出さずにクリップボードへコピーする例（Windows、Git 同梱の gpg）:

```powershell
& 'C:\Program Files\Git\usr\bin\gpg.exe' --armor --export-secret-keys 0B605497D7E98F67 | Set-Clipboard
# GitHub の Secret 欄に貼り付けたら、クリップボードを消す
Set-Clipboard -Value ' '
```

- Secret の値はログにマスクされますが、ワークフローファイルやリポジトリに書き込まないでください。
- ワークフローは `workflow_dispatch` のみで起動し、プルリクエストや通常の push では Secrets を使いません。
- 外部 Action はメジャーバージョン固定（`actions/checkout@v4`、`actions/setup-java@v4`、`actions/upload-artifact@v4`）です。

### 2.2 実行

1. GitHub の **Actions → release → Run workflow** を開く。
2. 最初は `dry_run` を `true` のまま実行する。テスト、GPG 署名、Central バンドルの組み立て（`-DskipUpload=true`）が行われ、`central-bundle-<version>` がワークフロー成果物に保存される。アップロードはされない。
3. 成功したら、`dry_run` を `false`、`confirm_version` に POM のバージョン（例: `0.22.0`）を入力して実行する。`confirm_version` が一致しない場合や `-SNAPSHOT` の場合はアップロード前に停止する。
4. ワークフローは `-P release clean deploy` を実行し、`autoPublish=false`・`waitUntil=validated` で Central Portal へのアップロードと検証待ちまで行う。**公開はまだされない。**
5. [Central Portal](https://central.sonatype.com) の **Deployments** で deployment 名 `mermaid4j <version>` の内容を確認し、**Publish** を押す。

## 3. ローカルのターミナルからリリースする

GitHub Actions を使わず、手元で署名・アップロードする場合の手順です。作業ツリーがクリーンで、`main` が最新であることを確認してから実行します。`release` プロファイルは GPG 署名と Central Portal へのアップロードを行います。`autoPublish=false` のため、アップロード後は `validated` で止まり、Central Portal の画面で明示的に Publish するまで公開されません。

```powershell
$env:PATH = "C:\Program Files\Git\usr\bin;$env:PATH"
$env:MAVEN_GPG_PASSPHRASE = [Net.NetworkCredential]::new('', (Read-Host -AsSecureString 'GPG passphrase')).Password
.\mvnw.cmd -B -P release clean deploy
Remove-Item Env:MAVEN_GPG_PASSPHRASE
```

- ビルドの一部だけを確認したい場合は `-DskipUpload=true` を付けると、署名済み成果物と `target/central-publishing/central-bundle.zip` をローカルに作れます。
- 署名だけ省略して POM や jar を確認したい場合は `-Dgpg.skip=true -DskipUpload=true` を使えます（公開には使わない）。
- `gpg: signing failed: No pinentry` になった場合は、`MAVEN_GPG_PASSPHRASE` が渡っていないか、gpg-agent にパスフレーズがキャッシュされていません。上の手順で環境変数を設定してから実行してください。
- Maven は Maven Wrapper の 3.9.x を使います（`central-publishing-maven-plugin` は Maven 4 では動作しません）。

## 4. Central Portal での公開

1. https://central.sonatype.com の **Deployments** を開く。
2. deployment 名 `mermaid4j 0.22.0` の内容（`mermaid4j-parent`、`mermaid4j-core`、`mermaid4j-md2doc4j`、`mermaid4j-cli` の `.jar`、`-sources.jar`、`-javadoc.jar`、`.pom`、`.asc`）を確認する。`.asc` が付いていることが署名済みの証拠になる。
3. 問題がなければ **Publish** を押す。内容に誤りがあれば **Drop** して修正版を再アップロードする（Maven Central では公開後の削除・上書きはできない）。
4. 数分〜数十分後に Maven Central の下記 URL で成果物が見えることを確認する。
   - https://repo.maven.apache.org/maven2/io/github/naofum/mermaid4j/mermaid4j-core/0.22.0/
   - https://repo.maven.apache.org/maven2/io/github/naofum/mermaid4j/mermaid4j-md2doc4j/0.22.0/
   - https://repo.maven.apache.org/maven2/io/github/naofum/mermaid4j/mermaid4j-cli/0.22.0/

## 5. タグと次の開発版

公開を確認したら、タグを付けて次の開発版に進みます。

```powershell
git tag 0.22.0
git push origin main 0.22.0

# 次の開発版（例: 0.23.0-SNAPSHOT）へ（バージョンは手動で全 POM に反映する）
```

- タグは公開したコミット（`0.22.0` のバージョンでビルド・公開したコミット）に付ける。
- README の「状態」と Maven 座標のバージョンを公開版に合わせ、GitHub Release（タグ `0.22.0`）に変更履歴を添える。

## 6. リリース後チェックリスト（0.22.0）

- [ ] `io.github.naofum.mermaid4j:mermaid4j-parent:0.22.0` を空のローカルリポジトリから取得できる
- [ ] `io.github.naofum.mermaid4j:mermaid4j-core:0.22.0` を空のローカルリポジトリから取得できる
- [ ] `io.github.naofum.mermaid4j:mermaid4j-md2doc4j:0.22.0` を取得し、アダプターで PNG と SVG を描画できる（`md2doc4j-core` 0.3.2 / `commons-codec` 1.23.0 を解決）
- [ ] `io.github.naofum.mermaid4j:mermaid4j-cli:0.22.0` を取得でき、`Main` で SVG / PNG / ASCII テキストに変換できる
- [ ] `docs/TODO.md` の v0.22.0 リリース記録と進捗メモを確認する
- [ ] タグ `0.22.0` を push し、GitHub Release を作成する
- [ ] 次の開発版を `0.23.0-SNAPSHOT` にする
