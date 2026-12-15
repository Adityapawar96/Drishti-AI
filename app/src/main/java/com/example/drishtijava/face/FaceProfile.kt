package com.example.drishtijava.face

/** Private face identity data; reference embeddings are never exposed as mutable arrays. */
class FaceProfile(
    @JvmField val id: String,
    @JvmField val name: String,
    references: List<FloatArray>
) {
    private val storedReferences: List<FloatArray> = references.map { it.clone() }

    fun getReferences(): List<FloatArray> = storedReferences.map { it.clone() }
}
