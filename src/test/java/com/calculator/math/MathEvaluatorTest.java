package com.calculator.math;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MathEvaluatorTest {
	@Test
	void addsAndHonorsSkillExample() {
		Evaluation evaluation = MathEvaluator.evaluate("3 plus 4 times 2");
		assertTrue(evaluation.valid());
		assertEquals("3 + 4 × 2", evaluation.formattedExpression());
		assertEquals("11", evaluation.resultText());
		assertEquals("3 + 4 × 2 = 11", evaluation.calculationLine());
	}

	@Test
	void evaluatesAllOperationsAndSymbols() {
		assertEquals("7", MathEvaluator.evaluate("3 + 4").resultText());
		assertEquals("1", MathEvaluator.evaluate("5 minus 4").resultText());
		assertEquals("12", MathEvaluator.evaluate("3 × 4").resultText());
		assertEquals("12", MathEvaluator.evaluate("3 multiplied by 4").resultText());
		assertEquals("4", MathEvaluator.evaluate("8 divided by 2").resultText());
		assertEquals("4", MathEvaluator.evaluate("8 ÷ 2").resultText());
		assertEquals("8", MathEvaluator.evaluate("2 power 3").resultText());
		assertEquals("8", MathEvaluator.evaluate("2 to the power of 3").resultText());
		assertEquals("8", MathEvaluator.evaluate("2 ** 3").resultText());
		assertEquals("3", MathEvaluator.evaluate("square root of 9").resultText());
		assertEquals("3", MathEvaluator.evaluate("√9").resultText());
	}

	@Test
	void respectsParenthesesAndLeftToRight() {
		assertEquals("14", MathEvaluator.evaluate("(3 + 4) × 2").resultText());
		assertEquals("5", MathEvaluator.evaluate("8 ÷ 2 × 2 − 3".replace('−', '-')).resultText());
		assertEquals("2", MathEvaluator.evaluate("10 - 4 - 4").resultText());
		assertEquals("4", MathEvaluator.evaluate("16 ÷ 2 ÷ 2").resultText());
	}

	@Test
	void chainsPowersRightToLeft() {
		assertEquals("512", MathEvaluator.evaluate("2^3^2").resultText());
		assertEquals("512", MathEvaluator.evaluate("2^(3^2)").resultText());
	}

	@Test
	void divisionByZeroIsUndefined() {
		Evaluation evaluation = MathEvaluator.evaluate("1 ÷ 0");
		assertFalse(evaluation.valid());
		assertEquals(MathEvaluator.UNDEFINED, evaluation.resultText());
		assertFalse(evaluation.resultText().matches(".*\\d.*"));
	}

	@Test
	void squareRootOfNegativeHasNoRealResult() {
		Evaluation evaluation = MathEvaluator.evaluate("square root of -4");
		assertFalse(evaluation.valid());
		assertEquals(MathEvaluator.NO_REAL_RESULT, evaluation.resultText());
		assertFalse(evaluation.resultText().matches(".*\\d.*"));
	}

	@Test
	void rejectsIncompleteExpressionsWithoutInventingNumbers() {
		Evaluation evaluation = MathEvaluator.evaluate("3 +");
		assertFalse(evaluation.valid());
		assertEquals("Enter a valid expression.", evaluation.resultText());
	}

	@Test
	void evaluatesSignEquationsFromTheScreenshot() {
		assertEquals("45", MathEvaluator.evaluate("⚡ + ⚡ + ⚡").resultText());
		assertEquals("31", MathEvaluator.evaluate("🌈 + 🌈 + 🌈").resultText());
		assertEquals("74", MathEvaluator.evaluate("⚡ + 🌈 + ★").resultText());
		assertEquals("45", MathEvaluator.evaluate("⚡\uFE0F + ⚡\uFE0F + ⚡\uFE0F").resultText());
		assertEquals("31", MathEvaluator.evaluate("🌈\uFE0F + 🌈\uFE0F + 🌈\uFE0F").resultText());
		assertEquals("45", MathEvaluator.evaluate("⚡ + ⚡ + ⚡ = 45").resultText());
		assertEquals("31", MathEvaluator.evaluate("rainbow + rainbow + rainbow = 31").resultText());
		assertEquals("74", MathEvaluator.evaluate("lightning + rainbow + star = 74").resultText());
	}

	@Test
	void formatsSingleRainbowAsThirds() {
		assertEquals("31/3", MathEvaluator.evaluate("🌈").resultText());
	}

	@Test
	void doesNotInventValuesForSymbolsWithoutTotals() {
		for (String expression : new String[] {"☀", "✖", "☾", "sun + sun + sun", "cross", "moon"}) {
			Evaluation evaluation = MathEvaluator.evaluate(expression);
			assertFalse(evaluation.valid());
			assertEquals(MathEvaluator.NO_KNOWN_VALUE, evaluation.resultText());
			assertFalse(evaluation.resultText().matches(".*\\d.*"));
		}
	}

	@Test
	void rejectsNonAsciiDigitsWithoutCrashing() {
		Evaluation evaluation = MathEvaluator.evaluate("１ + 2");
		assertFalse(evaluation.valid());
		assertEquals("Enter a valid expression.", evaluation.resultText());
	}

	@Test
	void keepsTinyNonzeroResults() {
		Evaluation evaluation = MathEvaluator.evaluate("1 ÷ 1000000000000");
		assertTrue(evaluation.valid());
		assertFalse(evaluation.resultText().equals("0"));
		assertFalse(evaluation.resultText().equals("-0"));
		assertFalse(evaluation.resultText().contains("e"));
		assertEquals(evaluation.resultText(), MathEvaluator.evaluate(evaluation.resultText()).resultText());
	}

	@Test
	void keepsFullTinyPlainDecimalResults() {
		Evaluation evaluation = MathEvaluator.evaluate("1 ÷ (10 ^ 300)");
		assertTrue(evaluation.valid());
		assertTrue(evaluation.resultText().length() > 256);
		assertTrue(evaluation.resultText().startsWith("0.000"));
		assertFalse(evaluation.resultText().contains("e"));
		assertEquals(evaluation.resultText(), MathEvaluator.evaluate(evaluation.resultText()).resultText());
		assertEquals(MathEvaluator.plainDecimal(1.0e-300), evaluation.resultText());
	}

	@Test
	void evaluatesRealCubeRootOfNegative() {
		assertEquals("-2", MathEvaluator.evaluate("(-8) ^ (1 ÷ 3)").resultText());
		assertEquals("-1", MathEvaluator.evaluate("(-1) ^ (1 ÷ 33)").resultText());
		assertEquals("-1", MathEvaluator.evaluate("(-1) ^ (317811 ÷ 514229)").resultText());
		Evaluation evenRoot = MathEvaluator.evaluate("(-8) ^ (1 ÷ 2)");
		assertFalse(evenRoot.valid());
		assertEquals(MathEvaluator.NO_REAL_RESULT, evenRoot.resultText());
		Evaluation evenHighRoot = MathEvaluator.evaluate("(-1) ^ (1 ÷ 34)");
		assertFalse(evenHighRoot.valid());
		assertEquals(MathEvaluator.NO_REAL_RESULT, evenHighRoot.resultText());
		Evaluation irrational = MathEvaluator.evaluate("(-8) ^ √2");
		assertFalse(irrational.valid());
		assertEquals(MathEvaluator.NO_REAL_RESULT, irrational.resultText());
		Evaluation irrationalOdd = MathEvaluator.evaluate("(-8) ^ √3");
		assertFalse(irrationalOdd.valid());
		assertEquals(MathEvaluator.NO_REAL_RESULT, irrationalOdd.resultText());
	}
}
