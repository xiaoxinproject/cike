package com.xiaoxin.cike.system

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.xiaoxin.cike.data.local.VocabDatabase
import com.xiaoxin.cike.data.local.WordBookEntity
import com.xiaoxin.cike.data.local.WordCardEntity
import com.xiaoxin.cike.data.parser.XxtParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles Android system text-selection action ("添加到词刻") via PROCESS_TEXT.
 * Zero background service, zero overlay permission.
 */
class ProcessTextActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val raw = intent?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim().orEmpty()
        val word = raw.replace(Regex("[^a-zA-Z\\-']"), "").trim()

        if (word.length in 1..48) {
            val appCtx = applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    val dao = VocabDatabase.getInstance(appCtx).vocabDao()
                    val bookId = "inbox_collected"
                    dao.upsertBook(WordBookEntity(id = bookId, title = "随手收词本", summary = "来自系统选中收词"))
                    val key = XxtParser.stableKeyHash(word, "Inbox", bookId)
                    dao.upsertCard(
                        WordCardEntity(
                            keyHash = key,
                            bookId = bookId,
                            word = word,
                            phonetic = "",
                            coreMeaningsJoined = "待补充释义",
                            explanation = "待补充释义（可在词表编辑）",
                            exampleEn = "",
                            chapter = "随手收",
                            tagsJoined = "收词",
                            isStarred = true
                        )
                    )
                }
            }
            Toast.makeText(this, "已收入词刻：$word", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "请选择英文单词", Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}
