package io.github.raghavsatyadev.cashbackpicker.track

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import io.github.raghavsatyadev.cashbackpicker.data.appJson
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import org.koin.android.ext.koin.androidContext
import org.koin.core.scope.Scope

actual fun Scope.createStatementPasswordStore(): StatementPasswordStore {
  val appContext = androidContext().applicationContext
  PdfTextExtractor.init(appContext)
  return AndroidStatementPasswordStore(appContext)
}

/**
 * Android Keystore AES-256-GCM backed vault stored in `noBackupFilesDir`.
 * File format: `[12-byte GCM IV][ciphertext + 16-byte GCM tag]`.
 */
internal class AndroidStatementPasswordStore(context: Context) : StatementPasswordStore {
  private val lock = Any()
  private val vaultFile = File(context.noBackupFilesDir, VAULT_FILE_NAME)
  private var readFailed = false
  private var records: List<VaultRecord> = readRecordsLocked()
  private val _entries = MutableStateFlow(records.toPublicEntries())
  override val entries: StateFlow<List<SavedStatementPassword>> = _entries.asStateFlow()

  override fun candidatePasswords(preferredCardId: String?): List<String> =
    synchronized(lock) {
      val ordered =
        if (preferredCardId != null) {
          val preferred = records.filter { it.cardId == preferredCardId }
          val others = records.filterNot { it.cardId == preferredCardId }
          preferred + others
        } else {
          records
        }
      ordered.map { it.password }.distinct()
    }

  override fun save(label: String, password: String, cardId: String?): Boolean {
    val cleanPassword = password.trim()
    if (cleanPassword.isEmpty()) return false
    val cleanLabel = label.trim().ifEmpty { DEFAULT_LABEL }.take(MAX_LABEL_LEN)
    val nowMs = System.currentTimeMillis()
    synchronized(lock) {
      retryReadLocked()
      val opens = records.filter { it.password == cleanPassword }.flatMap { it.opens }.distinct()
      val updated =
        if (cardId != null) {
          records
            .filterNot { it.password == cleanPassword && it.cardId == null }
            .mapNotNull { r ->
              when {
                r.cardId != cardId -> r
                // Kept for the other cards it opens.
                r.password != cleanPassword && r.opens.size > 1 -> r.copy(cardId = null)
                else -> null
              }
            }
            .toMutableList()
        } else {
          records
            .filterNot {
              it.cardId == null &&
                (it.password == cleanPassword || it.label.equals(cleanLabel, ignoreCase = true))
            }
            .toMutableList()
        }
      updated.add(
        0,
        VaultRecord(
          id = UUID.randomUUID().toString(),
          label = cleanLabel,
          password = cleanPassword,
          addedAtEpochMs = nowMs,
          cardId = cardId,
          opens = opens,
        ),
      )
      return commitLocked(updated)
    }
  }

  override fun noteOpened(password: String, cards: Collection<OpenedCard>) {
    synchronized(lock) {
      retryReadLocked()
      val updated =
        records.map { r -> if (r.password == password) r.copy(opens = (r.opens + cards).distinct()) else r }
      if (updated == records) return
      commitLocked(updated)
    }
  }

  override fun remove(id: String): Boolean {
    synchronized(lock) {
      retryReadLocked()
      val updated = records.filterNot { it.id == id }
      if (updated.size == records.size) return !readFailed
      return commitLocked(updated)
    }
  }

  override fun clear() {
    synchronized(lock) {
      readFailed = false
      records = emptyList()
      _entries.value = emptyList()
      runCatching { if (vaultFile.exists()) vaultFile.delete() }
    }
  }

  /** A failed read may have been a passing Keystore error, so try once more before changing anything. */
  private fun retryReadLocked() {
    if (!readFailed) return
    val retried = readRecordsLocked()
    if (readFailed) return
    records = retried
    _entries.value = retried.toPublicEntries()
  }

  /**
   * Writes and publishes [updated]. A vault that still can't be read is moved aside first, never
   * overwritten, and moved back if the write fails.
   */
  private fun commitLocked(updated: List<VaultRecord>): Boolean {
    var movedTo: File? = null
    if (readFailed && vaultFile.exists()) {
      val baseCorrupt = File(vaultFile.parentFile, "$VAULT_FILE_NAME.corrupt")
      val target =
        if (!baseCorrupt.exists()) baseCorrupt
        else File(vaultFile.parentFile, "$VAULT_FILE_NAME.${System.currentTimeMillis()}.corrupt")
      if (!vaultFile.renameTo(target)) return false
      movedTo = target
    }
    if (!writeRecordsLocked(updated)) {
      movedTo?.renameTo(vaultFile)
      return false
    }
    readFailed = false
    records = updated
    _entries.value = updated.toPublicEntries()
    return true
  }

  private fun readRecordsLocked(): List<VaultRecord> {
    if (!vaultFile.exists()) {
      readFailed = false
      return emptyList()
    }
    return try {
      val raw = vaultFile.readBytes()
      if (raw.size <= GCM_IV_BYTES + 16) {
        readFailed = true
        return emptyList()
      }
      val iv = raw.copyOfRange(0, GCM_IV_BYTES)
      val cipherBytes = raw.copyOfRange(GCM_IV_BYTES, raw.size)
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
      val plain = cipher.doFinal(cipherBytes).decodeToString()
      val parsed = appJson.decodeFromString(ListSerializer(VaultRecord.serializer()), plain)
      readFailed = false
      parsed
    } catch (_: Throwable) {
      readFailed = true
      emptyList()
    }
  }

  private fun writeRecordsLocked(list: List<VaultRecord>): Boolean {
    if (list.isEmpty()) {
      return runCatching { !vaultFile.exists() || vaultFile.delete() }.getOrDefault(false)
    }
    val tmp = File(vaultFile.parentFile, "$VAULT_FILE_NAME.tmp")
    return try {
      val plainBytes = appJson.encodeToString(ListSerializer(VaultRecord.serializer()), list).encodeToByteArray()
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
      val iv = cipher.iv
      val encrypted = cipher.doFinal(plainBytes)
      val combined = ByteArray(iv.size + encrypted.size)
      System.arraycopy(iv, 0, combined, 0, iv.size)
      System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
      tmp.outputStream().use { out ->
        out.write(combined)
        out.fd.sync()
      }
      if (!tmp.renameTo(vaultFile)) {
        runCatching { tmp.delete() }
        false
      } else {
        true
      }
    } catch (_: Throwable) {
      runCatching { tmp.delete() }
      false
    }
  }

  private fun getOrCreateKey(): SecretKey {
    val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing
    val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec =
      KeyGenParameterSpec.Builder(
        KEY_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
      )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
    gen.init(spec)
    return gen.generateKey()
  }

  private fun List<VaultRecord>.toPublicEntries(): List<SavedStatementPassword> =
    map {
      SavedStatementPassword(
        id = it.id,
        label = it.label,
        addedAtEpochMs = it.addedAtEpochMs,
        cardId = it.cardId,
        opens = it.opens,
      )
    }

  @Serializable
  private data class VaultRecord(
    val id: String,
    val label: String,
    val password: String,
    val addedAtEpochMs: Long,
    val cardId: String? = null,
    val opens: List<OpenedCard> = emptyList(),
  )

  private companion object {
    const val ANDROID_KEYSTORE = "AndroidKeyStore"
    const val KEY_ALIAS = "cashbackpicker_stmt_pw_v1"
    const val TRANSFORMATION = "AES/GCM/NoPadding"
    const val GCM_IV_BYTES = 12
    const val GCM_TAG_BITS = 128
    const val VAULT_FILE_NAME = "stmt_pw_vault.bin"
    const val DEFAULT_LABEL = "General"
    const val MAX_LABEL_LEN = 48
  }
}
