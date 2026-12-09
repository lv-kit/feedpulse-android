# Changelog

## 0.4.0

- **ビルドに使うツールチェーンを Android Gradle Plugin 9.5.3 / Kotlin 2.5.0 / Gradle 9.9.3 に更新。** 古い Kotlin コンパイラを使うアプリは、成果物を読み込めない可能性があるため、利用側のツールチェーンも更新する。
- 依存を更新（`kotlinx-coroutines-core` 1.11.0、`play:integrity` 1.6.0、Compose BOM 2026.12.00）。`feedpulse-compose` は compileSdk 37.2 が必要。
- 公開先の GitHub Packages を `stargazy-xyz/feedpulse-android` に変更（利用側の `repositories` の URL を差し替える）。

## 0.3.0

- `context.app` にアプリの `version` / `build` を自動で載せる。`Feedpulse.configure` に `appVersion` / `appBuild` / `environment`（任意）を追加。
- `RetryPolicy.maxRetries` の既定を 3 から 2 に変更。送信は初回と合わせて最大 3 回試行する（iOS と同じ）。
- `FormValidator` が `image` / `file` ブロックのアップロード ID（小文字 UUID の配列）の形式・重複・個数（`maxFiles`）を検証する（サーバーと同じ規則）。
- 該当箇所ピッカー: 子の描画順を指定する `ChildDrawingOrderResolver` と、それを受け取る `Feedpulse.pickTarget` を追加。重なった View は Z 値も考慮して前後を判定する。
- 該当箇所ピッカー: API 33 以上の予測型「戻る」でもキャンセルになる。編集可能な `TextView` の入力値を `label` に載せない。WebView の URL から認証情報を除く。`target.id` の上限を 128 にする。
- `FormValidator` の規則をサーバーに揃える（定義に無いキーは無視、制御文字と前後の空白を除いた値で判定、文字数の既定上限など）。
- 429 の再試行を修正。
- セッションの期限を、受信した時点からの相対時間で判定する（応答の `Date` ヘッダーで補正）。
- 並行する `refreshConfig` で、古い応答が新しい設定を上書きしないように修正。
- 例外を `FeedpulseException` に揃える（独自の `AppAttestor` / `HttpTransport` の例外、不正な `expiresAt`、http でない URL）。未知のフォームで設定の再取得に失敗したときは通信エラーを返す。
- `configure` の `baseUrl` は http / https だけを受け付ける。送信値の `NaN` / `Infinity` は `INVALID_FIELDS` にする。

## 0.2.1

- コルーチンのキャンセルが通信中の `HttpURLConnection` に効かなかった問題を修正。キャンセル時に接続を切り、`CancellationException` として即座に抜ける。
- 並行リクエストが同時に `invalid_session` を受けたとき、セッションを重複して取得していた問題を修正。取得は 1 回にまとめ、待機側は結果を共有する。
- 公開 API の変更なし。

## 0.2.0

- SDK 本体を追加: `Feedpulse.configure` / `refreshConfig` / `submit` / `identify`。
- アプリ証明（Play Integrity）でネイティブセッションを取得し、`GET /v1/config`・`POST /v1/submit` に使う。セッションは 900 秒キャッシュし、期限前に更新する。
- 項目定義のローカル保存（通信失敗時は前回値）、項目定義に基づく入力検証（`FormValidator`）。
- 冪等キー付き送信と再送（バックオフ、429 の `Retry-After` 尊重）。`context.auto.target` / `context.identity` に対応。
- エラーを契約のエラーコードに対応する `FeedpulseException` / `FeedpulseErrorCode` で公開。
- 依存に `com.google.android.play:integrity` と `kotlinx-coroutines-core` を追加。`INTERNET` 権限を追加。
- 既存のピッカー API は変更なし。

## 0.1.1

- React Native の開発用オーバーレイ（`DebuggingOverlay`）を選択対象から外す。

## 0.1.0

- 該当箇所ピッカー（View 自動取得 + Compose `Modifier.feedpulseId`）を追加。
