package com.calculator.display;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
	void displaySlidersChangeTextAndGlyphColors() {
		DisplaySettings.reset();
		int text = DisplaySettings.textColor();
		int glyph = DisplaySettings.glyphColor();
		DisplaySettings.setHue(0.1f);
		assertTrue(DisplaySettings.textColor() != text);
		assertTrue(DisplaySettings.glyphColor() != glyph);
		DisplaySettings.reset();
		DisplaySettings.setBrightness(0.2f);
		int dimText = DisplaySettings.textColor();
		int dimGlyph = DisplaySettings.glyphColor();
		DisplaySettings.setBrightness(0.95f);
		assertTrue(DisplaySettings.textColor() != dimText);
		assertTrue(DisplaySettings.glyphColor() != dimGlyph);
		DisplaySettings.reset();
		DisplaySettings.setSaturation(0f);
		int grayText = DisplaySettings.textColor();
		DisplaySettings.setSaturation(1f);
		assertTrue(DisplaySettings.textColor() != grayText);
		DisplaySettings.reset();
		DisplaySettings.setContrast(0.1f);
		int lowContrast = DisplaySettings.textColor();
		DisplaySettings.setContrast(0.95f);
		assertTrue(DisplaySettings.textColor() != lowContrast);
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
	void savedSettingsSurviveReload(@TempDir Path directory) throws Exception {
		Path file = directory.resolve("calculator-display.properties");
		DisplaySettings.reset();
		DisplaySettings.setBrightness(0.21f);
		DisplaySettings.setSaturation(0.66f);
		DisplaySettings.setVisibility(0.4f);
		DisplaySettings.setContrast(0.12f);
		DisplaySettings.setOpacity(0.5f);
		DisplaySettings.setHue(0.8f);
		DisplaySettings.setLightTheme(false);
		DisplaySettings.save(file);
		assertTrue(Files.isRegularFile(file));

		DisplaySettings.reset();
		DisplaySettings.load(file);
		assertEquals(0.21f, DisplaySettings.brightness());
		assertEquals(0.66f, DisplaySettings.saturation());
		assertEquals(0.4f, DisplaySettings.visibility());
		assertEquals(0.12f, DisplaySettings.contrast());
		assertEquals(0.5f, DisplaySettings.opacity());
		assertEquals(0.8f, DisplaySettings.hue());
		assertFalse(DisplaySettings.lightTheme());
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
