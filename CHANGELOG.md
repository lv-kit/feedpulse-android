# Changelog

## Unreleased

- `context.app` にアプリの `version` / `build` を自動で載せる。`Feedpulse.configure` に `appVersion` / `appBuild` / `environment`（任意）を追加。
- `RetryPolicy.maxRetries` の既定を 3 から 2 に変更。送信は初回と合わせて最大 3 回試行する（iOS と同じ）。
- `FormValidator` が `image` / `file` ブロックのアップロード ID（小文字 UUID の配列）の形式・重複・個数（`maxFiles`）を検証する（サーバーと同じ規則）。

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
