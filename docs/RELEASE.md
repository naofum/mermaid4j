# リリース手順

Maven Central（Sonatype Central Portal）への公開手順です。`mermaid4j` は `io.github.naofum.mermaid4j` 配下の 2 モジュール（`mermaid4j-core`、`mermaid4j-md2doc4j`）を公開します。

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

## 2. リリースビルドとアップロード

作業ツリーがクリーンで、`main` が最新であることを確認してから実行します。`release` プロファイルは GPG 署名と Central Portal へのアップロードを行います。`autoPublish=false` のため、アップロード後は `validated` で止まり、Central Portal の画面で明示的に Publish するまで公開されません。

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

## 3. Central Portal での公開

1. https://central.sonatype.com の **Deployments** を開く。
2. deployment 名 `mermaid4j 0.1.0` の内容（`mermaid4j-parent`、`mermaid4j-core`、`mermaid4j-md2doc4j` の `.jar`、`-sources.jar`、`-javadoc.jar`、`.pom`、`.asc`）を確認する。
3. 問題がなければ **Publish** を押す。内容に誤りがあれば **Drop** して修正版を再アップロードする（Maven Central では公開後の削除・上書きはできない）。
4. 数分〜数十分後に Maven Central の下記 URL で成果物が見えることを確認する。
   - https://repo.maven.apache.org/maven2/io/github/naofum/mermaid4j/mermaid4j-core/0.1.0/
   - https://repo.maven.apache.org/maven2/io/github/naofum/mermaid4j/mermaid4j-md2doc4j/0.1.0/

## 4. タグと次の開発版

公開を確認したら、タグを付けて次の開発版に進みます。

```powershell
git tag 0.1.0
git push origin main 0.1.0

# 次の開発版（例: 0.2.0-SNAPSHOT）へ
.\mvnw.cmd -B versions:set -DnewVersion=0.2.0-SNAPSHOT -DgenerateBackupPoms=false -DprocessAllModules=true
git commit -am "0.2.0-SNAPSHOT"
git push origin main
```

- タグは公開したコミット（`0.1.0` のバージョンでビルド・公開したコミット）に付ける。
- README の「状態」と Maven 座標のバージョンを公開版に合わせ、GitHub Release（タグ `0.1.0`）に変更履歴を添える。

## 5. リリース後チェックリスト

- [ ] `io.github.naofum.mermaid4j:mermaid4j-core:0.1.0` を空のローカルリポジトリから取得できる
- [ ] `io.github.naofum.mermaid4j:mermaid4j-md2doc4j:0.1.0` を取得し、md2doc4j で docx に PNG + SVG が埋め込める
- [ ] `docs/TODO.md` の M2-16 / M2-17 を更新し、進捗メモを最新にする
- [ ] タグ `0.1.0` を push し、GitHub Release を作成する
