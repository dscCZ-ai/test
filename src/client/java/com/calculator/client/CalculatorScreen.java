package com.calculator.client;

import com.calculator.CalculatorMod;
import com.calculator.display.DisplaySettings;
import com.calculator.math.Evaluation;
import com.calculator.math.MathEvaluator;
import com.calculator.math.SignSymbols;
import com.mojang.blaze3d.platform.InputConstants;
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
	private static final int PANEL_WIDTH = CALC_WIDTH + SETTINGS_WIDTH;
	private static final int PANEL_HEIGHT = 252;
	private static final int BUTTON = 20;
	private static final int GAP = 4;
	private static final int EXPRESSION_LIMIT = 1024;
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
	private int settingsWidth;
	private int calcLeft;
	private int calcWidth;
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
				{"=", "", "", ""}
		};

		int gridTop = boxY + 42;
		int gridLeft = calcLeft + 8;
		int cellW = (calcWidth - 16 - GAP * 3) / 4;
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

	private void layoutPanel() {
		this.panelWidth = Math.min(PANEL_WIDTH, Math.max(260, this.width - 16));
		this.panelHeight = Math.min(PANEL_HEIGHT, Math.max(180, this.height - 16));
		this.panelLeft = (this.width - this.panelWidth) / 2;
		this.panelTop = (this.height - this.panelHeight) / 2;
		this.settingsWidth = Math.min(SETTINGS_WIDTH, Math.max(100, this.panelWidth / 3));
		this.calcLeft = this.panelLeft + this.settingsWidth;
		this.calcWidth = this.panelWidth - this.settingsWidth;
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

	private void applyExpressionColors() {
		if (this.expressionBox != null) {
			this.expressionBox.setTextColor(DisplaySettings.textColor());
			this.expressionBox.setTextColorUneditable(DisplaySettings.mutedTextColor());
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
		graphics.fill(this.panelLeft, this.panelTop, this.panelLeft + this.panelWidth, this.panelTop + this.panelHeight, DisplaySettings.panelColor());
		graphics.fill(this.panelLeft, this.panelTop, this.panelLeft + this.settingsWidth, this.panelTop + this.panelHeight, DisplaySettings.settingsPanelColor());
		graphics.fill(this.panelLeft, this.panelTop, this.panelLeft + this.panelWidth, this.panelTop + 1, DisplaySettings.borderColor());
		graphics.fill(this.calcLeft, this.panelTop + 4, this.calcLeft + 1, this.panelTop + this.panelHeight - 4, DisplaySettings.dividerColor());
		int previewX = this.panelLeft + 8;
		int previewY = this.panelTop + this.panelHeight - 28;
		graphics.fill(previewX, previewY, previewX + this.settingsWidth - 16, previewY + 12, DisplaySettings.previewColor());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);

		graphics.centeredText(this.font, Component.translatable("calculator.display.title"), this.panelLeft + this.settingsWidth / 2, this.panelTop + 8, DisplaySettings.titleColor());
		graphics.centeredText(this.font, this.title, this.calcLeft + this.calcWidth / 2, this.panelTop + 8, DisplaySettings.titleColor());
		drawSignGlyph(graphics, this.lightningX, 0);
		drawSignGlyph(graphics, this.rainbowX, 8);
		drawSignGlyph(graphics, this.starX, 16);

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

		graphics.centeredText(
				this.font,
				Component.translatable("calculator.screen.hint"),
				this.calcLeft + this.calcWidth / 2,
				this.panelTop + this.panelHeight - 12,
				DisplaySettings.mutedTextColor()
		);
	}

	private String trimToWidth(String text) {
		if (this.font.width(text) <= this.calcWidth - 16) {
			return text;
		}
		String ellipsis = "...";
		int max = this.calcWidth - 16 - this.font.width(ellipsis);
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
