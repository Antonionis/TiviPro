package com.tivipro.ui.components.series

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.tivipro.model.CastMember
import com.tivipro.model.Series
import com.tivipro.ui.components.ActorDetailDialog
import com.tivipro.ui.components.CastMemberCard
import com.tivipro.ui.components.FullOverviewDialog
import com.tivipro.ui.theme.GoldAccent
import com.tivipro.ui.theme.SurfaceDark
import com.tivipro.ui.theme.SurfaceDarkCard
import com.tivipro.ui.theme.TextMuted
import com.tivipro.ui.theme.TextSecondary
import java.util.Locale

private fun formatReleaseYear(rawDate: String?): String? {
    if (rawDate.isNullOrBlank()) return null
    return if (rawDate.length >= 4) rawDate.take(4) else rawDate
}

private fun cleanSeriesTitle(name: String, releaseYear: String?): String {
    var title = name
    if (!releaseYear.isNullOrBlank()) {
        title = title.replace(" - $releaseYear", "").replace(" ($releaseYear)", "")
    }
    return title.trim()
}

@Composable
fun SeriesCastDialog(
    series: Series,
    onDismiss: () -> Unit
) {
    var selectedActorForDialog by remember { mutableStateOf<CastMember?>(null) }
    val firstActorFocusRequester = remember { FocusRequester() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(20.dp)),
            color = SurfaceDark
        ) {
            BoxWithConstraints {
                val isCompact = maxHeight < 500.dp
                val posterWidth = if (isCompact) 140.dp else 190.dp
                val posterHeight = if (isCompact) 210.dp else 285.dp
                val dialogPadding = if (isCompact) 14.dp else 20.dp

                Box(modifier = Modifier.fillMaxSize()) {
                    // TMDB Style Backdrop Image Background
                    val backdropImageUrl = series.backdropUrl?.ifBlank { null } ?: series.posterUrl
                    if (!backdropImageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = backdropImageUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopEnd,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(0.40f)
                        )
                    }

                    // TMDB Horizontal Gradient Overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFF0A122C),
                                        Color(0xFF0A122C).copy(alpha = 0.95f),
                                        Color(0xFF0A122C).copy(alpha = 0.80f),
                                        Color(0xFF0A122C).copy(alpha = 0.45f),
                                        Color(0xFF0A122C).copy(alpha = 0.15f)
                                    )
                                )
                            )
                    )

                    // TMDB Vertical Gradient Overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF0A122C).copy(alpha = 0.2f),
                                        Color(0xFF0A122C).copy(alpha = 0.65f),
                                        Color(0xFF0A122C)
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(dialogPadding)
                            .verticalScroll(rememberScrollState())
                    ) {
                        // Top Section: Poster on Left, Details & Overview on Right
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            // Poster Image on Left
                            AsyncImage(
                                model = series.posterUrl,
                                contentDescription = series.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(posterWidth)
                                    .height(posterHeight)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SurfaceDarkCard)
                            )

                            // Details Column on Right
                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                val releaseYear = formatReleaseYear(series.releaseDate)
                                val cleanTitle = cleanSeriesTitle(series.name, releaseYear)

                                if (!series.logoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = series.logoUrl,
                                        contentDescription = series.name,
                                        contentScale = ContentScale.Fit,
                                        alignment = Alignment.CenterStart,
                                        modifier = Modifier
                                            .height(if (isCompact) 42.dp else 60.dp)
                                            .padding(bottom = 12.dp)
                                    )
                                } else {
                                    Text(
                                        text = cleanTitle,
                                        fontSize = if (isCompact) 18.sp else 24.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(bottom = 10.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                // Chips: Year, Genres, Certification, Rating
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(bottom = 8.dp)
                                ) {
                                    if (!releaseYear.isNullOrBlank()) {
                                        Surface(
                                            color = Color(0xFF1F2238),
                                            shape = RoundedCornerShape(4.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF3B3E5C))
                                        ) {
                                            Text(
                                                text = releaseYear,
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    val genresStr = series.genres?.ifBlank { null }
                                    if (!genresStr.isNullOrBlank()) {
                                        Surface(
                                            color = Color(0xFF1F2238),
                                            shape = RoundedCornerShape(4.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF3B3E5C))
                                        ) {
                                            Text(
                                                text = genresStr,
                                                color = TextSecondary,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    val certAge = com.tivipro.data.network.TmdbHelper.formatCertificationDisplay(series.certification)
                                    Surface(
                                        color = Color(0xFF1F2238),
                                        shape = RoundedCornerShape(4.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF3B3E5C))
                                    ) {
                                        Text(
                                            text = certAge,
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }

                                    if (series.rating != null && series.rating > 0.0) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(Icons.Rounded.Star, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(12.dp))
                                            Text(
                                                text = String.format(Locale.US, "%.1f", series.rating),
                                                color = GoldAccent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Overview / Sinopsis
                                Text(
                                    text = "Vista general",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))

                                var showFullOverviewDialog by remember { mutableStateOf(false) }

                                if (showFullOverviewDialog) {
                                    FullOverviewDialog(
                                        title = cleanTitle,
                                        overview = series.overview,
                                        onDismiss = { showFullOverviewDialog = false }
                                    )
                                }

                                Text(
                                    text = series.overview ?: "No hay descripción disponible para esta serie.",
                                    color = TextMuted,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { showFullOverviewDialog = true }
                                )
                            }
                        }

                        // Bottom Section: Reparto Principal with Headshots
                        if (series.cast.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = "Reparto principal",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                itemsIndexed(series.cast) { index, member ->
                                    CastMemberCard(
                                        member = member,
                                        onClick = { selectedActorForDialog = member },
                                        modifier = if (index == 0) Modifier.focusRequester(firstActorFocusRequester) else Modifier
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = "No hay información de reparto disponible para esta serie.",
                                color = TextMuted,
                                fontSize = 13.sp
                            )
                        }
                    }

                    // Close Button Top Right
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar",
                            tint = Color.White
                        )
                    }
                }

                // Actor Detail Dialog Popup when clicking an actor card
                selectedActorForDialog?.let { actor ->
                    ActorDetailDialog(
                        castMember = actor,
                        onDismiss = { selectedActorForDialog = null }
                    )
                }
            }
        }
    }
}
