// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.layout.DialogButtonBarDefaults
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.darkColorScheme
import io.github.suqi8.coui.kmp.theme.lightColorScheme
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ButtonDefaultColorsTest {

    @Test
    fun defaultButtonAndTextButtonColorsMatchSecondaryMaterialFill() {
        var lightButtonColor: Color? = null
        var lightTextButtonColor: Color? = null
        var lightCardButtonColor: Color? = null
        var lightCardTextButtonColor: Color? = null
        var darkButtonColor: Color? = null
        var darkTextButtonColor: Color? = null
        var darkCardButtonColor: Color? = null

        runSkikoComposeUiTest(size = Size(200f, 100f), density = Density(1f)) {
            setContent {
                COUITheme(colors = lightColorScheme()) {
                    lightButtonColor = ButtonDefaults.buttonColors().color
                    lightTextButtonColor = ButtonDefaults.textButtonColors().color
                    Card {
                        lightCardButtonColor = ButtonDefaults.buttonColors().color
                        lightCardTextButtonColor = ButtonDefaults.textButtonColors().color
                    }
                }
                COUITheme(colors = darkColorScheme()) {
                    darkButtonColor = ButtonDefaults.buttonColors().color
                    darkTextButtonColor = ButtonDefaults.textButtonColors().color
                    Card {
                        darkCardButtonColor = ButtonDefaults.buttonColors().color
                    }
                }
            }
            waitForIdle()
        }

        assertEquals(Color(0xCCFFFFFF), lightButtonColor)
        assertEquals(Color(0xCCFFFFFF), lightTextButtonColor)
        assertEquals(lightColorScheme().secondaryVariant, lightCardButtonColor)
        assertEquals(lightColorScheme().secondaryVariant, lightCardTextButtonColor)
        assertEquals(Color(0x33FFFFFF), darkButtonColor)
        assertEquals(Color(0x33FFFFFF), darkTextButtonColor)
        assertEquals(Color(0x33FFFFFF), darkCardButtonColor)
    }

    @Test
    fun defaultSpotLightMatchesDialogButtonsAndPressTintDefaultsOff() {
        var lightPrimaryLight: SpotLightParams? = null
        var lightSecondaryLight: SpotLightParams? = null
        var lightBorderlessLight: SpotLightParams? = null
        var darkPrimaryLight: SpotLightParams? = null
        var darkSecondaryLight: SpotLightParams? = null
        var defaultPressTintEnabled = true

        runSkikoComposeUiTest(size = Size(200f, 100f), density = Density(1f)) {
            setContent {
                COUITheme(colors = lightColorScheme()) {
                    defaultPressTintEnabled = LocalButtonPressTintEnabled.current
                    lightPrimaryLight = ButtonDefaults.defaultSpotLight(ButtonDefaults.buttonColorsPrimary())
                    lightSecondaryLight = ButtonDefaults.defaultSpotLight(ButtonDefaults.textButtonColors())
                    lightBorderlessLight = ButtonDefaults.defaultSpotLight(ButtonDefaults.textButtonColorsBorderless())
                }
                COUITheme(colors = darkColorScheme()) {
                    darkPrimaryLight = ButtonDefaults.defaultSpotLight(ButtonDefaults.buttonColorsPrimary())
                    darkSecondaryLight = ButtonDefaults.defaultSpotLight(ButtonDefaults.textButtonColors())
                }
            }
            waitForIdle()
        }

        assertFalse(defaultPressTintEnabled)
        assertEquals(SpotLightDefaults.opaqueMedium1(isDark = false), lightPrimaryLight)
        assertEquals(SpotLightDefaults.opaqueMedium2(isDark = false), lightSecondaryLight)
        assertNull(lightBorderlessLight)
        assertEquals(SpotLightDefaults.opaqueMedium1(isDark = true), darkPrimaryLight)
        assertEquals(SpotLightDefaults.opaqueMedium2(isDark = true), darkSecondaryLight)
    }

    @Test
    fun defaultSecondaryFillMatcherRecognizesBothCurrentAndLegacyDefaults() {
        val lightScheme = lightColorScheme()
        val darkScheme = darkColorScheme()

        assertTrue(ButtonDefaults.isDefaultSecondaryFill(Color(0xCCFFFFFF), lightScheme.secondaryVariant, isDark = false))
        assertTrue(ButtonDefaults.isDefaultSecondaryFill(lightScheme.secondaryVariant, lightScheme.secondaryVariant, isDark = false))
        assertFalse(ButtonDefaults.isDefaultSecondaryFill(Color.Red, lightScheme.secondaryVariant, isDark = false))

        assertTrue(ButtonDefaults.isDefaultSecondaryFill(Color(0x33FFFFFF), darkScheme.secondaryVariant, isDark = true))
        assertTrue(ButtonDefaults.isDefaultSecondaryFill(darkScheme.secondaryVariant, darkScheme.secondaryVariant, isDark = true))
        assertFalse(ButtonDefaults.isDefaultSecondaryFill(Color.Red, darkScheme.secondaryVariant, isDark = true))
    }

    @Test
    fun lightDefaultButtonRendersWhiteOverPageSurface() {
        var surfacePixel = Color.Unspecified
        var buttonPixel = Color.Unspecified

        runSkikoComposeUiTest(size = Size(240f, 120f), density = Density(1f)) {
            setContent {
                COUITheme(colors = lightColorScheme()) {
                    Scaffold {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Button(
                                onClick = {},
                                modifier = Modifier.size(width = 160.dp, height = 44.dp),
                            ) {}
                        }
                    }
                }
            }
            waitForIdle()
            val pixels = onRoot().captureToImage().toPixelMap()
            surfacePixel = pixels[10, 10]
            buttonPixel = pixels[120, 60]
        }

        assertTrue(
            buttonPixel.luminance() > surfacePixel.luminance(),
            "default light button ($buttonPixel) should be brighter than page surface ($surfacePixel)",
        )
        assertTrue(
            buttonPixel.red > 0.97f && buttonPixel.green > 0.97f && buttonPixel.blue > 0.97f,
            "default light button ($buttonPixel) should composite to near-white over #F0F1F2",
        )
    }

    @Test
    fun lightDefaultButtonStaysVisibleInsideWhiteCard() {
        var cardPixel = Color.Unspecified
        var buttonPixel = Color.Unspecified

        runSkikoComposeUiTest(size = Size(240f, 120f), density = Density(1f)) {
            setContent {
                COUITheme(colors = lightColorScheme()) {
                    Scaffold {
                        Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
                            Card(modifier = Modifier.fillMaxSize()) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Button(
                                        onClick = {},
                                        modifier = Modifier.size(width = 140.dp, height = 44.dp),
                                    ) {}
                                }
                            }
                        }
                    }
                }
            }
            waitForIdle()
            val pixels = onRoot().captureToImage().toPixelMap()
            cardPixel = pixels[24, 24]
            buttonPixel = pixels[120, 60]
        }

        assertTrue(
            cardPixel.luminance() > 0.99f,
            "white card pixel ($cardPixel) should be pure white",
        )
        assertTrue(
            buttonPixel.luminance() < cardPixel.luminance() - 0.05f,
            "button inside white card ($buttonPixel) must contrast clearly against white card ($cardPixel)",
        )
    }

    @Test
    fun primaryAndColoredButtonsUseContentCapsule4AndOpaqueMedium1WhileNeutralSecondaryUsesContentCapsule5() {
        val customPrimary = Color(0xFF16A34A)
        val customBrand = Color(0xFF2563EB)
        var lightPrimaryEdge: MaterialStrokeParams? = null
        var lightTextPrimaryEdge: MaterialStrokeParams? = null
        var lightCustomColoredEdge: MaterialStrokeParams? = null
        var lightTextPrimarySpot: SpotLightParams? = null
        var lightCustomColoredSpot: SpotLightParams? = null
        var lightSecondaryEdge: MaterialStrokeParams? = null
        var lightTextSecondaryEdge: MaterialStrokeParams? = null
        var lightDangerEdge: MaterialStrokeParams? = null
        var lightDangerSpot: SpotLightParams? = null
        var darkCustomColoredEdge: MaterialStrokeParams? = null
        var darkSecondaryEdge: MaterialStrokeParams? = null

        runSkikoComposeUiTest(size = Size(200f, 100f), density = Density(1f)) {
            setContent {
                COUITheme(colors = lightColorScheme(primary = customPrimary)) {
                    lightPrimaryEdge = ButtonDefaults.defaultEdgeStroke(ButtonDefaults.buttonColorsPrimary())
                    lightTextPrimaryEdge = ButtonDefaults.defaultEdgeStroke(ButtonDefaults.textButtonColorsPrimary())
                    lightCustomColoredEdge = ButtonDefaults.defaultEdgeStroke(ButtonDefaults.buttonColors(color = customBrand))
                    lightTextPrimarySpot = ButtonDefaults.defaultSpotLight(ButtonDefaults.textButtonColorsPrimary())
                    lightCustomColoredSpot = ButtonDefaults.defaultSpotLight(ButtonDefaults.buttonColors(color = customBrand))
                    lightSecondaryEdge = ButtonDefaults.defaultEdgeStroke(ButtonDefaults.buttonColors())
                    lightTextSecondaryEdge = ButtonDefaults.defaultEdgeStroke(ButtonDefaults.textButtonColors())
                    lightDangerEdge = ButtonDefaults.defaultEdgeStroke(DialogButtonBarDefaults.dangerButtonColors())
                    lightDangerSpot = ButtonDefaults.defaultSpotLight(DialogButtonBarDefaults.dangerButtonColors())
                }
                COUITheme(colors = darkColorScheme(primary = customPrimary)) {
                    darkCustomColoredEdge = ButtonDefaults.defaultEdgeStroke(ButtonDefaults.buttonColors(color = customBrand))
                    darkSecondaryEdge = ButtonDefaults.defaultEdgeStroke(ButtonDefaults.buttonColors())
                }
            }
            waitForIdle()
        }

        assertEquals(MaterialStrokeParams.contentCapsule4(isDark = false), lightPrimaryEdge)
        assertEquals(MaterialStrokeParams.contentCapsule4(isDark = false), lightTextPrimaryEdge)
        assertEquals(MaterialStrokeParams.contentCapsule4(isDark = false), lightCustomColoredEdge)
        assertEquals(SpotLightDefaults.opaqueMedium1(isDark = false), lightTextPrimarySpot)
        assertEquals(SpotLightDefaults.opaqueMedium1(isDark = false), lightCustomColoredSpot)
        assertEquals(MaterialStrokeParams.contentCapsule5(isDark = false), lightSecondaryEdge)
        assertEquals(MaterialStrokeParams.contentCapsule5(isDark = false), lightTextSecondaryEdge)
        assertEquals(MaterialStrokeParams.contentCapsule5(isDark = false), lightDangerEdge)
        assertEquals(SpotLightDefaults.opaqueMedium2(isDark = false), lightDangerSpot)
        assertEquals(MaterialStrokeParams.contentCapsule4(isDark = true), darkCustomColoredEdge)
        assertEquals(MaterialStrokeParams.contentCapsule5(isDark = true), darkSecondaryEdge)
    }

    @Test
    fun disabledEdgeStrokeAttenuatesPrimaryAndSecondaryRims() {
        val lightPrimary = ButtonDefaults.disabledEdgeStroke(
            stroke = MaterialStrokeParams.contentCapsule4(isDark = false),
            isPrimary = true,
            isDark = false,
        )
        assertEquals(0.3f, lightPrimary.edgeAlpha, 0.001f)
        assertEquals(0.04f, lightPrimary.shadowFadeIn, 0.001f)

        val darkPrimary = ButtonDefaults.disabledEdgeStroke(
            stroke = MaterialStrokeParams.contentCapsule4(isDark = true),
            isPrimary = true,
            isDark = true,
        )
        assertEquals(0.05f, darkPrimary.edgeAlpha, 0.001f)
        assertEquals(0.06f, darkPrimary.shadowFadeIn, 0.001f)

        val lightSecondary = ButtonDefaults.disabledEdgeStroke(
            stroke = MaterialStrokeParams.contentCapsule5(isDark = false),
            isPrimary = false,
            isDark = false,
        )
        assertEquals(0.24f, lightSecondary.edgeAlpha, 0.001f)

        val darkSecondary = ButtonDefaults.disabledEdgeStroke(
            stroke = MaterialStrokeParams.contentCapsule5(isDark = true),
            isPrimary = false,
            isDark = true,
        )
        assertEquals(0.03f, darkSecondary.edgeAlpha, 0.001f)
    }

    @Test
    fun nonRecommendedColoredDialogButtonMatchesRecommendedPrimaryRim() {
        val blueColors = TextButtonColors(
            color = Color(0xFF0080FF),
            disabledColor = Color(0xFF0080FF).copy(alpha = 0.3f),
            textColor = Color.White,
            disabledTextColor = Color.White.copy(alpha = 0.5f),
        )
        var recommendedPixels: IntArray? = null
        var nonRecommendedPixels: IntArray? = null

        runSkikoComposeUiTest(size = Size(280f, 96f), density = Density(1f)) {
            setContent {
                COUITheme(colors = lightColorScheme()) {
                    DialogButtonBar(
                        negative = null,
                        positive = DialogButtonBarAction(text = "OK", recommended = true, onClick = {}),
                        colors = blueColors,
                        recommendColors = blueColors,
                    )
                }
            }
            waitForIdle()
            recommendedPixels = onRoot().captureToImage().toPixelMap().buffer.copyOf()
        }

        runSkikoComposeUiTest(size = Size(280f, 96f), density = Density(1f)) {
            setContent {
                COUITheme(colors = lightColorScheme()) {
                    DialogButtonBar(
                        negative = null,
                        positive = DialogButtonBarAction(text = "OK", recommended = false, onClick = {}),
                        colors = blueColors,
                        recommendColors = blueColors,
                    )
                }
            }
            waitForIdle()
            nonRecommendedPixels = onRoot().captureToImage().toPixelMap().buffer.copyOf()
        }

        val expected = recommendedPixels!!
        val actual = nonRecommendedPixels!!
        assertEquals(expected.size, actual.size)
        var maxChannelDiff = 0
        for (i in expected.indices) {
            val a = expected[i]
            val b = actual[i]
            for (shift in listOf(0, 8, 16, 24)) {
                val diff = abs(((a ushr shift) and 0xFF) - ((b ushr shift) and 0xFF))
                if (diff > maxChannelDiff) maxChannelDiff = diff
            }
        }
        assertTrue(
            maxChannelDiff <= 1,
            "colored DialogButtonBar action with recommended=false should share subtle ContentCapsule4 rim with recommended=true (maxChannelDiff=$maxChannelDiff)",
        )
    }
}
