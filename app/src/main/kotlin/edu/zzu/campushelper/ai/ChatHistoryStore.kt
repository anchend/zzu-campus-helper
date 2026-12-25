package edu.zzu.campushelper.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import edu.zzu.campushelper.core.AppLog
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
internal data class PersistedExchange(
  val question: String,
  val answer: String,
  val reasoning: String = "",
)

/**
 * Hardware-backed AES-GCM encrypted local store for AI chat history.
 *
 * - Stored in `noBackupFilesDir` so Android auto-backup / cloud sync never uploads it.
 * - Keeps at most [MAX_SAVED_TURNS] text turns; never stores raw images or attachment payloads.
 * - Runs [AppLog.sanitize] before writing so accidentally pasted secrets are never persisted.
 */
class ChatHistoryStore(context: Context) {
  private val file = AtomicFile(File(context.applicationContext.noBackupFilesDir, "ai_chat_history.enc"))
  private val alias = "zzu.ai.chat.v1"

  fun load(): List<Exchange> {
    if (!file.baseFile.exists()) return emptyList()
    return runCatching {
      val bytes = file.readFully()
      if (bytes.size <= 12) return emptyList()
      val secret = keyStore().getKey(alias, null) as? SecretKey ?: return emptyList()
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, secret, GCMParameterSpec(128, bytes, 0, 12))
      val plain = String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
      decodeExchanges(plain)
    }.getOrElse { err ->
      AppLog.w("ChatHistoryStore", "Failed to load encrypted chat history; resetting", err)
      emptyList()
    }
  }

  fun save(history: List<Exchange>) {
    if (history.isEmpty()) {
      clear()
      return
    }
    runCatching {
      val encoded = encodeExchanges(history)
      val secret = getOrCreateSecretKey()
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.ENCRYPT_MODE, secret)
      require(cipher.iv.size == 12)
      val payload = cipher.iv + cipher.doFinal(encoded.toByteArray(Charsets.UTF_8))
      val out = file.startWrite()
      try {
        out.write(payload)
        file.finishWrite(out)
      } catch (e: Exception) {
        file.failWrite(out)
        throw e
      }
    }.onFailure { err ->
      AppLog.w("ChatHistoryStore", "Failed to save encrypted chat history", err)
    }
  }

  fun clear() {
    runCatching {
      file.delete()
    }
  }

  private fun keyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

  private fun getOrCreateSecretKey(): SecretKey {
    val ks = keyStore()
    return (ks.getKey(alias, null) as? SecretKey)
      ?: KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
        init(
          KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
          )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build(),
        )
        generateKey()
      }
  }

  companion object {
    const val MAX_SAVED_TURNS = 50

    internal fun encodeExchanges(history: List<Exchange>): String {
      val trimmed = history.takeLast(MAX_SAVED_TURNS).map { ex ->
        PersistedExchange(
          question = AppLog.sanitize(ex.question).take(4000),
          answer = AppLog.sanitize(ex.answer).take(12000),
          reasoning = AppLog.sanitize(ex.reasoning).take(8000),
        )
      }
      return aiJson.encodeToString(ListSerializer(PersistedExchange.serializer()), trimmed)
    }

    internal fun decodeExchanges(rawJson: String): List<Exchange> {
      val items = aiJson.decodeFromString(ListSerializer(PersistedExchange.serializer()), rawJson)
      return items.takeLast(MAX_SAVED_TURNS).map { item ->
        Exchange(
          question = item.question,
          answer = item.answer,
          reasoning = item.reasoning,
        )
      }
    }
  }
}
