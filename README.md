# 日本語共通ライブ入力（Japanese CommonIME Android）

完全オフラインで動作するAndroid向け日本語入力アプリ（IME）です。インターネット通信権限（`INTERNET`）を持たず、変換辞書・統計言語モデル・端末内軽量ニューラル／Transformerリランカー・学習データのすべてが端末内だけで完結します。

- Google Play：https://play.google.com/store/apps/details?id=com.manpukuichiro.commonime
- プライバシーポリシー：[docs/PRIVACY_POLICY.md](docs/PRIVACY_POLICY.md) / https://scrapbox.io/manpukuichiro/Privacy_Policy_of_Japanese_CommonIME
- ウェブサイト：https://scrapbox.io/manpukuichiro/

## 主な機能

- **完全オフライン高精度変換**：辞書（UniDicベース＋固有名詞）＋Kneser-Ney言語モデル＋小型ニューラルリランカー＋`llm-jp-3-1.8b`から蒸留した量子化小型Transformerリランカーをすべて端末内CPU上で実行します。長文や日常会話、数字混じり表現（`1ねんかん → 1年間` 等）まで自然に一発変換します。
- **フリック入力＆ローマ字QWERTY両対応**：設定から日本語フリック配列／ローマ字QWERTY配列を切り替え可能（英語入力は常にQWERTY）。QWERTY配列ではスペースキー左右のカーソル移動キーとスペースの左右フリック移動、フリック入力では十字ガイド表示（オン／オフ可）に対応します。
- **ライブ変換（既定オン・オフ切替可）**：確定するまで読み全体を1単位として自動変換し、候補欄は待ち時間ゼロで即時更新します。反応速度は5段階（慎重・ゆっくり・標準・速め・最速）から選択でき、句点（。！？）や長文での自動確定・直前の自動確定を「戻す」機能・オンデマンド文節編集（文節移動・境界伸縮）に対応しています。
- **打ち間違い補正＆次語予測**：フリックの押し損じ（`ありがとえ → ありがとう` 等）の補正候補や、確定直後の次語予測（`ありがとう → ございます` 等）をオフラインで提示します。
- **日常入力の便利機能**：
  - ユーザー辞書（単語登録）：読みと単語・定型文を登録し、変換最上位に表示（TSVエクスポート／TSV・Gboard ZIP・JSONインポート対応）
  - ハードウェアキーボード（Bluetooth／USB）対応：ローマ字入力・ライブ変換・専用候補バー表示・ショートカット切替（`半角/全角`・`Ctrl+Space`・`Alt+\`` 等）
  - 日付・時刻の動的変換：`きょう` `あした` `いま` `ことし` 等から西暦・和暦・時刻を提示
  - 絵文字ピッカー：Unicode Emoji 17.0 / CLDR 48日本語検索・カテゴリ・肌の色選択・履歴（最大64件）
  - キーボード高さ調整（小・標準・大）・片手モード（オフ・左寄せ・右寄せ）・キータップ振動オン／オフ
  - カラーテーマ（自動・ライト・ダーク）・候補表示行数（1行・2行）
  - スペースキー長押しでのキーボード切替ショートカット
  - 候補の長押しによる学習からの個別削除、設定画面からの学習データ・絵文字履歴の一括消去

## 使い方

1. アプリ一覧から **日本語共通ライブ入力** を開き、「1. 日本語共通ライブ入力を有効にする」から本アプリを有効化します。
2. 「2. キーボードを選ぶ」から **日本語共通ライブ入力** を選択します。
3. 画面内の「入力を試す」欄や普段のアプリで入力できます。歯車アイコンから設定画面を直接開けます。

## ユーザー辞書のインポート／エクスポート形式

設定画面の **「ユーザー辞書（単語登録）」** から単語のインポート・エクスポートができます。

### インポート対応形式

- **TSV / テキスト（`.txt` / `.tsv`）**：1行1単語のタブ区切り（`読み<Tab>単語`）。3列目以降（品詞・コメント等）は自動無視され、`#` または `!` で始まるコメント行・空行もスキップします。本アプリのエクスポートファイル、Microsoft IME、Google 日本語入力（Mozc）のテキスト出力に対応しています。
  ```tsv
  # コメント行はスキップされます
  めあど	example@gmail.com	名詞
  よろしく	よろしくお願いいたします
  ```
- **Gboard エクスポート ZIP（`.zip`）**：Gboard の単語リストエクスポートで作成した ZIP ファイルをそのまま選択できます（ZIP 内の `.txt` / `.tsv` / `.json` 等を自動読み込み）。
- **JSON（`.json`）**：オブジェクトの配列形式で、各要素に `r`（または `reading`）と `s`（または `surface`）を指定します。
  ```json
  [
    {"r": "めあど", "s": "example@gmail.com"},
    {"reading": "よろしく", "surface": "よろしくお願いいたします"}
  ]
  ```

### 文字コード・制限事項

- **文字コード**：UTF-8（BOMあり／なし）、UTF-16LE / UTF-16BE（BOMあり）、Shift_JIS（MS932）を自動判定します。
- **エクスポート形式**：UTF-8 TSV（既定ファイル名 `commonime-user-dictionary.txt`、`読み<Tab>単語<Tab>名詞`）。
- **上限**：ファイルサイズ最大 **2 MB**（ZIP 展開後含む）、登録件数最大 **500 件**、読み・単語はそれぞれ最大 **200 文字**。
- **正規化と重複**：読みのカタカナはひらがな、全角英数字は半角小文字へ正規化され、重複する「読み＋単語」は自動スキップされます。インポート時に「追加して取り込む」または「置き換える」を選択できます。

## プライバシーとデータ管理

- `INTERNET` 権限を持たず、広告SDK・解析SDK・トラッキングツールを一切含みません。
- 辞書・言語モデルはgzip圧縮（`.bin.z`）でAPK内に同梱し、初回起動・更新時にのみ `noBackupFilesDir/models/` へ展開して読み取り専用 `mmap` します。
- 学習データはアプリ専用領域の `learning.bin`、ユーザー辞書・絵文字履歴・設定はアプリ専用SharedPreferencesにのみ保存します。
- パスワード欄・学習禁止指定（`IME_FLAG_NO_PERSONALIZED_LEARNING`）の入力欄・設定で学習オフの場合は、学習順位の利用および学習・絵文字履歴の記録を自動停止します。
- Androidクラウドバックアップおよび端末間データ転送の対象から除外しています（API 30用 `backup_rules.xml`・API 31+用 `data_extraction_rules.xml` とも全領域除外）。

## 変換コアと出典

Windows版 CommonIME（`CommonIME_Win`）のC++20共通変換コア（`KanaKanjiConverter`・`ConversionSession`・`CandidateLearning`・`RomajiComposer`・`TransformerReranker`）をJNI経由で使用しています。

- 元ソースのハッシュ記録：[docs/windows-source-hashes.json](docs/windows-source-hashes.json)
- 絵文字データ出典：[docs/emoji-sources.json](docs/emoji-sources.json)（生成スクリプト：`tools/generate_emoji_catalog.py`）
- サードパーティライセンス・出典：`app/src/main/assets/licenses/`（アプリ内「OSS ライセンス・出典」からも全文閲覧可能）

## ライセンス

- 本リポジトリのソースコードは [Apache License, Version 2.0](LICENSE) の下で公開しています（帰属表示：[NOTICE](NOTICE)）。
- 同梱の言語モデル（`app/src/main/assets/models/commonime-language-model.bin.z`）は **CC BY-SA 4.0** の下で提供します。
- その他の同梱辞書・絵文字データ・サードパーティライブラリのライセンスは [app/src/main/assets/licenses/THIRD_PARTY_NOTICES.md](app/src/main/assets/licenses/THIRD_PARTY_NOTICES.md) および同ディレクトリ内の各ライセンス本文を参照してください。

## ビルドと検証

- 対応OS：Android 11（API 30）以上（compileSdk 36.1 / targetSdk 36 / minSdk 30）
- 既定ABI：`arm64-v8a`（x86_64エミュレーター向けには `-PincludeX86_64=true` を指定）
- 16 KB ELFページサイズアライメント（`-Wl,-z,max-page-size=16384`）およびリリースビルドでのネイティブデバッグシンボル（`SYMBOL_TABLE`）生成に対応
- ツール要件：JDK 21、Android NDK 28.2.13676358、CMake 3.22.1

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug --console=plain
.\gradlew.bat connectedDebugAndroidTest --console=plain
```

検証履歴は [docs/VALIDATION.md](docs/VALIDATION.md) に記録しています。

参考公式資料：
[入力方式の作成](https://developer.android.com/develop/ui/views/touch-and-input/creating-input-method)、
[NDK/CMakeのセットアップ](https://developer.android.com/studio/projects/install-ndk)。
