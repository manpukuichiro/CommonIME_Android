# 検証結果（2026-09-05）

本文中の画像・UIダンプ・APKハッシュはローカルの検証資料です。Gitには含めず、検証内容と出典を記録した文書を保存しています。以下は各バージョンの検証時点の記録です。

## 成果物

- `app/build/outputs/apk/debug/app-debug.apk`：Android 15以上、arm64-v8a / x86_64。
- デバッグ署名の個人利用版。公開・コミット・プッシュは行っていません。このフォルダーは作業開始時点でGitリポジトリではありませんでした。

## ビルド

`assembleDebug testDebugUnitTest lintDebug` 成功。最終レイアウト調整後にも再実行しました。

- 単体テスト3件：フリック方向、濁点・半濁点・小書き、補助漢字/絵文字の削除。
- Pixel_10 AVD（Android 17 / x86_64 / 16KBページ）で結合テスト7件、失敗0。
- 結合テストは実辞書を読み、文脈順位、プレビュー保持、文節移動・境界、永続学習・学習禁止、補正の非学習、固有名詞予測・Unicode、実タッチイベントを確認。
- Lintはエラー0、警告20。SDK/ライブラリ更新案、未使用テンプレート資源、描画時割り当て等の改善提案が残ります。
- 元のC++コアには省略初期化・未使用定数のコンパイラー警告があります。変換ロジックを変えるための修正は加えていません。

レポート：`app/build/reports/tests/testDebugUnitTest/`、`app/build/reports/androidTests/connected/`、`app/build/reports/lint-results-debug.html`。

## IME画面の操作検証

エミュレーターにインストールし、Android設定でIMEを有効化・選択して確認しました。

1. 画面上のフリックキーから「にほんご」と入力。
2. 「日本語」が候補先頭に出ることを確認し、タップして確定。
3. ABCへ切り替え、画面上のQWERTYキーから「 hello」を入力。
4. 入力先のEditTextが「日本語 hello」であることをUI階層から確認。
5. 縦向き・横向きのキー表示を目視確認。ナビゲーション重なりと横向きの文字/下段の切れを調整。

証拠：`japanese-preview.png`、`japanese-committed-ui.xml`、`mixed-input-ui.xml`、`flick-keyboard.png`、`qwerty-keyboard.png`、`landscape-keyboard.png`。

実機へのインストール・実機での操作確認はまだ行っていません。パスワード欄での学習禁止はコアテストと入力属性判定のコード確認で検証しており、外部アプリごとの入力欄・端末固有の挙動は今後の実機確認対象です。

## 移植元の一致確認

辞書・言語モデル・線形リランカー・ニューラルリランカーの4ファイルについて、Windows作業ツリーとAndroid assetsのSHA-256一致を確認済み。`windows-source-hashes.json` に元ソースも含めて記録しています。

## 1.1 フリックUI変更（2026-09-05）

- 4段5列の標準フリック配列、白いかなキー・灰色の操作キーへ変更。
- 十字ガイドの押下表示、左上の未確定入力取り消し、数字/絵文字/英語への切替を実装。
- 固定高の候補欄と「⋯」メニューで、文字入力のたびにキー位置が動かない配置に変更。
- ビルド、単体テスト3件、結合テスト7件、Lintが成功。新配列で「にほんご」のフリック入力、および削除した「に」の復元をUI階層で確認。
- 実機Pixel 10に更新インストール成功。versionCode=2 / versionName=1.1、ランチャー起動成功。実機の起動画面とQWERTY表示を確認。日本語フリック配列と入力動作はエミュレーターで確認。
- 表示証拠：flick-reference-layout.png、flick-direction-guide.png。入力証拠：flick-new-input.xml、flick-undo-input.xml。

## 1.2 日本語QWERTY・補正順位・操作改善（2026-09-05）

- 5段の標準QWERTY配列を実装。設定で日本語フリック／QWERTYを選択・保存し、表示中の配列にも即時反映。
- Windowsコミット53ca721のKanaKanjiConverter.cpp/.hとUniDic辞書を反映。C++差分はWindows APIのUTF変換と未使用引数処理の移植対応のみ。
- 実辞書で「プロジェクト」「適切性」「可能性」「必要性」「重要性」「日本語」が補正に奪われず先頭になることをフリックとローマ字で検証。「nihpngo」「nihongoo」の補正も先頭に日本語を出す。
- ローマ字の逐次入力、促音・拗音・アポストロフィ・末尾n・削除後の確定済み「ん」を検証。候補プレビュー順序保持も確認。
- 削除の長押しは400ms後に開始、65ms間隔。実Viewのタッチテストで単発クリック・連続動作・UP/CANCEL・キー外移動・View破棄による停止を確認。
- assembleDebug / testDebugUnitTest / lintDebug / connectedDebugAndroidTest成功。単体テスト3件、エミュレーター結合テスト10件、失敗0。最後の未入力ラベル削除後にもassembleDebug / lintDebug成功。Lintはエラー0・警告26（翻訳用文字列資源化、未使用資源、既存描画等の改善提案）。
- エミュレーターで画面のキーからnihongoを入力→にほんご→候補タップで日本語と確定、メニューで英語へ変更して「日本語 hello」を確認。設定リンク・保存済みQWERTY選択・表示中のフリックへの変更を確認。
- 実IMEで「にほんご」を長押し削除し、直後の「あ」が650ms後も残ることを確認。未入力の候補欄にCommonIME表示がないことを確認。
- 証拠：qwerty-reference.png、qwerty-preview.png、qwerty-input.xml、qwerty-mixed.xml、qwerty-menu.xml、qwerty-settings-link.xml、delete-hold.xml、layout-switch-live.png。
- Pixel 10へデータを保持した更新インストール成功。versionCode=3 / versionName=1.2、ランチャー解決・起動成功。新配列と長押し削除の操作検証はエミュレーターで実施。

## 1.3 左下の日英トグル（2026-09-05）

- フリック／日本語QWERTYで「あa」、英語QWERTYで「ぁA」を左下の丸ボタンに表示。共通の切り替え処理で日本語設定を保持する。
- QWERTYの?123はトグルの右隣に配置。読点・絵文字・スペース・句点・左右・確定も保持。
- assembleDebug / lintDebug成功。エミュレーター上でフリック→英語→フリック、日本語QWERTY→英語→日本語QWERTYを実タップで確認。未確定の「に」から切り替え、英語「a」を入力して「にa」が保持されることを確認。
- 証拠：toggle-flick.png、toggle-flick-return.png、toggle-english.png、toggle-qwerty.png、toggle-input.xml。

## 1.4 記号画面・メニュー（2026-09-05）

- 数字10キー・記号10キー・追加記号切替と7キーと削除・広いスペースを持つ下段の4段に変更。白い文字キーと灰色の操作キー、左下の日英トグルを使用。
- 記号画面に入る直前の入力言語を保持し、日本語は「あa」・英語は「ぁA」を表示。追加記号ページとテンキーにも同じトグルを配置。
- 三点メニューを「設定」「キーボード切り替え」だけに統一。変換中の追加項目も削除。
- assembleDebug / lintDebug成功。エミュレーターの実タップで基本記号・追加記号・テンキーから「@¥/√「」1590」の入力を確認。日英それぞれの記号画面、追加記号、テンキーの表示を確認。記号画面と変換開始後のメニューが同じ2項目であることをUI階層で確認。
- 証拠：symbols-reference.png、symbols-english.png、symbols-extra.png、symbols-numpad.png、symbols-input.xml、two-item-menu.xml、two-item-conversion-menu.xml。
- Pixel 10へデータを保持して更新インストール成功。versionCode=5 / versionName=1.4を確認。

## 1.5 フリックのかな文字サイズ（2026-09-05）

- あ・か・さ・た・な・は・ま・や・ら・わのキー文字を通常32→29、横向きの小型配列26→24（いずれもdensity倍率前）へ縮小。
- assembleDebug成功。エミュレーターで中央配置と余白を確認（flick-smaller-font.png）。Pixel 10へ更新インストールし、versionCode=6 / versionName=1.5を確認。

## 1.6 フリックのかな文字をさらに10%縮小（2026-09-05）

- 1.5から通常29→26.1、横向き24→21.6へ10%縮小。
- assembleDebug成功。Pixel 10へ更新インストールし、versionCode=7 / versionName=1.6を確認。

## 1.7 絵文字一覧・ボタン移動（2026-09-05）

- Unicode Emoji 17.0の3,953項目（3,944種類＋9構成要素）、CLDR 48の日本語名、Noto Color Emojiを同梱。カテゴリ・スクロール・最近使った絵文字・ローマ字／英語検索・長押しの肌色選択を実装。
- フリックとQWERTYの顔ボタンを共通ヘッダーの三点メニュー左隣へ移動。QWERTYで空いた幅を読点・句点へ等分して追加。フリックの?123は左列の全幅を使用。
- 単体テスト3件、エミュレーター結合テスト14件が成功。全3,953項目への到達と同梱フォントでの表示、検索、肌色、履歴の保存・重複除去・学習禁止、結合絵文字の削除を検証。既存の変換・削除長押しテストも成功。
- 最後のボタン移動と横画面の高さ調整後にassembleDebug / lintDebug成功。フリック・QWERTYの上部ボタン、広げた句読点、絵文字一覧を開く操作、横画面で検索結果1行が欠けずに表示されることをエミュレーターで確認。
- 実タップでnekoから猫を検索して入力、肌色付きの手を入力、削除1回で手全体を消す動作を確認。検索文字が入力先に混入しないことをUI階層で確認。
- 表示証拠：emoji-header-flick.png、emoji-header-qwerty.png、emoji-palette-final.png、emoji-variants.png、emoji-search-neko.png、emoji-recent.png、emoji-search-landscape-final.png。入力証拠：emoji-search-inserted.xml、emoji-skin-inserted.xml、emoji-delete.xml。
- Pixel 10へデータを保持する更新インストール成功。versionCode=8 / versionName=1.7を確認。新UIの操作検証はエミュレーターで実施。

## 1.8 フリック十字ガイド設定（2026-09-05）

- 設定に「フリックの十字ガイドを表示」を追加。既定値はオン、SharedPreferencesに保存し、表示中のフリックにも反映。オフでも方向判定と入力処理、キー上の選択文字表示を保持。
- assembleDebug / lintDebug成功。エミュレーターでオン時の十字表示、オフ時の非表示と左フリックによる「い」の入力を実操作で確認。設定変更時に未確定の「あ」が保持され、その後「あい」と入力できることを確認。
- アプリの停止・再起動後も設定がオフで復元されることをUI階層で確認。証拠：flick-guide-on.png、flick-guide-off.png、flick-guide-off-input.xml、flick-guide-saved.xml。
- Pixel 10に更新インストール成功。versionCode=9 / versionName=1.8を確認。設定と入力の操作検証はエミュレーターで実施。

## 1.9 絵文字検索の入力方式（2026-09-05）

- 絵文字検索で直前のフリック・日本語QWERTY・英語QWERTYを使用。フリックはかな直接入力と濁点・小文字、日本語QWERTYはWindowsのローマ字処理、英語は英字のまま検索。十字ガイドの設定も反映。
- 検索中の左下トグルは検索欄内で日英を切り替え、入力済みの検索語を保持。検索中の削除・空白・確定は入力先アプリを操作しない。
- assembleDebug / lintDebug / testDebugUnitTest / connectedDebugAndroidTest成功（単体3件・エミュレーター結合15件）。入力方式、濁点、ローマ字削除、末尾n、切り替え後の検索語保持を追加検証。表示の最終調整後もassembleDebug / lintDebug成功。
- エミュレーターの実タップで、フリックの「ねこ」、日本語QWERTYのneko→「ねこ」、英語QWERTYのcatから猫の検索結果を確認。絵文字を選び、検索欄をクリアして空の検索欄で削除後、入力先が「🐈」だけであることをUI階層で確認。横画面の検索キーと結果1行の表示も確認。
- 証拠：emoji-mode-flick-neko.png、emoji-mode-qwerty-neko.png、emoji-mode-english-cat.png、emoji-mode-query-target.xml、emoji-mode-landscape-search.png。フリックの証拠画像は最終調整（クリアと句点のラベル表示修正）前のもの。
- Pixel 10にデータを保持して更新インストール成功。versionCode=10 / versionName=1.9を確認。画面操作の検証はエミュレーターで実施。

## 1.10 QWERTYの高さ（2026-09-05）

- 通常の日本語・英語QWERTYの5段を、それぞれ縦向き56→67.2dp、横向き38→45.6dpへ20%拡大。ピクセル変換時に丸め、文字サイズ・キー幅・候補欄は維持。
- assembleDebug / lintDebug / git diff --check成功。エミュレーターで日本語・英語の縦向きと、日本語の横向きの表示を確認。最下段まで画面内に収まることを確認。
- 証拠：qwerty-height-20.png、qwerty-height-20-ja.png、qwerty-height-20-landscape.png。
- versionCode=11 / versionName=1.10のAPKを作成。実機はADB未接続のため更新インストール未実施。

## 1.11 Windows版と共通のアプリアイコン（2026-09-05）

- Windows版CommonImeProfile.icoの256px PNGを無加工で抽出。白背景と前景の余白を設け、通常・丸型・テーマ対応アイコンに使用。Androidテンプレートの旧WebPアイコンを削除。出典はicon-source.md。
- assembleDebug / lintDebug成功。エミュレーターのAndroidアプリ情報画面で、白い丸背景に丸Cのマークが欠けずに表示されることを確認（icon-details.png）。
- Pixel 10へデータを保持した更新インストール成功。versionCode=12 / versionName=1.11を確認。1.10のQWERTY高さ20%拡大も含む。

## 1.12 候補2行と操作ボタン配置（2026-09-05）

- 候補欄を固定2行に変更。順位順に1行目→2行目へ折り返し、残りは横スクロール。右端の1行目に三点メニュー、2行目に絵文字ボタンを固定。長い候補は表示幅内で省略し、アクセシビリティ用のラベルには全文を保持。
- assembleDebug / lintDebug / testDebugUnitTest / connectedDebugAndroidTest成功（単体3件・結合16件）。折り返しと次ページ、2行目のクリック、狭幅での再配置、候補消去時のスクロール復帰を実Viewで検証。
- エミュレーターでフリック・QWERTYの2行表示を確認。「あ」の2行目の「ア」をタップし「ア」と確定したことをUI階層で確認。新位置から2項目メニューと絵文字一覧を開けること、横画面で全段が収まることを確認。
- 証拠：candidates-two-row-flick.png、candidates-two-row-qwerty.png、candidates-second-row-input.xml、candidates-two-row-menu.xml、candidates-two-row-emoji.png、candidates-two-row-landscape.png。
- Pixel 10にデータを保持して更新インストール成功。versionCode=13 / versionName=1.12を確認。画面操作検証はエミュレーターで実施。

## 1.13 候補行数の設定（2026-09-05）

- 「候補の表示行数」で1行／2行を選択・保存。初期値は2行。表示中も候補欄だけを再構築し、未確定の読みや変換状態を保持。1行時は右端に絵文字・三点メニューを横並び、2行時は三点メニューを上・絵文字を下に配置。
- assembleDebug / lintDebug / testDebugUnitTest / connectedDebugAndroidTest成功（単体3件・結合16件）。2行表示の折り返しに加え、1行の連続配置と候補選択を実Viewで確認。
- エミュレーターで未確定の「あ」を保って1行→2行→1行へ即時変更されること、プロセス停止・再起動後も1行設定が保存されることを確認。
- 証拠：candidate-row-one.png、candidate-row-two-live.png、candidate-row-return.xml、candidate-row-saved.xml。
- Pixel 10へ更新インストール成功。versionCode=14 / versionName=1.13を確認。

## 1.14 長音から全角チルダの候補（2026-09-06）

- 「ー」単独の変換候補に全角「～」（U+FF5E）を追加。既存の候補順を維持し、「こーひー」などの単語には単独の「～」候補を追加しない。
- assembleDebug / lintDebug / testDebugUnitTest成功。起動完了後のエミュレーターでconnectedDebugAndroidTest成功（単体3件・結合17件）。フリックと日本語QWERTYの予測候補、選択後の文字、変換開始時の候補保持、重複しないことを検証。
- エミュレーターの日本語QWERTYで「ー」から「～」候補をタップし、入力先の文字がU+FF5EであることをUI階層で確認。証拠：tilde-candidates.png、tilde-input.xml。
- Pixel 10へデータを保持して更新インストール成功。versionCode=15 / versionName=1.14を確認。

## 1.15 自然なひらがな表記の優先（2026-09-06）

- 挨拶・お礼・お詫び・定型表現と、ひらがな表記が自然な副詞などの明示的な語リストを追加。読み全体が一致するときだけ既存のひらがな候補を先頭へ移動し、漢字などの代替表記を残す。補正候補が対象のひらがな候補より先に挿入されることも防止。
- assembleDebug / lintDebug / testDebugUnitTest / connectedDebugAndroidTest成功（単体3件・結合18件）。33表現をフリック・日本語QWERTYで検証し、先頭候補・重複なし・変換開始時の候補保持と選択を確認。「日本語」「感謝」「学校」「適切性」の漢字優先と、既存の補正・文脈変換テストも成功。
- エミュレーターでarigatouから「ありがとう」が先頭に表示され、タップで確定できることを確認。証拠：hiragana-ranking.png、hiragana-ranking-input.xml。
- Pixel 10へデータを保持して更新インストール成功。versionCode=16 / versionName=1.15を確認。

## 1.16 丸括弧から各種括弧の候補（2026-09-06）

- 「（」「）」から各12種類の開き括弧・閉じ括弧、「（）」から対応する12種類の括弧ペアを表示。既存のかぎ括弧変換を拡張し、入力した丸括弧を先頭に保持。
- assembleDebug / lintDebug / testDebugUnitTest / connectedDebugAndroidTest成功（単体3件・結合19件）。開き・閉じ・ペアの全36候補の表示順、選択後の文字、予測から変換への候補保持と、既存のかぎ括弧候補を検証。
- エミュレーターの「や」の左右フリックから「（）」を入力し、候補の「【】」を選んで両方の括弧が確定することを確認。証拠：bracket-pairs.png、bracket-pair-input.xml。
- 最終APKをPixel 10へデータを保持して更新インストール成功。versionCode=17 / versionName=1.16を確認。

## 1.17 語末の長音から波線候補（2026-09-06）

- 末尾の連続する「ー」を全角「～」にした読み・先頭候補の表記違いを追加。語中の長音は保持。「こんにちはー」「こんばんはー」には「こんにちわ～」「こんばんわ～」も追加し、挨拶の波線候補が補正で押し下げられないようにした。
- assembleDebug / lintDebug / testDebugUnitTest成功。最終修正後もassembleDebug / lintDebug / connectedDebugAndroidTest成功（単体3件・結合20件）。フリック・日本語QWERTYで挨拶、連続長音、元の読みの保持、重複なし、上位表示と選択後の確定を検証。末尾が長音でない語への波線候補の非追加も確認。
- versionCode=18 / versionName=1.17のAPKを作成し、エミュレーターへインストール成功。Pixel 10は更新時にADB未接続のため、実機への更新は未実施。

## 1.18 左右キーによる部分変換（2026-09-13）

- 左右キーで未確定の読みを1文字ずつ移動し、先頭からカーソルまでを候補の対象に変更。対象範囲を背景色で示し、候補選択・確定キーは前半だけを確定して後半を未確定で保持。途中の挿入・削除・濁点操作、QWERTYの未完了ローマ字、範囲変更中の古い非同期候補の破棄に対応。
- assembleDebug / lintDebug / testDebugUnitTest / connectedDebugAndroidTest成功（単体3件・結合23件）。両配列での範囲変更、部分変換結果、後半保持、途中編集、先頭末尾の境界、末尾nと小書きかな・サロゲートペアを検証。
- エミュレーターの実操作で「きょうはいいてんき」から左5回→「今日は」を部分確定→「いいてんき」の候補表示と、その後の左右移動を確認。フリックでも「か｜な」への途中挿入・削除と「か」の部分確定後に「な」の候補が表示されることを確認。
- 証拠：prefix-before.xml、prefix-partial.png、prefix-reedit.png、prefix-flick-edit.xml、prefix-flick.png、prefix-flick-remaining.png。
- Pixel 10へデータを保持して更新インストール成功。versionCode=19 / versionName=1.18を確認。画面操作の検証はエミュレーターで実施。

## 1.19 英語切り替えボタンの小書き文字（2026-09-13）

- 「ぁA」を文字ごとに描画し、「ぁ」のサイズを28→20（density倍率前、約29%縮小）に変更。「A」は28で、文字列全体を中央配置。
- assembleDebug / lintDebug成功。エミュレーターの英語QWERTYで配置を確認（small-kana-toggle.png）。Pixel 10へ更新インストールし、versionCode=20 / versionName=1.19を確認。

## 1.20 入力どおりのカタカナ候補（2026-09-13）

- 変換対象の読みを文字どおりカタカナにした候補を原則2番目へ配置。先頭が該当する場合はそのまま保持し、既存候補があれば再利用して重複を防止。補正・予測候補を加えた後も順位を維持。
- assembleDebug / lintDebug / testDebugUnitTest / connectedDebugAndroidTest成功（単体3件・結合24件）。両配列で漢字語・挨拶・1文字・小書きかな・長音・誤入力を含む読みの正確なカタカナ表記、上位表示、重複なし、選択後の文字と候補順保持を検証。部分変換は選択範囲だけのカタカナ候補になることを確認。
- Pixel 10へデータを保持して更新インストール成功。versionCode=21 / versionName=1.20を確認。

## 1.21 Windows版の変換精度改善を同期（2026-09-15）

- GitHubのHEADとWindowsのローカルHEADが3f26a96752bcf585b83f57911cbfa1c8382afd0aで一致することを確認。前回同期53ca721からの変換コア6ファイルを統合。一般語頻度、名詞複合語、学習キャッシュと後続文節の文脈、句読点を含む予測、誤入力途中の予測補完を反映。
- AndroidのJNIでも入力中の学習済み候補順位を反映。学習データはエンジン作成時に読み込み、キーごとの予測はキャッシュを使用。プライベート入力には学習順位を適用しない。
- カタカナ候補の位置はAndroidの2番目を維持。ひらがな優先、長音・波線、括弧、部分変換、Android用のUTF変換・アプリ専用ファイル保存・排他処理を保持。
- 辞書・モデル4ファイルのSHA-256はWindows最新版とすべて一致し、コピー不要。windows-source-hashes.jsonは最新の移植元に更新。Windows側の作業ツリーは変更なし。
- assembleDebug / lintDebug / testDebugUnitTest / connectedDebugAndroidTest成功（単体3件・結合27件）。「感じ」「低順位」「黄色い」などの順位、専門用語、誤入力からの「お台場海浜公園駅」の上位到達、句読点、学習後のプレビューとプライベート入力、既存のAndroid独自機能を検証。
- エミュレーターの日本語QWERTYで「かんじ」→「感じ・カンジ・漢字」の順を確認し、「感じ」のタップ確定を確認。証拠：windows-sync-kanji.png、windows-sync-input.xml。
- Pixel 10へデータを保持して更新インストール成功。versionCode=22 / versionName=1.21を確認。

## 1.22 QWERTYのスペース左右フリック（2026-09-16）

- 日本語・英語QWERTYから左右キーを削除し、その幅をスペースキーに追加。スペースを左右にフリックすると離した方向へ1文字移動。長押しは不要。通常タップは従来の空白入力・変換で、日本語の未確定入力では変換対象の範囲を変更する。
- assembleDebug / lintDebug / testDebugUnitTest / connectedDebugAndroidTest成功（単体3件・結合28件）。即時フリック、左右方向、1操作1文字、タップとの分離、縦方向の非入力、キャンセルと画面からの取り外し後の停止を検証。
- エミュレーターで「かな」を入力し、120msの左フリックで未確定の「か｜な」となって「か」の候補が表示されることを確認。スペースの拡幅と矢印の非表示も確認（space-flick-left.png）。
- Pixel 10へデータを保持して更新インストール成功。versionCode=23 / versionName=1.22を確認。

## 1.23 キーボード切り替え画面の配列名（2026-09-16）

- フリック・QWERTY用に固定IDのサブタイプを定義。日本語配列設定に応じてAndroidの有効なサブタイプを1つに同期し、「日本語フリック / 英語QWERTY」「日本語QWERTY / 英語QWERTY」を切り替え。設定画面再開時とIME表示時にも同期。他のIME使用中は入力方式の切り替えを呼ばない。
- assembleDebug / lintDebug成功。エミュレーターのAndroidキーボード選択画面で、QWERTYからフリックへ設定変更すると名前が切り替わり、CommonIMEの項目が1つだけ表示されることを確認。証拠：subtype-qwerty.xml、subtype-flick.xml。
- 使用API：InputMethodManager.setExplicitlyEnabledInputMethodSubtypes（API 34以降、minSdk 35で対応）。参考：https://developer.android.com/reference/android/view/inputmethod/InputMethodManager#setExplicitlyEnabledInputMethodSubtypes(java.lang.String,int[])
- Pixel 10へ更新インストール成功。versionCode=24 / versionName=1.23を確認。

## 1.24 記号画面の戻り先とQWERTYのページ切り替え（2026-09-16）

- 記号・追加記号・テンキーの左下ボタンは、切り替え前の入力言語へ戻す。通常の文字入力画面の日英トグルは継続。
- QWERTY由来の記号画面では、下段の高さと各キーの幅比率を通常QWERTYと揃え、?123と追加記号切り替えを同じ位置に配置。テンキー入口を3段目左端へ移動。フリック由来の記号配置は維持。
- assembleDebug / lintDebug成功。エミュレーターで日本語QWERTY→記号→追加記号→日本語QWERTY、英語QWERTY→記号→テンキー→英語QWERTY、日本語フリック→記号→日本語フリックの往復を確認。スクリーンショットでQWERTYと記号ページの下段ボタン位置一致を確認（symbol-before.png、symbol-after.png、symbol-extra.png、symbol-return-ja.png、symbol-tenkey.png、symbol-return-en.png、symbol-flick.png、symbol-return-flick.png）。
- Pixel 10へデータを保持して更新インストール成功。versionCode=25 / versionName=1.24を確認。操作検証はエミュレーターで実施。

## 1.25 CommonIME独自の配色とキー描画（2026-09-24）

- 深緑・アイボリー・淡い緑を共有するKeyboardStyleを追加。文字キーは5dpの角丸と細い縁取り、操作キーは淡い緑、確定キーは深緑と明るいアイコン、日英丸ボタンは深緑の枠線に変更。配置・サイズ・文字サイズ・タッチ処理は維持。
- 候補ボタンの標準背景と影を独自の縁取り・押下波紋へ変更。候補欄、未確定範囲、フリックガイド、絵文字検索とカテゴリも共通の配色を使用。未入力時の名称追加なし。
- assembleDebug / lintDebug成功。エミュレーターでフリック・QWERTY・「か」の候補・絵文字一覧を表示確認（theme-flick.png、theme-qwerty.png、theme-candidates.png、theme-emoji.png）。入力と絵文字画面への遷移を確認。
- Pixel 10へデータを保持して更新インストール成功。versionCode=26 / versionName=1.25を確認。表示・操作確認はエミュレーターで実施。

## 1.26 Windows版の不正分割・ニューラル順位保護（2026-09-24）

- 移植元のWindows作業ツリーはクリーン、HEADは1e9efce。前回基準3f26a96からの差分を確認し、24cebc25274be9a4712dc2eee6f39fa2eab86a4aの変換アルゴリズム変更を移植。不正な活用分割フラグを全文候補・文節解析から最終ニューラル順位付けまで保持し、該当経路への加点だけを抑制。候補は削除しない。名詞に続く感動詞「い」は末尾のみ対象。
- 1e9efceの全角「，」「．」の文境界認識もConverter/Sessionへ反映。Windows用UserSettings・設定アプリ・学習バックアップ管理は対象外。Androidのカタカナ2番目、ひらがな優先、括弧・波線候補、部分変換、保存形式、1.25の外観変更を維持。Windows側の変更なし。
- 辞書・モデル4ファイルは現Windows版とSHA-256が一致。windows-source-hashes.jsonのConverter2ファイルは24cebc2のGit blobハッシュと採用範囲を明記。他の基準ハッシュは従来のまま。
- 学習なしの隔離領域で同一JNI PREVIEWを移植前後で測定。「ていじゅんい」：低順位1→1位、体順位8→4位、貞順い7→8位（予測・カタカナを含むAndroid候補順）。「今日いらして」「黄色い」は双方1位を維持。ログ：build/sync-20260924/before.txt、after.txt（Git管理外）。少数の回帰例であり、一般的な精度向上率を示す測定ではない。
- assembleDebug / lintDebug / testDebugUnitTest / connectedDebugAndroidTest成功（単体3件、結合29件）。文脈「お言葉を心に」→「銘記いたし」1位、不正分割候補の到達性と順位、PREVIEW→BEGIN候補順の維持、既存変換と入力操作の回帰を確認。
- Pixel 10へデータ保持で更新インストール成功。versionCode=27 / versionName=1.26。動作テストはエミュレーターで実施し、実機での手動入力は未確認。テスト後のエミュレーターにもAPKを再インストール済み。

## 1.27 Windows 10月改善の反映（2026-10-26）

- Windows `24cebc2`→`b5c813c` の変換コア差分（ConversionSession / KanaKanjiConverter）を3-wayマージ。Windows設定（UserSettings）への依存は除去し初期値相当で動作。CandidateLearningのF7カタカナ学習・学習バックアップはAndroidに対応操作がないため未反映。
- 言語モデルをWindows同梱版（53,548,835 bytes、SHA-256 AD89AAA3…794B）へ更新。辞書・リランカーは変更なし。`noCompress += "bin"` でAPK内に非圧縮格納し、`AAsset_getBuffer` で直接マップ（失敗時は従来どおりコピー）。APKは約119MB。
- Android調整：補正候補の後置は読みに英字が残る場合のみ例外（補正が先頭）。句読点前の文節にも挨拶のひらがな優先を適用。
- 結合テスト `windowsOctoberConversionImprovements` を追加：本|を→を、「日本」|の→の、学校|にいく→に行く、「にほんご」→「日本語」、きょうは、いいてんき→今日は、いい天気、やじるし/みぎ→矢印、こと/より→合字かななし、補正候補の順序とプレビュー→変換の順序保持。
- 既存テストの期待値変更：nihongoo（有効なかな読み）は日本語（補正）が先頭ではなく候補内に到達可能、odaibakahinkou は候補内に到達可能（Windows eaf9954 の方針）。
- `assembleDebug testDebugUnitTest` 成功。一時AVD（Android 17 / x86_64 / 16KBページ）で結合テスト30件成功・失敗0。
- 実機Pixel 10へ `adb install -r` でデータを保持した更新インストール（versionCode=28 / versionName=1.27）。`am instrument` で30件中29件成功。失敗1件は `SpaceCursorGestureTest`（Activityを表示するテスト）で、端末が画面ロック中のためViewが描画されなかったもの。ロック解除後の再実行が必要。

## 1.27 スマホ向け改善：フリック補正・確定キー表示・事前読み込み（2026-10-26）

- **フリック補正**：かな補正の置換コストに、フリック配列の同一キー隣接方向（3500）・逆方向（5500）・隣接キー同方向（6500）を追加（従来は一律12000、濁点等は4000）。補正候補は設定オン（初期値）で先頭候補とカタカナの次へ最大2件。プレビュー→変換開始で順序が変わらないことを確認。設定オフでWindows版の順序。英字が残る読みは従来どおり補正が先頭。
- **確定キー**：`EditorInfo` のアクションから検索・送信・次へ・完了・移動・前へを表示、入力中は「確定」、`IME_FLAG_NO_ENTER_ACTION`・改行欄は矢印。独自ラベルは `actionId` があるときのみ表示し `performEditorAction` を実行。長いラベルはキー幅に合わせ縮小。
- **事前読み込み**：IME生成時と入力開始時にワーカースレッドでエンジンを作成し、非学習の試し変換で辞書ページを読み込む。エミュレーター289ms、Pixel 10で23〜30ms。
- 追加テスト：`flickSlipsAreRepairedOnTheFirstPage`（ありがとえ→ありがとう、にほんげ→日本語、さいしゃ→会社が2〜4番目・先頭は非補正・Windows順序との切り替え）、`EnterKeyLabelTest`。
- エミュレーターで32件成功、Lint成功。設定アプリの検索欄で確定キー「検索」、入力中「確定」を画面で確認。
- 実機Pixel 10へデータ保持の更新インストール、ロック解除状態で `am instrument` 32件成功（前回ロック中に失敗した `SpaceCursorGestureTest` も成功）。

## 1.27 確定後の次の語の予測（2026-10-27）

- `KanaKanjiConverter::PredictNext` を追加。既存の読みからの続き予測を `ContinueText` に分離して共用。確定済み文字列の現在の文節（最大12文字）から、末尾の最長の既知語と、その直前の既知語だけを文脈にする（任意の部分文字列で区切ると「う→いつ」等の雑音が出たため）。
- 候補は語の終わりで切れるものだけ（名詞・う段の終止形・終助詞/助詞などで終わる。「ござい」「言いたかっ」は除外）。1語ごとに5000の加算で短い候補を優先。先頭2文字が同じ候補は2件まで。言語モデルに句読点が含まれないため、句点の起こりやすさによる判定は使えなかった（すべて未知語扱い）。
- IME：確定後に候補欄へ表示、タップで入力して連続予測。入力・カーソル移動・削除・空白・改行で消去。パスワード欄・学習禁止欄・句点の後は表示しない。設定でオフ可。
- フリック補正の上位表示に条件を追加：補正候補のコストが先頭の入力どおり候補＋3000未満のときだけ。画面確認で「ありがとう」に「ありがと（補正）」が1ページ目に出る副作用を見つけたため。にほんごお→日本語は「日本五」が成立するため上位に出ない（設定画面の例を差し替え）。
- 結合テスト `nextWordsFollowCommittedText`（ありがとう→ございます、よろしくお願い→いたします、お疲れ様→でした、文節単位・句点後・空白後は空、次の読みの変換に影響しない）。フリック補正テストに、正しい読み（ありがとう・にほんご・かいしゃ）で補正が1ページ目に出ないことを追加。
- エミュレーターで33件成功、Lint成功。実機Pixel 10（ロック解除状態）でも33件成功。設定画面の入力欄で「ありがとう」をフリック入力して確定→「ございます／ございますか／サービス…」表示→「ございます」をタップ→続けて「か／かね／けど…」表示、入力欄が「ありがとうございます」になることを確認。

## 1.28 Shiftキーの1文字解除（2026-11-03）

- 1回タップで次の1文字のみ大文字、300ms以内の2回タップで固定、固定中のタップで解除（`ShiftState`）。従来の押しっぱなしの大文字入力は固定で引き継ぐ。絵文字検索キーボードも同じ。
- 解除時にキーを作り直さず表示だけ更新し、別の指で押しているキーの入力を失わないようにした。
- 単体テスト `ShiftStateTest` を追加。
- エミュレーターの実IMEで確認：通常キーボードは Shift→h→i で「Hi」、2回タップ→a→b→Shift→c で「ABc」。絵文字検索は 2回タップ→t→Shift→t を5回で「TtTtTtTtTt」。各状態のキー表示も画面で確認。
- 間隔ほぼゼロの自動タップでは、2回タップのうち1回が認識されないことがあった（絵文字検索で1回）。80ms間隔では5回とも固定になった。
- 実機Pixel 10へデータ保持の更新インストール（versionCode=29 / versionName=1.28）、`am instrument` 33件成功、単体テスト・Lint成功。実機での指による操作は未確認。

## 1.29 Kotlin UI層の改善（2026-11-03）

- 打鍵から候補表示までの遅延を、実IMEのフリックキーに `input tap` して計測（エミュレーター、読み1〜12文字、各1回、一時ログで計測後に削除）。変更前は131〜161ms（固定の待ち120ms、変換0〜33ms、描画2〜7ms）。変更後は14〜29ms（変換1〜19ms、描画3〜15ms）。実機の値は未計測。
- 固定の120ms待ちを廃止。変換は同時に1件で、処理中の打鍵は完了後にまとめて最新の読みで処理。候補は結果が届くまで維持し、内容が同じなら作り直さない。前の読みの候補をタップしても無視する。
- 変換中は選択候補へ自動スクロール。2行表示はページ単位で停止。候補の最小幅48dp。
- フリック：`FlickTracker` でしきい値の可変化、方向のヒステリシス、すばやいフリックの認識。ガイドウィンドウは60ms後か移動時のみ生成。同じキーに別の指が触れても入力を失わない。
- キー：指のずれを許容（キー1個分まで）。左右の余白をなくし、下端の余白を4dpから2dpに変更。別の指で押しているキーを失わないよう作り直しを避ける。入力欄の取得を1文字に制限し、カーソルが末尾なら `setSelection` を省略。タップ時の振動を追加。
- キーの高さと文字サイズは、過去に指定を受けて調整した値なので変更していない。
- テスト追加：`FlickTrackerTest`、`characterKeysForgiveDriftButNotLongSlides`、`TwoRowCandidatesTest` にページ幅と選択候補へのスクロールを追加。
- エミュレーターの実IMEで確認：変換キー14回で選択候補が表示内、候補バーをゆっくり動かすと元のページへ、速く払うと次のページへ揃う、や→上フリックでガイド表示と「ゆ」入力、あかさ→左→たで「あかたさ」。
- 指での操作感（しきい値、振動の強さ、ずれの許容）は実機で未確認。

## 1.30 先頭部分の候補と組み立てた語の学習（2026-11-07）

- 調査：「ひだかや」の候補37件に日高屋はなく、辞書にも「日高＋屋」の組み立てにもない。Android版の画面には文節の区切りを変える操作がない。
- `KanaKanjiConverter::PrefixCandidates`：3〜12文字のかなの読みで、読み全体の1位が辞書の完全一致でないとき、末尾を最大6文字落とした前半（長い順）を変換し、辞書に完全一致する語（上位5件以内、読みのかな・カタカナそのままは除く）を最大2件返す。`Convert` に候補数の上限を付けると完全一致の語が生成されないため、上限なしで呼ぶ。エミュレーターで8〜31ms。
- IME：プレビュー後に先頭部分の候補を取得し、5番目に挿入（1位がその語で始まる場合と、同じ表記の通常候補がある場合は出さない。同じ表記の補正候補とは併存）。タップで前半を確定し、残りの読みをカーソル位置ごと復元。
- 学習：先頭部分の確定直後に残りを変換して確定したら、全体の読みと表記を明示選択として学習（`LEARN_JOINED`）。`CandidateLearning` は、その読みで学習済みなのに変換結果にない語を候補に加え、文脈がある場合でも1位にする。
- テスト `leadingPartsAndAssembledWordsBecomeCandidates`：ひだかや→日高/ひだか・襞/ひだ、ひだかやで→日高、ありがとう・にほんご・かいしゃ・あか→なし、学習後は文脈なし・ありとも日高屋が1位、プレビューと変換開始の順序一致、学習禁止では学習しない。
- エミュレーターの実IMEで確認：ひだかや→「日高…」が5番目→タップで「日高」確定・「や」が残る→「屋」は5番目→確定→再度ひだかやで「日高屋」が1位。
- 実機Pixel 10（ロック解除状態）へデータを保持した更新インストール（versionCode=31 / versionName=1.30）、`am instrument` で35件成功。先頭部分の候補の取得は2〜10ms。
- 実機で「日高…」が候補欄の右側に隠れて見つけにくかったため、挿入位置を5番目から3番目（1位とカタカナの次）に変更。
- 学習後も「日高屋」の後に「襞…」が出ていたため、1位が学習済みの語なら先頭部分の候補を出さないように変更。

## 1.31 削除キーをGboardに合わせる（2026-11-14）

- 報告：メモアプリ（WebView、行ごとに要素が分かれる）で、行頭の削除による結合・空行削除が効かない。Gboardでは正常。
- 原因：未入力時の削除は `getTextBeforeCursor` が空なら何もしない実装で、行頭ではアプリに何も届いていなかった。
- 計測：テスト用APKに一時的なWebView画面（textarea・contenteditable・行ごとのcontenteditable）を作り、keydown・beforeinput・inputをlogcatへ出して比較（エミュレーター、Android 17、Android System WebView）。
  - Gboard：行頭・空行後・文字の途中のすべてで `keydown Backspace（8）`、改行は `keydown Enter（13）` のみ。
  - 修正前のCommonIME：行ごとの行頭は**イベントなし**、それ以外は `keydown Unidentified（229）` ＋ `beforeinput deleteContentBackward`。改行は `keydown 229` の後に `keydown Enter（13）`（2回）。
- 修正（ハイブリッド）：未入力・選択なしの削除は、カーソル前が空、直前が改行、本文を取得できない、TYPE_NULLの欄のときだけ `sendDownUpKeyEvents(KEYCODE_DEL)`。それ以外は従来の `deleteSurroundingText`。変換中の削除と選択範囲の削除は変更なし。
- 修正後の計測：行ごとの行頭で `keydown Backspace（8）` が届き結合、空行後もキーイベントで削除、文字の途中は従来どおり。変換中の削除はページにBackspaceを送らず入力中の文字だけ縮む。長押しの連続削除は空行をまたいで最後まで消える。
- EditText（設定画面の入力欄）：あ→改行→かで「あ
か」、かの行頭で削除すると「あか」。
- 改行も一度キーイベント（KEYCODE_ENTER）に変えたが、メモアプリで改行後の文字列が消えると報告があり、元の `commitText("
")` に戻した。標準のWebView（textarea・行ごとのcontenteditable）では、キーイベント版でもGboardと同じイベント列（keydown Enter → insertLineBreak/insertParagraph → keyup Enter）で、後ろの文字列も残り、再現しなかった。入力中の範囲は打った読みだけで、カーソルより後ろを含まないことも計測で確認。メモアプリ独自のEnter処理との組み合わせと考えられる。
- 単体テスト `KeyEventPolicyTest`。エミュレーターで結合テスト35件・Lint成功。実機Pixel 10へデータを保持した更新インストール（versionCode=32 / versionName=1.31）。
- 実機のメモアプリで、行頭の削除（結合・空行削除）と行の途中の改行が問題ないことを利用者が確認。
- 未確認：範囲選択中の削除（コードは変更なし）。計測用の画面は削除済み。

## 1.32 単漢字候補の上限128字と常用度順（2026-11-24）

- 調査：UniDic（unidic-cwj-202512_full）で読みごとの単漢字は中央値1字、99％が23字以下、最大81字（こう）。上限32字で19の読みが切れ、「こう」の港・効・候・稿、「しょう」の焼・消・称、「き」の記・旗・基などが辞書に入っていなかった。
- 上限：辞書生成（`MAX_SINGLE_KANJI_CANDIDATES_PER_READING`）と実行時（`kMaximumAdditionalSingleKanjiCandidates`）を32→128。辞書はWindowsの生成スクリプトで再生成し、137件・約2KB増（40,766,636バイト）。再生成には、未反映だったWindowsの生成スクリプト変更（90f63c3 合字かな除外、99a5785 読みが表記より短いWikidata語978件の除外）も含まれる。
- 常用度：Windowsに `tools/generate_kanji_commonness.py` を追加し、Unihan 18.0.0 の kJoyoKanji（常用漢字2,139字、旧字形の別符号を含む）とPythonのEUC-JP表によるJIS X 0208水準から `KanjiCommonness.h` を生成。変換結果の2番目以降で単漢字が占める位置はそのままに、単漢字どうしを常用漢字→第1水準→第2水準→その他の順に安定ソート。1位と熟語の位置は変えない。
- 結果（エミュレーター）：こう＝81字、効・康・厚が劫・羹・爻より前。しょう＝勝・正が妾・頌より前。か＝花・家が戈・歟より前。プレビューは2〜13ms。
- テスト：Androidの結合テスト `singleKanjiAreCompleteAndCommonFirst`、WindowsのCoreTestsに常用度順と1位維持の確認を追加。Windows Debug x64/Win32のビルドとCoreTests成功。Androidはエミュレーターで36件・Lint成功。
- 実機Pixel 10（ロック解除状態）へデータを保持した更新インストール（versionCode=33 / versionName=1.32）、`am instrument` で36件成功。

## 1.33 Windows 11月の変換コアの取り込み（2026-11-24）

- `99a5785`：4文字以上の表記で、読みのかなが表記の漢字・かなの数より少ないものを辞書の読み込み時に除外（漢字だけの普通名詞は熟字訓のため2文字の余裕）。Android版は wchar_t が32ビットのため、BMP外の漢字（U+20000以降）も漢字として数える。「よしのや」の1位だった「鹿児島市立吉野小学校や」が出なくなった。
- `63d20a0`：文節境界を動かした後に確定した語を、読み全体（12文字以下・2文節以上・補正なし）として学習。全文解析で変換を始めたときも、学習で復元した語を1位に保つ。`CandidateLearning` 側はAndroid 1.30と同じ内容のため変更なし。Androidの画面には境界を動かす操作がないので、境界調整からの学習は変換コアのテストでのみ使われる（Androidでは先頭部分の候補で同じ学習ができる）。
- `849d08e`：WindowsのTSF（IMM32系アプリでの変換中の句読点入力）専用の修正で、変換コアの変更なし。Androidは入力経路が異なるため対象外。
- 結合テスト `windowsNovemberCoreChanges`（よしのや、境界調整→日高＋屋→学習→ひだかやで日高屋が1位、全文解析の変換開始でも1位）。エミュレーターで37件・Lint成功。実機Pixel 10へデータを保持した更新インストール（versionCode=34 / versionName=1.33）、`am instrument` で37件成功。

## 1.34 UIモダナイズとWindows 12月の変換コア反映（2026-12-20）

- **UIモダナイズ**：深緑×アイボリーの独自配色をライト／ダーク両対応の `KeyboardPalette` / `ThemeMode`（自動・ライト・ダーク）へ拡張。キー描画を共通の `drawKeyCap`（9dp角丸・下部リップ・押下沈み込み）へ統一し、候補チップの選択強調、フラットなヘッダーアイコン、ドロップシャドウ付きフリックガイド、ピル検索バーとリップル付き絵文字ピッカー、Material 3カード構成の設定画面を実装。既存のキー配置・高さ・文字サイズ・タッチ処理は維持。
- **変換コア反映**：Windows `a9ff973`（直近6件のビーム探索プレフィックスキャッシュ・文節解析キャッシュ）、`1657fd5`（LM v4バックオフ重み・Neural Reranker v7 `CINN0007`・`TokenizeContextTail`・ビーム拡幅48/32/24・完全一致予約枠・補助動詞「い」ガード・`SegmentReadingClause`リランキング統一・`SetCandidateFilter`）、`ccd9279`（コーパス頻度優先の辞書再生成と再学習済みv7モデル・2位通常候補のカタカナ表記ゆれ検査）を移植。Android独自の `ContinueText` / `PredictNext` もLM v4の6バイトヘッダへ対応させ、`PrefixCandidates` では複合分割経路が優先された場合も `Lookup` で完全一致語を判定するよう整合。
- **辞書・モデル同期**：`commonime-unidic.bin`、`commonime-language-model.bin`（約82.0MB、v4）、`commonime-neural-reranker.bin`（101KB、v7）をWindows `ccd9279` とSHA-256一致で同期し、`docs/windows-source-hashes.json` を更新。
- **テストと実機確認**：単体テスト `KeyboardStyleTest` と結合テスト `windowsDecemberCoreChanges`（期待・期待する・史上最大・紳士服・シカゴに移った、ビームキャッシュとコールド変換の一致）を追加。`assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug` 成功（エラー0）。実機Pixel 10へデータを保持した更新インストール（versionCode=35 / versionName=1.34）、`am instrument` で38件すべて成功。

## 1.35 ライブ変換オプションとモバイル向け調整（2026-12-28）

- **変換コア取り込み**：Windows版ライブ変換コアの `ConversionSession::UpdateLive`（編集済み文節ロックと末尾再変換・削除時ロック解除）、`IsSegmentLocked`、`LockedReadingLength`、`FocusLastSegment`、および `KanaKanjiConverter` の語幹継続判定（`PrecedingContextCompletesKanaWord`: すご+く→すごく、凄+く→凄く、たのし+い→たのしい）と短カタカナ上書きガード（`MaximumKatakanaRun`: へるかも→減るかも、へる→減る、ねる→寝る、ほる→掘る）を移植。
- **モバイル向けライブ変換UI**：設定画面（変換と学習）に「ライブ変換を使う」（既定オフ）を追加。句読点・境界かな・6文字・削除・`゛゜`で即時ライブ変換し、それ以外は1文字600ms／2文字以上300ms待機。候補バーに選択中文節の候補を常時表示（タップでその文節をロックして入力継続）、左右操作で文節移動、フリックの左右長押しおよびライブ編集中に候補欄左端へ表示する `<|` / `|>` で文節境界を伸縮、末尾の独立句読点時は直前の意味のある文節へフォーカスを維持（`FocusLastMeaningfulSegment`）、`BuildSegment` でも `OrderCorrections` を適用してフリック補正を上位表示、96文字自動確定時に行内文脈を引き継ぎ、右下「確定」で未変換末尾の最終変換・学習・確定を実行。
- **テストと実機確認**：単体テスト `LiveTriggerTest` と結合テスト `liveConversionAndStemContinuation` を追加。`assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug` 成功（エラー0）。実機Pixel 10へデータを保持した更新インストール（versionCode=36 / versionName=1.35）、`am instrument` で39件すべて成功。

## 1.36 APKとGit容量の大幅削減（2026-12-28）

- **モデル圧縮＋初回展開 `mmap`**：`commonime-language-model.bin`（78.24MB）と `commonime-unidic.bin`（39.01MB）を gzip 圧縮（`.bin.z`：34.91MB / 11.28MB、展開後 SHA-256 は Windows `ccd9279` と完全一致）で格納。AAPT2 の `.gz` 自動展開を回避するため `.z` 拡張子＋`noCompress += listOf("bin", "z")` とし、`ModelCache` が初回起動・更新時のみ `noBackupFilesDir/models/` へ展開（末尾8バイトの CRC32/ISIZE で高速検証）して `bridge.cpp` から読み取り専用 `mmap` する構成へ移行。
- **システム絵文字フォント化**：同梱 `NotoColorEmoji.ttf`（10.18MB）を削除し、Android 15以降のシステム絵文字フォント（`Typeface.DEFAULT`）を使用。
- **R8縮小・ABI既定化**：既定ABIを実機向け `arm64-v8a` に変更（エミュレーター向けは `-PincludeX86_64=true`）、`release` で R8 コード・リソース縮小を有効化（デバッグ鍵署名でデータ保持更新可）。
- **結果と実機確認**：APKサイズを 141.52MB → Release **49.44MB**（−65%）/ Debug **59.28MB**（−58%）に削減。Git最大ファイルも 34.91MB（50MB未満）へ縮小。`assembleDebug assembleRelease assembleDebugAndroidTest testDebugUnitTest lintDebug` 成功。実機Pixel 10で結合テスト39件すべて成功（初回展開・全3,953絵文字描画を含む）および Release APK（versionCode=37 / versionName=1.36）の更新インストール・起動成功を確認。

## 1.46 変換精度向上・UIブラッシュアップ（2026-12-31、v1.45 / versionCode 46 からの更新）

- **第2段Transformerリランカー再蒸留モデルの同期**：Windows版 `c49e182` のハードネガティブ再蒸留モデル（`commonime-transformer-reranker.bin`、CMTR v1、`3,313,698 bytes`、SHA-256 `B5EC86E0…52CF`）へ更新し、`docs/windows-source-hashes.json` を同期。
- **F6 / F7・「あ」「ア」確定の学習**：2〜16文字のかな・長音のみで構成される読みを明示学習対象に追加（1文字・17文字以上・句読点/記号混じり・プライバシーモードは除外）。
- **数字＋日付・時刻・助数詞の動的変換拡充**：`DateTimeCandidates.numericCandidatesFor` を追加し、`3がつ5か → 3月5日 / 3/5`、`15じはん → 15時半 / 15:30`、`12じ30ぷん → 12時30分 / 12:30`、`30ぷん → 30分`、`500えん → 500円`、`3かげつ → 3ヶ月 / 3か月` 等を先頭候補として提示（単体テスト `DateTimeCandidatesTest` 追加）。
- **スマホQWERTY打ち間違い補正強化**：`RomajiComposer` で `-`（長音キー）を `l` / `p` の隣接キーに追加、未変換英字が残る4文字ローマ字（例：`htio → ひと`、`kyiu → きょう`）の補正を許可、順逆転ペナルティを `6000 → 4000` へ改善。
- **文脈取得の統一**：`currentLineBeforeCursor` ヘルパーで改行前の無関係な行テキストをすべての文脈取得・次語予測から一貫して除外。
- **入力画面UI・立体キートップ強化**：
  - 未入力時の候補バーに `CI` バッジ・現在の言語（日本語/英語/記号）・`LIVE` タグ・ワンタップ切替チップ（`⇄ QWERTY` / `⇄ フリック`、`片手: オフ/右/左`）を配置。
  - ライブ変換動作中の上端 2dp アクセントライン、候補チップの種別デザイン（ユーザー辞書・学習済み・日時）、候補欄右端フェードを追加。
  - キートップの立体ベベル（`2.8dp → 4.2dp`）・押下沈み込み（`72% → 78%`）・押下時内側シャドウを強化し、「な」「f」「j」キーにホームポジション突起を追加。
- **検証**：`assembleDebug testDebugUnitTest lintDebug` 成功（エラー・警告0）。

## 1.47 Transformerリランカー高速化・自動確定デフォルトオフ（2026-12-31、v1.46 / versionCode 47 からの更新）

- **Transformerリランカー高速化**：`TransformerReranker.cpp` に ARM64 NEON SIMD（`vfmaq_f32`）＋4トークン同時バッチ処理（`LinearQBatch4`）＋NEONアテンション内積／加重和＋`thread_local` 再利用バッファ＋128件スコアキャッシュを導入し、`CMakeLists.txt` を `-O3` 最適化へ引き上げ。実機 Pixel 10 上で `ConversionIntegrationTest` 29件が 9.75 秒で完了し、打鍵レスポンスを大幅に改善。
- **自動確定の既定値変更**：ライブ変換の「句点・長文で自動確定」（`live_auto_commit`）のデフォルト値を `false`（オフ）へ変更。
- **検証**：`assembleDebug testDebugUnitTest lintDebug` 成功（エラー・警告0）。

## 1.48 文節別区切り候補・長文候補縮小・操作ガイド拡充（2027-01-01、v1.47 / versionCode 48 からの更新）

- **複数文節の別区切り先頭候補**：`KanaKanjiConverter::PrefixCandidates` に 5〜36 文字の複数文節向け Stage B を追加し、1文節目の別区切り候補（例：`ここではきものをぬいでください` に対する `ここで…`）を提示。`CommonImeService` の `commitPrefixLive` / `commitPrefix` では助詞終わりで確定した際に直前文脈をリセットし、残りの読みを新しい文節先頭（`履物を脱いでください`）として1タップ再変換できるように改善。実機 Pixel 10 で動作確認済み。
- **長文候補の文字サイズ自動縮小**：`CandidateStrip` で候補バー幅を超える長文候補のみ `15.5sp → 下限 11.5sp` で自動縮小し、超長文は `…` へフォールバック（単体テスト `CandidateStripTest` 追加）。
- **未入力ステータスバー設定**：設定画面に「未入力時のステータスバーを表示」（`idle_brand_bar`、既定オン）を追加し、IME側へ即時反映。
- **操作ガイド拡充**：設定画面の「操作ガイド・このアプリについて」を日英とも4項目→8項目へ拡充。
- **検証**：`assembleDebug testDebugUnitTest lintDebug` 成功（エラー・警告0）。

## 1.49 定番フレーズ予測・学習履歴前方一致予測（2027-01-01、v1.48 / versionCode 49 からの更新）

- **学習履歴からの前方一致予測**：`CandidateLearning::PredictPrefixCached` を追加し、`bridge.cpp`（`PREVIEW` / `LIVE_WHOLE`）で2〜10文字入力時に過去の明示学習語から最大2件を `kCandidateUiPrediction | kCandidateUiLearned` として1位・カタカナの直後へ提示（`private_mode` 時は完全停止）。
- **定番フレーズ予測**：`CommonPhrasePredictions` を追加し、挨拶・お礼・お詫び・ビジネス定番・年末年始／季節表現・短文返信など約60フレーズを2〜10文字の前方一致で最大2件提示（単体テスト `CommonPhrasePredictionsTest` 追加）。ライブ変換の先頭候補を崩さずに1タップ確定が可能。
- **検証**：`assembleDebug testDebugUnitTest lintDebug` 成功（エラー・警告0）、実機 Pixel 10 への更新インストール確認済み。


