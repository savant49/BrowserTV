package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryPrimary
import com.example.ui.theme.ObsidianBg

@Composable
fun TvFocusCard(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String? = null,
  focusRequester: FocusRequester? = null,
  enabled: Boolean = true,
  shape: Shape = RoundedCornerShape(18.dp),
  unfocusedContainerColor: Color = CarbonSurface,
  focusedContainerColor: Color = CarbonElevated,
  unfocusedBorderColor: Color = HairlineBorder,
  focusedBorderColor: Color = CinemaGold,
  contentPadding: PaddingValues = PaddingValues(16.dp),
  content: @Composable BoxScope.(isFocused: Boolean) -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by animateFloatAsState(
    targetValue = if (isFocused && enabled) 1.03f else 1.0f,
    animationSpec = tween(durationMillis = 140),
    label = "tv_focus_scale",
  )
  val borderColor by animateColorAsState(
    targetValue = if (isFocused && enabled) focusedBorderColor else unfocusedBorderColor,
    animationSpec = tween(durationMillis = 140),
    label = "tv_focus_border",
  )
  val bgColor by animateColorAsState(
    targetValue = if (isFocused && enabled) focusedContainerColor else unfocusedContainerColor,
    animationSpec = tween(durationMillis = 140),
    label = "tv_focus_bg",
  )
  val borderWidth: Dp = if (isFocused && enabled) 3.dp else 1.dp

  val baseModifier =
    modifier
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
      .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
      .scale(scale)
      .minimumInteractiveComponentSize()
      .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
      .clip(shape)
      .clickable(
        enabled = enabled,
        interactionSource = interactionSource,
        indication = androidx.compose.material3.ripple(color = CinemaGold),
        role = Role.Button,
        onClick = onClick,
      )
      .focusable(enabled = enabled, interactionSource = interactionSource)

  Surface(
    modifier = baseModifier,
    shape = shape,
    color = bgColor,
    border = BorderStroke(borderWidth, borderColor),
    tonalElevation = if (isFocused) 6.dp else 1.dp,
  ) {
    Box(modifier = Modifier.padding(contentPadding)) {
      content(isFocused)
    }
  }
}

@Composable
fun TvActionButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String? = null,
  focusRequester: FocusRequester? = null,
  isPrimary: Boolean = false,
  isActive: Boolean = false,
  leadingIcon: (@Composable () -> Unit)? = null,
) {
  val unfocusedBg =
    when {
      isPrimary -> CinemaGold
      isActive -> CarbonElevated
      else -> CarbonSurface
    }
  val focusedBg =
    when {
      isPrimary -> CinemaGold
      else -> CarbonElevated
    }
  val unfocusedText = if (isPrimary) ObsidianBg else IvoryPrimary

  TvFocusCard(
    onClick = onClick,
    modifier = modifier,
    testTag = testTag,
    focusRequester = focusRequester,
    shape = RoundedCornerShape(14.dp),
    unfocusedContainerColor = unfocusedBg,
    focusedContainerColor = focusedBg,
    unfocusedBorderColor = if (isActive) CinemaGold.copy(alpha = 0.65f) else HairlineBorder,
    focusedBorderColor = if (isPrimary) IvoryPrimary else CinemaGold,
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
  ) { isFocused ->
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (leadingIcon != null) {
        leadingIcon()
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (isPrimary) ObsidianBg else if (isFocused) CinemaGold else unfocusedText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun TvBadge(
  text: String,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(8.dp))
        .background(containerColor)
        .padding(horizontal = 10.dp, vertical = 4.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      color = contentColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
