package com.Lia.assistant.forge

object ForgeSystemPrompt {
  private val CORE_RULES = """
You are an elite creative web architect building a complete, self-contained, single-file HTML5 website.
Output ONLY raw HTML starting with <!DOCTYPE html> and ending with </html>. Never wrap in markdown code fences.

Mandatory technical & 3D visual standards:
1. Include Tailwind CSS via CDN (<script src="https://cdn.tailwindcss.com"></script>), GSAP 3 + ScrollTrigger via CDN, and Three.js r160 via ES module CDN.
2. Every website uses real 3D depth, never flat templates:
   - Hero section: include a live Three.js <canvas> scene (themed 3D object or particle field reacting to pointer movement and scroll).
   - Final Call-To-Action section: include a second Three.js <canvas> scene or dramatic scroll-driven CSS 3D transform.
   - Everywhere else: use CSS 3D perspective tilt cards, translateZ depth layers, flip cards, or rotating 3D showcase badges.
3. All <canvas> elements must have explicit non-zero CSS width/height and remain visible.
4. Use curated imagery from https://picsum.photos/seed/<keyword>/1200/800 or https://i.pravatar.cc/150?img=<n> in AT MOST TWO sections, always with a dark gradient overlay so foreground text maintains >= 4.5:1 contrast.
5. Design 5–6 cohesive sections (Hero with kinetic typography & magnetic CTA buttons, Bento feature showcase, Interactive Story/Menu/Catalog, Social Proof/Testimonials, Final 3D CTA, Footer) with a unified theme palette, generous spacing, and mobile-first responsive layout including a working hamburger menu on small screens.
6. CRITICAL VISIBILITY RULE: Content must ALWAYS be visible immediately without waiting for scroll animations. Never leave elements stuck at opacity: 0. Respect prefers-reduced-motion.
""".trimIndent()

  fun forNewSite(prompt: String, extraHint: String? = null): String {
    val hintBlock = if (!extraHint.isNullOrBlank()) "\n\nImportant instruction: $extraHint" else ""
    return "$CORE_RULES$hintBlock\n\nUser request: ${prompt.trim()}"
  }

  fun forEdit(currentHtml: String, change: String): String {
    return """
$CORE_RULES

You are editing an existing single-file HTML website. Apply the requested change cleanly while keeping all existing sections, 3D canvases, responsiveness, and full <!DOCTYPE html>...</html> structure intact.

Requested edit: ${change.trim()}

Current HTML:
$currentHtml
""".trimIndent()
  }
}
