package com.sues.campusassistant.data

import com.sues.campusassistant.model.ScoreRecord

object AcademicMetrics {
    fun gpa(scores: Iterable<ScoreRecord>): Double {
        val evaluated = scores.filter(ScoreRecord::evaluated)
        val credits = evaluated.sumOf(ScoreRecord::credit)
        if (credits <= 0.0) return 0.0
        return evaluated.sumOf { it.credit * it.gradePoint } / credits
    }

    fun credits(scores: Iterable<ScoreRecord>): Double =
        scores.filter(ScoreRecord::evaluated).sumOf(ScoreRecord::credit)
}
