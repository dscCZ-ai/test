package com.calculator.math;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Solves customizable three-line sign equations.
 * Lines 1 and 2 teach symbol values. Line 3 uses those values to find a missing symbol.
 */
public final class SignEquationSolver {
	public static final String UNKNOWN = "?";

	private SignEquationSolver() {
	}

	public record Line(String[] symbols, int[] operators, String valueText) {
		public Line {
			if (symbols == null || symbols.length != 3) {
				throw new IllegalArgumentException("Each line needs three symbol slots.");
			}
			if (operators == null || operators.length != 2) {
				throw new IllegalArgumentException("Each line needs two operators.");
			}
		}
	}

	public record Solution(
			boolean valid,
			String message,
			String missingSymbol,
			String missingValue,
			Map<String, String> symbolValues
	) {
		public static Solution invalid(String message) {
			return new Solution(false, message, "", "", Map.of());
		}
	}

	public static Solution solve(Line line1, Line line2, Line line3) {
		try {
			Map<String, Double> known = new LinkedHashMap<>();
			boolean learned = learnFrom(line1, known) | learnFrom(line2, known);
			if (!learned && parseValue(line1.valueText) == null && parseValue(line2.valueText) == null) {
				return Solution.invalid("Enter values for the first two lines.");
			}

			Double line3Value = parseValue(line3.valueText);
			String missing = missingSymbol(line3, known);
			if (missing != null && line3Value != null) {
				Double solved = solveMissing(line3, known, missing, line3Value);
				if (solved == null) {
					return Solution.invalid("This calculation is undefined.");
				}
				known.put(missing, solved);
				return success(missing, solved, known);
			}

			if (line3Value != null) {
				learnFrom(line3, known);
			}

			Map<String, Double> system = solveSystem(List.of(line1, line2, line3));
			known.putAll(system);

			missing = missingSymbol(line3, known);
			if (missing != null) {
				if (line3Value == null) {
					return Solution.invalid("Enter the third line value to find the missing symbol.");
				}
				Double solved = solveMissing(line3, known, missing, line3Value);
				if (solved == null) {
					return Solution.invalid("This calculation is undefined.");
				}
				known.put(missing, solved);
				return success(missing, solved, known);
			}

			if (allKnown(line3, known)) {
				double total = evaluate(line3, known);
				String resultSymbol = firstUnknownName(line3, known);
				if (line3Value == null) {
					return new Solution(true, formatKnown(known) + " Line 3 = " + MathEvaluator.formatNumber(total),
							"", MathEvaluator.formatNumber(total), formatMap(known));
				}
				return success(resultSymbol, known.getOrDefault(resultSymbol, total), known);
			}

			if (!known.isEmpty()) {
				return new Solution(true, formatKnown(known), "", "", formatMap(known));
			}
			return Solution.invalid("Add symbols and values to solve the missing symbol.");
		} catch (NumberFormatException e) {
			return Solution.invalid("Enter a valid expression.");
		}
	}

	private static Solution success(String missing, double value, Map<String, Double> known) {
		String formatted = MathEvaluator.formatNumber(value);
		String name = missing == null || missing.isBlank() ? "missing symbol" : missing;
		return new Solution(true, name + " = " + formatted, name, formatted, formatMap(known));
	}

	private static boolean learnFrom(Line line, Map<String, Double> known) {
		Double value = parseValue(line.valueText);
		if (value == null) {
			return false;
		}
		Set<String> unique = uniqueKnownSymbols(line);
		if (unique.size() == 1 && !containsUnknown(line)) {
			String symbol = unique.iterator().next();
			int coefficient = coefficientOf(line, symbol);
			if (coefficient == 0) {
				return false;
			}
			known.put(symbol, value / coefficient);
			return true;
		}
		return false;
	}

	private static Map<String, Double> solveSystem(List<Line> lines) {
		Set<String> symbols = new LinkedHashSet<>();
		List<Line> equations = new ArrayList<>();
		for (Line line : lines) {
			if (parseValue(line.valueText) == null || containsUnknown(line)) {
				continue;
			}
			equations.add(line);
			symbols.addAll(uniqueKnownSymbols(line));
		}
		if (symbols.isEmpty() || equations.size() < symbols.size()) {
			return Map.of();
		}
		List<String> vars = new ArrayList<>(symbols);
		int n = vars.size();
		double[][] matrix = new double[equations.size()][n + 1];
		for (int r = 0; r < equations.size(); r++) {
			Line line = equations.get(r);
			for (int c = 0; c < n; c++) {
				matrix[r][c] = coefficientOf(line, vars.get(c));
			}
			matrix[r][n] = parseValue(line.valueText);
		}
		double[] solved = gaussian(matrix, n);
		if (solved == null) {
			return Map.of();
		}
		Map<String, Double> values = new LinkedHashMap<>();
		for (int i = 0; i < n; i++) {
			values.put(vars.get(i), solved[i]);
		}
		return values;
	}

	private static double[] gaussian(double[][] input, int n) {
		int rows = input.length;
		double[][] a = new double[rows][n + 1];
		for (int r = 0; r < rows; r++) {
			System.arraycopy(input[r], 0, a[r], 0, n + 1);
		}
		int rank = 0;
		int[] pivotCol = new int[n];
		for (int col = 0; col < n && rank < rows; col++) {
			int pivot = rank;
			for (int r = rank + 1; r < rows; r++) {
				if (Math.abs(a[r][col]) > Math.abs(a[pivot][col])) {
					pivot = r;
				}
			}
			if (Math.abs(a[pivot][col]) < 1.0e-12) {
				continue;
			}
			double[] tmp = a[rank];
			a[rank] = a[pivot];
			a[pivot] = tmp;
			double div = a[rank][col];
			for (int c = col; c <= n; c++) {
				a[rank][c] /= div;
			}
			for (int r = 0; r < rows; r++) {
				if (r == rank) {
					continue;
				}
				double factor = a[r][col];
				for (int c = col; c <= n; c++) {
					a[r][c] -= factor * a[rank][c];
				}
			}
			pivotCol[rank] = col;
			rank++;
		}
		if (rank < n) {
			return null;
		}
		double[] result = new double[n];
		for (int i = 0; i < n; i++) {
			result[pivotCol[i]] = a[i][n];
		}
		for (int r = rank; r < rows; r++) {
			if (Math.abs(a[r][n]) > 1.0e-8) {
				return null;
			}
		}
		return result;
	}

	private static Double solveMissing(Line line, Map<String, Double> known, String missing, double lineValue) {
		double knownSum = 0.0d;
		int missingCoefficient = 0;
		for (int i = 0; i < 3; i++) {
			String symbol = line.symbols[i];
			int sign = i == 0 ? 1 : line.operators[i - 1];
			if (missing.equals(symbol) || UNKNOWN.equals(symbol)) {
				missingCoefficient += sign;
				continue;
			}
			Double value = known.get(symbol);
			if (value == null) {
				return null;
			}
			knownSum += sign * value;
		}
		if (missingCoefficient == 0) {
			return null;
		}
		return (lineValue - knownSum) / missingCoefficient;
	}

	private static String missingSymbol(Line line, Map<String, Double> known) {
		String missing = null;
		for (String symbol : line.symbols) {
			if (symbol == null || symbol.isBlank() || UNKNOWN.equals(symbol) || !known.containsKey(symbol)) {
				if (missing != null && !missing.equals(symbol) && !UNKNOWN.equals(missing) && !UNKNOWN.equals(symbol)) {
					return null;
				}
				missing = UNKNOWN.equals(symbol) || symbol == null || symbol.isBlank() ? UNKNOWN : symbol;
			}
		}
		return missing;
	}

	private static boolean allKnown(Line line, Map<String, Double> known) {
		for (String symbol : line.symbols) {
			if (symbol == null || UNKNOWN.equals(symbol) || !known.containsKey(symbol)) {
				return false;
			}
		}
		return true;
	}

	private static double evaluate(Line line, Map<String, Double> known) {
		double total = 0.0d;
		for (int i = 0; i < 3; i++) {
			int sign = i == 0 ? 1 : line.operators[i - 1];
			total += sign * known.get(line.symbols[i]);
		}
		return total;
	}

	private static String firstUnknownName(Line line, Map<String, Double> known) {
		for (String symbol : line.symbols) {
			if (!known.containsKey(symbol)) {
				return symbol;
			}
		}
		return line.symbols[2];
	}

	private static boolean containsUnknown(Line line) {
		for (String symbol : line.symbols) {
			if (symbol == null || symbol.isBlank() || UNKNOWN.equals(symbol)) {
				return true;
			}
		}
		return false;
	}

	private static Set<String> uniqueKnownSymbols(Line line) {
		Set<String> symbols = new LinkedHashSet<>();
		for (String symbol : line.symbols) {
			if (symbol != null && !symbol.isBlank() && !UNKNOWN.equals(symbol)) {
				symbols.add(symbol);
			}
		}
		return symbols;
	}

	private static int coefficientOf(Line line, String symbol) {
		int coefficient = 0;
		for (int i = 0; i < 3; i++) {
			if (symbol.equals(line.symbols[i])) {
				coefficient += i == 0 ? 1 : line.operators[i - 1];
			}
		}
		return coefficient;
	}

	static Double parseValue(String text) {
		if (text == null) {
			return null;
		}
		String trimmed = text.trim();
		if (trimmed.isEmpty()) {
			return null;
		}
		int slash = trimmed.indexOf('/');
		if (slash > 0 && slash < trimmed.length() - 1 && trimmed.indexOf('/', slash + 1) < 0) {
			double numerator = Double.parseDouble(trimmed.substring(0, slash).trim());
			double denominator = Double.parseDouble(trimmed.substring(slash + 1).trim());
			if (denominator == 0.0d) {
				throw new NumberFormatException("division by zero");
			}
			return numerator / denominator;
		}
		return Double.parseDouble(trimmed);
	}

	private static Map<String, String> formatMap(Map<String, Double> known) {
		Map<String, String> formatted = new LinkedHashMap<>();
		for (Map.Entry<String, Double> entry : known.entrySet()) {
			formatted.put(entry.getKey(), MathEvaluator.formatNumber(entry.getValue()));
		}
		return formatted;
	}

	private static String formatKnown(Map<String, Double> known) {
		StringBuilder text = new StringBuilder();
		for (Map.Entry<String, Double> entry : known.entrySet()) {
			if (!text.isEmpty()) {
				text.append("  ");
			}
			text.append(entry.getKey()).append(" = ").append(MathEvaluator.formatNumber(entry.getValue()));
		}
		return text.toString();
	}
}
