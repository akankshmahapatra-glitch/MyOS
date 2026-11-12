package se.myos.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import se.myos.app.AppViewModel
import se.myos.app.Route
import se.myos.app.data.Food
import se.myos.app.data.FoodEntry
import se.myos.app.data.FoodSource
import se.myos.app.data.Meal
import se.myos.app.data.NutritionTarget
import se.myos.app.food.FoodApi
import se.myos.app.food.Scanner
import se.myos.app.logic.Fmt
import se.myos.app.logic.Nutrition
import java.time.LocalDate
import kotlin.math.roundToInt

// =============================================================================================
// Track → Food: the day's intake by meal
// =============================================================================================

@Composable
fun FoodSection(vm: AppViewModel) {
    val context = LocalContext.current
    val h = LocalHaptics.current
    val d = vm.data
    val day = vm.day
    val today = LocalDate.now()
    var picked by remember { mutableStateOf<Pair<Food, Meal>?>(null) }
    var editing by remember { mutableStateOf<FoodEntry?>(null) }

    fun scan(meal: Meal) = Scanner.scan(context, { code ->
        vm.lookupBarcode(code, { picked = it to meal }) { missing -> vm.message = "Not in Open Food Facts yet. Add it once and it's saved."; vm.push(Route.FoodCreate(missing, meal, day)) }
    }) { vm.message = it }

    val routines = vm.training?.routines ?: emptyList()
    val burn = remember(d, routines) { se.myos.app.logic.Insights.burn(d, routines) }
    var showMath by remember { mutableStateOf(false) }

    ScreenList {
        item {
            PageMeta(relDay(day, today)) {
                IconButton(onClick = { h.tick(); vm.push(Route.Nutrition) }) { Icon(Icons.Outlined.Tune, "Targets", tint = C.Text2) }
                IconButton(onClick = { h.tick(); scan(Nutrition.mealNow()) }) { Icon(Icons.Outlined.QrCodeScanner, "Scan barcode", tint = C.Text) }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { h.tick(); vm.day = day.minusDays(1) }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Previous day", tint = C.Text2) }
                Text(Fmt.weekday(day), style = MaterialTheme.typography.titleSmall, color = C.Text, modifier = Modifier.weight(1f))
                if (day != today) Text("Today", style = MaterialTheme.typography.labelMedium, color = C.Food, modifier = Modifier.clickable { h.tick(); vm.day = today }.padding(8.dp))
                IconButton(onClick = { h.tick(); vm.day = day.plusDays(1) }, enabled = day.isBefore(today)) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Next day", tint = if (day.isBefore(today)) C.Text2 else C.Text3.copy(alpha = 0.3f))
                }
            }
        }
        item { FoodHero(vm, day) }
        // The quickest way in: opens Add food on the meal that fits the time of day (breakfast before 10:30,
        // lunch before 15:00, dinner before 21:00, then snacks). The meal can still be changed there.
        item {
            val m = Nutrition.mealNow()
            PrimaryButton("Add food · ${m.label.lowercase()}", Modifier.fillMaxWidth(), color = C.Food) { h.tick(); vm.push(Route.FoodAdd(m, day)) }
        }
        // Where the target comes from, in one line; tap for the full working.
        if (burn != null) item {
            Column(Modifier.fillMaxWidth().clickable { h.tick(); showMath = !showMath }.padding(horizontal = 4.dp)) {
                val src = if (burn.measured != null) "measured burn" else "estimated burn"
                val bal = burn.target?.let { it - burn.used }
                Text(
                    "Target ${Nutrition.kcal(d.nutrition.kcal.toDouble())} = $src ${Nutrition.kcal(burn.used.toDouble())}" +
                        (bal?.let { if (it < -50) " − ${-it} deficit" else if (it > 50) " + $it surplus" else "" } ?: "") +
                        if (d.settings.autoNutrition && d.bodyGoal != null) " · follows your plan" else "",
                    style = MaterialTheme.typography.bodySmall, color = C.Text2,
                )
                Text(if (showMath) "Hide the working" else "How is this worked out?", style = MaterialTheme.typography.labelMedium, color = C.Food)
            }
        }
        if (burn != null && showMath) item { BurnCard(burn) }
        Meal.values().forEach { meal ->
            item(key = "meal-" + meal.name) {
                MealCard(vm, meal, day, onAdd = { h.tick(); vm.push(Route.FoodAdd(meal, day)) }, onEdit = { editing = it })
            }
        }
        item { WeekKcal(vm) }
    }

    picked?.let { (f, m) -> AmountSheet(vm, f, m, day, onDismiss = { picked = null }) { picked = null } }
    editing?.let { e -> EntrySheet(vm, e) { editing = null } }
}

fun mealColor(m: Meal): Color = when (m) {
    Meal.BREAKFAST -> C.Breakfast
    Meal.LUNCH -> C.Lunch
    Meal.DINNER -> C.Dinner
    Meal.SNACK -> C.Snack
}

/**
 * The day's calorie budget as one bar split by meal (where the calories came from), the number left,
 * and protein, carbs and fat as columns with their share of calories.
 */
@Composable
fun FoodHero(vm: AppViewModel, day: LocalDate, onClick: (() -> Unit)? = null) {
    val d = vm.data
    val t = d.nutrition
    val tot = Nutrition.day(d, day)
    val left = t.kcal - tot.kcal
    val over = left < 0
    val byMeal = Meal.values().map { m -> m to Nutrition.of(Nutrition.meal(d, day, m)).kcal }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(C.Surface)
            .border(1.dp, C.Outline, RoundedCornerShape(24.dp))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(if (over) "Over budget" else "Calories left", style = MaterialTheme.typography.labelSmall, color = if (over) C.Bad else C.Text3)
                Row(verticalAlignment = Alignment.Bottom) {
                    CountUp(kotlin.math.abs(left), MaterialTheme.typography.displayMedium, if (over) C.Bad else C.Text)
                    Spacer(Modifier.width(6.dp))
                    Text("calories", style = MaterialTheme.typography.titleSmall, color = C.Text3, modifier = Modifier.padding(bottom = 8.dp))
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${Nutrition.kcal(tot.kcal)} eaten", style = MaterialTheme.typography.titleSmall, color = C.Text)
                Text("of ${Nutrition.kcal(t.kcal.toDouble())}", style = MaterialTheme.typography.bodySmall, color = C.Text3)
            }
        }
        // Budget bar: one block per meal, each split into carbs / protein / fat by calories. Grey is what's left.
        val max = maxOf(t.kcal.toDouble(), tot.kcal)
        val grow = animateIn(1f, 1200)
        val meals = Meal.values().map { m -> m to Nutrition.of(Nutrition.meal(d, day, m)) }.filter { it.second.kcal > 0 }
        Canvas(Modifier.fillMaxWidth().height(22.dp)) {
            val r = CornerRadius(6.dp.toPx())
            val gap = 3.dp.toPx()
            drawRoundRect(C.Surface3, size = size, cornerRadius = r)
            var x = 0f
            meals.forEach { (_, mt) ->
                val w = (mt.kcal / max * size.width).toFloat() * grow
                val parts = listOf(mt.carbs * 4 to C.Carbs, mt.protein * 4 to C.Protein, mt.fat * 9 to C.FatMacro)
                val sum = parts.sumOf { it.first }.coerceAtLeast(1.0)
                val inner = (w - gap).coerceAtLeast(1f)
                // clip each meal block to rounded corners by drawing the parts inside a rounded path
                val path = androidx.compose.ui.graphics.Path().apply {
                    addRoundRect(androidx.compose.ui.geometry.RoundRect(x, 0f, x + inner, size.height, r))
                }
                clipPath(path) {
                    var px = x
                    parts.forEach { (kc, c) ->
                        val pw = (kc / sum * inner).toFloat()
                        drawRect(Brush.verticalGradient(gradColors(c)), Offset(px, 0f), Size(pw, size.height))
                        px += pw
                    }
                }
                x += w
            }
            if (over) {
                val tx = (t.kcal / max * size.width).toFloat()
                drawLine(Color.White, Offset(tx, -2f), Offset(tx, size.height + 2f), 3f)
            }
        }
        // meal names under their blocks
        if (meals.isNotEmpty()) Row(Modifier.fillMaxWidth()) {
            meals.forEach { (m, mt) ->
                Column(Modifier.weight(mt.kcal.toFloat().coerceAtLeast(1f))) {
                    Text(when (m) { Meal.BREAKFAST -> "Breakfast"; Meal.LUNCH -> "Lunch"; Meal.DINNER -> "Dinner"; Meal.SNACK -> "Snacks" },
                        style = MaterialTheme.typography.labelSmall, color = C.Text2, maxLines = 1, overflow = TextOverflow.Clip)
                    Text(Nutrition.kcal(mt.kcal), style = MaterialTheme.typography.labelSmall, color = C.Text3, maxLines = 1, overflow = TextOverflow.Clip)
                }
            }
            val rest = (max - tot.kcal).toFloat()
            if (rest > 1f) Spacer(Modifier.weight(rest))
        } else Text("Nothing logged yet", style = MaterialTheme.typography.labelSmall, color = C.Text3)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("Carbs" to C.Carbs, "Protein" to C.Protein, "Fat" to C.FatMacro, "Left" to C.Surface3).forEach { (l, c) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (c == C.Surface3) SolidColor(c) else grad(c)))
                    Spacer(Modifier.width(5.dp))
                    Text(l, style = MaterialTheme.typography.labelSmall, color = C.Text3)
                }
            }
        }
        Hairline()
        val kc = tot.kcal.coerceAtLeast(1.0)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MacroTile("Protein", tot.protein, t.protein.toDouble(), tot.protein * 4 / kc, C.Protein)
            MacroTile("Carbs", tot.carbs, t.carbs?.toDouble(), tot.carbs * 4 / kc, C.Carbs)
            MacroTile("Fat", tot.fat, t.fat?.toDouble(), tot.fat * 9 / kc, C.FatMacro)
        }
    }
}

/** One macro: grams, target, its share of today's calories, and a vertical fill. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.MacroTile(label: String, g: Double, target: Double?, share: Double, color: Color) {
    val pct = if (target != null && target > 0) (g / target) else null
    Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
        Box(Modifier.width(6.dp).height(46.dp).clip(RoundedCornerShape(3.dp)).background(C.Surface3), contentAlignment = Alignment.BottomCenter) {
            val f = animateIn((pct ?: share).coerceIn(0.0, 1.0).toFloat(), 1100)
            if (f > 0f) Box(Modifier.fillMaxWidth().fillMaxHeight(f).clip(RoundedCornerShape(3.dp)).background(Brush.verticalGradient(gradColors(color).reversed())))
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = C.Text3)
            CountUp(g, MaterialTheme.typography.titleMedium, format = { "${it.roundToInt()} g" })
            Text(if (target != null) "of ${target.roundToInt()} g" else "eaten", style = MaterialTheme.typography.labelSmall, color = if (pct != null && pct >= 1.0) C.Good else C.Text3)
        }
    }
}

@Composable
private fun MealCard(vm: AppViewModel, meal: Meal, day: LocalDate, onAdd: () -> Unit, onEdit: (FoodEntry) -> Unit) {
    val h = LocalHaptics.current
    val entries = Nutrition.meal(vm.data, day, meal)
    val tot = Nutrition.of(entries)
    val yesterday = Nutrition.meal(vm.data, day.minusDays(1), meal)
    var naming by remember { mutableStateOf(false) }
    VCard(padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(meal.label, style = MaterialTheme.typography.titleMedium, color = C.Text)
                Text(if (entries.isEmpty()) "Nothing yet" else "${Nutrition.kcal(tot.kcal)} cal · ${tot.protein.roundToInt()} g protein",
                    style = MaterialTheme.typography.bodySmall, color = C.Text3)
            }
            Box(Modifier.size(34.dp).clip(CircleShape).background(grad(C.Food)).clickable(onClick = onAdd), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Add, "Add to ${meal.label}", tint = C.OnAccent, modifier = Modifier.size(20.dp))
            }
        }
        entries.forEach { e ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onEdit(e) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.name, style = MaterialTheme.typography.bodyMedium, color = C.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${e.grams.roundToInt()} g · P ${e.protein.roundToInt()} · C ${e.carbs.roundToInt()} · F ${e.fat.roundToInt()}", style = MaterialTheme.typography.bodySmall, color = C.Text3)
                }
                Text(Nutrition.kcal(e.kcal), style = MaterialTheme.typography.titleSmall, color = C.Text2)
            }
        }
        if (entries.isEmpty() && yesterday.isNotEmpty()) {
            Text("Same as yesterday (${Nutrition.kcal(Nutrition.of(yesterday).kcal)} cal)", style = MaterialTheme.typography.labelMedium, color = C.Food,
                modifier = Modifier.clickable { h.confirm(); vm.copyMeal(meal, day.minusDays(1), day) })
        }
        if (entries.size >= 2) {
            Text("Save as recipe", style = MaterialTheme.typography.labelMedium, color = C.Text2,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { h.tick(); naming = true }.padding(vertical = 4.dp))
        }
    }
    if (naming) RecipeNameDialog(meal.label, onDismiss = { naming = false }) { name ->
        vm.saveRecipe(name, meal, day); naming = false; vm.message = "Saved \"$name\". Find it under Recipes when you add food."
    }
}

/** Last 7 days of calories against the target. */
@Composable
private fun WeekKcal(vm: AppViewModel) {
    val d = vm.data
    val today = LocalDate.now()
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val vals = days.map { Nutrition.day(d, it).kcal }
    val target = d.nutrition.kcal.toDouble()
    val avg = Nutrition.average(d, days)
    VCard {
        Row {
            Text("Last 7 days", style = MaterialTheme.typography.titleSmall, color = C.Text, modifier = Modifier.weight(1f))
            Text(avg?.let { "avg ${Nutrition.kcal(it.kcal)} cal · ${it.protein.roundToInt()} g protein" } ?: "", style = MaterialTheme.typography.bodySmall, color = C.Text3)
        }
        val max = maxOf(vals.maxOrNull() ?: 0.0, target * 1.15).toFloat()
        val grow = animateIn(1f, 1100)
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val slot = size.width / vals.size
            val bw = slot * 0.55f
            vals.forEachIndexed { i, v ->
                val bh = (v / max * size.height).toFloat() * grow
                val x = slot * i + (slot - bw) / 2
                drawRoundRect(C.Surface3, Offset(x, 0f), Size(bw, size.height), CornerRadius(5.dp.toPx()))
                if (bh > 0) drawRoundRect(
                    Brush.verticalGradient(gradColors(if (v > target * 1.05) C.Bad else C.Food), startY = size.height - bh, endY = size.height),
                    Offset(x, size.height - bh), Size(bw, bh), CornerRadius(5.dp.toPx()),
                )
            }
            val ly = (size.height - target / max * size.height).toFloat()
            drawLine(C.Text3, Offset(0f, ly), Offset(size.width, ly), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
        }
        Row {
            days.forEach { Text(Fmt.weekday(it).take(2), style = MaterialTheme.typography.labelSmall, color = C.Text3, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        }
    }
}

// =============================================================================================
// Add food: scan, search, recent, favourites
// =============================================================================================

@Composable
fun FoodAddScreen(vm: AppViewModel, meal0: Meal, date: LocalDate) {
    val context = LocalContext.current
    val h = LocalHaptics.current
    var meal by remember { mutableStateOf(meal0) }
    var picked by remember { mutableStateOf<Food?>(null) }
    var recipe by remember { mutableStateOf<se.myos.app.data.Recipe?>(null) }
    val q = vm.foodQuery
    fun quick(f: Food, g: Double) { h.confirm(); vm.logFood(f, g, meal, date); vm.message = "Added ${g.roundToInt()} g to ${meal.label.lowercase()}." }
    DisposableEffect(Unit) { vm.prepareFoodDatabases(); onDispose { vm.clearFoodSearch() } }

    fun scan() = Scanner.scan(context, { code ->
        vm.lookupBarcode(code, { picked = it }) { missing -> vm.message = "Not in Open Food Facts yet. Add it once and it's saved."; vm.push(Route.FoodCreate(missing, meal, date)) }
    }) { vm.message = it }

    Column(Modifier.fillMaxSize()) {
        TopBar("Add food", onBack = { vm.pop() }, subtitle = "${meal.label} · ${relDay(date)}")
        ScreenList(bottom = 40.dp) {
            item { Segmented(Meal.values().toList(), meal, { it.label }, color = { mealColor(it) }) { h.tick(); meal = it } }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(grad(C.Food)).clickable { h.heavy(); scan() }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.QrCodeScanner, null, tint = C.OnAccent, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Scan barcode", style = MaterialTheme.typography.titleMedium, color = C.OnAccent)
                            Text("Millions of products", style = MaterialTheme.typography.bodySmall, color = C.OnAccent.copy(alpha = 0.85f))
                        }
                    }
                    Column(
                        Modifier.clip(RoundedCornerShape(18.dp)).background(C.Surface).border(1.dp, C.Outline, RoundedCornerShape(18.dp))
                            .clickable { h.tick(); vm.push(Route.FoodCreate(null, meal, date)) }.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Outlined.Add, null, tint = C.Text, modifier = Modifier.size(28.dp))
                        Text("Create", style = MaterialTheme.typography.labelMedium, color = C.Text2)
                    }
                }
            }
            item {
                Field("Search foods", q, { vm.searchFood(it) }, placeholder = "chicken breast, havregryn, Oatly…")
                if (vm.foodDbStatus.isNotBlank()) Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!vm.foodDbStatus.startsWith("Couldn't")) { CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = C.Food); Spacer(Modifier.width(8.dp)) }
                    Text(vm.foodDbStatus, style = MaterialTheme.typography.bodySmall, color = if (vm.foodDbStatus.startsWith("Couldn't")) C.Ok else C.Text2)
                }
            }
            if (vm.lookingUp) item { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = C.Food); Spacer(Modifier.width(8.dp)); Text("Looking up…", color = C.Text2, style = MaterialTheme.typography.bodySmall) } }

            if (q.trim().length < 2) {
                val fav = vm.favoriteFoods()
                val recent = vm.recentFoods()
                val recipes = vm.data.recipes
                if (recipes.isNotEmpty()) {
                    item { SectionTitle("Recipes") }
                    items(recipes, key = { "rcp-" + it.id }) { r -> RecipeRow(r) { h.tick(); recipe = r } }
                }
                if (fav.isNotEmpty()) {
                    item { SectionTitle("Favourites") }
                    items(fav, key = { "fav-" + it.id }) { f -> FoodRow(vm, f, onQuick = { quick(f, it) }) { picked = f } }
                }
                if (recent.isNotEmpty()) {
                    item { SectionTitle("Recent") }
                    items(recent.filter { r -> fav.none { it.id == r.id } }, key = { "rec-" + it.id }) { f -> FoodRow(vm, f, onQuick = { quick(f, it) }) { picked = f } }
                }
                if (fav.isEmpty() && recent.isEmpty()) item {
                    Text("Scan a barcode, or search in English or Swedish. Spelling doesn't have to be exact. Everything you log is saved here for next time.",
                        style = MaterialTheme.typography.bodySmall, color = C.Text3)
                }
            } else {
                if (vm.myHits.isNotEmpty()) {
                    item { SectionTitle("Your foods") }
                    items(vm.myHits, key = { "my-" + it.id }) { f -> FoodRow(vm, f) { picked = f } }
                }
                item { SourceTitle("Basic foods · USDA and Livsmedelsverket", !vm.foodDbReady && vm.foodDbStatus.isNotBlank() && !vm.foodDbStatus.startsWith("Couldn't")) }
                if (vm.basicHits.isEmpty()) item {
                    Text(if (vm.foodDbReady) "No close matches. Try a simpler word, like \"rice\" or \"ris\"." else "The basic-food lists are still loading.",
                        style = MaterialTheme.typography.bodySmall, color = C.Text3)
                }
                items(vm.basicHits, key = { b -> b.food?.let { "usda-" + it.sourceId } ?: ("livs-" + b.livs!!.nummer) }) { b ->
                    BasicRow(b) {
                        h.tick()
                        val f = b.food
                        if (f != null) picked = f else vm.openLivs(b.livs!!, b.english) { picked = it }
                    }
                }
                item { SourceTitle("Products · Open Food Facts", vm.searchingOff) }
                vm.offCorrected?.let { c -> item { Text("Also searched for \"$c\"", style = MaterialTheme.typography.bodySmall, color = C.Text3) } }
                when {
                    vm.offFailed -> item {
                        Column {
                            Text("Open Food Facts didn't answer (it's sometimes busy).", style = MaterialTheme.typography.bodySmall, color = C.Ok)
                            Text("Try again", style = MaterialTheme.typography.labelLarge, color = C.Food, modifier = Modifier.clickable { vm.searchFood(q) }.padding(vertical = 6.dp))
                        }
                    }
                    !vm.searchingOff && vm.offResults.isEmpty() && q.trim().length >= 3 -> item {
                        Text("No products found. Scanning the barcode is the most reliable way for packaged food.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
                    }
                    else -> {}
                }
                items(vm.offResults, key = { "off-" + (it.barcode ?: it.name) }) { f -> FoodRow(vm, f) { picked = f } }
            }
        }
    }
    picked?.let { f -> AmountSheet(vm, f, meal, date, onDismiss = { picked = null }) { picked = null; vm.message = "Added to ${meal.label.lowercase()}." } }
    recipe?.let { r -> RecipeSheet(vm, r, meal, date) { recipe = null } }
}

@Composable
private fun SourceTitle(text: String, loading: Boolean) {
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = C.Text3, modifier = Modifier.weight(1f))
        if (loading) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = C.Text3)
    }
}

@Composable
private fun BasicRow(b: AppViewModel.BasicHit, onClick: () -> Unit) {
    VCard(padding = 12.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(b.title, style = MaterialTheme.typography.bodyMedium, color = C.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val f = b.food
                Text(listOfNotNull(b.sub, if (f != null) "P ${f.protein.roundToInt()} · C ${f.carbs.roundToInt()} · F ${f.fat.roundToInt()} per 100 g" else null,
                    if (f != null) "USDA" else "Livsmedelsverket").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = C.Text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val f = b.food
            if (f != null) Column(horizontalAlignment = Alignment.End) {
                Text(Nutrition.kcal(f.kcal), style = MaterialTheme.typography.titleSmall, color = C.Text)
                Text("cal", style = MaterialTheme.typography.labelSmall, color = C.Text3)
            } else Pill("per 100 g", C.Text3)
        }
    }
}

@Composable
private fun FoodRow(vm: AppViewModel, f: Food, onQuick: ((Double) -> Unit)? = null, onClick: () -> Unit) {
    val last = if (onQuick != null) vm.lastGrams(f) else null
    VCard(padding = 12.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(f.name, style = MaterialTheme.typography.bodyMedium, color = C.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(f.brand.takeIf { it.isNotBlank() }, "P ${f.protein.roundToInt()} · C ${f.carbs.roundToInt()} · F ${f.fat.roundToInt()} per 100 g").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = C.Text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Nutrition.kcal(f.kcal), style = MaterialTheme.typography.titleSmall, color = C.Text)
                Text("cal", style = MaterialTheme.typography.labelSmall, color = C.Text3)
            }
            if (vm.isFavorite(f)) { Spacer(Modifier.width(6.dp)); Icon(Icons.Outlined.Star, null, tint = C.Carbs, modifier = Modifier.size(16.dp)) }
            // One tap to add the same amount as last time.
            if (last != null && onQuick != null) {
                Spacer(Modifier.width(10.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(C.Food.copy(alpha = 0.16f)).clickable { onQuick(last) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Add, "Add ${last.roundToInt()} g", tint = C.Food, modifier = Modifier.size(15.dp))
                    Text("${last.roundToInt()} g", style = MaterialTheme.typography.labelMedium, color = C.Food)
                }
            }
        }
    }
}

// =============================================================================================
// Amount: how much, with live numbers
// =============================================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmountSheet(vm: AppViewModel, f: Food, meal0: Meal, date: LocalDate, onDismiss: () -> Unit, onAdded: () -> Unit) {
    val h = LocalHaptics.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Starts at what you had last time, then one portion, then 100 g.
    val last = remember(f) { vm.lastGrams(f) }
    var grams by remember(f) { mutableStateOf(Fmt.one(last ?: f.servingG ?: 100.0).removeSuffix(".0")) }
    var meal by remember { mutableStateOf(meal0) }
    val g = Fmt.num(grams)
    val k = (g ?: 0.0) / 100.0
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = C.Surface, dragHandle = null) {
        Column(Modifier.fillMaxWidth().padding(18.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(f.name, style = MaterialTheme.typography.titleLarge, color = C.Text)
                    Text(listOfNotNull(f.brand.takeIf { it.isNotBlank() }, f.source.label).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = C.Text3)
                }
                val fav = vm.isFavorite(f)
                IconButton(onClick = { h.tick(); vm.toggleFavorite(f) }) {
                    Icon(if (fav) Icons.Outlined.Star else Icons.Outlined.StarBorder, "Favourite", tint = if (fav) C.Carbs else C.Text3)
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(grad(C.Food)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(Nutrition.kcal(f.kcal * k), style = MaterialTheme.typography.displaySmall, color = C.OnAccent)
                    Text("calories", style = MaterialTheme.typography.labelMedium, color = C.OnAccent.copy(alpha = 0.85f))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Protein ${(f.protein * k).roundToInt()} g", style = MaterialTheme.typography.labelLarge, color = C.OnAccent)
                    Text("Carbs ${(f.carbs * k).roundToInt()} g", style = MaterialTheme.typography.labelLarge, color = C.OnAccent)
                    Text("Fat ${(f.fat * k).roundToInt()} g", style = MaterialTheme.typography.labelLarge, color = C.OnAccent)
                }
            }
            Field("Amount", grams, { grams = it }, suffix = "g", number = true)
            val opts = buildList {
                last?.let { add(it) }
                f.servingG?.let { if (it != last) add(it) }
                addAll(listOf(50.0, 100.0, 150.0, 200.0, 300.0).filter { it != f.servingG && it != last })
            }
            ChoiceRow(opts, g, { v ->
                when (v) {
                    last -> "Last time · ${v.roundToInt()} g"
                    f.servingG -> "1 portion · ${v.roundToInt()} g"
                    else -> "${v.roundToInt()} g"
                }
            }, { C.Food }) { h.tick(); grams = it.roundToInt().toString() }
            Segmented(Meal.values().toList(), meal, { it.label }, color = { mealColor(it) }) { h.tick(); meal = it }
            PrimaryButton("Add to ${meal.label.lowercase()}", Modifier.fillMaxWidth(), color = C.Food, enabled = g != null && g > 0) {
                h.confirm(); vm.logFood(f, g!!, meal, date); onAdded()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntrySheet(vm: AppViewModel, e: FoodEntry, onClose: () -> Unit) {
    val h = LocalHaptics.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var grams by remember(e.id) { mutableStateOf(e.grams.roundToInt().toString()) }
    var meal by remember(e.id) { mutableStateOf(e.meal) }
    val g = Fmt.num(grams)
    val preview = if (g != null && g > 0) Nutrition.rescale(e, g) else e
    ModalBottomSheet(onDismissRequest = onClose, sheetState = state, containerColor = C.Surface, dragHandle = null) {
        Column(Modifier.fillMaxWidth().padding(18.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(e.name, style = MaterialTheme.typography.titleLarge, color = C.Text)
            Text("${Nutrition.kcal(preview.kcal)} cal · P ${preview.protein.roundToInt()} · C ${preview.carbs.roundToInt()} · F ${preview.fat.roundToInt()} g",
                style = MaterialTheme.typography.bodyMedium, color = C.Text2)
            Field("Amount", grams, { grams = it }, suffix = "g", number = true)
            Segmented(Meal.values().toList(), meal, { it.label }, color = { mealColor(it) }) { h.tick(); meal = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Delete", Modifier.weight(1f)) { h.reject(); vm.deleteEntry(e.id); onClose() }
                PrimaryButton("Save", Modifier.weight(1f), color = C.Food, enabled = g != null && g > 0) { h.confirm(); vm.saveEntry(preview.copy(meal = meal)); onClose() }
            }
        }
    }
}

// =============================================================================================
// Create a food (also for unknown barcodes)
// =============================================================================================

@Composable
fun FoodCreateScreen(vm: AppViewModel, barcode: String?, meal: Meal, date: LocalDate) {
    val h = LocalHaptics.current
    var name by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var p by remember { mutableStateOf("") }
    var c by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var serving by remember { mutableStateOf("") }
    var made by remember { mutableStateOf<Food?>(null) }
    Column(Modifier.fillMaxSize()) {
        TopBar("New food", onBack = { vm.pop() }, subtitle = barcode?.let { "Barcode $it" })
        ScreenList(bottom = 40.dp) {
            item { Text("Copy the numbers from the label's \"per 100 g\" column.", style = MaterialTheme.typography.bodySmall, color = C.Text3) }
            item {
                VCard {
                    Field("Name", name, { name = it }, placeholder = "Protein pudding")
                    Field("Brand", brand, { brand = it }, placeholder = "optional")
                    FormLabel("Per 100 g")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Field("Energy", kcal, { kcal = it }, Modifier.weight(1f), suffix = "cal", number = true)
                        Field("Protein", p, { p = it }, Modifier.weight(1f), suffix = "g", number = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Field("Carbs", c, { c = it }, Modifier.weight(1f), suffix = "g", number = true)
                        Field("Fat", fat, { fat = it }, Modifier.weight(1f), suffix = "g", number = true)
                    }
                    Field("One portion", serving, { serving = it }, suffix = "g", number = true, placeholder = "optional, e.g. 200")
                    Text("Only have kJ? Divide by 4.18.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
                }
            }
            item {
                val ok = name.isNotBlank() && Fmt.num(kcal) != null
                PrimaryButton("Save and add amount", Modifier.fillMaxWidth(), color = C.Food, enabled = ok) {
                    val f = Food(
                        name = name.trim(), brand = brand.trim(), barcode = barcode, kcal = Fmt.num(kcal)!!,
                        protein = Fmt.num(p) ?: 0.0, carbs = Fmt.num(c) ?: 0.0, fat = Fmt.num(fat) ?: 0.0,
                        servingG = Fmt.num(serving)?.takeIf { it > 0 }, source = FoodSource.CUSTOM,
                    )
                    h.confirm(); vm.saveFood(f); made = f
                }
            }
        }
    }
    made?.let { f -> AmountSheet(vm, f, meal, date, onDismiss = { made = null; vm.pop() }) { made = null; vm.pop(); vm.message = "Saved and added." } }
}

// =============================================================================================
// Targets
// =============================================================================================

@Composable
fun NutritionScreen(vm: AppViewModel) {
    val s = vm.data.settings
    val plan = vm.currentPlan()
    val auto = s.autoNutrition && plan != null
    Column(Modifier.fillMaxSize()) {
        TopBar("Food targets", onBack = { vm.pop() })
        ScreenList(bottom = 40.dp) {
            item {
                VCard {
                    ToggleRow("Calories follow my body plan", if (vm.data.bodyGoal == null) "Set a body goal first" else "Updates when your goal, weight or training week changes", s.autoNutrition) {
                        vm.saveSettings(s.copy(autoNutrition = it))
                    }
                    if (!vm.data.profile.set) Text("Add About you (height, age, activity) for an accurate number.", style = MaterialTheme.typography.bodySmall, color = C.Ok,
                        modifier = Modifier.clickable { vm.push(Route.Profile) })
                }
            }
            if (auto) {
                item { EnergyCard(plan!!) }
                item { TrainingCard(plan!!, vm.trainingWeek(), null) }
                item {
                    val m = vm.measuredTdee()
                    VCard {
                        Text("How the number is worked out", style = MaterialTheme.typography.titleSmall, color = C.Text)
                        Text("Resting burn from your weight${if (vm.data.weighIns.any { it.bodyFat != null }) " and lean mass" else ""}, times your daily movement, plus the workouts and runs in your weekly schedule. " +
                            (if (m != null) "Your own logs say you burn about ${Nutrition.kcal(m)} calories a day, so that's blended in. " else "After two weeks of weigh-ins and food logs, the app measures your real burn and adjusts. ") +
                            when (plan!!.direction) {
                                se.myos.app.logic.BodyPlan.Direction.CUT -> "On a cut the calories stay put when you train more, so extra sessions speed it up."
                                se.myos.app.logic.BodyPlan.Direction.BULK -> "On a bulk extra sessions are eaten back, so the surplus stays the same."
                                se.myos.app.logic.BodyPlan.Direction.RECOMP -> "On a recomp extra sessions are eaten back."
                                else -> ""
                            }, style = MaterialTheme.typography.bodySmall, color = C.Text3)
                    }
                }
            } else item {
                val sug = plan?.let { NutritionTarget(it.kcal, it.protein, it.carbs, it.fat) } ?: Nutrition.suggest(vm.data)
                NutritionEditor(vm.data.nutrition, sug) { vm.saveNutrition(it); vm.message = "Targets saved."; vm.pop() }
            }
        }
    }
}

/** Calorie and macro targets, with a suggestion from your weight and body plan. */
@Composable
fun NutritionEditor(current: NutritionTarget, suggestion: NutritionTarget, saveLabel: String = "Save", onSave: (NutritionTarget) -> Unit) {
    val h = LocalHaptics.current
    var kcal by remember(current) { mutableStateOf(current.kcal.toString()) }
    var p by remember(current) { mutableStateOf(current.protein.toString()) }
    var c by remember(current) { mutableStateOf(current.carbs?.toString() ?: "") }
    var f by remember(current) { mutableStateOf(current.fat?.toString() ?: "") }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        VCard(accent = C.Food, onClick = { h.tick(); kcal = suggestion.kcal.toString(); p = suggestion.protein.toString() }) {
            Text("Suggested: ${Nutrition.kcal(suggestion.kcal.toDouble())} cal · ${suggestion.protein} g protein", style = MaterialTheme.typography.titleSmall, color = C.Text)
            Text("From your latest weight and your body plan's weekly change (about 33 cal per kg to maintain, 2 g protein per kg on a cut). A starting point: adjust after two weeks of weigh-ins. Tap to use it.",
                style = MaterialTheme.typography.bodySmall, color = C.Text3)
        }
        VCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Calories", kcal, { kcal = it }, Modifier.weight(1f), suffix = "cal", number = true)
                Field("Protein", p, { p = it }, Modifier.weight(1f), suffix = "g", number = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Carbs", c, { c = it }, Modifier.weight(1f), suffix = "g", number = true, placeholder = "optional")
                Field("Fat", f, { f = it }, Modifier.weight(1f), suffix = "g", number = true, placeholder = "optional")
            }
        }
        val k = Fmt.num(kcal)?.roundToInt(); val pr = Fmt.num(p)?.roundToInt()
        PrimaryButton(saveLabel, Modifier.fillMaxWidth(), color = C.Food, enabled = k != null && pr != null && k > 0) {
            h.confirm(); onSave(NutritionTarget(k!!, pr!!, Fmt.num(c)?.roundToInt(), Fmt.num(f)?.roundToInt()))
        }
    }
}


// =============================================================================================
// Recipes: a saved meal, added in one tap
// =============================================================================================

@Composable
private fun RecipeRow(r: se.myos.app.data.Recipe, onClick: () -> Unit) {
    VCard(padding = 12.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(C.Surface2), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = C.Food, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(r.name, style = MaterialTheme.typography.bodyMedium, color = C.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${r.items.size} foods · ${r.protein.roundToInt()} g protein", style = MaterialTheme.typography.bodySmall, color = C.Text2, maxLines = 1)
            }
            Text(Nutrition.kcal(r.kcal), style = MaterialTheme.typography.titleSmall, color = C.Text)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecipeSheet(vm: AppViewModel, r: se.myos.app.data.Recipe, meal0: Meal, date: LocalDate, onClose: () -> Unit) {
    val h = LocalHaptics.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var portion by remember(r.id) { mutableStateOf(1.0) }
    var meal by remember { mutableStateOf(meal0) }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = state, containerColor = C.Surface, dragHandle = null) {
        Column(Modifier.fillMaxWidth().padding(18.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(r.name, style = MaterialTheme.typography.titleLarge, color = C.Text)
            Text("${Nutrition.kcal(r.kcal * portion)} cal · P ${(r.protein * portion).roundToInt()} g", style = MaterialTheme.typography.bodyMedium, color = C.Text2)
            r.items.forEach { i ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(i.name, style = MaterialTheme.typography.bodySmall, color = C.Text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("${(i.grams * portion).roundToInt()} g", style = MaterialTheme.typography.bodySmall, color = C.Text2)
                }
            }
            ChoiceRow(listOf(0.5, 1.0, 1.5, 2.0), portion, { if (it == 1.0) "1 portion" else "${Fmt.one(it).removeSuffix(".0")}×" }, { C.Food }) { h.tick(); portion = it }
            Segmented(Meal.values().toList(), meal, { it.label }, color = { mealColor(it) }) { h.tick(); meal = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Delete recipe", Modifier.weight(1f)) { h.reject(); vm.deleteRecipe(r.id); onClose() }
                PrimaryButton("Add to ${meal.label.lowercase()}", Modifier.weight(1f), color = C.Food) {
                    h.confirm(); vm.logRecipe(r, portion, meal, date); vm.message = "Added ${r.name} to ${meal.label.lowercase()}."; onClose()
                }
            }
        }
    }
}

@Composable
private fun RecipeNameDialog(hint: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Surface,
        title = { Text("Save as recipe", color = C.Text) },
        text = {
            Column {
                Text("Every food in this meal, with these amounts. Add it again in one tap from Add food → Recipes.", style = MaterialTheme.typography.bodySmall, color = C.Text2)
                Spacer(Modifier.height(10.dp))
                androidx.compose.material3.OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true,
                    placeholder = { Text("e.g. Overnight oats") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { onSave(name.ifBlank { hint }) }) { Text("Save", color = C.Food) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel", color = C.Text2) } },
    )
}
