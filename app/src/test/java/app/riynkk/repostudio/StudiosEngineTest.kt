package app.riynkk.repostudio

import app.riynkk.repostudio.data.AppIdentityEngine
import app.riynkk.repostudio.data.AppIdentityInfo
import app.riynkk.repostudio.data.AppearanceEngine
import app.riynkk.repostudio.data.AssetEngine
import app.riynkk.repostudio.data.LanguageEngine
import app.riynkk.repostudio.data.RepoFile
import app.riynkk.repostudio.data.ThemePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudiosEngineTest {

    @Test
    fun appIdentityReadsAndBuildsRebrandPlanForKotlinDsl() {
        val files = mapOf(
            "app/src/main/res/values/strings.xml" to """<resources><string name="app_name">Lama</string></resources>""",
            "app/build.gradle.kts" to """
                android {
                    namespace = "app.lama.demo"
                    defaultConfig {
                        applicationId = "app.lama.demo"
                        versionName = "1.0.0"
                        versionCode = 1
                    }
                }
            """.trimIndent(),
            "app/src/main/java/app/lama/demo/Main.kt" to "package app.lama.demo\nclass Main"
        )

        val current = AppIdentityEngine.readIdentity(files)
        assertEquals("Lama", current.appName)
        assertEquals("app.lama.demo", current.applicationId)
        assertEquals("1", current.versionCode)

        val target = AppIdentityInfo(
            appName = "BaruApp",
            applicationId = "app.baru.studio",
            namespace = "app.baru.studio",
            versionName = "2.0.0",
            versionCode = "2"
        )
        val plan = AppIdentityEngine.buildRebrandPlan(files, current, target)
        assertNull(plan.validationError)
        assertEquals(3, plan.changes.size)
        assertTrue(plan.changes.any { it.newContent.contains("BaruApp") })
        assertTrue(plan.changes.any { it.newContent.contains("package app.baru.studio") })
    }

    @Test
    fun appIdentitySupportsGroovyGradleAndEscapesXmlAppName() {
        val files = mapOf(
            "app/src/main/res/values/strings.xml" to """<resources><string name="app_name">Lama</string></resources>""",
            "app/build.gradle" to """
                android {
                    namespace 'app.lama.groovy'
                    defaultConfig {
                        applicationId 'app.lama.groovy'
                        versionName '1.0'
                        versionCode 3
                    }
                }
            """.trimIndent()
        )
        val current = AppIdentityEngine.readIdentity(files)
        assertEquals("app.lama.groovy", current.applicationId)
        assertEquals("3", current.versionCode)

        val plan = AppIdentityEngine.buildRebrandPlan(
            files,
            current,
            AppIdentityInfo(
                appName = "A & B <Studio>",
                applicationId = "app.baru.groovy",
                namespace = "app.baru.groovy",
                versionName = "1.1",
                versionCode = "4"
            )
        )
        assertNull(plan.validationError)
        assertTrue(plan.changes.any { it.newContent.contains("A &amp; B &lt;Studio&gt;") })
        assertTrue(plan.changes.any { it.newContent.contains("applicationId 'app.baru.groovy'") })
    }

    @Test
    fun languageEngineParsesDomXmlWithPluralsArraysAndTranslatable() {
        val xml = """
            <resources>
                <!-- Header comment -->
                <string name="hello">Halo %s</string>
                <string name="app_id" translatable="false">com.example.app</string>
                <string name="dup">Satu</string>
                <string name="dup">Dua</string>
                <plurals name="items_count">
                    <item quantity="one">%d item</item>
                    <item quantity="other">%d items</item>
                </plurals>
                <string-array name="tabs">
                    <item>Home</item>
                    <item>Git</item>
                </string-array>
            </resources>
        """.trimIndent()

        val parsed = LanguageEngine.parseResources(xml)
        assertNull(parsed.parseError)
        assertEquals(listOf("items_count"), parsed.plurals)
        assertEquals(listOf("tabs"), parsed.stringArrays)
        assertTrue(parsed.duplicateKeys.contains("dup"))
        val appIdEntry = parsed.strings.firstOrNull { it.key == "app_id" }
        assertNotNull(appIdEntry)
        assertEquals(false, appIdEntry?.translatable)
    }

    @Test
    fun languageEngineDetectsMissingAndValidatesPlaceholders() {
        val baseXml = """
            <resources>
                <string name="hello">Halo %s</string>
                <string name="bye">Sampai jumpa</string>
            </resources>
        """.trimIndent()
        val targetXml = """
            <resources>
                <string name="hello">Hello %s</string>
            </resources>
        """.trimIndent()

        val cmp = LanguageEngine.compareLocale(
            "app/src/main/res/values/strings.xml",
            "app/src/main/res/values-en/strings.xml",
            mapOf(
                "app/src/main/res/values/strings.xml" to baseXml,
                "app/src/main/res/values-en/strings.xml" to targetXml
            )
        )
        assertEquals(listOf("bye"), cmp.missingKeys)
        assertNull(LanguageEngine.validatePlaceholders("Halo %s", "Hi %s"))
        assertNotNull(LanguageEngine.validatePlaceholders("Halo %s", "Hi"))

        val upserted = LanguageEngine.upsertStringEntry(targetXml, "bye", "Goodbye")
        assertTrue(upserted.contains("""<string name="bye">Goodbye</string>"""))
    }

    @Test
    fun appearanceEngineGeneratesValidColorsXml() {
        val res = AppearanceEngine.applyPalette(
            mapOf("app/src/main/java/Theme.kt" to "val Cyan = Color(0xFF38BDF8)"),
            ThemePalette(primaryHex = "#FF6B00", secondaryHex = "#00C853", backgroundHex = "#101010", surfaceHex = "#1C1C1C", textHex = "#FFFFFF")
        )
        assertTrue(res.updatedFiles.values.any { it.contains("0xFFFF6B00") })
        assertTrue(res.updatedFiles.values.any { it.contains("#FF6B00") })
    }

    @Test
    fun assetEngineReadsPngHeaderDimensionsWarnsOnSvgAndFindsReferences() {
        val png = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
            0x00, 0x00, 0x00, 64,
            0x00, 0x00, 0x00, 32
        )
        assertEquals("PNG", AssetEngine.detectFormat(png))
        assertEquals(64 to 32, AssetEngine.readImageDimensions(png))

        val svgBytes = "<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>".toByteArray()
        assertEquals("SVG", AssetEngine.detectFormat(svgBytes, "svg"))
        val assets = AssetEngine.listAssets(
            files = listOf(RepoFile(path = "app/src/main/res/drawable/logo.svg", size = svgBytes.size.toLong())),
            binaryEntries = mapOf("app/src/main/res/drawable/logo.svg" to svgBytes)
        )
        assertEquals(1, assets.size)
        assertNotNull(assets.first().warning)

        val refs = AssetEngine.findResourceReferences(
            "app/src/main/res/drawable/ic_banner.png",
            mapOf(
                "app/src/main/java/Home.kt" to "Image(painterResource(R.drawable.ic_banner), null)",
                "app/src/main/res/layout/main.xml" to """<ImageView android:src="@drawable/ic_banner" />""",
                "app/src/main/java/Other.kt" to "val x = 1"
            )
        )
        assertEquals(
            listOf("app/src/main/java/Home.kt", "app/src/main/res/layout/main.xml"),
            refs
        )
    }
}
