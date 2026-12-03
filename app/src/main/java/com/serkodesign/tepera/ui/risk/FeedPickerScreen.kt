package com.serkodesign.tepera.ui.risk

import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.serkodesign.tepera.R
import com.serkodesign.tepera.BuildConfig
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.data.repository.InstalledAppInfo
import com.serkodesign.tepera.ui.settings.AppIcon
import com.serkodesign.tepera.ui.theme.GlassRow
import com.serkodesign.tepera.ui.theme.GlassScreenHeader
import com.serkodesign.tepera.ui.theme.GlassSectionHeader
import com.serkodesign.tepera.ui.theme.M3ListDivider
import com.serkodesign.tepera.ui.theme.M3ListGroup
import com.serkodesign.tepera.ui.theme.M3ListItem
import com.serkodesign.tepera.ui.theme.TeperaIcons
import com.serkodesign.tepera.ui.theme.TeperaSymbols
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaHint
import com.serkodesign.tepera.ui.theme.TeperaLoadingIndicator
import com.serkodesign.tepera.ui.theme.TeperaSearchField
import com.serkodesign.tepera.ui.theme.teperaSwitchColors

/**
 * v3.0 MVP, Етап 3 («Вибір стрічок»): людина сама підтверджує, які застосунки враховуються. Підказки (вечірні
 * застосунки) лише піднімають рядки вгору й нічого не вмикають.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun FeedPickerScreen(
    onBack: () -> Unit,
    onDone: (() -> Unit)? = null,
    onOpenOpening: (() -> Unit)? = null,
    onOpenBerserk: (() -> Unit)? = null
) {
    val app = LocalContext.current.applicationContext as TeperaApp
    val viewModel: FeedPickerViewModel = viewModel(factory = FeedPickerViewModel.Factory(app))
    val state by viewModel.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    val searchActive = searchFocused || query.isNotEmpty()
    // Лише в онбордингу (є onDone): підказані застосунки вже відмічені, коли їх пораховано.
    if (onDone != null) LaunchedEffect(state.loading, state.suggested) { viewModel.preselectSuggestedOnce() }
    // Рядки під липким пошуком — джерела його розмиття.
    val searchHaze = remember { HazeState() }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (!searchActive) GlassScreenHeader(title = stringResource(R.string.v3_feed_title), onBack = onBack)
            when {
                state.loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { TeperaLoadingIndicator() }
                state.apps.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.v3_feed_empty), style = MaterialTheme.typography.bodyMedium)
                }
                else -> {
                    val needle = query.trim()
                    val visible = state.apps.filter { needle.isEmpty() || it.label.contains(needle, ignoreCase = true) }
                    // Обрані на момент відкриття — першими (порядок не стрибає, коли перемикаєш), далі підказки й решта.
                    val (selected, rest) = visible.partition { it.packageName in state.initialFeed }
                    val (suggested, others) = rest.partition { it.packageName in state.suggested }
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Лише в Налаштуваннях (не в онбордингу): що відбувається, коли відкриваєш стрічку.
                        if (!searchActive && onDone == null && BuildConfig.V3_MVP) {
                            // Два підменю замість довгого списку перемикачів: що відбувається при відкритті стрічки і Берсерк-режим.
                            item {
                                M3ListGroup {
                                    M3ListItem(
                                        title = stringResource(R.string.settings_feed_opening_menu),
                                        supporting = stringResource(R.string.settings_feed_opening_menu_hint),
                                        icon = TeperaIcons.OpenFeed,
                                        onClick = onOpenOpening
                                    )
                                    if (com.serkodesign.tepera.util.GateAccessibility.isAvailable) {
                                        M3ListDivider()
                                        M3ListItem(
                                            title = stringResource(R.string.berserk_title),
                                            icon = TeperaSymbols.Timer,
                                            onClick = onOpenBerserk
                                        )
                                    }
                                }
                            }
                        }
                        if (!searchActive) {
                            item { TeperaHint(stringResource(R.string.v3_feed_hint), Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) }
                        }
                        // Пошук і список застосунків — нижче налаштувань; у списку, щоб прокручувались разом.
                        stickyHeader(key = "search") {
                            TeperaSearchField(
                                query = query,
                                onQueryChange = { query = it },
                                placeholder = stringResource(R.string.search_apps_placeholder),
                                modifier = Modifier.padding(vertical = 8.dp),
                                active = searchActive,
                                onFocusChange = { searchFocused = it },
                                hazeState = searchHaze
                            )
                        }
                        if (selected.isNotEmpty()) {
                            item { Box(Modifier.hazeSource(searchHaze)) { GlassSectionHeader(stringResource(R.string.v3_feed_section_selected)) } }
                            items(selected, key = { "sel_" + it.packageName }) { Box(Modifier.hazeSource(searchHaze)) { FeedRow(it, it.packageName in state.feed) { viewModel.toggle(it) } } }
                        }
                        if (suggested.isNotEmpty()) {
                            item { Box(Modifier.hazeSource(searchHaze)) { GlassSectionHeader(stringResource(R.string.v3_feed_section_suggested)) } }
                            items(suggested, key = { "s_" + it.packageName }) { Box(Modifier.hazeSource(searchHaze)) { FeedRow(it, it.packageName in state.feed) { viewModel.toggle(it) } } }
                        }
                        if (others.isNotEmpty()) {
                            item { Box(Modifier.hazeSource(searchHaze)) { GlassSectionHeader(stringResource(R.string.v3_feed_section_all)) } }
                            items(others, key = { it.packageName }) { Box(Modifier.hazeSource(searchHaze)) { FeedRow(it, it.packageName in state.feed) { viewModel.toggle(it) } } }
                        }
                    }
                }
            }
            if (onDone != null) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (state.feed.isNotEmpty()) {
                        Text(
                            pluralStringResource(R.plurals.v3_feeds_selected_count, state.feed.size, state.feed.size),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                    // Без жодного обраного «Далі» вела б на Головну з карткою «Обери застосунки» — людина б вважала, що все готово.
                    TeperaButton(
                        text = stringResource(R.string.v3_feeds_continue),
                        onClick = onDone,
                        enabled = state.feed.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    TeperaButton(
                        text = stringResource(R.string.v3_feeds_none),
                        onClick = onDone,
                        type = TeperaButtonType.Tertiary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun FeedRow(app: InstalledAppInfo, selected: Boolean, onToggle: () -> Unit) {
    GlassRow(
        label = app.label,
        leading = { AppIcon(app) },
        trailing = { Switch(checked = selected, onCheckedChange = { onToggle() }, colors = teperaSwitchColors()) }
    )
}
