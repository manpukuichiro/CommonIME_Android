# Third-party notices

## llm-jp/llm-jp-3-1.8b（第2段蒸留 Transformer リランカー）

同梱の第2段小型 Transformer リランカー（`models/commonime-transformer-reranker.bin`）は、国立情報学研究所（NII）LLM-jp チームが公開する `llm-jp/llm-jp-3-1.8b` を学習時の教師モデルとして用い、知識蒸留により生成しています。`llm-jp-3-1.8b` の本体・重みは同梱しません。

Licensed under the Apache License, Version 2.0（ライセンス全文：`APACHE-2.0.txt`）.
https://huggingface.co/llm-jp/llm-jp-3-1.8b
https://www.apache.org/licenses/LICENSE-2.0

## AndroidX / Material Components for Android

Android アプリの UI および互換性レイヤーには AndroidX（AppCompat / Core KTX 等）および Material Components for Android を使用しています。

Copyright (C) The Android Open Source Project
Licensed under the Apache License, Version 2.0（ライセンス全文：`APACHE-2.0.txt`）.
https://www.apache.org/licenses/LICENSE-2.0

## Kotlin Standard Library / kotlinx.coroutines / JetBrains Annotations

Android アプリの実行ランタイムには Kotlin Standard Library、kotlinx.coroutines、および JetBrains Annotations が含まれます。

Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors
Licensed under the Apache License, Version 2.0（ライセンス全文：`APACHE-2.0.txt`）.
https://www.apache.org/licenses/LICENSE-2.0

## Guava (ListenableFuture) / Error Prone Annotations

AndroidX および Material Components の推移的依存関係として `com.google.guava:listenablefuture` および `com.google.errorprone:error_prone_annotations` が含まれます。

Copyright (C) The Guava Authors / The Error Prone Authors
Licensed under the Apache License, Version 2.0（ライセンス全文：`APACHE-2.0.txt`）.
https://www.apache.org/licenses/LICENSE-2.0

## LLVM libc++ (Android NDK)

C++ ネイティブ変換コアのビルドには Android NDK の LLVM `libc++` を使用しています。

Licensed under the Apache License, Version 2.0 with LLVM Exceptions（ライセンス全文：`APACHE-2.0.txt` / `LLVM-EXCEPTION.txt`）.
https://llvm.org/LICENSE.txt

## Unicode Emoji / CLDR

絵文字の配列・名前・検索語は Unicode Emoji 17.0 と CLDR 48 の日本語注釈から生成しています。
Copyright © 1991-2026 Unicode, Inc. Unicode License V3。
ライセンス全文：UNICODE.txt。
https://www.unicode.org/Public/17.0.0/emoji/emoji-test.txt
https://github.com/unicode-org/cldr/tree/release-48

## Unihan（常用漢字の判定）

単漢字候補の並べ替えに使う常用漢字の一覧は、Unicode Character Database の Unihan（Unicode 18.0.0、`Unihan_OtherMappings.txt` の kJoyoKanji）から生成しています。
Copyright © 1991-2026 Unicode, Inc. Unicode License V3。ライセンス全文：UNICODE.txt。
https://www.unicode.org/Public/UCD/latest/ucd/Unihan.zip

## UniDic

かな漢字変換辞書（`models/commonime-unidic.bin.z`）は、国立国語研究所の「現代書き言葉UniDic ver.2025.12」から、読み・表記・語コストだけを抽出して生成しています。MeCab本体、接続行列、元のシステム辞書は同梱しません。

Copyright (c) 2023 National Institute for Japanese Language and Linguistics

修正BSDライセンスの全文は [unidic/BSD.txt](unidic/BSD.txt) を参照してください。

## Wikipedia日本語版（同梱言語モデル）

同梱の言語モデル（`models/commonime-language-model.bin.z`）は、Wikipedia日本語版の2026-10-01版ダンプの本文から語の出現回数を数え、Tatoeba等の統計と組み合わせて推定しています。Wikipediaの本文はCreative Commons Attribution-ShareAlike 4.0で公開されており、著作者は各記事の履歴に記載されたウィキペディアの執筆者です。この言語モデルも同じ条件（CC BY-SA 4.0）で提供します。

https://dumps.wikimedia.org/jawiki/

https://creativecommons.org/licenses/by-sa/4.0/

本文の整形（wikitextの除去・文分割）、評価用の記事と文の除外、UniDicによる語の区切り、出現回数の集計、確率の推定と件数の絞り込みを行いました。元の本文と集計結果は同梱しません。

## Tatoeba

軽量言語モデルとリランカー学習用データは、Tatoeba contributorsの日本語文詳細エクスポートから統計値または候補順位の教師例を抽出して生成しています。元の文データと中間教師データは同梱しません。

https://tatoeba.org/en/downloads

Tatoebaのデータセットは原則としてCreative Commons Attribution 2.0 Franceで公開され、個別の文に別ライセンスが指定される場合があります。

https://creativecommons.org/licenses/by/2.0/fr/

## デジタル庁・中小企業庁の説明文コーパス

出典：デジタル庁デザインシステム（https://design.digital.go.jp/dads/）および2025年版中小企業白書（中小企業庁）を加工して、同梱言語モデルの統計を作成しています。各文書のURL一覧は [pdl10/SOURCES.txt](pdl10/SOURCES.txt) に記載しています。

公共データ利用規約第1.0版（PDL 1.0）に従って利用しています。

https://www.digital.go.jp/resources/open_data/public_data_license_v1.0

本文抽出、正規化、文分割、重複除去、文書単位の学習・評価分割、統計処理を実施しました。各府省の未加工の情報や、各府省が作成・推奨したIMEではありません。

## 農林水産省・厚生労働省・気象庁の説明文コーパス

出典：農林水産省の食生活に関する解説、厚生労働省の労働条件に関するQ&A、気象庁の気象に関するQ&A（各文書のURL一覧は [pdl10/SOURCES.txt](pdl10/SOURCES.txt) に記載）を加工して、同梱言語モデルの統計を作成しています。

公共データ利用規約第1.0版（PDL 1.0、https://www.digital.go.jp/resources/open_data/public_data_license_v1.0）に従って利用しています。各提供元の利用条件は農林水産省（https://www.maff.go.jp/j/use/link.html）、厚生労働省（https://www.mhlw.go.jp/chosakuken/index.html）、気象庁（https://www.jma.go.jp/jma/kishou/info/coment.html）を参照してください。

本文抽出、正規化、文分割、重複除去、統計処理を実施しました。各省庁の未加工の情報や、各省庁が作成・推奨したIMEではありません。

## Web NDL Authorities / NDLSH

追加の専門用語・件名候補は、国立国会図書館が作成・提供する国立国会図書館件名標目表（NDLSH）のTAB区切りデータから、明示された表記と読みだけを抽出・加工して生成しています。元のNDLSHデータは同梱しません。

https://id.ndl.go.jp/information/download/

この辞書は国立国会図書館が作成した典拠データを編集・加工したものであり、未加工のNDLデータではありません。利用条件は次を参照してください。

https://www.ndl.go.jp/data/data_service/quickguide

生成元と加工表示の詳細は [ndlsh/NOTICE.txt](ndlsh/NOTICE.txt) を参照してください。

## Wikidata

追加の日本語固有名詞候補は、Wikidataの日本語ラベルと「日本語での読み仮名」プロパティ（P1814）の両方が明示された項目から抽出した固定スナップショットを、精度優先で再選別して生成しています。生成時にAPIやネットワークへ接続しません。

Wikidataの構造化データは、Creative Commons CC0 1.0 Universal Public Domain Dedicationの下で利用できます。

https://creativecommons.org/publicdomain/zero/1.0/

固定スナップショット、選別条件、SHA-256の詳細は [wikidata/NOTICE.txt](wikidata/NOTICE.txt) を参照してください。
