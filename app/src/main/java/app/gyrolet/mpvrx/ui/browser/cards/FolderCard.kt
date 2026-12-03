/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package app.gyrolet.mpvrx.ui.browser.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.gyrolet.mpvrx.R
import app.gyrolet.mpvrx.domain.archive.ZipArchiveMedia
import app.gyrolet.mpvrx.domain.media.model.VideoFolder
import app.gyrolet.mpvrx.domain.thumbnail.ThumbnailRepository
import app.gyrolet.mpvrx.preferences.AppearancePreferences
import app.gyrolet.mpvrx.preferences.BrowserPageViewPreferences
import app.gyrolet.mpvrx.preferences.BrowserPreferences
import app.gyrolet.mpvrx.preferences.ThumbnailGenerator
import app.gyrolet.mpvrx.preferences.VideoSwipeAction
import app.gyrolet.mpvrx.preferences.preference.collectAsState
import app.gyrolet.mpvrx.ui.icons.AppIcon
import app.gyrolet.mpvrx.ui.icons.Icon
import app.gyrolet.mpvrx.ui.icons.Icons
import app.gyrolet.mpvrx.ui.player.controls.components.tvContextMenu
import app.gyrolet.mpvrx.ui.player.controls.components.tvFocusHighlight
import app.gyrolet.mpvrx.ui.theme.AppShapeScale
import app.gyrolet.mpvrx.ui.theme.ConnectedLayout
import app.gyrolet.mpvrx.ui.theme.onWallpaper
import app.gyrolet.mpvrx.ui.theme.rememberConnectedShape
import app.gyrolet.mpvrx.ui.tv.tvFocusMemory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

@androidx.compose.runtime.Immutable
data class FolderCardUiConfig(
  val unlimitedNameLines: Boolean = false,
  val showTotalVideosChip: Boolean = true,
  val showTotalDurationChip: Boolean = true,
  val showTotalSizeChip: Boolean = true,
  val showDateChip: Boolean = false,
  val showFolderPath: Boolean = false,
  val centerGridTitles: Boolean = false,
  val showFolderThumbnails: Boolean = false,
  val includeAudio: Boolean = false,
  val swipeLeft: VideoSwipeAction = VideoSwipeAction.AddToPlaylist,
  val swipeRight: VideoSwipeAction = VideoSwipeAction.ToggleWatched,
  val thumbnailGenerator: ThumbnailGenerator = ThumbnailGenerator.Auto,
)

/** Hoist this once per screen and pass the result to every card rather than collecting per item. */
@Composable
fun rememberFolderCardUiConfig(viewPreferences: BrowserPageViewPreferences? = null): FolderCardUiConfig {
  val appearancePreferences = koinInject<AppearancePreferences>()
  val browserPreferences = koinInject<BrowserPreferences>()

  val unlimitedNameLines by (viewPreferences?.unlimitedNameLines ?: appearancePreferences.unlimitedNameLines)
    .collectAsState()
  val showTotalVideosChip by (viewPreferences?.showItemCount ?: browserPreferences.showTotalVideosChip).collectAsState()
  val showTotalDurationChip by browserPreferences.showTotalDurationChip.collectAsState()
  val showTotalSizeChip by browserPreferences.showTotalSizeChip.collectAsState()
  val showDateChip by (viewPreferences?.showDateChip ?: browserPreferences.showDateChip).collectAsState()
  val showFolderPath by browserPreferences.showFolderPath.collectAsState()
  val centerGridTitles by (viewPreferences?.centerGridTitles ?: browserPreferences.centerGridTitles).collectAsState()
  val showFolderThumbnails by (viewPreferences?.showThumbnails ?: browserPreferences.showFolderThumbnails)
    .collectAsState()
  val thumbnailGenerator by browserPreferences.thumbnailGenerator.collectAsState()
  val includeAudio by browserPreferences.includeAudioBrowser.collectAsState()
  val swipeLeft by browserPreferences.videoSwipeLeft.collectAsState()
  val swipeRight by browserPreferences.videoSwipeRight.collectAsState()

  return remember(
    unlimitedNameLines,
    showTotalVideosChip,
    showTotalDurationChip,
    showTotalSizeChip,
    showDateChip,
    showFolderPath,
    centerGridTitles,
    showFolderThumbnails,
    thumbnailGenerator,
    includeAudio,
    swipeLeft,
    swipeRight,
  ) {
    FolderCardUiConfig(
      unlimitedNameLines = unlimitedNameLines,
      showTotalVideosChip = showTotalVideosChip,
      showTotalDurationChip = showTotalDurationChip,
      showTotalSizeChip = showTotalSizeChip,
      showDateChip = showDateChip,
      showFolderPath = showFolderPath,
      centerGridTitles = centerGridTitles,
      showFolderThumbnails = showFolderThumbnails,
      thumbnailGenerator = thumbnailGenerator,
      includeAudio = includeAudio,
      swipeLeft = swipeLeft,
      swipeRight = swipeRight,
    )
  }
}

@Composable
fun FolderCard(
  folder: VideoFolder,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  isRecentlyPlayed: Boolean = false,
  onLongClick: (() -> Unit)? = null,
  isSelected: Boolean = false,
  onThumbClick: () -> Unit = {},
  showDateModified: Boolean = false,
  customIcon: AppIcon? = null,
  newVideoCount: Int = 0,
  customChipContent: @Composable (() -> Unit)? = null,
  isGridMode: Boolean = false,
  gridRowMinHeight: Dp = 0.dp,
  onGridContentHeightChanged: ((Int) -> Unit)? = null,
  isPinned: Boolean = false,
  onPinClick: (() -> Unit)? = null,
  thumbnail: ImageBitmap? = null,
  isDualPane: Boolean = false,
  isActive: Boolean = false,
  isAudioOnly: Boolean = false,
  onSwipeAction: ((VideoFolder, VideoSwipeAction) -> Unit)? = null,
  placeholderIconSize: Dp? = null,
  viewPreferences: BrowserPageViewPreferences? = null,
  uiConfig: FolderCardUiConfig? = null,
  allowThumbnailGeneration: Boolean = true,
  listThumbnailSize: Dp = 72.dp,
  selectionNeighbors: MediaSelectionNeighbors = MediaSelectionNeighbors(),
) {
  StackFolderCardView(
    folderName = folder.name,
    videoCount = 0,
    totalSizeBytes = 0L,
    isRecentlyPlayed = isRecentlyPlayed,
    isSelected = isSelected,
    onClick = onClick,
    onLongClick = onLongClick,
    modifier = modifier,
  )
}

private fun formatDuration(durationMs: Long): String {
  val seconds = durationMs / 1000
  val hours = seconds / 3600
  val minutes = (seconds % 3600) / 60
  val secs = seconds % 60

  return when {
    hours > 0 -> "${hours}h ${minutes}m"
    minutes > 0 -> "${minutes}m"
    else -> "${secs}s"
  }
}

private fun formatFileSize(bytes: Long): String =
  app.gyrolet.mpvrx.utils.storage.VideoScanUtils
    .formatFileSize(bytes)

// Hoisted because a card formats a date on every recomposition and SimpleDateFormat construction
// parses the pattern and clones a Calendar each time.
private val FOLDER_DATE_FORMATTER: java.time.format.DateTimeFormatter =
  java.time.format.DateTimeFormatter
    .ofPattern("MMM dd, yyyy")
    .withZone(java.time.ZoneId.systemDefault())

private fun formatDate(timestampSeconds: Long): String =
  FOLDER_DATE_FORMATTER.format(java.time.Instant.ofEpochSecond(timestampSeconds))

// The collage uses at most four images and responds to the actual display cell width.
// Two frames divide the cover horizontally; three/four use connected 2x2 blocks.
@Composable
private fun FolderPreviewMosaic(
  frames: List<android.graphics.Bitmap?>,
  modifier: Modifier = Modifier,
) {
  val visible = frames.take(4)
  if (visible.isEmpty()) return
  val columns = if (visible.size == 1) 1 else 2
  val rows = (visible.size + columns - 1) / columns
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    repeat(rows) { row ->
      Row(
        modifier = Modifier.fillMaxWidth().weight(1f),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        val first = row * columns
        val last = minOf(first + columns, visible.size)
        for (index in first until last) {
          val bitmap = visible[index]
          Box(
            modifier =
              Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(rememberConnectedShape(index, visible.size, ConnectedLayout.Grid, columns))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
          ) {
            if (bitmap != null) {
              val image = remember(bitmap) { bitmap.asImageBitmap() }
              androidx.compose.foundation.Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
              )
            } else {
              Icon(
                Icons.RoundedFilled.Folder,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
              )
            }
          }
        }
      }
    }
  }
}
