package com.calculator.client;

import com.calculator.CalculatorMod;
import com.calculator.display.DisplaySettings;
import com.calculator.math.Evaluation;
import com.calculator.math.MathEvaluator;
import com.calculator.math.SignEquationSolver;
import com.calculator.math.SignSymbols;
import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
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
	private static final int CALC_WIDTH = 196;
	private static final int SETTINGS_WIDTH = 118;
	private static final int SIGN_WIDTH = 176;
	private static final int PANEL_WIDTH = CALC_WIDTH + SETTINGS_WIDTH + SIGN_WIDTH;
	private static final int PANEL_HEIGHT = 268;
	private static final int BUTTON = 20;
	private static final int GAP = 4;
	private static final int EXPRESSION_LIMIT = 1024;
	private static final int SIGN_SLOT = 16;
	private static final int SIGN_OP = 12;
	private static final int SIGN_GAP = 2;
	private static final int SIGN_GLYPH = 10;
	private static final Identifier SIGN_GLYPHS = CalculatorMod.id("textures/gui/sign_glyphs.png");
	private static final List<String> SIGN_CHOICES = List.of(
			SignSymbols.LIGHTNING, SignSymbols.RAINBOW, SignSymbols.STAR,
			SignSymbols.SUN, SignSymbols.CROSS, SignSymbols.MOON,
			SignEquationSolver.UNKNOWN
	);

	private EditBox expressionBox;
	private String expression = "";
	private String resultLine = "";
	private String calculationLine = "";
	private boolean lastValid = true;
	private boolean copiedToClipboard = false;
	private boolean signCopiedToClipboard = false;

	private final String[][] signSymbols = {
			{SignSymbols.LIGHTNING, SignSymbols.LIGHTNING, SignSymbols.LIGHTNING},
			{SignSymbols.RAINBOW, SignSymbols.RAINBOW, SignSymbols.RAINBOW},
			{SignSymbols.LIGHTNING, SignSymbols.RAINBOW, SignEquationSolver.UNKNOWN}
	};
	private final int[][] signOperators = {
			{1, 1},
			{1, 1},
			{1, 1}
	};
	private final String[] signValues = {"45", "31"};
	private final EditBox[] signValueBoxes = new EditBox[2];
	private String signResultLine = "";
	private boolean signValid = true;
	private Button signResultButton;
	private int deleteX;
	private int deleteY;
	private int deleteW;
	private int deleteH;
	private final List<SignSlot> signSlots = new ArrayList<>();
	private final List<OperatorSlot> operatorSlots = new ArrayList<>();

	private int panelLeft;
	private int panelTop;
	private int panelWidth;
	private int panelHeight;
	private int settingsWidth;
	private int calcLeft;
	private int calcWidth;
	private int signLeft;
	private int signPanelWidth;
	private int signSolveY;
	private boolean signValuesStacked;

	public CalculatorScreen() {
		super(Component.translatable("calculator.screen.title"));
	}

	@Override
	protected void init() {
		layoutPanel();
		this.signSlots.clear();
		this.operatorSlots.clear();
		addDisplayControls();

		int boxX = calcLeft + 8;
		int boxY = panelTop + 22;
		int boxW = calcWidth - 16;
		this.expressionBox = new EditBox(this.font, boxX, boxY, boxW, 18, Component.literal("Expression"));
		this.expressionBox.setMaxLength(EXPRESSION_LIMIT);
		this.expressionBox.setValue(this.expression);
		this.expressionBox.setResponder(value -> this.expression = value);
		applyExpressionColors();
		this.addRenderableWidget(this.expressionBox);
		this.setInitialFocus(this.expressionBox);

		String[][] keys = {
				{"C", "(", ")", "÷"},
				{"7", "8", "9", "×"},
				{"4", "5", "6", "-"},
				{"1", "2", "3", "+"},
				{"0", ".", "^", "√"},
				{"⌫", "=", "", ""}
		};

		int gridTop = boxY + 42;
		int gridLeft = calcLeft + 8;
		int cellW = Math.max(10, (calcWidth - 16 - GAP * 3) / 4);
		int hintReserve = 18;
		int keypadGap = GAP;
		int availableKeypad = panelTop + panelHeight - hintReserve - gridTop;
		int cellH = Math.min(BUTTON, (availableKeypad - keypadGap * 5) / 6);
		if (cellH < 10) {
			keypadGap = 1;
			cellH = Math.max(6, (availableKeypad - keypadGap * 5) / 6);
		}

		for (int row = 0; row < keys.length; row++) {
			for (int col = 0; col < keys[row].length; col++) {
				String label = keys[row][col];
				if (label.isEmpty()) {
					continue;
				}
				int x = gridLeft + col * (cellW + GAP);
				int y = gridTop + row * (cellH + keypadGap);
				int w = cellW;
				if (label.equals("=")) {
					w = cellW * 3 + GAP * 2;
				}
				Component buttonText = label.equals("⌫") ? Component.empty() : Component.literal(label);
				int buttonH = cellH;
				int buttonY = y;
				if (label.equals("⌫")) {
					int needed = Math.round(this.font.lineHeight * 2.5f);
					if (needed > buttonH) {
						buttonH = needed;
						buttonY = y - (buttonH - cellH) / 2;
					}
					this.deleteX = x;
					this.deleteY = buttonY;
					this.deleteW = w;
					this.deleteH = buttonH;
				}
				this.addRenderableWidget(Button.builder(buttonText, button -> onKey(label))
						.bounds(x, buttonY, w, buttonH)
						.build());
			}
		}
		addSignPuzzleControls();
		solveSignPuzzle(false);
		applyGuiVisibility();
	}

	private void addDisplayControls() {
		int x = panelLeft + 8;
		int w = settingsWidth - 16;
		int y = panelTop + 22;
		this.addRenderableWidget(new DisplaySlider(x, y, w, 16, SliderKind.BRIGHTNESS, DisplaySettings.brightness()));
		y += 20;
		this.addRenderableWidget(new DisplaySlider(x, y, w, 16, SliderKind.SATURATION, DisplaySettings.saturation()));
		y += 20;
		this.addRenderableWidget(new DisplaySlider(x, y, w, 16, SliderKind.VISIBILITY, visibilityToSlider(DisplaySettings.visibility())));
		y += 20;
		this.addRenderableWidget(new DisplaySlider(x, y, w, 16, SliderKind.CONTRAST, DisplaySettings.contrast()));
		y += 20;
		this.addRenderableWidget(new DisplaySlider(x, y, w, 16, SliderKind.OPACITY, opacityToSlider(DisplaySettings.opacity())));
		y += 20;
		this.addRenderableWidget(new DisplaySlider(x, y, w, 16, SliderKind.HUE, DisplaySettings.hue()));
		y += 22;
		this.addRenderableWidget(CycleButton.builder(
						(Boolean light) -> Component.translatable(light ? "calculator.display.theme.light" : "calculator.display.theme.dark"),
						DisplaySettings.lightTheme()
				)
				.withValues(Boolean.TRUE, Boolean.FALSE)
				.create(x, y, w, 16, Component.translatable("calculator.display.theme"), (button, light) -> {
					DisplaySettings.setLightTheme(light);
					CalculatorClient.saveDisplaySettings();
					applyExpressionColors();
					refocusExpression();
				}));
		y += 20;
		this.addRenderableWidget(Button.builder(Component.translatable("calculator.display.reset"), button -> {
			DisplaySettings.reset();
			CalculatorClient.saveDisplaySettings();
			this.rebuildWidgets();
		}).bounds(x, y, w, 16).build());
	}

	private void addSignPuzzleControls() {
		int x = signLeft + 4;
		int y = panelTop + 22;
		int inner = Math.max(24, signPanelWidth - 8);
		int gap = inner < 68 ? 1 : SIGN_GAP;
		int opW = Math.min(SIGN_OP, Math.max(6, inner / 8));
		int slot = Math.max(4, Math.min(SIGN_SLOT, (inner - opW * 2 - gap * 4) / 3));
		while (slot * 3 + opW * 2 + gap * 4 > inner && (slot > 3 || opW > 4 || gap > 0)) {
			if (gap > 0) {
				gap--;
			} else if (opW > 4) {
				opW--;
			} else {
				slot--;
			}
		}
		int symbolsWidth = slot * 3 + opW * 2 + gap * 4;
		int valueW = Math.max(20, Math.min(40, inner - symbolsWidth - 4));
		this.signValuesStacked = symbolsWidth + 4 + valueW > inner;
		int slotH = panelHeight < 200 ? 14 : 18;
		int valueH = slotH;
		int rowStep = this.signValuesStacked ? slotH + valueH + 4 : slotH + 10;
		int resultReserve = 42;
		int maxRows = Math.max(48, panelTop + panelHeight - 8 - resultReserve - 16 - y);
		if (3 * rowStep > maxRows) {
			rowStep = Math.max(this.signValuesStacked ? 22 : 16, maxRows / 3);
		}
		if (this.signValuesStacked && rowStep < slotH + valueH + 2) {
			slotH = Math.max(10, (rowStep - 2) / 2);
			valueH = slotH;
		}
		for (int line = 0; line < 3; line++) {
			int rowY = y + line * rowStep;
			int cursor = x;
			for (int slotIndex = 0; slotIndex < 3; slotIndex++) {
				final int lineIndex = line;
				final int symbolIndex = slotIndex;
				String current = signSymbols[line][slotIndex];
				this.addRenderableWidget(CycleButton.builder(
								(String symbol) -> texturedLabel(symbol),
								current
						)
						.withValues(SIGN_CHOICES)
						.create(cursor, rowY, slot, slotH, Component.empty(), (button, symbol) -> {
							this.signSymbols[lineIndex][symbolIndex] = symbol;
							solveSignPuzzle(false);
							refocusExpression();
						}));
				this.signSlots.add(new SignSlot(line, slotIndex, cursor, rowY, slot, slotH));
				cursor += slot + gap;
				if (slotIndex < 2) {
					final int operatorIndex = slotIndex;
					int operatorX = cursor;
					this.addRenderableWidget(Button.builder(Component.empty(), button -> {
						this.signOperators[lineIndex][operatorIndex] *= -1;
						solveSignPuzzle(false);
						refocusExpression();
					}).bounds(operatorX, rowY, opW, slotH).build());
					this.operatorSlots.add(new OperatorSlot(line, operatorIndex, operatorX, rowY, opW, slotH));
					cursor += opW + gap;
				}
			}
			if (line < 2) {
				int valueX = this.signValuesStacked ? x : x + symbolsWidth + 4;
				int valueY = this.signValuesStacked ? rowY + slotH + 2 : rowY;
				int boxW = this.signValuesStacked ? Math.min(inner, Math.max(20, symbolsWidth)) : valueW;
				if (valueX + boxW > signLeft + signPanelWidth - 4) {
					boxW = Math.max(16, signLeft + signPanelWidth - 4 - valueX);
				}
				EditBox valueBox = new SignValueBox(this.font, valueX, valueY, boxW, valueH);
				valueBox.setMaxLength(24);
				valueBox.setValue(this.signValues[line]);
				final int lineIndex = line;
				valueBox.setResponder(value -> {
					this.signValues[lineIndex] = value;
					solveSignPuzzle(false);
				});
				valueBox.setBordered(true);
				valueBox.setCentered(true);
				valueBox.setTextColor(signValueInk());
				valueBox.setTextColorUneditable(signValueInk());
				this.signValueBoxes[line] = valueBox;
				this.addRenderableWidget(valueBox);
			}
		}
		this.signSolveY = Math.min(y + 3 * rowStep, panelTop + panelHeight - resultReserve - 16);
		int signButtonW = Math.max(24, Math.min(signPanelWidth - 12, inner));
		this.addRenderableWidget(Button.builder(Component.translatable("calculator.signs.solve"), button -> {
					solveSignPuzzle(true);
					refocusExpression();
				})
				.bounds(x, this.signSolveY, signButtonW, 16)
				.build());
		int resultY = Math.min(this.signSolveY + 20, panelTop + panelHeight - 24);
		this.signResultButton = Button.builder(Component.empty(), button -> {
					if (this.signValid && !this.signResultLine.isEmpty()) {
						copySignResult(this.signResultLine.contains("=")
								? this.signResultLine.substring(this.signResultLine.indexOf('=') + 1).trim()
								: this.signResultLine);
					}
					refocusExpression();
				})
				.bounds(x, resultY, signButtonW, 20)
				.build();
		this.addRenderableWidget(this.signResultButton);
	}

	private void layoutPanel() {
		int availableWidth = Math.max(1, this.width - 8);
		this.panelWidth = Math.min(PANEL_WIDTH, availableWidth);
		this.panelHeight = Math.min(PANEL_HEIGHT, Math.max(160, this.height - 8));
		this.panelLeft = Math.max(0, (this.width - this.panelWidth) / 2);
		this.panelTop = Math.max(0, (this.height - this.panelHeight) / 2);
		this.settingsWidth = Math.max(56, this.panelWidth * SETTINGS_WIDTH / PANEL_WIDTH);
		this.signPanelWidth = Math.max(72, this.panelWidth * SIGN_WIDTH / PANEL_WIDTH);
		if (this.settingsWidth + this.signPanelWidth >= this.panelWidth - 48) {
			this.settingsWidth = Math.max(48, this.panelWidth / 4);
			this.signPanelWidth = Math.max(64, this.panelWidth / 3);
		}
		this.calcLeft = this.panelLeft + this.settingsWidth;
		this.signLeft = this.panelLeft + this.panelWidth - this.signPanelWidth;
		this.calcWidth = Math.max(48, this.signLeft - this.calcLeft);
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
			case "(" -> append("(");
			case ")" -> append(")");
			default -> append(label);
		}
		syncBox();
		refocusExpression();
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
		this.signCopiedToClipboard = false;
		if (evaluation.valid()) {
			this.expression = evaluation.resultText();
			copyValidResult(evaluation.resultText());
		}
	}

	private void solveSignPuzzle(boolean copy) {
		SignEquationSolver.Solution solution = SignEquationSolver.solve(
				signLine(0), signLine(1), signLine(2)
		);
		this.signValid = solution.valid();
		this.signResultLine = solution.message();
		this.signCopiedToClipboard = false;
		if (this.signResultButton != null) {
			this.signResultButton.setMessage(Component.empty());
		}
		if (copy && solution.valid() && !solution.missingValue().isEmpty()) {
			this.copiedToClipboard = false;
			copySignResult(solution.missingValue());
		}
	}

	private SignEquationSolver.Line signLine(int index) {
		String value = index < 2 ? signValues[index] : "";
		return new SignEquationSolver.Line(
				new String[] {signSymbols[index][0], signSymbols[index][1], signSymbols[index][2]},
				new int[] {signOperators[index][0], signOperators[index][1]},
				value
		);
	}

	private void copyValidResult(String result) {
		if (result == null || result.isBlank() || this.minecraft == null) {
			return;
		}
		this.minecraft.keyboardHandler.setClipboard(result);
		this.copiedToClipboard = true;
	}

	private void copySignResult(String result) {
		if (result == null || result.isBlank() || this.minecraft == null) {
			return;
		}
		this.minecraft.keyboardHandler.setClipboard(result);
		this.signCopiedToClipboard = true;
	}

	private void syncBox() {
		if (this.expressionBox != null && !this.expressionBox.getValue().equals(this.expression)) {
			this.expressionBox.setValue(this.expression);
		}
	}

	private void applyExpressionColors() {
		if (this.expressionBox != null) {
			this.expressionBox.setTextColor(DisplaySettings.textColor());
			this.expressionBox.setTextColorUneditable(DisplaySettings.mutedTextColor());
		}
		for (EditBox box : this.signValueBoxes) {
			if (box != null) {
				box.setBordered(true);
				box.setCentered(true);
				box.setTextColor(signValueInk());
				box.setTextColorUneditable(signValueInk());
			}
		}
		applyGuiVisibility();
	}

	private void applyGuiVisibility() {
		float alpha = DisplaySettings.widgetAlpha();
		for (GuiEventListener child : this.children()) {
			if (child instanceof AbstractWidget widget) {
				widget.setAlpha(alpha);
			}
		}
	}

	private void refocusExpression() {
		if (this.expressionBox != null) {
			this.setFocused(this.expressionBox);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
			if (signValueFocused()) {
				solveSignPuzzle(true);
				return true;
			}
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

	private boolean signValueFocused() {
		for (EditBox box : this.signValueBoxes) {
			if (box != null && box.isFocused()) {
				return true;
			}
		}
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		if (this.minecraft != null && this.minecraft.level == null) {
			this.extractPanorama(graphics);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		drawWhiteSignBackgrounds(graphics);
		super.extractRenderState(graphics);
		drawWhiteSignResult(graphics);
		drawSignValueFocus(graphics);

		graphics.centeredText(this.font, Component.translatable("calculator.display.title"), this.panelLeft + this.settingsWidth / 2, this.panelTop + 8, DisplaySettings.titleColor());
		graphics.centeredText(this.font, this.title, this.calcLeft + this.calcWidth / 2, this.panelTop + 8, DisplaySettings.titleColor());
		graphics.centeredText(this.font, Component.translatable("calculator.signs.title"), this.signLeft + this.signPanelWidth / 2, this.panelTop + 8, DisplaySettings.titleColor());
		for (SignSlot slot : this.signSlots) {
			String symbol = this.signSymbols[slot.line][slot.index];
			int atlas = SignSymbols.atlasX(symbol);
			if (atlas >= 0) {
				drawSignGlyph(graphics, slot.x, slot.y, slot.w, slot.h, atlas);
			}
		}
		for (OperatorSlot slot : this.operatorSlots) {
			String label = this.signOperators[slot.line][slot.index] < 0 ? "-" : "+";
			graphics.centeredText(this.font, label, slot.x + slot.w / 2, slot.y + (slot.h - 8) / 2, DisplaySettings.textColor());
		}
		drawDeleteIcon(graphics);

		int resultY = this.panelTop + 44;
		int color = this.lastValid ? DisplaySettings.validColor() : DisplaySettings.invalidColor();
		if (!this.calculationLine.isEmpty()) {
			graphics.text(this.font, trimToWidth(this.calculationLine), this.calcLeft + 8, resultY, DisplaySettings.textColor(), true);
			resultY += 10;
		}
		if (!this.resultLine.isEmpty() && (this.calculationLine.isEmpty() || !this.lastValid)) {
			graphics.text(this.font, trimToWidth(this.resultLine), this.calcLeft + 8, resultY, color, true);
			resultY += 10;
		}
		if (this.copiedToClipboard) {
			graphics.text(this.font, Component.translatable("calculator.screen.copied"), this.calcLeft + 8, resultY, DisplaySettings.validColor(), true);
		}

		if (this.signCopiedToClipboard) {
			int copiedY = Math.min(this.signSolveY + 42, this.panelTop + this.panelHeight - 12);
			graphics.text(this.font, Component.translatable("calculator.screen.copied"), this.signLeft + 6, copiedY, DisplaySettings.validColor(), true);
		}

		graphics.centeredText(
				this.font,
				Component.translatable("calculator.screen.hint"),
				this.calcLeft + this.calcWidth / 2,
				this.panelTop + this.panelHeight - 12,
				DisplaySettings.mutedTextColor()
		);
	}

	private String trimToWidth(String text) {
		return trimTo(text, this.calcWidth - 16);
	}

	private String trimSign(String text) {
		return trimTo(text, this.signPanelWidth - 12);
	}

	private String trimTo(String text, int width) {
		if (this.font.width(text) <= width) {
			return text;
		}
		String ellipsis = "...";
		int max = width - this.font.width(ellipsis);
		String trimmed = text;
		while (!trimmed.isEmpty() && this.font.width(trimmed) > max) {
			trimmed = trimmed.substring(1);
		}
		return ellipsis + trimmed;
	}

	private void drawWhiteSignBackgrounds(GuiGraphicsExtractor graphics) {
		int white = signValueFill();
		int ink = signValueInk();
		for (EditBox box : this.signValueBoxes) {
			if (box == null) {
				continue;
			}
			drawWhiteBox(graphics, box.getX(), box.getY(), box.getWidth(), box.getHeight(), white, ink);
		}
	}

	private void drawWhiteSignResult(GuiGraphicsExtractor graphics) {
		if (this.signResultButton == null) {
			return;
		}
		int white = signValueFill();
		int ink = signValueInk();
		int x = this.signResultButton.getX();
		int y = this.signResultButton.getY();
		int w = this.signResultButton.getWidth();
		int h = this.signResultButton.getHeight();
		drawWhiteBox(graphics, x, y, w, h, white, ink);
		String label = trimTo(this.signResultLine, w - 8);
		graphics.centeredText(this.font, label, x + w / 2, y + (h - 8) / 2, ink);
	}

	private void drawSignValueFocus(GuiGraphicsExtractor graphics) {
		int ink = signValueInk();
		for (EditBox box : this.signValueBoxes) {
			if (box != null && box.isFocused()) {
				drawBoxBorder(graphics, box.getX(), box.getY(), box.getWidth(), box.getHeight(), ink);
			}
		}
	}

	private static void drawWhiteBox(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int white, int ink) {
		graphics.fill(x, y, x + w, y + h, white);
		drawBoxBorder(graphics, x, y, w, h, ink);
	}

	private static void drawBoxBorder(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int ink) {
		graphics.fill(x, y, x + w, y + 1, ink);
		graphics.fill(x, y + h - 1, x + w, y + h, ink);
		graphics.fill(x, y, x + 1, y + h, ink);
		graphics.fill(x + w - 1, y, x + w, y + h, ink);
	}

	private static int signValueFill() {
		int alpha = Math.round(DisplaySettings.widgetAlpha() * 255f);
		return (Math.max(0, Math.min(255, alpha)) << 24) | 0x00FFFFFF;
	}

	private static int signValueInk() {
		int alpha = Math.round(DisplaySettings.widgetAlpha() * 255f);
		return (Math.max(0, Math.min(255, alpha)) << 24) | 0x00111118;
	}

	private void drawDeleteIcon(GuiGraphicsExtractor graphics) {
		if (this.deleteW <= 0 || this.deleteH <= 0) {
			return;
		}
		float glyphW = Math.max(1, this.font.width("⌫"));
		float glyphH = Math.max(1, this.font.lineHeight);
		float fit = Math.min(this.deleteW / (glyphW * 2.5f), this.deleteH / (glyphH * 2.5f));
		float scale = fit >= 1f ? 2.5f : 2.5f * Math.max(0.4f, fit);
		int color = DisplaySettings.textColor();
		int alpha = Math.round(DisplaySettings.widgetAlpha() * 255f);
		color = (Math.max(0, Math.min(255, alpha)) << 24) | (color & 0x00FFFFFF);
		graphics.enableScissor(this.deleteX, this.deleteY, this.deleteX + this.deleteW, this.deleteY + this.deleteH);
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.deleteX + this.deleteW / 2f, this.deleteY + this.deleteH / 2f);
		graphics.pose().scale(scale);
		graphics.centeredText(this.font, "⌫", 0, -this.font.lineHeight / 2, color);
		graphics.pose().popMatrix();
		graphics.disableScissor();
	}

	private void drawSignGlyph(GuiGraphicsExtractor graphics, int buttonX, int buttonY, int buttonW, int buttonH, int atlasX) {
		int size = Math.max(6, Math.min(SIGN_GLYPH, Math.min(buttonW, buttonH) - 2));
		int x = buttonX + (buttonW - size) / 2;
		int y = buttonY + (buttonH - size) / 2;
		graphics.blit(
				GuiPipeline.TEXTURED,
				SIGN_GLYPHS,
				x,
				y,
				atlasX,
				0,
				size,
				size,
				SignSymbols.ATLAS_TILE,
				SignSymbols.ATLAS_TILE,
				SignSymbols.ATLAS_WIDTH,
				SignSymbols.ATLAS_HEIGHT,
				DisplaySettings.glyphColor()
		);
	}

	private static Component texturedLabel(String symbol) {
		return SignSymbols.atlasX(symbol) >= 0 ? Component.empty() : Component.literal(symbol);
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

	private static float opacityToSlider(float opacity) {
		return (opacity - 0.35f) / 0.65f;
	}

	private static float sliderToOpacity(double slider) {
		return 0.35f + (float) slider * 0.65f;
	}

	private static float visibilityToSlider(float visibility) {
		return (visibility - DisplaySettings.MIN_VISIBILITY) / (1f - DisplaySettings.MIN_VISIBILITY);
	}

	private static float sliderToVisibility(double slider) {
		return DisplaySettings.MIN_VISIBILITY + (float) slider * (1f - DisplaySettings.MIN_VISIBILITY);
	}

	@Override
	public void onClose() {
		CalculatorClient.saveDisplaySettings();
		super.onClose();
	}

	@Override
	public void removed() {
		CalculatorClient.saveDisplaySettings();
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static final class SignValueBox extends EditBox {
		private static final Field BORDERED = borderedField();

		private SignValueBox(net.minecraft.client.gui.Font font, int x, int y, int width, int height) {
			super(font, x, y, width, height, Component.literal("Value"));
		}

		@Override
		public void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
			if (BORDERED == null) {
				super.extractWidgetRenderState(graphics);
				return;
			}
			try {
				BORDERED.setBoolean(this, false);
				super.extractWidgetRenderState(graphics);
			} catch (IllegalAccessException e) {
				super.extractWidgetRenderState(graphics);
			} finally {
				try {
					BORDERED.setBoolean(this, true);
				} catch (IllegalAccessException ignored) {
					this.setBordered(true);
				}
			}
		}

		private static Field borderedField() {
			try {
				Field field = EditBox.class.getDeclaredField("bordered");
				field.setAccessible(true);
				return field;
			} catch (ReflectiveOperationException e) {
				return null;
			}
		}
	}

	private record SignSlot(int line, int index, int x, int y, int w, int h) {
	}

	private record OperatorSlot(int line, int index, int x, int y, int w, int h) {
	}

	private enum SliderKind {
		BRIGHTNESS("calculator.display.brightness"),
		SATURATION("calculator.display.saturation"),
		VISIBILITY("calculator.display.visibility"),
		CONTRAST("calculator.display.contrast"),
		OPACITY("calculator.display.opacity"),
		HUE("calculator.display.hue");

		private final String key;

		SliderKind(String key) {
			this.key = key;
		}
	}

	private final class DisplaySlider extends AbstractSliderButton {
		private final SliderKind kind;

		private DisplaySlider(int x, int y, int width, int height, SliderKind kind, double value) {
			super(x, y, width, height, Component.empty(), value);
			this.kind = kind;
			this.updateMessage();
		}

		@Override
		protected void updateMessage() {
			int percent = switch (this.kind) {
				case OPACITY -> (int) Math.round(sliderToOpacity(this.value) * 100.0);
				case VISIBILITY -> (int) Math.round(sliderToVisibility(this.value) * 100.0);
				default -> (int) Math.round(this.value * 100.0);
			};
			this.setMessage(Component.translatable(this.kind.key, percent));
		}

		@Override
		protected void applyValue() {
			switch (this.kind) {
				case BRIGHTNESS -> DisplaySettings.setBrightness((float) this.value);
				case SATURATION -> DisplaySettings.setSaturation((float) this.value);
				case VISIBILITY -> DisplaySettings.setVisibility(sliderToVisibility(this.value));
				case CONTRAST -> DisplaySettings.setContrast((float) this.value);
				case OPACITY -> DisplaySettings.setOpacity(sliderToOpacity(this.value));
				case HUE -> DisplaySettings.setHue((float) this.value);
			}
			CalculatorClient.saveDisplaySettings();
			applyExpressionColors();
		}

		@Override
		public void onRelease(net.minecraft.client.input.MouseButtonEvent event) {
			super.onRelease(event);
			CalculatorClient.saveDisplaySettings();
			refocusExpression();
		}
	}
}
