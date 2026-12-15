package com.example.drishtijava.face

/** Accepts an identity only when it wins at least two of the latest three valid samples. */
class IdentityConsensus {
    private val recent = ArrayDeque<String>()

    fun addSample(matchedName: String?): String? {
        recent.addLast(matchedName ?: "")
        while (recent.size > 3) recent.removeFirst()
        if (matchedName == null) return null
        val counts = HashMap<String, Int>()
        for (candidate in recent) {
            if (candidate.isNotEmpty()) {
                counts[candidate] = (counts[candidate] ?: 0) + 1
            }
        }
        return counts.entries.firstOrNull { it.value >= 2 }?.key
    }

    fun clear() {
        recent.clear()
    }
}
