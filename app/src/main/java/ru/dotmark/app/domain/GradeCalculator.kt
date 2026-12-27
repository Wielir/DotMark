package ru.dotmark.app.domain

import ru.dotmark.app.data.api.MarkInfo
import kotlin.math.ceil

object GradeCalculator {
    fun weightedAverage(marks: List<MarkInfo>): Double? {
        val numeric = marks.mapNotNull { m ->
            val v = m.numericValue ?: m.value.toIntOrNull()
            if (v != null && v in 1..5) v to (if (m.weight > 0.0) m.weight else 1.0) else null
        }
        if (numeric.isEmpty()) return null
        val sumWeighted = numeric.sumOf { it.first * it.second }
        val sumWeights = numeric.sumOf { it.second }
        return if (sumWeights > 0.0) sumWeighted / sumWeights else null
    }

    /**
     * Returns how many consecutive grades of [gradeToAdd] (with weight 1.0) are needed
     * to raise the weighted average to at least [targetAverage].
     * Returns 0 if already at or above target, or null if unreachable (e.g. target >= gradeToAdd).
     */
    fun gradesNeededForTarget(
        marks: List<MarkInfo>,
        targetAverage: Double,
        gradeToAdd: Int = 5
    ): Int? {
        val numeric = marks.mapNotNull { m ->
            val v = m.numericValue ?: m.value.toIntOrNull()
            if (v != null && v in 1..5) v to (if (m.weight > 0.0) m.weight else 1.0) else null
        }
        if (numeric.isEmpty()) return null
        val currentSum = numeric.sumOf { it.first * it.second }
        val currentWeight = numeric.sumOf { it.second }
        val currentAvg = currentSum / currentWeight
        if (currentAvg >= targetAverage - 1e-6) return 0
        if (gradeToAdd <= targetAverage) return null
        val raw = (targetAverage * currentWeight - currentSum) / (gradeToAdd - targetAverage)
        return ceil(raw - 1e-9).toInt().coerceAtLeast(1)
    }

    fun recommendedTargets(marks: List<MarkInfo>): List<Pair<Double, Int>> {
        val avg = weightedAverage(marks) ?: return emptyList()
        val candidates = listOf(3.5, 4.0, 4.5, 4.6, 4.75, 5.0)
        return candidates
            .filter { it > avg + 0.01 }
            .mapNotNull { target ->
                val need = gradesNeededForTarget(marks, target, gradeToAdd = 5)
                if (need != null && need in 1..20) target to need else null
            }
            .take(2)
    }
}
