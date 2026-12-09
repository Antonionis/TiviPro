package com.tivipro.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tivipro.data.network.MdblistRatings
import java.util.Locale

@Composable
fun MdblistRatingsRow(
    ratings: MdblistRatings,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
    ) {
        // 1. Rotten Tomatoes Critics (Tomatometer 🍅)
        ratings.tomatoesScore?.let { score ->
            Surface(
                color = Color(0xFFFA320A).copy(alpha = 0.22f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, Color(0xFFFA320A).copy(alpha = 0.6f))
            ) {
                Text(
                    text = "🍅 $score%",
                    color = Color(0xFFFF6B4A),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // 2. Rotten Tomatoes Audience (Popcorn 🍿)
        ratings.tomatoesAudienceScore?.let { score ->
            Surface(
                color = Color(0xFFFF9800).copy(alpha = 0.22f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, Color(0xFFFF9800).copy(alpha = 0.6f))
            ) {
                Text(
                    text = "🍿 $score%",
                    color = Color(0xFFFFB74D),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // 3. IMDb Rating (⭐)
        ratings.imdbScore?.let { score ->
            Surface(
                color = Color(0xFFF5C518).copy(alpha = 0.22f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, Color(0xFFF5C518).copy(alpha = 0.6f))
            ) {
                Text(
                    text = "⭐ IMDb " + String.format(Locale.US, "%.1f", score),
                    color = Color(0xFFFFD54F),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // 4. Metacritic Score (Ⓜ️)
        ratings.metacriticScore?.let { score ->
            val color = if (score >= 61) Color(0xFF66CC33) else if (score >= 40) Color(0xFFFFCC33) else Color(0xFFFF3333)
            Surface(
                color = color.copy(alpha = 0.22f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, color.copy(alpha = 0.6f))
            ) {
                Text(
                    text = "Ⓜ️ Metacritic $score",
                    color = color,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // 5. MDBList Overall Score (🎬)
        ratings.mdblistScore?.let { score ->
            Surface(
                color = Color(0xFF00B0FF).copy(alpha = 0.22f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, Color(0xFF00B0FF).copy(alpha = 0.6f))
            ) {
                Text(
                    text = "🎬 MDBList $score%",
                    color = Color(0xFF40C4FF),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
