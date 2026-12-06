package com.Lia.assistant.action

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

sealed interface ContactResult {
  data class Found(val name: String, val number: String) : ContactResult
  data object NoPermission : ContactResult
  data object NotFound : ContactResult
}

data class ContactCandidate(
  val displayName: String,
  val phoneNumber: String,
)

object ContactMatchRanker {
  private val PHONE_CHAR_REGEX = Regex("^[0-9+\\-().\\s]+$")

  fun looksLikePhoneNumber(query: String): Boolean {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return false
    if (!PHONE_CHAR_REGEX.matches(trimmed)) return false
    val digitCount = trimmed.count { it.isDigit() }
    return digitCount >= 5
  }

  fun normalizePhoneDigits(raw: String): String {
    val trimmed = raw.trim()
    val hasPlus = trimmed.startsWith("+")
    val digits = trimmed.filter { it.isDigit() }
    return if (hasPlus) "+$digits" else digits
  }

  fun rankBest(query: String, candidates: List<ContactCandidate>): ContactCandidate? {
    val q = query.trim().lowercase()
    if (q.isEmpty() || candidates.isEmpty()) return null
    return candidates.minWithOrNull(
      compareBy<ContactCandidate>(
        { cand ->
          val name = cand.displayName.trim().lowercase()
          when {
            name == q -> 0
            name.startsWith(q) -> 1
            name.contains(q) -> 2
            else -> 3
          }
        },
        { it.displayName.length },
        { it.displayName.lowercase() },
      ),
    )
  }
}

object ContactResolver {
  fun lookup(ctx: Context, query: String): ContactResult {
    val clean = query.trim()
    if (clean.isEmpty()) return ContactResult.NotFound

    if (ContactMatchRanker.looksLikePhoneNumber(clean)) {
      return ContactResult.Found(clean, ContactMatchRanker.normalizePhoneDigits(clean))
    }

    val granted = ContextCompat.checkSelfPermission(
      ctx,
      Manifest.permission.READ_CONTACTS,
    ) == PackageManager.PERMISSION_GRANTED
    if (!granted) return ContactResult.NoPermission

    val candidates = mutableListOf<ContactCandidate>()
    val projection = arrayOf(
      ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
      ContactsContract.CommonDataKinds.Phone.NUMBER,
    )
    val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
    val selectionArgs = arrayOf("%$clean%")

    try {
      ctx.contentResolver.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        projection,
        selection,
        selectionArgs,
        null,
      )?.use { cursor ->
        val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
        val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
        while (cursor.moveToNext() && candidates.size < 5) {
          val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
          val num = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
          if (num.isNotBlank()) {
            candidates += ContactCandidate(name.ifBlank { clean }, num.trim())
          }
        }
      }
    } catch (_: SecurityException) {
      return ContactResult.NoPermission
    } catch (_: Throwable) {
      return ContactResult.NotFound
    }

    val best = ContactMatchRanker.rankBest(clean, candidates) ?: return ContactResult.NotFound
    return ContactResult.Found(best.displayName, best.phoneNumber)
  }
}
