# Google Play Console登録用テキスト・設定ガイド（日本語共通ライブ入力）

Google Play Consoleにそのまま貼り付けて使える掲載文・設定値のまとめです。

---

## 1. アプリの詳細（ストア掲載情報）

### アプリ名（30文字以内）
```
日本語共通ライブ入力
```
（補助案：`日本語共通ライブ入力 - オフラインIME` / 18文字）

### 簡単な説明（80文字以内）
```
完全オフライン・通信権限ゼロの日本語キーボード。フリック・QWERTY・物理キーボード・ライブ変換に対応。入力内容を外部へ一切送信しません。
```
（70文字）

### 詳しい説明（4000文字以内）
```
「日本語共通ライブ入力」は、プライバシーを最優先に設計された完全オフラインの日本語キーボード（IME）です。
インターネット通信権限（INTERNET）を持たず、変換辞書・ニューラル変換モデル・学習データのすべてが端末内だけで動作するため、入力した文字やパスワードが外部サーバーへ送信されることは一切ありません。

■ 名前の「共通」について
アプリ名にある「共通」は、さまざまなプラットフォームで利用できる共通の日本語変換コアとして設計・開発していることに由来します。なお、現在公開しているのはAndroid版のみです。

■ 搭載している「端末内AI」について
本アプリの「端末内AI」とは、かな漢字変換の候補を文脈に沿って自然な順位へ並べ替える専用の軽量ニューラルモデル（小型ニューラルリランカーおよび、日本語大規模言語モデルllm-jp-3-1.8bから知識蒸留して軽量化した量子化Transformerリランカー）を指します。
辞書と統計言語モデルが生成した変換候補を、これらの端末内モデルがスマートフォンのCPU上だけで高速に再評価することで、長文や日常会話、数字を含む表現（例：1ねんかん → 1年間）まで自然に一発変換します。
※ 会話型・文章生成型のクラウドAIではなく、外部サーバーとの通信は一切行いません。

■ 主な機能
・フリック入力＆ローマ字QWERTY両対応
  スマホ片手で軽快に打てる日本語フリック配列と、パソコン感覚で入力できるローマ字QWERTY配列をワンタップで切り替え可能。QWERTY配列ではスペースキー左右のカーソル移動と上段数字キー（1〜0）の表示オン／オフ、フリック入力では押しやすい十字ガイド表示、スペースキー長押しでの他キーボード切替にも対応しています。

・ライブ変換モード（標準オン・オフ切替可）
  確定するまで全体を1つとして自動変換し、候補欄は待ち時間なしで即時更新。反応速度は5段階（慎重〜最速）から選べ、句点（。！？）や長文での自動確定、直前の自動確定を「戻す」機能、文節の区切り伸縮、候補欄左端の「あ」「ア」ボタンによる全文ひらがな／カタカナ即確定にも対応しています。

・ハードウェアキーボード（Bluetooth／USB）対応
  物理キーボード接続時はスマホ側がフリック設定のままでも自動でローマ字入力・ライブ変換が動作し、画面下端に専用の1行候補バーを表示します。半角/全角・Ctrl+Space・Alt+`での日英切替、Space/矢印キーでの候補・文節移動、Shift+左右での文節伸縮、F6/F7でのひらがな／カタカナ確定、1〜9での候補番号選択に対応しています。

・打ち間違い補正＆次語予測
  フリック・QWERTYの押し損じ（例：ありがとえ → ありがとう）の補正候補や、確定直後の次語予測（例：ありがとう → ございます）をオフラインで提示します。文末表現の直後では不要な予測を自動で抑えます。

・毎日の入力を助ける便利機能
  - ユーザー辞書（単語登録）：メールアドレス・名前・定型文を登録し、変換最上位に表示。追加権限不要のファイル選択でTSVエクスポートおよびTSV・GboardエクスポートZIP・MS-IME・JSONのインポートに対応
  - 日付・時刻の動的変換：「きょう」「あした」「いま」「ことし」などから西暦・和暦・時刻をすぐ入力
  - 絵文字ピッカー：カテゴリ一覧・日本語／英語検索・肌の色選択・履歴表示（最大64件）
  - キーボード高さ調整（小・標準・大）＆片手モード（左寄せ・右寄せ）
  - ライト／ダーク／システム連動のカラーテーマ
  - 候補表示の1行／2行切替・キータップ振動のオン／オフ

・安心のプライバシー設計
  - 通信権限なし・ストレージ権限なし・広告なし・アクセス解析なし（Google Playの「このアプリについて→アプリの権限」からインターネット通信権限がないことを確認できます）
  - パスワード欄や学習禁止指定の入力欄では、変換学習・絵文字履歴の記録を自動停止
  - 学習した候補は長押しで1件ずつ削除でき、設定画面から学習データと絵文字履歴の一括消去も可能
  - Androidクラウドバックアップ・端末間転送の対象から除外
  - オープンソース（Apache 2.0）としてソースコードをGitHubで公開しています（https://github.com/manpukuichiro/CommonIME_Android）

■ 初期設定の方法
1. アプリを開き「1. 日本語共通ライブ入力を有効にする」から本アプリをオンにします。
   ※ 有効化時にAndroidの仕様で注意ダイアログが表示されますが、本アプリは通信権限を持たず外部送信は一切行いません。
2. 「2. キーボードを選ぶ」から「日本語共通ライブ入力」を選択します。
3. 画面内の「入力を試す」欄で動作や設定をお試しいただけます。

■ 動作環境
Android 11（API 30）以降
```

---

## 2. ストア設定・連絡先

| 項目 | 設定値 |
|---|---|
| アプリまたはゲーム | アプリ |
| 無料または有料 | 無料 |
| カテゴリ | ツール |
| タグ（任意） | ツール、仕事効率化 |
| デベロッパー メールアドレス | `manpukuichiro@gmail.com` |
| プライバシーポリシーURL | `https://scrapbox.io/manpukuichiro/Privacy_Policy_of_Japanese_CommonIME` |
| ウェブサイト（任意） | `https://scrapbox.io/manpukuichiro/` |

---

## 3. アプリのコンテンツ（審査向け回答ガイド）

### データ セーフティ
- **アプリで必須のユーザーデータの種類を収集または共有していますか？** → **いいえ**
  - 本アプリは`INTERNET`権限を持たず、広告SDK・解析SDK・クラッシュ送信SDKを一切含みません。学習データ・絵文字履歴・ユーザー辞書・設定はすべて端末内のアプリ専用領域のみに保存されます。

### 広告
- **アプリに広告が含まれていますか？** → **いいえ**

### アプリへのアクセス権限
- **すべての機能を特別なアクセス権なしで利用できますか？** → **はい**（ログイン不要）

### コンテンツ レーティング（IARC）
- 暴力・性表現・賭博・ユーザー生成コンテンツ共有・位置情報共有・外部通信：すべて**いいえ** → 全年齢対象（PEGI 3 / ESRB Everyone等）

### ターゲット ユーザー
- 対象年齢層：**13歳以上**（子ども向けファミリーポリシーの対象にしないことで審査がスムーズになります）

### アプリの整合性（自動保護）
- **自動保護（Automatic integrity protection）** → **オフ推奨**
  - オンにするとGoogle Play配信時に`com.android.vending.CHECK_LICENSE`（「Google Playライセンスの確認」）権限が自動付与される場合があるため、権限ゼロ・完全オフライン設計を維持するならオフのままにします。

---

## 4. リリースノート（v1.46）

```
日本語共通ライブ入力v1.46を公開しました。
・ハードネガティブ再蒸留により第2段Transformerリランカーの変換精度を向上
・F6 / F7・候補欄「あ」「ア」で確定した語（2〜16文字のかな）の学習に対応
・「3がつ5か → 3月5日」「15じはん → 15時半」「30ぷん → 30分」「500えん → 500円」など数字＋日付・時刻・助数詞の動的変換を拡充
・スマホQWERTY配列での隣接誤打（長音キー含む）および順逆転・4文字ローマ字の打ち間違い補正を強化
・改行をまたぐ際の変換文脈取得を統一し、改行直後の変換精度を改善
```

---

## 5. ローカル生成済みのストア素材（`store_assets/`）

Play Consoleへそのままアップロードできる素材を`store_assets/`に出力しています（Git管理外）。

- アプリアイコン（512×512 PNG）：`store_assets/play_icon_512.png`
- フィーチャーグラフィック（1024×500 PNG）：`store_assets/feature_graphic_1024x500.png`
- スマホ用スクリーンショット：`store_assets/screenshots/`

---

## 6. English Store Listing（`en-US` 登録用テキスト）

### App name（30 chars max）
```
Japanese CommonIME
```
（Alternative: `Japanese CommonIME - Offline` / 28 chars）

### Short description（80 chars max）
```
100% offline Japanese keyboard with zero internet permission. Flick & QWERTY.
```
（77 chars）

### Full description（4000 chars max）
```
Japanese CommonIME is a privacy-first, completely offline Japanese keyboard (IME) for Android.
Because the app has zero internet permission (no INTERNET permission), its dictionaries, neural conversion models, and learning data all run locally on your device—nothing you type is ever sent to an external server.

■ About the Name "Common"
"Common" reflects that the Japanese conversion core is designed as a shared engine across platforms. Currently, only the Android version is publicly available.

■ About the On-Device AI
The app's on-device AI consists of compact neural reranking models (a lightweight neural reranker and a quantized Transformer reranker distilled from llm-jp-3-1.8b) dedicated solely to ranking Japanese kana-kanji conversion candidates in context.
Running entirely on your smartphone's CPU, these models re-rank candidates generated by the dictionary and statistical language model for natural single-shot conversion of full sentences, everyday conversation, and mixed numeric expressions (e.g., 1ねんかん → 1年間).
* This is not a cloud-based chatbot or generative AI, and it performs zero network communication.

■ Key Features
- Flick & Romaji QWERTY Support
  Switch easily between Japanese 12-key Flick for fast one-handed typing and Romaji QWERTY for PC-style input (English input always uses QWERTY). Includes cursor movement keys and swipe-to-move on the spacebar, an optional top number row (1–0) for QWERTY, an optional cross direction guide for Flick, and long-press Space to switch keyboards.

- Live Conversion Mode (On by default, toggleable)
  Automatically converts your entire reading as you type with instant candidate updates. Choose from 5 reaction speeds (Cautious to Fastest), with auto-commit on sentence-ending punctuation (。！？) or long clauses, Undo right after auto-commit, on-demand clause boundary editing, and quick full-hiragana/katakana commit buttons.

- Hardware Keyboard (Bluetooth / USB) Support
  Automatically switches to romaji input with live conversion and a compact candidate bar when a physical keyboard is connected. Supports standard shortcuts including Zenkaku/Hankaku, Ctrl+Space, Alt+`, Space/arrow keys, Shift+Left/Right for clause resizing, F6/F7 for hiragana/katakana, and 1–9 for candidate selection.

- Typo Correction & Next-Word Prediction
  Suggests offline corrections for flick/QWERTY typos (e.g., ありがとえ → ありがとう) and predicts likely next words right after committing (e.g., ありがとう → ございます).

- Everyday Convenience
  - User Dictionary: Register email addresses, names, and phrases to appear at the top of candidates, with TSV export and TSV / Gboard ZIP / MS-IME / JSON import
  - Dynamic Date & Time: Type きょう, あした, いま, ことし, etc. for dates (Western/Japanese eras) and time
  - Emoji Picker: Categories, Japanese/English search, skin tone selector, and recent history (up to 64 items)
  - Customizable Keyboard Height (Small / Normal / Large), One-Handed Mode (Left / Right), and Keypress Vibration toggle
  - Light / Dark / System Color Theme, 1-row or 2-row Candidate Strip, and English / Japanese UI language switch

- Privacy-First Design
  - Zero internet permission, zero storage permission, no ads, no analytics (verifiable under "About this app → App permissions" on Google Play)
  - Automatically pauses learning and emoji history in password and incognito fields
  - Long-press any learned candidate to remove it, or clear all learning data and emoji history in settings
  - Excluded from Android cloud backup and device-to-device transfer
  - Open source (Apache 2.0): https://github.com/manpukuichiro/CommonIME_Android

■ Getting Started
1. Open the app and tap "1. Enable Japanese CommonIME" to turn it on.
   * Android shows a standard system warning when enabling any keyboard, but this app has no internet permission and never sends data externally.
2. Tap "2. Choose keyboard" and select "Japanese CommonIME".
3. Test typing and customize settings right inside the app.

■ Requirements
Android 11 (API 30) or later
```

### Release notes（v1.46 / 500 chars max）
```
Japanese CommonIME v1.46:
- Improved conversion accuracy with a hard-negative re-distilled 2nd-stage Transformer reranker
- Added learning support for hiragana/katakana commits via F6 / F7 and the あ / ア buttons (2–16 kana)
- Expanded numeric date, time, and counter conversions (e.g. 3がつ5か → 3月5日, 15じはん → 15時半, 500えん → 500円)
- Enhanced smartphone QWERTY typo correction (transpositions, 4-char typos, and '-' key neighbors)
- Unified line-scoped context extraction for more accurate conversion after line breaks
```
