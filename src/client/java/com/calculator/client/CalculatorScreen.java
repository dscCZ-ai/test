package com.calculator.client;

import com.calculator.CalculatorMod;
import com.calculator.math.Evaluation;
import com.calculator.math.MathEvaluator;
import com.calculator.math.SignSymbols;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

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
	private static final Identifier SIGN_GLYPHS = CalculatorMod.id("textures/gui/sign_glyphs.png");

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
	private int lightningX;
	private int rainbowX;
	private int starX;
	private int signY;
	private int signSize;
	private int signWidth;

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
				{"⚡", "🌈", "★", "⌫"},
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
				boolean signGlyph = label.equals(SignSymbols.LIGHTNING) || label.equals(SignSymbols.RAINBOW) || label.equals(SignSymbols.STAR);
				if (label.equals(SignSymbols.LIGHTNING)) {
					this.lightningX = x;
					this.signY = y;
					this.signSize = cellH;
					this.signWidth = w;
				} else if (label.equals(SignSymbols.RAINBOW)) {
					this.rainbowX = x;
				} else if (label.equals(SignSymbols.STAR)) {
					this.starX = x;
				}
				Component buttonText = signGlyph ? Component.empty() : Component.literal(label);
				this.addRenderableWidget(Button.builder(buttonText, button -> onKey(label))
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
			case "⚡", "🌈", "★" -> append(label);
			default -> append(label);
		}
		syncBox();
		if (this.expressionBox != null) {
			this.setFocused(this.expressionBox);
		}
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
			this.expression = deleteLastGlyph(this.expression);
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
		if (CalculatorClient.OPEN_CALCULATOR.matches(event) && !openKeyTypesIntoExpression(event.key())) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		graphics.fill(this.panelLeft, this.panelTop, this.panelLeft + this.panelWidth, this.panelTop + this.panelHeight, 0xC0101018);
		graphics.fill(this.panelLeft, this.panelTop, this.panelLeft + this.panelWidth, this.panelTop + 1, 0xFF8A8A8A);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);

		graphics.centeredText(this.font, this.title, this.width / 2, this.panelTop + 8, 0xFFFFFFFF);
		drawSignGlyph(graphics, this.lightningX, 0);
		drawSignGlyph(graphics, this.rainbowX, 8);
		drawSignGlyph(graphics, this.starX, 16);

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

	private void drawSignGlyph(GuiGraphicsExtractor graphics, int buttonX, int atlasX) {
		int size = Math.max(8, this.signSize - 4);
		int x = buttonX + (this.signWidth - size) / 2;
		int y = this.signY + (this.signSize - size) / 2;
		graphics.blit(GuiPipeline.TEXTURED, SIGN_GLYPHS, x, y, atlasX, 0, size, size, 8, 8, 24, 8);
	}

	private static boolean openKeyTypesIntoExpression(int key) {
		if (key == InputConstants.KEY_C) {
			return false;
		}
		if (key >= InputConstants.KEY_A && key <= InputConstants.KEY_Z) {
			return true;
		}
		if ((key >= InputConstants.KEY_1 && key <= InputConstants.KEY_9) || key == InputConstants.KEY_0) {
			return true;
		}
		if ((key >= InputConstants.KEY_NUMPAD1 && key <= InputConstants.KEY_NUMPAD9) || key == InputConstants.KEY_NUMPAD0) {
			return true;
		}
		return key == InputConstants.KEY_MINUS
				|| key == InputConstants.KEY_EQUALS
				|| key == InputConstants.KEY_PERIOD
				|| key == InputConstants.KEY_SLASH
				|| key == InputConstants.KEY_COMMA
				|| key == InputConstants.KEY_SPACE
				|| key == InputConstants.KEY_ADD
				|| key == InputConstants.KEY_MULTIPLY;
	}

	private static String deleteLastGlyph(String text) {
		int end = text.length();
		while (end > 0) {
			int codePoint = text.codePointBefore(end);
			end -= Character.charCount(codePoint);
			if (codePoint != 0xFE0E && codePoint != 0xFE0F) {
				break;
			}
		}
		return text.substring(0, end);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
