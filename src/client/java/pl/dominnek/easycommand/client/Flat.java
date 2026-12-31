package pl.dominnek.easycommand.client;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Płaski przycisk w stylu menu. Tekst i zaznaczenie odświeżają się same. */
public class Flat extends AbstractWidget {
	public enum Kind { NORMAL, SIDE, PRIMARY, SWITCH, SWATCH }

	static final int ACCENT = 0xFFFFB02E, TEXT = 0xFFE8EAF0, DIM = 0xFF7D8496;

	private final Font font;
	private final Kind kind;
	private final Supplier<Component> text;
	private final BooleanSupplier on;
	private final Runnable action;
	/** Ikona po lewej (SIDE) albo na środku (reszta). */
	public ItemStack icon = ItemStack.EMPTY;

	public Flat(Font font, Kind kind, int x, int y, int width, int height, Supplier<Component> text, BooleanSupplier on, Runnable action) {
		super(x, y, width, height, text.get());
		this.font = font;
		this.kind = kind;
		this.text = text;
		this.on = on;
		this.action = action;
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		action.run();
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		int x = getX(), y = getY(), w = getWidth(), h = getHeight();
		boolean selected = on.getAsBoolean();
		boolean hover = active && isHovered();
		int color = !active ? DIM : selected && kind != Kind.SWITCH ? ACCENT : TEXT;
		int middle = y + (h - 8) / 2;

		switch (kind) {
			case SIDE -> {
				if (selected || hover) graphics.fill(x, y, x + w, y + h, selected ? 0xFF2B3142 : 0xFF1E2330);
				if (selected) graphics.fill(x, y, x + 2, y + h, ACCENT);
				label(graphics, x + 6, middle, w - 8, color, false);
				return;
			}
			case PRIMARY -> {
				rounded(graphics, x, y, w, h, hover ? 0xFFFFC55E : ACCENT);
				label(graphics, x, middle, w, 0xFF20180A, true);
				return;
			}
			default -> {
				if (selected && kind == Kind.NORMAL) rounded(graphics, x - 1, y - 1, w + 2, h + 2, ACCENT);
				rounded(graphics, x, y, w, h, !active ? 0xFF1B1F29 : hover ? 0xFF3C4459 : 0xFF2A3040);
			}
		}

		if (kind == Kind.SWITCH) {
			label(graphics, x + 5, middle, w - 32, color, false);
			int left = x + w - 23, top = y + (h - 10) / 2;
			rounded(graphics, left, top, 19, 10, selected ? 0xFF3FBF6B : 0xFF4A5062);
			rounded(graphics, selected ? left + 10 : left + 1, top + 1, 8, 8, 0xFFFFFFFF);
		} else if (!icon.isEmpty()) {
			graphics.fakeItem(icon, x + (w - 16) / 2, y + (h - 16) / 2);
		} else {
			label(graphics, x, middle, w, color, true);
		}
	}

	private void label(GuiGraphicsExtractor graphics, int x, int y, int space, int color, boolean center) {
		Component full = text.get();
		int width = font.width(full);

		if (width > space - 2 && kind != Kind.SWATCH) {
			full = Component.literal(fit(font, full.getString(), space - 2));
			width = font.width(full);
		}

		graphics.text(font, full, center ? x + (space - width) / 2 : x, y, color, kind != Kind.PRIMARY);
	}

	static String fit(Font font, String text, int max) {
		if (font.width(text) <= max) return text;
		while (!text.isEmpty() && font.width(text + "..") > max) text = text.substring(0, text.length() - 1);
		return text + "..";
	}

	static void rounded(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
		graphics.fill(x + 1, y, x + w - 1, y + 1, color);
		graphics.fill(x, y + 1, x + w, y + h - 1, color);
		graphics.fill(x + 1, y + h - 1, x + w - 1, y + h, color);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		// Menu nie ma narracji.
	}
}
