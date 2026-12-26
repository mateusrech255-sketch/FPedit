package br.com.fpagency.fpedit.feature.legal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import kotlinx.coroutines.launch

@Composable
fun LegalScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialSection: LegalSection = LegalSection.PRIVACY_POLICY
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var selectedSectionKey by rememberSaveable(initialSection.key) {
        mutableStateOf(initialSection.key)
    }
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var collapsedClauseIds by remember { mutableStateOf(emptySet<String>()) }

    val selectedSection = remember(selectedSectionKey) {
        LegalSection.fromKey(selectedSectionKey)
    }
    val document = remember(selectedSection) {
        LegalContentRepository.getDocument(selectedSection)
    }

    val filteredClauses = remember(document, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            document.clauses
        } else {
            document.clauses.filter { clause ->
                clause.title.contains(trimmed, ignoreCase = true) ||
                    clause.shortTopic.contains(trimmed, ignoreCase = true) ||
                    clause.paragraphs.any { it.contains(trimmed, ignoreCase = true) } ||
                    clause.bullets.any { it.contains(trimmed, ignoreCase = true) }
            }
        }
    }

    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    fun switchSection(targetSection: LegalSection) {
        if (selectedSectionKey != targetSection.key) {
            selectedSectionKey = targetSection.key
            coroutineScope.launch {
                listState.scrollToItem(0)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LegalBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth()
                ) {
                    LegalTopBar(
                        isSearchActive = isSearchActive,
                        onBackClick = onNavigateBack,
                        onToggleSearchClick = {
                            isSearchActive = !isSearchActive
                            if (!isSearchActive) {
                                searchQuery = ""
                            }
                        },
                        onCopyDocumentClick = {
                            copyDocumentToClipboard(context, document)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    "${document.section.fullTitle} copiado para a área de transferência."
                                )
                            }
                        }
                    )

                    LegalSectionTabs(
                        selectedSection = selectedSection,
                        onSelectSection = ::switchSection
                    )

                    AnimatedVisibility(
                        visible = isSearchActive,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            LegalSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                onClearQuery = { searchQuery = "" }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 4.dp,
                    bottom = navBarBottomPadding + 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            item(key = "hero_${selectedSection.key}") {
                LegalHeroBannerCard(document = document)
            }

            if (searchQuery.isBlank() && filteredClauses.isNotEmpty()) {
                item(key = "topics_${selectedSection.key}") {
                    LegalQuickTopicsRow(
                        clauses = filteredClauses,
                        onTopicClick = { index, clause ->
                            collapsedClauseIds -= clause.id
                            coroutineScope.launch {
                                listState.animateScrollToItem(index + 2)
                            }
                        }
                    )
                }
            }

            if (filteredClauses.isEmpty()) {
                item(key = "empty_search") {
                    LegalEmptySearchCard(
                        query = searchQuery.trim(),
                        onClearSearch = { searchQuery = "" }
                    )
                }
            } else {
                items(
                    items = filteredClauses,
                    key = { clause -> clause.id }
                ) { clause ->
                    val isExpanded = searchQuery.isNotBlank() || !collapsedClauseIds.contains(clause.id)
                    LegalClauseCard(
                        clause = clause,
                        isExpanded = isExpanded,
                        onToggleExpand = {
                            collapsedClauseIds = if (collapsedClauseIds.contains(clause.id)) {
                                collapsedClauseIds - clause.id
                            } else {
                                collapsedClauseIds + clause.id
                            }
                        }
                    )
                }
            }

            item(key = "footer_${selectedSection.key}") {
                LegalInstitutionalFooter(
                    currentSection = selectedSection,
                    onSelectSection = ::switchSection,
                    onOpenOfficialPortal = {
                        val opened = openOfficialSite(context)
                        if (!opened) {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    "Portal oficial: ${LegalContentRepository.OFFICIAL_SITE_URL}"
                                )
                            }
                        }
                    }
                )
            }
            }
        }
    }
}

private fun copyDocumentToClipboard(
    context: Context,
    document: LegalDocument
) {
    val formattedText = buildString {
        appendLine("FPedit — ${document.section.fullTitle}")
        appendLine(document.lastUpdated)
        appendLine()
        appendLine(document.summary)
        appendLine()
        document.clauses.forEach { clause ->
            appendLine("${clause.number}. ${clause.title}")
            clause.paragraphs.forEach { paragraph ->
                appendLine(paragraph)
            }
            clause.bullets.forEach { bullet ->
                appendLine("• $bullet")
            }
            appendLine()
        }
        appendLine("${LegalContentRepository.CONTROLLER_NAME} (${LegalContentRepository.OFFICIAL_SITE_URL})")
    }

    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(
        ClipData.newPlainText(document.section.fullTitle, formattedText)
    )
}

private fun openOfficialSite(context: Context): Boolean {
    val uri = LegalContentRepository.OFFICIAL_SITE_URL.toUri()
    return runCatching {
        val toolbarColor = "#0A0B0E".toColorInt()
        val colorScheme = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(toolbarColor)
            .setNavigationBarColor(toolbarColor)
            .build()

        val customTabsIntent = CustomTabsIntent.Builder()
            .setDefaultColorSchemeParams(colorScheme)
            .setShowTitle(true)
            .build()

        customTabsIntent.launchUrl(context, uri)
        true
    }.getOrElse {
        runCatching {
            val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallbackIntent)
            true
        }.getOrDefault(false)
    }
}

@Preview(name = "Política de Privacidade")
@Composable
private fun LegalPrivacyPreview() {
    FPeditTheme(darkTheme = true, dynamicColor = false) {
        LegalScreen(
            initialSection = LegalSection.PRIVACY_POLICY,
            onNavigateBack = {}
        )
    }
}

@Preview(name = "Termos de Serviço")
@Composable
private fun LegalTermsPreview() {
    FPeditTheme(darkTheme = true, dynamicColor = false) {
        LegalScreen(
            initialSection = LegalSection.TERMS_OF_SERVICE,
            onNavigateBack = {}
        )
    }
}

@Preview(name = "Aviso Legal")
@Composable
private fun LegalNoticePreview() {
    FPeditTheme(darkTheme = true, dynamicColor = false) {
        LegalScreen(
            initialSection = LegalSection.LEGAL_NOTICE,
            onNavigateBack = {}
        )
    }
}
