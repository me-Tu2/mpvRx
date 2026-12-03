/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package app.gyrolet.mpvrx.ui.browser.cards

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.gyrolet.mpvrx.R
import app.gyrolet.mpvrx.domain.media.model.Video
import app.gyrolet.mpvrx.domain.thumbnail.ThumbnailRepository
import app.gyrolet.mpvrx.preferences.AppearancePreferences
import app.gyrolet.mpvrx.preferences.BrowserPreferences
import app.gyrolet.mpvrx.preferences.ThumbnailGenerator
import app.gyrolet.mpvrx.preferences.VideoSwipeAction
import app.gyrolet.mpvrx.preferences.preference.collectAsState
import app.gyrolet.mpvrx.presentation.components.RemoteImage
import app.gyrolet.mpvrx.ui.icons.Icon
import app.gyrolet.mpvrx.ui.icons.Icons
import app.gyrolet.mpvrx.ui.player.controls.components.tvContextMenu
import app.gyrolet.mpvrx.ui.player.controls.components.tvFocusHighlight
import app.gyrolet.mpvrx.ui.theme.AppShapeScale
import app.gyrolet.mpvrx.ui.tv.tvFocusMemory
import app.gyrolet.mpvrx.utils.storage.VideoScanUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import kotlin.math.roundToInt

@Immutable
data class VideoCardUiConfig(
  val unlimitedNameLines: Boolean,
  val showThumbnails: Boolean,
  val showSizeChip: Boolean,
  val showResolutionChip: Boolean,
  val showFramerateInResolution: Boolean,
  val showCodecSupportIndicator: Boolean,
  val showProgressBar: Boolean,
  val showDateChip: Boolean,
  val showUnplayedOldVideoLabel: Boolean,
  val unplayedOldVideoDays: Int,
  val grayscaleWatchedThumbnails: Boolean = true,
  val showExtensionField: Boolean = true,
  val showDurationField: Boolean = true,
  val centerGridTitles: Boolean = false,
  val swipeLeft: VideoSwipeAction = VideoSwipeAction.AddToPlaylist,
  val swipeRight: VideoSwipeAction = VideoSwipeAction.ToggleWatched,
  val thumbnailGenerator: ThumbnailGenerator = ThumbnailGenerator.Auto,
)

/** Hoist this once per screen and pass the result to every card rather than collecting per item. */
@Composable
fun rememberVideoCardUiConfig(): VideoCardUiConfig {
  val appearancePreferences = koinInject<AppearancePreferences>()
  val browserPreferences = koinInject<BrowserPreferences>()

  val unlimitedNameLines by appearancePreferences.unlimitedNameLines.collectAsState()
  val showVideoThumbnails by browserPreferences.showVideoThumbnails.collectAsState()
  val showSizeChipPref by browserPreferences.showSizeChip.collectAsState()
  val showResolutionChipPref by browserPreferences.showResolutionChip.collectAsState()
  val showFramerateInResolutionConfig by browserPreferences.showFramerateInResolution.collectAsState()
  val showCodecSupportIndicator by browserPreferences.showCodecSupportIndicator.collectAsState()
  val showProgressBarConfig by browserPreferences.showProgressBar.collectAsState()
  val grayscaleWatchedThumbnailsConfig by browserPreferences.grayscaleWatchedThumbnails.collectAsState()
  val showDateChipConfig by browserPreferences.showDateChip.collectAsState()
  val showUnplayedOldVideoLabelConfig by appearancePreferences.showUnplayedOldVideoLabel.collectAsState()
  val unplayedOldVideoDaysConfig by appearancePreferences.unplayedOldVideoDays.collectAsState()
  val showExtensionField by browserPreferences.showExtensionField.collectAsState()
  val showDurationFieldConfig by browserPreferences.showDurationField.collectAsState()
  val centerGridTitles by browserPreferences.centerGridTitles.collectAsState()
  val thumbnailGenerator by browserPreferences.thumbnailGenerator.collectAsState()
  val swipeLeft by browserPreferences.videoSwipeLeft.collectAsState()
  val swipeRight by browserPreferences.videoSwipeRight.collectAsState()

  return remember(
    unlimitedNameLines,
    showVideoThumbnails,
    showSizeChipPref,
    showResolutionChipPref,
    showFramerateInResolutionConfig,
    showCodecSupportIndicator,
    showProgressBarConfig,
    grayscaleWatchedThumbnailsConfig,
    showDateChipConfig,
    showUnplayedOldVideoLabelConfig,
    unplayedOldVideoDaysConfig,
    showExtensionField,
    showDurationFieldConfig,
    centerGridTitles,
    thumbnailGenerator,
    swipeLeft,
    swipeRight,
  ) {
    VideoCardUiConfig(
      unlimitedNameLines = unlimitedNameLines,
      showThumbnails = showVideoThumbnails,
      showSizeChip = showSizeChipPref,
      showResolutionChip = showResolutionChipPref,
      showFramerateInResolution = showFramerateInResolutionConfig,
      showCodecSupportIndicator = showCodecSupportIndicator,
      showProgressBar = showProgressBarConfig,
      grayscaleWatchedThumbnails = grayscaleWatchedThumbnailsConfig,
      showDateChip = showDateChipConfig,
      showUnplayedOldVideoLabel = showUnplayedOldVideoLabelConfig,
      unplayedOldVideoDays = unplayedOldVideoDaysConfig,
      showExtensionField = showExtensionField,
      showDurationField = showDurationFieldConfig,
      centerGridTitles = centerGridTitles,
      thumbnailGenerator = thumbnailGenerator,
      swipeLeft = swipeLeft,
      swipeRight = swipeRight,
    )
  }
}

@Composable
private fun VideoTopStartBadges(
  isPinned: Boolean,
  showNewLabel: Boolean,
  modifier: Modifier = Modifier,
) {
  if (!isPinned && !showNewLabel) return
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (isPinned) {
      Surface(
        shape = AppShapeScale.full,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 3.dp,
        modifier = Modifier.rotate(-18f),
      ) {
        Icon(
          imageVector = Icons.RoundedFilled.PushPin,
          contentDescription = stringResource(R.string.ui_pinned_video),
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp).size(12.dp),
        )
      }
    }
    if (showNewLabel) {
      Box(
        modifier =
          Modifier
            .cardOverlay(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
            .padding(horizontal = 8.dp, vertical = 3.dp),
      ) {
        Text(
          text = stringResource(R.string.video_label_new),
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
      }
    }
  }
}

@Composable
fun VideoCard(
  video: Video,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  isRecentlyPlayed: Boolean = false,
  onLongClick: (() -> Unit)? = null,
  isSelected: Boolean = false,
  progressPercentage: Float? = null,
  isOldAndUnplayed: Boolean = false,
  isWatched: Boolean = false,
  isPinned: Boolean = false,
  onThumbClick: () -> Unit = {},
  isGridMode: Boolean = false,
  gridColumns: Int = 1,
  thumbnailWidthPx: Int? = null,
  thumbnailHeightPx: Int? = null,
  showSubtitleIndicator: Boolean = true,
  overrideShowSizeChip: Boolean? = null,
  overrideShowResolutionChip: Boolean? = null,
  useFolderNameStyle: Boolean = false,
  allowThumbnailGeneration: Boolean = true,
  allowThumbnailLoading: Boolean = true,
  uiConfig: VideoCardUiConfig? = null,
  onSwipeAction: ((Video, Boolean, VideoSwipeAction) -> Unit)? = null,
  /** Source badge shown ahead of the metadata chips, e.g. "Local". Null renders nothing. */
  sourceLabel: String? = null,
  sourceColor: Color? = null,
  /** Path line under the title, mirroring the network card's source line. */
  sourceSubtitle: String? = null,
  titleAction: (@Composable () -> Unit)? = null,
  selectionNeighbors: MediaSelectionNeighbors = MediaSelectionNeighbors(),
) {
  StackVideoCardView(
    title = video.displayName,
    filePath = (video.uri.path ?: ""),
    sizeBytes = 0L,
    isRecentlyPlayed = isRecentlyPlayed,
    isSelected = isSelected,
    progressPercentage = progressPercentage,
    onClick = onClick,
    onLongClick = onLongClick,
    modifier = modifier,
  )
}

@Composable
private fun CodecSupportIndicator(
  video: Video,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
) {
  val support =
    remember(video.videoCodec, video.videoCodecMimeType, video.width, video.height, video.fps) {
      app.gyrolet.mpvrx.utils.media.VideoCodecSupportInspector.inspect(
        codecLabel = video.videoCodec,
        mimeType = video.videoCodecMimeType,
        width = video.width,
        height = video.height,
        frameRate = video.fps,
      )
    }
  val statusLabel =
    when (support.decodeSupport) {
      app.gyrolet.mpvrx.utils.media.VideoDecodeSupport.HARDWARE -> "HW"
      app.gyrolet.mpvrx.utils.media.VideoDecodeSupport.SOFTWARE -> "SW"
      app.gyrolet.mpvrx.utils.media.VideoDecodeSupport.UNSUPPORTED -> if (compact) "NO" else "Unsupported"
      app.gyrolet.mpvrx.utils.media.VideoDecodeSupport.UNKNOWN -> "Unknown"
    }
  Row(
    modifier =
      modifier
        .cardOverlay(
          shape = AppShapeScale.small,
          containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ).padding(horizontal = if (compact) 6.dp else 8.dp, vertical = if (compact) 3.dp else 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = "${support.codecLabel} · $statusLabel",
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

// Hoisted because a card formats a date on every recomposition and SimpleDateFormat construction
// parses the pattern and clones a Calendar each time.
private val CARD_DATE_FORMATTER: java.time.format.DateTimeFormatter =
  java.time.format.DateTimeFormatter
    .ofPattern("MMM dd, yyyy")
    .withZone(java.time.ZoneId.systemDefault())

internal fun formatVideoCardDate(timestampSeconds: Long): String =
  CARD_DATE_FORMATTER.format(java.time.Instant.ofEpochSecond(timestampSeconds))
