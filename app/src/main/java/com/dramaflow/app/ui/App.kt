package com.dramaflow.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import coil.compose.AsyncImage
import com.dramaflow.app.data.CatalogItem
import com.dramaflow.app.data.LibraryDao
import com.dramaflow.app.data.ProgressEntity
import com.dramaflow.app.data.FavoriteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.map

data class ContinueItem(val item: CatalogItem, val positionMs: Long, val durationMs: Long)

private val tabs = listOf("Home", "AI Shorts", "Dramas", "Discover", "Library")

@Composable
fun AppRoot(catalog: List<CatalogItem>, dao: LibraryDao) {
    val nav = rememberNavController()
    val back by nav.currentBackStackEntryAsState()
    val route = back?.destination?.route.orEmpty()
    val isPlayer = route.startsWith("player")

    Scaffold(
        bottomBar = {
            if (!isPlayer) {
                NavigationBar {
                    val current = route.substringBefore("/")
                    tabs.forEachIndexed { i, label ->
                        NavigationBarItem(
                            selected = current == tabRoute(i),
                            onClick = {                nav.navigate(tabRoute(i)) { launchSingleTop = true } },
                            icon = { iconFor(i)?.let { Icon(it, label) } },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            NavHost(nav, startDestination = "home", modifier = Modifier.fillMaxSize()) {
                composable("home") {
                    HomeScreen(catalog, dao) { nav.navigate("player/${it.id}") }
                }
                composable("shorts") {
                    CatalogListScreen(
                        title = "AI Shorts",
                        subtitle = "Fully AI-generated titles, verified before they appear.",
                        items = catalog.filter { it.aiGenerated },
                        emptyText = "No verified AI-generated titles yet. The catalog is seeded with openly licensed animation; AI titles appear only after rights verification.",
                        onOpen = { nav.navigate("player/${it.id}") }
                    )
                }
                composable("dramas") {
                    CatalogListScreen(
                        title = "Short Dramas",
                        subtitle = "Complete short-form series and films.",
                        items = catalog.filter { it.type == "DRAMA" },
                        emptyText = "No verified short-drama series yet. The catalog is seeded with openly licensed animation.",
                        onOpen = { nav.navigate("player/${it.id}") }
                    )
                }
                composable("discover") {
                    DiscoverScreen(catalog) { nav.navigate("player/${it.id}") }
                }
                composable("library") {
                    LibraryScreen(catalog, dao) { nav.navigate("player/${it.id}") }
                }
                composable(
                    "player/{itemId}",
                    arguments = listOf(navArgument("itemId") { NavType.StringType })
                ) { entry ->
                    val id = entry.arguments?.getString("itemId").orEmpty()
                    val item = catalog.firstOrNull { it.id == id }
                    if (item == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Video not found", color = MaterialTheme.colorScheme.onBackground)
                        }
                    } else {
                        PlayerScreen(
                            item = item,
                            nextItem = catalog.firstOrNull { it.id != item.id },
                            dao = dao,
                            onBack = { nav.popBackStack() },
                            onNext = { nav.navigate("player/${it.id}") }
                        )
                    }
                }
            }
        }
    }
}

private fun tabRoute(index: Int) = when (index) {
    0 -> "home"
    1 -> "shorts"
    2 -> "dramas"
    3 -> "discover"
    else -> "library"
}

private fun iconFor(index: Int) = when (index) {
    0 -> Icons.Filled.Home
    1 -> Icons.Filled.PlayArrow
    2 -> Icons.Filled.PlayArrow
    3 -> Icons.Filled.Search
    else -> Icons.Filled.Favorite
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(catalog: List<CatalogItem>, dao: LibraryDao, onOpen: (CatalogItem) -> Unit) {
    val favorites by dao.favorites().collectAsState(initial = emptyList())
    val progress by dao.progress().collectAsState(initial = emptyList())
    val favSet = remember(favorites) { favorites.map { it.itemId }.toSet() }
    val continueItems = remember(progress, catalog) {
        progress
            .filter { it.durationMs > 0 && it.positionMs < it.durationMs - 5_000 }
            .sortedByDescending { it.updatedAt }
            .mapNotNull { p -> catalog.firstOrNull { it.id == p.itemId }?.let { ContinueItem(it, p.positionMs, p.durationMs) } }
    }
    val recently = remember(catalog) { catalog.sortedByDescending { it.id }.take(10) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item { Header() }
        item {
            if (continueItems.isNotEmpty()) {
                SectionTitle("Continue watching")
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = sp) {
                    items(continueItems, key = { it.item.id }) { c ->
                        ContinueCard(c, onOpen)
                    }
                }
            }
        }
        item {
            SectionTitle("Featured")
            catalog.firstOrNull()?.let { FeaturedCard(it, onOpen) }
        }
        item { SectionTitle("Recently added") }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = sp) {
                items(recently, key = { it.id }) { TitleCard(it, onOpen) }
            }
        }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = sp) {
                items(catalog, key = { it.id }) { TitleCard(it, onOpen, Modifier.width(150.dp)) }
            }
        }
    }
}

private val sp = Arrangement.spacedBy(12.dp)

@Composable
private fun Header() {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("DramaFlow", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
        Text(
            "Free catalog. Every title carries its source, license and verification status.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
private fun TitleCard(item: CatalogItem, onOpen: (CatalogItem) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.width(168.dp).clickable { onOpen(item) }) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (item.thumbnail.isNotEmpty()) {
                AsyncImage(
                    model = item.thumbnail,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        item.title.take(1),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                item.type,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(item.license.ifEmpty { "Unverified" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ContinueCard(item: ContinueItem, onOpen: (CatalogItem) -> Unit) {
    val progress = if (item.durationMs > 0) item.positionMs.toFloat() / item.durationMs else 0f
    Column(modifier = Modifier.width(200.dp).clickable { onOpen(item.item) }) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Text(item.item.title.take(1), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.Center))
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp)) {
                Row(Modifier.fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.25f))) {
                    Box(Modifier.weight(1f * progress.coerceIn(0f, 1f)).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
                }
                Spacer(Modifier.height(4.dp))
                Text(item.item.title, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun FeaturedCard(item: CatalogItem, onOpen: (CatalogItem) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable { onOpen(item) }) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(MaterialTheme.colorScheme.surfaceVariant)) {
            if (item.thumbnail.isNotEmpty()) {
                AsyncImage(model = item.thumbnail, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Text("Play", style = MaterialTheme.typography.headlineSmall, color = Color.White, modifier = Modifier.align(Alignment.Center))
        }
        Spacer(Modifier.height(8.dp))
        Text(item.title, style = MaterialTheme.typography.titleLarge)
        Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun CatalogListScreen(
    title: String,
    subtitle: String,
    items: List<CatalogItem>,
    emptyText: String,
    onOpen: (CatalogItem) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text(title, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
            }
        }
        if (items.isEmpty()) {
            item { EmptyState(emptyText) }
        } else {
            items(items, key = { it.id }) { TitleCard(it, onOpen, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) }
        }
    }
}

@Composable
private fun EmptyState(text: String) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(320.dp))
    }
}

@Composable
fun DiscoverScreen(catalog: List<CatalogItem>, onOpen: (CatalogItem) -> Unit) {
    var query by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("All") }
    val genres = remember(catalog) { listOf("All") + catalog.map { it.genre }.distinct().sorted() }
    val filtered = remember(catalog, query, genre) {
        catalog.filter {
            (genre == "All" || it.genre == genre) &&
                (query.isBlank() || it.title.contains(query, ignoreCase = true) || it.description.contains(query, ignoreCase = true))
        }
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Discover", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Search titles") },
                    leadingIcon = { Icon(Icons.Filled.Search, "Search") }
                )
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = sp) {
                    items(genres, key = { it }) { g ->
                        val selected = g == genre
                        if (selected) Button(onClick = { genre = g }) { Text(g) } else TextButton(onClick = { genre = g }) { Text(g) }
                    }
                }
            }
        }
        if (filtered.isEmpty()) item { EmptyState("No titles match this search.") }
        items(filtered, key = { it.id }) { TitleCard(it, onOpen, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) }
    }
}

@Composable
fun LibraryScreen(catalog: List<CatalogItem>, dao: LibraryDao, onOpen: (CatalogItem) -> Unit) {
    val favorites by dao.favorites().collectAsState(initial = emptyList())
    val progress by dao.progress().collectAsState(initial = emptyList())
    val favItems = remember(favorites, catalog) { favorites.mapNotNull { e -> catalog.find { it.id == e.itemId } } }
    val continueItems = remember(progress, catalog) {
        progress.mapNotNull { p -> catalog.find { it.id == p.itemId }?.let { ContinueItem(it, p.positionMs, p.durationMs) } }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("My Library", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(4.dp))
                Text("Favorites and offline-free watch progress stored on this device.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { SectionTitle("Continue watching") }
        item {
            if (continueItems.isEmpty()) EmptyState("Nothing in progress yet. Open a title and start watching.")
            else LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = sp) {
                items(continueItems, key = { it.item.id }) { c -> ContinueCard(c, onOpen) }
            }
        }
        item { SectionTitle("Favorites") }
        items(favItems, key = { it.id }) { TitleCard(it, onOpen, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) }
    }
}

@Composable
fun PlayerScreen(
    item: CatalogItem,
    nextItem: CatalogItem?,
    dao: LibraryDao,
    onBack: () -> Unit,
    onNext: (CatalogItem) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val player = remember { ExoPlayer.Builder(context).build() }
    val stream = item.streams.firstOrNull()
    val favorites by dao.favorites().collectAsState(initial = emptyList())
    val isFavorite = remember(favorites, item.id) { favorites.any { it.itemId == item.id } }

    LaunchedEffect(item) {
        if (stream != null) {
            player.setMediaItem(MediaItem.fromUri(stream.url))
            player.prepare()
            player.playWhenReady = true
        }
    }

    val scope = rememberCoroutineScope()
    LaunchedEffect(item) {
        while (true) {
            delay(5_000)
            val pos = player.currentPosition
            if (pos > 0) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        dao.saveProgress(ProgressEntity(item.id, pos, player.duration.coerceAtLeast(0), System.currentTimeMillis()))
                    }
                }
            }
            kotlinx.coroutines.yield()
        }
    }

    DisposableEffect(Unit) { onDispose { player.release() } }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (stream != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = true
                        requestFocus()
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No stream available for this title", color = Color.White)
            }
        }
        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(16.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape)) {
            Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White)
        }
        Button(onClick = { scope.launch { if (isFavorite) dao.removeFavorite(item.id) else dao.addFavorite(FavoriteEntity(item.id)) } }, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)) {
            Text(if (isFavorite) "♥ Saved" else "♡ Save")
        }
        if (nextItem != null) {
            Button(onClick = { onNext(nextItem) }, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
                Text("Next: ${nextItem.title}")
            }
        }
    }
}
