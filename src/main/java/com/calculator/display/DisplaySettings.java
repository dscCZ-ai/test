package com.calculator.display;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Display settings for the calculator menu. Defaults are brighter than
 * the original near-black panel so the menu is readable without opening settings.
 */
public final class DisplaySettings {
	public static final float DEFAULT_BRIGHTNESS = 0.78f;
	public static final float DEFAULT_SATURATION = 0.35f;
	public static final float DEFAULT_CONTRAST = 0.55f;
	public static final float DEFAULT_OPACITY = 0.94f;
	public static final float DEFAULT_VISIBILITY = 1.0f;
	public static final float DEFAULT_HUE = 0.58f;
	public static final boolean DEFAULT_LIGHT_THEME = true;
	public static final float MIN_VISIBILITY = 0.15f;

	private static float brightness = DEFAULT_BRIGHTNESS;
	private static float saturation = DEFAULT_SATURATION;
	private static float contrast = DEFAULT_CONTRAST;
	private static float opacity = DEFAULT_OPACITY;
	private static float visibility = DEFAULT_VISIBILITY;
	private static float hue = DEFAULT_HUE;
	private static boolean lightTheme = DEFAULT_LIGHT_THEME;

	private DisplaySettings() {
	}

	public static float brightness() {
		return brightness;
	}

	public static float saturation() {
		return saturation;
	}

	public static float contrast() {
		return contrast;
	}

	public static float opacity() {
		return opacity;
	}

	public static float visibility() {
		return visibility;
	}

	public static float hue() {
		return hue;
	}

	public static boolean lightTheme() {
		return lightTheme;
	}

	public static void setBrightness(float value) {
		brightness = clamp01(value);
	}

	public static void setSaturation(float value) {
		saturation = clamp01(value);
	}

	public static void setContrast(float value) {
		contrast = clamp01(value);
	}

	public static void setOpacity(float value) {
		opacity = clamp(value, 0.35f, 1f);
	}

	public static void setVisibility(float value) {
		visibility = clamp(value, MIN_VISIBILITY, 1f);
	}

	public static void setHue(float value) {
		hue = wrapHue(value);
	}

	public static void setLightTheme(boolean value) {
		lightTheme = value;
	}

	public static float widgetAlpha() {
		return visibility * opacity;
	}

	public static void reset() {
		brightness = DEFAULT_BRIGHTNESS;
		saturation = DEFAULT_SATURATION;
		contrast = DEFAULT_CONTRAST;
		opacity = DEFAULT_OPACITY;
		visibility = DEFAULT_VISIBILITY;
		hue = DEFAULT_HUE;
		lightTheme = DEFAULT_LIGHT_THEME;
	}

	public static void load(Path file) {
		if (file == null || !Files.isRegularFile(file)) {
			return;
		}
		Properties properties = new Properties();
		try (InputStream input = Files.newInputStream(file)) {
			properties.load(input);
		} catch (IOException e) {
			return;
		}
		brightness = clamp01(readFloat(properties, "brightness", brightness));
		saturation = clamp01(readFloat(properties, "saturation", saturation));
		contrast = clamp01(readFloat(properties, "contrast", contrast));
		opacity = clamp(readFloat(properties, "opacity", opacity), 0.35f, 1f);
		visibility = clamp(readFloat(properties, "visibility", visibility), MIN_VISIBILITY, 1f);
		hue = wrapHue(readFloat(properties, "hue", hue));
		String theme = properties.getProperty("lightTheme");
		if (theme != null) {
			lightTheme = Boolean.parseBoolean(theme);
		}
	}

	public static void save(Path file) {
		if (file == null) {
			return;
		}
		Properties properties = new Properties();
		properties.setProperty("brightness", Float.toString(brightness));
		properties.setProperty("saturation", Float.toString(saturation));
		properties.setProperty("contrast", Float.toString(contrast));
		properties.setProperty("opacity", Float.toString(opacity));
		properties.setProperty("visibility", Float.toString(visibility));
		properties.setProperty("hue", Float.toString(hue));
		properties.setProperty("lightTheme", Boolean.toString(lightTheme));
		try {
			Path parent = file.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			try (OutputStream output = Files.newOutputStream(file)) {
				properties.store(output, "Calculator display settings");
			}
		} catch (IOException e) {
			// Keep the in-memory settings if the config file cannot be written.
		}
	}

	private static float readFloat(Properties properties, String key, float fallback) {
		String raw = properties.getProperty(key);
		if (raw == null || raw.isBlank()) {
			return fallback;
		}
		try {
			return Float.parseFloat(raw.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	public static int panelColor() {
		return hsl(alpha(), hue, saturation, panelLightness());
	}

	public static int settingsPanelColor() {
		return hsl(alpha(), hue, saturation * 0.85f, clamp01(panelLightness() + (lightTheme ? -0.06f : 0.06f)));
	}

	public static int borderColor() {
		float lightness = lightTheme ? clamp01(panelLightness() - 0.28f) : clamp01(panelLightness() + 0.38f);
		return hsl(visibilityAlpha(), hue, Math.min(1f, saturation + 0.15f), applyContrast(lightness));
	}

	public static int dividerColor() {
		return withAlpha(borderColor(), Math.min(255, alpha() + 20));
	}

	public static int titleColor() {
		return textColor();
	}

	public static int textColor() {
		return tinted(visibilityAlpha(), lightTheme ? 0.16f : 0.90f, saturation);
	}

	public static int mutedTextColor() {
		return tinted(visibilityAlpha(), lightTheme ? 0.28f : 0.78f, saturation * 0.75f);
	}

	public static int validColor() {
		return hsl(visibilityAlpha(), wrapHue(hue + 0.18f), Math.min(1f, saturation + 0.25f), applyContrast(lightTheme ? 0.28f : 0.72f));
	}

	public static int invalidColor() {
		return hsl(visibilityAlpha(), wrapHue(hue - 0.08f), Math.min(1f, saturation + 0.35f), applyContrast(lightTheme ? 0.32f : 0.70f));
	}

	public static int previewColor() {
		return hsl(visibilityAlpha(), hue, saturation, applyContrast(lightTheme ? 0.48f : 0.62f));
	}

	public static int glyphColor() {
		return tinted(visibilityAlpha(), 0.62f + brightness * 0.32f, Math.max(0.15f, saturation));
	}

	private static int tinted(int alpha, float baseLightness, float tintSaturation) {
		float lightness = applyContrast(clamp(baseLightness + (brightness - 0.5f) * 0.28f, 0.08f, 0.96f));
		return hsl(alpha, hue, clamp01(tintSaturation), lightness);
	}

	public static float panelLightness() {
		float base = lightTheme ? 0.74f : 0.30f;
		float lightness = clamp(base + (brightness - 0.5f) * 0.42f, lightTheme ? 0.42f : 0.12f, lightTheme ? 0.96f : 0.72f);
		return applyContrast(lightness);
	}

	public static int hsl(int alpha, float hue, float saturation, float lightness) {
		float h = wrapHue(hue);
		float s = clamp01(saturation);
		float l = clamp01(lightness);
		float chroma = (1f - Math.abs(2f * l - 1f)) * s;
		float x = chroma * (1f - Math.abs((h * 6f) % 2f - 1f));
		float m = l - chroma / 2f;
		float r;
		float g;
		float b;
		int sector = Math.min(5, (int) (h * 6f));
		switch (sector) {
			case 0 -> {
				r = chroma;
				g = x;
				b = 0f;
			}
			case 1 -> {
				r = x;
				g = chroma;
				b = 0f;
			}
			case 2 -> {
				r = 0f;
				g = chroma;
				b = x;
			}
			case 3 -> {
				r = 0f;
				g = x;
				b = chroma;
			}
			case 4 -> {
				r = x;
				g = 0f;
				b = chroma;
			}
			default -> {
				r = chroma;
				g = 0f;
				b = x;
			}
		}
		return (clampByte(alpha) << 24)
				| (clampByte(Math.round((r + m) * 255f)) << 16)
				| (clampByte(Math.round((g + m) * 255f)) << 8)
				| clampByte(Math.round((b + m) * 255f));
	}

	public static float luminance(int argb) {
		int r = (argb >> 16) & 0xFF;
		int g = (argb >> 8) & 0xFF;
		int b = argb & 0xFF;
		return (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f;
	}

	private static int alpha() {
		return clampByte(Math.round(opacity * visibility * 255f));
	}

	private static int visibilityAlpha() {
		return clampByte(Math.round(visibility * 255f));
	}

	private static float applyContrast(float lightness) {
		float amount = 0.45f + contrast * 1.1f;
		return clamp01(0.5f + (lightness - 0.5f) * amount);
	}

	private static int withAlpha(int argb, int alpha) {
		return (clampByte(alpha) << 24) | (argb & 0x00FFFFFF);
	}

	private static float wrapHue(float value) {
		float wrapped = value % 1f;
		return wrapped < 0f ? wrapped + 1f : wrapped;
	}

	private static float clamp01(float value) {
		return clamp(value, 0f, 1f);
	}

	private static float clamp(float value, float min, float max) {
		return Math.max(min, Math.min(max, value));
	}

	private static int clampByte(int value) {
		return Math.max(0, Math.min(255, value));
	}
}
