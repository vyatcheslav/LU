package app.lu.tea

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import org.json.JSONArray
import org.json.JSONObject

private val Bg = Color(0xFF0D1D16)
private val Surface = Color(0xFF142F25)
private val Surface2 = Color(0xFF1B3A2D)
private val Green = Color(0xFF789C85)
private val MainText = Color(0xFFE5EBE5)
private val Muted = Color(0xFF91A198)

data class Tea(
    val id: Long = System.currentTimeMillis(), val name: String, val type: String, val score: Int,
    val shop: String = "", val price: String = "", val weight: String = "", val note: String = "",
    val descriptors: List<String> = emptyList(), val method: String = "Пролив", val vessel: String = "Гайвань",
    val temp: Int = 90, val brewNote: String = "", val photos: List<String> = emptyList(),
    val created: Long = System.currentTimeMillis()
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(13, 29, 22)
        window.navigationBarColor = android.graphics.Color.rgb(13, 29, 22)
        setContent { LuApp() }
    }
}

@Composable
private fun LuApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lu_catalog", 0) }
    var teas by remember { mutableStateOf(readTeas(prefs.getString("teas", "[]").orEmpty())) }
    var screen by remember { mutableStateOf("catalog") }
    var selected by remember { mutableStateOf<Tea?>(null) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Все") }
    val shops = teas.map { it.shop }.filter { it.isNotBlank() }.distinct().sorted()
    fun save(items: List<Tea>) { teas = items; prefs.edit().putString("teas", writeTeas(items)).apply() }

    MaterialTheme(colorScheme = darkColorScheme(primary = Green, onPrimary = Bg, background = Bg, onBackground = MainText, surface = Surface, onSurface = MainText, secondary = Green, outline = Surface2)) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
            when (screen) {
                "form" -> TeaForm(selected, shops, onBack = { screen = if (selected == null) "catalog" else "detail" }, onSave = { value ->
                    save(if (selected == null) teas + value else teas.map { if (it.id == value.id) value else it })
                    selected = value; screen = "detail"
                })
                "detail" -> {
                    val tea = selected
                    if (tea == null) screen = "catalog" else TeaDetail(tea, { screen = "catalog" }, { screen = "form" }, {
                        save(teas.filterNot { it.id == tea.id }); selected = null; screen = "catalog"
                    })
                }
                "settings" -> SettingsScreen(teas.size)
                else -> Catalog(teas, query, { query = it }, filter, { filter = it }, { selected = null; screen = "form" }, { selected = it; screen = "detail" }, { screen = "settings" })
            }
        }
    }
}

private fun writeTeas(teas: List<Tea>): String {
    val arr = JSONArray()
    teas.forEach { t ->
        val o = JSONObject()
        o.put("id", t.id); o.put("name", t.name); o.put("type", t.type); o.put("score", t.score)
        o.put("shop", t.shop); o.put("price", t.price); o.put("weight", t.weight); o.put("note", t.note)
        o.put("method", t.method); o.put("vessel", t.vessel); o.put("temp", t.temp); o.put("brew", t.brewNote); o.put("created", t.created)
        o.put("tags", JSONArray(t.descriptors)); o.put("photos", JSONArray(t.photos)); arr.put(o)
    }
    return arr.toString()
}
private fun readTeas(raw: String): List<Tea> = runCatching {
    val arr = JSONArray(raw)
    (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        fun strings(key: String) = o.optJSONArray(key)?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
        Tea(o.optLong("id"), o.optString("name"), o.optString("type"), o.optInt("score", 80),
            o.optString("shop"), o.optString("price"), o.optString("weight"), o.optString("note"),
            strings("tags"), o.optString("method", "Пролив"), o.optString("vessel", "Гайвань"),
            o.optInt("temp", 90), o.optString("brew"), strings("photos"), o.optLong("created"))
    }
}.getOrDefault(emptyList())

private val teaTypes = listOf("Зелёный", "Белый", "Жёлтый", "Улун", "Шу пуэр", "Шэн пуэр", "Красный", "Чёрный", "Травяной", "Другой")
private fun scoreColor(s: Int) = when (s) {
    in 85..100 -> Color(0xFF86A98F); in 70..84 -> Color(0xFF9BAE7F); in 55..69 -> Color(0xFFC0B98A)
    in 40..54 -> Color(0xFFC18F70); in 20..39 -> Color(0xFFB87972); else -> Color(0xFF9C6467)
}
@Composable private fun textFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Green, unfocusedBorderColor = Surface2, focusedTextColor = MainText,
    unfocusedTextColor = MainText, cursorColor = Green, focusedLabelColor = Green, unfocusedLabelColor = Muted
)
@Composable private fun chips() = FilterChipDefaults.filterChipColors(selectedContainerColor = Surface2, selectedLabelColor = MainText, containerColor = Surface, labelColor = Muted)

@Composable
private fun Catalog(teas: List<Tea>, query: String, onQuery: (String) -> Unit, filter: String, onFilter: (String) -> Unit,
                    onAdd: () -> Unit, onOpen: (Tea) -> Unit, onSettings: () -> Unit) {
    val shown = teas.filter { (filter == "Все" || it.type == filter) && it.name.contains(query, true) }.sortedByDescending { it.created }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 17.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("LU", fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                Text("ТВОЯ КОЛЛЕКЦИЯ ЧАЯ", fontSize = 10.sp, letterSpacing = 2.sp, color = Muted)
            }
            Text(teas.size.toString() + " чаёв", color = Muted, fontSize = 13.sp)
        }
        OutlinedTextField(query, onQuery, Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            placeholder = { Text("Найти чай", color = Muted) }, leadingIcon = { Icon(Icons.Default.Search, null, tint = Muted) },
            singleLine = true, shape = RoundedCornerShape(15.dp), colors = textFieldColors())
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 11.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            (listOf("Все") + teaTypes).forEach { t -> FilterChip(filter == t, { onFilter(t) }, label = { Text(t) }, colors = chips()) }
        }
        if (shown.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(25.dp)) {
                    Box(Modifier.size(72.dp).clip(CircleShape).background(Surface2), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.BookmarkBorder, null, tint = Green, modifier = Modifier.size(32.dp))
                    }
                    Spacer(Modifier.height(17.dp))
                    Text(if (teas.isEmpty()) "Здесь появится твой чай" else "Ничего не найдено", fontSize = 19.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(if (teas.isEmpty()) "Добавь первый чай в коллекцию LU" else "Измени запрос или фильтр", color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(17.dp))
                    Button(onAdd, colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Bg)) {
                        Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Добавить чай")
                    }
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shown.groupBy { it.type.ifBlank { "Без категории" } }.forEach { (type, group) ->
                    item(key = "header-" + type) { Text(type.uppercase(), color = Muted, fontSize = 10.sp, letterSpacing = 1.6.sp, modifier = Modifier.padding(top = 12.dp)) }
                    items(group, key = { it.id }) { tea -> TeaRow(tea) { onOpen(tea) } }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(Bg).navigationBarsPadding().padding(horizontal = 30.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.BookmarkBorder, null, tint = Green); Text("Каталог", fontSize = 10.sp, color = Green)
            }
            FilledIconButton(onAdd, Modifier.size(54.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Green, contentColor = Bg), shape = RoundedCornerShape(18.dp)) {
                Icon(Icons.Default.Add, null, Modifier.size(27.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onSettings)) {
                Icon(Icons.Default.Settings, null, tint = Muted); Text("Настройки", fontSize = 10.sp, color = Muted)
            }
        }
    }
}

@Composable private fun TeaRow(t: Tea, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface).clickable(onClick = onClick).padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
        if (t.photos.isNotEmpty()) AsyncImage(t.photos.first(), null, Modifier.size(58.dp).clip(RoundedCornerShape(11.dp)))
        else Box(Modifier.size(58.dp).clip(RoundedCornerShape(11.dp)).background(Surface2), contentAlignment = Alignment.Center) { Text("茶", color = Green, fontSize = 23.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(t.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOf(t.shop, if (t.weight.isNotBlank()) t.weight + " г" else "").filter { it.isNotBlank() }.joinToString(" · ").ifBlank { t.type }, fontSize = 12.sp, color = Muted, maxLines = 1)
            val p = t.price.toDoubleOrNull(); val w = t.weight.toDoubleOrNull()
            if (p != null && w != null && w > 0) Text("₽" + "%.2f".format(p / w) + " / г", fontSize = 11.sp, color = Green)
        }
        Box(Modifier.width(46.dp).height(42.dp).clip(RoundedCornerShape(10.dp)).background(scoreColor(t.score)), contentAlignment = Alignment.Center) {
            Text(t.score.toString(), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Bg)
        }
    }
}

@Composable
private fun TeaForm(initial: Tea?, shops: List<String>, onBack: () -> Unit, onSave: (Tea) -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var type by remember { mutableStateOf(initial?.type ?: "Улун") }
    var score by remember { mutableFloatStateOf((initial?.score ?: 80).toFloat()) }
    var shop by remember { mutableStateOf(initial?.shop.orEmpty()) }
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
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val added = uris.take((10 - photos.size).coerceAtLeast(0))
        added.forEach { runCatching { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        photos = (photos + added.map { it.toString() }).distinct().take(10)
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
            IconButton(onBack) { Icon(Icons.Default.ArrowBack, null, tint = MainText) }
            Text(if (initial == null) "Добавить чай" else "Редактировать чай", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Field("Название *", name, { name = it }, "Например, Да Хун Пао")
            Text("ОЦЕНКА · " + score.toInt(), color = Muted, fontSize = 11.sp, letterSpacing = 1.sp)
            Slider(score, { score = it }, valueRange = 0f..100f, steps = 99, colors = SliderDefaults.colors(thumbColor = Green, activeTrackColor = Green, inactiveTrackColor = Surface2))
            Text("ТИП ЧАЯ", color = Muted, fontSize = 11.sp, letterSpacing = 1.sp)
            teaTypes.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { option -> FilterChip(type == option, { type = option }, label = { Text(option, fontSize = 11.sp) }, colors = chips()) }
                }
            }
            Text("ЗАМЕТКИ", color = Muted, fontSize = 11.sp, letterSpacing = 1.sp)
            OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth().height(108.dp), placeholder = { Text("Аромат, вкус, впечатления...", color = Muted) }, colors = textFieldColors(), shape = RoundedCornerShape(14.dp))
            Text("ДЕСКРИПТОРЫ", color = Muted, fontSize = 11.sp, letterSpacing = 1.sp)
            groups.forEach { (group, values) ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(group, color = Muted, fontSize = 12.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        values.forEach { tag -> FilterChip(tags.contains(tag), { tags = if (tags.contains(tag)) tags - tag else tags + tag }, label = { Text(tag, fontSize = 11.sp) }, colors = chips()) }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(customTag, { customTag = it }, Modifier.weight(1f), label = { Text("Свой дескриптор") }, singleLine = true, colors = textFieldColors())
                IconButton(onClick = { if (customTag.isNotBlank()) { tags = tags + customTag.trim(); customTag = "" } }) { Icon(Icons.Default.Add, null, tint = Green) }
            }
            Text("МАГАЗИН", color = Muted, fontSize = 11.sp, letterSpacing = 1.sp)
            OutlinedTextField(shop, { shop = it }, Modifier.fillMaxWidth(), label = { Text("Название магазина") }, singleLine = true, colors = textFieldColors())
            if (shops.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                shops.forEach { value -> FilterChip(shop == value, { shop = value }, label = { Text(value) }, colors = chips()) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Цена, ₽", price, { price = it }, "0", Modifier.weight(1f), KeyboardType.Decimal)
                Field("Вес, г", weight, { weight = it }, "0", Modifier.weight(1f), KeyboardType.Decimal)
            }
            val p = price.toDoubleOrNull(); val w = weight.toDoubleOrNull()
            if (p != null && w != null && w > 0) Text("Цена за грамм: ₽" + "%.2f".format(p / w), color = Green, fontSize = 13.sp)
            Divider(color = Surface2)
            Text("КАК ЗАВАРИВАЛ", color = Muted, fontSize = 11.sp, letterSpacing = 1.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Пролив", "Термос").forEach { v -> FilterChip(method == v, { method = v }, label = { Text(v) }, colors = chips()) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("Гайвань", "Чайник", "Исинский чайник", "Термос", "Типот", "Другая").forEach { v ->
                    FilterChip(vessel == v, { vessel = v }, label = { Text(v, fontSize = 11.sp) }, colors = chips())
                }
            }
            TemperaturePicker(temp, { temp = it })
            Field("Дополнительно", brew, { brew = it }, "Например, 5 г на 100 мл")
            Divider(color = Surface2)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("ФОТОГРАФИИ", color = Muted, fontSize = 11.sp, letterSpacing = 1.sp); Text(photos.size.toString() + " из 10", color = Muted, fontSize = 11.sp) }
                OutlinedButton(onClick = { picker.launch(arrayOf("image/*")) }, enabled = photos.size < 10) { Icon(Icons.Default.Add, null); Text("Добавить") }
            }
            if (photos.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                photos.forEachIndexed { index, uri ->
                    Column(Modifier.width(78.dp)) {
                        AsyncImage(uri, null, Modifier.size(78.dp).clip(RoundedCornerShape(10.dp)))
                        Text(if (index == 0) "Обложка" else "Удалить", color = Muted, fontSize = 10.sp,
                            modifier = Modifier.fillMaxWidth().clickable { photos = photos.filterIndexed { i, _ -> i != index } }, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Button(onClick = {
            if (name.isNotBlank()) onSave(Tea(
                id = initial?.id ?: System.currentTimeMillis(), name = name.trim(), type = type, score = score.toInt(),
                shop = shop.trim(), price = price, weight = weight, note = note, descriptors = tags.distinct(),
                method = method, vessel = vessel, temp = temp, brewNote = brew, photos = photos,
                created = initial?.created ?: System.currentTimeMillis()
            ))
        }, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(18.dp).height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Bg), shape = RoundedCornerShape(15.dp)) {
            Text("Сохранить чай", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun TemperaturePicker(temp: Int, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text("ТЕМПЕРАТУРА ВОДЫ", color = Muted, fontSize = 11.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(220.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(90.dp)) {
                Text(temp.toString() + "°", fontSize = 34.sp, fontWeight = FontWeight.Light, color = MainText)
                Text("ЦЕЛЬСИЯ", fontSize = 9.sp, letterSpacing = 1.5.sp, color = Muted)
            }
            Box(Modifier.width(48.dp).height(190.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)).background(
                    Brush.verticalGradient(listOf(Color(0xFF6D9E91), Color(0xFF477E70), Color(0xFF9A927F)))
                ))
                Slider(temp.toFloat(), { onChange(it.toInt().coerceIn(40, 100)) }, valueRange = 40f..100f, steps = 59,
                    modifier = Modifier.width(190.dp).height(42.dp).graphicsLayer { rotationZ = 270f },
                    colors = SliderDefaults.colors(thumbColor = Color(0xFFE5EBE5), activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent,
                        activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent))
            }
            Column(Modifier.padding(start = 14.dp).height(190.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Text("100°", color = Muted, fontSize = 11.sp); Text("80°", color = Muted, fontSize = 11.sp)
                Text("60°", color = Muted, fontSize = 11.sp); Text("40°", color = Muted, fontSize = 11.sp)
            }
        }
        Text("Потяни маркер, чтобы установить температуру", color = Muted, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun TeaDetail(tea: Tea, onBack: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.Default.ArrowBack, null, tint = MainText) }
            Spacer(Modifier.weight(1f))
            IconButton(onEdit) { Icon(Icons.Default.Edit, null, tint = Green) }
            IconButton(onDelete) { Icon(Icons.Default.Delete, null, tint = Color(0xFFB87972)) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            if (tea.photos.isNotEmpty()) {
                AsyncImage(tea.photos.first(), null, Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(18.dp)))
                if (tea.photos.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tea.photos.drop(1).forEach { AsyncImage(it, null, Modifier.size(66.dp).clip(RoundedCornerShape(10.dp))) }
                }
                Spacer(Modifier.height(16.dp))
            }
            Text(tea.type.uppercase(), color = Green, fontSize = 11.sp, letterSpacing = 2.sp)
            Text(tea.name, fontSize = 30.sp, fontWeight = FontWeight.Medium, lineHeight = 36.sp)
            Spacer(Modifier.height(22.dp))
            Box(Modifier.size(116.dp).clip(CircleShape).background(scoreColor(tea.score)), contentAlignment = Alignment.Center) {
                Text(tea.score.toString(), fontSize = 47.sp, fontWeight = FontWeight.Light, color = Bg)
            }
            if (tea.note.isNotBlank()) { DetailSection("Заметки"); Text(tea.note, color = MainText, fontSize = 15.sp, lineHeight = 23.sp) }
            if (tea.descriptors.isNotEmpty()) {
                DetailSection("Дескрипторы")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tea.descriptors.forEach { AssistChip({}, label = { Text(it) }, colors = AssistChipDefaults.assistChipColors(containerColor = Surface2, labelColor = MainText)) }
                }
            }
            if (tea.shop.isNotBlank()) { DetailSection("Магазин"); Text(tea.shop, color = MainText) }
            if (tea.price.isNotBlank() || tea.weight.isNotBlank()) {
                DetailSection("Стоимость и вес")
                Text("Цена: " + tea.price.ifBlank { "—" } + " ₽   Вес: " + tea.weight.ifBlank { "—" } + " г", color = MainText)
                val p = tea.price.toDoubleOrNull(); val w = tea.weight.toDoubleOrNull()
                if (p != null && w != null && w > 0) Text("₽" + "%.2f".format(p / w) + " / г", color = Green)
            }
            DetailSection("Как заваривал")
            Text(tea.method + " · " + tea.vessel + " · " + tea.temp + " °C", color = MainText)
            if (tea.brewNote.isNotBlank()) Text(tea.brewNote, color = Muted, modifier = Modifier.padding(top = 5.dp))
            Spacer(Modifier.height(30.dp))
        }
    }
}
@Composable private fun DetailSection(title: String) {
    Text(title.uppercase(), color = Green, fontSize = 11.sp, letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 22.dp, bottom = 9.dp))
}
@Composable private fun SettingsScreen(count: Int) {
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(22.dp)) {
        Text("Настройки", fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(25.dp)); Text("LU · Tea collection", color = Green, fontSize = 17.sp)
        Text(count.toString() + " записей в каталоге", color = Muted, modifier = Modifier.padding(top = 5.dp))
        Spacer(Modifier.height(24.dp)); Text("Все записи хранятся локально на устройстве.", color = Muted, fontSize = 14.sp)
        Text("Резервное копирование будет добавлено в следующем обновлении.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
    }
}
@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, placeholder: String,
                  modifier: Modifier = Modifier, keyboardType: KeyboardType = KeyboardType.Text) {
    Column(modifier) {
        Text(label, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp))
        OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), placeholder = { Text(placeholder, color = Muted) },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = keyboardType), colors = textFieldColors(), shape = RoundedCornerShape(14.dp))
    }
}
