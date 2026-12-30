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
	private static final double EPSILON = 1.0e-9;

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
			Boolean learned1 = learnFrom(line1, known);
			Boolean learned2 = learnFrom(line2, known);
			if (learned1 == null || learned2 == null) {
				return Solution.invalid("The first two lines give conflicting values for the same symbol.");
			}
			boolean learned = Boolean.TRUE.equals(learned1) || Boolean.TRUE.equals(learned2);
			if (!learned && parseValue(line1.valueText) == null && parseValue(line2.valueText) == null) {
				return Solution.invalid("Enter values for the first two lines.");
			}

			Double line3Value = parseValue(line3.valueText);
			Map<String, Double> system = solveSystem(List.of(line1, line2));
			if (system == null) {
				return Solution.invalid("The sign lines give conflicting values for the same symbol.");
			}
			for (Map.Entry<String, Double> entry : system.entrySet()) {
				Double previous = known.get(entry.getKey());
				if (previous != null && Math.abs(previous - entry.getValue()) > EPSILON) {
					return Solution.invalid("The sign lines give conflicting values for the same symbol.");
				}
				known.put(entry.getKey(), entry.getValue());
			}

			String missing = missingSymbol(line3, known);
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
				if (line3Value == null) {
					String formatted = MathEvaluator.formatNumber(total);
					return new Solution(true, "Line 3 = " + formatted, "", formatted, formatMap(known));
				}
				if (Math.abs(total - line3Value) > EPSILON) {
					return Solution.invalid("The third line does not match the known symbol values.");
				}
				String formatted = MathEvaluator.formatNumber(total);
				return new Solution(true, "Line 3 = " + formatted, "", formatted, formatMap(known));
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

	/**
	 * @return true if a value was learned, false if the line did not teach a single symbol,
	 *         null if the line conflicts with a previously learned value
	 */
	private static Boolean learnFrom(Line line, Map<String, Double> known) {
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
			double learned = value / coefficient;
			Double previous = known.get(symbol);
			if (previous != null && Math.abs(previous - learned) > EPSILON) {
				return null;
			}
			known.put(symbol, learned);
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
		SolveResult solved = gaussian(matrix, n);
		if (solved.conflict) {
			return null;
		}
		if (solved.values == null) {
			return Map.of();
		}
		Map<String, Double> values = new LinkedHashMap<>();
		for (int i = 0; i < n; i++) {
			values.put(vars.get(i), solved.values[i]);
		}
		return values;
	}

	private record SolveResult(double[] values, boolean conflict) {
		static SolveResult solved(double[] values) {
			return new SolveResult(values, false);
		}

		static SolveResult insufficient() {
			return new SolveResult(null, false);
		}

		static SolveResult conflicting() {
			return new SolveResult(null, true);
		}
	}

	private static SolveResult gaussian(double[][] input, int n) {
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
		for (int r = rank; r < rows; r++) {
			if (Math.abs(a[r][n]) > 1.0e-8) {
				return SolveResult.conflicting();
			}
		}
		if (rank < n) {
			return SolveResult.insufficient();
		}
		double[] result = new double[n];
		for (int i = 0; i < n; i++) {
			result[pivotCol[i]] = a[i][n];
		}
		return SolveResult.solved(result);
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
