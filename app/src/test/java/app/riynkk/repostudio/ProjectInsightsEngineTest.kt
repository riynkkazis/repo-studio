package app.riynkk.repostudio

import app.riynkk.repostudio.data.AssetEngine
import app.riynkk.repostudio.data.AssetKind
import app.riynkk.repostudio.data.ProjectCategoryId
import app.riynkk.repostudio.data.ProjectInsightsEngine
import app.riynkk.repostudio.data.RebrandMapping
import app.riynkk.repostudio.data.RebrandMappingType
import app.riynkk.repostudio.data.RepoFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectInsightsEngineTest {

    @Test
    fun categorizesProjectFilesAndExtractsUrls() {
        val files = listOf(
            RepoFile("app/src/main/res/drawable/splash_bg.xml"),
            RepoFile("app/src/main/res/anim/fade_in.xml"),
            RepoFile("app/src/main/java/app/demo/MainScreen.kt"),
            RepoFile("README.md")
        )
        val texts = mapOf(
            "app/src/main/res/drawable/splash_bg.xml" to """<layer-list><item><shape><solid android:color="#112233"/></shape></item></layer-list>""",
            "app/src/main/res/anim/fade_in.xml" to """<alpha android:fromAlpha="0.0" android:toAlpha="1.0" android:duration="500"/>""",
            "app/src/main/java/app/demo/MainScreen.kt" to """val api = "https://api.example.com/v1"""",
            "README.md" to "Docs: https://example.org/docs"
        )
        val cats = ProjectInsightsEngine.categorizeFiles(files, texts).associateBy { it.id }
        assertEquals(1, cats[ProjectCategoryId.SPLASH]?.count)
        assertEquals(1, cats[ProjectCategoryId.ANIMATION]?.count)
        assertEquals(2, cats[ProjectCategoryId.URLS]?.count)

        val urls = ProjectInsightsEngine.extractAllUrls(texts)
        assertEquals(listOf("https://api.example.com/v1", "https://example.org/docs"), urls)
    }

    @Test
    fun bulkReplaceHonorsCaseSensitivityAndSupportsDeletion() {
        val texts = mapOf(
            "a.kt" to "val u = \"https://old.example.com\" // OLD",
            "b.md" to "Visit https://old.example.com today"
        )
        val replaced = ProjectInsightsEngine.buildBulkReplacePlan(
            texts, "https://old.example.com", "https://new.example.com", caseSensitive = true
        )
        assertEquals(2, replaced.matches.size)
        assertEquals(2, replaced.totalOccurrences)
        assertTrue(replaced.matches.first().newContent.contains("https://new.example.com"))

        val deleted = ProjectInsightsEngine.buildBulkReplacePlan(texts, "old", "", caseSensitive = false)
        assertEquals(3, deleted.totalOccurrences)
    }

    @Test
    fun multiMappingRebrandUpdatesPackageIdentifierAndPaths() {
        val files = listOf(
            "app/src/main/java/com/lama/app/OldHome.kt",
            "app/build.gradle.kts"
        )
        val texts = mapOf(
            "app/src/main/java/com/lama/app/OldHome.kt" to "package com.lama.app\nclass OldHome",
            "app/build.gradle.kts" to """namespace = "com.lama.app""""
        )
        val plan = ProjectInsightsEngine.buildMultiRebrandPlan(
            allPaths = files,
            textContents = texts,
            mappings = listOf(
                RebrandMapping(1, RebrandMappingType.PACKAGE, "com.lama.app", "app.baru.studio"),
                RebrandMapping(2, RebrandMappingType.IDENTIFIER, "OldHome", "NewHome")
            ),
            replaceTextContent = true,
            renamePaths = true
        )
        assertEquals(2, plan.textChanges.size)
        assertTrue(plan.textChanges.any { it.newContent.contains("class NewHome") })
        assertEquals(1, plan.renames.size)
        assertEquals("app/src/main/java/app/baru/studio/NewHome.kt", plan.renames.first().newPath)
    }

    @Test
    fun assetEngineParsesVectorShapeAnimationAndLottie() {
        val vectorXml = """
            <vector xmlns:android="http://schemas.android.com/apk/res/android"
                android:viewportWidth="24" android:viewportHeight="24">
                <path android:fillColor="#FF38BDF8" android:pathData="M0,0 L24,0 L24,24 Z"/>
            </vector>
        """.trimIndent()
        val vec = AssetEngine.parseVectorPreview(vectorXml)
        assertNotNull(vec)
        assertEquals(1, vec!!.paths.size)
        assertEquals("#FF38BDF8", vec.paths.first().fillColorHex)

        val shapeXml = """<shape android:shape="rectangle"><solid android:color="#101828"/><corners android:radius="16dp"/></shape>"""
        val shape = AssetEngine.parseShapePreview(shapeXml)
        assertNotNull(shape)
        assertEquals("#101828", shape!!.solidColorHex)
        assertEquals(16f, shape.cornerRadiusDp)

        val animXml = """<rotate android:fromDegrees="0" android:toDegrees="360" android:duration="800"/>"""
        val anim = AssetEngine.parseAnimationPreview(animXml)
        assertEquals("rotate", anim.animType)
        assertEquals(800, anim.durationMs)

        val lottieJson = """{"v":"5.7.4","fr":30,"w":200,"h":200,"layers":[]}"""
        val listed = AssetEngine.listAssets(
            files = listOf(
                RepoFile("app/src/main/res/drawable/ic_star.xml"),
                RepoFile("app/src/main/res/raw/loader.json")
            ),
            binaryEntries = emptyMap(),
            textContents = mapOf(
                "app/src/main/res/drawable/ic_star.xml" to vectorXml,
                "app/src/main/res/raw/loader.json" to lottieJson
            )
        )
        assertEquals(AssetKind.VECTOR_XML, listed.first { it.name == "ic_star.xml" }.kind)
        assertEquals(AssetKind.LOTTIE_JSON, listed.first { it.name == "loader.json" }.kind)
    }
}
