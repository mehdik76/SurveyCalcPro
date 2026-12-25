package ir.surveycalcpro

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.*

class CalcException(message: String) : Exception(message)

/** موتور محاسبه عبارات علمی - پشتیبانی از توابع مثلثاتی، لگاریتم، توان، رادیکال، فاکتوریل و ... */
object CalculatorEngine {

    fun evaluate(raw: String, deg: Boolean, ans: Double): Double {
        val src = normalize(raw)
        if (src.isBlank()) throw CalcException("عبارت خالی است")
        return Parser(src, deg, ans).parse()
    }

    /** خطای محاسبه را به رشته فارسی تبدیل می‌کند */
    fun safeEvaluate(expr: String, deg: Boolean, ans: Double): Result<Double> =
        runCatching { evaluate(expr, deg, ans) }

    fun normalize(input: String): String {
        val sb = StringBuilder()
        for (ch in input) {
            when (ch) {
                '×' -> sb.append('*')
                '÷' -> sb.append('/')
                '−', '–' -> sb.append('-')
                'π' -> sb.append("pi")
                '√' -> sb.append("sqrt")
                '∛' -> sb.append("cbrt")
                '^' -> sb.append('^')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun format(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "خطا"
        if (value == 0.0) return "0"
        val mag = abs(value)
        if (mag >= 1e12 || mag < 1e-9) {
            return value.toString()
        }
        val bd = BigDecimal(value).round(MathContext(12, RoundingMode.HALF_UP)).stripTrailingZeros()
        return bd.toPlainString()
    }

    fun literal(value: Double): String {
        val number = value.toString().removeSuffix(".0")
        return if (value < 0.0) "($number)" else number
    }

    private fun Double.checked(): Double {
        if (!isFinite()) throw CalcException("نتیجه خارج از محدوده است")
        return this
    }

    private class Parser(private val src: String, private val deg: Boolean, private val ans: Double) {
        private var i = 0
        private val n = src.length

        private fun skipWs() { while (i < n && src[i].isWhitespace()) i++ }
        private fun peek(): Char = if (i < n) src[i] else '\u0000'

        fun parse(): Double {
            val v = parseExpr()
            skipWs()
            if (i < n) throw CalcException("عبارت نامعتبر")
            return v.checked()
        }

        private fun parseExpr(): Double {
            var v = parseTerm()
            while (true) {
                skipWs()
                when (peek()) {
                    '+' -> { i++; v = (v + parseTerm()).checked() }
                    '-' -> { i++; v = (v - parseTerm()).checked() }
                    else -> return v
                }
            }
        }

        private fun parseTerm(): Double {
            var v = parseUnary()
            while (true) {
                skipWs()
                val c = peek()
                when {
                    c == '*' -> { i++; v = (v * parseUnary()).checked() }
                    c == '/' -> {
                        i++
                        val divisor = parseUnary()
                        if (divisor == 0.0) throw CalcException("تقسیم بر صفر تعریف نشده است")
                        v = (v / divisor).checked()
                    }
                    c.isDigit() || c == '.' || c == '(' || c.isLetter() -> v = (v * parseUnary()).checked()
                    else -> return v
                }
            }
        }

        private fun parseUnary(): Double {
            skipWs()
            return when (peek()) {
                '+' -> { i++; parseUnary() }
                '-' -> { i++; -parseUnary() }
                else -> parsePower()
            }
        }

        private fun parsePower(): Double {
            val base = parsePostfix()
            skipWs()
            if (peek() == '^') {
                i++
                return base.pow(parseUnary()).checked()
            }
            return base
        }

        private fun parsePostfix(): Double {
            var v = parsePrimary()
            while (true) {
                skipWs()
                when (peek()) {
                    '!' -> { i++; v = factorial(v).checked() }
                    '%' -> { i++; v /= 100.0 }
                    else -> return v
                }
            }
        }

        private fun parsePrimary(): Double {
            skipWs()
            val c = peek()
            if (c == '(') {
                i++
                val v = parseExpr()
                skipWs()
                if (peek() != ')') throw CalcException("پرانتز بسته نشده")
                i++
                return v
            }
            if (c.isDigit() || c == '.') return readNumber()
            if (c.isLetter()) {
                val start = i
                while (i < n && src[i].isLetter()) i++
                if (src.substring(start, i).equals("log", ignoreCase = true) && peek() == '2') i++
                val name = src.substring(start, i).lowercase()
                when (name) {
                    "pi" -> return PI
                    "e" -> return E
                    "ans" -> return ans
                    "tau" -> return 2 * PI
                }
                skipWs()
                if (peek() != '(') throw CalcException("پرانتز بعد از $name لازم است")
                i++
                val arg = parseExpr()
                skipWs()
                if (peek() != ')') throw CalcException("پرانتز بسته نشده")
                i++
                return applyFunction(name, arg).checked()
            }
            throw CalcException("عبارت نامعتبر")
        }

        private fun readNumber(): Double {
            val start = i
            var dots = 0
            while (i < n && (src[i].isDigit() || src[i] == '.')) {
                if (src[i] == '.') dots++
                i++
            }
            if (dots > 1) throw CalcException("عدد نامعتبر")
            if (peek() == 'E') {
                i++
                if (peek() == '+' || peek() == '-') i++
                val exponentStart = i
                while (i < n && src[i].isDigit()) i++
                if (i == exponentStart) throw CalcException("توان علمی نامعتبر است")
            }
            return src.substring(start, i).toDoubleOrNull()?.checked() ?: throw CalcException("عدد نامعتبر")
        }

        private fun applyFunction(name: String, x: Double): Double {
            val rad = { a: Double -> if (deg) Math.toRadians(a) else a }
            val out = { r: Double -> if (deg) Math.toDegrees(r) else r }
            return when (name) {
                "sin" -> sin(rad(x))
                "cos" -> cos(rad(x))
                "tan" -> {
                    val period = if (deg) 180.0 else PI
                    if (abs(x % period) == period / 2) throw CalcException("تانژانت این زاویه تعریف نشده است")
                    tan(rad(x))
                }
                "asin" -> { if (x < -1 || x > 1) throw CalcException("خارج از دامنه"); out(asin(x)) }
                "acos" -> { if (x < -1 || x > 1) throw CalcException("خارج از دامنه"); out(acos(x)) }
                "atan" -> out(atan(x))
                "sinh" -> sinh(x)
                "cosh" -> cosh(x)
                "tanh" -> tanh(x)
                "ln" -> { if (x <= 0) throw CalcException("آرگومان لگاریتم باید مثبت باشد"); ln(x) }
                "log" -> { if (x <= 0) throw CalcException("آرگومان لگاریتم باید مثبت باشد"); log10(x) }
                "log2" -> { if (x <= 0) throw CalcException("آرگومان لگاریتم باید مثبت باشد"); log2(x) }
                "sqrt" -> { if (x < 0) throw CalcException("جذر عدد منفی"); sqrt(x) }
                "cbrt" -> cbrt(x)
                "abs" -> abs(x)
                "exp" -> exp(x)
                "floor" -> floor(x)
                "ceil" -> ceil(x)
                "round" -> Math.round(x).toDouble()
                "sign" -> sign(x)
                else -> throw CalcException("تابع ناشناخته: $name")
            }
        }

        private fun factorial(x: Double): Double {
            if (x < 0 && x == floor(x)) throw CalcException("فاکتوریل عدد منفی")
            if (x == floor(x) && x <= 170) {
                var r = 1.0
                var k = 2
                while (k <= x.toInt()) { r *= k; k++ }
                return r
            }
            return gamma(x + 1)
        }
    }

    /** تابع گاما با تقریب Lanczos برای فاکتوریل اعداد غیرصحیح */
    fun gamma(z: Double): Double {
        val g = 7
        val c = doubleArrayOf(
            0.99999999999980993, 676.5203681218851, -1259.1392167224028,
            771.32342877765313, -176.61502916214059, 12.507343278686905,
            -0.13857109526572012, 9.9843695780195716e-6, 1.5056327351493116e-7
        )
        if (z < 0.5) return PI / (sin(PI * z) * gamma(1 - z))
        val zz = z - 1
        var x = c[0]
        for (k in 1 until g + 2) x += c[k] / (zz + k)
        val t = zz + g + 0.5
        return sqrt(2 * PI) * t.pow(zz + 0.5) * exp(-t) * x
    }
}
