package com.calculator.math;

/**
 * Sign glyphs from the two screenshots.
 *
 * The first screen shows lightning, rainbow, and star with totals, so those
 * three have values. The second screen shows sun/gear, cross, and crescent
 * moon with no totals, so those glyphs are available without invented values.
 */
public final class SignSymbols {
	public static final String LIGHTNING = "⚡";
	public static final String RAINBOW = "🌈";
	public static final String STAR = "★";
	public static final String SUN = "☀";
	public static final String CROSS = "✖";
	public static final String MOON = "☾";

	public static final double LIGHTNING_VALUE = 15.0d;
	public static final double RAINBOW_VALUE = 31.0d / 3.0d;
	public static final double STAR_VALUE = 146.0d / 3.0d;

	private SignSymbols() {
	}

	public static Double valueOf(char symbol) {
		return switch (symbol) {
			case '⚡', 'ϟ' -> LIGHTNING_VALUE;
			case '∩', '⌒', '◠' -> RAINBOW_VALUE;
			case '★', '☆', '✴', '✦' -> STAR_VALUE;
			default -> null;
		};
	}

	public static Double valueOf(String symbol) {
		if (symbol == null || symbol.isEmpty()) {
			return null;
		}
		if (symbol.equals(SUN) || symbol.equals(CROSS) || symbol.equals(MOON)) {
			return null;
		}
		return valueOf(symbol.charAt(0));
	}

	public static String canonical(char symbol) {
		return switch (symbol) {
			case '⚡', 'ϟ' -> LIGHTNING;
			case '∩', '⌒', '◠' -> RAINBOW;
			case '★', '☆', '✴', '✦' -> STAR;
			case '☀', '☼' -> SUN;
			case '✖', '✕', '✗', '✘' -> CROSS;
			case '☾', '☽' -> MOON;
			default -> null;
		};
	}

	public static boolean isSymbol(char symbol) {
		return canonical(symbol) != null;
	}

	public static boolean hasKnownValue(String symbol) {
		return valueOf(symbol) != null;
	}

	public static final int ATLAS_TILE = 12;
	public static final int ATLAS_WIDTH = 72;
	public static final int ATLAS_HEIGHT = 12;

	public static int atlasX(String symbol) {
		if (LIGHTNING.equals(symbol)) {
			return 0;
		}
		if (RAINBOW.equals(symbol)) {
			return ATLAS_TILE;
		}
		if (STAR.equals(symbol)) {
			return ATLAS_TILE * 2;
		}
		if (SUN.equals(symbol)) {
			return ATLAS_TILE * 3;
		}
		if (CROSS.equals(symbol)) {
			return ATLAS_TILE * 4;
		}
		if (MOON.equals(symbol)) {
			return ATLAS_TILE * 5;
		}
		return -1;
	}
}
