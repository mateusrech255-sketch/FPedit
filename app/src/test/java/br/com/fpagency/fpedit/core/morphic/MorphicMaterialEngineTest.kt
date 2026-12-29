package br.com.fpagency.fpedit.core.morphic

import br.com.fpagency.fpedit.core.morphic.brand.FPAgencyBrand
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.materials.MorphicShaders
import br.com.fpagency.fpedit.core.morphic.materials.MorphicSurfaceStyle
import br.com.fpagency.fpedit.core.morphic.materials.MorphicTexture
import br.com.fpagency.fpedit.core.morphic.materials.MorphicTextureCache
import br.com.fpagency.fpedit.core.morphic.performance.MorphicQuality
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicShapeTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MorphicMaterialEngineTest {

    @Test
    fun `catalog contains all 8 official material variants`() {
        assertEquals(8, MorphicMaterials.all.size)
        val ids = MorphicMaterials.all.map { it.id }.toSet()
        assertTrue(ids.containsAll(setOf("core", "satin", "carbon", "ceramic", "titanium", "aurora", "matte", "adaptive")))
    }

    @Test
    fun `resolveAdaptive switches deterministically by quality, contrast and selection`() {
        assertEquals(MorphicMaterials.Matte, MorphicMaterials.resolveAdaptive(MorphicQuality.Ultra, highContrast = true, selected = false))
        assertEquals(MorphicMaterials.Matte, MorphicMaterials.resolveAdaptive(MorphicQuality.Essential, highContrast = false, selected = true))
        assertEquals(MorphicMaterials.Core, MorphicMaterials.resolveAdaptive(MorphicQuality.Balanced, highContrast = false, selected = false))
        assertEquals(MorphicMaterials.Satin, MorphicMaterials.resolveAdaptive(MorphicQuality.Advanced, highContrast = false, selected = false))
        assertEquals(MorphicMaterials.Aurora, MorphicMaterials.resolveAdaptive(MorphicQuality.Advanced, highContrast = false, selected = true))
        assertEquals(MorphicMaterials.Titanium, MorphicMaterials.resolveAdaptive(MorphicQuality.Ultra, highContrast = false, selected = false))
        assertEquals(MorphicMaterials.Aurora, MorphicMaterials.resolveAdaptive(MorphicQuality.Ultra, highContrast = false, selected = true))
    }

    @Test
    fun `essential quality disables shadow, texture, sheen and runtime shader`() {
        val palette = MorphicPalette.resolve(FPAgencyBrand, MorphicThemeMode.Dark)
        val style = MorphicSurfaceStyle.resolve(
            requested = MorphicMaterials.Titanium,
            palette = palette,
            quality = MorphicQuality.Essential,
            shape = MorphicShapeTokens.shapeMd,
            elevation = MorphicElevation.Floating,
            selected = false,
        )
        assertEquals(0f, style.shadowDp.value, 0.001f)
        assertFalse(style.textureEnabled)
        assertEquals(0f, style.sheen.alpha, 0.001f)
        assertFalse(style.features.runtimeShader)
    }

    @Test
    fun `high contrast forces Matte material with visible outline and no decorative shadow`() {
        val palette = MorphicPalette.resolve(FPAgencyBrand, MorphicThemeMode.HighContrast, systemDark = true)
        val style = MorphicSurfaceStyle.resolve(
            requested = MorphicMaterials.Aurora,
            palette = palette,
            quality = MorphicQuality.Ultra,
            shape = MorphicShapeTokens.shapeMd,
            elevation = MorphicElevation.Floating,
            selected = false,
        )
        assertEquals(MorphicMaterials.Matte, style.material)
        assertTrue(style.highContrast)
        assertEquals(0f, style.shadowDp.value, 0.001f)
        assertTrue(style.outlineWidth.value > 0f)
    }

    @Test
    fun `procedural texture alphaAt is deterministic and bounded`() {
        MorphicTexture.entries.forEach { texture ->
            val a1 = MorphicTextureCache.alphaAt(texture, 13, 27)
            val a2 = MorphicTextureCache.alphaAt(texture, 13, 27)
            assertEquals(a1, a2)
            assertTrue("alpha out of range for $texture: $a1", a1 in 0..255)
        }
        assertEquals(0, MorphicTextureCache.alphaAt(MorphicTexture.None, 5, 5))
    }

    @Test
    fun `AGSL satin shader declares all required uniforms`() {
        val source = MorphicShaders.SATIN_AGSL
        listOf("resolution", "lightDir", "phase", "sheenColor", "rough", "aniso", "grain", "half4 main(float2 fc)")
            .forEach { token -> assertTrue("Missing AGSL token: $token", source.contains(token)) }
    }
}
