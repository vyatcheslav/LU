package app.lu.tea

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.util.Base64
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.delay

private val DarkBg = Color(0xFF0D1D16)
private val DarkSurface = Color(0xFF142F25)
private val DarkSurface2 = Color(0xFF1B3A2D)
private val DarkGreen = Color(0xFF789C85)
private val DarkText = Color(0xFFE5EBE5)
private val DarkMuted = Color(0xFF91A198)

private val LightBg = Color(0xFFF0F4F0)
private val LightSurface = Color(0xFFFFFFFF)
private val LightSurface2 = Color(0xFFE2EBE3)
private val LightGreen = Color(0xFF47745B)
private val LightText = Color(0xFF1B2B21)
private val LightMuted = Color(0xFF6D7E72)

data class Tea(
    val id: Long = System.currentTimeMillis(),
    val name: String,
    val type: String,
    val score: Int,
    val shop: String = "",
    val price: String = "",
    val weight: String = "",
    val note: String = "",
    val descriptors: List<String> = emptyList(),
    val method: String = "Пролив",
    val vessel: String = "Гайвань",
    val temp: Int = 90,
    val brewNote: String = "",
    val photos: List<String> = emptyList(),
    val created: Long = System.currentTimeMillis(),
    val repeatPurchase: String = "",
    val country: String = "",
    val region: String = "",
    val factory: String = "",
    val harvestYear: String = "",
    val isGaba: Boolean = false,
    val isAromatized: Boolean = false
)

data class TeaShop(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val logo: String = "",
    val website: String = "",
    val address: String = "",
    val note: String = ""
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(13, 29, 22)
        window.navigationBarColor = android.graphics.Color.rgb(13, 29, 22)
        setContent { LuApp() }
    }
}

private fun moneyValue(value: String): Double? = value.trim().replace(",", ".").toDoubleOrNull()

private fun copyUriToPrivateFiles(context: Context, uri: Uri, folder: String): String? = runCatching {
    val dir = File(context.filesDir, folder).apply { mkdirs() }
    val mime = context.contentResolver.getType(uri).orEmpty()
    val extension = when {
        mime.contains("png") -> ".png"
        mime.contains("webp") -> ".webp"
        mime.contains("gif") -> ".gif"
        else -> ".jpg"
    }
    val file = File(dir, UUID.randomUUID().toString() + extension)
    context.contentResolver.openInputStream(uri)?.use { input -> FileOutputStream(file).use { output -> input.copyTo(output) } }
        ?: error("Не удалось открыть выбранный файл")
    Uri.fromFile(file).toString()
}.getOrNull()

private fun mediaToBackup(context: Context, location: String): JSONObject {
    val uri = Uri.parse(location)
    val bytes = if (uri.scheme == "file") {
        File(uri.path.orEmpty()).readBytes()
    } else {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
    }
    return JSONObject().put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
        .put("name", File(uri.path.orEmpty()).name)
}

private fun restoreMedia(context: Context, value: Any?, folder: String): String {
    if (value is String) return value
    if (value !is JSONObject) return ""
    val encoded = value.optString("data")
    if (encoded.isBlank()) return ""
    val bytes = Base64.decode(encoded, Base64.DEFAULT)
    val dir = File(context.filesDir, folder).apply { mkdirs() }
    val original = value.optString("name", "image.jpg").substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")
    val file = File(dir, UUID.randomUUID().toString() + "_" + original.substringAfterLast('.', "jpg").let { "." + it })
    FileOutputStream(file).use { it.write(bytes) }
    return Uri.fromFile(file).toString()
}

private fun teaToJson(tea: Tea, context: Context? = null): JSONObject {
    val photos = JSONArray()
    tea.photos.forEach { photos.put(if (context == null) it else mediaToBackup(context, it)) }
    return JSONObject()
        .put("id", tea.id).put("name", tea.name).put("type", tea.type).put("score", tea.score)
        .put("shop", tea.shop).put("price", tea.price).put("weight", tea.weight).put("note", tea.note)
        .put("method", tea.method).put("vessel", tea.vessel).put("temp", tea.temp)
        .put("brew", tea.brewNote).put("tags", JSONArray(tea.descriptors))
        .put("photos", photos).put("created", tea.created)
        .put("repeatPurchase", tea.repeatPurchase)
        .put("country", tea.country).put("region", tea.region).put("factory", tea.factory)
        .put("harvestYear", tea.harvestYear).put("isGaba", tea.isGaba)
        .put("isAromatized", tea.isAromatized)
}

private fun jsonToTea(item: JSONObject, context: Context? = null): Tea {
    val photoArray = item.optJSONArray("photos") ?: JSONArray()
    val photos = (0 until photoArray.length()).mapNotNull { index ->
        val v = photoArray.opt(index)
        val location = if (context == null) {
            if (v is JSONObject) "" else v?.toString().orEmpty()
        } else restoreMedia(context, v, "tea-images")
        location.takeIf { it.isNotBlank() }
    }
    val descriptorArray = item.optJSONArray("tags") ?: item.optJSONArray("descriptors") ?: JSONArray()
    val descriptors = (0 until descriptorArray.length()).map { descriptorArray.optString(it) }
    return Tea(
        id = item.optLong("id", System.currentTimeMillis()),
        name = item.optString("name"), type = item.optString("type"), score = item.optInt("score", 80).coerceIn(0, 100),
        shop = item.optString("shop"), price = item.optString("price"), weight = item.optString("weight"),
        note = item.optString("note"), descriptors = descriptors,
        method = item.optString("method", "Пролив"), vessel = item.optString("vessel", "Гайвань"),
        temp = item.optInt("temp", 90).coerceIn(40, 100), brewNote = item.optString("brew"),
        photos = photos, created = item.optLong("created", System.currentTimeMillis()),
        repeatPurchase = item.optString("repeatPurchase"),
        country = item.optString("country"), region = item.optString("region"),
        factory = item.optString("factory"), harvestYear = item.optString("harvestYear"),
        isGaba = item.optBoolean("isGaba", false), isAromatized = item.optBoolean("isAromatized", false)
    )
}

private fun shopToJson(shop: TeaShop, context: Context? = null): JSONObject {
    val logoValue: Any = if (shop.logo.isBlank()) "" else if (context == null) shop.logo else mediaToBackup(context, shop.logo)
    return JSONObject().put("id", shop.id).put("name", shop.name).put("logo", logoValue)
        .put("website", shop.website).put("address", shop.address).put("note", shop.note)
}

private fun jsonToShop(item: JSONObject, context: Context? = null): TeaShop {
    val logoValue = item.opt("logo")
    val logo = if (context == null) {
        if (logoValue is JSONObject) "" else logoValue?.toString().orEmpty()
    } else restoreMedia(context, logoValue, "shop-logos")
    return TeaShop(item.optString("id", UUID.randomUUID().toString()), item.optString("name"), logo,
        item.optString("website"), item.optString("address"), item.optString("note"))
}

private fun writeTeas(teas: List<Tea>): String {
    val array = JSONArray()
    teas.forEach { array.put(teaToJson(it)) }
    return array.toString()
}

private fun readTeas(raw: String): List<Tea> = runCatching {
    val array = JSONArray(raw)
    (0 until array.length()).map { jsonToTea(array.getJSONObject(it)) }
}.getOrDefault(emptyList())

private fun writeShops(shops: List<TeaShop>): String {
    val array = JSONArray()
    shops.forEach { array.put(shopToJson(it)) }
    return array.toString()
}

private fun readShops(raw: String): List<TeaShop> = runCatching {
    val array = JSONArray(raw)
    (0 until array.length()).map { jsonToShop(array.getJSONObject(it)) }
}.getOrDefault(emptyList())

private val teaTypes = listOf("Зелёный", "Белый", "Жёлтый", "Улун", "Шу пуэр", "Шэн пуэр", "Красный", "Чёрный", "Травяной", "Другой")
private val teaTypeColors = listOf(
    Color(0xFF8DAE7F), Color(0xFFD8D5B1), Color(0xFFD4B76C), Color(0xFF9BAA70),
    Color(0xFF92765B), Color(0xFF738D68), Color(0xFFC17A58), Color(0xFF8C6254),
    Color(0xFF799C9B), Color(0xFF9A9F9A)
)

private fun scoreColor(score: Int, light: Boolean): Color = when (score) {
    in 85..100 -> if (light) Color(0xFFB5D2B9) else Color(0xFF86A98F)
    in 70..84 -> if (light) Color(0xFFD0DDB0) else Color(0xFF9BAE7F)
    in 55..69 -> if (light) Color(0xFFE9DFAE) else Color(0xFFC0B98A)
    in 40..54 -> if (light) Color(0xFFEBC4A5) else Color(0xFFC18F70)
    in 20..39 -> if (light) Color(0xFFE7B6B0) else Color(0xFFB87972)
    else -> if (light) Color(0xFFD9A6AA) else Color(0xFF9C6467)
}

@Composable
private fun LuApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lu_catalog", Context.MODE_PRIVATE) }
    var teas by remember { mutableStateOf(readTeas(prefs.getString("teas", "[]").orEmpty())) }
    var shops by remember { mutableStateOf(readShops(prefs.getString("shops", "[]").orEmpty())) }
    var screen by remember { mutableStateOf("catalog") }
    var selected by remember { mutableStateOf<Tea?>(null) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Все") }
    var catalogSortMode by remember { mutableStateOf("none") }
    var lightTheme by remember { mutableStateOf(prefs.getBoolean("light_theme", false)) }
    var lastBackupAt by remember { mutableLongStateOf(prefs.getLong("last_backup_at", 0L)) }
    var customMethods by remember { mutableStateOf(prefs.getString("custom_methods", "").orEmpty().split("|").filter { it.isNotBlank() }) }
    var customVessels by remember { mutableStateOf(prefs.getString("custom_vessels", "").orEmpty().split("|").filter { it.isNotBlank() }) }

    fun persistTeas(value: List<Tea>) {
        teas = value
        prefs.edit().putString("teas", writeTeas(value)).apply()
    }
    fun persistShops(value: List<TeaShop>) {
        shops = value
        prefs.edit().putString("shops", writeShops(value)).apply()
    }
    fun persistMethods(value: List<String>) {
        customMethods = value.distinct()
        prefs.edit().putString("custom_methods", customMethods.joinToString("|")).apply()
    }
    fun persistVessels(value: List<String>) {
        customVessels = value.distinct()
        prefs.edit().putString("custom_vessels", customVessels.joinToString("|")).apply()
    }

    val backupExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                val root = JSONObject()
                    .put("app", "LU")
                    .put("schemaVersion", 3)
                    .put("createdAt", System.currentTimeMillis())
                    .put("lightTheme", lightTheme)
                    .put("customMethods", JSONArray(customMethods))
                    .put("customVessels", JSONArray(customVessels))
                val teaArray = JSONArray()
                teas.forEach { teaArray.put(teaToJson(it, context)) }
                val shopArray = JSONArray()
                shops.forEach { shopArray.put(shopToJson(it, context)) }
                root.put("teas", teaArray).put("shops", shopArray)
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(root.toString(2)) }
                    ?: error("Не удалось записать файл")
            }.onSuccess {
                lastBackupAt = System.currentTimeMillis()
                prefs.edit().putLong("last_backup_at", lastBackupAt).apply()
                Toast.makeText(context, "Резервная копия сохранена", Toast.LENGTH_LONG).show()
            }
                .onFailure { Toast.makeText(context, "Ошибка сохранения: " + it.message, Toast.LENGTH_LONG).show() }
        }
    }
    val backupImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("Не удалось открыть файл")
                val root = JSONObject(content)
                require(root.optString("app") == "LU") { "Файл не является резервной копией LU" }
                val teaArray = root.optJSONArray("teas") ?: JSONArray()
                val shopArray = root.optJSONArray("shops") ?: JSONArray()
                val restoredTeas = (0 until teaArray.length()).map { jsonToTea(teaArray.getJSONObject(it), context) }
                val restoredShops = (0 until shopArray.length()).map { jsonToShop(shopArray.getJSONObject(it), context) }
                persistTeas(restoredTeas)
                persistShops(restoredShops)
                lightTheme = root.optBoolean("lightTheme", false)
                prefs.edit().putBoolean("light_theme", lightTheme).apply()
                val methods = root.optJSONArray("customMethods") ?: JSONArray()
                val vessels = root.optJSONArray("customVessels") ?: JSONArray()
                persistMethods((0 until methods.length()).map { methods.optString(it) })
                persistVessels((0 until vessels.length()).map { vessels.optString(it) })
            }.onSuccess {
                Toast.makeText(context, "Резервная копия восстановлена", Toast.LENGTH_LONG).show()
            }.onFailure {
                Toast.makeText(context, "Не удалось восстановить копию: " + it.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    val bg = if (lightTheme) LightBg else DarkBg
    val surface = if (lightTheme) LightSurface else DarkSurface
    val surface2 = if (lightTheme) LightSurface2 else DarkSurface2
    val accent = if (lightTheme) LightGreen else DarkGreen
    val mainText = if (lightTheme) LightText else DarkText
    val muted = if (lightTheme) LightMuted else DarkMuted

    SideEffect {
        val window = (context as? Activity)?.window
        window?.statusBarColor = if (lightTheme) android.graphics.Color.rgb(240, 244, 240) else android.graphics.Color.rgb(13, 29, 22)
        window?.navigationBarColor = if (lightTheme) android.graphics.Color.rgb(240, 244, 240) else android.graphics.Color.rgb(13, 29, 22)
        window?.decorView?.systemUiVisibility = if (lightTheme) {
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0)
        } else 0
    }

    MaterialTheme(colorScheme = if (lightTheme) lightColorScheme(
        primary = accent, onPrimary = Color.White, background = bg, onBackground = mainText,
        surface = surface, onSurface = mainText, secondary = accent, outline = surface2
    ) else darkColorScheme(
        primary = accent, onPrimary = bg, background = bg, onBackground = mainText,
        surface = surface, onSurface = mainText, secondary = accent, outline = surface2
    )) {
        Scaffold(
            containerColor = bg,
            bottomBar = {
                if (screen == "catalog" || screen == "settings" || screen == "shops") {
                    LuBottomBar(
                        active = screen,
                        light = lightTheme,
                        onCatalog = { screen = "catalog" },
                        onAdd = { selected = null; screen = "form" },
                        onSettings = { screen = "settings" }
                    )
                }
            }
        ) { inner ->
            Box(Modifier.fillMaxSize().padding(inner)) {
                when (screen) {
                    "form" -> TeaFormScreen(
                        initial = selected,
                        shops = shops,
                        methods = listOf("Пролив", "Термос") + customMethods,
                        vessels = listOf("Гайвань", "Чайник", "Исинский чайник", "Термос", "Типот", "Другая") + customVessels,
                        light = lightTheme,
                        onBack = { screen = if (selected == null) "catalog" else "detail" },
                        onShopSaved = { newShop, oldName ->
                            val current = shops.filterNot { it.id == newShop.id } + newShop
                            persistShops(current)
                            if (oldName.isNotBlank() && oldName != newShop.name) {
                                persistTeas(teas.map { if (it.shop == oldName) it.copy(shop = newShop.name) else it })
                                selected = selected?.copy(shop = newShop.name)
                            }
                        },
                        onAddMethod = { persistMethods(customMethods + it) },
                        onAddVessel = { persistVessels(customVessels + it) },
                        onSave = { value ->
                            persistTeas(if (selected == null) teas + value else teas.map { if (it.id == value.id) value else it })
                            selected = value
                            screen = "detail"
                        }
                    )
                    "detail" -> {
                        val tea = selected
                        if (tea == null) screen = "catalog"
                        else TeaDetailScreen(
                            tea = tea,
                            shop = shops.firstOrNull { it.name == tea.shop },
                            light = lightTheme,
                            onBack = { screen = "catalog" },
                            onEdit = { screen = "form" },
                            onDelete = { persistTeas(teas.filterNot { it.id == tea.id }); selected = null; screen = "catalog" }
                        )
                    }
                    "shops" -> ShopManagerScreen(
                        shops = shops,
                        light = lightTheme,
                        onBack = { screen = "settings" },
                        onSave = { value, oldName ->
                            persistShops(shops.filterNot { it.id == value.id } + value)
                            if (oldName.isNotBlank() && oldName != value.name) persistTeas(teas.map { if (it.shop == oldName) it.copy(shop = value.name) else it })
                        },
                        onDelete = { shop ->
                            persistShops(shops.filterNot { it.id == shop.id })
                            persistTeas(teas.map { if (it.shop == shop.name) it.copy(shop = "") else it })
                        }
                    )
                    "settings" -> SettingsScreen(
                        count = teas.size,
                        shopsCount = shops.size,
                        photosCount = teas.sumOf { it.photos.size },
                        lastBackupAt = lastBackupAt,
                        light = lightTheme,
                        onTheme = {
                            lightTheme = it
                            prefs.edit().putBoolean("light_theme", it).apply()
                        },
                        onShops = { screen = "shops" },
                        onExport = { backupExport.launch("LU-backup-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date()) + ".json") },
                        onImport = { backupImport.launch(arrayOf("application/json", "text/json")) }
                    )
                    else -> CatalogScreen(
                        teas = teas, shops = shops, query = query, onQuery = { query = it },
                        filter = filter, onFilter = { filter = it }, sortMode = catalogSortMode,
                        onSortMode = { catalogSortMode = it }, light = lightTheme,
                        onAdd = { selected = null; screen = "form" },
                        onOpen = { selected = it; screen = "detail" }
                    )
                }
            }
        }
    }
}

@Composable
private fun LuBottomBar(active: String, light: Boolean, onCatalog: () -> Unit, onAdd: () -> Unit, onSettings: () -> Unit) {
    val fg = if (light) LightText else DarkText
    val muted = if (light) LightMuted else DarkMuted
    val accent = if (light) LightGreen else DarkGreen
    Row(
        Modifier.fillMaxWidth().background(if (light) LightSurface else DarkBg)
            .navigationBarsPadding().height(68.dp).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onCatalog)) {
                Icon(Icons.Default.BookmarkBorder, null, tint = if (active == "catalog") accent else muted)
                Text("Каталог", color = if (active == "catalog") accent else muted, fontSize = 10.sp)
            }
        }
        FilledIconButton(
            onClick = onAdd, modifier = Modifier.size(54.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = accent, contentColor = if (light) Color.White else DarkBg),
            shape = RoundedCornerShape(18.dp)
        ) { Icon(Icons.Default.Add, null, modifier = Modifier.size(27.dp)) }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onSettings)) {
                Icon(Icons.Default.Settings, null, tint = if (active == "settings" || active == "shops") accent else muted)
                Text("Настройки", color = if (active == "settings" || active == "shops") accent else muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun StatsOverview(teas: List<Tea>, light: Boolean) {
    var expanded by remember { mutableStateOf(true) }
    val main = if (light) LightText else DarkText
    val muted = if (light) LightMuted else DarkMuted
    val surface = if (light) LightSurface else DarkSurface
    val surface2 = if (light) LightSurface2 else DarkSurface2
    val accent = if (light) LightGreen else DarkGreen
    val entries = teaTypes.mapIndexed { index, type ->
        Triple(type, teas.count { it.type == type }, teaTypeColors[index])
    }.filter { it.second > 0 }
    val total = teas.size
    val average = if (total > 0) teas.map { it.score }.average() else 0.0
    val totalPrice = teas.sumOf { moneyValue(it.price) ?: 0.0 }
    val favoriteDescriptor = teas.flatMap { it.descriptors }
        .groupingBy { it }.eachCount().maxByOrNull { it.value }
    val bestTea = teas.maxByOrNull { it.score }

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(18.dp)).background(surface)
            .border(1.dp, surface2.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Статистика коллекции", color = main, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("Записей в коллекции", color = muted, fontSize = 11.sp)
            }
            Text(if (expanded) "Свернуть" else "Показать", color = accent, fontSize = 12.sp)
            Icon(
                if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                null, tint = accent, modifier = Modifier.padding(start = 4.dp)
            )
        }
        if (expanded) {
            Spacer(Modifier.height(12.dp))
            if (total == 0) {
                Text("Добавь первые чаи — здесь появится распределение коллекции и интересные показатели.", color = muted, fontSize = 13.sp, lineHeight = 19.sp)
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val width = 15.dp.toPx()
                            drawArc(
                                color = surface2, startAngle = -90f, sweepAngle = 360f,
                                useCenter = false, style = Stroke(width = width, cap = StrokeCap.Butt)
                            )
                            var start = -90f
                            entries.forEach { (_, count, color) ->
                                val sweep = count.toFloat() / total.toFloat() * 360f
                                drawArc(
                                    color = color, startAngle = start, sweepAngle = sweep,
                                    useCenter = false, style = Stroke(width = width, cap = StrokeCap.Butt)
                                )
                                start += sweep
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(total.toString(), color = main, fontSize = 27.sp, fontWeight = FontWeight.Medium)
                            Text("В КАТАЛОГЕ", color = muted, fontSize = 8.sp, letterSpacing = 0.7.sp)
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Всего в коллекции", color = muted, fontSize = 11.sp)
                        Text(total.toString(), color = main, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                        Text("Категорий: " + entries.size, color = muted, fontSize = 12.sp)
                        bestTea?.let { Text("Лучшая оценка: " + it.name + " · " + it.score, color = accent, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    entries.chunked(2).forEach { rowItems ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            rowItems.forEach { (type, count, color) ->
                                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).background(color, CircleShape))
                                    Text(type, color = muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 6.dp))
                                    Text(count.toString(), color = main, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatTile("Средняя оценка", "%.1f".format(Locale.getDefault(), average), surface2, main, muted)
                    StatTile("Потрачено на чай", "₽" + "%.0f".format(Locale.getDefault(), totalPrice), surface2, main, muted)
                    StatTile("Частый дескриптор", favoriteDescriptor?.key ?: "—", surface2, main, muted)
                    StatTile("Записи с фото", teas.count { it.photos.isNotEmpty() }.toString(), surface2, main, muted)
                }
            }
        }
    }
}

@Composable
private fun StatTile(title: String, value: String, background: Color, main: Color, muted: Color) {
    Column(
        Modifier.widthIn(min = 112.dp, max = 156.dp).clip(RoundedCornerShape(12.dp))
            .background(background).padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(title, color = muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, color = main, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CatalogScreen(
    teas: List<Tea>, shops: List<TeaShop>, query: String, onQuery: (String) -> Unit,
    filter: String, onFilter: (String) -> Unit, sortMode: String, onSortMode: (String) -> Unit,
    light: Boolean, onAdd: () -> Unit, onOpen: (Tea) -> Unit
) {
    val main = if (light) LightText else DarkText
    val muted = if (light) LightMuted else DarkMuted
    val surface = if (light) LightSurface else DarkSurface
    val surface2 = if (light) LightSurface2 else DarkSurface2
    val accent = if (light) LightGreen else DarkGreen
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var filtersExpanded by remember { mutableStateOf(false) }
    var shopDropdownExpanded by remember { mutableStateOf(false) }
    var shopFilter by remember { mutableStateOf("Все магазины") }
    var minScoreFilter by remember { mutableIntStateOf(0) }
    var repeatFilter by remember { mutableStateOf("") }
    var gabaOnly by remember { mutableStateOf(false) }
    var aromatizedOnly by remember { mutableStateOf(false) }

    val isSorted = sortMode != "none"
    val activeAdvancedFilters = (if (shopFilter != "Все магазины") 1 else 0) +
        (if (minScoreFilter > 0) 1 else 0) + (if (repeatFilter.isNotBlank()) 1 else 0) +
        (if (gabaOnly) 1 else 0) + (if (aromatizedOnly) 1 else 0)

    val filtered = teas.filter { tea ->
        val searchable = listOf(
            tea.name, tea.type, tea.shop, tea.note, tea.descriptors.joinToString(" "),
            tea.country, tea.region, tea.factory, tea.harvestYear,
            if (tea.isGaba) "габа gaba gaba tea" else "",
            if (tea.isAromatized) "ароматизированный ароматизация ароматизирован" else "",
            when (tea.repeatPurchase) {
                "yes" -> "повторить повторная покупка"
                "maybe" -> "возможно повторить"
                "no" -> "не брать не повторять"
                else -> ""
            }
        ).joinToString(" ")
        val queryMatches = query.isBlank() || searchable.contains(query.trim(), ignoreCase = true)
        queryMatches &&
            (isSorted || filter == "Все" || tea.type == filter) &&
            (shopFilter == "Все магазины" || tea.shop == shopFilter) &&
            tea.score >= minScoreFilter &&
            (repeatFilter.isBlank() || tea.repeatPurchase == repeatFilter) &&
            (!gabaOnly || tea.isGaba) &&
            (!aromatizedOnly || tea.isAromatized)
    }
    val shown = when (sortMode) {
        "score_desc" -> filtered.sortedByDescending { it.score }
        "score_asc" -> filtered.sortedBy { it.score }
        "date_asc" -> filtered.sortedBy { it.created }
        "date_desc" -> filtered.sortedByDescending { it.created }
        else -> filtered.sortedByDescending { it.created }
    }
    val sortLabel = when (sortMode) {
        "score_desc" -> "Оценка: сначала лучшие"
        "score_asc" -> "Оценка: сначала ниже"
        "date_desc" -> "Дата: сначала новые"
        "date_asc" -> "Дата: сначала старые"
        else -> "Сортировка"
    }
    Column(
        Modifier.fillMaxSize().statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(".357", fontSize = 30.sp, fontWeight = FontWeight.SemiBold, color = main)
                Text("ТВОЯ КОЛЛЕКЦИЯ ЧАЯ", fontSize = 10.sp, letterSpacing = 2.sp, color = muted)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("В каталоге: " + teas.size, color = muted, fontSize = 12.sp)
                Box {
                    TextButton(onClick = { sortMenuExpanded = true }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)) {
                        Text(if (isSorted) "Сортировка: " + sortLabel.substringBefore(":") else "Сортировка", fontSize = 12.sp)
                    }
                    DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                        DropdownMenuItem(text = { Text("Обычный список по категориям") }, onClick = {
                            onSortMode("none"); sortMenuExpanded = false
                        })
                        Divider()
                        DropdownMenuItem(text = { Text("По оценке — сначала лучшие") }, onClick = {
                            onSortMode("score_desc"); sortMenuExpanded = false
                        })
                        DropdownMenuItem(text = { Text("По оценке — сначала ниже") }, onClick = {
                            onSortMode("score_asc"); sortMenuExpanded = false
                        })
                        DropdownMenuItem(text = { Text("По дате — сначала новые") }, onClick = {
                            onSortMode("date_desc"); sortMenuExpanded = false
                        })
                        DropdownMenuItem(text = { Text("По дате — сначала старые") }, onClick = {
                            onSortMode("date_asc"); sortMenuExpanded = false
                        })
                    }
                }
            }
        }

        StatsOverview(teas, light)

        OutlinedTextField(
            value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(56.dp),
            placeholder = { Text("Поиск...", color = muted, maxLines = 1) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = muted) }, singleLine = true,
            shape = RoundedCornerShape(15.dp), colors = textFieldColors(light)
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { filtersExpanded = !filtersExpanded }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                Text(if (filtersExpanded) "Скрыть фильтры" else "Фильтры" + if (activeAdvancedFilters > 0) " · $activeAdvancedFilters" else "", color = accent)
            }
            if (activeAdvancedFilters > 0) {
                TextButton(onClick = {
                    shopFilter = "Все магазины"; minScoreFilter = 0; repeatFilter = ""
                    gabaOnly = false; aromatizedOnly = false
                }, contentPadding = PaddingValues(start = 8.dp, end = 0.dp)) { Text("Сбросить", color = muted, fontSize = 12.sp) }
            }
        }
        if (filtersExpanded) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 3.dp)
                    .clip(RoundedCornerShape(14.dp)).background(surface).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box {
                    TextButton(onClick = { shopDropdownExpanded = true }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                        Text("Магазин: $shopFilter", color = main)
                    }
                    DropdownMenu(expanded = shopDropdownExpanded, onDismissRequest = { shopDropdownExpanded = false }) {
                        DropdownMenuItem(text = { Text("Все магазины") }, onClick = {
                            shopFilter = "Все магазины"; shopDropdownExpanded = false
                        })
                        shops.forEach { shop ->
                            DropdownMenuItem(text = { Text(shop.name) }, onClick = {
                                shopFilter = shop.name; shopDropdownExpanded = false
                            })
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Минимальная оценка: $minScoreFilter", color = main, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { minScoreFilter = 0 }, contentPadding = PaddingValues(0.dp)) { Text("Сбросить", color = muted, fontSize = 11.sp) }
                }
                Slider(
                    value = minScoreFilter.toFloat(), onValueChange = { minScoreFilter = (it / 5f).toInt() * 5 },
                    valueRange = 0f..100f, steps = 19,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = surface2)
                )
                Text("Повторная покупка", color = muted, fontSize = 11.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(repeatFilter == "yes", { repeatFilter = if (repeatFilter == "yes") "" else "yes" }, label = { Text("Повторить") }, colors = chipColors(light))
                    FilterChip(repeatFilter == "maybe", { repeatFilter = if (repeatFilter == "maybe") "" else "maybe" }, label = { Text("Возможно") }, colors = chipColors(light))
                    FilterChip(repeatFilter == "no", { repeatFilter = if (repeatFilter == "no") "" else "no" }, label = { Text("Не брать") }, colors = chipColors(light))
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(gabaOnly, { gabaOnly = !gabaOnly }, label = { Text("ГАБА") }, colors = chipColors(light))
                    FilterChip(aromatizedOnly, { aromatizedOnly = !aromatizedOnly }, label = { Text("Ароматизированный") }, colors = chipColors(light))
                }
            }
        }

        if (!isSorted) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                (listOf("Все") + teaTypes).forEach { type ->
                    FilterChip(filter == type, { onFilter(type) }, label = { Text(type) }, colors = chipColors(light))
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Все категории · единый список", color = muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { onSortMode("none") }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                    Text("Сбросить", fontSize = 12.sp)
                }
            }
        }
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(25.dp)) {
                    Box(Modifier.size(72.dp).clip(CircleShape).background(surface2), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.BookmarkBorder, null, tint = accent, modifier = Modifier.size(32.dp))
                    }
                    Spacer(Modifier.height(17.dp))
                    Text(if (teas.isEmpty()) "Здесь появится твой чай" else "Ничего не найдено", fontSize = 19.sp, color = main)
                    Spacer(Modifier.height(6.dp))
                    Text(if (teas.isEmpty()) "Добавь первый чай в коллекцию .357" else "Измени запрос или фильтры", color = muted, fontSize = 13.sp)
                    Spacer(Modifier.height(17.dp))
                    Button(onAdd, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)) {
                        Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Добавить чай")
                    }
                }
            }
        } else {
            Column(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isSorted) {
                    shown.forEach { tea ->
                        key(tea.id) {
                            TeaRow(tea, shops.firstOrNull { it.name == tea.shop }, light) { onOpen(tea) }
                        }
                    }
                } else {
                    shown.groupBy { it.type.ifBlank { "Без категории" } }.forEach { (type, group) ->
                        key(type) {
                            Text(type.uppercase(), color = muted, fontSize = 10.sp, letterSpacing = 1.6.sp, modifier = Modifier.padding(top = 12.dp))
                            group.forEach { tea ->
                                key(tea.id) {
                                    TeaRow(tea, shops.firstOrNull { it.name == tea.shop }, light) { onOpen(tea) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun accentColorForTea(status: String, light: Boolean): Color = when (status) {
    "yes" -> if (light) Color(0xFF47745B) else Color(0xFF9FC6A7)
    "maybe" -> if (light) Color(0xFF9A7B37) else Color(0xFFD7BD7A)
    else -> if (light) Color(0xFFB26464) else Color(0xFFD29A91)
}

@Composable
private fun TeaRow(tea: Tea, shop: TeaShop?, light: Boolean, onClick: () -> Unit) {
    val text = if (light) LightText else DarkText
    val muted = if (light) LightMuted else DarkMuted
    val surface = if (light) LightSurface else DarkSurface
    val surface2 = if (light) LightSurface2 else DarkSurface2
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(surface).clickable(onClick = onClick).padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (tea.photos.isNotEmpty()) AsyncImage(tea.photos.first(), null, Modifier.size(58.dp).clip(RoundedCornerShape(11.dp)))
        else Box(Modifier.size(58.dp).clip(RoundedCornerShape(11.dp)).background(surface2), contentAlignment = Alignment.Center) {
            Text("茶", color = if (light) LightGreen else DarkGreen, fontSize = 23.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(tea.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (shop?.logo?.isNotBlank() == true) AsyncImage(shop.logo, null, Modifier.size(15.dp).clip(CircleShape))
                Text(
                    listOf(tea.shop, if (tea.weight.isNotBlank()) tea.weight + " г" else "").filter { it.isNotBlank() }.joinToString(" · ").ifBlank { tea.type },
                    fontSize = 12.sp, color = muted, maxLines = 1, modifier = Modifier.padding(start = if (shop?.logo?.isNotBlank() == true) 4.dp else 0.dp)
                )
            }
            if (tea.repeatPurchase.isNotBlank()) {
                Text(
                    when (tea.repeatPurchase) { "yes" -> "Повторить покупку"; "maybe" -> "Возможно"; else -> "Не брать" },
                    fontSize = 10.sp, color = accentColorForTea(tea.repeatPurchase, light)
                )
            }
            val price = moneyValue(tea.price); val weight = moneyValue(tea.weight)
            if (price != null && weight != null && weight > 0) Text("₽" + "%.2f".format(price / weight) + " / г", fontSize = 11.sp, color = if (light) LightGreen else DarkGreen)
        }
        Box(Modifier.width(46.dp).height(42.dp).clip(RoundedCornerShape(10.dp)).background(scoreColor(tea.score, light)), contentAlignment = Alignment.Center) {
            Text(tea.score.toString(), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = if (light) LightText else DarkBg)
        }
    }
}

@Composable
private fun ChoicePill(
    label: String, selected: Boolean, light: Boolean, onClick: () -> Unit, dotColor: Color? = null
) {
    val textColor = if (light) LightText else DarkText
    val muted = if (light) LightMuted else DarkMuted
    val selectedBg = if (light) Color(0xFFDCE8DE) else Color(0xFF244535)
    val normalBg = if (light) LightSurface else DarkSurface
    val borderColor = if (selected) {
        if (light) LightGreen.copy(alpha = 0.75f) else DarkGreen.copy(alpha = 0.8f)
    } else {
        if (light) LightSurface2 else DarkSurface2
    }
    Row(
        Modifier.width(124.dp).height(44.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (selected) selectedBg else normalBg)
            .border(1.dp, borderColor, RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (dotColor != null) {
            Box(Modifier.size(8.dp).background(dotColor, CircleShape))
            Spacer(Modifier.width(7.dp))
        }
        Text(
            label,
            color = if (selected) (if (light) LightGreen else Color(0xFFA9C5B0)) else textColor,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TeaFormScreen(
    initial: Tea?, shops: List<TeaShop>, methods: List<String>, vessels: List<String>, light: Boolean,
    onBack: () -> Unit, onShopSaved: (TeaShop, String) -> Unit, onAddMethod: (String) -> Unit,
    onAddVessel: (String) -> Unit, onSave: (Tea) -> Unit
) {
    val context = LocalContext.current
    val main = if (light) LightText else DarkText
    val muted = if (light) LightMuted else DarkMuted
    val surface2 = if (light) LightSurface2 else DarkSurface2
    val accent = if (light) LightGreen else DarkGreen
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var type by remember { mutableStateOf(initial?.type ?: "Улун") }
    var score by remember { mutableIntStateOf(initial?.score ?: 80) }
    var shopName by remember { mutableStateOf(initial?.shop.orEmpty()) }
    var price by remember { mutableStateOf(initial?.price.orEmpty()) }
    var weight by remember { mutableStateOf(initial?.weight.orEmpty()) }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }
    var tags by remember { mutableStateOf(initial?.descriptors ?: emptyList()) }
    var method by remember { mutableStateOf(initial?.method ?: "Пролив") }
    var vessel by remember { mutableStateOf(initial?.vessel ?: "Гайвань") }
    var temp by remember { mutableIntStateOf(initial?.temp ?: 90) }
    var brew by remember { mutableStateOf(initial?.brewNote.orEmpty()) }
    var customTag by remember { mutableStateOf("") }
    var photos by remember { mutableStateOf(initial?.photos ?: emptyList()) }
    var repeatPurchase by remember { mutableStateOf(initial?.repeatPurchase.orEmpty()) }
    var country by remember { mutableStateOf(initial?.country.orEmpty()) }
    var region by remember { mutableStateOf(initial?.region.orEmpty()) }
    var factory by remember { mutableStateOf(initial?.factory.orEmpty()) }
    var harvestYear by remember { mutableStateOf(initial?.harvestYear.orEmpty()) }
    var isGaba by remember { mutableStateOf(initial?.isGaba ?: false) }
    var isAromatized by remember { mutableStateOf(initial?.isAromatized ?: false) }
    var originExpanded by remember { mutableStateOf(
        !initial?.country.isNullOrBlank() || !initial?.region.isNullOrBlank() ||
        !initial?.factory.isNullOrBlank() || !initial?.harvestYear.isNullOrBlank() ||
        initial?.isGaba == true || initial?.isAromatized == true
    ) }
    var shopDialog by remember { mutableStateOf(false) }
    var editingShop by remember { mutableStateOf<TeaShop?>(null) }
    var customMethodDialog by remember { mutableStateOf(false) }
    var customVesselDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val accepted = uris.take((10 - photos.size).coerceAtLeast(0))
        val copied = accepted.mapNotNull { copyUriToPrivateFiles(context, it, "tea-images") }
        photos = (photos + copied).distinct().take(10)
    }
    val groups = linkedMapOf(
        "Фруктовые" to listOf("Яблоко", "Груша", "Персик", "Абрикос", "Слива", "Вишня", "Цитрус", "Ягоды", "Сухофрукты"),
        "Ореховые" to listOf("Миндаль", "Фундук", "Каштан", "Кешью", "Жареные орехи"),
        "Сладкие" to listOf("Мёд", "Карамель", "Шоколад", "Ваниль", "Бисквит", "Коричневый сахар"),
        "Цветочные" to listOf("Жасмин", "Роза", "Орхидея", "Османтус", "Ромашка"),
        "Растительные" to listOf("Сено", "Свежие листья", "Мята", "Морские водоросли", "Огурец"),
        "Пряные" to listOf("Корица", "Имбирь", "Кардамон", "Гвоздика"),
        "Землистые" to listOf("Древесина", "Земля", "Мокрый лес", "Камфора", "Грибы"),
        "Жареные" to listOf("Тост", "Дым", "Попкорн", "Жжёный сахар"),
        "Ощущения" to listOf("Сладость", "Горчинка", "Кислинка", "Умами", "Терпкость", "Маслянистый", "Долгое послевкусие")
    )

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.Default.ArrowBack, null, tint = main) }
            Text(if (initial == null) "Добавить чай" else "Редактировать чай", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = main)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Field("Название *", name, { name = it }, "Например, Да Хун Пао", light)
            StepSlider("Оценка", score, 0, 100, light, "баллов") { score = it }
            Text("ТИП ЧАЯ", color = muted, fontSize = 11.sp, letterSpacing = 1.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                teaTypes.forEachIndexed { index, option ->
                    ChoicePill(option, type == option, light, { type = option }, teaTypeColors[index])
                }
            }
            Text("ПОВТОРНАЯ ПОКУПКА", color = muted, fontSize = 11.sp, letterSpacing = 1.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoicePill("Повторить", repeatPurchase == "yes", light, { repeatPurchase = if (repeatPurchase == "yes") "" else "yes" })
                ChoicePill("Возможно", repeatPurchase == "maybe", light, { repeatPurchase = if (repeatPurchase == "maybe") "" else "maybe" })
                ChoicePill("Не брать", repeatPurchase == "no", light, { repeatPurchase = if (repeatPurchase == "no") "" else "no" })
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(if (light) LightSurface else DarkSurface).padding(12.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().clickable { originExpanded = !originExpanded },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Происхождение и обработка", color = main, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(
                            if (originExpanded) "Дополнительные сведения о чае" else "Страна, регион, фабрика, год и особенности",
                            color = muted, fontSize = 11.sp
                        )
                    }
                    Icon(
                        if (originExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        null, tint = accent
                    )
                }
                if (originExpanded) {
                    Spacer(Modifier.height(10.dp))
                    Field("Страна", country, { country = it }, "Например, Китай", light)
                    Field("Регион", region, { region = it }, "Например, Юньнань", light)
                    Field("Фабрика", factory, { factory = it }, "Название фабрики или производителя", light)
                    Field("Год", harvestYear, { harvestYear = it }, "Например, 2022", light, keyboardType = KeyboardType.Number)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(isGaba, { isGaba = it }, colors = CheckboxDefaults.colors(checkedColor = accent))
                            Text("ГАБА", color = main, fontSize = 13.sp)
                        }
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(isAromatized, { isAromatized = it }, colors = CheckboxDefaults.colors(checkedColor = accent))
                            Text("Ароматизация", color = main, fontSize = 13.sp)
                        }
                    }
                }
            }
            Text("ЗАМЕТКИ", color = muted, fontSize = 11.sp, letterSpacing = 1.sp)
            OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth().height(108.dp),
                placeholder = { Text("Аромат, вкус, впечатления...", color = muted) },
                colors = textFieldColors(light), shape = RoundedCornerShape(14.dp))
            Text("ДЕСКРИПТОРЫ", color = muted, fontSize = 11.sp, letterSpacing = 1.sp)
            var expandedDescriptorGroup by remember { mutableStateOf<String?>(null) }
            groups.forEach { (group, values) ->
                Box {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(if (light) LightSurface else DarkSurface)
                            .clickable { expandedDescriptorGroup = if (expandedDescriptorGroup == group) null else group }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(group, color = main, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        val selectedCount = values.count { tags.contains(it) }
                        if (selectedCount > 0) Text(selectedCount.toString(), color = accent, fontSize = 12.sp, modifier = Modifier.padding(end = 8.dp))
                        Icon(
                            if (expandedDescriptorGroup == group) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            null, tint = muted
                        )
                    }
                    DropdownMenu(
                        expanded = expandedDescriptorGroup == group,
                        onDismissRequest = { expandedDescriptorGroup = null },
                        modifier = Modifier.heightIn(max = 360.dp)
                    ) {
                        values.forEach { tag ->
                            DropdownMenuItem(
                                text = { Text(tag) },
                                leadingIcon = { Checkbox(checked = tags.contains(tag), onCheckedChange = null) },
                                onClick = { tags = if (tags.contains(tag)) tags - tag else tags + tag }
                            )
                        }
                    }
                }
            }
            if (tags.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.forEach { tag ->
                        AssistChip(
                            onClick = { tags = tags - tag },
                            label = { Text(tag, fontSize = 11.sp) },
                            trailingIcon = { Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp)) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (light) LightSurface2 else DarkSurface2,
                                labelColor = main,
                                trailingIconContentColor = muted
                            )
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(customTag, { customTag = it }, Modifier.weight(1f),
                    label = { Text("Свой дескриптор") }, singleLine = true, colors = textFieldColors(light))
                IconButton(onClick = { if (customTag.isNotBlank()) { tags = tags + customTag.trim(); customTag = "" } }) {
                    Icon(Icons.Default.Add, null, tint = accent)
                }
            }
            Text("МАГАЗИН", color = muted, fontSize = 11.sp, letterSpacing = 1.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(Modifier.weight(1f)) {
                    var expanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                        OutlinedTextField(
                            value = shopName, onValueChange = { shopName = it },
                            modifier = Modifier.fillMaxWidth().menuAnchor(),
                            label = { Text("Выбрать магазин") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                            singleLine = true, colors = textFieldColors(light), shape = RoundedCornerShape(14.dp)
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            shops.forEach { shop ->
                                DropdownMenuItem(
                                    text = { Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (shop.logo.isNotBlank()) AsyncImage(shop.logo, null, Modifier.size(22.dp).clip(CircleShape))
                                        Text(shop.name, modifier = Modifier.padding(start = 7.dp))
                                    } },
                                    onClick = { shopName = shop.name; expanded = false }
                                )
                            }
                            if (shopName.isNotBlank()) DropdownMenuItem(text = { Text("Без магазина") }, onClick = { shopName = ""; expanded = false })
                        }
                    }
                }
                FilledIconButton(onClick = { editingShop = null; shopDialog = true }, colors = IconButtonDefaults.filledIconButtonColors(containerColor = accent, contentColor = Color.White)) {
                    Icon(Icons.Default.Add, "Добавить магазин")
                }
                val selectedShop = shops.firstOrNull { it.name == shopName }
                if (selectedShop != null) IconButton(onClick = { editingShop = selectedShop; shopDialog = true }) { Icon(Icons.Default.Edit, "Редактировать магазин", tint = accent) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Цена, ₽", price, { price = it }, "0", light, Modifier.weight(1f), KeyboardType.Decimal)
                Field("Вес, г", weight, { weight = it }, "0", light, Modifier.weight(1f), KeyboardType.Decimal)
            }
            val p = moneyValue(price); val w = moneyValue(weight)
            if (p != null && w != null && w > 0) Text("Цена за грамм: ₽" + "%.2f".format(p / w), color = accent, fontSize = 13.sp)
            Divider(color = surface2)
            Text("КАК ЗАВАРИВАЛ", color = muted, fontSize = 11.sp, letterSpacing = 1.sp)
            Text("СПОСОБ", color = muted, fontSize = 11.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                methods.distinct().forEach { option -> ChoicePill(option, method == option, light, { method = option }) }
                ChoicePill("＋ Свой", false, light, { customMethodDialog = true })
            }
            Text("ПОСУДА", color = muted, fontSize = 11.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                vessels.distinct().forEach { option -> ChoicePill(option, vessel == option, light, { vessel = option }) }
                ChoicePill("＋ Своя", false, light, { customVesselDialog = true })
            }
            StepSlider("Температура воды", temp, 40, 100, light, "°C") { temp = it }
            Field("Дополнительно", brew, { brew = it }, "Например, 5 г на 100 мл", light)
            Divider(color = surface2)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("ФОТОГРАФИИ", color = muted, fontSize = 11.sp, letterSpacing = 1.sp)
                    Text(photos.size.toString() + " из 10 · первое фото — обложка", color = muted, fontSize = 11.sp)
                }
                OutlinedButton(onClick = { photoPicker.launch(arrayOf("image/*")) }, enabled = photos.size < 10) {
                    Icon(Icons.Default.Add, null); Text("Добавить")
                }
            }
            if (photos.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    photos.forEachIndexed { index, uri ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (light) LightSurface else DarkSurface).padding(7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(uri, null, Modifier.size(58.dp).clip(RoundedCornerShape(9.dp)))
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(if (index == 0) "Обложка" else "Фото " + (index + 1), color = main, fontSize = 12.sp)
                                if (index > 0) TextButton(onClick = {
                                    val mutable = photos.toMutableList()
                                    val value = mutable.removeAt(index)
                                    mutable.add(0, value)
                                    photos = mutable
                                }) { Text("Сделать обложкой", fontSize = 11.sp) }
                            }
                            IconButton(onClick = {
                                if (index > 0) {
                                    val mutable = photos.toMutableList()
                                    val tempValue = mutable[index - 1]; mutable[index - 1] = mutable[index]; mutable[index] = tempValue
                                    photos = mutable
                                }
                            }, enabled = index > 0) { Icon(Icons.Default.KeyboardArrowUp, null, tint = accent) }
                            IconButton(onClick = {
                                if (index < photos.lastIndex) {
                                    val mutable = photos.toMutableList()
                                    val tempValue = mutable[index + 1]; mutable[index + 1] = mutable[index]; mutable[index] = tempValue
                                    photos = mutable
                                }
                            }, enabled = index < photos.lastIndex) { Icon(Icons.Default.KeyboardArrowDown, null, tint = accent) }
                            IconButton(onClick = { photos = photos.filterIndexed { i, _ -> i != index } }) { Icon(Icons.Default.Close, null, tint = Color(0xFFB87972)) }
                        }
                    }
                }
            }
            Text(
                "Добавлено: " + SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.getDefault()).format(Date(initial?.created ?: System.currentTimeMillis())),
                color = muted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 5.dp)
            )
            Spacer(Modifier.height(8.dp))
        }
        Button(onClick = {
            if (name.isNotBlank()) onSave(Tea(
                id = initial?.id ?: System.currentTimeMillis(), name = name.trim(), type = type, score = score,
                shop = shopName.trim(), price = price, weight = weight, note = note, descriptors = tags.distinct(),
                method = method, vessel = vessel, temp = temp, brewNote = brew, photos = photos,
                created = initial?.created ?: System.currentTimeMillis(),
                repeatPurchase = repeatPurchase,
                country = country.trim(), region = region.trim(), factory = factory.trim(),
                harvestYear = harvestYear.trim(), isGaba = isGaba, isAromatized = isAromatized
            ))
        }, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(18.dp).height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White), shape = RoundedCornerShape(15.dp)) {
            Text("Сохранить чай", fontWeight = FontWeight.SemiBold)
        }
    }

    if (shopDialog) {
        ShopEditDialog(
            initial = editingShop, light = light,
            onDismiss = { shopDialog = false },
            onSave = { value ->
                onShopSaved(value, editingShop?.name.orEmpty())
                shopName = value.name
                shopDialog = false
            }
        )
    }
    if (customMethodDialog) CustomValueDialog("Новый способ заваривания", light, { customMethodDialog = false }) {
        onAddMethod(it); method = it; customMethodDialog = false
    }
    if (customVesselDialog) CustomValueDialog("Новый вариант посуды", light, { customVesselDialog = false }) {
        onAddVessel(it); vessel = it; customVesselDialog = false
    }
}

@Composable
private fun StepSlider(title: String, value: Int, minimum: Int, maximum: Int, light: Boolean, unit: String, onChange: (Int) -> Unit) {
    val view = LocalView.current
    var lastHaptic by remember { mutableIntStateOf(value) }
    val accent = if (light) LightGreen else DarkGreen
    val muted = if (light) LightMuted else DarkMuted
    val surface2 = if (light) LightSurface2 else DarkSurface2
    fun update(next: Int, haptic: Boolean = true) {
        val safe = next.coerceIn(minimum, maximum)
        if (safe != value && haptic && safe != lastHaptic) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        lastHaptic = safe
        onChange(safe)
    }
    LaunchedEffect(value) { lastHaptic = value }
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title.uppercase(), color = muted, fontSize = 11.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            Text(value.toString() + " " + unit, color = if (light) LightText else DarkText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { update(value - 1) }, enabled = value > minimum, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Remove, null, tint = if (value > minimum) accent else muted)
            }
            Slider(
                value = value.toFloat(),
                onValueChange = { update(it.toInt()) },
                valueRange = minimum.toFloat()..maximum.toFloat(),
                steps = maximum - minimum - 1,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = surface2,
                    activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent
                )
            )
            IconButton(onClick = { update(value + 1) }, enabled = value < maximum, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Add, null, tint = if (value < maximum) accent else muted)
            }
        }
    }
}

@Composable
private fun TeaDetailScreen(tea: Tea, shop: TeaShop?, light: Boolean, onBack: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val main = if (light) LightText else DarkText
    val muted = if (light) LightMuted else DarkMuted
    val accent = if (light) LightGreen else DarkGreen
    val surface = if (light) LightSurface else DarkSurface
    var confirmDelete by remember { mutableStateOf(false) }
    var timerVisible by remember { mutableStateOf(false) }
    var viewerPhotoIndex by remember { mutableIntStateOf(-1) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onBack) { Icon(Icons.Default.ArrowBack, null, tint = main) }
            Spacer(Modifier.weight(1f))
            IconButton(onEdit) { Icon(Icons.Default.Edit, null, tint = accent) }
            IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, null, tint = Color(0xFFB87972)) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (tea.photos.isNotEmpty()) {
                AsyncImage(
                    model = tea.photos.first(),
                    contentDescription = "Фото чая — открыть галерею",
                    modifier = Modifier.fillMaxWidth().height(270.dp).clickable { viewerPhotoIndex = 0 },
                    contentScale = ContentScale.Crop
                )
                if (tea.photos.size > 1) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tea.photos.drop(1).forEachIndexed { index, photo ->
                            AsyncImage(
                                photo, null,
                                Modifier.size(68.dp).clip(RoundedCornerShape(10.dp)).clickable { viewerPhotoIndex = index + 1 },
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(8.dp))
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
                Text(tea.type.uppercase(), color = accent, fontSize = 11.sp, letterSpacing = 2.sp, modifier = Modifier.padding(top = 16.dp))
                Text(tea.name, fontSize = 30.sp, fontWeight = FontWeight.Medium, lineHeight = 36.sp, color = main)
                Spacer(Modifier.height(20.dp))
                ScoreDisplay(tea.score, light)
                if (tea.repeatPurchase.isNotBlank()) {
                    DetailSection("Повторная покупка", accent)
                    Text(
                        when (tea.repeatPurchase) {
                            "yes" -> "Повторить покупку"
                            "maybe" -> "Возможно, повторить"
                            else -> "Не покупать повторно"
                        },
                        color = main, fontSize = 15.sp
                    )
                }
                if (tea.note.isNotBlank()) {
                    DetailSection("Заметки", accent)
                    Text(tea.note, color = main, fontSize = 15.sp, lineHeight = 23.sp)
                }
                if (tea.descriptors.isNotEmpty()) {
                    DetailSection("Дескрипторы", accent)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tea.descriptors.forEach { tag ->
                            AssistChip({}, label = { Text(tag) }, colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (light) LightSurface2 else DarkSurface2, labelColor = main
                            ))
                        }
                    }
                }
                if (tea.country.isNotBlank() || tea.region.isNotBlank() || tea.factory.isNotBlank() ||
                    tea.harvestYear.isNotBlank() || tea.isGaba || tea.isAromatized) {
                    DetailSection("Происхождение и обработка", accent)
                    listOf(
                        "Страна" to tea.country,
                        "Регион" to tea.region,
                        "Фабрика" to tea.factory,
                        "Год" to tea.harvestYear
                    ).filter { it.second.isNotBlank() }.forEach { (label, value) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Text(label, color = muted, fontSize = 13.sp, modifier = Modifier.width(78.dp))
                            Text(value, color = main, fontSize = 13.sp)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        if (tea.isGaba) AssistChip({}, label = { Text("ГАБА") }, colors = AssistChipDefaults.assistChipColors(containerColor = if (light) LightSurface2 else DarkSurface2, labelColor = main))
                        if (tea.isAromatized) AssistChip({}, label = { Text("Ароматизация") }, colors = AssistChipDefaults.assistChipColors(containerColor = if (light) LightSurface2 else DarkSurface2, labelColor = main))
                    }
                }
                if (tea.shop.isNotBlank()) {
                    DetailSection("Магазин", accent)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (shop?.logo?.isNotBlank() == true) AsyncImage(shop.logo, null, Modifier.size(30.dp).clip(CircleShape))
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(tea.shop, color = main)
                            shop?.address?.takeIf { it.isNotBlank() }?.let { Text(it, color = muted, fontSize = 12.sp) }
                            shop?.website?.takeIf { it.isNotBlank() }?.let { Text(it, color = accent, fontSize = 12.sp) }
                        }
                    }
                    shop?.note?.takeIf { it.isNotBlank() }?.let { Text(it, color = muted, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp)) }
                }
                if (tea.price.isNotBlank() || tea.weight.isNotBlank()) {
                    DetailSection("Стоимость и вес", accent)
                    Text("Цена: " + tea.price.ifBlank { "—" } + " ₽   Вес: " + tea.weight.ifBlank { "—" } + " г", color = main)
                    val price = moneyValue(tea.price); val weight = moneyValue(tea.weight)
                    if (price != null && weight != null && weight > 0) Text("₽" + "%.2f".format(price / weight) + " / г", color = accent)
                }
                DetailSection("Как заваривал", accent)
                Text(tea.method + " · " + tea.vessel + " · " + tea.temp + " °C", color = main)
                if (tea.brewNote.isNotBlank()) Text(tea.brewNote, color = muted, modifier = Modifier.padding(top = 5.dp))
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { timerVisible = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Запустить таймер заваривания", color = accent)
                }
                DetailSection("Добавлено", accent)
                Text(SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.getDefault()).format(Date(tea.created)), color = muted, fontSize = 12.sp)
                Spacer(Modifier.height(30.dp))
            }
        }
    }
    if (viewerPhotoIndex >= 0 && viewerPhotoIndex < tea.photos.size) {
        Dialog(
            onDismissRequest = { viewerPhotoIndex = -1 },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                AsyncImage(
                    model = tea.photos[viewerPhotoIndex],
                    contentDescription = "Фото чая",
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 56.dp),
                    contentScale = ContentScale.Fit
                )
                Row(
                    Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${viewerPhotoIndex + 1} / ${tea.photos.size}", color = Color.White, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewerPhotoIndex = -1 }) { Text("Закрыть", color = Color.White) }
                }
                if (tea.photos.size > 1) {
                    Row(
                        Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { viewerPhotoIndex = (viewerPhotoIndex - 1).coerceAtLeast(0) }, enabled = viewerPhotoIndex > 0) {
                            Text("‹ Назад", color = Color.White)
                        }
                        TextButton(onClick = { viewerPhotoIndex = (viewerPhotoIndex + 1).coerceAtMost(tea.photos.lastIndex) }, enabled = viewerPhotoIndex < tea.photos.lastIndex) {
                            Text("Далее ›", color = Color.White)
                        }
                    }
                }
            }
        }
    }
    if (timerVisible) BrewTimerDialog(light = light, onDismiss = { timerVisible = false })
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить чай?", color = main) },
            text = { Text("Запись «" + tea.name + "» будет удалена из каталога. Отменить это действие нельзя.", color = muted) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Удалить", color = Color(0xFFB87972)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена", color = accent) } },
            containerColor = surface
        )
    }
}

@Composable
private fun BrewTimerDialog(light: Boolean, onDismiss: () -> Unit) {
    val main = if (light) LightText else DarkText
    val muted = if (light) LightMuted else DarkMuted
    val accent = if (light) LightGreen else DarkGreen
    val view = LocalView.current
    var duration by remember { mutableIntStateOf(30) }
    var remaining by remember { mutableIntStateOf(30) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running && remaining > 0) {
            delay(1000)
            if (remaining > 1) {
                remaining -= 1
            } else {
                remaining = 0
                running = false
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
        }
    }

    AlertDialog(
        onDismissRequest = { running = false; onDismiss() },
        title = { Text("Таймер заваривания", color = main) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "%02d:%02d".format(remaining / 60, remaining % 60),
                    color = main, fontSize = 42.sp, fontWeight = FontWeight.Light
                )
                Text(if (remaining == 0) "Время вышло" else if (running) "Идёт отсчёт" else "Выбери длительность", color = muted, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(15, 30, 45, 60, 90, 120).forEach { seconds ->
                        FilterChip(
                            selected = duration == seconds,
                            onClick = { running = false; duration = seconds; remaining = seconds },
                            label = { Text(if (seconds < 60) "${seconds}с" else "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}") }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { running = false; remaining = (remaining - 5).coerceAtLeast(5); duration = remaining }) { Text("− 5 сек.", color = accent) }
                    TextButton(onClick = { running = false; remaining = duration; } ) { Text("Сброс", color = muted) }
                    TextButton(onClick = { running = false; remaining = (remaining + 5).coerceAtMost(600); duration = remaining }) { Text("+ 5 сек.", color = accent) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (running) running = false
                else {
                    if (remaining <= 0) remaining = duration
                    running = true
                }
            }) { Text(if (running) "Пауза" else "Старт", color = accent) }
        },
        dismissButton = { TextButton(onClick = { running = false; onDismiss() }) { Text("Закрыть", color = muted) } },
        containerColor = if (light) LightSurface else DarkSurface
    )
}

@Composable
private fun ScoreDisplay(score: Int, light: Boolean) {
    val main = if (light) LightText else DarkText
    val muted = if (light) LightMuted else DarkMuted
    val track = if (light) LightSurface2 else DarkSurface2
    val fraction = (score.coerceIn(0, 100) / 100f)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(score.toString(), fontSize = 58.sp, fontWeight = FontWeight.Light, color = main, lineHeight = 64.sp)
        Text("ОЦЕНКА ИЗ 100", color = muted, fontSize = 10.sp, letterSpacing = 2.sp)
        Spacer(Modifier.height(15.dp))
        BoxWithConstraints(
            Modifier.fillMaxWidth(0.86f).height(9.dp).clip(CircleShape)
        ) {
            val fullWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
            Box(Modifier.fillMaxSize().background(track))
            if (score > 0) {
                Box(
                    Modifier.fillMaxHeight().fillMaxWidth(fraction)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFFD45F62),
                                    Color(0xFFE18D63),
                                    Color(0xFFE0C36E),
                                    Color(0xFFB5C875),
                                    Color(0xFF62A982)
                                ),
                                startX = 0f,
                                endX = fullWidthPx
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun DetailSection(title: String, accent: Color) {
    Text(title.uppercase(), color = accent, fontSize = 11.sp, letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 22.dp, bottom = 9.dp))
}

@Composable
private fun SettingsScreen(
    count: Int, shopsCount: Int, photosCount: Int, lastBackupAt: Long,
    light: Boolean, onTheme: (Boolean) -> Unit,
    onShops: () -> Unit, onExport: () -> Unit, onImport: () -> Unit
) {
    val main = if (light) LightText else DarkText
    val muted = if (light) LightMuted else DarkMuted
    val surface = if (light) LightSurface else DarkSurface
    val accent = if (light) LightGreen else DarkGreen
    var confirmRestore by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(22.dp)) {
        Text("Настройки", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = main)
        Spacer(Modifier.height(8.dp))
        Text(".357 · Tea collection", color = accent, fontSize = 16.sp)
        Text(count.toString() + " записей · " + shopsCount + " магазинов", color = muted, modifier = Modifier.padding(top = 5.dp))
        Spacer(Modifier.height(22.dp))
        SettingsCard("ВНЕШНИЙ ВИД", surface, muted) {
            Row(Modifier.fillMaxWidth().clickable { onTheme(!light) }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Светлая тема", color = main, fontSize = 15.sp)
                    Text(if (light) "Сейчас включена" else "Сейчас включена тёмная тема", color = muted, fontSize = 12.sp)
                }
                Switch(checked = light, onCheckedChange = onTheme)
            }
        }
        SettingsCard("КОЛЛЕКЦИЯ", surface, muted) {
            Row(Modifier.fillMaxWidth().clickable(onClick = onShops).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Store, null, tint = accent)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Магазины", color = main, fontSize = 15.sp)
                    Text("Логотипы, адреса, сайты и заметки", color = muted, fontSize = 12.sp)
                }
                Text(shopsCount.toString(), color = muted)
            }
        }
        SettingsCard("РЕЗЕРВНОЕ КОПИРОВАНИЕ", surface, muted) {
            Row(Modifier.fillMaxWidth().clickable(onClick = onExport).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CloudUpload, null, tint = accent)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Сохранить резервную копию", color = main, fontSize = 14.sp)
                    Text("Чаи, фотографии, магазины и настройки", color = muted, fontSize = 12.sp)
                }
            }
            Divider(color = if (light) LightSurface2 else DarkSurface2)
            Row(Modifier.fillMaxWidth().clickable { confirmRestore = true }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CloudDownload, null, tint = accent)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Восстановить из копии", color = main, fontSize = 14.sp)
                    Text("Текущая коллекция будет заменена", color = muted, fontSize = 12.sp)
                }
            }
        }
        Text(
            if (lastBackupAt > 0L) "Последняя копия: " + SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.getDefault()).format(Date(lastBackupAt))
            else "Резервная копия ещё не создавалась",
            color = muted, fontSize = 11.sp, modifier = Modifier.padding(start = 3.dp, top = 8.dp)
        )
        Text("$photosCount фотографий в коллекции", color = muted, fontSize = 11.sp, modifier = Modifier.padding(start = 3.dp, top = 3.dp))
        SettingsCard("О ПРИЛОЖЕНИИ", surface, muted) {
            Text(".357", color = main, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text("Личный каталог чая · версия 1.4.0", color = muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            Text("Данные хранятся на устройстве. Резервную копию можно сохранить в файл и перенести на другое устройство.", color = muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 9.dp))
        }
    }
    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text("Восстановить резервную копию?", color = main) },
            text = { Text("Текущая коллекция будет заменена данными из выбранного файла. Перед продолжением убедись, что сохранил актуальную копию.", color = muted) },
            confirmButton = {
                TextButton(onClick = { confirmRestore = false; onImport() }) { Text("Выбрать копию", color = accent) }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text("Отмена", color = muted) } },
            containerColor = surface
        )
    }
}

@Composable
private fun SettingsCard(title: String, surface: Color, muted: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(title, color = muted, fontSize = 10.sp, letterSpacing = 1.3.sp, modifier = Modifier.padding(bottom = 7.dp, start = 2.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(surface).padding(horizontal = 14.dp, vertical = 8.dp), content = content)
    }
}

@Composable
private fun ShopManagerScreen(
    shops: List<TeaShop>, light: Boolean, onBack: () -> Unit,
    onSave: (TeaShop, String) -> Unit, onDelete: (TeaShop) -> Unit
) {
    var editing by remember { mutableStateOf<TeaShop?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<TeaShop?>(null) }
    val main = if (light) LightText else DarkText
    val muted = if (light) LightMuted else DarkMuted
    val surface = if (light) LightSurface else DarkSurface
    val accent = if (light) LightGreen else DarkGreen
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.Default.ArrowBack, null, tint = main) }
            Text("Магазины", fontSize = 21.sp, fontWeight = FontWeight.SemiBold, color = main, modifier = Modifier.weight(1f))
            FilledIconButton(onClick = { editing = null; showDialog = true }, colors = IconButtonDefaults.filledIconButtonColors(containerColor = accent)) {
                Icon(Icons.Default.Add, null, tint = Color.White)
            }
        }
        if (shops.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Store, null, tint = muted, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Пока нет магазинов", color = main)
                    Text("Добавляй их при создании чая или здесь", color = muted, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shops, key = { it.id }) { shop ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(surface).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (shop.logo.isNotBlank()) AsyncImage(shop.logo, null, Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)))
                        else Box(Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(if (light) LightSurface2 else DarkSurface2), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Store, null, tint = accent)
                        }
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(shop.name, color = main, fontWeight = FontWeight.Medium)
                            Text(listOf(shop.address, shop.website).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { shop.note }, color = muted, fontSize = 11.sp, maxLines = 2)
                        }
                        IconButton(onClick = { editing = shop; showDialog = true }) { Icon(Icons.Default.Edit, null, tint = accent) }
                        IconButton(onClick = { deleting = shop }) { Icon(Icons.Default.Delete, null, tint = Color(0xFFB87972)) }
                    }
                }
            }
        }
    }
    if (showDialog) ShopEditDialog(editing, light, { showDialog = false }) {
        onSave(it, editing?.name.orEmpty()); showDialog = false
    }
    deleting?.let { shop ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Удалить магазин?", color = main) },
            text = { Text("У чая, связанного с этим магазином, поле магазина будет очищено.", color = muted) },
            confirmButton = { TextButton(onClick = { onDelete(shop); deleting = null }) { Text("Удалить", color = Color(0xFFB87972)) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Отмена", color = accent) } },
            containerColor = surface
        )
    }
}

@Composable
private fun ShopEditDialog(initial: TeaShop?, light: Boolean, onDismiss: () -> Unit, onSave: (TeaShop) -> Unit) {
    val context = LocalContext.current
    val main = if (light) LightText else DarkText
    val muted = if (light) LightMuted else DarkMuted
    val accent = if (light) LightGreen else DarkGreen
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var website by remember { mutableStateOf(initial?.website.orEmpty()) }
    var address by remember { mutableStateOf(initial?.address.orEmpty()) }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }
    var logo by remember { mutableStateOf(initial?.logo.orEmpty()) }
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) copyUriToPrivateFiles(context, uri, "shop-logos")?.let { logo = it }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новый магазин" else "Магазин", color = main) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (logo.isNotBlank()) AsyncImage(logo, null, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)))
                    else Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(if (light) LightSurface2 else DarkSurface2), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Image, null, tint = accent)
                    }
                    TextButton(onClick = { logoPicker.launch(arrayOf("image/*")) }) { Text("Выбрать логотип", color = accent) }
                    if (logo.isNotBlank()) TextButton(onClick = { logo = "" }) { Text("Убрать", color = muted) }
                }
                OutlinedTextField(name, { name = it }, label = { Text("Название *") }, singleLine = true, colors = textFieldColors(light))
                OutlinedTextField(website, { website = it }, label = { Text("Сайт или ссылка") }, singleLine = true, colors = textFieldColors(light))
                OutlinedTextField(address, { address = it }, label = { Text("Адрес") }, singleLine = true, colors = textFieldColors(light))
                OutlinedTextField(note, { note = it }, label = { Text("Заметка") }, colors = textFieldColors(light), minLines = 2)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) onSave(TeaShop(initial?.id ?: UUID.randomUUID().toString(), name.trim(), logo, website.trim(), address.trim(), note.trim()))
            }, enabled = name.isNotBlank()) { Text("Сохранить", color = accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = muted) } }
    )
}

@Composable
private fun CustomValueDialog(title: String, light: Boolean, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value, { value = it }, label = { Text("Название") }, singleLine = true, colors = textFieldColors(light)) },
        confirmButton = { TextButton(onClick = { if (value.isNotBlank()) onSave(value.trim()) }, enabled = value.isNotBlank()) { Text("Добавить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun Field(
    label: String, value: String, onChange: (String) -> Unit, placeholder: String, light: Boolean,
    modifier: Modifier = Modifier, keyboardType: KeyboardType = KeyboardType.Text
) {
    val muted = if (light) LightMuted else DarkMuted
    Column(modifier) {
        Text(label, color = muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp))
        OutlinedTextField(
            value, onChange, Modifier.fillMaxWidth(),
            placeholder = { Text(placeholder, color = muted) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            colors = textFieldColors(light), shape = RoundedCornerShape(14.dp)
        )
    }
}

@Composable
private fun textFieldColors(light: Boolean) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = if (light) LightGreen else DarkGreen,
    unfocusedBorderColor = if (light) LightSurface2 else DarkSurface2,
    focusedTextColor = if (light) LightText else DarkText,
    unfocusedTextColor = if (light) LightText else DarkText,
    cursorColor = if (light) LightGreen else DarkGreen,
    focusedLabelColor = if (light) LightGreen else DarkGreen,
    unfocusedLabelColor = if (light) LightMuted else DarkMuted
)

@Composable
private fun chipColors(light: Boolean) = FilterChipDefaults.filterChipColors(
    selectedContainerColor = if (light) LightSurface2 else DarkSurface2,
    selectedLabelColor = if (light) LightText else DarkText,
    containerColor = if (light) LightSurface else DarkSurface,
    labelColor = if (light) LightMuted else DarkMuted
)
