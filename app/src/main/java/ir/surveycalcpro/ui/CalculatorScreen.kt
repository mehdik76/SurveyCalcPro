package ir.surveycalcpro.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.surveycalcpro.CalculatorEngine
import ir.surveycalcpro.ui.Accent
import ir.surveycalcpro.ui.Bg
import ir.surveycalcpro.ui.KeyDark
import ir.surveycalcpro.ui.KeyFunc
import ir.surveycalcpro.ui.KeyOp
import ir.surveycalcpro.ui.KeyRed
import ir.surveycalcpro.ui.SurfaceDark
import ir.surveycalcpro.ui.TextDim
import ir.surveycalcpro.ui.TextMain

private enum class KeyKind { NUM, FUNC, OP, EQUAL, CLEAR, ACTION }

private data class Key(
    val label: String,
    val token: String = "",
    val altLabel: String? = null,
    val altToken: String? = null,
    val kind: KeyKind = KeyKind.NUM,
    val action: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("surveycalcpro_prefs", Context.MODE_PRIVATE) }

    var expr by rememberSaveable { mutableStateOf("") }
    var ans by rememberSaveable { mutableStateOf(0.0) }
    var memory by rememberSaveable { mutableStateOf(0.0) }
    var deg by rememberSaveable { mutableStateOf(true) }
    var second by rememberSaveable { mutableStateOf(false) }
    var justEval by rememberSaveable { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    val history = remember {
        mutableStateListOf<String>().apply {
            addAll(prefs.getString("history", "").orEmpty().split("\n").filter { it.isNotBlank() })
        }
    }

    fun saveHistory() {
        prefs.edit().putString("history", history.joinToString("\n")).apply()
    }

    val preview: Result<Double>? = remember(expr, deg, ans, justEval) {
        when {
            expr.isBlank() -> null
            justEval -> Result.success(ans)
            else -> CalculatorEngine.safeEvaluate(expr, deg, ans)
        }
    }

    fun append(token: String) {
        if (justEval) {
            val first = token.firstOrNull() ?: ' '
            expr = if (first in "^!%×÷+-−") CalculatorEngine.literal(ans) else ""
            justEval = false
        }
        expr += token
    }

    fun press(k: Key) {
        val tok = if (second && k.altToken != null) k.altToken else k.token
        when (k.action) {
            "2nd" -> second = !second
            "deg" -> deg = !deg
            "ac" -> { expr = ""; justEval = false }
            "back" -> { if (expr.isNotEmpty()) { expr = expr.dropLast(1); justEval = false } }
            "mc" -> memory = 0.0
            "mr" -> {
                val recalled = CalculatorEngine.literal(memory)
                if (justEval) expr = ""
                if (expr.lastOrNull()?.let { it.isLetterOrDigit() || it in ".π)!%" } == true) expr += "×"
                expr += recalled
                justEval = false
            }
            "m+" -> {
                val value = preview?.getOrNull() ?: return
                val sum = memory + value
                if (sum.isFinite()) memory = sum
            }
            "eq" -> {
                if (justEval) return
                preview?.onSuccess { v ->
                    ans = v
                    val res = CalculatorEngine.format(v)
                    if (expr.isNotBlank()) {
                        history.add(0, "$expr|||$res")
                        if (history.size > 100) history.removeAt(history.size - 1)
                        saveHistory()
                    }
                    expr = res
                    justEval = true
                }
            }
            "sign" -> {
                if (expr.isNotEmpty()) {
                    expr = when {
                        justEval -> CalculatorEngine.literal(-ans)
                        expr.toDoubleOrNull() != null -> CalculatorEngine.literal(-expr.toDouble())
                        else -> "-($expr)"
                    }
                    justEval = false
                }
            }
            else -> append(tok)
        }
    }

    val rows: List<List<Key>> = listOf(
        listOf(
            Key("2nd", kind = KeyKind.ACTION, action = "2nd"),
            Key(if (deg) "DEG" else "RAD", kind = KeyKind.ACTION, action = "deg"),
            Key("MC", kind = KeyKind.FUNC, action = "mc"),
            Key("MR", kind = KeyKind.FUNC, action = "mr"),
            Key("M+", kind = KeyKind.FUNC, action = "m+")
        ),
        listOf(
            Key("sin", "sin(", "sin⁻¹", "asin(", KeyKind.FUNC),
            Key("cos", "cos(", "cos⁻¹", "acos(", KeyKind.FUNC),
            Key("tan", "tan(", "tan⁻¹", "atan(", KeyKind.FUNC),
            Key("ln", "ln(", "eˣ", "exp(", KeyKind.FUNC),
            Key("log", "log(", "10ˣ", "10^(", KeyKind.FUNC)
        ),
        listOf(
            Key("x²", "^2", "x³", "^3", KeyKind.FUNC),
            Key("xʸ", "^", kind = KeyKind.FUNC),
            Key("√", "√(", "∛", "∛(", KeyKind.FUNC),
            Key("1/x", "1/(", "|x|", "abs(", KeyKind.FUNC),
            Key("π", "π", "e", "e", KeyKind.FUNC)
        ),
        listOf(
            Key("(", "(", kind = KeyKind.FUNC),
            Key(")", ")", kind = KeyKind.FUNC),
            Key("%", "%", kind = KeyKind.FUNC),
            Key("n!", "!", kind = KeyKind.FUNC),
            Key("⌫", kind = KeyKind.CLEAR, action = "back")
        ),
        listOf(
            Key("7", "7"), Key("8", "8"), Key("9", "9"),
            Key("÷", "÷", kind = KeyKind.OP), Key("AC", kind = KeyKind.CLEAR, action = "ac")
        ),
        listOf(
            Key("4", "4"), Key("5", "5"), Key("6", "6"),
            Key("×", "×", kind = KeyKind.OP), Key("Ans", "ans", kind = KeyKind.FUNC)
        ),
        listOf(
            Key("1", "1"), Key("2", "2"), Key("3", "3"),
            Key("−", "−", kind = KeyKind.OP), Key("e", "e", kind = KeyKind.FUNC)
        ),
        listOf(
            Key("0", "0"), Key(".", "."), Key("±", kind = KeyKind.FUNC, action = "sign"),
            Key("+", "+", kind = KeyKind.OP), Key("=", kind = KeyKind.EQUAL, action = "eq")
        )
    )

    Column(modifier = Modifier.fillMaxSize().background(Bg).padding(horizontal = 8.dp, vertical = 4.dp)) {
        // نوار وضعیت بالای صفحه
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (memory != 0.0) {
                Text("M", color = Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = if (deg) "DEG" else "RAD",
                color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { showHistory = true }) {
                Icon(Icons.Default.History, contentDescription = "تاریخچه", tint = TextDim)
            }
        }

        // نمایش عبارت و نتیجه
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.End
        ) {
            val previewText = when {
                preview == null -> ""
                preview.isSuccess -> "= " + CalculatorEngine.format(preview.getOrThrow())
                else -> preview.exceptionOrNull()?.message ?: "خطا"
            }
            Text(
                text = previewText,
                color = if (preview?.isFailure == true) Color(0xFFE57373) else TextDim,
                fontSize = 22.sp,
                maxLines = 1,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = expr.ifBlank { "0" },
                color = TextMain,
                fontSize = if (expr.length > 14) 34.sp else 44.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                textAlign = TextAlign.End,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            )
            Spacer(Modifier.height(8.dp))
        }

        // صفحه کلید
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.Bottom)
        ) {
            for (row in rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    for (k in row) {
                        val label = if (second && k.altLabel != null) k.altLabel else k.label
                        val isActiveSecond = k.action == "2nd" && second
                        val isActiveDeg = k.action == "deg"
                        val bg = when {
                            k.kind == KeyKind.EQUAL -> Accent
                            isActiveSecond -> Accent.copy(alpha = 0.35f)
                            k.kind == KeyKind.OP -> KeyOp
                            k.kind == KeyKind.FUNC -> KeyFunc
                            k.kind == KeyKind.CLEAR -> KeyRed
                            isActiveDeg -> KeyFunc
                            else -> KeyDark
                        }
                        val fg = when {
                            k.kind == KeyKind.EQUAL -> Color.Black
                            isActiveSecond || isActiveDeg -> Accent
                            k.kind == KeyKind.CLEAR -> Color(0xFFFF8A80)
                            k.kind == KeyKind.OP -> Accent
                            else -> TextMain
                        }
                        Surface(
                            onClick = { press(k) },
                            color = bg,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    color = fg,
                                    fontSize = if (label.length <= 2) 21.sp else 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHistory) {
        ModalBottomSheet(
            onDismissRequest = { showHistory = false },
            containerColor = SurfaceDark
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("تاریخچه محاسبات", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = {
                        history.clear(); saveHistory(); showHistory = false
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "پاک کردن", tint = TextDim)
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (history.isEmpty()) {
                    Text("هنوز محاسبه‌ای انجام نشده", color = TextDim, fontSize = 14.sp)
                }
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    items(history) { item ->
                        val parts = item.split("|||")
                        val e = parts.getOrElse(0) { "" }
                        val r = parts.getOrElse(1) { "" }
                        Surface(
                            onClick = {
                                expr = e
                                justEval = false
                                showHistory = false
                            },
                            color = KeyDark,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(e, color = TextDim, fontSize = 13.sp)
                                Text("= $r", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
