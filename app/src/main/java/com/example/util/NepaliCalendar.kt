package com.example.util

import java.util.Calendar
import java.util.Locale

data class BsDate(val year: Int, val month: Int, val day: Int) : Comparable<BsDate> {
    override fun compareTo(other: BsDate): Int {
        if (year != other.year) return year - other.year
        if (month != other.month) return month - other.month
        return day - other.day
    }

    fun toIsoString(): String = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun format(isNepali: Boolean): String {
        val monthName = if (isNepali) NepaliCalendar.monthsNe[month - 1] else NepaliCalendar.monthsEn[month - 1]
        val y = if (isNepali) NepaliCalendar.toNepaliDigits(year.toString()) else year.toString()
        val d = if (isNepali) NepaliCalendar.toNepaliDigits(day.toString()) else day.toString()
        return if (isNepali) "$y $monthName $d" else "$monthName $d, $y BS"
    }

    companion object {
        fun parseOrNull(value: String?): BsDate? {
            if (value.isNullOrBlank()) return null
            val parts = value.trim().split("-", "/", ".")
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            if (!NepaliCalendar.isValidBsDate(y, m, d)) return null
            return BsDate(y, m, d)
        }
    }
}

/**
 * Offline Bikram Sambat (BS) <-> Gregorian (AD) converter.
 * Anchor: BS 2000-01-01 == AD 1943-04-14.
 * Covers BS 2000 through BS 2090 (AD 1943 through AD 2034).
 */
object NepaliCalendar {

    const val MIN_BS_YEAR = 2000
    const val MAX_BS_YEAR = 2090

    val monthsEn = listOf(
        "Baisakh", "Jestha", "Ashadh", "Shrawan", "Bhadra", "Ashwin",
        "Kartik", "Mangsir", "Poush", "Magh", "Falgun", "Chaitra"
    )

    val monthsNe = listOf(
        "वैशाख", "जेठ", "असार", "साउन", "भदौ", "असोज",
        "कात्तिक", "मंसिर", "पुस", "माघ", "फागुन", "चैत"
    )

    private val adMonthNamesShort = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    // Days in each BS month (Baisakh..Chaitra) from BS 2000 to BS 2090
    private val bsMonthDays: Map<Int, IntArray> = mapOf(
        2000 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2001 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2002 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2003 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2004 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2005 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2006 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2007 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2008 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 29, 31),
        2009 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2010 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2011 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2012 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2013 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2014 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2015 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2016 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2017 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2018 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2019 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2020 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2021 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2022 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2023 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2024 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2025 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2026 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2027 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2028 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2029 to intArrayOf(31, 31, 32, 31, 32, 30, 30, 29, 30, 29, 30, 30),
        2030 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2031 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2032 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2033 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2034 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2035 to intArrayOf(30, 32, 31, 32, 31, 31, 29, 30, 30, 29, 29, 31),
        2036 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2037 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2038 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2039 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2040 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2041 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2042 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2043 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2044 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2045 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2046 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2047 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2048 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2049 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2050 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2051 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2052 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2053 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2054 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2055 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2056 to intArrayOf(31, 31, 32, 31, 32, 30, 30, 29, 30, 29, 30, 30),
        2057 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2058 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2059 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2060 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2061 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2062 to intArrayOf(30, 32, 31, 32, 31, 31, 29, 30, 29, 30, 29, 31),
        2063 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2064 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2065 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2066 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 29, 31),
        2067 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2068 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2069 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2070 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2071 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2072 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2073 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2074 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2075 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2076 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2077 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2078 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2079 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2080 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2081 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 30, 29, 30, 30, 30),
        2082 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 30, 30),
        2083 to intArrayOf(31, 31, 32, 31, 31, 30, 30, 30, 29, 30, 30, 30),
        2084 to intArrayOf(31, 31, 32, 31, 31, 30, 30, 30, 29, 30, 30, 30),
        2085 to intArrayOf(31, 32, 31, 32, 30, 31, 30, 30, 29, 30, 30, 30),
        2086 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 30, 30),
        2087 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 30, 29, 30, 30, 30),
        2088 to intArrayOf(30, 31, 32, 32, 30, 31, 30, 30, 29, 30, 30, 30),
        2089 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 30, 30),
        2090 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 30, 30),
    )

    private const val YEAR_COUNT = MAX_BS_YEAR - MIN_BS_YEAR + 1

    // Indexed arrays & cumulative day offsets for O(1)/O(log N) allocation-free BS <-> AD math
    private val bsMonthDaysArray: Array<IntArray> = Array(YEAR_COUNT) { idx ->
        bsMonthDays[MIN_BS_YEAR + idx] ?: IntArray(12) { 30 }
    }
    private val bsYearStartOffsets = LongArray(YEAR_COUNT + 1)
    private val bsMonthStartOffsets: Array<IntArray> = Array(YEAR_COUNT) { IntArray(12) }

    init {
        var acc = 0L
        for (i in 0 until YEAR_COUNT) {
            bsYearStartOffsets[i] = acc
            val row = bsMonthDaysArray[i]
            val mOff = bsMonthStartOffsets[i]
            var mAcc = 0
            for (m in 0 until 12) {
                mOff[m] = mAcc
                mAcc += row[m]
            }
            acc += mAcc
        }
        bsYearStartOffsets[YEAR_COUNT] = acc
    }

    // Howard Hinnant civil-day <-> epoch-day math (zero Calendar/TimeZone allocations, API 24+ safe)
    private fun epochDayOfAd(year: Int, month: Int, day: Int): Long {
        val y = year - (if (month <= 2) 1 else 0)
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val doy = (153 * (month + (if (month > 2) -3 else 9)) + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return (era * 146097 + doe - 719468).toLong()
    }

    private fun adFromEpochDay(epochDay: Long): Triple<Int, Int, Int> {
        val z = epochDay + 719468L
        val era = (if (z >= 0) z else z - 146096L) / 146097L
        val doe = z - era * 146097L
        val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
        val y = yoe + era * 400L
        val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
        val mp = (5L * doy + 2L) / 153L
        val d = (doy - (153L * mp + 2L) / 5L + 1L).toInt()
        val m = (mp + (if (mp < 10L) 3L else -9L)).toInt()
        val yr = (y + (if (m <= 2) 1L else 0L)).toInt()
        return Triple(yr, m, d)
    }

    private val anchorAdEpochDay: Long = epochDayOfAd(1943, 4, 14)

    private fun isLeapAdYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    fun daysInBsMonth(year: Int, month: Int): Int {
        if (year !in MIN_BS_YEAR..MAX_BS_YEAR || month !in 1..12) return 30
        return bsMonthDaysArray[year - MIN_BS_YEAR][month - 1]
    }

    fun isValidBsDate(year: Int, month: Int, day: Int): Boolean {
        if (year !in MIN_BS_YEAR..MAX_BS_YEAR) return false
        if (month !in 1..12) return false
        return day in 1..daysInBsMonth(year, month)
    }

    fun todayAdIso(): String {
        val cal = Calendar.getInstance()
        return formatAdIso(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun parseAdIso(iso: String?): Triple<Int, Int, Int>? {
        if (iso.isNullOrBlank()) return null
        val trimmed = iso.trim()
        // Fast path for standard ASCII YYYY-MM-DD
        if (trimmed.length == 10 && trimmed[4] == '-' && trimmed[7] == '-') {
            val y = trimmed.substring(0, 4).toIntOrNull()
            val m = trimmed.substring(5, 7).toIntOrNull()
            val d = trimmed.substring(8, 10).toIntOrNull()
            if (y != null && m != null && d != null &&
                y in 1900..2200 && m in 1..12 && d in 1..maxDaysInAdMonth(y, m)
            ) {
                return Triple(y, m, d)
            }
        }
        val parts = trimmed.split("-", "/", ".")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        if (y !in 1900..2200 || m !in 1..12 || d !in 1..maxDaysInAdMonth(y, m)) return null
        return Triple(y, m, d)
    }

    fun formatAdIso(year: Int, month: Int, day: Int): String = buildString(10) {
        if (year < 1000) append('0')
        if (year < 100) append('0')
        if (year < 10) append('0')
        append(year)
        append('-')
        if (month < 10) append('0')
        append(month)
        append('-')
        if (day < 10) append('0')
        append(day)
    }

    fun adToBs(year: Int, month: Int, day: Int): BsDate? {
        if (year !in 1900..2200 || month !in 1..12 || day !in 1..maxDaysInAdMonth(year, month)) return null
        val diff = epochDayOfAd(year, month, day) - anchorAdEpochDay
        if (diff < 0L || diff >= bsYearStartOffsets[YEAR_COUNT]) return null

        var low = 0
        var high = YEAR_COUNT - 1
        while (low < high) {
            val mid = (low + high + 1) ushr 1
            if (bsYearStartOffsets[mid] <= diff) low = mid else high = mid - 1
        }

        val yearIdx = low
        var rem = (diff - bsYearStartOffsets[yearIdx]).toInt()
        val row = bsMonthDaysArray[yearIdx]
        for (mIndex in 0..11) {
            val mdays = row[mIndex]
            if (rem < mdays) {
                return BsDate(MIN_BS_YEAR + yearIdx, mIndex + 1, rem + 1)
            }
            rem -= mdays
        }
        return null
    }

    fun adIsoToBs(adIso: String?): BsDate? {
        val (y, m, d) = parseAdIso(adIso) ?: return null
        return adToBs(y, m, d)
    }

    fun bsToAdIso(bsDate: BsDate): String? {
        if (!isValidBsDate(bsDate.year, bsDate.month, bsDate.day)) return null
        val yearIdx = bsDate.year - MIN_BS_YEAR
        val totalDays = bsYearStartOffsets[yearIdx] + bsMonthStartOffsets[yearIdx][bsDate.month - 1] + (bsDate.day - 1)
        val (adY, adM, adD) = adFromEpochDay(anchorAdEpochDay + totalDays)
        return formatAdIso(adY, adM, adD)
    }

    fun daysBetweenAd(fromIso: String, toIso: String): Long? {
        val f = parseAdIso(fromIso) ?: return null
        val t = parseAdIso(toIso) ?: return null
        return epochDayOfAd(t.first, t.second, t.third) - epochDayOfAd(f.first, f.second, f.third)
    }

    fun daysFromToday(targetAdIso: String?): Long? {
        if (targetAdIso.isNullOrBlank()) return null
        val t = parseAdIso(targetAdIso) ?: return null
        val cal = Calendar.getInstance()
        val todayEpoch = epochDayOfAd(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        return epochDayOfAd(t.first, t.second, t.third) - todayEpoch
    }

    fun calculateAge(dobAdIso: String?): Int? {
        val dob = parseAdIso(dobAdIso) ?: return null
        val cal = Calendar.getInstance()
        val curY = cal.get(Calendar.YEAR)
        val curM = cal.get(Calendar.MONTH) + 1
        val curD = cal.get(Calendar.DAY_OF_MONTH)
        var age = curY - dob.first
        if (curM < dob.second || (curM == dob.second && curD < dob.third)) {
            age--
        }
        return age.coerceAtLeast(0)
    }

    fun nextBirthdayInfo(dobAdIso: String?, dobBsIso: String? = null, useBs: Boolean = false): Pair<String, Long>? {
        val cal = Calendar.getInstance()
        val todayY = cal.get(Calendar.YEAR)
        val todayM = cal.get(Calendar.MONTH) + 1
        val todayD = cal.get(Calendar.DAY_OF_MONTH)
        val todayEpoch = epochDayOfAd(todayY, todayM, todayD)

        if (useBs) {
            val dobBs = BsDate.parseOrNull(dobBsIso) ?: adIsoToBs(dobAdIso)
            val todayBs = adToBs(todayY, todayM, todayD)
            if (dobBs != null && todayBs != null) {
                var candidateYear = todayBs.year
                var candidateDay = dobBs.day.coerceAtMost(daysInBsMonth(candidateYear, dobBs.month))
                var candidateBs = BsDate(candidateYear, dobBs.month, candidateDay)
                var candidateAd = bsToAdIso(candidateBs)
                var diff = candidateAd?.let { parseAdIso(it) }?.let { (cy, cm, cd) ->
                    epochDayOfAd(cy, cm, cd) - todayEpoch
                }
                if (diff != null && diff < 0) {
                    candidateYear += 1
                    candidateDay = dobBs.day.coerceAtMost(daysInBsMonth(candidateYear, dobBs.month))
                    candidateBs = BsDate(candidateYear, dobBs.month, candidateDay)
                    candidateAd = bsToAdIso(candidateBs)
                    diff = candidateAd?.let { parseAdIso(it) }?.let { (cy, cm, cd) ->
                        epochDayOfAd(cy, cm, cd) - todayEpoch
                    }
                }
                if (candidateAd != null && diff != null) return candidateAd to diff
            }
        }

        val dob = parseAdIso(dobAdIso) ?: return null
        var targetYear = todayY
        var targetDay = dob.third.coerceAtMost(maxDaysInAdMonth(targetYear, dob.second))
        var diff = epochDayOfAd(targetYear, dob.second, targetDay) - todayEpoch
        if (diff < 0) {
            targetYear += 1
            targetDay = dob.third.coerceAtMost(maxDaysInAdMonth(targetYear, dob.second))
            diff = epochDayOfAd(targetYear, dob.second, targetDay) - todayEpoch
        }
        return formatAdIso(targetYear, dob.second, targetDay) to diff
    }

    private fun maxDaysInAdMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (isLeapAdYear(year)) 29 else 28
        else -> 30
    }

    fun formatAdDisplay(adIso: String?, isNepali: Boolean): String {
        val (y, m, d) = parseAdIso(adIso) ?: return adIso.orEmpty()
        val str = "${adMonthNamesShort[m - 1]} $d, $y AD"
        return if (isNepali) toNepaliDigits(str) else str
    }

    fun formatDualDate(adIso: String?, bsIso: String? = null, isNepali: Boolean): String {
        if (adIso.isNullOrBlank() && bsIso.isNullOrBlank()) return ""
        val bs = BsDate.parseOrNull(bsIso) ?: adIsoToBs(adIso)
        val resolvedAd = adIso ?: bs?.let { bsToAdIso(it) }
        val adText = resolvedAd?.let { formatAdDisplay(it, isNepali) }.orEmpty()
        val bsText = bs?.format(isNepali).orEmpty()
        return when {
            bsText.isNotEmpty() && adText.isNotEmpty() -> "$bsText • $adText"
            bsText.isNotEmpty() -> bsText
            else -> adText
        }
    }

    fun firstDayWeekdayOfBsMonth(year: Int, month: Int): Int {
        if (!isValidBsDate(year, month, 1)) return 0
        val yearIdx = year - MIN_BS_YEAR
        val epochDay = anchorAdEpochDay + bsYearStartOffsets[yearIdx] + bsMonthStartOffsets[yearIdx][month - 1]
        return (((epochDay + 4L) % 7L + 7L) % 7L).toInt() // 0 = Sunday .. 6 = Saturday
    }

    fun toNepaliDigits(input: String): String {
        val map = charArrayOf('०', '१', '२', '३', '४', '५', '६', '७', '८', '९')
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') sb.append(map[ch - '0']) else sb.append(ch)
        }
        return sb.toString()
    }

    fun toAsciiDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '०'..'९') sb.append(((ch - '०') + '0'.code).toChar()) else sb.append(ch)
        }
        return sb.toString()
    }

    fun adMonthName(month: Int, isNepali: Boolean): String {
        val en = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
        val ne = listOf(
            "जनवरी", "फेब्रुअरी", "मार्च", "अप्रिल", "मे", "जुन",
            "जुलाई", "अगस्ट", "सेप्टेम्बर", "अक्टोबर", "नोभेम्बर", "डिसेम्बर"
        )
        val idx = (month - 1).coerceIn(0, 11)
        return if (isNepali) ne[idx] else en[idx]
    }
}
