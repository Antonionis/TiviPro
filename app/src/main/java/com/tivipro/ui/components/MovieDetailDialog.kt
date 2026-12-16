package com.tivipro.ui.components

import android.content.Intent
import android.net.Uri
import java.net.URLEncoder
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material3.CardDefaults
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import com.tivipro.ui.theme.StatusSuccess
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.tivipro.model.VodMovie
import com.tivipro.ui.screens.StarRatingBar
import com.tivipro.ui.screens.formatReleaseYear
import com.tivipro.ui.theme.OrangeGlow
import com.tivipro.ui.theme.OrangePrimary
import com.tivipro.ui.theme.SurfaceDark
import com.tivipro.ui.theme.SurfaceDarkCard
import com.tivipro.ui.theme.TextMuted
import com.tivipro.ui.theme.TextSecondary

private fun cleanMovieTitle(rawName: String, releaseYear: String? = null): String {
    var title = rawName.trim()
    title = title.replace(Regex("""(?i)\s*[-–—]\s*[({\[]?\d{4}[)}\]]?\s*$"""), "")
    title = title.replace(Regex("""(?i)\s*[({\[]\d{4}[)}\]]\s*$"""), "")
    title = title.replace(Regex("""(?i)\s*[({\[]?\s*(?:4k|fhd|hd|sd|uhd|hdr|1080p|720p|castellano|español|latino|dual|multi|subtitulado|sub)[)}\]]?\s*$"""), "")

    if (!releaseYear.isNullOrBlank() && title.endsWith(releaseYear)) {
        title = title.substring(0, title.length - releaseYear.length).trim()
    }
    title = title.replace(Regex("""\s*[-–—:]\s*$"""), "")
    return title.trim()
}

private fun formatDurationDisplay(mins: Int?): String? {
    if (mins == null || mins <= 0) return null
    val h = mins / 60
    val m = mins % 60
    return if (h > 0) {
        if (m > 0) "${h}h ${m}m" else "${h}h"
    } else {
        "${m}m"
    }
}

@Composable
fun MovieDetailDialog(
    movie: VodMovie,
    onDismiss: () -> Unit,
    onPlayClick: (VodMovie, Long) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repository = remember(context) { com.tivipro.data.repository.DataRepositoryImpl.getInstance(context) }
    val savedPosMs = remember(movie.id) { repository.getPlaybackPosition(movie.id) }
    var isWatchedState by remember(movie.id) { mutableStateOf(repository.isWatched(movie.id)) }
    val isCompleted = isWatchedState
    val playButtonFocusRequester = remember { FocusRequester() }
    val firstActorFocusRequester = remember { FocusRequester() }
    var selectedActorForDialog by remember { mutableStateOf<com.tivipro.model.CastMember?>(null) }



    LaunchedEffect(Unit) {
        try {
            playButtonFocusRequester.requestFocus()
        } catch (_: Exception) {}
    }

    fun openTrailer() {
        val trailerUrl = movie.trailerUrl
        val intent = if (!trailerUrl.isNullOrBlank()) {
            Intent(Intent.ACTION_VIEW, Uri.parse(trailerUrl))
        } else {
            val query = URLEncoder.encode("${cleanMovieTitle(movie.name)} trailer", "UTF-8")
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$query"))
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = modifier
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
                    val backdropImageUrl = movie.backdropUrl?.ifBlank { null } ?: movie.posterUrl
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

                    // TMDB Horizontal Gradient Overlay (Dark/Opaque on Left for text legibility, blending to backdrop on Right)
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

                    // TMDB Vertical Gradient Overlay (Transitions to solid dark at the bottom for cast list)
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
                        // Top Section: Poster on Left, Details & Overview & Buttons on Right
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            // Big Poster Image on Left
                            AsyncImage(
                                model = movie.posterUrl,
                                contentDescription = movie.name,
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
                                val releaseYear = formatReleaseYear(movie.releaseDate)
                                val cleanTitle = cleanMovieTitle(movie.name, releaseYear)

                                // Display Logo or Text Title with generous bottom padding
                                if (!movie.logoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = movie.logoUrl,
                                        contentDescription = movie.name,
                                        contentScale = ContentScale.Fit,
                                        alignment = Alignment.CenterStart,
                                        modifier = Modifier
                                            .height(if (isCompact) 42.dp else 62.dp)
                                            .padding(bottom = 12.dp)
                                    )
                                } else {
                                    Text(
                                        text = cleanTitle,
                                        fontSize = if (isCompact) 20.sp else 26.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(bottom = 10.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                // 3 Recuadros: 1. Año, 2. Género, 3. Clasificación Edad
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(bottom = 6.dp)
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

                                    val genresStr = movie.genres?.ifBlank { null }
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

                                    val certAge = com.tivipro.data.network.TmdbHelper.formatCertificationDisplay(movie.certification)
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

                                    val durationStr = formatDurationDisplay(movie.durationMinutes)
                                    if (!durationStr.isNullOrBlank()) {
                                        Text(text = "• $durationStr", color = OrangeGlow, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                // Star Rating Bar
                                StarRatingBar(rating = movie.rating, starSize = 13.dp, showNumericRating = true)

                                Spacer(modifier = Modifier.height(12.dp))

                                // Action Buttons Row: Reproducir + Ver Tráiler + Favorito
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (savedPosMs > 5000L && !isCompleted) {
                                        val formattedPos = com.tivipro.data.repository.formatTimeMs(savedPosMs)
                                        // Resume Button
                                        Button(
                                            onClick = {
                                                onPlayClick(movie, savedPosMs)
                                                onDismiss()
                                            },
                                            modifier = Modifier
                                                .height(if (isCompact) 40.dp else 46.dp)
                                                .focusRequester(playButtonFocusRequester),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = OrangePrimary)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = "Continuar",
                                                    tint = Color.White
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "CONTINUAR ($formattedPos)",
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    fontSize = if (isCompact) 11.5.sp else 13.sp
                                                )
                                            }
                                        }

                                        // Restart Button
                                        OutlinedButton(
                                            onClick = {
                                                repository.clearPlaybackPosition(movie.id)
                                                onPlayClick(movie, 0L)
                                                onDismiss()
                                            },
                                            modifier = Modifier.height(if (isCompact) 40.dp else 46.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                        ) {
                                            Text(
                                                text = "REINICIAR",
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                fontSize = if (isCompact) 11.sp else 12.5.sp
                                            )
                                        }
                                    } else {
                                        // Standard Play Button
                                        Button(
                                            onClick = {
                                                onPlayClick(movie, 0L)
                                                onDismiss()
                                            },
                                            modifier = Modifier
                                                .height(if (isCompact) 40.dp else 46.dp)
                                                .focusRequester(playButtonFocusRequester),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = OrangePrimary)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = "Reproducir",
                                                    tint = Color.White
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "REPRODUCIR",
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    fontSize = if (isCompact) 12.sp else 14.sp
                                                )
                                            }
                                        }
                                    }

                                    // Trailer Button (Opens YouTube)
                                    OutlinedButton(
                                        onClick = { openTrailer() },
                                        modifier = Modifier.height(if (isCompact) 40.dp else 46.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Movie,
                                                contentDescription = "Tráiler",
                                                tint = OrangeGlow
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "VER TRÁILER",
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                fontSize = if (isCompact) 12.sp else 14.sp
                                            )
                                        }
                                    }

                                    // Mark as Watched Button
                                    FocusableCard(
                                        onClick = {
                                            if (isWatchedState) {
                                                repository.unmarkWatched(movie.id)
                                                isWatchedState = false
                                            } else {
                                                repository.markWatched(movie.id)
                                                isWatchedState = true
                                                com.tivipro.data.trakt.TraktScrobbleHelper.markMovieWatchedInTrakt(context, movie)
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = if (isWatchedState) StatusSuccess else Color(0xFF1B2B3C))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(
                                                horizontal = if (isCompact) 10.dp else 12.dp,
                                                vertical = if (isCompact) 8.dp else 10.dp
                                            ),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isWatchedState) Icons.Rounded.CheckCircle else Icons.Rounded.Check,
                                                contentDescription = "Visto",
                                                tint = Color.White,
                                                modifier = Modifier.size(if (isCompact) 14.dp else 16.dp)
                                            )
                                            Text(
                                                text = if (isWatchedState) "VISTO" else "MARCAR VISTO",
                                                color = Color.White,
                                                fontSize = if (isCompact) 11.sp else 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    // Favorite Button
                                    IconButton(
                                        onClick = { onToggleFavorite(movie.id) },
                                        modifier = Modifier
                                            .size(if (isCompact) 40.dp else 46.dp)
                                            .background(SurfaceDarkCard, RoundedCornerShape(12.dp))
                                    ) {
                                        Icon(
                                            imageVector = if (movie.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            contentDescription = "Favorito",
                                            tint = if (movie.isFavorite) OrangePrimary else Color.White
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                // Description / Overview in Right Column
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
                                        title = cleanMovieTitle(movie.name),
                                        overview = movie.description,
                                        onDismiss = { showFullOverviewDialog = false }
                                    )
                                }

                                Text(
                                    text = movie.description ?: "No hay descripción disponible para esta película.",
                                    color = TextMuted,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .focusProperties { down = firstActorFocusRequester }
                                        .clickable { showFullOverviewDialog = true }
                                )
                            }
                        }

                        // Bottom Section: Reparto Principal with Headshots (Image 2 & 3 style)
                        if (movie.cast.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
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
                                itemsIndexed(movie.cast) { index, member ->
                                    CastMemberCard(
                                        member = member,
                                        onClick = { selectedActorForDialog = member },
                                        modifier = if (index == 0) Modifier.focusRequester(firstActorFocusRequester) else Modifier
                                    )
                                }
                            }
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

@Composable
fun FullOverviewDialog(
    title: String,
    overview: String?,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(20.dp)),
            color = SurfaceDark
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar",
                            tint = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .heightIn(max = 350.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = overview ?: "No hay descripción disponible para esta película.",
                        color = TextMuted,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End),
                    colors = ButtonDefaults.buttonColors(containerColor = OrangePrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("CERRAR", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun CastMemberCard(
    member: com.tivipro.model.CastMember,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    FocusableCard(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF161726)),
        modifier = modifier
            .width(112.dp)
            .heightIn(min = 185.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Full Vertical Portrait Photo (TMDb 2:3 style with TopCenter Alignment)
            if (!member.profileUrl.isNullOrBlank()) {
                AsyncImage(
                    model = member.profileUrl,
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                        .background(SurfaceDarkCard)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                        .background(Color(0xFF28283C)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = member.name.take(1).uppercase(),
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Text Info Below Image (Actor Name + Role)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Text(
                    text = member.name,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    lineHeight = 13.sp,
                    overflow = TextOverflow.Ellipsis
                )

                member.role?.let { role ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = role,
                        color = TextMuted,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}