package com.kevinxu.remaidata.data.model

import kotlin.math.floor
import kotlin.math.roundToInt

object Rating {
    /**
     * Single-chart rating.
     *
     * @param levelX10 chart constant × 10 (e.g. 13.7 → 137)
     * @param achiX10000 achievement × 10000 (e.g. 100.5% → 1005000)
     */
    fun single(levelX10: Int, achiX10000: Int): Int =
        (achiX10000.coerceAtMost(1005000) * levelX10 * multiplier(achiX10000) / 10000000).toInt()

    private fun multiplier(achiX10000: Int): Double = when (achiX10000) {
        in 1005000..Int.MAX_VALUE -> 22.4
        1004999 -> 22.2
        in 1000000..1004998 -> 21.6
        999999 -> 21.4
        in 995000..999998 -> 21.1
        in 990000..994999 -> 20.8
        989999 -> 20.6
        in 980000..989998 -> 20.3
        in 970000..979999 -> 20.0
        969999 -> 17.6
        in 940000..969998 -> 16.8
        in 900000..939999 -> 15.2
        in 800000..899999 -> 13.6
        799999 -> 12.8
        in 750000..799998 -> 12.0
        in 700000..749999 -> 11.2
        in 600000..699999 -> 9.6
        in 500000..599999 -> 8.0
        in 400000..499999 -> 6.4
        in 300000..399999 -> 4.8
        in 200000..299999 -> 3.2
        in 100000..199999 -> 1.6
        else -> 0.0
    }

    /** The chart constant behind an unrounded [rating], or null if that achievement gives none. */
    fun constant(rating: Double, achievement: Double): Double? {
        val achi = (achievement * 10000).roundToInt()
        val perLevel = achi.coerceAtMost(1005000) * multiplier(achi) / 1000000
        return if (perLevel > 0) (rating / perLevel * 10).roundToInt() / 10.0 else null
    }

    /** [allPerfect] adds the +1 bonus that AP / AP+ charts have received since CiRCLE. */
    fun single(ds: Double, achievement: Double, allPerfect: Boolean = false): Int {
        val base = single((ds * 10).roundToInt(), (achievement * 10000).roundToInt())
        return if (allPerfect && base > 0) base + 1 else base
    }

    /** One row of the target-rating table: the lowest achievement at a constant that yields [rating]. */
    data class Target(val ds: Double, val achievement: Double, val rating: Int, val totalIfAll: Int)

    /**
     * For a target total rating, lists (constant, minimum achievement) pairs whose single rating
     * reaches `target / 50` (rounded up, so 50 such charts do reach the target), keeping the highest constant for each achievement threshold.
     */
    fun targets(targetTotal: Int): List<Target> {
        if (targetTotal <= 0) return emptyList()
        val perChart = (targetTotal + 49) / 50
        val minLevel = (10..150).firstOrNull { single(it, 1005000) >= perChart } ?: return emptyList()
        val byAchievement = linkedMapOf<Int, Int>()
        for (level in 150 downTo minLevel) {
            val achi = reachableAchievement(level, perChart)
            if (achi == 800000 || achi == 900000 || achi == 940000 || achi in 970000..1010000) {
                byAchievement[achi] = level
            }
        }
        return byAchievement.map { (achi, level) ->
            val r = single(level, achi)
            Target(level / 10.0, achi / 10000.0, r, r * 50)
        }.sortedByDescending { it.ds }
    }

    private fun reachableAchievement(level: Int, rating: Int): Int {
        if (single(level, 1005000) < rating) return 1010001
        var maxAchi = 1010000
        var minAchi = 0
        repeat(21) {
            if (maxAchi - minAchi >= 2) {
                val mid = floor((maxAchi.toDouble() + minAchi) / 2).toInt()
                if (single(level, mid) < rating) minAchi = mid else maxAchi = mid
            }
        }
        return maxAchi
    }
}

/**
 * Best 50 split: 35 older-version charts + 15 current-version charts.
 *
 * Utage charts never count. Records of songs missing from the local library count as current-version:
 * the library is only ever behind, so an unknown song is one that was just added.
 */
data class Best50(
    val old: List<Record>,
    val new: List<Record>,
) {
    val oldTotal: Int get() = old.sumOf { it.rating }
    val newTotal: Int get() = new.sumOf { it.rating }
    val total: Int get() = oldTotal + newTotal

    /** How much the total rises if this chart reaches [rating]. */
    fun gain(songId: Int, levelIndex: Int, isNewSong: Boolean, rating: Int): Int {
        val list = if (isNewSong) new else old
        val counted = list.firstOrNull { it.songId == songId && it.levelIndex == levelIndex }
        val replaced = counted?.rating ?: if (list.size < size(isNewSong)) 0 else list.last().rating
        return (rating - replaced).coerceAtLeast(0)
    }

    companion object {
        private const val OLD_SIZE = 35
        private const val NEW_SIZE = 15

        fun size(isNewSong: Boolean): Int = if (isNewSong) NEW_SIZE else OLD_SIZE

        fun from(records: List<Record>, isNewSong: (Int) -> Boolean?): Best50 {
            val sorted = records.filterNot { it.isUtage }.sortedByDescending { it.rating }
            return Best50(
                old = sorted.filter { isNewSong(it.songId) == false }.take(OLD_SIZE),
                new = sorted.filter { isNewSong(it.songId) != false }.take(NEW_SIZE),
            )
        }
    }
}

/** FiNALE-era judgement counts → DX achievement conversion (from the original app). */
object FinaleConverter {
    data class Judge(val perfect: Int, val great: Int, val good: Int, val miss: Int) {
        val count get() = perfect + great + good + miss
    }

    sealed interface Result {
        data class Range(val min: Double, val max: Double) : Result
        data class Exact(val value: Double) : Result
        data object InvalidBreak : Result
        data object Empty : Result
    }

    fun convert(tap: Judge, hold: Judge, slide: Judge, brk: Judge, breakScore: Int): Result {
        val total = tap.count * 10 + hold.count * 20 + slide.count * 30 + brk.count * 50
        if (total == 0 || brk.count == 0) return Result.Empty
        val base = tap.perfect * 10 + tap.great * 8 + tap.good * 5 +
            hold.perfect * 20 + hold.great * 16 + hold.good * 10 +
            slide.perfect * 30 + slide.great * 24 + slide.good * 15
        val playMax = base + brk.perfect * 50 + brk.great * 40 + brk.good * 20
        val playMin = base + brk.perfect * 50 + brk.great * 25 + brk.good * 20
        val bc = brk.count.toDouble()
        return if (breakScore == 0) {
            val max = playMax.toDouble() / total * 100 + brk.perfect / bc * 1 + brk.great / bc * 0.4 + brk.good / bc * 0.3
            val min = playMin.toDouble() / total * 100 + brk.perfect / bc * 0.5 + brk.great / bc * 0.4 + brk.good / bc * 0.3
            Result.Range(min, max)
        } else {
            if (brk.great > 0 || brk.good > 0 || brk.miss > 0 ||
                brk.perfect * 2600 < breakScore || brk.perfect * 2500 > breakScore
            ) {
                Result.InvalidBreak
            } else {
                val bonus = 1 - 0.25 * (brk.count * 2600 - breakScore) / 50 / brk.count
                Result.Exact(playMax.toDouble() / total * 100 + bonus)
            }
        }
    }
}
