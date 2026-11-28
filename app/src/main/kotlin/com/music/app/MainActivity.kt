package com.music.app

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.innertube.SearchFilter
import com.music.innertube.YouTube
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YouTubeLocale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Match MusiOS: the innertube client needs a valid locale and visitor id,
        // otherwise YouTube rejects every request with 403.
        YouTube.locale = YouTubeLocale(
            gl = Locale.getDefault().country.takeIf { it.isNotBlank() } ?: "US",
            hl = Locale.getDefault().language.takeIf { it.isNotBlank() } ?: "en",
        )
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { YouTube.refreshVisitorData() }
                .onFailure { Log.e("MusicApp", "visitor data failed", it) }
        }
        val library = Library(applicationContext)
        val controller = PlayerController(applicationContext)
        setContent {
            MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme(
                primary = Color(0xFF0A84FF),
                secondary = Color(0xFF0A84FF),
            )) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF0B0B0E)) {
                    MusicApp(library, controller)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicApp(library: Library, controller: PlayerController) {
    var tab by remember { mutableStateOf(0) }
    var showFullPlayer by remember { mutableStateOf(false) }
    var refresh by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            controller.tick()
            delay(200)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.kisetsu_logo),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Music.", fontWeight = FontWeight.Bold)
                    }
                },
            )
        },
        bottomBar = {
            Column {
                controller.current?.let { song ->
                    MiniPlayer(song, controller, onExpand = { showFullPlayer = true })
                }
                NavigationBar(containerColor = Color(0xFF131318)) {
                    NavigationBarItem(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        icon = { Icon(Icons.Rounded.Search, null) },
                        label = { Text("Search") },
                    )
                    NavigationBarItem(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        icon = { Icon(Icons.Rounded.FavoriteBorder, null) },
                        label = { Text("Saved") },
                    )
                    NavigationBarItem(
                        selected = tab == 2,
                        onClick = { tab = 2 },
                        icon = { Icon(Icons.Rounded.PlaylistPlay, null) },
                        label = { Text("Playlists") },
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            Crossfade(targetState = tab, label = "tabs") { current ->
                when (current) {
                    0 -> SearchScreen(library, controller, refresh)
                    1 -> SavedScreen(library, controller, refresh) { refresh++ }
                    2 -> PlaylistsScreen(library, controller, refresh) { refresh++ }
                }
            }
        }
    }

    AnimatedVisibility(
        visible = showFullPlayer,
        enter = fadeIn() + slideInVertically { it / 4 },
        exit = fadeOut() + slideOutVertically { it / 4 },
    ) {
        FullPlayer(library, controller, onClose = { showFullPlayer = false }, refresh = { refresh++ })
    }
}

@Composable
fun SearchScreen(library: Library, controller: PlayerController, refresh: Int) {
    var query by remember { mutableStateOf("") }
    var songs by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var playlists by remember { mutableStateOf<List<PlaylistItem>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var type by remember { mutableStateOf(0) } // 0 songs, 1 playlists
    var selectedPlaylist by remember { mutableStateOf<PlaylistItem?>(null) }
    var playlistSongs by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var playlistLoading by remember { mutableStateOf(false) }

    LaunchedEffect(selectedPlaylist) {
        val pl = selectedPlaylist ?: return@LaunchedEffect
        playlistLoading = true
        val page = runCatching { YouTube.playlist(pl.id).getOrThrow() }
            .onFailure { Log.e("MusicSearch", "playlist failed", it) }.getOrNull()
        playlistSongs = page?.songs.orEmpty()
        playlistLoading = false
    }

    LaunchedEffect(query, type) {
        if (query.isBlank()) {
            songs = emptyList(); playlists = emptyList(); message = null
            return@LaunchedEffect
        }
        delay(350)
        busy = true
        val summary = runCatching { YouTube.searchSummary(query).getOrThrow() }
            .onFailure { Log.e("MusicSearch", "summary failed", it) }
            .getOrNull()
        if (summary != null) {
            val items = summary.summaries.flatMap { it.items }
            songs = items.filterIsInstance<SongItem>()
            playlists = items.filterIsInstance<PlaylistItem>()
            message = if (songs.isEmpty() && playlists.isEmpty()) "Nothing found" else null
        } else {
            // Filtered search uses the same WEB_REMIX client as MusiOS and is
            // more tolerant of summary-page layout changes.
            val songResult = runCatching { YouTube.search(query, SearchFilter.FILTER_SONG).getOrThrow() }
                .onFailure { Log.e("MusicSearch", "song search failed", it) }.getOrNull()
            val playlistResult = runCatching {
                YouTube.search(query, SearchFilter.FILTER_FEATURED_PLAYLIST).getOrThrow()
            }.onFailure { Log.e("MusicSearch", "playlist search failed", it) }.getOrNull()
            songs = songResult?.items?.filterIsInstance<SongItem>().orEmpty()
            playlists = playlistResult?.items?.filterIsInstance<PlaylistItem>().orEmpty()
            message = if (songs.isEmpty() && playlists.isEmpty()) {
                "Search failed: ${songResult?.let { "ok" } ?: "no results"}"
            } else null
        }
        busy = false
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(if (type == 0) "Search songs" else "Search playlists") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row {
            listOf("Songs", "Playlists").forEachIndexed { index, label ->
                Text(
                    label,
                    color = if (type == index) Color(0xFF0A84FF) else Color.Gray,
                    fontWeight = if (type == index) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.padding(end = 16.dp).clickable { type = index },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        when {
            busy -> Box(Modifier.fillMaxWidth(), Alignment.Center) { CircularProgressIndicator() }
            message != null -> Text(message!!, color = Color.Gray, modifier = Modifier.padding(16.dp))
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (type == 0) {
                    items(songs) { song ->
                        SongRow(song.title, song.artists.joinToString { it.name }, song.thumbnail,
                            saved = library.isSaved(song.id),
                            onClick = {
                                val saved = SavedSong(song.id, song.title, song.artists.joinToString { it.name }, song.thumbnail)
                                controller.play(saved, songs.map { SavedSong(it.id, it.title, it.artists.joinToString { a -> a.name }, it.thumbnail) })
                            },
                            onSave = { library.toggle(SavedSong(song.id, song.title, song.artists.joinToString { it.name }, song.thumbnail)) },
                        )
                    }
                } else {
                    items(playlists) { pl ->
                        SongRow(pl.title, pl.author?.name ?: "Playlist", pl.thumbnail, saved = false,
                            onClick = { selectedPlaylist = pl }, onSave = {})
                    }
                }
            }
        }
    }

    selectedPlaylist?.let { pl ->
        AlertDialog(
            onDismissRequest = { selectedPlaylist = null },
            title = { Text(pl.title) },
            text = {
                if (playlistLoading) {
                    Box(Modifier.fillMaxWidth(), Alignment.Center) { CircularProgressIndicator() }
                } else {
                    LazyColumn {
                        items(playlistSongs) { song ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    controller.play(
                                        SavedSong(song.id, song.title,
                                            song.artists.joinToString { it.name }, song.thumbnail),
                                        playlistSongs.map {
                                            SavedSong(it.id, it.title,
                                                it.artists.joinToString { a -> a.name }, it.thumbnail)
                                        },
                                    )
                                }.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Artwork(song.thumbnail, 40.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(song.artists.joinToString { it.name }, color = Color.Gray, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (playlistSongs.isNotEmpty()) {
                        val pick = playlistSongs.random()
                        controller.play(
                            SavedSong(pick.id, pick.title, pick.artists.joinToString { it.name }, pick.thumbnail),
                            playlistSongs.shuffled().map {
                                SavedSong(it.id, it.title, it.artists.joinToString { a -> a.name }, it.thumbnail)
                            },
                        )
                    }
                    selectedPlaylist = null
                }) { Icon(Icons.Rounded.Shuffle, null); Spacer(Modifier.width(6.dp)); Text("Shuffle") }
            },
            dismissButton = { TextButton(onClick = { selectedPlaylist = null }) { Text("Close") } },
        )
    }
}

@Composable
fun SongRow(
    title: String, subtitle: String, art: String?, saved: Boolean,
    onClick: () -> Unit, onSave: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(art, 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color.Gray, fontSize = 12.sp, maxLines = 1)
        }
        IconButton(onClick = onSave) {
            Icon(if (saved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null,
                tint = if (saved) Color(0xFF0A84FF) else Color.Gray)
        }
    }
}

@Composable
fun Artwork(url: String?, size: androidx.compose.ui.unit.Dp) {
    if (url.isNullOrBlank()) {
        Box(Modifier.size(size).clip(RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.kisetsu_logo), null, Modifier.size(size / 2))
        }
    } else {
        AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(RoundedCornerShape(8.dp)))
    }
}

@Composable
fun SavedScreen(library: Library, controller: PlayerController, refresh: Int, onChange: () -> Unit) {
    val songs = remember(refresh) { library.songs() }
    if (songs.isEmpty()) {
        Box(Modifier.fillMaxSize(), Alignment.Center) { Text("No saved songs yet — save one from Search", color = Color.Gray) }
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(songs) { song ->
            SongRow(song.title, song.artist, song.thumbnail, saved = true,
                onClick = { controller.play(song, songs) },
                onSave = { library.toggle(song); onChange() })
        }
    }
}

@Composable
fun PlaylistsScreen(library: Library, controller: PlayerController, refresh: Int, onChange: () -> Unit) {
    val playlists = remember(refresh) { library.playlists() }
    var newName by remember { mutableStateOf("") }
    var dialog by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("New playlist") },
                singleLine = true, modifier = Modifier.weight(1f))
            IconButton(onClick = {
                library.createPlaylist(newName); newName = ""; dialog = false; onChange()
            }) { Icon(Icons.Rounded.Add, null) }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(playlists) { pl ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .clickable { selected = pl.name }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PlaylistPlay, null, tint = Color(0xFF0A84FF))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(pl.name, fontWeight = FontWeight.Medium)
                        Text("${pl.songIds.size} songs", color = Color.Gray, fontSize = 12.sp)
                    }
                    IconButton(onClick = {
                        val playlist = library.playlistSongs(pl.name).shuffled()
                        playlist.firstOrNull()?.let { first -> controller.play(first, playlist) }
                    }) { Icon(Icons.Rounded.Shuffle, "Shuffle playlist", tint = Color.White) }
                }
            }
        }
    }

    selected?.let { name ->
        val songs = library.playlistSongs(name)
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(name) },
            text = {
                LazyColumn {
                    items(songs) { song ->
                        Row(Modifier.fillMaxWidth().clickable { controller.play(song, songs) }.padding(8.dp)) {
                            Text(song.title)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("Close") } },
        )
    }
}

@Composable
fun MiniPlayer(song: SavedSong, controller: PlayerController, onExpand: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onExpand)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(song.thumbnail, 40.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
            Text(song.artist, maxLines = 1, color = Color.Gray, fontSize = 11.sp)
        }
        if (controller.loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        IconButton(onClick = { controller.toggle() }) {
            Icon(if (controller.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
        }
    }
}

@Composable
fun FullPlayer(library: Library, controller: PlayerController, onClose: () -> Unit, refresh: () -> Unit) {
    val song = controller.current ?: return
    var saved by remember(song.id) { mutableStateOf(library.isSaved(song.id)) }
    var addDialog by remember { mutableStateOf(false) }
    var newPlaylist by remember { mutableStateOf("") }

    BackHandler(onBack = onClose)
    Surface(Modifier.fillMaxSize().statusBarsPadding(), color = Color(0xFF101014), contentColor = Color.White) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, null, tint = Color.White) }
                Text("Now Playing", color = Color.White, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.size(48.dp))
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Artwork(song.thumbnail, 260.dp)
            }
            Text(song.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, color = Color.Gray)
            Spacer(Modifier.height(16.dp))
            Slider(
                value = controller.position.toFloat(),
                valueRange = 0f..controller.duration.coerceAtLeast(1000).toFloat(),
                onValueChange = { controller.seek(it.toLong()) },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(ms(controller.position), color = Color.Gray, fontSize = 11.sp)
                Text(ms(controller.duration), color = Color.Gray, fontSize = 11.sp)
            }
            Spacer(Modifier.height(24.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                IconButton(onClick = { library.toggle(song); saved = !saved; refresh() }) {
                    Icon(
                        if (saved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        "Save", tint = if (saved) Color(0xFF0A84FF) else Color.White,
                    )
                }
                IconButton(onClick = { controller.previous() }) {
                    Icon(Icons.Rounded.SkipPrevious, null, Modifier.size(32.dp), tint = Color.White)
                }
                IconButton(onClick = { controller.toggle() }) {
                    Icon(
                        if (controller.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        null, Modifier.size(48.dp), tint = Color.White,
                    )
                }
                IconButton(onClick = { controller.next() }) {
                    Icon(Icons.Rounded.SkipNext, null, Modifier.size(32.dp), tint = Color.White)
                }
                IconButton(onClick = { addDialog = true }) {
                    Icon(Icons.Rounded.Add, "Add to playlist", tint = Color.White)
                }
            }
            controller.error?.let { Text(it, color = Color.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp)) }
        }
    }

    if (addDialog) {
        val playlists = library.playlists()
        AlertDialog(
            onDismissRequest = { addDialog = false },
            title = { Text("Add to playlist") },
            text = {
                Column {
                    OutlinedTextField(
                        value = newPlaylist,
                        onValueChange = { newPlaylist = it },
                        label = { Text("New playlist") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(onClick = {
                        if (newPlaylist.isNotBlank()) {
                            library.createPlaylist(newPlaylist.trim())
                            library.addToPlaylist(newPlaylist.trim(), song)
                            newPlaylist = ""
                            refresh()
                            addDialog = false
                        }
                    }) { Text("Create and add") }
                    LazyColumn {
                        items(playlists) { pl ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    library.addToPlaylist(pl.name, song); refresh(); addDialog = false
                                }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.PlaylistPlay, null, tint = Color(0xFF0A84FF))
                                Spacer(Modifier.width(12.dp))
                                Text(pl.name)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { addDialog = false }) { Text("Done") } },
        )
    }
}

private fun ms(value: Long): String {
    val total = value / 1000
    return "%d:%02d".format(total / 60, total % 60)
}
