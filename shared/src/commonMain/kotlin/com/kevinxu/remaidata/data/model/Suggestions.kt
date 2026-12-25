package com.kevinxu.remaidata.data.model

import androidx.compose.runtime.Immutable
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

/** A chart worth playing: reaching [target] adds [gain] to the total rating. */
@Immutable
data class Suggestion(
    val song: Song,
    val chart: Chart,
    /** The player's best so far; null if they have not played it. */
    val record: Record?,
    val target: Rank,
    val gain: Int,
    /** Achievement to expect of the next play, going by the player's other scores. */
    val expected: Double,
)

/** Longer lists than this are no longer a suggestion. */
private const val LIST_SIZE = 30

/** How many charts the promised total takes; about one visit to the arcade. */
const val GOAL_SIZE = 5

/** The most worthwhile [charts], and the total after reaching the first [GOAL_SIZE] of them. */
@Immutable
data class Plan(val charts: List<Suggestion>, val totalAfter: Int)

/** What to play next, apart for charts with and without a score, and the [total] it starts from. */
@Immutable
data class Plans(val total: Int, val played: Plan, val unplayed: Plan) {
    companion object {
        fun of(songs: Map<Int, Song>, records: List<Record>, stats: Map<Int, List<ChartStat>>): Plans {
            val isNew = { id: Int -> songs[id]?.isNew }
            val best = Best50.from(records, isNew)
            fun plan(charts: List<Suggestion>) = Plan(charts.take(LIST_SIZE), Suggestions.totalAfter(charts.take(GOAL_SIZE), records, isNew))
            val (played, unplayed) = Suggestions.from(songs.values.toList(), records, stats, best).partition { it.record != null }
            return Plans(best.total, plan(played), plan(unplayed))
        }
    }
}

object Suggestions {
    /** Ranks people aim for; everything below A is a failed play. */
    private val Targets = Rank.entries.filter { it <= Rank.A }

    /** Below this many players the fitted constant says little, and the official one is used. */
    private const val MIN_PLAYERS = 100.0

    /** Charts whose target is further away than this are out of reach for now. */
    private const val MIN_EASE = 0.25

    /**
     * Charts that would raise the total, the most worthwhile first: what they add, weighted by how
     * close the target is. Closeness compares the points still lost at the target with those the player
     * loses now, so 100.4 → 100.5 is near and 99 → 100.5 is far.
     */
    fun from(songs: List<Song>, records: List<Record>, stats: Map<Int, List<ChartStat>>, best: Best50): List<Suggestion> {
        fun difficulty(songId: Int, chart: Int, ds: Double): Double =
            stats[songId]?.getOrNull(chart)?.takeIf { (it.cnt ?: 0.0) >= MIN_PLAYERS }?.fitDiff ?: ds

        val played = records.filterNot { it.isUtage }
        val own = played.associateBy { it.songId to it.levelIndex }
        val form = Form(played.map { difficulty(it.songId, it.levelIndex, it.ds) to it.achievements })

        val found = mutableListOf<Pair<Double, Suggestion>>()
        for (song in songs) {
            if (song.isUtage) continue
            for (chart in song.charts) {
                val record = own[song.id to chart.index]
                val expected = expected(record?.achievements, form.at(difficulty(song.id, chart.index, chart.ds))) ?: continue
                Targets.mapNotNull { target ->
                    if (record != null && record.achievements >= target.minAchievement) return@mapNotNull null
                    val gain = best.gain(song.id, chart.index, song.isNew, Rating.single(chart.ds, target.minAchievement))
                    val ease = (101 - target.minAchievement) / (101 - expected).coerceAtLeast(0.3)
                    if (gain == 0 || ease < MIN_EASE) return@mapNotNull null
                    gain * ease.coerceAtMost(1.0).pow(2) to Suggestion(song, chart, record, target, gain, expected)
                }.maxByOrNull { it.first }?.let { found += it }
            }
        }
        return found.sortedByDescending { it.first }.map { it.second }
    }

    /** What to expect of the next play. A score below the player's usual has room to grow; one above it is their level here. */
    private fun expected(own: Double?, usual: Double?): Double? = when {
        own == null -> usual
        usual == null || own >= usual -> own
        else -> (own + usual) / 2
    }

    /** The total rating once every one of [suggestions] is reached. */
    fun totalAfter(suggestions: List<Suggestion>, records: List<Record>, isNewSong: (Int) -> Boolean?): Int {
        val reached = suggestions.map {
            Record(achievements = it.target.minAchievement, ds = it.chart.ds, levelIndex = it.chart.index, songId = it.song.id)
        }
        val replaced = reached.mapTo(HashSet()) { it.songId to it.levelIndex }
        return Best50.from(records.filterNot { (it.songId to it.levelIndex) in replaced } + reached, isNewSong).total
    }

    /** The achievement a player usually gets at a difficulty: the median of their [scores], nearby ones counting most. */
    private class Form(scores: List<Pair<Double, Double>>) {
        private val byAchievement = scores.sortedBy { it.second }
        private val cache = HashMap<Int, Double?>()

        /** Null where the player has too few scores to tell. */
        fun at(difficulty: Double): Double? {
            val step = (difficulty * 10).roundToInt()
            if (step !in cache) cache[step] = median(step / 10.0)
            return cache[step]
        }

        private fun median(difficulty: Double): Double? {
            val weights = byAchievement.map { exp(-((it.first - difficulty) / 0.25).pow(2)) }
            val total = weights.sum()
            if (total < 3) return null
            var sum = 0.0
            val middle = weights.indexOfFirst { sum += it; sum >= total / 2 }
            return byAchievement[middle].second
        }
    }
}
