package com.kevinxu.remaidata.data.model

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** One score next to those of everybody else on that chart. */
@Immutable
data class Standing(
    val song: Song,
    val chart: Chart,
    val record: Record,
    /** Share of players this score beats, 0 to 1. */
    val share: Double,
    /** Share the player usually beats at this difficulty. */
    val usual: Double,
    /** The achievement that would beat [usual] here. */
    val reachable: Double,
    /** Null if the chart has not been tagged. */
    val patterns: List<Int>?,
) {
    /** How far this score is from the player's usual, in standard deviations of all players. */
    val gap: Double = Normal.quantile(share) - Normal.quantile(usual)

    val isShort: Boolean get() = gap <= SHORT && reachable > record.achievements

    /** What to aim for: [reachable] rounded down, so that it does not name a rank that is out of reach. */
    val goal: Double = (floor(reachable * 10) / 10).takeIf { it > record.achievements } ?: reachable

    /** What the score lacks of [goal]. */
    val missing: Double get() = goal - record.achievements

    private companion object {
        /** About twelve in a hundred players. Closer than that is the same level. */
        const val SHORT = -0.3
    }
}

/** How much is [missing][Standing.missing]: what one good run makes up for, what takes a few, and what takes practice. */
enum class Shortfall(private val below: Double) {
    Slight(0.5), Moderate(2.0), Large(Double.POSITIVE_INFINITY);

    companion object {
        fun of(missing: Double): Shortfall = entries.first { missing < it.below }
    }
}

@Immutable
data class LevelForm(val level: String, val share: Double, val charts: Int)

@Immutable
data class PatternForm(
    val pattern: Pattern,
    /** Share of players beaten on charts with this pattern, all else being equal. */
    val share: Double,
    val charts: Int,
    /** Whether the difference to the usual share is unlikely to be chance. */
    val isClear: Boolean,
)

/**
 * What a player is good and bad at, judged against everybody else instead of by the points lost: some patterns cost
 * everyone points, and being no worse at them than others is not a weakness.
 */
@Immutable
data class Strengths(
    /** Share of players the player usually beats. */
    val usual: Double,
    val levels: List<LevelForm>,
    /** Weakest first. Empty if there are too few scores on tagged charts. */
    val patterns: List<PatternForm>,
    /** Every score that was looked at, those furthest below the usual first. */
    val standings: List<Standing>,
) {
    /** Scores below the usual, those that lack the least first. */
    val short: List<Standing> = standings.filter { it.isShort }.sortedBy { it.missing }

    val shortBy: Map<Shortfall, List<Standing>> = short.groupBy { Shortfall.of(it.missing) }

    companion object {
        /** Fewer scores than this say nothing about what is usual. */
        private const val MIN_SCORES = 30

        /** Only charts from this far below the constants of the best 50 on: easier ones are rarely played in earnest. */
        private const val RANGE = 1.5

        /** Null if there are too few scores. */
        fun from(songs: Map<Int, Song>, records: List<Record>, stats: Map<Int, List<ChartStat>>, tags: ChartPatterns): Strengths? {
            val scores = records.mapNotNull { record ->
                val song = songs[record.songId]?.takeUnless { it.isUtage } ?: return@mapNotNull null
                val chart = song.charts.getOrNull(record.levelIndex) ?: return@mapNotNull null
                val stat = stats[song.id]?.getOrNull(chart.index) ?: return@mapNotNull null
                Score(song, chart, record, stat, stat.shareBelow(record.achievements) ?: return@mapNotNull null)
            }
            val best = scores.sortedByDescending { it.record.rating }.take(50)
            if (best.isEmpty()) return null
            val from = best.map { it.chart.ds }.sorted()[best.size / 2] - RANGE
            val usual = Usual(scores)
            val standings = scores.filter { it.chart.ds >= from - 1e-6 }.map { score ->
                val share = Normal.cumulative(usual.at(score.chart.ds))
                Standing(
                    score.song, score.chart, score.record, score.share, share,
                    reachable = score.stat.achievementAt(share) ?: score.record.achievements,
                    patterns = tags.of(score.song, score.chart),
                )
            }.sortedBy { it.gap }
            if (standings.size < MIN_SCORES) return null
            val overall = standings.map { it.share }.median()
            return Strengths(
                usual = overall,
                levels = levels(standings),
                patterns = PatternModel.fit(standings, tags.patterns, overall),
                standings = standings,
            )
        }

        private fun levels(standings: List<Standing>): List<LevelForm> = standings.groupBy { it.chart.level }
            .filter { it.value.size >= 5 }
            .map { (level, own) -> LevelForm(level, own.map { it.share }.median(), own.size) }
            .sortedBy { LevelLabels.indexOf(it.level) }
    }

    private class Score(val song: Song, val chart: Chart, val record: Record, val stat: ChartStat, val share: Double)

    /** The median of the player's scores near a difficulty, as a quantile of all players. */
    private class Usual(scores: List<Score>) {
        private val byShare = scores.map { it.chart.ds to Normal.quantile(it.share) }.sortedBy { it.second }
        private val cache = HashMap<Int, Double>()

        fun at(ds: Double): Double = cache.getOrPut((ds * 10).roundToInt()) {
            val weights = byShare.map { exp(-((it.first - ds) / 0.25).pow(2)) }
            val half = weights.sum() / 2
            var sum = 0.0
            byShare[weights.indexOfFirst { sum += it; sum >= half }].second
        }
    }
}

/** What there is to say about a player's strengths, or why there is nothing. */
@Immutable
sealed interface Analysis {
    data object NoScores : Analysis
    data object NoStatistics : Analysis
    data object TooFew : Analysis
    data class Done(val strengths: Strengths) : Analysis

    companion object {
        fun of(songs: Map<Int, Song>, records: List<Record>, stats: Map<Int, List<ChartStat>>, tags: ChartPatterns): Analysis = when {
            records.isEmpty() -> NoScores
            stats.isEmpty() -> NoStatistics
            else -> Strengths.from(songs, records, stats, tags)?.let(::Done) ?: TooFew
        }
    }
}

/**
 * How much each pattern moves the player's standing. Charts mostly have several, so all are estimated together; and
 * the fewer charts there are to tell from, the closer an estimate stays to zero.
 */
internal object PatternModel {
    /** Below this many tagged scores any result would be chance. */
    private const val MIN_SCORES = 100

    /** Patterns with fewer charts than this, or missing from fewer, are left out. */
    private const val MIN_CHARTS = 20

    /** Weight of the assumption that a pattern makes no difference, in charts. */
    private const val CAUTION = 20.0

    /** On shuffled scores this lets about one false alarm through in three players. */
    private const val CLEAR = 2.2

    fun fit(standings: List<Standing>, patterns: List<Pattern>, usual: Double): List<PatternForm> {
        val tagged = standings.filter { it.patterns != null }
        val n = tagged.size
        if (n < MIN_SCORES) return emptyList()
        val counts = patterns.associateWith { pattern -> tagged.count { pattern.id in it.patterns.orEmpty() } }
        val shown = patterns.filter { counts.getValue(it) in MIN_CHARTS..n - MIN_CHARTS }
        if (shown.isEmpty()) return emptyList()

        val gaps = tagged.map { it.gap }.limited()
        val rows = tagged.map { standing ->
            DoubleArray(shown.size) { i -> (if (shown[i].id in standing.patterns.orEmpty()) 1.0 else 0.0) - counts.getValue(shown[i]) / n.toDouble() }
        }
        val normal = Array(shown.size) { i ->
            DoubleArray(shown.size) { j -> rows.sumOf { it[i] * it[j] } + if (i == j) CAUTION else 0.0 }
        }
        val inverse = normal.inverse()
        val moments = DoubleArray(shown.size) { i -> rows.indices.sumOf { rows[it][i] * gaps[it] } }
        val variance = gaps.sumOf { it * it } / n
        return shown.mapIndexed { i, pattern ->
            val effect = moments.indices.sumOf { inverse[i][it] * moments[it] }
            PatternForm(
                pattern,
                share = Normal.cumulative(Normal.quantile(usual) + effect),
                charts = counts.getValue(pattern),
                isClear = abs(effect) >= CLEAR * sqrt(variance * inverse[i][i]),
            )
        }.sortedBy { it.share }
    }

    /** Centered, and with outliers pulled in: a chart played once and given up would outweigh dozens of others. */
    private fun List<Double>.limited(): List<Double> {
        val middle = median()
        val limit = 1.5 * sqrt(sumOf { (it - middle).pow(2) } / size)
        val pulled = map { (it - middle).coerceIn(-limit, limit) }
        val mean = pulled.sum() / size
        return pulled.map { it - mean }
    }

    /** Gauss-Jordan elimination; the matrix is small, symmetric and never singular. */
    private fun Array<DoubleArray>.inverse(): Array<DoubleArray> {
        val n = size
        val work = Array(n) { i -> DoubleArray(2 * n) { j -> if (j < n) this[i][j] else if (j == n + i) 1.0 else 0.0 } }
        for (column in 0 until n) {
            val pivot = (column until n).maxBy { abs(work[it][column]) }
            work[column] = work[pivot].also { work[pivot] = work[column] }
            val divisor = work[column][column]
            for (j in work[column].indices) work[column][j] /= divisor
            for (row in 0 until n) {
                val factor = work[row][column]
                if (row != column && factor != 0.0) for (j in work[row].indices) work[row][j] -= factor * work[column][j]
            }
        }
        return Array(n) { i -> work[i].copyOfRange(n, 2 * n) }
    }
}

private fun List<Double>.median(): Double = sorted()[size / 2]

/** The standard normal distribution. */
internal object Normal {
    /** Shares outside of this are down to a handful of players. */
    private const val EDGE = 0.003

    /** Zelen and Severo's approximation, good to seven digits. */
    fun cumulative(z: Double): Double {
        val t = 1 / (1 + 0.2316419 * abs(z))
        val tail = 0.3989422804 * exp(-z * z / 2) *
            t * (0.319381530 + t * (-0.356563782 + t * (1.781477937 + t * (-1.821255978 + t * 1.330274429))))
        return if (z >= 0) 1 - tail else tail
    }

    /** Inverse of [cumulative], by bisection. */
    fun quantile(share: Double): Double {
        val wanted = share.coerceIn(EDGE, 1 - EDGE)
        var low = -3.0
        var high = 3.0
        repeat(40) {
            val middle = (low + high) / 2
            if (cumulative(middle) < wanted) low = middle else high = middle
        }
        return (low + high) / 2
    }
}
