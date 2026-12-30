package com.calculator.math;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Evaluates mixed expressions using the calculating-math skill rules:
 * parentheses, then square root and power, then multiply/divide left to right,
 * then plus/minus left to right. Chained powers associate right to left.
 * Division by zero is undefined. Square root of a negative number has no real result.
 */
public final class MathEvaluator {
	public static final String UNDEFINED = "This calculation is undefined.";
	public static final String NO_REAL_RESULT = "There is no real result.";
	public static final String NO_KNOWN_VALUE = "This symbol has no known value.";

	private MathEvaluator() {
	}

	public static Evaluation evaluate(String input) {
		String raw = input == null ? "" : input.trim();
		if (raw.isEmpty()) {
			return new Evaluation(raw, "", "Enter an expression.", false);
		}

		String expression = stripEqualsTail(raw);

		try {
			Parser parser = new Parser(tokenize(expression));
			Node node = parser.parseExpression();
			parser.expectEnd();
			double value = node.eval();
			if (!Double.isFinite(value)) {
				return new Evaluation(raw, node.format(), UNDEFINED, false);
			}
			return new Evaluation(raw, node.format(), formatNumber(value), true);
		} catch (UndefinedException e) {
			return new Evaluation(raw, e.formattedExpression, UNDEFINED, false);
		} catch (NoRealResultException e) {
			return new Evaluation(raw, e.formattedExpression, NO_REAL_RESULT, false);
		} catch (UnknownSymbolException e) {
			return new Evaluation(raw, e.formattedExpression, NO_KNOWN_VALUE, false);
		} catch (ParseException e) {
			return new Evaluation(raw, raw, e.getMessage(), false);
		} catch (RuntimeException e) {
			return new Evaluation(raw, raw, "Enter a valid expression.", false);
		}
	}

	static String formatNumber(double value) {
		if (value == 0.0d) {
			return "0";
		}
		if (Math.rint(value) == value && Math.abs(value) < 1.0e15) {
			return Long.toString((long) value);
		}
		double thirds = value * 3.0d;
		if (Math.abs(value) >= 1.0e-9 && Math.abs(thirds - Math.rint(thirds)) < 1.0e-9 && Math.abs(value) < 1.0e15) {
			return Long.toString(Math.round(thirds)) + "/3";
		}
		String text = String.format(Locale.ROOT, "%.10f", value);
		int end = text.length();
		while (end > 0 && text.charAt(end - 1) == '0') {
			end--;
		}
		if (end > 0 && text.charAt(end - 1) == '.') {
			end--;
		}
		String formatted = text.substring(0, end);
		if (value != 0.0d && (formatted.equals("0") || formatted.equals("-0")
				|| Double.parseDouble(formatted) != value)) {
			return plainDecimal(value);
		}
		return formatted;
	}

	static String plainDecimal(double value) {
		String text = java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
		if (text.equals("0") || text.equals("-0") || text.equals("-0.0")) {
			return Double.toString(value);
		}
		return text;
	}

	private static String stripEqualsTail(String input) {
		int equals = input.indexOf('=');
		if (equals < 0) {
			return input;
		}
		return input.substring(0, equals).trim();
	}

	private static List<Token> tokenize(String input) {
		List<Token> tokens = new ArrayList<>();
		int i = 0;
		while (i < input.length()) {
			char c = input.charAt(i);
			if (Character.isWhitespace(c)) {
				i++;
				continue;
			}
			if (Character.isHighSurrogate(c) && i + 1 < input.length()) {
				int codePoint = input.codePointAt(i);
				if (codePoint == 0x1F308) {
					tokens.add(Token.symbol(SignSymbols.RAINBOW, SignSymbols.RAINBOW_VALUE));
					i += 2;
					i = skipVariationSelector(input, i);
					continue;
				}
				if (codePoint == 0x1F319) {
					tokens.add(Token.symbol(SignSymbols.MOON, Double.NaN));
					i += 2;
					i = skipVariationSelector(input, i);
					continue;
				}
			}
			if (SignSymbols.isSymbol(c)) {
				String glyph = SignSymbols.canonical(c);
				Double value = SignSymbols.valueOf(glyph);
				tokens.add(Token.symbol(glyph, value == null ? Double.NaN : value));
				i++;
				i = skipVariationSelector(input, i);
				continue;
			}
			if (c == '√') {
				tokens.add(Token.sqrt());
				i++;
				continue;
			}
			if (c == '*' && i + 1 < input.length() && input.charAt(i + 1) == '*') {
				tokens.add(Token.op("^"));
				i += 2;
				continue;
			}
			if ("+-*/^()".indexOf(c) >= 0 || c == '×' || c == '÷') {
				tokens.add(Token.op(normalizeSymbol(c)));
				i++;
				continue;
			}
			if (c == '.' || isAsciiDigit(c)) {
				int start = i;
				boolean seenDot = c == '.';
				i++;
				while (i < input.length()) {
					char n = input.charAt(i);
					if (isAsciiDigit(n)) {
						i++;
					} else if (n == '.' && !seenDot) {
						seenDot = true;
						i++;
					} else {
						break;
					}
				}
				String number = input.substring(start, i);
				if (number.equals(".")) {
					throw new ParseException("Enter a valid expression.");
				}
				tokens.add(Token.number(number));
				continue;
			}
			if (Character.isDigit(c)) {
				throw new ParseException("Enter a valid expression.");
			}
			if (Character.isLetter(c)) {
				int start = i;
				i++;
				while (i < input.length() && Character.isLetter(input.charAt(i))) {
					i++;
				}
				tokens.add(Token.word(input.substring(start, i).toLowerCase(Locale.ROOT)));
				continue;
			}
			throw new ParseException("Enter a valid expression.");
		}
		return collapseWords(tokens);
	}

	private static boolean isAsciiDigit(char c) {
		return c >= '0' && c <= '9';
	}

	private static int skipVariationSelector(String input, int index) {
		if (index < input.length()) {
			char next = input.charAt(index);
			if (next == '\uFE0E' || next == '\uFE0F') {
				return index + 1;
			}
		}
		return index;
	}

	private static String normalizeSymbol(char c) {
		return switch (c) {
			case '×' -> "*";
			case '÷' -> "/";
			default -> String.valueOf(c);
		};
	}

	private static List<Token> collapseWords(List<Token> tokens) {
		List<Token> out = new ArrayList<>();
		int i = 0;
		while (i < tokens.size()) {
			Token token = tokens.get(i);
			if (token.kind != Kind.WORD) {
				out.add(token);
				i++;
				continue;
			}
			String word = token.text;
			if (word.equals("plus")) {
				out.add(Token.op("+"));
				i++;
			} else if (word.equals("minus")) {
				out.add(Token.op("-"));
				i++;
			} else if (word.equals("times")) {
				out.add(Token.op("*"));
				i++;
			} else if (word.equals("multiplied") && peekWord(tokens, i + 1, "by")) {
				out.add(Token.op("*"));
				i += 2;
			} else if (word.equals("divided") && peekWord(tokens, i + 1, "by")) {
				out.add(Token.op("/"));
				i += 2;
			} else if (word.equals("power")) {
				out.add(Token.op("^"));
				i++;
			} else if (word.equals("to") && peekWord(tokens, i + 1, "the")
					&& peekWord(tokens, i + 2, "power") && peekWord(tokens, i + 3, "of")) {
				out.add(Token.op("^"));
				i += 4;
			} else if (word.equals("square") && peekWord(tokens, i + 1, "root")) {
				out.add(Token.sqrt());
				i += 2;
				if (peekWord(tokens, i, "of")) {
					i++;
				}
			} else if (word.equals("lightning") || word.equals("bolt")) {
				out.add(Token.symbol(SignSymbols.LIGHTNING, SignSymbols.LIGHTNING_VALUE));
				i++;
			} else if (word.equals("rainbow") || word.equals("arc")) {
				out.add(Token.symbol(SignSymbols.RAINBOW, SignSymbols.RAINBOW_VALUE));
				i++;
			} else if (word.equals("star")) {
				out.add(Token.symbol(SignSymbols.STAR, SignSymbols.STAR_VALUE));
				i++;
			} else if (word.equals("sun") || word.equals("gear")) {
				out.add(Token.symbol(SignSymbols.SUN, Double.NaN));
				i++;
			} else if (word.equals("cross")) {
				out.add(Token.symbol(SignSymbols.CROSS, Double.NaN));
				i++;
			} else if (word.equals("moon") || word.equals("crescent")) {
				out.add(Token.symbol(SignSymbols.MOON, Double.NaN));
				i++;
			} else {
				throw new ParseException("Enter a valid expression.");
			}
		}
		return out;
	}

	private static boolean peekWord(List<Token> tokens, int index, String word) {
		return index < tokens.size() && tokens.get(index).kind == Kind.WORD && tokens.get(index).text.equals(word);
	}

	private enum Kind {
		NUMBER, SYMBOL, OP, SQRT, WORD, END
	}

	private record Token(Kind kind, String text, double value) {
		Token(Kind kind, String text) {
			this(kind, text, Double.NaN);
		}

		static Token number(String text) {
			return new Token(Kind.NUMBER, text);
		}

		static Token symbol(String text, double value) {
			return new Token(Kind.SYMBOL, text, value);
		}

		static Token op(String text) {
			return new Token(Kind.OP, text);
		}

		static Token sqrt() {
			return new Token(Kind.SQRT, "√");
		}

		static Token word(String text) {
			return new Token(Kind.WORD, text);
		}

		static Token end() {
			return new Token(Kind.END, "");
		}
	}

	private static final class Parser {
		private final List<Token> tokens;
		private int index;

		private Parser(List<Token> tokens) {
			this.tokens = tokens;
		}

		private Token peek() {
			return index < tokens.size() ? tokens.get(index) : Token.end();
		}

		private Token consume() {
			Token token = peek();
			if (token.kind != Kind.END) {
				index++;
			}
			return token;
		}

		private boolean matchOp(String op) {
			if (peek().kind == Kind.OP && peek().text.equals(op)) {
				consume();
				return true;
			}
			return false;
		}

		private void expectEnd() {
			if (peek().kind != Kind.END) {
				throw new ParseException("Enter a valid expression.");
			}
		}

		private Node parseExpression() {
			return parseAddSub();
		}

		private Node parseAddSub() {
			Node left = parseMulDiv();
			while (peek().kind == Kind.OP && (peek().text.equals("+") || peek().text.equals("-"))) {
				String op = consume().text;
				Node right = parseMulDiv();
				left = new BinaryNode(op, left, right);
			}
			return left;
		}

		private Node parseMulDiv() {
			Node left = parsePower();
			while (peek().kind == Kind.OP && (peek().text.equals("*") || peek().text.equals("/"))) {
				String op = consume().text;
				Node right = parsePower();
				left = new BinaryNode(op, left, right);
			}
			return left;
		}

		private Node parsePower() {
			Node left = parseUnary();
			if (matchOp("^")) {
				Node right = parsePower();
				return new BinaryNode("^", left, right);
			}
			return left;
		}

		private Node parseUnary() {
			if (matchOp("+")) {
				return parsePower();
			}
			if (matchOp("-")) {
				return new UnaryNode("-", parsePower());
			}
			if (peek().kind == Kind.SQRT) {
				consume();
				return new UnaryNode("√", parsePower());
			}
			return parsePrimary();
		}

		private Node parsePrimary() {
			Token token = peek();
			if (token.kind == Kind.NUMBER) {
				consume();
				return new NumberNode(token.text);
			}
			if (token.kind == Kind.SYMBOL) {
				consume();
				return new SymbolNode(token.text, token.value);
			}
			if (matchOp("(")) {
				Node inner = parseExpression();
				if (!matchOp(")")) {
					throw new ParseException("Enter a valid expression.");
				}
				return new GroupNode(inner);
			}
			throw new ParseException("Enter a valid expression.");
		}
	}

	private interface Node {
		double eval();

		String format();
	}

	private record NumberNode(String text) implements Node {
		@Override
		public double eval() {
			return Double.parseDouble(text);
		}

		@Override
		public String format() {
			return formatNumber(Double.parseDouble(text));
		}
	}

	private record SymbolNode(String glyph, double value) implements Node {
		@Override
		public double eval() {
			if (Double.isNaN(value)) {
				throw new UnknownSymbolException(glyph);
			}
			return value;
		}

		@Override
		public String format() {
			return glyph;
		}
	}

	private record GroupNode(Node inner) implements Node {
		@Override
		public double eval() {
			return inner.eval();
		}

		@Override
		public String format() {
			return "(" + inner.format() + ")";
		}
	}

	private record UnaryNode(String op, Node inner) implements Node {
		@Override
		public double eval() {
			double value = inner.eval();
			if (op.equals("-")) {
				return -value;
			}
			if (value < 0.0d) {
				throw new NoRealResultException(format());
			}
			return Math.sqrt(value);
		}

		@Override
		public String format() {
			if (op.equals("√")) {
				return "√" + inner.format();
			}
			return "-" + inner.format();
		}
	}

	private record BinaryNode(String op, Node left, Node right) implements Node {
		@Override
		public double eval() {
			double a = left.eval();
			double b = right.eval();
			return switch (op) {
				case "+" -> a + b;
				case "-" -> a - b;
				case "*" -> a * b;
				case "/" -> {
					if (b == 0.0d) {
						throw new UndefinedException(format());
					}
					yield a / b;
				}
				case "^" -> realPower(a, b, format());
				default -> throw new ParseException("Enter a valid expression.");
			};
		}

		@Override
		public String format() {
			String symbol = switch (op) {
				case "*" -> "×";
				case "/" -> "÷";
				default -> op;
			};
			return left.format() + " " + symbol + " " + right.format();
		}
	}

	private static double realPower(double base, double exponent, String formatted) {
		if (base < 0.0d && exponent != Math.rint(exponent)) {
			long[] fraction = approximateFraction(exponent);
			if (fraction == null || fraction[1] % 2 == 0) {
				throw new NoRealResultException(formatted);
			}
			double magnitude = Math.pow(-base, exponent);
			if (Double.isNaN(magnitude)) {
				throw new NoRealResultException(formatted);
			}
			return (Math.abs(fraction[0]) % 2 == 1) ? -magnitude : magnitude;
		}
		double powered = Math.pow(base, exponent);
		if (Double.isNaN(powered)) {
			throw new NoRealResultException(formatted);
		}
		return powered;
	}

	private static long[] approximateFraction(double value) {
		if (!Double.isFinite(value)) {
			return null;
		}
		double sign = value < 0.0d ? -1.0d : 1.0d;
		double x = Math.abs(value);
		long h0 = 0;
		long k0 = 1;
		long h1 = 1;
		long k1 = 0;
		for (int i = 0; i < 64; i++) {
			long a = (long) Math.floor(x);
			if (a < 0L || (h1 != 0L && a > (Long.MAX_VALUE - h0) / h1) || (k1 != 0L && a > (Long.MAX_VALUE - k0) / k1)) {
				break;
			}
			long h2 = a * h1 + h0;
			long k2 = a * k1 + k0;
			if (k2 > 1_000_000L) {
				break;
			}
			h0 = h1;
			k0 = k1;
			h1 = h2;
			k1 = k2;
			double remainder = x - a;
			if (remainder <= Math.ulp(Math.max(1.0d, x)) * 4.0d) {
				break;
			}
			x = 1.0d / remainder;
			if (!Double.isFinite(x)) {
				break;
			}
		}
		if (k1 == 0L) {
			return null;
		}
		double reconstructed = (double) h1 / (double) k1;
		double original = Math.abs(value);
		if (reconstructed != original && Math.abs(original - reconstructed) > Math.ulp(original)) {
			return null;
		}
		return new long[] {(long) (sign * h1), k1};
	}

	private static final class ParseException extends RuntimeException {
		private ParseException(String message) {
			super(message);
		}
	}

	private static final class UndefinedException extends RuntimeException {
		private final String formattedExpression;

		private UndefinedException(String formattedExpression) {
			this.formattedExpression = formattedExpression;
		}
	}

	private static final class NoRealResultException extends RuntimeException {
		private final String formattedExpression;

		private NoRealResultException(String formattedExpression) {
			this.formattedExpression = formattedExpression;
		}
	}

	private static final class UnknownSymbolException extends RuntimeException {
		private final String formattedExpression;

		private UnknownSymbolException(String formattedExpression) {
			this.formattedExpression = formattedExpression;
		}
	}
}
