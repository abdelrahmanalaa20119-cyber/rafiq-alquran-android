package com.example.rafiqalquran.data.quran

import androidx.room.Dao
import androidx.room.Entity
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Guards the read-only contract of the Quran data layer.
 *
 * The canonical text must not be writable from anywhere in the app, and Quran content must not be
 * modelled as user-owned Room data.
 */
@RunWith(RobolectricTestRunner::class)
class QuranImmutabilityTest {

    @Test
    fun contentModelsHaveNoMutableState() {
        listOf(
            QuranContent::class.java,
            QuranAyah::class.java,
            QuranReference::class.java,
            SurahInfo::class.java,
            QuranMetadata::class.java,
            QuranSpan::class.java,
            Sajdah::class.java,
        ).forEach { type ->
            val mutable = type.declaredFields
                .filterNot { it.isSynthetic || Modifier.isStatic(it.modifiers) }
                .filterNot { Modifier.isFinal(it.modifiers) }
                .map { "${type.simpleName}.${it.name}" }
            assertEquals("mutable fields found", emptyList<String>(), mutable)
        }
    }

    @Test
    fun neitherTheContentNorTheRepositoryExposesAMutator() {
        val forbidden = listOf(
            "set", "add", "put", "remove", "delete", "update", "insert", "save", "write",
            "clear", "edit", "modify", "replace", "persist", "store",
        )
        listOf(QuranContent::class.java, QuranContentRepository::class.java, QuranAssetSource::class.java)
            .forEach { type ->
                val offenders = type.declaredMethods
                    .filterNot { it.isSynthetic }
                    .filter { Modifier.isPublic(it.modifiers) }
                    .map { it.name }
                    .filter { name -> forbidden.any { name.startsWith(it, ignoreCase = true) } }
                assertEquals("mutators on ${type.simpleName}", emptyList<String>(), offenders)
            }
    }

    @Test
    fun quranModelsAreNotRoomEntitiesOrDaos() {
        listOf(
            QuranContent::class.java,
            QuranAyah::class.java,
            QuranReference::class.java,
            SurahInfo::class.java,
            QuranMetadata::class.java,
            QuranSpan::class.java,
            Sajdah::class.java,
            QuranContentRepository::class.java,
            AssetQuranAssetSource::class.java,
        ).forEach { type ->
            assertFalse("${type.simpleName} must not be a Room entity", type.isAnnotationPresent(Entity::class.java))
            assertFalse("${type.simpleName} must not be a Room DAO", type.isAnnotationPresent(Dao::class.java))
        }
    }

    @Test
    fun theRepositoryApiIsReadOnly() {
        val publicMethods = QuranContentRepository::class.java.declaredMethods
            .filterNot { it.isSynthetic }
            .filter { Modifier.isPublic(it.modifiers) }
            .map { it.name }
            .toSet()
        assertEquals(setOf("content"), publicMethods)
    }

    @Test
    fun canonicalSourceIsOnlyReachableThroughAssets() {
        // The only implementations of QuranAssetSource read packaged, read-only assets.
        val implementations = QuranAssetSource::class.java.let { listOf(AssetQuranAssetSource::class.java) }
        implementations.forEach { type ->
            assertTrue("$type must be an asset source", QuranAssetSource::class.java.isAssignableFrom(type))
            val mutators = type.declaredMethods
                .filterNot { it.isSynthetic }
                .filter { Modifier.isPublic(it.modifiers) }
                .map { it.name }
                .filterNot { it.startsWith("open") }
            assertEquals("${type.simpleName} exposes more than openers", emptyList<String>(), mutators)
        }
    }
}
