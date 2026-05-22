package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.aistudio.gaboroneaccommodation.pfksly.R

@Composable
fun PropertyImageRenderer(
    imageResName: String,
    modifier: Modifier = Modifier
) {
    // Determine seed based on numerical parts (e.g., house_1, house_12, img_house_5)
    val seed = imageResName.filter { it.isDigit() }.toIntOrNull() ?: 1

    // Select one of the 5 gorgeous generated photorealistic images
    val drawableId = when ((seed - 1) % 5 + 1) {
        1 -> R.drawable.img_house_1
        2 -> R.drawable.img_house_2
        3 -> R.drawable.img_house_3
        4 -> R.drawable.img_house_4
        else -> R.drawable.img_house_5
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // Render the high-definition photographs generated for the student listings
        AsyncImage(
            model = drawableId,
            contentDescription = "Real Accommodation Photo",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        // Semi-transparent gradient overlay for high UI contrast and professional visual depth
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.35f)
                        )
                    )
                )
        )

        // Dynamic decorative small visual tags to frame the image beautifully
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = Icons.Default.Home,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(12.dp)
            )
        }
    }
}
