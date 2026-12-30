package com.calculator.math;

/**
 * Result of evaluating an expression. Invalid cases never invent a numeric result.
 */
public record Evaluation(
		String input,
		String formattedExpression,
		String resultText,
		boolean valid
) {
	public String calculationLine() {
		if (formattedExpression == null || formattedExpression.isBlank()) {
			return "";
		}
		if (valid) {
			return formattedExpression + " = " + resultText;
		}
		return formattedExpression;
	}
}
