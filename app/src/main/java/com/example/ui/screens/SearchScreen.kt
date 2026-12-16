package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.DomainMatcher
import com.example.engine.SearchUrlBuilder
import com.example.model.SearchResultItem
import com.example.model.SourceId
import com.example.model.SourceSearchGroup
import com.example.model.SourceSearchStatus
import com.example.ui.BrowserUiState
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvBadge
import com.example.ui.components.TvFocusCard
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CoralError
import com.example.ui.theme.CoralSurface
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InfoCyan
import com.example.ui.theme.IvoryPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
  uiState: BrowserUiState,
  onQueryChange: (String) -> Unit,
  onSearchAllSources: () -> Unit,
  onSelectSourceSearch: (SourceId) -> Unit,
  onOpenResultItem: (SearchResultItem) -> Unit,
  onConfigureSource: (SourceId) -> Unit,
  onBackHome: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val sourceFocusRequesters = remember {
    SourceId.entries.associateWith { FocusRequester() }
  }
  val queryInputFocus = remember { FocusRequester() }

  LaunchedEffect(Unit) {
    val target =
      if (uiState.searchQuery.isNotBlank() && uiState.searchGroups.isEmpty()) {
        sourceFocusRequesters[uiState.searchFocusedSourceId]
      } else {
        queryInputFocus
      }
    runCatching { target?.requestFocus() }
  }

  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxSize()
        .background(ObsidianBg)
  ) {
    val isCompact = maxWidth < 620.dp
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(
            horizontal = if (isCompact) 16.dp else 36.dp,
            vertical = if (isCompact) 16.dp else 28.dp,
          ),
      verticalArrangement = Arrangement.spacedBy(if (isCompact) 16.dp else 20.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "بحث في جميع المصادر (مرتبة حسب المصدر)",
            style = MaterialTheme.typography.headlineMedium,
            color = CinemaGold,
          )
          Text(
            text = "اكتب الاسم مرة واحدة واضغط «بحث في كل المواقع» لعرض النتائج مرتبة لكل مصدر على حدة، أو اختر مصدراً لفتحه مباشرة.",
            style = MaterialTheme.typography.bodyLarge,
            color = SlateSecondary,
          )
        }

        TvActionButton(
          label = "رجوع",
          onClick = onBackHome,
          testTag = "search_back_home_button",
          leadingIcon = {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "العودة للرئيسية",
              tint = IvoryPrimary,
              modifier = Modifier.size(18.dp),
            )
          },
        )
      }

      // Single Query Input + Search All Action
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = uiState.searchQuery,
          onValueChange = onQueryChange,
          modifier =
            Modifier
              .weight(1f)
              .focusRequester(queryInputFocus)
              .testTag("search_query_input"),
          singleLine = true,
          label = { Text("اكتب اسم الفيلم أو المسلسل") },
          placeholder = { Text("مثال: The Odyssey أو اسم عربي") },
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.Search,
              contentDescription = "أيقونة البحث",
              tint = CinemaGold,
            )
          },
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { onSearchAllSources() }),
          shape = RoundedCornerShape(14.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = CarbonSurface,
              unfocusedContainerColor = CarbonSurface,
              focusedBorderColor = CinemaGold,
              unfocusedBorderColor = HairlineBorder,
              focusedTextColor = IvoryPrimary,
              unfocusedTextColor = IvoryPrimary,
              cursorColor = CinemaGold,
              focusedLabelColor = CinemaGold,
              unfocusedLabelColor = SlateSecondary,
            ),
        )

        TvActionButton(
          label = if (uiState.isSearchingAllSources) "جاري البحث..." else "بحث في كل المواقع",
          onClick = onSearchAllSources,
          testTag = "search_all_sources_button",
          isPrimary = true,
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.Search,
              contentDescription = "بحث في كل المواقع",
              tint = ObsidianBg,
              modifier = Modifier.size(18.dp),
            )
          },
        )

        if (uiState.searchQuery.isNotEmpty()) {
          TvActionButton(
            label = "مسح",
            onClick = { onQueryChange("") },
            testTag = "search_clear_query_button",
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Clear,
                contentDescription = "مسح النص",
                tint = IvoryPrimary,
                modifier = Modifier.size(18.dp),
              )
            },
          )
        }
      }

      // Grouped Results Ordered by Source (when Search All has been triggered)
      if (uiState.searchGroups.isNotEmpty()) {
        Text(
          text = "النتائج مرتبة حسب المصادر (${uiState.searchGroups.size}):",
          style = MaterialTheme.typography.titleLarge,
          color = IvoryPrimary,
        )

        Column(
          modifier = Modifier.fillMaxWidth().testTag("search_grouped_results_list"),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          uiState.searchGroups.forEach { group ->
            SourceSearchGroupCard(
              group = group,
              onOpenResult = onOpenResultItem,
              onOpenSourceInBrowser = { onSelectSourceSearch(group.source.id) },
              onConfigureSource = { onConfigureSource(group.source.id) },
            )
          }
        }
      }

      // Quick Direct Source Launch Grid (all 4 sources)
      Text(
        text = "أو افتح البحث داخل مصدر محدد مباشرة:",
        style = MaterialTheme.typography.titleLarge,
        color = IvoryPrimary,
      )

      val columns = if (isCompact) 1 else 2
      val rows = uiState.sources.chunked(columns)
      Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        rows.forEach { pair ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            pair.forEach { source ->
              val hasTemplate =
                source.searchTemplateUrl.contains(SearchUrlBuilder.QUERY_PLACEHOLDER) &&
                  DomainMatcher.isValidHttpOrHttpsUrl(
                    source.searchTemplateUrl.replace(SearchUrlBuilder.QUERY_PLACEHOLDER, "test")
                  )
              val hasHomepage = DomainMatcher.isValidHttpOrHttpsUrl(source.homepageUrl)

              TvFocusCard(
                onClick = { onSelectSourceSearch(source.id) },
                testTag = "search_source_button_${source.id.stableId}",
                focusRequester = sourceFocusRequesters[source.id],
                modifier = Modifier.weight(1f).height(126.dp),
                contentPadding = PaddingValues(16.dp),
              ) { isFocused ->
                Column(
                  modifier = Modifier.fillMaxSize(),
                  verticalArrangement = Arrangement.SpaceBetween,
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "بحث في ${source.displayNameAr}",
                      style = MaterialTheme.typography.titleLarge,
                      color = if (isFocused) CinemaGold else IvoryPrimary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    TvBadge(
                      text =
                        when {
                          hasTemplate -> "قالب بحث مهيأ"
                          hasHomepage -> "فتح الرئيسية + إبقاء النص"
                          else -> "يتطلب ضبط الرابط"
                        },
                      containerColor = if (hasTemplate) EmeraldSurface else CarbonElevated,
                      contentColor = if (hasTemplate) EmeraldAccent else CinemaGold,
                    )
                  }

                  Text(
                    text =
                      when {
                        hasTemplate -> "يفتح صفحة البحث الرسمية داخل نفس المتصفح."
                        hasHomepage -> "يفتح الصفحة الرئيسية مع إبقاء عبارة البحث ظاهرة للكتابة اليدوية."
                        else -> "أضف رابط الصفحة الرئيسية أو قالب البحث من الإعدادات."
                      },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceSearchGroupCard(
  group: SourceSearchGroup,
  onOpenResult: (SearchResultItem) -> Unit,
  onOpenSourceInBrowser: () -> Unit,
  onConfigureSource: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = CarbonSurface,
    border = BorderStroke(1.dp, HairlineBorder),
    modifier = Modifier.fillMaxWidth().testTag("search_group_${group.source.id.stableId}"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = group.source.displayNameAr,
            style = MaterialTheme.typography.titleLarge,
            color = CinemaGold,
          )
          when (group.status) {
            SourceSearchStatus.LOADING -> {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = CinemaGold,
                strokeWidth = 2.dp,
              )
              TvBadge("جاري البحث...", CarbonElevated, InfoCyan)
            }
            SourceSearchStatus.RESULTS_FOUND -> {
              TvBadge("${group.results.size} نتيجة", EmeraldSurface, EmeraldAccent)
            }
            SourceSearchStatus.NO_RESULTS -> {
              TvBadge("لا توجد نتائج ثابتة", CarbonElevated, SlateSecondary)
            }
            SourceSearchStatus.NO_TEMPLATE -> {
              TvBadge("قالب البحث غير مهيأ", CarbonElevated, CinemaGold)
            }
            SourceSearchStatus.ERROR_OR_CHALLENGE -> {
              TvBadge("يتطلب فتح المتصفح", CoralSurface, CoralError)
            }
            SourceSearchStatus.IDLE -> Unit
          }
        }
      }

      if (group.statusDetail.isNotBlank() && group.status != SourceSearchStatus.RESULTS_FOUND) {
        Text(
          text = group.statusDetail,
          style = MaterialTheme.typography.bodyMedium,
          color = SlateSecondary,
        )
      }

      if (group.results.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          group.results.forEachIndexed { idx, item ->
            TvFocusCard(
              onClick = { onOpenResult(item) },
              testTag = "search_result_${group.source.id.stableId}_$idx",
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) { isFocused ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isFocused) CinemaGold else IvoryPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = DomainMatcher.extractHost(item.url),
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Icon(
                  imageVector = Icons.Filled.PlayArrow,
                  contentDescription = "فتح النتيجة",
                  tint = if (isFocused) CinemaGold else SlateSecondary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TvActionButton(
          label = "فتح ${group.source.displayNameAr} في المتصفح",
          onClick = onOpenSourceInBrowser,
          testTag = "search_group_open_${group.source.id.stableId}",
        )
        if (group.status == SourceSearchStatus.NO_TEMPLATE) {
          TvActionButton(
            label = "ضبط قالب البحث",
            onClick = onConfigureSource,
            testTag = "search_group_config_${group.source.id.stableId}",
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "ضبط قالب البحث",
                tint = IvoryPrimary,
                modifier = Modifier.size(16.dp),
              )
            },
          )
        }
      }
    }
  }
}
