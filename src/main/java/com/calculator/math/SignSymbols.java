package com.calculator.math;

/**
 * Values for the Minecraft sign glyphs.
 *
 * The signs show:
 * lightning + lightning + lightning = 45
 * rainbow + rainbow + rainbow = 31
 * lightning + rainbow + eight-point star = 74
 *
 * The three rainbows are identical, and 31 is not divisible by 3, so no
 * integer value per symbol can satisfy plain addition. The unique real
 * values that reproduce all three lines are used here.
 */
public final class SignSymbols {
	public static final String LIGHTNING = "⚡";
	public static final String RAINBOW = "🌈";
	public static final String STAR = "★";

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

	public static String canonical(char symbol) {
		return switch (symbol) {
			case '⚡', 'ϟ' -> LIGHTNING;
			case '∩', '⌒', '◠' -> RAINBOW;
			case '★', '☆', '✴', '✦' -> STAR;
			default -> null;
		};
	}

	public static boolean isSymbol(char symbol) {
		return valueOf(symbol) != null;
	}
}
