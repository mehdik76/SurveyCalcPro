package ir.surveycalcpro.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.surveycalcpro.CalculatorEngine
import ir.surveycalcpro.Surveying

private fun parseNum(s: String): Double? {
    val normalized = buildString {
        for (symbol in s.trim()) {
            when (symbol) {
                in '۰'..'۹', in '٠'..'٩' -> append(symbol.digitToInt())
                '٫' -> append('.')
                '−' -> append('-')
                else -> append(symbol)
            }
        }
    }
    return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
}

private fun fmt(value: Double): String {
    require(value.isFinite()) { "نتیجه خارج از محدوده است" }
    return CalculatorEngine.format(value)
}

private data class Formula(
    val title: String,
    val fields: List<String>,
    val multiline: Boolean = false,
    val defaults: Map<Int, String> = emptyMap(),
    val compute: (List<String>) -> List<Pair<String, String>>
) {
    fun results(values: List<String>): List<Pair<String, String>> {
        if (values.all { it.isBlank() }) return emptyList()
        val inputs = values.mapIndexed { index, value -> value.ifBlank { defaults[index].orEmpty() } }
        if (!multiline) {
            val invalid = inputs.indices.firstOrNull { inputs[it].isNotBlank() && parseNum(inputs[it]) == null }
            if (invalid != null) return listOf("خطا" to "عدد نامعتبر: ${fields[invalid]}")
            if (inputs.any { it.isBlank() }) return emptyList()
        }
        return try {
            compute(inputs)
        } catch (error: IllegalArgumentException) {
            listOf("خطا" to (error.message ?: "ورودی نامعتبر"))
        }
    }
}

private val formulas: List<Formula> = listOf(
    Formula(
        "فاصله و آزیموت (Inverse)",
        listOf("E1", "N1", "E2", "N2")
    ) { v ->
        val n = v.map { parseNum(it) ?: return@Formula emptyList() }
        val r = Surveying.inverse(n[0], n[1], n[2], n[3])
        listOf(
            "ΔE" to fmt(r.dE),
            "ΔN" to fmt(r.dN),
            "فاصله" to fmt(r.distance) + " m",
            "آزیموت (درجه)" to (r.azimuthDeg?.let { fmt(it) + "°" } ?: "تعریف‌نشده"),
            "آزیموت (DMS)" to r.azimuthDms,
            "جهت" to r.quadrant
        )
    },
    Formula(
        "مختصات از فاصله و آزیموت",
        listOf("E مبدا", "N مبدا", "فاصله (m)", "آزیموت (درجه)")
    ) { v ->
        val n = v.map { parseNum(it) ?: return@Formula emptyList() }
        val (e2, n2) = Surveying.forward(n[0], n[1], n[2], n[3])
        listOf("E2" to fmt(e2), "N2" to fmt(n2))
    },
    Formula(
        "مساحت چندضلعی (مختصات)",
        listOf("مختصات هر خط: E,N"),
        multiline = true
    ) { v ->
        val pts = mutableListOf<Pair<Double, Double>>()
        v[0].lineSequence().forEachIndexed { index, line ->
            if (line.isNotBlank()) {
                val parts = line.trim().split(',', '،')
                val east = parts.getOrNull(0)?.let(::parseNum)
                val north = parts.getOrNull(1)?.let(::parseNum)
                require(parts.size == 2 && east != null && north != null) {
                    "مختصات سطر ${index + 1} نامعتبر است؛ هر سطر باید به شکل E,N باشد"
                }
                pts.add(east to north)
            }
        }
        if (pts.size < 3) return@Formula listOf("خطا" to "حداقل ۳ نقطه لازم است (E,N در هر خط)")
        val a = Surveying.polygonArea(pts)
        listOf(
            "مساحت" to fmt(a) + " m²",
            "هکتار" to fmt(a / 10000.0) + " ha",
            "تعداد نقاط" to pts.size.toString()
        )
    },
    Formula(
        "ترازیابی (BS / FS)",
        listOf("ارتفاع نقطه معلوم", "BS", "FS")
    ) { v ->
        val n = v.map { parseNum(it) ?: return@Formula emptyList() }
        val (dh, elev) = Surveying.leveling(n[0], n[1], n[2])
        listOf("اختلاف ارتفاع" to fmt(dh), "ارتفاع نقطه جدید" to fmt(elev))
    },
    Formula(
        "شیب: فاصله شیب‌دار و زاویه قائم",
        listOf("فاصله شیب‌دار (m)", "زاویه نسبت به افق (درجه)")
    ) { v ->
        val n = v.map { parseNum(it) ?: return@Formula emptyList() }
        val (h, d) = Surveying.slopeReduction(n[0], n[1])
        listOf("فاصله افقی" to fmt(h) + " m", "اختلاف ارتفاع" to fmt(d) + " m")
    },
    Formula(
        "تاخئومتری (استادیا)",
        listOf("اختلاف قرائت s", "زاویه نسبت به افق (درجه)", "K (پیش‌فرض 100)", "C (پیش‌فرض 0)"),
        defaults = mapOf(2 to "100", 3 to "0")
    ) { v ->
        val n = v.map { parseNum(it) ?: return@Formula emptyList() }
        val (h, dv, sd) = Surveying.stadia(n[0], n[1], n[2], n[3])
        listOf(
            "فاصله افقی" to fmt(h) + " m",
            "اختلاف ارتفاع" to fmt(dv) + " m",
            "فاصله شیب‌دار" to fmt(sd) + " m"
        )
    },
    Formula(
        "عناصر قوس دایره‌ای",
        listOf("شعاع R (m)", "زاویه انحراف Δ (درجه)")
    ) { v ->
        val n = v.map { parseNum(it) ?: return@Formula emptyList() }
        val c = Surveying.circularCurve(n[0], n[1])
        listOf(
            "تانژانت T" to fmt(c.tangentT),
            "طول قوس L" to fmt(c.lengthL),
            "وتر بزرگ LC" to fmt(c.longChord),
            "خارجی E" to fmt(c.externalE),
            "میانی M" to fmt(c.middleM),
            "درجه منحنی D (100m)" to fmt(c.degreeCurve) + "°"
        )
    },
    Formula(
        "مساحت مثلث (سه ضلع)",
        listOf("ضلع a", "ضلع b", "ضلع c")
    ) { v ->
        val n = v.map { parseNum(it) ?: return@Formula emptyList() }
        val a = Surveying.triangleArea3Sides(n[0], n[1], n[2])
        listOf("مساحت" to fmt(a), "محیط" to fmt(n[0] + n[1] + n[2]))
    },
    Formula(
        "مثلث (دو ضلع و زاویه بین)",
        listOf("ضلع a", "ضلع b", "زاویه بین (درجه)")
    ) { v ->
        val n = v.map { parseNum(it) ?: return@Formula emptyList() }
        listOf(
            "مساحت" to fmt(Surveying.triangleArea2SidesAngle(n[0], n[1], n[2])),
            "ضلع سوم" to fmt(Surveying.thirdSide(n[0], n[1], n[2]))
        )
    },
    Formula(
        "تبدیل DMS به درجه اعشاری",
        listOf("درجه (برای ‎−۰٫۵° بنویسید ‎−۰)", "دقیقه", "ثانیه")
    ) { v ->
        val n = v.map { parseNum(it) ?: return@Formula emptyList() }
        val d = Surveying.dmsToDeg(n[0], n[1], n[2])
        listOf("درجه اعشاری" to fmt(d) + "°")
    },
    Formula(
        "تبدیل درجه اعشاری به DMS",
        listOf("درجه اعشاری")
    ) { v ->
        val n = parseNum(v[0]) ?: return@Formula emptyList()
        listOf("DMS" to Surveying.degToDmsString(n))
    },
    Formula(
        "مقیاس نقشه",
        listOf("فاصله روی نقشه (cm)", "مقیاس 1:n")
    ) { v ->
        val n = v.map { parseNum(it) ?: return@Formula emptyList() }
        val g = Surveying.mapToGround(n[0], n[1])
        listOf("فاصله زمینی" to fmt(g) + " m", "کیلومتر" to fmt(g / 1000.0) + " km")
    }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurveyScreen() {
    var selected by rememberSaveable { mutableStateOf(0) }
    val drafts = formulas.map { entry ->
        rememberSaveable { mutableStateOf(ArrayList(List(entry.fields.size) { "" })) }
    }
    var values by drafts[selected]

    val formula = formulas[selected]
    val outputs = remember(selected, values) { formula.results(values) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(formulas.indices.toList()) { idx ->
                FilterChip(
                    selected = idx == selected,
                    onClick = {
                        selected = idx
                    },
                    label = { Text(formulas[idx].title, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = KeyFunc,
                        labelColor = TextMain,
                        selectedContainerColor = Accent,
                        selectedLabelColor = androidx.compose.ui.graphics.Color.Black
                    )
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(
                    formula.title,
                    color = Accent,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            items(formula.fields.size) { i ->
                OutlinedTextField(
                    value = values.getOrElse(i) { "" },
                    onValueChange = { nv ->
                        values = ArrayList(values).also { it[i] = nv }
                    },
                    label = { Text(formula.fields[i]) },
                    singleLine = !formula.multiline,
                    minLines = if (formula.multiline) 4 else 1,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = KeyOp,
                        focusedLabelColor = Accent,
                        unfocusedLabelColor = TextDim,
                        cursorColor = Accent,
                        focusedTextColor = TextMain,
                        unfocusedTextColor = TextMain
                    )
                )
            }
            if (outputs.isNotEmpty()) {
                item {
                    Surface(
                        color = SurfaceDark,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            outputs.forEach { (label, value) ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, color = TextDim, fontSize = 14.sp, modifier = Modifier.padding(end = 8.dp))
                                    Text(
                                        modifier = Modifier.weight(1f),
                                        text = value,
                                        color = Accent,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.End
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
