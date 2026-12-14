package app.redlib.mobile.ui.screens

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.redlib.mobile.BuildConfig
import app.redlib.mobile.data.prefs.AppSettings
import app.redlib.mobile.data.prefs.AutoplayMode
import app.redlib.mobile.data.prefs.PostLayout
import app.redlib.mobile.data.prefs.SettingsStore
import app.redlib.mobile.data.prefs.ThemeMode
import app.redlib.mobile.ui.components.CommentSorts
import app.redlib.mobile.ui.components.MainBottomBar
import app.redlib.mobile.ui.components.MainTab
import app.redlib.mobile.ui.components.friendlyError
import app.redlib.mobile.ui.components.sortLabel
import app.redlib.mobile.ui.nav.LocalAppContainer
import app.redlib.mobile.ui.nav.LocalNavigator
import kotlinx.coroutines.launch

private enum class SettingsDialog { AUTOPLAY, INSTANCE, LOGIN, THEME, LAYOUT, SORT, COMMENT_SORT, IMPORT, FILTERS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val container = LocalAppContainer.current
    val navigator = LocalNavigator.current
    val store = container.settings
    val s by store.settings.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    var testResult by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Settings") }) },
        bottomBar = { MainBottomBar(MainTab.SETTINGS) },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item { SectionHeader("Instance") }
            item {
                SettingRow("Redlib instance", s.instanceUrl) { dialog = SettingsDialog.INSTANCE }
            }
            item {
                SettingRow("Login", if (s.authUser.isBlank()) "None (HTTP basic auth)" else "Signed in as ${s.authUser}") { dialog = SettingsDialog.LOGIN }
            }
            item {
                SettingRow("Test connection", testResult ?: "Check that the app can reach your instance") {
                    testResult = "Testing…"
                    scope.launch {
                        testResult = runCatching { container.repository.instanceInfo() }.fold(
                            onSuccess = { "Connected · ${it.packageName} ${it.version}" + (it.gitCommit.takeIf { c -> c.isNotBlank() }?.let { c -> " ($c)" } ?: "") },
                            onFailure = { friendlyError(it) },
                        )
                    }
                }
            }

            item { SectionHeader("Appearance") }
            item {
                SettingRow("Theme", when (s.themeMode) { ThemeMode.SYSTEM -> "Follow system"; ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark" }) {
                    dialog = SettingsDialog.THEME
                }
            }
            item { SwitchRow("Pure black dark theme", "Saves battery on OLED screens", s.pureBlack) { v -> store.update { it.copy(pureBlack = v) } } }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item { SwitchRow("Material You colours", "Use colours from your wallpaper", s.dynamicColor) { v -> store.update { it.copy(dynamicColor = v) } } }
            }
            item {
                SettingRow("Post layout", if (s.layout == PostLayout.CARD) "Cards" else "Compact list") { dialog = SettingsDialog.LAYOUT }
            }

            item { SectionHeader("Video") }
            item {
                SettingRow(
                    "Autoplay videos",
                    when (s.autoplay) {
                        AutoplayMode.OFF -> "Off"
                        AutoplayMode.WIFI -> "On Wi-Fi only"
                        AutoplayMode.ALWAYS -> "Always"
                    },
                ) { dialog = SettingsDialog.AUTOPLAY }
            }
            item { SwitchRow("Start videos muted", "Tap the speaker icon on a video to unmute", s.startMuted) { v -> store.update { it.copy(startMuted = v) } } }
            item {
                SwitchRow(
                    "Video controls in feeds",
                    if (s.inlineVideoControls) "Play/pause, seek and a fullscreen button on feed videos" else "Tapping a feed video opens it fullscreen",
                    s.inlineVideoControls,
                ) { v -> store.update { it.copy(inlineVideoControls = v) } }
            }

            item { SectionHeader("Content") }
            item { SwitchRow("Show NSFW content", "Asks your instance to include NSFW posts", s.showNsfw) { v -> store.update { it.copy(showNsfw = v) } } }
            item { SwitchRow("Blur NSFW media", null, s.blurNsfw) { v -> store.update { it.copy(blurNsfw = v) } } }
            item { SwitchRow("Blur spoilers", null, s.blurSpoilers) { v -> store.update { it.copy(blurSpoilers = v) } } }
            item { SettingRow("Default post sort", sortLabel(s.defaultSort)) { dialog = SettingsDialog.SORT } }
            item { SettingRow("Default comment sort", sortLabel(s.commentSort)) { dialog = SettingsDialog.COMMENT_SORT } }
            item { SwitchRow("Open links in the app", "Use an in-app browser tab for outside links", s.inAppBrowser) { v -> store.update { it.copy(inAppBrowser = v) } } }

            item { SectionHeader("Subscriptions") }
            item { SettingRow("Import subscriptions", "Paste your Redlib restore link or a list of subreddits") { dialog = SettingsDialog.IMPORT } }
            item {
                SettingRow("Export subscriptions", "Share a link that restores them in Redlib's web UI") {
                    val subs = java.net.URLEncoder.encode(s.subscriptions.joinToString("+"), "UTF-8")
                    navigator.share(navigator.instanceUrl("/settings/restore/?subscriptions=$subs"))
                }
            }
            item {
                SettingRow("Filtered communities", if (s.filters.isEmpty()) "None" else s.filters.joinToString(", ")) { dialog = SettingsDialog.FILTERS }
            }

            item { SectionHeader("About") }
            item { SettingRow("Instance info", "Open your instance's /info page") { navigator.openExternal(navigator.instanceUrl("/info")) } }
            item {
                SettingRow("Redlib Mobile ${BuildConfig.VERSION_NAME}", "A native client for self-hosted Redlib. All traffic goes to your instance.") {}
            }
        }
    }

    when (dialog) {
        SettingsDialog.INSTANCE -> TextInputDialog(
            title = "Redlib instance",
            initial = s.instanceUrl,
            label = "URL",
            hint = "e.g. http://192.168.1.20:8080",
            keyboardType = KeyboardType.Uri,
            onDismiss = { dialog = null },
            onConfirm = { v ->
                store.update { it.copy(instanceUrl = SettingsStore.normalizeInstanceUrl(v)) }
                testResult = null
                dialog = null
            },
        )
        SettingsDialog.LOGIN -> LoginDialog(s, onDismiss = { dialog = null }) { user, pass ->
            store.update { it.copy(authUser = user, authPassword = pass) }
            dialog = null
        }
        SettingsDialog.AUTOPLAY -> ChoiceDialog(
            "Autoplay videos",
            listOf(AutoplayMode.OFF to "Off", AutoplayMode.WIFI to "On Wi-Fi only", AutoplayMode.ALWAYS to "Always"),
            s.autoplay,
            onDismiss = { dialog = null },
        ) { v -> store.update { it.copy(autoplay = v) }; dialog = null }
        SettingsDialog.THEME -> ChoiceDialog(
            "Theme",
            listOf(ThemeMode.SYSTEM to "Follow system", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark"),
            s.themeMode,
            onDismiss = { dialog = null },
        ) { v -> store.update { it.copy(themeMode = v) }; dialog = null }
        SettingsDialog.LAYOUT -> ChoiceDialog(
            "Post layout",
            listOf(PostLayout.CARD to "Cards", PostLayout.COMPACT to "Compact list"),
            s.layout,
            onDismiss = { dialog = null },
        ) { v -> store.update { it.copy(layout = v) }; dialog = null }
        SettingsDialog.SORT -> ChoiceDialog(
            "Default post sort",
            listOf("hot", "new", "top", "rising").map { it to sortLabel(it) },
            s.defaultSort,
            onDismiss = { dialog = null },
        ) { v -> store.update { it.copy(defaultSort = v) }; dialog = null }
        SettingsDialog.COMMENT_SORT -> ChoiceDialog(
            "Default comment sort",
            CommentSorts.map { it to sortLabel(it) },
            s.commentSort,
            onDismiss = { dialog = null },
        ) { v -> store.update { it.copy(commentSort = v) }; dialog = null }
        SettingsDialog.IMPORT -> TextInputDialog(
            title = "Import subscriptions",
            initial = "",
            label = "Restore link or subreddit list",
            hint = "In Redlib's web Settings, copy the \"restore your settings\" link and paste it here. A list like pics+android+linux also works.",
            singleLine = false,
            onDismiss = { dialog = null },
            onConfirm = { v ->
                val subs = SettingsStore.parseSubscriptionImport(v)
                store.update { cur ->
                    val merged = (cur.subscriptions + subs).distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
                    cur.copy(subscriptions = merged)
                }
                dialog = null
            },
        )
        SettingsDialog.FILTERS -> FiltersDialog(s.filters, onRemove = { store.toggleFilter(it) }, onDismiss = { dialog = null })
        null -> Unit
    }
}

@Composable
fun SettingRow(title: String, subtitle: String?, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        modifier = Modifier.clickable { onChange(!checked) },
    )
}

@Composable
private fun <T> ChoiceDialog(title: String, options: List<Pair<T, String>>, selected: T, onDismiss: () -> Unit, onSelect: (T) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = value == selected, onClick = { onSelect(value) }, role = Role.RadioButton),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = value == selected, onClick = null)
                        Text(label, Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun TextInputDialog(
    title: String,
    initial: String,
    label: String,
    hint: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(label) },
                    singleLine = singleLine,
                    minLines = if (singleLine) 1 else 3,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(value) }, enabled = value.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun LoginDialog(s: AppSettings, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var user by remember { mutableStateOf(s.authUser) }
    var pass by remember { mutableStateOf(s.authPassword) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("HTTP basic auth") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Only needed if your instance sits behind a reverse proxy that asks for a username and password. Leave empty otherwise.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(user, { user = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    pass, { pass = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(user.trim(), pass) }) { Text("Save") } },
        dismissButton = {
            TextButton(onClick = { onSave("", "") }) { Text("Clear") }
        },
    )
}

@Composable
private fun FiltersDialog(filters: List<String>, onRemove: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filtered communities") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (filters.isEmpty()) {
                    Text("Filter a community from its ⋮ menu to hide its posts from Popular, All and your Home feed.")
                }
                filters.forEach { f ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("r/$f", Modifier.weight(1f))
                        IconButton(onClick = { onRemove(f) }) { Icon(Icons.Filled.Close, "Remove") }
                    }
                    HorizontalDivider()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}
