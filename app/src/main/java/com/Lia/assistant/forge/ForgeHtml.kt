package com.Lia.assistant.forge

object ForgeHtml {
  private const val SAFETY_NET_ID = "lia-forge-safety-net"
  private val OPEN_FENCE = Regex("^\\s*```(?:html|HTML)?\\s*\\n?")
  private val CLOSE_FENCE = Regex("\\n?```\\s*$")
  private val SECTION_TAG = Regex("<(section|header|footer)\\b([^>]*)>([\\s\\S]*?)</\\1>", RegexOption.IGNORE_CASE)
  private val ATTR_LABEL = Regex("(?:aria-label|data-section|id)\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
  private val HEADING_TAG = Regex("<h[1-3][^>]*>([\\s\\S]*?)</h[1-3]>", RegexOption.IGNORE_CASE)
  private val HTML_TAGS = Regex("<[^>]+>")

  fun stripFences(raw: String): String {
    var s = raw.trim()
    s = OPEN_FENCE.replaceFirst(s, "")
    s = CLOSE_FENCE.replaceFirst(s, "")
    return s.trim()
  }

  fun looksLikeHtml(html: String): Boolean {
    val lower = html.lowercase()
    val hasDocRoot = lower.contains("<!doctype html") || lower.contains("<html")
    val hasStructure = lower.contains("<body") || lower.contains("<section") || lower.contains("<div") || lower.contains("<main")
    return hasDocRoot && hasStructure
  }

  fun repairTruncated(rawHtml: String): String {
    var s = stripFences(rawHtml)
    val lower = s.lowercase()

    val lastScriptOpen = lower.lastIndexOf("<script")
    val lastScriptClose = lower.lastIndexOf("</script>")
    if (lastScriptOpen > lastScriptClose) {
      s += "\n</script>"
    }

    val lastStyleOpen = lower.lastIndexOf("<style")
    val lastStyleClose = lower.lastIndexOf("</style>")
    if (lastStyleOpen > lastStyleClose) {
      s += "\n</style>"
    }

    val updatedLower = s.lowercase()
    if (updatedLower.contains("<body") && !updatedLower.contains("</body>")) {
      s += "\n</body>"
    }
    if (!s.lowercase().contains("</html>")) {
      s += "\n</html>"
    }
    return s
  }

  fun withSafetyNet(rawHtml: String): String {
    if (rawHtml.contains(SAFETY_NET_ID)) return rawHtml
    val script = """
<script id="$SAFETY_NET_ID">
(function(){
  if (window.__liaSafetyNet) return;
  window.__liaSafetyNet = true;
  setTimeout(function(){
    try {
      var els = document.querySelectorAll('section,header,footer,main,div,article,h1,h2,h3,p');
      var vh = window.innerHeight || 900;
      for (var i = 0; i < els.length; i++) {
        var el = els[i];
        if (!el || el.tagName === 'CANVAS') continue;
        if (el.getAttribute('aria-hidden') === 'true') continue;
        var cs = getComputedStyle(el);
        if (cs.position === 'fixed' || cs.pointerEvents === 'none') continue;
        var r = el.getBoundingClientRect();
        if (r.top < vh * 1.1 && r.bottom > 0 && parseFloat(cs.opacity) < 0.05) {
          el.style.transition = 'opacity 0.4s ease';
          el.style.opacity = '1';
          el.style.transform = 'none';
        }
      }
    } catch (_) {}
  }, 1400);
})();
</script>
""".trimIndent()

    val bodyCloseIdx = rawHtml.lastIndexOf("</body>", ignoreCase = true)
    return if (bodyCloseIdx >= 0) {
      rawHtml.substring(0, bodyCloseIdx) + "\n" + script + "\n" + rawHtml.substring(bodyCloseIdx)
    } else {
      val htmlCloseIdx = rawHtml.lastIndexOf("</html>", ignoreCase = true)
      if (htmlCloseIdx >= 0) {
        rawHtml.substring(0, htmlCloseIdx) + "\n" + script + "\n" + rawHtml.substring(htmlCloseIdx)
      } else {
        rawHtml + "\n" + script
      }
    }
  }

  fun extractSections(html: String): List<String> {
    val found = LinkedHashSet<String>()
    SECTION_TAG.findAll(html).forEach { match ->
      val tag = match.groupValues[1].lowercase()
      val attrs = match.groupValues[2]
      val inner = match.groupValues[3]

      val attrLabel = ATTR_LABEL.find(attrs)?.groupValues?.getOrNull(1)
        ?.replace('-', ' ')
        ?.replace('_', ' ')
        ?.trim()
      val headingLabel = HEADING_TAG.find(inner)?.groupValues?.getOrNull(1)
        ?.replace(HTML_TAGS, "")
        ?.replace(Regex("\\s+"), " ")
        ?.trim()

      val rawName = when {
        !attrLabel.isNullOrBlank() && attrLabel.length <= 28 -> attrLabel
        !headingLabel.isNullOrBlank() -> headingLabel.take(28)
        tag == "header" -> "Hero"
        tag == "footer" -> "Footer"
        else -> "Section ${found.size + 1}"
      }
      val normalized = rawName.split(' ').filter { it.isNotBlank() }
        .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
      if (normalized.isNotBlank()) {
        found.add(normalized)
      }
    }
    return found.toList()
  }
}
