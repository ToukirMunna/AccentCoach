package com.toukirstudio.accentcoach.domain.engine

import com.toukirstudio.accentcoach.domain.model.AiCritique
import com.toukirstudio.accentcoach.domain.model.WeakArea
import com.toukirstudio.accentcoach.domain.model.WeakPointStat
import com.toukirstudio.accentcoach.domain.model.WordRating

/**
 * Pure-Kotlin aggregator that extracts recurring accent weak points across saved AI critiques.
 */
object WeakPointAggregator {

    fun aggregate(
        critiques: List<AiCritique>,
        maxItems: Int = 5,
        maxExamplesPerArea: Int = 3
    ): List<WeakPointStat> {
        if (critiques.isEmpty() || maxItems <= 0) return emptyList()

        val counts = LinkedHashMap<WeakArea, Int>()
        val examples = LinkedHashMap<WeakArea, LinkedHashSet<String>>()

        critiques.filter { it.wordsMatched }.forEach { critique ->
            val areasInTake = LinkedHashSet<WeakArea>()
            areasInTake.addAll(critique.weakAreas)

            critique.wordFeedback
                .filter { it.rating != WordRating.GOOD }
                .forEach { wf ->
                    val area = wf.weakArea ?: return@forEach
                    areasInTake.add(area)
                    val cleanWord = wf.word.trim().trim(',', '.', '!', '?', ';', ':', '"', '\'')
                    if (cleanWord.isNotEmpty()) {
                        val set = examples.getOrPut(area) { LinkedHashSet() }
                        if (set.size < maxExamplesPerArea) {
                            set.add(cleanWord)
                        }
                    }
                }

            areasInTake.forEach { area ->
                counts[area] = (counts[area] ?: 0) + 1
            }
        }

        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<WeakArea, Int>> { it.value }.thenBy { it.key.ordinal })
            .take(maxItems)
            .map { (area, count) ->
                WeakPointStat(
                    area = area,
                    hitCount = count,
                    recentExamples = examples[area]?.toList().orEmpty()
                )
            }
    }
}
