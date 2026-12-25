package ir.surveycalcpro

import java.util.Locale
import kotlin.math.*

/** فرمول‌های محاسبات نقشه‌برداری */
object Surveying {

    data class InverseResult(
        val dE: Double, val dN: Double, val distance: Double,
        val azimuthDeg: Double?, val azimuthDms: String, val quadrant: String
    )

    /** فاصله و آزیموت بین دو نقطه (Inverse) */
    fun inverse(e1: Double, n1: Double, e2: Double, n2: Double): InverseResult {
        val dE = e2 - e1
        val dN = n2 - n1
        val dist = hypot(dE, dN)
        if (dist == 0.0) return InverseResult(dE, dN, dist, null, "تعریف‌نشده", "تعریف‌نشده")
        var az = Math.toDegrees(atan2(dE, dN))
        if (az < 0) az += 360.0
        if (az == 360.0) az = 0.0
        val quadrant = when {
            dE == 0.0 -> if (dN > 0) "شمال (N)" else "جنوب (S)"
            dN == 0.0 -> if (dE > 0) "شرق (E)" else "غرب (W)"
            dE >= 0 && dN >= 0 -> "شمال شرق (NE)"
            dE >= 0 && dN < 0 -> "جنوب شرق (SE)"
            dE < 0 && dN < 0 -> "جنوب غرب (SW)"
            else -> "شمال غرب (NW)"
        }
        return InverseResult(dE, dN, dist, az, degToDmsString(az, azimuth = true), quadrant)
    }

    /** مختصات نقطه دوم از نقطه اول، فاصله و آزیموت (Forward) */
    fun forward(e: Double, n: Double, dist: Double, azDeg: Double): Pair<Double, Double> {
        require(dist >= 0) { "فاصله نمی‌تواند منفی باشد" }
        require(azDeg in 0.0..360.0) { "آزیموت باید بین ۰ و ۳۶۰ درجه باشد" }
        val a = Math.toRadians(azDeg % 360.0)
        return Pair(e + dist * sin(a), n + dist * cos(a))
    }

    /** تجمیع درجه، دقیقه، ثانیه به درجه اعشاری */
    fun dmsToDeg(d: Double, m: Double, s: Double): Double {
        require(d % 1.0 == 0.0) { "درجه باید عدد صحیح باشد" }
        require(m % 1.0 == 0.0 && m >= 0 && m < 60) { "دقیقه باید عدد صحیح بین ۰ و ۵۹ باشد" }
        require(s >= 0 && s < 60) { "ثانیه باید از ۰ تا کمتر از ۶۰ باشد" }
        return Math.copySign(abs(d) + m / 60.0 + s / 3600.0, d)
    }

    /** تبدیل درجه اعشاری به درجه، دقیقه، ثانیه */
    fun degToDmsString(deg: Double, azimuth: Boolean = false): String {
        require(abs(deg) <= Int.MAX_VALUE) { "زاویه خارج از محدوده است" }
        val rounded = (abs(deg) * 360000.0).roundToLong()
        val total = if (azimuth) rounded % (360L * 360000) else rounded
        val prefix = if (deg < 0 && total != 0L) "-" else ""
        return String.format(Locale.US, "%s%d° %02d′ %02d.%02d″", prefix,
            total / 360000, total / 6000 % 60, total / 100 % 60, total % 100)
    }

    /** مساحت چندضلعی با مختصات (فرمول کفشک) - خروجی متر مربع */
    fun polygonArea(points: List<Pair<Double, Double>>): Double {
        require(points.distinct().size >= 3) { "حداقل ۳ نقطه متفاوت لازم است" }
        val origin = points.first()
        var sum = 0.0
        for (index in 1 until points.lastIndex) {
            val first = points[index]
            val second = points[index + 1]
            sum += (first.first - origin.first) * (second.second - origin.second) -
                (second.first - origin.first) * (first.second - origin.second)
        }
        require(sum != 0.0) { "مساحت صفر است؛ مختصات و ترتیب رأس‌ها را بررسی کنید" }
        return abs(sum) / 2.0
    }

    /** عناصر قوس دایره‌ای */
    data class Curve(
        val tangentT: Double, val lengthL: Double, val longChord: Double,
        val externalE: Double, val middleM: Double, val degreeCurve: Double
    )

    fun circularCurve(radius: Double, deltaDeg: Double): Curve {
        require(radius > 0) { "شعاع باید مثبت باشد" }
        require(deltaDeg > 0 && deltaDeg < 180) { "زاویه انحراف باید بین ۰ و ۱۸۰ درجه باشد" }
        val delta = Math.toRadians(deltaDeg)
        val t = radius * tan(delta / 2)
        val l = radius * delta
        val lc = 2 * radius * sin(delta / 2)
        val e = radius * (1 / cos(delta / 2) - 1)
        val m = radius * (1 - cos(delta / 2))
        val dc = 180.0 * 100.0 / (PI * radius) // درجه منحنی برای قوس 100 متری
        return Curve(t, l, lc, e, m, dc)
    }

    /** فاصله افقی و اختلاف ارتفاع از فاصله شیب‌دار و زاویه قائم */
    fun slopeReduction(slopeDist: Double, verticalAngleDeg: Double): Pair<Double, Double> {
        require(slopeDist >= 0) { "فاصله نمی‌تواند منفی باشد" }
        require(verticalAngleDeg in -90.0..90.0) { "زاویه نسبت به افق باید بین منفی و مثبت ۹۰ درجه باشد" }
        if (abs(verticalAngleDeg) == 90.0) return 0.0 to Math.copySign(slopeDist, verticalAngleDeg)
        val a = Math.toRadians(verticalAngleDeg)
        return Pair(slopeDist * cos(a), slopeDist * sin(a))
    }

    /** تاخئومتری استادیا */
    fun stadia(intercept: Double, verticalAngleDeg: Double, k: Double = 100.0, c: Double = 0.0): Triple<Double, Double, Double> {
        require(intercept > 0 && k > 0) { "اختلاف قرائت و K باید مثبت باشند" }
        require(abs(verticalAngleDeg) < 90) { "قدر مطلق زاویه نسبت به افق باید کمتر از ۹۰ درجه باشد" }
        val a = Math.toRadians(verticalAngleDeg)
        require(k * intercept * cos(a) + c >= 0) { "فاصله منفی است؛ ثابت دستگاه را بررسی کنید" }
        val h = k * intercept * cos(a) * cos(a) + c * cos(a)
        val v = k * intercept * sin(2 * a) / 2 + c * sin(a)
        return Triple(h, v, hypot(h, v))
    }

    /** ترازیابی: اختلاف ارتفاع = BS - FS */
    fun leveling(knownElev: Double, bs: Double, fs: Double): Pair<Double, Double> {
        val dh = bs - fs
        return Pair(dh, knownElev + dh)
    }

    /** مساحت مثلث با سه ضلع (هرون) */
    fun triangleArea3Sides(a: Double, b: Double, c: Double): Double {
        val (small, middle, large) = listOf(a, b, c).sorted()
        require(small > 0 && small > large - middle) { "با این سه ضلع نمی‌توان مثلث ساخت" }
        return sqrt((large + (middle + small)) * (small - (large - middle)) *
            (small + (large - middle)) * (large + (middle - small))) / 4.0
    }

    /** مساحت مثلث با دو ضلع و زاویه بین */
    private fun validateTriangle(a: Double, b: Double, angleDeg: Double) {
        require(a > 0 && b > 0) { "طول ضلع‌ها باید مثبت باشد" }
        require(angleDeg > 0 && angleDeg < 180) { "زاویه بین دو ضلع باید بزرگ‌تر از ۰ و کوچک‌تر از ۱۸۰ باشد" }
    }

    fun triangleArea2SidesAngle(a: Double, b: Double, angleDeg: Double): Double {
        validateTriangle(a, b, angleDeg)
        return 0.5 * a * b * sin(Math.toRadians(angleDeg))
    }

    /** تبدیل فاصله روی نقشه (سانتی‌متر) به فاصله زمینی (متر) */
    fun mapToGround(mapCm: Double, scaleN: Double): Double {
        require(mapCm >= 0 && scaleN > 0) { "فاصله نباید منفی باشد و مخرج مقیاس باید مثبت باشد" }
        return mapCm / 100.0 * scaleN
    }

    /** ضلع سوم مثلث با دو ضلع و زاویه بین */
    fun thirdSide(a: Double, b: Double, angleDeg: Double): Double {
        validateTriangle(a, b, angleDeg)
        return hypot(a - b, 2 * sqrt(a) * sqrt(b) * sin(Math.toRadians(angleDeg) / 2))
    }
}
