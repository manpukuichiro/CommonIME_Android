package com.manpukuichiro.commonime

/**
 * Curated everyday and business Japanese phrase predictions for 2+ kana prefix input,
 * letting smartphone users complete common phrases in one tap without disrupting live conversion.
 */
object CommonPhrasePredictions {
    private data class PhraseEntry(val reading: String, val text: String)

    private val phrases = listOf(
        // Greetings & thanks
        PhraseEntry("ありがとうございます", "ありがとうございます"),
        PhraseEntry("ありがとうございました", "ありがとうございました"),
        PhraseEntry("よろしくおねがいします", "よろしくお願いします"),
        PhraseEntry("よろしくおねがいいたします", "よろしくお願いいたします"),
        PhraseEntry("おつかれさまです", "お疲れ様です"),
        PhraseEntry("おつかれさまでした", "お疲れ様でした"),
        PhraseEntry("おはようございます", "おはようございます"),
        PhraseEntry("おやすみなさい", "おやすみなさい"),
        PhraseEntry("こんにちは", "こんにちは"),
        PhraseEntry("こんばんは", "こんばんは"),
        PhraseEntry("おめでとうございます", "おめでとうございます"),
        PhraseEntry("あけましておめでとうございます", "あけましておめでとうございます"),
        PhraseEntry("ことしもよろしくおねがいします", "今年もよろしくお願いします"),
        PhraseEntry("ことしもよろしくおねがいいたします", "今年もよろしくお願いいたします"),
        PhraseEntry("ほんねんもよろしくおねがいします", "本年もよろしくお願いします"),
        PhraseEntry("ほんねんもよろしくおねがいいたします", "本年もよろしくお願いいたします"),
        PhraseEntry("よいおとしを", "良いお年を"),
        PhraseEntry("おたんじょうびおめでとうございます", "お誕生日おめでとうございます"),
        PhraseEntry("いつもありがとうございます", "いつもありがとうございます"),
        PhraseEntry("おだいじになさってください", "お大事になさってください"),
        PhraseEntry("ごちそうさまでした", "ごちそうさまでした"),
        PhraseEntry("いただきます", "いただきます"),
        PhraseEntry("いってきます", "行ってきます"),
        PhraseEntry("おかえりなさい", "おかえりなさい"),
        PhraseEntry("ただいまもどりました", "ただいま戻りました"),
        PhraseEntry("おさきにしつれいします", "お先に失礼します"),
        // Apologies & polite business phrases
        PhraseEntry("もうしわけございません", "申し訳ございません"),
        PhraseEntry("もうしわけありません", "申し訳ありません"),
        PhraseEntry("ごめんなさい", "ごめんなさい"),
        PhraseEntry("すみませんが", "すみませんが"),
        PhraseEntry("おせわになっております", "お世話になっております"),
        PhraseEntry("ごぶさたしております", "ご無沙汰しております"),
        PhraseEntry("しつれいいたします", "失礼いたします"),
        PhraseEntry("しつれいしました", "失礼しました"),
        PhraseEntry("しょうちいたしました", "承知いたしました"),
        PhraseEntry("かしこまりました", "かしこまりました"),
        PhraseEntry("りょうかいしました", "了解しました"),
        PhraseEntry("わかりました", "わかりました"),
        PhraseEntry("だいじょうぶです", "大丈夫です"),
        PhraseEntry("おねがいします", "お願いします"),
        PhraseEntry("おねがいいたします", "お願いいたします"),
        PhraseEntry("おてすうですが", "お手数ですが"),
        PhraseEntry("おてすうをおかけします", "お手数をおかけします"),
        PhraseEntry("おまちしております", "お待ちしております"),
        PhraseEntry("おまちください", "お待ちください"),
        PhraseEntry("ごれんらくありがとうございます", "ご連絡ありがとうございます"),
        PhraseEntry("ごへんしんありがとうございます", "ご返信ありがとうございます"),
        PhraseEntry("ごかくにんよろしくおねがいします", "ご確認よろしくお願いします"),
        PhraseEntry("ごきょうりょくありがとうございます", "ご協力ありがとうございます"),
        PhraseEntry("ひきつづきよろしくおねがいします", "引き続きよろしくお願いします"),
        PhraseEntry("どうぞよろしくおねがいします", "どうぞよろしくお願いします"),
        PhraseEntry("またよろしくおねがいします", "またよろしくお願いします"),
        PhraseEntry("よろしければ", "よろしければ"),
        // Quick mobile chat replies
        PhraseEntry("いまからむかいます", "今から向かいます"),
        PhraseEntry("いまからかえります", "今から帰ります"),
        PhraseEntry("これからむかいます", "これから向かいます"),
        PhraseEntry("あとでれんらくします", "後で連絡します"),
        PhraseEntry("すこしおくれます", "少し遅れます"),
        PhraseEntry("たのしみにしています", "楽しみにしています"),
        PhraseEntry("きをつけてね", "気をつけてね"),
    )

    private const val FLAG_PREDICTION = 1

    fun predictionsFor(reading: String, maxResults: Int = 2): List<Candidate> {
        if (maxResults <= 0 || reading.length !in 2..10) return emptyList()
        if (!reading.all { it in 'ぁ'..'ゖ' || it == 'ー' }) return emptyList()
        val out = ArrayList<Candidate>(maxResults)
        for (entry in phrases) {
            if (entry.reading.length > reading.length && entry.reading.startsWith(reading)) {
                out.add(Candidate(entry.text, NativeEngine.FLAG_DYNAMIC or FLAG_PREDICTION, ""))
                if (out.size >= maxResults) break
            }
        }
        return out
    }
}
