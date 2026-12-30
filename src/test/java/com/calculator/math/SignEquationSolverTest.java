package com.calculator.math;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SignEquationSolverTest {
	@Test
	void solvesAQuestionMarkOnLineThreeWithoutATypedValue() {
		SignEquationSolver.Solution solution = SignEquationSolver.solve(
				line("⚡", 1, "⚡", 1, "⚡", "45"),
				line("🌈", 1, "🌈", 1, "🌈", "31"),
				line("⚡", 1, "🌈", 1, "?", "")
		);
		assertTrue(solution.valid());
		assertEquals("?", solution.missingSymbol());
		assertEquals("76/3", solution.missingValue());
		assertEquals("15", solution.symbolValues().get("⚡"));
		assertEquals("31/3", solution.symbolValues().get("🌈"));
	}

	@Test
	void ignoresALeftoverThirdLineValue() {
		SignEquationSolver.Solution solution = SignEquationSolver.solve(
				line("⚡", 1, "⚡", 1, "⚡", "45"),
				line("🌈", 1, "🌈", 1, "🌈", "31"),
				line("⚡", 1, "🌈", 1, "?", "74")
		);
		assertTrue(solution.valid());
		assertEquals("76/3", solution.missingValue());
	}

	@Test
	void honorsMinusBetweenSymbols() {
		SignEquationSolver.Solution solution = SignEquationSolver.solve(
				line("A", 1, "A", 1, "A", "12"),
				line("B", 1, "B", -1, "B", "4"),
				line("A", 1, "B", -1, "?", "")
		);
		assertTrue(solution.valid());
		assertEquals("4", solution.symbolValues().get("A"));
		assertEquals("4", solution.symbolValues().get("B"));
		assertEquals("8", solution.missingValue());
	}

	@Test
	void solvesNewScreenSymbolsWhenThePlayerEntersValues() {
		SignEquationSolver.Solution solution = SignEquationSolver.solve(
				line("☀", 1, "☀", 1, "☀", "18"),
				line("✖", 1, "✖", 1, "✖", "12"),
				line("☀", 1, "✖", 1, "?", "")
		);
		assertTrue(solution.valid());
		assertEquals("?", solution.missingSymbol());
		assertEquals("10", solution.missingValue());
	}

	@Test
	void learnsBothTeachingSymbolsBeforeSolvingQuestionMark() {
		SignEquationSolver.Solution solution = SignEquationSolver.solve(
				line("A", 1, "A", 1, "A", "12"),
				line("A", 1, "B", 1, "B", "14"),
				line("B", 1, "?", 1, "A", "")
		);
		assertTrue(solution.valid());
		assertEquals("5", solution.symbolValues().get("B"));
		assertEquals("9", solution.missingValue());
	}

	@Test
	void reportsTheThirdLineTotalWhenEverySymbolIsKnown() {
		SignEquationSolver.Solution solution = SignEquationSolver.solve(
				line("⚡", 1, "⚡", 1, "⚡", "45"),
				line("🌈", 1, "🌈", 1, "🌈", "31"),
				line("⚡", 1, "🌈", 1, "⚡", "")
		);
		assertTrue(solution.valid());
		assertEquals("Line 3 = 121/3", solution.message());
		assertFalse(solution.message().startsWith(" ="));
	}

	@Test
	void rejectsConflictingTeachingLines() {
		SignEquationSolver.Solution solution = SignEquationSolver.solve(
				line("⚡", 1, "⚡", 1, "⚡", "45"),
				line("⚡", 1, "⚡", 1, "⚡", "30"),
				line("⚡", 1, "⚡", 1, "?", "")
		);
		assertFalse(solution.valid());
		assertEquals("The first two lines give conflicting values for the same symbol.", solution.message());
	}

	@Test
	void treatsRepeatedDependentLinesAsInsufficientRatherThanConflict() {
		SignEquationSolver.Solution solution = SignEquationSolver.solve(
				line("A", 1, "B", 1, "B", "10"),
				line("A", 1, "B", 1, "B", "10"),
				line("A", 1, "B", 1, "?", "")
		);
		assertFalse(solution.valid());
		assertFalse(solution.message().toLowerCase().contains("conflict"));
	}

	@Test
	void doesNotSolveANamedUnknownWithoutAThirdLineValue() {
		SignEquationSolver.Solution solution = SignEquationSolver.solve(
				line("⚡", 1, "⚡", 1, "⚡", "45"),
				line("🌈", 1, "🌈", 1, "🌈", "31"),
				line("⚡", 1, "🌈", 1, "★", "")
		);
		assertFalse(solution.valid());
		assertEquals("The missing symbol cannot be determined from the first two lines.", solution.message());
	}

	@Test
	void refusesTwoQuestionMarksOnLineThree() {
		SignEquationSolver.Solution solution = SignEquationSolver.solve(
				line("⚡", 1, "⚡", 1, "⚡", "45"),
				line("🌈", 1, "🌈", 1, "🌈", "31"),
				line("⚡", 1, "?", 1, "?", "")
		);
		assertFalse(solution.valid());
		assertEquals("Line 3 has more than one missing symbol.", solution.message());
		assertTrue(solution.missingValue().isEmpty());
	}

	@Test
	void refusesToSolveWhenLineThreeMixesQuestionMarkWithAnUnknownGlyph() {
		SignEquationSolver.Solution solution = SignEquationSolver.solve(
				line("A", 1, "B", 1, "B", "10"),
				line("A", 1, "B", 1, "B", "10"),
				line("B", 1, "?", 1, "C", "")
		);
		assertFalse(solution.valid());
		assertEquals("Line 3 has more than one missing symbol.", solution.message());
		assertTrue(solution.missingValue().isEmpty());
	}

	private static SignEquationSolver.Line line(String a, int op1, String b, int op2, String c, String value) {
		return new SignEquationSolver.Line(new String[] {a, b, c}, new int[] {op1, op2}, value);
	}
}
