package com.bbb.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel, onSaved: () -> Unit) {
    val p0 = vm.profile
    val set = p0.configured

    var metric by remember { mutableStateOf(p0.metric) }
    var sex by remember { mutableStateOf(p0.sex) }
    var age by remember { mutableStateOf(if (set) p0.age.toString() else "") }
    var heightCm by remember { mutableStateOf(if (set) fmt(p0.heightCm) else "") }
    val totalIn = p0.heightCm / 2.54
    var feet by remember { mutableStateOf(if (set) floor(totalIn / 12).toInt().toString() else "") }
    var inches by remember { mutableStateOf(if (set) (totalIn - floor(totalIn / 12) * 12).roundToInt().toString() else "") }
    var weight by remember { mutableStateOf(if (set) fmt(if (p0.metric) p0.weightKg else p0.weightKg * LB_PER_KG) else "") }
    var activity by remember { mutableStateOf(p0.activity) }
    var goal by remember { mutableStateOf(p0.goal) }
    var protein by remember { mutableStateOf(fmt(if (p0.metric) p0.proteinPerKg else p0.proteinPerKg / LB_PER_KG)) }
    var fatPct by remember { mutableStateOf(p0.fatPct.toString()) }
    var useCustom by remember { mutableStateOf(p0.customCalories != null) }
    var custom by remember { mutableStateOf(p0.customCalories?.toString() ?: "") }
    var apiKey by remember { mutableStateOf(if (p0.usdaKey == "DEMO_KEY") "" else p0.usdaKey) }
    var spoonKey by remember { mutableStateOf(p0.spoonKey) }

    fun heightCmValue(): Double? =
        if (metric) heightCm.num()
        else feet.num()?.let { (it * 12 + (inches.num() ?: 0.0)) * 2.54 }

    fun weightKgValue(): Double? = weight.num()?.let { if (metric) it else it / LB_PER_KG }

    fun switchUnits(toMetric: Boolean) {
        if (toMetric == metric) return
        val h = heightCmValue(); val w = weightKgValue(); val pr = protein.num()
        metric = toMetric
        if (h != null) {
            if (toMetric) heightCm = fmt(h) else {
                val tot = h / 2.54
                var ft = floor(tot / 12).toInt()
                var inch = (tot - ft * 12).roundToInt()
                if (inch == 12) { ft++; inch = 0 }
                feet = ft.toString(); inches = inch.toString()
            }
        }
        if (w != null) weight = fmt(if (toMetric) w else w * LB_PER_KG)
        if (pr != null) protein = fmtDec(if (toMetric) pr * LB_PER_KG else pr / LB_PER_KG, 2).trimEnd('0').trimEnd('.')
    }

    val a = age.toIntOrNull()
    val h = heightCmValue()
    val w = weightKgValue()
    val pr = protein.num()
    val fp = fatPct.toIntOrNull()
    val cc = custom.toIntOrNull()
    val problems = buildList {
        if (a == null || a !in 15..100) add("age (15–100)")
        if (h == null || h !in 100.0..250.0) add("height")
        if (w == null || w !in 30.0..350.0) add("weight")
        if (pr == null || pr <= 0) add("protein")
        if (fp == null || fp !in 10..60) add("fat % (10–60)")
        if (useCustom && (cc == null || cc !in 800..8000)) add("custom calories")
    }
    val draft: Profile? = if (problems.isNotEmpty()) null else p0.copy(
        configured = true, metric = metric, sex = sex, age = a!!, heightCm = h!!, weightKg = w!!,
        activity = activity, goal = goal,
        proteinPerKg = if (metric) pr!! else pr!! * LB_PER_KG,
        fatPct = fp!!, customCalories = if (useCustom) cc else null,
    )

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Your stats set your daily calories and macros.", style = MaterialTheme.typography.bodyMedium, color = Lofi.Muted)
        }

        // your account name: what your brother sees on his Bros tab and in messages
        if (vm.account.signedIn) {
            item { AccountNameCard(vm) }
        }

        item {
            val version = remember { appVersion() }
            PixelPanel(Modifier.fillMaxWidth(), fill = Lofi.PanelHi) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Sprite(Sprites.APPLE, Modifier.size(24.dp))
                    Column {
                        Text("APP VERSION", style = MaterialTheme.typography.titleSmall, color = Lofi.Muted)
                        Text("v$version", style = MaterialTheme.typography.bodyLarge, color = Lofi.Cream)
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Units", modifier = Modifier.width(56.dp))
                FilterChip(selected = !metric, onClick = { switchUnits(false) }, label = { Text("US (lb, ft)") }, colors = chipColors())
                FilterChip(selected = metric, onClick = { switchUnits(true) }, label = { Text("Metric (kg, cm)") }, colors = chipColors())
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Sex", modifier = Modifier.width(56.dp))
                Sex.entries.forEach { s -> FilterChip(selected = sex == s, onClick = { sex = s }, label = { Text(s.label) }, colors = chipColors()) }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Age (years)", age, KeyboardType.Number) { age = it }
                if (metric) {
                    Field("Height (cm)", heightCm) { heightCm = it }
                    Field("Weight (kg)", weight) { weight = it }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Field("Height (ft)", feet, KeyboardType.Number, Modifier.weight(1f)) { feet = it }
                        Field("(in)", inches, KeyboardType.Decimal, Modifier.weight(1f)) { inches = it }
                    }
                    Field("Weight (lb)", weight) { weight = it }
                }
            }
        }

        item { Section("Activity level") }
        item {
            Column {
                Activity.entries.forEach { act ->
                    ChoiceRow(activity == act, act.label + "  ×${act.factor}", act.desc) { activity = act }
                }
                Text("Count your workouts here: the multiplier covers your whole day, exercise included.",
                    style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
            }
        }

        item { Section("Goal") }
        item {
            Column {
                Goal.entries.forEach { gl ->
                    val d = if (gl.delta == 0) "Eat at maintenance" else "${if (gl.delta > 0) "+" else ""}${gl.delta} kcal a day"
                    ChoiceRow(goal == gl, gl.label, d) { goal = gl }
                }
            }
        }

        item { Section("Macros") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(if (metric) "Protein (g per kg body weight)" else "Protein (g per lb body weight)", protein) { protein = it }
                Text(
                    if (metric) "1.6 g/kg is a common target for active people; 0.8 g/kg is the minimum RDA."
                    else "0.7 g/lb is a common target for active people; 0.36 g/lb is the minimum RDA.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Field("Fat (% of calories)", fatPct, KeyboardType.Number) { fatPct = it }
                Text("Carbs fill the remaining calories.", style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = useCustom, onCheckedChange = { useCustom = it })
                    Spacer(Modifier.width(8.dp))
                    Text("Set my own calorie target instead")
                }
                if (useCustom) Field("Daily calories (kcal)", custom, KeyboardType.Number) { custom = it }
            }
        }

        item { Column {
            if (draft != null) {
                val t = Calc.targets(draft)
                PixelPanel(Modifier.fillMaxWidth(), fill = Lofi.PanelHi, border = Lofi.Peach) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("YOUR MAINTENANCE", style = MaterialTheme.typography.titleSmall, color = Lofi.Muted)
                        Text("${t.maintenance.roundToInt()} kcal/day", style = MaterialTheme.typography.headlineMedium, color = Lofi.Peach)
                        Text("BMR (resting): ${t.bmr.roundToInt()} kcal × ${draft.activity.factor} activity", style = MaterialTheme.typography.bodyMedium)
                        HorizontalDivider(color = Lofi.Border, thickness = 2.dp)
                        Text("DAILY QUEST: ${t.calories} kcal", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("P ${t.protein}g", color = Lofi.Pink, style = MaterialTheme.typography.bodyLarge)
                            Text("C ${t.carbs}g", color = Lofi.Butter, style = MaterialTheme.typography.bodyLarge)
                            Text("F ${t.fat}g", color = Lofi.Mint, style = MaterialTheme.typography.bodyLarge)
                        }
                        t.warning?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                        Text(
                            "Mifflin-St Jeor equation, the one most often within 10% of measured resting burn in healthy adults " +
                                "(Frankenfield et al. 2005). Your activity level already includes your usual workouts, so logged " +
                                "workouts don't raise your target. Once you have a few weeks of logs and weigh-ins, the measured " +
                                "maintenance below is more accurate.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                val measured = remember(vm.entries, vm.weights) { vm.measuredMaintenance() }
                Spacer(Modifier.height(10.dp))
                PixelPanel(Modifier.fillMaxWidth(), border = Lofi.Mint) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("MEASURED FROM YOUR LOGS", style = MaterialTheme.typography.titleSmall, color = Lofi.Muted)
                        if (measured == null) {
                            Text(
                                "Needs about 2 weeks of data: at least 4 weigh-ins spread over 14+ days and 10 fully logged days " +
                                    "in the last 4 weeks. Then this works out your real maintenance from what you ate and how your weight moved.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        } else {
                            Text("${measured.maintenance} kcal/day", style = MaterialTheme.typography.headlineSmall, color = Lofi.Mint)
                            val wk = if (metric) "${fmtDec(measured.kgPerWeek, 2)} kg" else "${fmtDec(measured.kgPerWeek * LB_PER_KG, 1)} lb"
                            Text(
                                "You averaged ${measured.avgIntake} kcal on ${measured.loggedDays} logged days while your weight changed " +
                                    "$wk a week (${measured.weighIns} weigh-ins). Each kg of weight change ≈ 7,700 kcal.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            PixelButton("Use it: ${measured.maintenance + goal.delta} kcal a day for my goal", outlined = true, color = Lofi.Mint,
                                modifier = Modifier.fillMaxWidth(), onClick = {
                                    useCustom = true
                                    custom = (measured.maintenance + goal.delta).toString()
                                })
                        }
                    }
                }
            } else {
                Text("Fill in: ${problems.joinToString(", ")}", color = MaterialTheme.colorScheme.error)
            }
        } }
        item {
            PixelButton(
                text = "Save profile",
                onClick = {
                    draft?.let {
                        vm.updateProfile(it.copy(usdaKey = vm.profile.usdaKey, spoonKey = vm.profile.spoonKey))
                        vm.message = "Saved — daily target ${Calc.targets(it).calories} kcal"
                        onSaved()
                    }
                },
                enabled = draft != null,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item { Section("Food database") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Spoken and typed foods use USDA FoodData Central. The built-in shared key (DEMO_KEY) " +
                        "allows only a few lookups per hour, so get a free personal key at " +
                        "fdc.nal.usda.gov/api-key-signup and paste it here.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Field("USDA API key (blank = DEMO_KEY)", apiKey, KeyboardType.Ascii) { apiKey = it.trim() }
                PixelButton("Save key", outlined = true, onClick = {
                    vm.updateProfile(vm.profile.copy(usdaKey = apiKey.ifBlank { "DEMO_KEY" }))
                    vm.message = "API key saved"
                })
            }
        }

        item { Section("Recipe ideas") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Ideas include about ${vm.recipes.size} recipes with photos from TheMealDB, built in. " +
                        "For thousands more, get a free Spoonacular key at spoonacular.com/food-api " +
                        "(the free plan allows a limited number of searches each day) and paste it here. Leave blank to use only the built-in recipes.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Field("Spoonacular API key (optional)", spoonKey, KeyboardType.Ascii) { spoonKey = it.trim() }
                PixelButton("Save key", outlined = true, onClick = {
                    vm.updateProfile(vm.profile.copy(spoonKey = spoonKey))
                    vm.message = if (spoonKey.isBlank()) "Spoonacular key removed" else "Spoonacular key saved"
                })
            }
        }

    }
}

@Composable
private fun Section(title: String) {
    Text("▸ " + title.uppercase(), style = MaterialTheme.typography.titleMedium, color = Lofi.Peach, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun Field(
    label: String,
    value: String,
    type: KeyboardType = KeyboardType.Decimal,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = type),
        modifier = modifier,
        textStyle = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun ChoiceRow(selected: Boolean, title: String, desc: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title)
            Text(desc, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = Lofi.Peach,
    selectedLabelColor = Lofi.Night,
)

@Composable
fun MessageBroCard(vm: MainViewModel) {
    val bros = vm.friends.filter { !it.waiting && it.error == null }
    var text by remember { mutableStateOf("") }
    PixelPanel(Modifier.fillMaxWidth(), border = Lofi.Lavender) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("MESSAGE ${(vm.broName ?: "your brother").uppercase()}", style = MaterialTheme.typography.titleMedium, color = Lofi.Lavender)
            if (bros.isEmpty()) {
                val n = vm.broName ?: "your brother"
                Text("Once you've both added each other's codes on the Bros tab, you can send $n a message here. " +
                    "It pops up in $n's app.", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                return@Column
            }
            val bro = bros.first()
            val name = bro.name.trim().ifBlank { "your brother" }
            Text("Pops up in $name's app the next time it checks (within 30 seconds while $name has it open).",
                style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(300) },
                placeholder = { Text("Leg day. No excuses.") },
                modifier = Modifier.fillMaxWidth(), minLines = 2,
                supportingText = { Text("${text.length}/300") },
            )
            PixelButton("Send to $name", color = Lofi.Lavender, enabled = text.isNotBlank(), modifier = Modifier.fillMaxWidth(), onClick = {
                vm.sendMessage(bro.uid, text)
                text = ""
            })
            val sent = vm.sentMessages.filter { it.to == bro.uid }.takeLast(5).reversed()
            if (sent.isNotEmpty()) {
                Text("RECENT", style = MaterialTheme.typography.titleSmall, color = Lofi.Muted)
                sent.forEach { m ->
                    Row(verticalAlignment = Alignment.Top) {
                        Text("“${m.text}”", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(if (vm.wasSeen(m)) " ✓ seen" else " sent", style = MaterialTheme.typography.labelSmall,
                            color = if (vm.wasSeen(m)) Lofi.Mint else Lofi.Muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountNameCard(vm: MainViewModel) {
    var name by remember(vm.account.name) { mutableStateOf(vm.account.name) }
    val changed = name.trim().isNotEmpty() && name.trim() != vm.account.name
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ACCOUNT NAME", style = MaterialTheme.typography.titleMedium, color = Lofi.Peach)
            Text("What ${vm.broName ?: "your brother"} sees for you on the Bros tab and in messages.",
                style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(30) }, singleLine = true,
                    label = { Text("Your name") }, modifier = Modifier.weight(1f),
                )
                PixelButton("Save", enabled = changed, onClick = {
                    vm.rename(name)
                    vm.message = "Name saved. ${vm.broName ?: "Your brother"} will see \"${name.trim()}\" within a minute."
                })
            }
            Text("Signed in as ${vm.account.email}", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
        }
    }
}
