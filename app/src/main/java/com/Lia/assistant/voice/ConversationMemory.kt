package com.Lia.assistant.voice

enum class TurnRole {
  USER,
  ASSISTANT,
}

data class MemoryTurn(
  val role: TurnRole,
  val text: String,
)

class ConversationMemory(
  private val maxTurns: Int = 12,
  private val maxRecapChars: Int = 1600,
) {
  private val lock = Any()
  private val turns = ArrayDeque<MemoryTurn>()

  fun addTurn(role: TurnRole, text: String) {
    val clean = text.trim()
    if (clean.isEmpty()) return
    synchronized(lock) {
      if (turns.isNotEmpty() && turns.last().role == role) {
        val last = turns.removeLast()
        val merged = if (last.text.endsWith(" ") || clean.startsWith(" ")) {
          last.text + clean
        } else {
          "${last.text} $clean"
        }
        turns.addLast(MemoryTurn(role, merged.trim()))
      } else {
        turns.addLast(MemoryTurn(role, clean))
        while (turns.size > maxTurns) {
          turns.removeFirst()
        }
      }
    }
  }

  fun recap(): String? = synchronized(lock) {
    if (turns.isEmpty()) return null
    val lines = turns.map { turn ->
      val prefix = if (turn.role == TurnRole.USER) "User" else "You"
      "$prefix: ${turn.text}"
    }
    val joined = lines.joinToString("\n")
    if (joined.length <= maxRecapChars) return joined
    val tail = joined.takeLast(maxRecapChars)
    val firstNewline = tail.indexOf('\n')
    if (firstNewline in 0 until tail.length - 1) {
      tail.substring(firstNewline + 1)
    } else {
      tail
    }
  }

  fun clear() = synchronized(lock) {
    turns.clear()
  }

  fun snapshot(): List<MemoryTurn> = synchronized(lock) {
    turns.toList()
  }

  companion object {
    val shared = ConversationMemory()
  }
}
