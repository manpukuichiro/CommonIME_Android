# プライバシーポリシー（日本語共通ライブ入力 / CommonIME）

日本語共通ライブ入力（以下「本アプリ」）は、ユーザーのプライバシーを最優先に設計された完全オフラインの日本語入力アプリ（IME）です。本アプリにおけるデータの取り扱い方針は以下のとおりです。

## 1. 情報の収集および外部送信について
- 本アプリはインターネット通信権限（`INTERNET` 等）を持たず、完全に端末内（オフライン）で動作します。
- ユーザーが入力した文字、変換候補、学習データ、絵文字履歴、アプリ設定、端末情報、利用統計などを開発者や第三者のサーバーへ送信・収集・共有することは一切ありません。
- 広告配信 SDK、アクセス解析 SDK、トラッキングツールは一切使用していません。

## 2. 端末内のみに保存されるデータ
本アプリは、入力体験の向上を目的として以下のデータをお使いの端末内のアプリ専用領域にのみ保存します。

- 変換学習データ：ユーザーが明示的に選択した変換候補の学習結果
- ユーザー辞書：ユーザーが登録した読みと単語
- 最近使った絵文字の履歴（最大 64 件）
- アプリの設定情報（キーボード配列、カラーテーマ、ライブ変換設定など）
- アプリ同梱の辞書および言語モデルの展開キャッシュ

## 3. 学習・記録を停止する条件
- パスワード入力欄や、アプリ側が学習禁止（`IME_FLAG_NO_PERSONALIZED_LEARNING`）を指定している入力欄では、変換の学習・学習結果の利用・絵文字履歴の記録および利用を自動的に停止します。
- 設定画面で「選んだ候補をこの端末で学習する」をオフにした場合も、同様に学習および絵文字履歴の記録・利用を停止します。
- 文脈に応じた変換や確定後の次語予測のために参照するカーソル直前のテキストは、候補の順位付けにのみ一時的に利用し、保存しません。

## 4. バックアップ除外およびデータの削除方法
- 本アプリは Android のクラウドバックアップおよび端末間データ転送の対象から除外されています。
- 変換学習データと絵文字履歴は、アプリ内の「学習データと絵文字履歴を消去」からいつでも削除できます（個別の学習候補は候補の長押しからも削除できます）。
- 設定やユーザー辞書を含むすべてのデータは、Android 本体の「設定 → アプリ → 日本語共通ライブ入力 → ストレージとキャッシュ → ストレージを消去」または本アプリのアンインストールにより完全に削除できます。

## 5. 本ポリシーの変更
機能追加や法令改正等により、本ポリシーの内容を変更することがあります。変更後のポリシーはアプリ内および公開ページにてお知らせします。

## 6. お問い合わせ
本ポリシーに関するお問い合わせは、以下のメールアドレスまでご連絡ください。

- manpukuichiro@gmail.com

制定日：2026年12月29日

---

# Privacy Policy (Japanese CommonIME)

Japanese CommonIME ("the App") is a completely offline Japanese keyboard (IME) designed with user privacy as its highest priority. This policy explains how data is handled in the App.

## 1. Data Collection and External Transmission
- The App does not request any internet permission (such as `INTERNET`) and operates entirely offline on your device.
- Text you type, conversion candidates, learning data, emoji history, app settings, device information, and usage statistics are never sent to, collected by, or shared with the developer or any third-party servers.
- The App does not include any advertising SDKs, analytics SDKs, or tracking tools.

## 2. Data Stored Only on Your Device
To improve your typing experience, the App stores the following data solely within its private app storage on your device:

- Conversion learning data: candidates you have explicitly selected
- User dictionary: readings and words you have registered
- Recently used emoji history (up to 64 items)
- App settings (keyboard layout, color theme, live conversion settings, etc.)
- Unpacked cache of bundled dictionaries and language models

## 3. When Learning and History Recording Are Paused
- In password fields and input fields marked with `IME_FLAG_NO_PERSONALIZED_LEARNING`, the App automatically stops using and recording conversion learning and emoji history.
- If you turn off "Learn selected candidates on this device" in settings, conversion learning and emoji history recording/use are likewise disabled.
- Text immediately before the cursor, referenced for contextual conversion and next-word prediction, is used only temporarily for candidate ranking and is never stored.

## 4. Backup Exclusion and Data Deletion
- The App is excluded from Android cloud backup and device-to-device data transfer.
- You can clear conversion learning data and emoji history at any time from "Clear learning data & emoji history" in the App (you can also long-press an individual learned candidate to remove it).
- All data, including settings and your user dictionary, can be completely deleted via Android Settings → Apps → Japanese CommonIME → Storage & cache → Clear storage, or by uninstalling the App.

## 5. Changes to This Policy
This policy may be updated due to feature additions or legal changes. Any updates will be published within the App and on the public policy page.

## 6. Contact
If you have any questions about this policy, please contact:

- manpukuichiro@gmail.com

Effective Date: December 29, 2026
