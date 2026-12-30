package com.calculator.client;

import com.calculator.CalculatorMod;
import com.calculator.display.DisplaySettings;
import com.calculator.math.Evaluation;
import com.calculator.math.MathEvaluator;
import com.calculator.math.SignEquationSolver;
import com.calculator.math.SignSymbols;
import com.mojang.blaze3d.platform.InputConstants;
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
			{SignSymbols.LIGHTNING, SignSymbols.RAINBOW, SignSymbols.STAR}
	};
	private final int[][] signOperators = {
			{1, 1},
			{1, 1},
			{1, 1}
	};
	private final String[] signValues = {"45", "31", "74"};
	private final EditBox[] signValueBoxes = new EditBox[3];
	private String signResultLine = "";
	private boolean signValid = true;
	private final List<GlyphBlit> glyphBlits = new ArrayList<>();

	private int panelLeft;
	private int panelTop;
	private int panelWidth;
	private int panelHeight;
	private int settingsWidth;
	private int calcLeft;
	private int calcWidth;
	private int signLeft;
	private int signPanelWidth;
	private final List<GlyphBlit> keypadGlyphs = new ArrayList<>();

	public CalculatorScreen() {
		super(Component.translatable("calculator.screen.title"));
	}

	@Override
	protected void init() {
		layoutPanel();
		this.glyphBlits.clear();
		this.keypadGlyphs.clear();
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
				{"⚡", "🌈", "★", "⌫"},
				{"☀", "✖", "☾", ""},
				{"=", "", "", ""}
		};

		int gridTop = boxY + 42;
		int gridLeft = calcLeft + 8;
		int cellW = Math.max(10, (calcWidth - 16 - GAP * 3) / 4);
		int hintReserve = 18;
		int cellH = Math.max(12, Math.min(BUTTON, (panelTop + panelHeight - hintReserve - gridTop - GAP * 7) / 8));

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
				int atlas = SignSymbols.atlasX(label);
				boolean signGlyph = atlas >= 0;
				if (signGlyph) {
					this.keypadGlyphs.add(new GlyphBlit(x, y, w, cellH, atlas));
				}
				Component buttonText = signGlyph ? Component.empty() : Component.literal(label);
				this.addRenderableWidget(Button.builder(buttonText, button -> onKey(label))
						.bounds(x, y, w, cellH)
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
					applyExpressionColors();
					refocusExpression();
				}));
		y += 20;
		this.addRenderableWidget(Button.builder(Component.translatable("calculator.display.reset"), button -> {
			DisplaySettings.reset();
			this.rebuildWidgets();
		}).bounds(x, y, w, 16).build());
	}

	private void addSignPuzzleControls() {
		int x = signLeft + 4;
		int y = panelTop + 22;
		int inner = Math.max(40, signPanelWidth - 8);
		int slot = Math.max(10, Math.min(18, (inner - 28) / 5));
		int opW = Math.max(10, Math.min(14, slot - 2));
		int valueW = Math.max(16, inner - slot * 3 - opW * 2 - 8);
		for (int line = 0; line < 3; line++) {
			int rowY = y + line * 28;
			int cursor = x;
			for (int slotIndex = 0; slotIndex < 3; slotIndex++) {
				final int lineIndex = line;
				final int symbolIndex = slotIndex;
				String current = signSymbols[line][slotIndex];
				boolean textured = SignSymbols.atlasX(current) >= 0;
				this.addRenderableWidget(CycleButton.builder(
								(String symbol) -> texturedLabel(symbol),
								current
						)
						.withValues(SIGN_CHOICES)
						.create(cursor, rowY, slot, 18, Component.empty(), (button, symbol) -> {
							this.signSymbols[lineIndex][symbolIndex] = symbol;
							solveSignPuzzle(false);
							this.rebuildWidgets();
						}));
				if (textured) {
					this.glyphBlits.add(new GlyphBlit(cursor, rowY, slot, 18, SignSymbols.atlasX(current)));
				}
				cursor += slot + 2;
				if (slotIndex < 2) {
					final int operatorIndex = slotIndex;
					int operator = signOperators[line][operatorIndex];
					this.addRenderableWidget(CycleButton.builder(
									(Integer value) -> Component.literal(value < 0 ? "-" : "+"),
									operator
							)
							.withValues(1, -1)
							.create(cursor, rowY, opW, 18, Component.empty(), (button, value) -> {
								this.signOperators[lineIndex][operatorIndex] = value;
								solveSignPuzzle(false);
							}));
					cursor += opW + 2;
				}
			}
			EditBox valueBox = new EditBox(this.font, Math.min(cursor + 4, signLeft + signPanelWidth - valueW - 4), rowY, valueW, 18, Component.literal("Value"));
			valueBox.setMaxLength(24);
			valueBox.setValue(this.signValues[line]);
			final int lineIndex = line;
			valueBox.setResponder(value -> {
				this.signValues[lineIndex] = value;
				solveSignPuzzle(false);
			});
			valueBox.setTextColor(DisplaySettings.textColor());
			this.signValueBoxes[line] = valueBox;
			this.addRenderableWidget(valueBox);
		}
		this.addRenderableWidget(Button.builder(Component.translatable("calculator.signs.solve"), button -> solveSignPuzzle(true))
				.bounds(x, y + 88, signPanelWidth - 12, 16)
				.build());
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
			case "⚡", "🌈", "★", "☀", "✖", "☾" -> append(label);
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
		if (copy && solution.valid() && !solution.missingValue().isEmpty()) {
			this.copiedToClipboard = false;
			copySignResult(solution.missingValue());
		}
	}

	private SignEquationSolver.Line signLine(int index) {
		return new SignEquationSolver.Line(
				new String[] {signSymbols[index][0], signSymbols[index][1], signSymbols[index][2]},
				new int[] {signOperators[index][0], signOperators[index][1]},
				signValues[index]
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
				box.setTextColor(DisplaySettings.textColor());
			}
		}
		applyGuiVisibility();
	}

	private void applyGuiVisibility() {
		float visibility = DisplaySettings.visibility();
		for (GuiEventListener child : this.children()) {
			if (child instanceof AbstractWidget widget) {
				widget.setAlpha(visibility);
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
		super.extractBackground(graphics);
		graphics.fill(this.panelLeft, this.panelTop, this.panelLeft + this.panelWidth, this.panelTop + this.panelHeight, DisplaySettings.panelColor());
		graphics.fill(this.panelLeft, this.panelTop, this.panelLeft + this.settingsWidth, this.panelTop + this.panelHeight, DisplaySettings.settingsPanelColor());
		graphics.fill(this.signLeft, this.panelTop, this.panelLeft + this.panelWidth, this.panelTop + this.panelHeight, DisplaySettings.settingsPanelColor());
		graphics.fill(this.panelLeft, this.panelTop, this.panelLeft + this.panelWidth, this.panelTop + 1, DisplaySettings.borderColor());
		graphics.fill(this.calcLeft, this.panelTop + 4, this.calcLeft + 1, this.panelTop + this.panelHeight - 4, DisplaySettings.dividerColor());
		graphics.fill(this.signLeft, this.panelTop + 4, this.signLeft + 1, this.panelTop + this.panelHeight - 4, DisplaySettings.dividerColor());
		int previewX = this.panelLeft + 8;
		int previewY = this.panelTop + this.panelHeight - 28;
		graphics.fill(previewX, previewY, previewX + this.settingsWidth - 16, previewY + 12, DisplaySettings.previewColor());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);

		graphics.centeredText(this.font, Component.translatable("calculator.display.title"), this.panelLeft + this.settingsWidth / 2, this.panelTop + 8, DisplaySettings.titleColor());
		graphics.centeredText(this.font, this.title, this.calcLeft + this.calcWidth / 2, this.panelTop + 8, DisplaySettings.titleColor());
		graphics.centeredText(this.font, Component.translatable("calculator.signs.title"), this.signLeft + this.signPanelWidth / 2, this.panelTop + 8, DisplaySettings.titleColor());
		for (GlyphBlit blit : this.keypadGlyphs) {
			drawSignGlyph(graphics, blit.x, blit.y, blit.w, blit.h, blit.atlasX);
		}
		for (GlyphBlit blit : this.glyphBlits) {
			drawSignGlyph(graphics, blit.x, blit.y, blit.w, blit.h, blit.atlasX);
		}

		int resultY = this.panelTop + 44;
		int color = this.lastValid ? DisplaySettings.validColor() : DisplaySettings.invalidColor();
		if (!this.calculationLine.isEmpty()) {
			graphics.text(this.font, trimToWidth(this.calculationLine), this.calcLeft + 8, resultY, DisplaySettings.textColor(), false);
			resultY += 10;
		}
		if (!this.resultLine.isEmpty() && (this.calculationLine.isEmpty() || !this.lastValid)) {
			graphics.text(this.font, trimToWidth(this.resultLine), this.calcLeft + 8, resultY, color, false);
			resultY += 10;
		}
		if (this.copiedToClipboard) {
			graphics.text(this.font, Component.translatable("calculator.screen.copied"), this.calcLeft + 8, resultY, DisplaySettings.validColor(), false);
		}

		int signResultY = this.panelTop + 132;
		int signColor = this.signValid ? DisplaySettings.validColor() : DisplaySettings.invalidColor();
		if (!this.signResultLine.isEmpty()) {
			graphics.text(this.font, trimSign(this.signResultLine), this.signLeft + 6, signResultY, signColor, false);
			signResultY += 10;
		}
		if (this.signCopiedToClipboard) {
			graphics.text(this.font, Component.translatable("calculator.screen.copied"), this.signLeft + 6, signResultY, DisplaySettings.validColor(), false);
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

	private void drawSignGlyph(GuiGraphicsExtractor graphics, int buttonX, int buttonY, int buttonW, int buttonH, int atlasX) {
		int size = Math.max(8, Math.min(buttonW, buttonH) - 4);
		int x = buttonX + (buttonW - size) / 2;
		int y = buttonY + (buttonH - size) / 2;
		graphics.blit(GuiPipeline.TEXTURED, SIGN_GLYPHS, x, y, atlasX, 0, size, size, 16, 16, 96, 16, DisplaySettings.glyphColor());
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
	public boolean isPauseScreen() {
		return false;
	}

	private record GlyphBlit(int x, int y, int w, int h, int atlasX) {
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
			applyExpressionColors();
		}

		@Override
		public void onRelease(net.minecraft.client.input.MouseButtonEvent event) {
			super.onRelease(event);
			refocusExpression();
		}
	}
}
