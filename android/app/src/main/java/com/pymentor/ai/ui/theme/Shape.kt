package com.pymentor.ai.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val PyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp), // Control panel cards (16-22dp)
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(24.dp)
)
