package com.example.rafiqalquran.data.quran

import java.util.Collections

/**
 * A copy that rejects every mutator.
 *
 * `List` is read-only only at compile time: an `ArrayList` handed out as `List` can still be
 * mutated through a cast. Everything the repository exposes goes through this so the canonical
 * content cannot be changed even by reflection-free casting.
 */
internal fun <T> List<T>.immutableCopy(): List<T> = Collections.unmodifiableList(ArrayList(this))
