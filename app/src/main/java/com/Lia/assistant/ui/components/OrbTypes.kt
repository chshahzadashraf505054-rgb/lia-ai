package com.Lia.assistant.ui.components

enum class NovaOrbState {
  IDLE,
  LISTENING,
  THINKING,
  SPEAKING,
  CONNECTING,
  ERROR,
}

enum class NovaOrbStyle(val displayName: String, val description: String) {
  NOVA("Nova", "Balanced luminous pearl with orbiting motes"),
  AURORA("Aurora", "Flowing polar veil ribbons"),
  PLASMA("Plasma", "High-energy core filaments"),
  GLASS("Glass", "Refractive crystal sphere with specular arc"),
  ENERGY("Energy", "Eight rapid orbiting sparks"),
  MINIMAL("Minimal", "Pure calm halo and core"),
  ARCHER("Archer", "400-particle golden-spiral sphere");

  companion object {
    val DEFAULT = NOVA
    fun fromName(raw: String?): NovaOrbStyle =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DEFAULT
  }
}
