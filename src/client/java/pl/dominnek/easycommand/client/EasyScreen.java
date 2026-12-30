package pl.dominnek.easycommand.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Główne menu moda. */
public class EasyScreen extends Screen {
	private static final String[] TABS = {"Item", "Wygląd", "Cechy", "Enchy", "Staty", "Particle", "Efekty", "Zapis"};
	private static final int ROW = 22;
	private static final int WHITE = 0xFFFFFFFF, GRAY = 0xFFAAAAAA, GREEN = 0xFF55FF55, RED = 0xFFFF5555, YELLOW = 0xFFFFFF55;

	private static ItemSpec spec = new ItemSpec();
	private static int tab;
	private static int page;
	private static String search = "";
	private static String presetName = "";

	private record Label(String text, int x, int y, int color) { }

	private record Entry(String id, String name, ItemStack stack) { }

	private final List<Label> labels = new ArrayList<>();
	private final List<EditBox> textBoxes = new ArrayList<>();
	private final List<Entry> allItems = new ArrayList<>();
	private final List<Entry> shownItems = new ArrayList<>();
	private final List<Button> itemButtons = new ArrayList<>();
	private EditBox lastBox;
	private Button updateButton;
	private ItemStack preview = ItemStack.EMPTY;
	private String status = "";
	private int statusColor = GRAY;

	private int left, top, w, rows;

	public EasyScreen() {
		super(Component.literal("Easy Command"));
	}

	// Pauza zatrzymałaby serwer w singlu i /give nie doszłoby do zamknięcia menu.
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void init() {
		labels.clear();
		textBoxes.clear();
		itemButtons.clear();
		lastBox = null;
		updateButton = null;
		Updater.checkOnce();

		w = Math.min(width - 16, 440);
		left = (width - w) / 2;
		top = 34;
		rows = Math.max(3, (height - 52 - top) / ROW);

		for (int i = 0; i < TABS.length; i++) {
			int index = i;
			int x0 = left + w * i / TABS.length;
			int x1 = left + w * (i + 1) / TABS.length;
			button(TABS[i], x0, 8, x1 - x0 - 1, () -> open(index, 0)).active = i != tab;
		}

		switch (tab) {
			case 0 -> itemTab();
			case 1 -> lookTab();
			case 2 -> traitsTab();
			case 3 -> levelsTab("enchantment.minecraft.", Catalog.ENCHANTS, spec.enchants, "Poziom 1-255, puste = brak");
			case 4 -> statsTab();
			case 5 -> particleTab();
			case 6 -> levelsTab("effect.minecraft.", Catalog.EFFECTS, spec.effects, "Gdy trzymasz/nosisz (singiel)");
			default -> presetsTab();
		}

		int y = height - 24;
		int part = w / 4;
		button("Daj item", left, y, part - 2, this::give);
		button("Kopiuj /give", left + part, y, part - 2, () -> {
			minecraft.keyboardHandler.setClipboard("/" + GiveCommand.build(spec));
			status("Skopiowano", GREEN);
		});
		button("Reset", left + part * 2, y, part - 2, () -> {
			spec = new ItemSpec();
			open(tab, 0);
		});
		button("Zamknij", left + part * 3, y, w - part * 3, this::onClose);
		refreshPreview();
	}

	// ---- zakładki ----

	private void itemTab() {
		if (allItems.isEmpty()) {
			BuiltInRegistries.ITEM.stream().forEach(item -> {
				ItemStack stack = new ItemStack(item);
				if (!stack.isEmpty()) allItems.add(new Entry(BuiltInRegistries.ITEM.getKey(item).toString(), stack.getHoverName().getString(), stack));
			});
		}

		label("Szukaj", left, top);
		box(left + 40, top, w - 40 - 84, search, 50, text -> {
			search = text;
			page = 0;
			fillItems();
		});
		label("Ilość", left + w - 76, top);
		box(left + w - 40, top, 40, "" + spec.count, 4, text -> spec.count = clamp(integer(text, 1), 1, 6400));

		int cols = w / 21;
		int offset = (w - cols * 21) / 2;

		for (int row = 0; row < rows - 2; row++) {
			for (int col = 0; col < cols; col++) {
				int index = itemButtons.size();
				itemButtons.add(button("", left + offset + col * 21, top + ROW + row * 21, 20, () -> {
					int at = page * itemButtons.size() + index;
					if (at < shownItems.size()) spec.item = shownItems.get(at).id();
					refreshPreview();
				}));
			}
		}

		int y = top + (rows - 1) * ROW;
		button("<", left, y, 40, () -> itemPage(-1));
		button(">", left + w - 40, y, 40, () -> itemPage(1));
		fillItems();
	}

	private void itemPage(int step) {
		page = clamp(page + step, 0, pages(shownItems.size(), itemButtons.size()) - 1);
		fillItems();
	}

	private void fillItems() {
		String query = search.toLowerCase(Locale.ROOT).trim();
		shownItems.clear();

		for (Entry entry : allItems) {
			if (entry.name().toLowerCase(Locale.ROOT).contains(query) || entry.id().contains(query.replace(' ', '_'))) shownItems.add(entry);
		}

		for (int i = 0; i < itemButtons.size(); i++) itemButtons.get(i).visible = page * itemButtons.size() + i < shownItems.size();
	}

	private void lookTab() {
		int boxWidth = w / 2 - 44;
		label("Nazwa", left, top);
		textBoxes.add(box(left + 40, top, boxWidth, spec.name, 200, text -> spec.name = text));

		for (int i = 0; i < Math.min(8, rows - 2); i++) {
			int line = i;
			label("Opis " + (i + 1), left, top + (i + 1) * ROW);
			textBoxes.add(box(left + 40, top + (i + 1) * ROW, boxWidth, spec.loreLine(i), 200, text -> spec.setLoreLine(line, text)));
		}

		String codes = ColorText.CODES + "lonmkr";
		int y = top + (rows - 1) * ROW;

		for (int i = 0; i < codes.length(); i++) {
			char code = codes.charAt(i);
			int x0 = left + w * i / codes.length();
			int x1 = left + w * (i + 1) / codes.length();
			MutableComponent text = code == 'r' ? Component.literal("x")
					: component(i < 16 ? "&" + code + "■" : "&" + code + "A");
			add(Button.builder(text, b -> insertCode("&" + code)).bounds(x0, y, x1 - x0, 20).build());
		}
	}

	private void insertCode(String code) {
		EditBox target = lastBox != null ? lastBox : textBoxes.get(0);
		target.setValue(target.getValue() + code);
		setFocused(target);
	}

	private void traitsTab() {
		int half = w / 2;
		toggle(0, "Niezniszczalny", spec.unbreakable, v -> spec.unbreakable = v);
		toggle(1, "Nie płonie w lawie", spec.fireproof, v -> spec.fireproof = v);
		toggle(2, "Działa jak totem", spec.totem, v -> spec.totem = v);
		toggle(3, "Lata jak elytra", spec.glider, v -> spec.glider = v);
		toggle(4, "Ukryj enchanty i staty", spec.hideDetails, v -> spec.hideDetails = v);
		button("Świeci się: " + Catalog.label(Catalog.GLINT, spec.glint), left + half + 2, top + 2 * ROW, half - 2, () -> {
			spec.glint = Catalog.next(Catalog.GLINT, spec.glint);
			open(tab, page);
		});

		int y = top + 3 * ROW;
		button("Rzadkość: " + Catalog.label(Catalog.RARITY, spec.rarity), left, y, half - 2, () -> {
			spec.rarity = Catalog.next(Catalog.RARITY, spec.rarity);
			open(tab, page);
		});
		label("Wytrzymałość", left + half + 4, y);
		box(left + w - 54, y, 54, spec.durability > 0 ? "" + spec.durability : "", 9, text -> spec.durability = Math.max(0, integer(text, 0)));

		label("Wygląda jak (id)", left, y + ROW);
		box(left + 100, y + ROW, w - 100, spec.model, 80, text -> {
			spec.model = text.trim();
			refreshPreview();
		});
		label("Kolor skóry (np. ff8800)", left, y + ROW * 2);
		box(left + w - 70, y + ROW * 2, 70, spec.dye, 6, text -> spec.dye = text);
		updateButton = button("", left, top + (rows - 1) * ROW, w, Updater::click);
	}

	private void toggle(int index, String text, boolean value, Consumer<Boolean> setter) {
		int half = w / 2;
		int x = left + index % 2 * (half + 2);
		button(text + ": " + (value ? "TAK" : "nie"), x, top + index / 2 * ROW, half - 2, () -> {
			setter.accept(!value);
			open(tab, page);
		});
	}

	private void levelsTab(String prefix, List<String> ids, Map<String, Integer> values, String hint) {
		int perPage = (rows - 1) * 2;
		int start = pager(ids.size(), perPage, hint);

		for (int i = start; i < Math.min(ids.size(), start + perPage); i++) {
			String id = ids.get(i);
			Integer value = values.get(id);
			cell(i - start, Component.translatable(prefix + id).getString(), value == null ? "" : "" + value, 3, text -> {
				int level = clamp(integer(text, 0), 0, 255);
				if (level == 0) values.remove(id);
				else values.put(id, level);
			});
		}
	}

	private void statsTab() {
		button("Działa w: " + Catalog.label(Catalog.SLOTS, spec.slot), left, top, w / 2 - 2, () -> {
			spec.slot = Catalog.next(Catalog.SLOTS, spec.slot);
			open(tab, page);
		});
		label("Dodaje do tego, co item ma", left + w / 2 + 4, top);

		int perPage = (rows - 2) * 2;
		int start = pager(Catalog.STATS.size(), perPage, "Może być na minusie");

		for (int i = start; i < Math.min(Catalog.STATS.size(), start + perPage); i++) {
			Catalog.Stat stat = Catalog.STATS.get(i);
			Double value = spec.stats.get(stat.id());
			String shown = value == null ? "" : value == Math.rint(value) ? "" + value.longValue() : "" + value;
			cell(i - start + 2, stat.label(), shown, 6, text -> {
				double number = decimal(text);
				if (number == 0) spec.stats.remove(stat.id());
				else spec.stats.put(stat.id(), number);
			});
		}
	}

	private void particleTab() {
		int third = w / 3;
		button("Kształt: " + Catalog.label(Catalog.STYLES, spec.style), left, top, w / 2 - 2, () -> {
			spec.style = Catalog.next(Catalog.STYLES, spec.style);
			open(tab, page);
		});
		button("Ilość: " + spec.amount, left + w / 2, top, w / 6 - 2, () -> {
			spec.amount = spec.amount % 5 + 1;
			open(tab, page);
		});
		label("Kolor pyłu", left + w * 2 / 3 + 2, top);
		box(left + w - 46, top, 46, spec.color, 6, text -> spec.color = text);

		int perPage = (rows - 2) * 3;
		int start = pager(Catalog.PARTICLES.size(), perPage, "Widzą gracze z tym modem");

		for (int i = start; i < Math.min(Catalog.PARTICLES.size(), start + perPage); i++) {
			Catalog.Option option = Catalog.PARTICLES.get(i);
			int at = i - start;
			button(option.label(), left + at % 3 * third, top + (1 + at / 3) * ROW, third - 2, () -> {
				spec.particle = option.id();
				open(tab, page);
			}).active = !option.id().equals(spec.particle);
		}
	}

	private void presetsTab() {
		label("Nazwa", left, top);
		box(left + 40, top, w - 40 - 74, presetName, 40, text -> presetName = text);
		button("Zapisz", left + w - 70, top, 70, () -> {
			String name = presetName.trim();

			if (name.isEmpty()) {
				status("Wpisz nazwę zapisu", RED);
				return;
			}

			EasyCommandClient.presets.items.put(name, Presets.copy(spec));
			savePresets("Zapisano: " + name);
		});

		List<String> names = new ArrayList<>(EasyCommandClient.presets.items.keySet());
		int perPage = rows - 2;
		int start = pager(names.size(), perPage, "Kliknij, żeby wczytać");

		for (int i = start; i < Math.min(names.size(), start + perPage); i++) {
			String name = names.get(i);
			int y = top + (1 + i - start) * ROW;
			button(name, left, y, w - 54, () -> {
				spec = Presets.copy(EasyCommandClient.presets.items.get(name));
				presetName = name;
				open(tab, page).status("Wczytano: " + name, GREEN);
			});
			button("Usuń", left + w - 50, y, 50, () -> {
				EasyCommandClient.presets.items.remove(name);
				savePresets("Usunięto: " + name);
			});
		}
	}

	private void savePresets(String message) {
		boolean ok = EasyCommandClient.presets.save();
		open(tab, page).status(ok ? message : "Nie udało się zapisać pliku", ok ? GREEN : RED);
	}

	// ---- akcje ----

	private void give() {
		if (minecraft.getConnection() == null) return;
		minecraft.getConnection().sendCommand(GiveCommand.build(spec));
		status("Wysłano (cheaty/OP)", YELLOW);
	}

	/** Otwiera zakładkę od nowa, żeby odświeżyć przyciski. */
	private EasyScreen open(int newTab, int newPage) {
		tab = newTab;
		page = newPage;
		EasyScreen screen = new EasyScreen();
		screen.allItems.addAll(allItems);
		minecraft.gui.setScreen(screen);
		return screen;
	}

	private void status(String text, int color) {
		status = text;
		statusColor = color;
	}

	private void refreshPreview() {
		preview = stack(spec.item);

		if (!spec.model.isEmpty() && GiveCommand.isId(spec.model)) {
			ItemStack model = stack(GiveCommand.fullId(spec.model));
			if (!model.isEmpty()) preview = model;
		}
	}

	private static ItemStack stack(String name) {
		Identifier id = Identifier.tryParse(name);
		if (id == null) return ItemStack.EMPTY;
		Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
		return item == null ? ItemStack.EMPTY : new ItemStack(item);
	}

	// ---- klocki ----

	private Button button(String text, int x, int y, int width, Runnable action) {
		return add(Button.builder(Component.literal(text), b -> action.run()).bounds(x, y, width, 20).build());
	}

	private Button add(Button button) {
		addRenderableWidget(button);
		return button;
	}

	private EditBox box(int x, int y, int width, String value, int max, Consumer<String> onChange) {
		EditBox box = new EditBox(font, x + 1, y + 1, width - 2, 18, Component.empty());
		box.setMaxLength(max);
		box.setValue(value);
		box.setResponder(onChange);
		addRenderableWidget(box);
		return box;
	}

	private void label(String text, int x, int y) {
		labels.add(new Label(text, x, y + 6, WHITE));
	}

	private void cell(int index, String text, String value, int max, Consumer<String> onChange) {
		int half = w / 2;
		int x = left + index % 2 * (half + 2);
		int y = top + index / 2 * ROW;
		label(fit(text, half - 48), x, y);
		box(x + half - 44, y, 42, value, max, onChange);
	}

	/** Dolny pasek ze stronami. Zwraca indeks pierwszego elementu. */
	private int pager(int size, int perPage, String hint) {
		int count = pages(size, perPage);
		page = clamp(page, 0, count - 1);
		int y = top + (rows - 1) * ROW;
		button("<", left, y, 40, () -> open(tab, page - 1)).active = page > 0;
		button(">", left + w - 40, y, 40, () -> open(tab, page + 1)).active = page < count - 1;
		String text = (page + 1) + "/" + count + "  " + hint;
		labels.add(new Label(text, left + (w - font.width(text)) / 2, y + 6, GRAY));
		return page * perPage;
	}

	private static int pages(int size, int perPage) {
		return Math.max(1, (size + perPage - 1) / perPage);
	}

	private String fit(String text, int max) {
		if (font.width(text) <= max) return text;
		while (!text.isEmpty() && font.width(text + "...") > max) text = text.substring(0, text.length() - 1);
		return text + "...";
	}

	private static MutableComponent component(String text) {
		MutableComponent result = Component.literal("");

		for (ColorText.Part p : ColorText.parse(text)) {
			result.append(Component.literal(p.text()).withStyle(style -> {
				if (p.color() >= 0) style = style.withColor(p.color());
				return style.withBold(p.bold()).withItalic(p.italic()).withUnderlined(p.underline())
						.withStrikethrough(p.strike()).withObfuscated(p.magic());
			}));
		}

		return result;
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private static int integer(String text, int fallback) {
		try {
			return Integer.parseInt(text.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	private static double decimal(String text) {
		String clean = text.trim().replace(',', '.');
		return clean.matches("-?\\d+(\\.\\d*)?|-?\\.\\d+") ? Double.parseDouble(clean) : 0;
	}

	// ---- rysowanie ----

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		if (updateButton != null) {
			Updater.State update = Updater.state();
			updateButton.setMessage(Component.literal(Updater.label()));
			updateButton.active = update != Updater.State.CHECKING && update != Updater.State.DOWNLOADING && update != Updater.State.INSTALLED;
		}

		super.extractRenderState(graphics, mouseX, mouseY, delta);

		for (EditBox box : textBoxes) {
			if (box.isFocused()) lastBox = box;
		}

		for (Label label : labels) graphics.text(font, label.text(), label.x(), label.y(), label.color(), true);
		if (tab == 0) drawItems(graphics, mouseX, mouseY);
		if (tab == 1) drawTooltipPreview(graphics);

		int y = height - 47;
		graphics.fill(left, y, left + w, y + 20, 0x90000000);
		graphics.fakeItem(preview, left + 2, y + 2);
		graphics.text(font, title(), left + 24, y + 6, WHITE, true);
		boolean showUpdate = status.isEmpty() && Updater.state() == Updater.State.AVAILABLE;
		String info = showUpdate ? "Jest update! (Cechy)" : status;
		graphics.text(font, info, left + w - 4 - font.width(info), y + 6, showUpdate ? YELLOW : statusColor, true);
	}

	private Component title() {
		if (!spec.name.isBlank()) return component(spec.name);
		ItemStack stack = stack(spec.item);
		return stack.isEmpty() ? Component.literal(spec.item) : stack.getHoverName();
	}

	private void drawItems(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int start = page * itemButtons.size();

		for (int i = 0; i < itemButtons.size() && start + i < shownItems.size(); i++) {
			Button button = itemButtons.get(i);
			Entry entry = shownItems.get(start + i);
			if (entry.id().equals(spec.item)) graphics.fill(button.getX() + 1, button.getY() + 1, button.getX() + 19, button.getY() + 19, 0x8055FF55);
			graphics.fakeItem(entry.stack(), button.getX() + 2, button.getY() + 2);
			if (button.isHovered()) graphics.setTooltipForNextFrame(font, Component.literal(entry.name()), mouseX, mouseY);
		}

		String text = (page + 1) + "/" + pages(shownItems.size(), itemButtons.size());
		graphics.text(font, text, left + (w - font.width(text)) / 2, top + (rows - 1) * ROW + 6, GRAY, true);
	}

	private void drawTooltipPreview(GuiGraphicsExtractor graphics) {
		int x = left + w / 2 + 4;
		int bottom = top + (rows - 1) * ROW - 4;
		graphics.fill(x, top, left + w, bottom, 0xF0100010);
		graphics.enableScissor(x, top, left + w, bottom);
		graphics.text(font, title(), x + 6, top + 6, WHITE, true);

		for (int i = 0; i < spec.lore.size(); i++) {
			graphics.text(font, component(spec.lore.get(i)), x + 6, top + 20 + i * 10, GRAY, true);
		}

		graphics.disableScissor();
	}
}
