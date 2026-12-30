package com.calculator.client;

import com.calculator.math.Evaluation;
import com.calculator.math.MathEvaluator;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/**
 * Interactive calculator menu. Layout uses GUI-scaled coordinates from
 * {@link Screen#width} and {@link Screen#height}, so Options → Video Settings →
 * GUI Scale changes the on-screen size of this menu.
 */
public class CalculatorScreen extends Screen {
	private static final int PANEL_WIDTH = 196;
	private static final int PANEL_HEIGHT = 236;
	private static final int BUTTON = 20;
	private static final int GAP = 4;

	private EditBox expressionBox;
	private String expression = "";
	private String resultLine = "";
	private String calculationLine = "";
	private boolean lastValid = true;
	private boolean copiedToClipboard = false;

	private int panelLeft;
	private int panelTop;
	private int panelWidth;
	private int panelHeight;

	public CalculatorScreen() {
		super(Component.translatable("calculator.screen.title"));
	}

	@Override
	protected void init() {
		layoutPanel();

		int boxX = panelLeft + 8;
		int boxY = panelTop + 22;
		int boxW = panelWidth - 16;
		this.expressionBox = new EditBox(this.font, boxX, boxY, boxW, 18, Component.literal("Expression"));
		this.expressionBox.setMaxLength(256);
		this.expressionBox.setValue(this.expression);
		this.expressionBox.setResponder(value -> this.expression = value);
		this.addRenderableWidget(this.expressionBox);
		this.setInitialFocus(this.expressionBox);

		String[][] keys = {
				{"C", "(", ")", "÷"},
				{"7", "8", "9", "×"},
				{"4", "5", "6", "-"},
				{"1", "2", "3", "+"},
				{"0", ".", "^", "√"},
				{"⚡", "∩", "★", "⌫"},
				{"=", "", "", ""}
		};

		int gridTop = boxY + 42;
		int gridLeft = panelLeft + 8;
		int cellW = (panelWidth - 16 - GAP * 3) / 4;
		int cellH = Math.max(14, Math.min(BUTTON, (panelTop + panelHeight - 10 - gridTop - GAP * 6) / 7));

		for (int row = 0; row < keys.length; row++) {
			for (int col = 0; col < keys[row].length; col++) {
				String label = keys[row][col];
				if (label.isEmpty()) {
					continue;
				}
				int x = gridLeft + col * (cellW + GAP);
				int y = gridTop + row * (cellH + GAP);
				int w = cellW;
				if (label.equals("=")) {
					w = cellW * 4 + GAP * 3;
				}
				this.addRenderableWidget(Button.builder(Component.literal(label), button -> onKey(label))
						.bounds(x, y, w, cellH)
						.build());
			}
		}
	}

	private void layoutPanel() {
		this.panelWidth = Math.min(PANEL_WIDTH, Math.max(160, this.width - 16));
		this.panelHeight = Math.min(PANEL_HEIGHT, Math.max(180, this.height - 16));
		this.panelLeft = (this.width - this.panelWidth) / 2;
		this.panelTop = (this.height - this.panelHeight) / 2;
	}

	private void onKey(String label) {
		switch (label) {
			case "C" -> clear();
			case "⌫" -> backspace();
			case "=" -> evaluate();
			case "×" -> append(" × ");
			case "÷" -> append(" ÷ ");
			case "+" -> append(" + ");
			case "-" -> append(" - ");
			case "^" -> append(" ^ ");
			case "√" -> append("√");
			case "⚡", "∩", "★" -> append(label);
			default -> append(label);
		}
		syncBox();
	}

	private void append(String text) {
		this.expression = this.expression + text;
		this.resultLine = "";
		this.calculationLine = "";
		this.copiedToClipboard = false;
	}

	private void clear() {
		this.expression = "";
		this.resultLine = "";
		this.calculationLine = "";
		this.lastValid = true;
		this.copiedToClipboard = false;
	}

	private void backspace() {
		if (!this.expression.isEmpty()) {
			this.expression = this.expression.substring(0, this.expression.length() - 1);
		}
		this.resultLine = "";
		this.calculationLine = "";
		this.copiedToClipboard = false;
	}

	private void evaluate() {
		Evaluation evaluation = MathEvaluator.evaluate(this.expression);
		this.lastValid = evaluation.valid();
		this.calculationLine = evaluation.calculationLine();
		this.resultLine = evaluation.resultText();
		this.copiedToClipboard = false;
		if (evaluation.valid()) {
			this.expression = evaluation.resultText();
			copyValidResult(evaluation.resultText());
		}
	}

	private void copyValidResult(String result) {
		if (result == null || result.isBlank() || this.minecraft == null) {
			return;
		}
		this.minecraft.keyboardHandler.setClipboard(result);
		this.copiedToClipboard = true;
	}

	private void syncBox() {
		if (this.expressionBox != null && !this.expressionBox.getValue().equals(this.expression)) {
			this.expressionBox.setValue(this.expression);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
			evaluate();
			syncBox();
			return true;
		}
		if (CalculatorClient.OPEN_CALCULATOR.matches(event)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);

		graphics.fill(this.panelLeft, this.panelTop, this.panelLeft + this.panelWidth, this.panelTop + this.panelHeight, 0xC0101018);
		graphics.fill(this.panelLeft, this.panelTop, this.panelLeft + this.panelWidth, this.panelTop + 1, 0xFF8A8A8A);
		graphics.centeredText(this.font, this.title, this.width / 2, this.panelTop + 8, 0xFFFFFFFF);

		int resultY = this.panelTop + 44;
		int color = this.lastValid ? 0xFFB8F0B8 : 0xFFFFC0C0;
		if (!this.calculationLine.isEmpty()) {
			graphics.text(this.font, trimToWidth(this.calculationLine), this.panelLeft + 8, resultY, 0xFFFFFFFF, false);
			resultY += 10;
		}
		if (!this.resultLine.isEmpty() && (this.calculationLine.isEmpty() || !this.lastValid)) {
			graphics.text(this.font, trimToWidth(this.resultLine), this.panelLeft + 8, resultY, color, false);
			resultY += 10;
		}
		if (this.copiedToClipboard) {
			graphics.text(this.font, Component.translatable("calculator.screen.copied"), this.panelLeft + 8, resultY, 0xFFB8F0B8, false);
		}

		graphics.centeredText(
				this.font,
				Component.translatable("calculator.screen.hint"),
				this.width / 2,
				this.panelTop + this.panelHeight - 12,
				0xFFA0A0A0
		);
	}

	private String trimToWidth(String text) {
		if (this.font.width(text) <= this.panelWidth - 16) {
			return text;
		}
		String ellipsis = "...";
		int max = this.panelWidth - 16 - this.font.width(ellipsis);
		String trimmed = text;
		while (!trimmed.isEmpty() && this.font.width(trimmed) > max) {
			trimmed = trimmed.substring(1);
		}
		return ellipsis + trimmed;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
