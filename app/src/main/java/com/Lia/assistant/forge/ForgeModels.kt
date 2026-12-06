package com.Lia.assistant.forge

import java.io.File

enum class ForgePhase {
  IDLE,
  BUILDING,
  DONE,
  FAILED,
  CANCELLED,
}

enum class ForgeStage(
  val index: Int,
  val label: String,
  val baseProgress: Float,
) {
  INITIALIZING(0, "Igniting Forge", 0.08f),
  STRUCTURE(1, "Blueprinting Structure", 0.24f),
  STYLING(2, "Sculpting Styles", 0.44f),
  SECTIONS(3, "Composing Sections", 0.64f),
  MOTION(4, "Wiring 3D & Motion", 0.84f),
  FINALIZING(5, "Polishing & Sealing", 0.96f),
}

data class ForgeMetrics(
  val chars: Int = 0,
  val sections: Int = 0,
  val elapsedSec: Int = 0,
  val tokensPerSec: Int = 0,
)

data class ForgeUiState(
  val phase: ForgePhase = ForgePhase.IDLE,
  val prompt: String = "",
  val isEdit: Boolean = false,
  val stage: ForgeStage = ForgeStage.INITIALIZING,
  val progress: Float = 0f,
  val metrics: ForgeMetrics = ForgeMetrics(),
  val sections: List<String> = emptyList(),
  val log: List<String> = emptyList(),
  val logSeq: Long = 0L,
  val buildId: Long = 0L,
  val file: File? = null,
  val error: String? = null,
)
