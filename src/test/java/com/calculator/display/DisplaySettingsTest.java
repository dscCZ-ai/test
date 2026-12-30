package com.calculator.display;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class DisplaySettingsTest {
	@AfterEach
	void restoreDefaults() {
		DisplaySettings.reset();
	}

	@Test
	void defaultPanelIsBrighterThanTheOldNearBlackFill() {
		DisplaySettings.reset();
		int oldDarkPanel = 0xC0101018;
		assertTrue(DisplaySettings.luminance(DisplaySettings.panelColor()) > DisplaySettings.luminance(oldDarkPanel) + 0.3f);
		assertTrue(DisplaySettings.lightTheme());
	}

	@Test
	void brightnessRaisesPanelLightness() {
		DisplaySettings.reset();
		DisplaySettings.setBrightness(0.2f);
		float dim = DisplaySettings.panelLightness();
		DisplaySettings.setBrightness(0.95f);
		assertTrue(DisplaySettings.panelLightness() > dim);
	}

	@Test
	void zeroSaturationProducesGray() {
		int gray = DisplaySettings.hsl(255, 0.58f, 0f, 0.7f);
		int r = (gray >> 16) & 0xFF;
		int g = (gray >> 8) & 0xFF;
		int b = gray & 0xFF;
		assertEquals(r, g);
		assertEquals(g, b);
	}

	@Test
	void opacityChangesPanelAlpha() {
		DisplaySettings.reset();
		DisplaySettings.setOpacity(0.4f);
		int low = (DisplaySettings.panelColor() >>> 24) & 0xFF;
		DisplaySettings.setOpacity(1f);
		int high = (DisplaySettings.panelColor() >>> 24) & 0xFF;
		assertTrue(high > low);
	}

	@Test
	void visibilityFadesGlyphs() {
		DisplaySettings.reset();
		DisplaySettings.setVisibility(1f);
		int full = (DisplaySettings.glyphColor() >>> 24) & 0xFF;
		DisplaySettings.setVisibility(0.3f);
		int faded = (DisplaySettings.glyphColor() >>> 24) & 0xFF;
		assertTrue(faded < full);
	}

	@Test
	void visibilityFadesTheWholeMenu() {
		DisplaySettings.reset();
		DisplaySettings.setVisibility(1f);
		int fullPanel = (DisplaySettings.panelColor() >>> 24) & 0xFF;
		int fullText = (DisplaySettings.textColor() >>> 24) & 0xFF;
		DisplaySettings.setVisibility(0.3f);
		int fadedPanel = (DisplaySettings.panelColor() >>> 24) & 0xFF;
		int fadedText = (DisplaySettings.textColor() >>> 24) & 0xFF;
		assertTrue(fadedPanel < fullPanel);
		assertTrue(fadedText < fullText);
		assertEquals(0.3f, DisplaySettings.visibility());
		DisplaySettings.setVisibility(0.01f);
		assertEquals(DisplaySettings.MIN_VISIBILITY, DisplaySettings.visibility());
	}

	@Test
	void resetRestoresDefaults() {
		DisplaySettings.setBrightness(0.1f);
		DisplaySettings.setSaturation(1f);
		DisplaySettings.setLightTheme(false);
		DisplaySettings.setVisibility(0.4f);
		DisplaySettings.reset();
		assertEquals(DisplaySettings.DEFAULT_BRIGHTNESS, DisplaySettings.brightness());
		assertEquals(DisplaySettings.DEFAULT_SATURATION, DisplaySettings.saturation());
		assertEquals(DisplaySettings.DEFAULT_VISIBILITY, DisplaySettings.visibility());
		assertTrue(DisplaySettings.lightTheme());
	}
}
