package com.example.drishtijava.face

import kotlin.math.sqrt

object FaceMath {
    private const val MIN_PROFILE_SCORE_MARGIN = 0.04f

    @JvmStatic
    fun normalized(embedding: FloatArray?): FloatArray {
        if (embedding == null || embedding.isEmpty()) return FloatArray(0)
        var squared = 0.0
        for (value in embedding) {
            if (value.isNaN() || value.isInfinite()) return FloatArray(0)
            squared += value * value
        }
        if (squared < 1e-12) return FloatArray(0)
        val norm = sqrt(squared).toFloat()
        return FloatArray(embedding.size) { index -> embedding[index] / norm }
    }

    @JvmStatic
    fun averageNormalized(embeddings: List<FloatArray>?): FloatArray {
        if (embeddings.isNullOrEmpty()) return FloatArray(0)
        val length = embeddings[0].size
        val average = FloatArray(length)
        for (embedding in embeddings) {
            if (embedding.size != length) return FloatArray(0)
            for (i in 0 until length) average[i] += embedding[i]
        }
        return normalized(average)
    }

    @JvmStatic
    fun cosineSimilarity(first: FloatArray?, second: FloatArray?): Float {
        if (first == null || second == null || first.isEmpty() || first.size != second.size) {
            return -1f
        }
        val a = normalized(first)
        val b = normalized(second)
        if (a.isEmpty() || b.isEmpty()) return -1f
        var score = 0f
        for (i in a.indices) score += a[i] * b[i]
        return score
    }

    @JvmStatic
    fun bestMatch(
        embedding: FloatArray?,
        profiles: List<FaceProfile>,
        threshold: Float
    ): Match {
        var bestName: String? = null
        var bestScore = -1f
        var secondBestScore = -1f
        for (profile in profiles) {
            var profileScore = -1f
            for (reference in profile.getReferences()) {
                val score = cosineSimilarity(embedding, reference)
                if (score > profileScore) profileScore = score
            }
            if (profileScore > bestScore) {
                secondBestScore = bestScore
                bestScore = profileScore
                bestName = profile.name
            } else if (profileScore > secondBestScore) {
                secondBestScore = profileScore
            }
        }
        val clearlyBest = secondBestScore < 0f ||
            bestScore - secondBestScore >= MIN_PROFILE_SCORE_MARGIN
        return Match(if (bestScore >= threshold && clearlyBest) bestName else null, bestScore)
    }

    data class Match(
        @JvmField val name: String?,
        @JvmField val score: Float
    )
}
