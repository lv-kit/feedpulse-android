# FeedPulse Android — エージェント向けガイド

FeedPulse（Cloudflare Workers 上のフィードバック収集・配信 SaaS）の Android 向けクライアント。Kotlin / Gradle ベースのネイティブアプリ。
バックエンド API は `stargazy-xyz/feedpulse-web` の `apps/ingest`（公開 API）。API の仕様変更はそちらを正とする。

定義されていないコマンドを推測で書かない。

## 構成

- Gradle マルチモジュール（`settings.gradle.kts`）。`feedpulse-picker`（設定取得・送信・該当箇所ピッカー）と `feedpulse-compose`（Compose 連携）
- Kotlin 2.5 / AGP 9.5 / Gradle 9.9 / JDK 17 / compileSdk 36（compose は 37.2） / minSdk 23（ルートと各モジュールの `build.gradle.kts`）
- テストは各モジュールの `src/test/`。契約 fixture は `feedpulse-picker/src/test/resources/contract.json`

## 検証

PR 作成前に、次をローカルで実行する（CI では検証しない）。JDK 17 と Android SDK が要る（SDK の場所は `ANDROID_HOME` か `local.properties` の `sdk.dir` で指定する。`local.properties` は Git 管理外）。

JDK 17 は `JAVA_HOME` で指定する。Homebrew の `openjdk@17` は `/usr/libexec/java_home` では検出されないため、`export JAVA_HOME="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"` を使う。

- `./gradlew build publishToMavenLocal`: ビルド・テスト・lint の検証
- `./gradlew test`: 単体テストのみ

## CI の方針

デプロイ作業以外の検証用CI（GitHub Actions 等）は作らない。PR 作成前に `./gradlew build publishToMavenLocal` をローカルで実行し、すべて成功させる。実行できない場合や失敗した場合は PR を作成しない。CI を追加してよいのはデプロイ作業だけ。

Branch protection に必須ステータスチェック `CI` が残っている場合は外す（ワークフローを廃止したため、残すと PR が merge できなくなる）。

## API 契約

- 正本は `stargazy-xyz/feedpulse-web` の `packages/shared/src/native/fixtures/contract.json`。`contract.json` はその写しで、手で編集しない
- 契約が変わったら、正本で置き換える。`TargetSchema.kt`（web の `sanitizeAutoTarget` の写し）も追随させる。テストは fixture を MockWebServer で再生して検証する
- 他の SDK（ios / rn / flutter）と契約・挙動を揃える。仕様の追加・変更は正本側で決める

## リリース

手順は `RELEASING.md`。バージョンは各モジュールの `build.gradle.kts` の `version` と `CHANGELOG.md`。`vX.Y.Z` タグの push で `release.yml` が GitHub Packages へ公開する。タグ付けと公開はメンテナだけが行い、エージェントはタグを打たない。

## 常時守ること（最小ダイジェスト）

- 推測で実装しない。仕様・挙動が不明なときはコードと README で確認するか、ユーザーへ確認する
- 依頼されたスコープを超えて変更しない。範囲外の問題は報告にとどめる
- force-push 禁止、rebase 禁止、`git commit --no-verify` 禁止。`main` への取り込みは merge
- 秘密値・署名鍵・証明書・プロビジョニングプロファイルをコミットしない
- 本番環境・本番データには接続しない
- タグ付けと公開（リリース）はメンテナだけが行う。エージェントはタグを打たず、公開しない
- PR 本文に `Closes` / `Fixes` / `Resolves` を勝手に書かない（Issue のクローズはメンテナが判断する）
- PR の merge は `.agents/rules/worktree-pr-merge.md` に従う。未対応の PR コメントやブロッキング指摘が残るとき、本番デプロイ・課金ジョブの起動・第三者リソースや認証情報の変更を伴うときは merge せず報告する。このファイルに追加の停止条件があれば併せて守る

## 状況別に読むルール

規則の本文は `.agents/rules/` にある。`CLAUDE.md` の `@AGENTS.md` では読み込まれず、Codex など他のエージェントも自動では読まないので、次の状況になったら自分で該当ファイルを読む。

- ブランチを切る・コミットする・push する、Issue・PR・コミットメッセージを書く前: `.agents/rules/git-workflow.md`
- 変更を終えてコミット・PR 作成に進むとき（PR 本文を書く前を含む）: `.agents/rules/delivery-and-pr.md`
- 秘密値・認証情報・本番環境・本番データに関わる作業の前: `.agents/rules/secrets-and-safety.md`
- コードやファイルを広く検索・探索する前、サブエージェントへ委譲する前: `.agents/rules/context-saving.md`
- PR の merge の可否を判断するとき、作業を終えて worktree を片付けるとき: `.agents/rules/worktree-pr-merge.md`
- docs・README・仕様書を書く・直す前: `.agents/rules/spec-docs.md`
- コードレビュー（ocr）を実行する前: `.agents/rules/code-review.md` と `.agents/rules/code-review-excluded-files.md`

## 質問の形式

- 不明点が判断・実装に影響するなら、必ずユーザーに確認する。質問は1つずつ、ボタン、ラジオボタン、チェックボックスなど、タップで回答できる選択式で行う。
