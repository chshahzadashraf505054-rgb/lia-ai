package com.Lia.assistant.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object NovaSpacing {
  val xs = 4.dp
  val sm = 8.dp
  val md = 12.dp
  val lg = 16.dp
  val xl = 24.dp
  val xxl = 32.dp
  val xxxl = 48.dp
}

object NovaShapes {
  val small = RoundedCornerShape(12.dp)
  val medium = RoundedCornerShape(20.dp)
  val large = RoundedCornerShape(28.dp)
  val pill = CircleShape

  val materialShapes = Shapes(
    small = small,
    medium = medium,
    large = large,
  )
}

object NovaMotion {
  const val fast = 150
  const val medium = 300
  const val slow = 500
}
