package com.Lia.assistant.voice

class ToolCallDeduplicator(private val maxEntries: Int = 256) {
  private val lock = Any()
  private val seen = LinkedHashSet<String>()

  fun shouldProcess(callId: String): Boolean {
    val clean = callId.trim()
    if (clean.isEmpty()) return true
    synchronized(lock) {
      if (seen.contains(clean)) return false
      if (seen.size >= maxEntries) {
        val iterator = seen.iterator()
        if (iterator.hasNext()) {
          iterator.next()
          iterator.remove()
        }
      }
      seen.add(clean)
      return true
    }
  }

  fun clear() = synchronized(lock) {
    seen.clear()
  }

  fun size(): Int = synchronized(lock) {
    seen.size
  }
}
