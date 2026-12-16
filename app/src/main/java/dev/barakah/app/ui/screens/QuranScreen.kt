package dev.barakah.app.ui.screens

import dev.barakah.app.data.UiStrings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.barakah.app.data.MushafPage
import dev.barakah.app.data.QuranData
import dev.barakah.app.data.ReligiousTextLanguages
import dev.barakah.app.data.UiLanguages
import dev.barakah.app.R
import dev.barakah.app.util.PrayerCalculator
import dev.barakah.app.data.Surah
import dev.barakah.app.ui.BarakahViewModel
import dev.barakah.app.ui.currentWindowWidth
import dev.barakah.app.ui.theme.quranFontFamilyFor
import dev.barakah.app.ui.theme.quranLineHeightFor
import dev.barakah.app.util.localize
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

private data class TafseerDialogState(
    val surahId: Int,
    val verse: dev.barakah.app.data.Verse,
    val text: String,
    val usedEnglishFallback: Boolean,
    val language: String
)

@OptIn(ExperimentalAnimationApi::class, ExperimentalFoundationApi::class)
@Composable
fun QuranScreen(
    viewModel: BarakahViewModel,
    modifier: Modifier = Modifier
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showReaderSettings by rememberSaveable { mutableStateOf(false) }
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    
    // Filters: 0 -> All Surahs, 1 -> Bookmarks Only
    var activeFilterTab by rememberSaveable { mutableStateOf(0) }
    
    // In Detail Reading view target. Only the id is kept across a configuration change; the surah
    // itself is looked up from it again, so rotating brings the reader back instead of dropping the
    // user at the catalogue.
    var selectedSurahId by rememberSaveable { mutableStateOf<Int?>(null) }
    val selectedSurahForReading: Surah? = selectedSurahId?.let { QuranData.getSurahById(it) }
    
    // Dialog for individual verse Tafseer
    var showVerseTafseerDialog by remember { mutableStateOf<TafseerDialogState?>(null) }
    val quranFullscreen by viewModel.quranFullscreen.collectAsStateWithLifecycle()

    BackHandler(enabled = quranFullscreen || selectedSurahForReading != null) {
        if (quranFullscreen) {
            viewModel.setQuranFullscreen(false)
        } else {
            selectedSurahId = null
        }
    }

    // Resume state
    val lastReadingState by viewModel.lastReadingState.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    
    // Fonts collected directly from centralized viewModel
    val arabicFontSize by viewModel.arabicFontSize.collectAsStateWithLifecycle()
    val englishFontSize by viewModel.englishFontSize.collectAsStateWithLifecycle()
    val quranFont by viewModel.quranFont.collectAsStateWithLifecycle()
    val quranShowArabic by viewModel.quranShowArabic.collectAsStateWithLifecycle()
    val quranPageMode by viewModel.quranPageMode.collectAsStateWithLifecycle()
    // Only Quran text uses the selected face; the surrounding UI keeps the system font.
    val quranFontFamily = quranFontFamilyFor(quranFont)
    val quranLineHeight = quranLineHeightFor(quranFont)
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    val isAr = appLanguage == "ar"
    val quranTranslationLanguage by viewModel.quranTranslationLanguage.collectAsStateWithLifecycle()
    val tafsirLanguage by viewModel.tafsirLanguage.collectAsStateWithLifecycle()
    val useWesternNumbersInArabic by viewModel.useWesternNumbersInArabic.collectAsStateWithLifecycle()

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    
    val allSurahs by QuranData.surahsFlow.collectAsStateWithLifecycle()

    // Long-pressing a verse opens its tafseer, which is read from a bundled asset.
    val scope = rememberCoroutineScope()

    // Filter surahs list
    val filteredSurahs = remember(searchQuery, activeFilterTab, bookmarks, allSurahs) {
        allSurahs.filter { surah ->
            val matchesQuery = surahNameMatches(surah.name, searchQuery) ||
                    surah.translation.contains(searchQuery, ignoreCase = true) ||
                    surah.arabic.contains(searchQuery) ||
                    surah.id.toString() == searchQuery
            val matchesFilter = if (activeFilterTab == 1) {
                bookmarks.any { b -> b.surahId == surah.id }
            } else {
                true
            }
            matchesQuery && matchesFilter
        }
    }

    val twoPane = currentWindowWidth().showsTwoPanes
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    // The catalogue. wideHeader is true only when this pane is wide itself, which is the case on a
    // landscape phone and never in the side pane of a tablet.
    val catalogPane: @Composable (Modifier, Boolean) -> Unit = { paneModifier, wideHeader ->

        // A short window — landscape phone, split screen, a resized free-form window — cannot afford
        // the full hero header: it is ~260dp, which left the surah list a few dozen dp and made the
        // pane look empty next to a reader pane asking you to pick a surah. Collapse it to one line
        // and give the list the space instead.
        val denseHeader = wideHeader || configuration.screenHeightDp < 560

        val lastReadBanner: @Composable () -> Unit = {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        lastReadingState?.let {
                            selectedSurahId = it.surahId
                        } ?: run {
                            selectedSurahId = 1
                        }
                    }
                    .testTag("last_read_banner"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Outlined.Book,
                            contentDescription = if (isAr) "أيقونة آخر قراءة" else UiStrings.of("Last read icon"),
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (isAr) "آخر ما قرأت / متابعة" else UiStrings.of("LAST READ / RESUME"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = lastReadingState?.let { 
                                    val s = QuranData.getSurahById(it.surahId)
                                    val surahName = if (isAr) s?.arabic else s?.name
                                    val ayahLabel = if (isAr) "آية" else UiStrings.of("Ayah")
                                    val ayahNum = it.ayahNumber.toString()
                                    "$surahName - $ayahLabel $ayahNum".localize(isAr, useWesternNumbersInArabic)
                                } ?: (if (isAr) "سورة الفاتحة" else UiStrings.of("Surah Al-Fatihah")),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = if (isAr) "متابعة القراءة" else UiStrings.of("Resume reading"),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

            // MAIN QURAN CATALOG LIST
            Column(
                modifier = paneModifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // 1. TOP HEADER BANNER
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                )
                            )
                        )
                        .padding(
                            // The Scaffold content already starts below the status bar; the window inset
                            // was a second one and left an extra status bar of empty header.
                            top = if (denseHeader) 8.dp else 24.dp,
                            start = if (denseHeader) 16.dp else 24.dp,
                            end = if (denseHeader) 16.dp else 24.dp,
                            bottom = if (denseHeader) 8.dp else 24.dp
                        )
                ) {
                    if (denseHeader) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isAr) "القرآن الكريم" else UiStrings.of("The Holy Quran"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            IconButton(onClick = { showReaderSettings = true }) {
                                Icon(Icons.Default.Settings, contentDescription = if (isAr) "إعدادات القرآن" else UiStrings.of("Quran settings"), tint = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                    } else {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (isAr) "القرآن الكريم" else UiStrings.of("The Holy Quran"),
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { showReaderSettings = true }) {
                                    Icon(Icons.Default.Settings, contentDescription = if (isAr) "إعدادات القرآن" else UiStrings.of("Quran settings"), tint = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                            Text(
                                text = if (isAr) "اقرأ وتدبر واجمع عظيم الأجور والبركات" else UiStrings.of("Read, reflect, and gather countless blessings"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            lastReadBanner()
                        }
                    }
                }

                // 2. SEARCH BAR & TAB TOGGLE FLAGS
                if (wideHeader) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { 
                                Text(
                                    text = if (isAr) "ابحث عن السور..." else UiStrings.of("Search Surah..."),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                ) 
                            },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = if (isAr) "بحث" else UiStrings.of("Search icon")) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = if (isAr) "مسح البحث" else UiStrings.of("Clear search"))
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(0.5f)
                                .heightIn(min = 52.dp)
                                .testTag("quran_search_bar"),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            )
                        )

                        // Custom Tab Toggle
                        Row(
                            modifier = Modifier
                                .weight(0.5f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .padding(2.dp)
                        ) {
                            val items = listOf(
                                if (isAr) "كل السور" else UiStrings.of("All Surahs"),
                                if (isAr) "المحفوظات (${bookmarks.size})" else UiStrings.format("Bookmarks (%s)", bookmarks.size)
                            )
                            items.forEachIndexed { index, title ->
                                val selected = activeFilterTab == index
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                        .clickable { activeFilterTab = index }
                                        .padding(vertical = 4.dp)
                                        .testTag("quran_filter_tab_$index"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { 
                                Text(
                                    text = if (isAr) "ابحث عن اسم السورة..." else UiStrings.of("Search Surah name, number, meaning..."),
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                ) 
                            },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = if (isAr) "بحث" else UiStrings.of("Search icon")) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = if (isAr) "مسح البحث" else UiStrings.of("Clear search"))
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("quran_search_bar"),
                            shape = RoundedCornerShape(16.dp),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Custom Tab Toggle (All Surahs vs Bookmarked Surahs)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .padding(4.dp)
                        ) {
                            val items = listOf(
                                if (isAr) "كل السور" else UiStrings.of("All Surahs"),
                                if (isAr) "المحفوظات (${bookmarks.size})" else UiStrings.format("Bookmarks (%s)", bookmarks.size)
                            )
                            items.forEachIndexed { index, title ->
                                val selected = activeFilterTab == index
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                        .clickable { activeFilterTab = index }
                                        .padding(vertical = 10.dp)
                                        .testTag("quran_filter_tab_$index"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    state = listState
                ) {
                    if (wideHeader) {
                        item {
                            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                lastReadBanner()
                            }
                        }
                    }
                    items(filteredSurahs, key = { surah -> surah.id }) { surah ->
                        val isBookmarked = bookmarks.any { b -> b.surahId == surah.id }
                        
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedSurahId = surah.id
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("surah_item_${surah.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                             ) {
                                // Surah Number index
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .drawBehindSquareOrnament(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = surah.id.toString().localize(isAr, useWesternNumbersInArabic),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(
                                        text = if (isAr) surah.arabic else surah.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val typeTranslated = if (surah.type == "Meccan") {
                                            if (isAr) "مكية" else UiStrings.of("Meccan")
                                        } else {
                                            if (isAr) "مدنية" else UiStrings.of("Medinan")
                                        }
                                        val versesCountStr = surah.versesCount.toString().localize(isAr, useWesternNumbersInArabic)
                                        Text(
                                            text = "$typeTranslated • $versesCountStr ${if (isAr) "آية" else UiStrings.of("Verses")}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!isAr) {
                                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 12.dp)) {
                                        Text(
                                            text = surah.arabic,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontFamily = quranFontFamily,
                                            // Amiri's line box is ~2.45em, so titleLarge's own 26sp would clip it
                                            lineHeight = (MaterialTheme.typography.titleLarge.fontSize.value * quranLineHeight).sp
                                        )
                                        Text(
                                            text = surah.translation,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.End
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { viewModel.toggleBookmark(surah) },
                                    modifier = Modifier.testTag("bookmark_toggle_${surah.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                        contentDescription = if (isAr) {
                                            if (isBookmarked) "إزالة الإشارة المرجعية" else "إضافة إشارة مرجعية"
                                        } else {
                                            if (isBookmarked) UiStrings.of("Remove bookmark") else UiStrings.of("Add bookmark")
                                        },
                                        tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
    }

    // The reader. On a phone it replaces the catalogue; on a wide window it sits beside it.
    val readerPane: @Composable (Modifier, Surah) -> Unit = { paneModifier, currentSurah ->
            // DETAIL ACTIVE READING VIEW
            val context = androidx.compose.ui.platform.LocalContext.current
            var surahWithVerses by remember(currentSurah.id) { mutableStateOf(currentSurah) }
            var surahPages by remember(currentSurah.id) { mutableStateOf<List<MushafPage>>(emptyList()) }
            var translationFallback by remember(currentSurah.id, quranTranslationLanguage) {
                mutableStateOf(false)
            }

            LaunchedEffect(currentSurah.id, quranTranslationLanguage) {
                val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val loaded = QuranData.loadVersesForSurah(context, currentSurah.id, quranTranslationLanguage)
                    loaded to QuranData.loadPagesForSurah(context, currentSurah.id, loaded.verses)
                }
                surahWithVerses = currentSurah.copy(versesList = result.first.verses)
                surahPages = result.second
                translationFallback = result.first.usedEnglishFallback
            }
            
            val surah = surahWithVerses
            val isBookmarked = bookmarks.any { b -> b.surahId == surah.id }
            val readerListState = androidx.compose.runtime.key(surah.id) { androidx.compose.foundation.lazy.rememberLazyListState() }

            LaunchedEffect(surah.id, surah.versesList.isNotEmpty()) {
                if (surah.versesList.isNotEmpty()) {
                    val lastRead = lastReadingState
                    if (lastRead != null && lastRead.surahId == surah.id) {
                        val targetIndex = if (surah.id != 9) {
                            lastRead.ayahNumber
                        } else {
                            lastRead.ayahNumber - 1
                        }
                        if (targetIndex >= 0 && targetIndex < surah.versesList.size + (if (surah.id != 9) 1 else 0)) {
                            readerListState.scrollToItem(targetIndex)
                        }
                    }
                }
            }

            Column(
                modifier = paneModifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!quranFullscreen) {
                // 1. TOP HEADER Reading Actions
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                top = 8.dp,
                                bottom = 4.dp,
                                start = 8.dp,
                                end = 8.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!twoPane) {
                            IconButton(
                                onClick = { selectedSurahId = null },
                                modifier = Modifier.testTag("back_to_catalog")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isAr) "رجوع" else UiStrings.of("Back"))
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (isAr) surah.arabic else surah.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(onClick = { viewModel.toggleBookmark(surah) }) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (isAr) {
                                    if (isBookmarked) "إزالة الإشارة المرجعية للسورة" else "حفظ إشارة مرجعية للسورة"
                                } else {
                                    if (isBookmarked) UiStrings.of("Remove surah bookmark") else UiStrings.of("Bookmark surah")
                                },
                                tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (quranPageMode) {
                            IconButton(
                                onClick = { viewModel.setQuranFullscreen(true) },
                                modifier = Modifier.testTag("mushaf_fullscreen_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fullscreen,
                                    contentDescription = if (isAr) "وضع ملء الشاشة" else UiStrings.of("Full screen")
                                )
                            }
                        }
                    }
                }

                // Reader layout toggle: vertical verse cards or horizontal Madani mushaf pages.
                ReaderModeToggle(
                    pageMode = quranPageMode,
                    isAr = isAr,
                    onSelect = viewModel::setQuranPageMode
                )
                }

                if (translationFallback && !quranFullscreen) {
                    Text(
                        text = if (isAr) {
                            "الترجمة غير متوفرة بهذه اللغة. يتم عرض الإنجليزية."
                        } else {
                            UiStrings.format("Translation not available in %s. Showing English.", ReligiousTextLanguages.name(quranTranslationLanguage, false))
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }

                if (quranPageMode) {
                    if (surahPages.isNotEmpty()) {
                        key(surah.id) {
                            MushafPager(
                                surah = surah,
                                pages = surahPages,
                                lastReadAyah = lastReadingState
                                    ?.takeIf { it.surahId == surah.id }
                                    ?.ayahNumber,
                                quranFontFamily = quranFontFamily,
                                quranLineHeight = quranLineHeight,
                                isAr = isAr,
                                useWesternNumbersInArabic = useWesternNumbersInArabic,
                                // Page view shows one language at a time: selected translation, or Arabic.
                                showArabic = quranTranslationLanguage.isEmpty(),
                                translationLanguage = quranTranslationLanguage,
                                fullscreen = quranFullscreen,
                                onToggleFullscreen = {
                                    viewModel.setQuranFullscreen(false)
                                },
                                onPageSettled = { page ->
                                    page.verses.firstOrNull()?.let { verse ->
                                        viewModel.saveLastReading(surah.id, verse.index, surah.arabic)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        }
                    }
                } else {
                // 3. VERSES LIST READER
                if (quranTranslationLanguage.isNotEmpty()) {
                    val translationSource = ReligiousTextLanguages
                        .byTag(quranTranslationLanguage)
                        ?.quranEdition
                    if (translationSource != null) {
                        Text(
                            text = translationSource,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 840.dp),
                    contentPadding = PaddingValues(16.dp),
                    state = readerListState
                ) {
                    if (surah.id != 1 && surah.id != 9) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontSize = (arabicFontSize + 2).sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        fontFamily = quranFontFamily,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                )
                                val bismillahTranslation = if (quranTranslationLanguage.isNotEmpty()) {
                                    QuranData.loadVersesForSurah(context, 1, quranTranslationLanguage)
                                        .verses.firstOrNull { it.index == 1 }?.english
                                } else null
                                if (bismillahTranslation != null && quranTranslationLanguage.isNotEmpty()) {
                                    Text(
                                        text = bismillahTranslation,
                                        fontSize = englishFontSize.sp,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    }

                    items(surah.versesList, key = { verse -> verse.index }) { verse ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                                .combinedClickable(
                                    onClick = {
                                        viewModel.saveLastReading(surah.id, verse.index, surah.arabic)
                                    },
                                    onLongClick = {
                                        viewModel.triggerVibration(40)
                                        // Reading the tafseer touches a bundled asset, so the dialog is
                                        // opened from a coroutine that hops off the main thread.
                                        scope.launch {
                                            val result = QuranData.loadTafsir(
                                                context,
                                                surah.id,
                                                verse.index,
                                                tafsirLanguage
                                            )
                                            showVerseTafseerDialog = TafseerDialogState(
                                                surahId = surah.id,
                                                verse = verse,
                                                text = result.text,
                                                usedEnglishFallback = result.usedEnglishFallback,
                                                language = tafsirLanguage
                                            )
                                        }
                                    }
                                )
                                .testTag("verse_block_${verse.index}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = verse.index.toString().localize(isAr, useWesternNumbersInArabic),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 12.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            if (quranShowArabic) Text(
                                text = verse.arabic,
                                style = androidx.compose.ui.text.TextStyle(
                                    fontSize = arabicFontSize.sp,
                                    fontFamily = quranFontFamily,
                                    textDirection = TextDirection.Rtl,
                                    lineHeight = (arabicFontSize * quranLineHeight).sp,
                                    textAlign = TextAlign.Right
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            )

                            if (quranTranslationLanguage.isNotEmpty()) {
                                val translationRtl = UiLanguages.isRtl(quranTranslationLanguage)
                                Text(
                                    text = verse.english,
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontSize = englishFontSize.sp,
                                        fontFamily = FontFamily.SansSerif,
                                        lineHeight = (englishFontSize * 1.35).sp,
                                        textDirection = if (translationRtl) TextDirection.Rtl else TextDirection.Ltr,
                                        textAlign = if (translationRtl) TextAlign.Right else TextAlign.Left
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
                }
            }
    }

    if (twoPane && !quranFullscreen) {
        Row(modifier = modifier.fillMaxSize()) {
            catalogPane(
                Modifier
                    .width(360.dp)
                    .fillMaxHeight(),
                false
            )
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val reading = selectedSurahForReading
            if (reading == null) {
                ReaderPlaceholder(
                    isAr = isAr,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            } else {
                readerPane(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    reading
                )
            }
        }
    } else {
        AnimatedContent(
            targetState = selectedSurahForReading,
            transitionSpec = {
                if (targetState != null) {
                    // Opening reading view
                    (slideInHorizontally { width -> width } + fadeIn(animationSpec = tween(400))).togetherWith(
                        slideOutHorizontally { width -> -width / 4 } + fadeOut(animationSpec = tween(400))
                    )
                } else {
                    // Closing reading view
                    (slideInHorizontally { width -> -width / 4 } + fadeIn(animationSpec = tween(400))).togetherWith(
                        slideOutHorizontally { width -> width } + fadeOut(animationSpec = tween(400))
                    )
                }.using(SizeTransform(clip = false))
            },
            label = "QuranReadingTransition"
        ) { currentSurah ->
            if (currentSurah == null) {
                catalogPane(modifier.fillMaxSize(), isLandscape)
            } else {
                readerPane(modifier.fillMaxSize(), currentSurah)
            }
        }
    }

    if (showVerseTafseerDialog != null) {
        val dialogState = showVerseTafseerDialog!!
        val verse = dialogState.verse
        val tafseer = dialogState.text
        val tafsirRtl = !dialogState.usedEnglishFallback &&
                UiLanguages.isRtl(dialogState.language)
        val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
        val configuration = androidx.compose.ui.platform.LocalConfiguration.current
        val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val context = androidx.compose.ui.platform.LocalContext.current

        AlertDialog(
            onDismissRequest = { showVerseTafseerDialog = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = if (isAr) "معلومات التفسير" else UiStrings.of("Tafseer information"),
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                val verseNum = verse.index.toString().localize(isAr, useWesternNumbersInArabic)
                Text(
                    text = if (isAr) "تفسير الآية $verseNum" else UiStrings.format("Tafseer of Ayah %s", verse.index),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                val dialogMaxHeight = if (isLandscape) 140.dp else 420.dp
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = dialogMaxHeight)
                        .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReligiousTextLanguagePicker(
                        labelEn = "Tafsir language",
                        labelAr = "لغة التفسير",
                        selectedTag = dialogState.language,
                        options = ReligiousTextLanguages.tafsirOptions(),
                        isAr = isAr,
                        allowNone = false,
                        onSelect = { language ->
                            viewModel.setTafsirLanguage(language)
                            scope.launch {
                                val result = QuranData.loadTafsir(
                                    context,
                                    dialogState.surahId,
                                    dialogState.verse.index,
                                    language
                                )
                                showVerseTafseerDialog = dialogState.copy(
                                    text = result.text,
                                    usedEnglishFallback = result.usedEnglishFallback,
                                    language = language
                                )
                            }
                        }
                    )

                    if (dialogState.usedEnglishFallback) {
                        Text(
                            text = if (isAr) {
                                "التفسير غير متوفر بهذه اللغة. يتم عرض الإنجليزية."
                            } else {
                                UiStrings.format("Tafsir not available in %s. Showing English.", ReligiousTextLanguages.name(dialogState.language, false))
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text(
                        text = verse.arabic,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = (arabicFontSize - 2).sp,
                            fontFamily = quranFontFamily,
                            textDirection = TextDirection.Rtl,
                            textAlign = TextAlign.Right,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f), shape = RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    )
                    
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = tafseer,
                                style = androidx.compose.ui.text.TextStyle(
                                    fontSize = (englishFontSize + 1).sp,
                                    fontFamily = FontFamily.SansSerif,
                                    textDirection = if (tafsirRtl) TextDirection.Rtl else TextDirection.Ltr,
                                    textAlign = if (tafsirRtl) TextAlign.Right else TextAlign.Left,
                                    lineHeight = (englishFontSize + 7).sp
                                )
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            val source = if (dialogState.usedEnglishFallback) {
                                ReligiousTextLanguages.english.tafsirSource
                            } else {
                                ReligiousTextLanguages.byTag(dialogState.language)?.tafsirSource
                            } ?: "Tafsir"
                            Text(
                                text = if (isAr) "المصدر: $source" else UiStrings.format("Source: %s", source),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                textAlign = if (tafsirRtl) TextAlign.Right else TextAlign.Left,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(tafseer))
                        showVerseTafseerDialog = null
                    }
                ) {
                    Text(if (isAr) "نسخ التفسير" else UiStrings.of("Copy Tafseer"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showVerseTafseerDialog = null }) {
                    Text(if (isAr) "إغلاق" else UiStrings.of("Close"))
                }
            },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        )
    }

    if (showReaderSettings) {
        AlertDialog(
            onDismissRequest = { showReaderSettings = false },
            title = { Text(if (isAr) "إعدادات القرآن" else UiStrings.of("Quran settings")) },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReligiousTextLanguagePicker(
                        labelEn = "Quran translation", labelAr = "ترجمة القرآن",
                        selectedTag = quranTranslationLanguage,
                        options = ReligiousTextLanguages.quranOptions(), isAr = isAr,
                        onSelect = { viewModel.setQuranTranslationLanguage(it) }
                    )
                    ReligiousTextLanguagePicker(
                        labelEn = "Tafsir language", labelAr = "لغة التفسير",
                        selectedTag = tafsirLanguage,
                        options = ReligiousTextLanguages.tafsirOptions(), isAr = isAr,
                        onSelect = { viewModel.setTafsirLanguage(it) }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isAr) "الخط العربي" else UiStrings.of("Arabic font size"), modifier = Modifier.weight(1f))
                        Slider(arabicFontSize, { viewModel.setArabicFontSize(it) }, valueRange = 18f..40f, modifier = Modifier.weight(2f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isAr) "حجم الترجمة" else UiStrings.of("Translation font size"), modifier = Modifier.weight(1f))
                        Slider(englishFontSize, { viewModel.setEnglishFontSize(it) }, valueRange = 12f..28f, modifier = Modifier.weight(2f))
                    }
                    if (quranPageMode) {
                        Text(
                            text = if (isAr) {
                                "يتم ملاءمة حجم الخط تلقائياً في عرض الصفحات ليتسع النص في شاشة واحدة."
                            } else {
                                "Page view auto-fits text to one screen; font size sliders apply to verse view."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isAr) "إظهار النص العربي" else UiStrings.of("Show Arabic text"), modifier = Modifier.weight(1f))
                        Switch(checked = quranShowArabic, onCheckedChange = viewModel::setQuranShowArabic)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = quranFont == dev.barakah.app.ui.theme.QURAN_FONT_SYSTEM, onClick = { viewModel.setQuranFont(dev.barakah.app.ui.theme.QURAN_FONT_SYSTEM) }, label = { Text(UiStrings.of("System")) })
                        FilterChip(selected = quranFont == dev.barakah.app.ui.theme.QURAN_FONT_AMIRI, onClick = { viewModel.setQuranFont(dev.barakah.app.ui.theme.QURAN_FONT_AMIRI) }, label = { Text(UiStrings.of("Amiri Quran")) })
                    }
                    Column(
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(UiStrings.of("Text preview"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", fontSize = arabicFontSize.sp, fontFamily = quranFontFamily, lineHeight = (arabicFontSize * quranLineHeight).sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        Text(if (isAr) "بسم الله الرحمن الرحيم" else UiStrings.of("In the name of Allah, the Most Compassionate, the Most Merciful"), fontSize = englishFontSize.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showReaderSettings = false }) { Text(UiStrings.of("Done")) } }
        )
    }
}

@Composable
private fun ReaderModeToggle(
    pageMode: Boolean,
    isAr: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(3.dp)
    ) {
        val options = listOf(
            false to (if (isAr) "عرض الآيات" else "Verse view"),
            true to (if (isAr) "صفحات المصحف" else "Page view")
        )
        options.forEach { (value, label) ->
            val selected = pageMode == value
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(vertical = 8.dp)
                    .testTag(if (value) "quran_reader_mode_page" else "quran_reader_mode_verse"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private const val MUSHAF_PAGE_TRANSLATION_LINE_HEIGHT = 1.25f
private const val MUSHAF_PAGE_BISMILLAH_SP = 22f
private const val MUSHAF_PAGE_MIN_FONT_SP = 5f
private const val MUSHAF_PAGE_MAX_FONT_SP = 96f
private const val MUSHAF_BISMILLAH_TEXT = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"

/**
 * Horizontal, right-to-left paged Madani mushaf view for one surah.
 * Each page maximizes its font size to fill the available page box without clipping or scrolling,
 * ignoring the verse-view font-size sliders so a whole page always stays on one screen.
 */
@Composable
private fun MushafPager(
    surah: Surah,
    pages: List<MushafPage>,
    lastReadAyah: Int?,
    quranFontFamily: FontFamily,
    quranLineHeight: Float,
    isAr: Boolean,
    useWesternNumbersInArabic: Boolean,
    showArabic: Boolean,
    translationLanguage: String,
    fullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onPageSettled: (MushafPage) -> Unit,
    modifier: Modifier = Modifier
) {
    val initialPage = remember(pages, lastReadAyah) {
        if (lastReadAyah == null) {
            0
        } else {
            pages.indexOfFirst { page -> page.verses.any { it.index == lastReadAyah } }
                .coerceAtLeast(0)
        }
    }
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { pages.size }
    )
    LaunchedEffect(pagerState, pages) {
        snapshotFlow { pagerState.settledPage }.collect { index ->
            pages.getOrNull(index)?.let(onPageSettled)
        }
    }

    val showTranslation = translationLanguage.isNotEmpty()
    val translationRtl = UiLanguages.isRtl(translationLanguage)
    val markerColor = MaterialTheme.colorScheme.primary
    val hasBismillah = surah.id != 1 && surah.id != 9
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val pagerHorizontalPadding = if (fullscreen) 4.dp else 6.dp
    val pagerVerticalPadding = if (fullscreen) 1.dp else 2.dp
    val pageOuterVerticalPadding = if (fullscreen) 2.dp else 4.dp
    val pageInnerHorizontalPadding = if (fullscreen) 12.dp else 14.dp
    val pageInnerVerticalPadding = if (fullscreen) 8.dp else 10.dp
    val pageHeaderHeight = if (fullscreen) 36.dp else 24.dp
    val pageHeaderDividerSpacing = 15.dp // 6dp spacer + 1dp divider + 8dp spacer

    BoxWithConstraints(modifier = modifier) {
        // Densest page sets one shared maximum size; every page fits up to it, so short pages do
        // not balloon, dense pages stay as large as possible, and all sizes adapt to screen size.
        val textWidthPx = constraints.maxWidth - with(density) {
            ((pagerHorizontalPadding + pageInnerHorizontalPadding) * 2f).roundToPx()
        }
        val baseTextHeightPx = constraints.maxHeight - with(density) {
            (
                (pagerVerticalPadding + pageOuterVerticalPadding + pageInnerVerticalPadding) * 2f +
                    pageHeaderHeight + pageHeaderDividerSpacing
                ).roundToPx()
        }
        val displayArabic = showArabic && !showTranslation
        val isTranslationMode = !displayArabic && showTranslation
        val bismillahBlockHeightPx = if (displayArabic && hasBismillah) {
            val bismillahStyle = TextStyle(
                fontSize = MUSHAF_PAGE_BISMILLAH_SP.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                fontFamily = quranFontFamily,
                lineHeight = (MUSHAF_PAGE_BISMILLAH_SP * quranLineHeight).sp
            )
            val bismillahHeight = textMeasurer.measure(
                text = AnnotatedString(MUSHAF_BISMILLAH_TEXT),
                style = bismillahStyle,
                layoutDirection = LayoutDirection.Rtl,
                density = density,
                constraints = Constraints(maxWidth = textWidthPx.coerceAtLeast(0))
            ).size.height
            bismillahHeight + with(density) { 8.dp.roundToPx() }
        } else {
            0
        }
        val fittedMaxSize = remember(
            pages, displayArabic, isTranslationMode, isAr, useWesternNumbersInArabic,
            translationRtl, quranFontFamily, quranLineHeight, markerColor,
            textWidthPx, baseTextHeightPx, bismillahBlockHeightPx,
            textMeasurer, density, hasBismillah
        ) {
            if (textWidthPx <= 0 || baseTextHeightPx <= 0 || (!displayArabic && !isTranslationMode)) {
                if (isTranslationMode) 16f else 24f
            } else {
                val worstVerses = if (isTranslationMode) {
                    pages.maxByOrNull { page -> page.verses.sumOf { it.english.trim().length } }?.verses.orEmpty()
                } else {
                    pages.maxByOrNull { page -> page.verses.sumOf { it.arabic.length } }?.verses.orEmpty()
                }
                val denseFit = fitMushafTextSize(
                    verses = worstVerses,
                    isAr = isAr,
                    useWesternNumbersInArabic = useWesternNumbersInArabic,
                    isTranslation = isTranslationMode,
                    translationRtl = translationRtl,
                    quranFontFamily = quranFontFamily,
                    quranLineHeight = quranLineHeight,
                    markerColor = markerColor,
                    textMeasurer = textMeasurer,
                    density = density,
                    maxWidthPx = textWidthPx,
                    maxHeightPx = baseTextHeightPx
                )
                if (displayArabic && hasBismillah) {
                    // First page carries the bismillah line, so it must fit in the reduced box too.
                    val firstFit = fitMushafTextSize(
                        verses = pages.firstOrNull()?.verses.orEmpty(),
                        isAr = isAr,
                        useWesternNumbersInArabic = useWesternNumbersInArabic,
                        isTranslation = false,
                        translationRtl = false,
                        quranFontFamily = quranFontFamily,
                        quranLineHeight = quranLineHeight,
                        markerColor = markerColor,
                        textMeasurer = textMeasurer,
                        density = density,
                        maxWidthPx = textWidthPx,
                        maxHeightPx = baseTextHeightPx - bismillahBlockHeightPx
                    )
                    minOf(denseFit, firstFit)
                } else {
                    denseFit
                }
            }
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                pageSpacing = if (fullscreen) 8.dp else 12.dp,
                contentPadding = PaddingValues(
                    horizontal = pagerHorizontalPadding,
                    vertical = pagerVerticalPadding
                ),
                beyondViewportPageCount = 1
            ) { index ->
                val page = pages[index]
                val pageLabel = if (isAr) {
                    "صفحة ${page.pageNumber.toString().localize(isAr, useWesternNumbersInArabic)}"
                } else {
                    "Page ${page.pageNumber}"
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = pageOuterVerticalPadding)
                        .clip(RoundedCornerShape(if (fullscreen) 8.dp else 12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            RoundedCornerShape(if (fullscreen) 8.dp else 12.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                horizontal = pageInnerHorizontalPadding,
                                vertical = pageInnerVerticalPadding
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(pageHeaderHeight),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isAr) surah.arabic else surah.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = pageLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (fullscreen) {
                                    IconButton(
                                        onClick = onToggleFullscreen,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("mushaf_fullscreen_toggle")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FullscreenExit,
                                            contentDescription = if (isAr) "إنهاء وضع ملء الشاشة" else UiStrings.of("Exit full screen"),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (index == 0 && hasBismillah && displayArabic) {
                            Text(
                                text = MUSHAF_BISMILLAH_TEXT,
                                style = TextStyle(
                                    fontSize = MUSHAF_PAGE_BISMILLAH_SP.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    fontFamily = quranFontFamily,
                                    color = MaterialTheme.colorScheme.primary,
                                    lineHeight = (MUSHAF_PAGE_BISMILLAH_SP * quranLineHeight).sp
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        if (displayArabic) {
                            AutoFitMushafPageText(
                                verses = page.verses,
                                isAr = isAr,
                                useWesternNumbersInArabic = useWesternNumbersInArabic,
                                isTranslation = false,
                                translationRtl = false,
                                quranFontFamily = quranFontFamily,
                                quranLineHeight = quranLineHeight,
                                markerColor = markerColor,
                                maxFontSize = fittedMaxSize,
                                testTag = "mushaf_page_text_${page.pageNumber}",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        } else if (showTranslation) {
                            AutoFitMushafPageText(
                                verses = page.verses,
                                isAr = isAr,
                                useWesternNumbersInArabic = useWesternNumbersInArabic,
                                isTranslation = true,
                                translationRtl = translationRtl,
                                quranFontFamily = quranFontFamily,
                                quranLineHeight = quranLineHeight,
                                markerColor = markerColor,
                                maxFontSize = fittedMaxSize,
                                testTag = "mushaf_page_translation_${page.pageNumber}",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fits the page text to the exact box left after the page header (and bismillah), using the
 * largest size that still fits both width and height, so nothing is clipped or scrolls.
 */
@Composable
private fun AutoFitMushafPageText(
    verses: List<dev.barakah.app.data.Verse>,
    isAr: Boolean,
    useWesternNumbersInArabic: Boolean,
    isTranslation: Boolean,
    translationRtl: Boolean,
    quranFontFamily: FontFamily,
    quranLineHeight: Float,
    markerColor: Color,
    maxFontSize: Float,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val maxWidthPx = constraints.maxWidth
        val maxHeightPx = constraints.maxHeight
        val fittedSize = remember(
            verses, isAr, useWesternNumbersInArabic, isTranslation, translationRtl,
            quranFontFamily, quranLineHeight, markerColor, maxFontSize,
            maxWidthPx, maxHeightPx, density
        ) {
            fitMushafTextSize(
                verses = verses,
                isAr = isAr,
                useWesternNumbersInArabic = useWesternNumbersInArabic,
                isTranslation = isTranslation,
                translationRtl = translationRtl,
                quranFontFamily = quranFontFamily,
                quranLineHeight = quranLineHeight,
                markerColor = markerColor,
                textMeasurer = textMeasurer,
                density = density,
                maxWidthPx = maxWidthPx,
                maxHeightPx = maxHeightPx,
                maxFontSize = maxFontSize
            )
        }
        val text = if (isTranslation) {
            buildMushafTranslationText(
                verses = verses,
                isAr = isAr,
                useWesternNumbersInArabic = useWesternNumbersInArabic,
                translationFontSize = fittedSize,
                translationRtl = translationRtl,
                markerColor = markerColor
            )
        } else {
            buildMushafPageText(
                verses = verses,
                isAr = isAr,
                useWesternNumbersInArabic = useWesternNumbersInArabic,
                arabicFontSize = fittedSize,
                markerColor = markerColor
            )
        }
        Text(
            text = text,
            style = mushafTextStyle(
                fontSize = fittedSize,
                isTranslation = isTranslation,
                translationRtl = translationRtl,
                quranFontFamily = quranFontFamily,
                quranLineHeight = quranLineHeight
            ),
            color = if (isTranslation) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onBackground
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

private fun fitMushafTextSize(
    verses: List<dev.barakah.app.data.Verse>,
    isAr: Boolean,
    useWesternNumbersInArabic: Boolean,
    isTranslation: Boolean,
    translationRtl: Boolean,
    quranFontFamily: FontFamily,
    quranLineHeight: Float,
    markerColor: Color,
    textMeasurer: TextMeasurer,
    density: Density,
    maxWidthPx: Int,
    maxHeightPx: Int,
    maxFontSize: Float = MUSHAF_PAGE_MAX_FONT_SP
): Float {
    if (maxWidthPx <= 0 || maxHeightPx <= 2) return if (isTranslation) 16f else 24f
    val rtl = !isTranslation || translationRtl
    fun fits(candidate: Float): Boolean {
        val text = if (isTranslation) {
            buildMushafTranslationText(
                verses = verses,
                isAr = isAr,
                useWesternNumbersInArabic = useWesternNumbersInArabic,
                translationFontSize = candidate,
                translationRtl = translationRtl,
                markerColor = markerColor
            )
        } else {
            buildMushafPageText(
                verses = verses,
                isAr = isAr,
                useWesternNumbersInArabic = useWesternNumbersInArabic,
                arabicFontSize = candidate,
                markerColor = markerColor
            )
        }
        val layout = textMeasurer.measure(
            text = text,
            style = mushafTextStyle(
                fontSize = candidate,
                isTranslation = isTranslation,
                translationRtl = translationRtl,
                quranFontFamily = quranFontFamily,
                quranLineHeight = quranLineHeight
            ),
            layoutDirection = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            density = density,
            constraints = Constraints(maxWidth = maxWidthPx)
        )
        return layout.size.width <= maxWidthPx && layout.size.height <= maxHeightPx - 2
    }
    var low = MUSHAF_PAGE_MIN_FONT_SP
    var high = maxFontSize.coerceAtLeast(low)
    if (fits(low)) {
        repeat(16) {
            val mid = (low + high) / 2f
            if (fits(mid)) low = mid else high = mid
        }
    }
    return low
}

private fun mushafTextStyle(
    fontSize: Float,
    isTranslation: Boolean,
    translationRtl: Boolean,
    quranFontFamily: FontFamily,
    quranLineHeight: Float
): TextStyle = if (isTranslation) {
    TextStyle(
        fontSize = fontSize.sp,
        fontFamily = FontFamily.SansSerif,
        textDirection = if (translationRtl) TextDirection.Rtl else TextDirection.Ltr,
        lineHeight = (fontSize * MUSHAF_PAGE_TRANSLATION_LINE_HEIGHT).sp,
        textAlign = if (translationRtl) TextAlign.Right else TextAlign.Left
    )
} else {
    TextStyle(
        fontSize = fontSize.sp,
        fontFamily = quranFontFamily,
        textDirection = TextDirection.Rtl,
        lineHeight = (fontSize * quranLineHeight).sp,
        textAlign = TextAlign.Justify
    )
}

private fun buildMushafPageText(
    verses: List<dev.barakah.app.data.Verse>,
    isAr: Boolean,
    useWesternNumbersInArabic: Boolean,
    arabicFontSize: Float,
    markerColor: Color
): AnnotatedString = buildAnnotatedString {
    verses.forEach { verse ->
        append(verse.arabic)
        append(" ")
        val number = verse.index.toString().localize(isAr, useWesternNumbersInArabic)
        withStyle(
            SpanStyle(
                color = markerColor,
                fontSize = (arabicFontSize * 0.62f).sp,
                fontWeight = FontWeight.Bold
            )
        ) {
            append("﴿$number﴾")
        }
        append(" ")
    }
}

private fun buildMushafTranslationText(
    verses: List<dev.barakah.app.data.Verse>,
    isAr: Boolean,
    useWesternNumbersInArabic: Boolean,
    translationFontSize: Float,
    translationRtl: Boolean,
    markerColor: Color
): AnnotatedString = buildAnnotatedString {
    verses.forEachIndexed { index, verse ->
        if (index > 0) append(" ")
        append(verse.english.trim())
        append(" ")
        val number = if (translationRtl) {
            verse.index.toString().localize(isAr, useWesternNumbersInArabic)
        } else {
            verse.index.toString()
        }
        withStyle(
            SpanStyle(
                color = markerColor,
                fontSize = (translationFontSize * 0.8f).sp,
                fontWeight = FontWeight.Bold
            )
        ) {
            // Ornate Arabic brackets do not mirror correctly in LTR paragraphs.
            append(if (translationRtl) "﴿$number﴾" else "($number)")
        }
    }
}

fun Modifier.drawBehindSquareOrnament(color: Color) = this.drawBehind {
    val size = this.size
    val radius = size.minDimension / 2f
    val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
    val path = androidx.compose.ui.graphics.Path()
    for (step in 0..7) {
        val angleRad = Math.toRadians((step * 45).toDouble())
        val x = center.x + radius * Math.cos(angleRad).toFloat()
        val y = center.y + radius * Math.sin(angleRad).toFloat()
        if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

/** What the reader pane shows on a wide window before a surah is chosen. */
@Composable
private fun ReaderPlaceholder(
    isAr: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
            .testTag("reader_placeholder"),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Outlined.Book,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (isAr) "اختر سورة من القائمة" else UiStrings.of("Choose a surah from the list"),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Surah names contain hyphens and spaces ("Ya-Sin", "Al-Fatihah"). Compare on letters and digits
 * alone so "Yasin", "Ya Sin" and "ya-sin" all find the same surah. Arabic diacritics drop out too.
 */
internal fun surahNameMatches(name: String, query: String): Boolean {
    if (name.contains(query, ignoreCase = true)) return true
    val normalizedQuery = query.filter { it.isLetterOrDigit() }
    if (normalizedQuery.isEmpty()) return false
    return name.filter { it.isLetterOrDigit() }.contains(normalizedQuery, ignoreCase = true)
}
