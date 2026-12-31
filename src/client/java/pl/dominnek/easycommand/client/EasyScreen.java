package pl.dominnek.easycommand.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import pl.dominnek.easycommand.client.Flat.Kind;
import pl.dominnek.easycommand.spec.Catalog;
import pl.dominnek.easycommand.spec.ColorText;
import pl.dominnek.easycommand.spec.CommandTemplates;
import pl.dominnek.easycommand.spec.GiveCommand;
import pl.dominnek.easycommand.spec.ItemSpec;
import pl.dominnek.easycommand.spec.Presets;

/** Główne menu moda. */
public class EasyScreen extends Screen {
	private enum Tab {
		ITEM("Item"), LOOK("Wygląd"), TRAITS("Cechy"), ENCHANTS("Enchanty"), STATS("Staty"), PARTICLES("Particle"),
		EFFECTS("Efekty"), POWERS("Moce"), ZONE("Strefa"), PRESETS("Zapisane"), COMMANDS("Komendy"), BLOCK("Cmd block"), UPDATE("Update");

		final String label;

		Tab(String label) {
			this.label = label;
		}
	}

	private enum Trigger { HELD, HIT, USE, ZONE }

	private static final int ROW = 20, BOX = 18, HEADER = 18, FOOTER = 26;
	private static final int GREEN = 0xFF6BE38F, RED = 0xFFFF6B6B;

	private static ItemSpec spec = new ItemSpec();
	private static Tab tab = Tab.ITEM;
	private static Trigger trigger = Trigger.HELD;
	private static int page;
	private static String search = "";
	private static String presetName = "";
	private static CommandTemplates.Template template;
	private static int commandGroup;
	private static final Map<String, List<String>> VALUES = new HashMap<>();
	private static String blockCommand = "";
	private static String blockType = "command_block";
	private static boolean blockAlways, blockConditional;

	private record Label(Supplier<Component> text, int x, int y, int color) { }

	private record Entry(String id, String name, ItemStack stack) { }

	private final List<Label> labels = new ArrayList<>();
	private final List<EditBox> textBoxes = new ArrayList<>();
	private final List<Entry> allItems = new ArrayList<>();
	private final List<Entry> shownItems = new ArrayList<>();
	private final List<Flat> itemButtons = new ArrayList<>();
	private EditBox lastBox;
	private ItemStack preview = ItemStack.EMPTY;
	private String status = "";
	private int statusColor = Flat.DIM;
	private int pageCount = 1;

	/** Okno: px, py, pw, ph. Treść zakładki: left, top, w, rows. */
	private int px, py, pw, ph, side, left, top, w, rows;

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
		pageCount = 1;
		Updater.checkOnce();

		pw = Math.min(width - 8, 480);
		ph = Math.min(height - 8, 280);
		px = (width - pw) / 2;
		py = (height - ph) / 2;
		side = 68;
		left = px + side + 8;
		w = pw - side - 16;
		top = py + HEADER + 6;
		rows = (ph - HEADER - FOOTER - 8) / ROW;

		sidebar();

		switch (tab) {
			case ITEM -> itemTab();
			case LOOK -> lookTab();
			case TRAITS -> traitsTab();
			case ENCHANTS -> enchantTab();
			case STATS -> statsTab();
			case PARTICLES -> particleTab();
			case EFFECTS -> effectTab();
			case POWERS -> powerTab();
			case ZONE -> zoneTab();
			case PRESETS -> presetTab();
			case COMMANDS -> commandTab();
			case BLOCK -> blockTab();
			case UPDATE -> updateTab();
		}

		int y = py + ph - FOOTER + 4;
		int end = px + pw - 6;
		flat(Kind.PRIMARY, "Daj item", end - 62, y, 62, this::give);
		flat(Kind.NORMAL, "Kopiuj", end - 110, y, 44, () -> copy(giveOne("@s")));
		flat(Kind.NORMAL, "Reset", end - 154, y, 40, () -> {
			spec = new ItemSpec();
			open(tab, 0);
		});
		flat(Kind.NORMAL, "X", px + pw - 16, py + 3, 12, this::onClose);
		refreshPreview();
	}

	private void sidebar() {
		Tab[] tabs = Tab.values();
		int space = ph - HEADER - FOOTER - 4;

		for (int i = 0; i < tabs.length; i++) {
			Tab target = tabs[i];
			int y0 = py + HEADER + 2 + space * i / tabs.length;
			int y1 = py + HEADER + 2 + space * (i + 1) / tabs.length;
			addRenderableWidget(new Flat(font, Kind.SIDE, px + 1, y0, side - 1, y1 - y0 - 1, () -> {
				boolean news = target == Tab.UPDATE && Updater.state() == Updater.State.AVAILABLE;
				return Component.literal(news ? "Update!" : target.label);
			}, () -> tab == target, () -> {
				template = null;
				open(target, 0);
			}));
		}
	}

	// ---- item ----

	private void itemTab() {
		if (allItems.isEmpty()) {
			BuiltInRegistries.ITEM.stream().forEach(item -> {
				ItemStack stack = new ItemStack(item);
				if (!stack.isEmpty()) allItems.add(new Entry(BuiltInRegistries.ITEM.getKey(item).toString(), stack.getHoverName().getString(), stack));
			});
		}

		label("Szukaj", left, top);
		box(left + 38, top, w - 38 - 72, search, 50, text -> {
			search = text;
			page = 0;
			fillItems();
		});
		label("Ilość", left + w - 66, top);
		box(left + w - 36, top, 36, "" + spec.count, 4, text -> spec.count = clamp(integer(text, 1), 1, 6400));

		int cols = w / 20;
		int offset = (w - cols * 20) / 2;

		for (int row = 0; row < rows - 2; row++) {
			for (int col = 0; col < cols; col++) {
				int index = itemButtons.size();
				Flat button = new Flat(font, Kind.NORMAL, left + offset + col * 20 + 1, top + (row + 1) * ROW + 1, 18, 18, () -> Component.literal(""), () -> {
					Entry entry = shown(index);
					return entry != null && entry.id().equals(spec.item);
				}, () -> {
					Entry entry = shown(index);
					if (entry == null) return;
					spec.item = entry.id();
					spec.where = null; // nowy item, nowe domyślne miejsce działania
					refreshPreview();
				});
				addRenderableWidget(button);
				itemButtons.add(button);
			}
		}

		pager(() -> (page + 1) + "/" + pageCount);
		fillItems();
	}

	private Entry shown(int index) {
		int at = page * itemButtons.size() + index;
		return at < shownItems.size() ? shownItems.get(at) : null;
	}

	private void fillItems() {
		String query = search.toLowerCase(Locale.ROOT).trim();
		shownItems.clear();

		for (Entry entry : allItems) {
			if (entry.name().toLowerCase(Locale.ROOT).contains(query) || entry.id().contains(query.replace(' ', '_'))) shownItems.add(entry);
		}

		pageCount = pages(shownItems.size(), itemButtons.size());
		page = clamp(page, 0, pageCount - 1);

		for (int i = 0; i < itemButtons.size(); i++) {
			Entry entry = shown(i);
			itemButtons.get(i).visible = entry != null;
			itemButtons.get(i).icon = entry == null ? ItemStack.EMPTY : entry.stack();
		}
	}

	// ---- wygląd ----

	private void lookTab() {
		int boxWidth = w / 2 - 38;
		label("Nazwa", left, top);
		textBoxes.add(box(left + 38, top, boxWidth, spec.name, 200, text -> spec.name = text));

		for (int i = 0; i < Math.min(10, rows - 2); i++) {
			int line = i;
			label("Opis " + (i + 1), left, top + (i + 1) * ROW);
			textBoxes.add(box(left + 38, top + (i + 1) * ROW, boxWidth, spec.loreLine(i), 200, text -> spec.setLoreLine(line, text)));
		}

		String codes = ColorText.CODES + "lonmkr";

		for (int i = 0; i < codes.length(); i++) {
			char code = codes.charAt(i);
			int x0 = left + w * i / codes.length();
			int x1 = left + w * (i + 1) / codes.length();
			Component text = code == 'r' ? Component.literal("x") : component(i < 16 ? "&" + code + "■" : "&" + code + "A");
			addRenderableWidget(new Flat(font, Kind.SWATCH, x0, lastRow(), x1 - x0 - 1, BOX, () -> text, () -> false, () -> {
				EditBox target = lastBox != null ? lastBox : textBoxes.get(0);
				target.setValue(target.getValue() + "&" + code);
				setFocused(target);
			}));
		}
	}

	// ---- cechy ----

	private void traitsTab() {
		toggle(0, "Niezniszczalny", () -> spec.unbreakable, () -> spec.unbreakable = !spec.unbreakable);
		toggle(1, "Nieskończony", () -> spec.infinite, () -> spec.infinite = !spec.infinite);
		toggle(2, "Działa jak totem", () -> spec.totem, () -> spec.totem = !spec.totem);
		toggle(3, "Niszczyciel", () -> spec.destroyer, () -> spec.destroyer = !spec.destroyer);
		toggle(4, "Lata jak elytra", () -> spec.glider, () -> spec.glider = !spec.glider);
		toggle(5, "Nie płonie", () -> spec.fireproof, () -> spec.fireproof = !spec.fireproof);
		toggle(6, "Ukryj enchanty/staty", () -> spec.hideDetails, () -> spec.hideDetails = !spec.hideDetails);

		int half = w / 2;
		cycle(left + half + 2, top + 3 * ROW, half - 2, "Świeci: ", Catalog.GLINT, () -> spec.glint, v -> spec.glint = v);
		cycle(left, top + 4 * ROW, half - 2, "Rzadkość: ", Catalog.RARITY, () -> spec.rarity, v -> spec.rarity = v);
		label("Kolor skóry", left + half + 2, top + 4 * ROW);
		box(left + w - 50, top + 4 * ROW, 50, spec.dye, 6, text -> spec.dye = text);

		int base = GiveCommand.baseDurability(spec);
		label("Wytrzymałość", left, top + 5 * ROW);
		label(base > 0 ? "baza " + base : "baza: brak", left + 76, top + 5 * ROW, Flat.DIM);
		box(left + half + 2, top + 5 * ROW, half - 2, spec.durability > 0 ? "" + spec.durability : "", 9, text -> spec.durability = Math.max(0, integer(text, 0)));

		label("Wieczny totem: cooldown (s)", left, top + 6 * ROW);
		decimalBox(left + w - 50, top + 6 * ROW, 50, spec.totemCooldown, v -> spec.totemCooldown = v);
		label("Co go niszczy (id)", left, top + 7 * ROW);
		box(left + half + 24, top + 7 * ROW, half - 24, spec.breaker, 80, text -> spec.breaker = text.trim());
		label("Wygląda jak (id)", left, top + 8 * ROW);
		box(left + half + 24, top + 8 * ROW, half - 24, spec.model, 80, text -> {
			spec.model = text.trim();
			refreshPreview();
		});
	}

	// ---- enchanty, staty, efekty ----

	private void enchantTab() {
		int cols = w >= 300 ? 2 : 1;
		int start = pager(Catalog.ENCHANTS.size(), (rows - 1) * cols, "Do 255, puste = brak");

		for (int i = start; i < Math.min(Catalog.ENCHANTS.size(), start + (rows - 1) * cols); i++) {
			Catalog.Enchant enchant = Catalog.ENCHANTS.get(i);
			levelCell(i - start, cols, 0, "enchantment.minecraft." + enchant.id(), "max " + enchant.max(), enchant.id(), spec.enchants);
		}
	}

	private void levelCell(int index, int cols, int firstRow, String key, String note, String id, Map<String, Integer> values) {
		int width = w / cols;
		int x = left + index % cols * width;
		int y = top + (firstRow + index / cols) * ROW;
		int noteWidth = note.isEmpty() ? 0 : font.width(note) + 4;
		Integer value = values.get(id);
		label(Flat.fit(font, Component.translatable(key).getString(), width - 40 - noteWidth), x, y);
		if (noteWidth > 0) label(note, x + width - 38 - noteWidth, y, Flat.DIM);
		box(x + width - 36, y, 32, value == null ? "" : "" + value, 3, text -> {
			int level = clamp(integer(text, 0), 0, 255);
			if (level == 0) values.remove(id);
			else values.put(id, level);
		});
	}

	/** Przełączniki, gdzie działają staty, particlesy i efekty. */
	private void whereRow(int y) {
		String[] names = w < 300 ? new String[] {"Główna", "Druga", "Zbroja"} : new String[] {"Główna ręka", "Druga ręka", "Założone"};
		String[] keys = {"m", "o", "w"};
		int third = w / 3;

		for (int i = 0; i < 3; i++) {
			String key = keys[i];
			String name = names[i];
			addRenderableWidget(new Flat(font, Kind.SWITCH, left + i * third, y, third - 3, BOX, () -> Component.literal(name),
					() -> GiveCommand.where(spec).contains(key), () -> {
				String now = GiveCommand.where(spec);
				String next = "";

				for (String k : keys) {
					if (now.contains(k) != k.equals(key)) next += k;
				}

				if (next.isEmpty()) status("Musi działać chociaż w jednym", RED);
				else spec.where = next;
			}));
		}
	}

	private void statsTab() {
		whereRow(top);
		int perPage = rows - 2;
		int start = pager(Catalog.STATS.size(), perPage, "Wpisz, ile dodać (może być na minusie)");

		for (int i = start; i < Math.min(Catalog.STATS.size(), start + perPage); i++) {
			Catalog.Stat stat = Catalog.STATS.get(i);
			String unit = stat.percent() ? "%" : "";
			double base = GiveCommand.base(spec, stat);
			int y = top + (1 + i - start) * ROW;
			int boxAt = left + w - 112;
			String baseText = (w < 300 ? "" : "baza ") + GiveCommand.number(base) + unit;
			int baseAt = boxAt - 6 - font.width(baseText);
			label(Flat.fit(font, stat.label(), baseAt - left - 4), left, y);
			label(baseText, baseAt, y, Flat.DIM);
			Double value = spec.stats.get(stat.id());
			box(boxAt, y, 48, value == null ? "" : GiveCommand.number(value), 8, text -> {
				double number = decimal(text);
				if (number == 0) spec.stats.remove(stat.id());
				else spec.stats.put(stat.id(), number);
			});
			labels.add(new Label(() -> {
				double added = spec.stats.getOrDefault(stat.id(), 0.0);
				String color = added > 0 ? "&a" : added < 0 ? "&c" : "&7";
				return component(color + "= " + GiveCommand.number(base + added) + unit);
			}, boxAt + 54, y + 5, Flat.DIM));
		}
	}

	private void effectTab() {
		String[] names = {"Trzymam", "Uderzenie", "Po PPM", "Strefa"};

		for (Trigger t : Trigger.values()) {
			int x0 = left + w * t.ordinal() / 4;
			segment(names[t.ordinal()], x0, top, w / 4 - 3, () -> trigger == t, () -> {
				trigger = t;
				open(tab, 0);
			});
		}

		Map<String, Integer> values = switch (trigger) {
			case HELD -> spec.effects;
			case HIT -> spec.hitEffects;
			case USE -> spec.useEffects;
			case ZONE -> spec.zoneEffects;
		};

		int y = top + ROW;

		switch (trigger) {
			case HELD -> whereRow(y);
			case HIT -> seconds("Efekt dla trafionego, sekundy", y, spec.hitSeconds, v -> spec.hitSeconds = v);
			case USE -> seconds(spec.useAbility.isEmpty() ? "Najpierw wybierz moc PPM w Moce!  Sekundy" : "Efekt dla ciebie, sekundy", y, spec.useSeconds, v -> spec.useSeconds = v);
			case ZONE -> label(spec.zone ? "Działają w okręgu wokół bloku" : "Najpierw włącz zakładkę Strefa!", left, y, spec.zone ? Flat.DIM : RED);
		}

		int cols = w >= 300 ? 2 : 1;
		int perPage = (rows - 3) * cols;
		int start = pager(Catalog.EFFECTS.size(), perPage, "Wpisz poziom efektu");

		for (int i = start; i < Math.min(Catalog.EFFECTS.size(), start + perPage); i++) {
			String id = Catalog.EFFECTS.get(i);
			levelCell(i - start, cols, 2, "effect.minecraft." + id, "", id, values);
		}
	}

	private void seconds(String text, int y, int value, IntConsumer setter) {
		label(text, left, y);
		box(left + w - 40, y, 36, "" + value, 4, typed -> setter.accept(clamp(integer(typed, 5), 1, 3600)));
	}

	// ---- particle ----

	private void particleTab() {
		whereRow(top);
		int y = top + ROW;
		cycle(left, y, w / 2 - 2, "Kształt: ", Catalog.STYLES, () -> spec.style, v -> spec.style = v);
		flat(Kind.NORMAL, () -> "Ilość: " + spec.amount, left + w / 2, y, w / 6 - 2, () -> spec.amount = spec.amount % 5 + 1);
		label("Kolor", left + w * 2 / 3 + 2, y);
		box(left + w - 46, y, 46, spec.color, 6, text -> spec.color = text);
		optionGrid(Catalog.PARTICLES, 2, rows - 3, () -> spec.particle, v -> spec.particle = v, "Kolor działa dla: Kolorowy pył");
	}

	/** Siatka opcji 3 w rzędzie ze stronami. */
	private void optionGrid(List<Catalog.Option> options, int firstRow, int gridRows, Supplier<String> current, Consumer<String> setter, String hint) {
		int perPage = gridRows * 3;
		int start = pager(options.size(), perPage, hint);
		grid(options, start, perPage, firstRow, current, setter);
	}

	private void grid(List<Catalog.Option> options, int start, int perPage, int firstRow, Supplier<String> current, Consumer<String> setter) {
		int third = w / 3;

		for (int i = start; i < Math.min(options.size(), start + perPage); i++) {
			Catalog.Option option = options.get(i);
			int at = i - start;
			segment(option.label(), left + at % 3 * third + 1, top + (firstRow + at / 3) * ROW, third - 4,
					() -> current.get().equals(option.id()), () -> setter.accept(option.id()));
		}
	}

	// ---- moce ----

	private void powerTab() {
		label("Po kliknięciu PPM", left, top, Flat.ACCENT);
		powerFields(top, spec.usePower, v -> spec.usePower = v, spec.useCooldown, v -> spec.useCooldown = v);
		grid(Catalog.USE_ABILITIES, 0, 99, 1, () -> spec.useAbility, v -> spec.useAbility = v);

		int second = 5;
		int y = top + second * ROW;
		label("Przy uderzeniu", left, y, Flat.ACCENT);
		powerFields(y, spec.hitPower, v -> spec.hitPower = v, spec.hitCooldown, v -> spec.hitCooldown = v);
		grid(Catalog.HIT_ABILITIES, 0, 99, second + 1, () -> spec.hitAbility, v -> spec.hitAbility = v);
	}

	private void powerFields(int y, int power, IntConsumer setPower, double cooldown, DoubleConsumer setCooldown) {
		int x = left + w;
		label("Siła 1-10", x - 142, y);
		box(x - 92, y, 24, "" + power, 2, text -> setPower.accept(clamp(integer(text, 5), 1, 10)));
		label("CD s", x - 62, y);
		decimalBox(x - 36, y, 36, cooldown, setCooldown);
	}

	// ---- strefa ----

	private void zoneTab() {
		int half = w / 2;
		addRenderableWidget(new Flat(font, Kind.SWITCH, left, top, half - 2, BOX, () -> Component.literal("Blok strefy"),
				() -> spec.zone, () -> spec.zone = !spec.zone));
		addRenderableWidget(new Flat(font, Kind.SWITCH, left + half + 2, top, half - 2, BOX, () -> Component.literal("Nieskończony"),
				() -> spec.infinite, () -> spec.infinite = !spec.infinite));

		label("Zasięg w blokach (do 32)", left, top + ROW);
		box(left + w - 50, top + ROW, 50, "" + spec.zoneRadius, 2, text -> spec.zoneRadius = clamp(integer(text, 5), 1, 32));
		label("Ile sekund działa, potem znika", left, top + 2 * ROW);
		box(left + w - 50, top + 2 * ROW, 50, "" + spec.zoneSeconds, 4, text -> spec.zoneSeconds = clamp(integer(text, 15), 1, 3600));
		label("Cooldown po postawieniu (s)", left, top + 3 * ROW);
		decimalBox(left + w - 50, top + 3 * ROW, 50, spec.zoneCooldown, v -> spec.zoneCooldown = v);
		cycle(left, top + 4 * ROW, w, "Kto dostaje efekty: ", Catalog.ZONE_TARGETS, () -> spec.zoneTarget, v -> spec.zoneTarget = v);
		flat(Kind.NORMAL, () -> "Wybierz efekty strefy (" + spec.zoneEffects.size() + ")", left, top + 5 * ROW, w, () -> {
			trigger = Trigger.ZONE;
			open(Tab.EFFECTS, 0);
		});
		label("Item musi być blokiem. Okrąg rysuje", left, top + 6 * ROW + 4, Flat.DIM);
		label("particle z zakładki Particle.", left, top + 6 * ROW + 15, Flat.DIM);
	}

	// ---- zapisane ----

	private void presetTab() {
		label("Nazwa", left, top);
		box(left + 38, top, w - 38 - 64, presetName, 40, text -> presetName = text);
		flat(Kind.NORMAL, "Zapisz", left + w - 60, top, 60, () -> {
			String name = presetName.trim();

			if (name.isEmpty()) {
				status("Wpisz nazwę", RED);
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
			flat(Kind.NORMAL, name, left, y, w - 48, () -> {
				spec = Presets.copy(EasyCommandClient.presets.items.get(name));
				presetName = name;
				open(tab, page);
				status("Wczytano: " + name, GREEN);
			});
			flat(Kind.NORMAL, "Usuń", left + w - 44, y, 44, () -> {
				EasyCommandClient.presets.items.remove(name);
				savePresets("Usunięto: " + name);
			});
		}
	}

	private void savePresets(String message) {
		boolean ok = EasyCommandClient.presets.save();
		open(tab, page);
		status(ok ? message : "Nie udało się zapisać pliku", ok ? GREEN : RED);
	}

	// ---- komendy ----

	private void commandTab() {
		if (template == null) {
			int third = w / 3;
			List<CommandTemplates.Group> groups = CommandTemplates.GROUPS;

			for (int i = 0; i < groups.size(); i++) {
				int index = i;
				int x0 = left + w * i / groups.size();
				int x1 = left + w * (i + 1) / groups.size();
				segment(groups.get(i).label(), x0 + 1, top, x1 - x0 - 4, () -> commandGroup == index, () -> {
					commandGroup = index;
					open(tab, 0);
				});
			}

			List<CommandTemplates.Template> commands = groups.get(commandGroup).templates();
			int perPage = (rows - 2) * 3;
			int start = pager(commands.size(), perPage, groups.get(commandGroup).hint());

			for (int i = start; i < Math.min(commands.size(), start + perPage); i++) {
				CommandTemplates.Template option = commands.get(i);
				int at = i - start;
				flat(Kind.NORMAL, option.label(), left + at % 3 * third + 1, top + (1 + at / 3) * ROW, third - 4, () -> {
					template = option;
					open(tab, page);
				});
			}

			return;
		}

		List<String> values = VALUES.computeIfAbsent(template.label(), key -> {
			List<String> start = new ArrayList<>();
			template.fields().forEach(field -> start.add(field.value()));
			return start;
		});
		label(template.label(), left, top, Flat.ACCENT);

		for (int i = 0; i < template.fields().size(); i++) {
			int index = i;
			CommandTemplates.Field field = template.fields().get(i);
			int y = top + (i + 1) * ROW;
			boolean pick = !field.options().isEmpty();
			label(Flat.fit(font, field.label(), 90), left, y);
			EditBox box = box(left + 94, y, w - 94 - (pick ? 22 : 0), values.get(i), 300, text -> values.set(index, text));

			if (pick) {
				flat(Kind.NORMAL, ">", left + w - 18, y, 18, () -> {
					int next = (field.options().indexOf(values.get(index)) + 1) % field.options().size();
					box.setValue(field.options().get(next));
				});
			}
		}

		CommandTemplates.Template current = template;
		labels.add(new Label(() -> Component.literal(Flat.fit(font, "/" + CommandTemplates.build(current, values), w)), left, lastRow() - 12, Flat.DIM));
		int quarter = w / 4;
		flat(Kind.NORMAL, "Wróć", left, lastRow(), quarter - 3, () -> {
			template = null;
			open(tab, page);
		});
		flat(Kind.NORMAL, "Kopiuj", left + quarter, lastRow(), quarter - 3, () -> copy(CommandTemplates.build(current, values)));
		flat(Kind.NORMAL, "Do cmd blocka", left + quarter * 2, lastRow(), quarter - 3, () -> {
			blockCommand = CommandTemplates.build(current, values);
			template = null;
			open(Tab.BLOCK, 0);
		});
		flat(Kind.PRIMARY, "Wykonaj", left + quarter * 3, lastRow(), w - quarter * 3, () -> send(CommandTemplates.build(current, values)));
	}

	private void blockTab() {
		label("Komenda w środku", left, top, Flat.ACCENT);
		EditBox box = box(left, top + ROW, w, blockCommand, 30000, text -> blockCommand = text);
		int half = w / 2;
		flat(Kind.NORMAL, "Wstaw mój item", left, top + 2 * ROW, half - 2, () -> box.setValue(giveOne("@p")));
		flat(Kind.NORMAL, "Wybierz z listy komend", left + half + 2, top + 2 * ROW, half - 2, () -> open(Tab.COMMANDS, 0));

		List<Catalog.Option> types = List.of(new Catalog.Option("command_block", "zwykły"),
				new Catalog.Option("repeating_command_block", "powtarzający"), new Catalog.Option("chain_command_block", "łańcuchowy"));
		cycle(left, top + 3 * ROW, w, "Rodzaj: ", types, () -> blockType, v -> blockType = v);
		addRenderableWidget(new Flat(font, Kind.SWITCH, left, top + 4 * ROW, half - 2, BOX, () -> Component.literal("Bez redstone"),
				() -> blockAlways, () -> blockAlways = !blockAlways));
		addRenderableWidget(new Flat(font, Kind.SWITCH, left + half + 2, top + 4 * ROW, half - 2, BOX, () -> Component.literal("Warunkowy"),
				() -> blockConditional, () -> blockConditional = !blockConditional));

		flat(Kind.PRIMARY, "Daj command block", left, top + 5 * ROW + 2, half - 2, () -> {
			if (blockCommand.isBlank()) status("Wpisz komendę", RED);
			else send(CommandTemplates.commandBlock(blockType, blockCommand, blockAlways, blockConditional));
		});
		flat(Kind.NORMAL, "Wykonaj od razu", left + half + 2, top + 5 * ROW + 2, half - 2, () -> {
			if (blockCommand.isBlank()) status("Wpisz komendę", RED);
			else send(blockCommand.trim().replaceFirst("^/", ""));
		});
		label("Stawiać go można tylko w kreatywnym z OP.", left, top + 6 * ROW + 6, Flat.DIM);
	}

	private void updateTab() {
		label("Aktualizacje", left, top, Flat.ACCENT);
		Flat button = flat(Kind.NORMAL, Updater::label, left, top + ROW, w, Updater::click);
		button.active = true;
		label("Pobiera z GitHuba dopiero po kliknięciu.", left, top + 2 * ROW + 4, Flat.DIM);
		label("Nowa wersja działa po restarcie gry.", left, top + 2 * ROW + 16, Flat.DIM);
	}

	// ---- akcje ----

	private void give() {
		ItemStack stack = stack(spec.item);
		GiveCommand.all(spec, stack.isEmpty() || stack.getMaxStackSize() > 1).forEach(this::send);
	}

	private String giveOne(String target) {
		return GiveCommand.build(spec, GiveCommand.newId(), target, spec.count);
	}

	private void send(String command) {
		if (minecraft.getConnection() == null) return;
		minecraft.getConnection().sendCommand(command);
		status("Wysłano (cheaty/OP)", GREEN);
	}

	private void copy(String command) {
		minecraft.keyboardHandler.setClipboard("/" + command);
		status("Skopiowano", GREEN);
	}

	private void open(Tab newTab, int newPage) {
		tab = newTab;
		page = newPage;
		status = "";
		rebuildWidgets();
	}

	private void status(String text, int color) {
		status = text;
		statusColor = color;
	}

	private void turnPage(int step) {
		int next = clamp(page + step, 0, pageCount - 1);
		if (next == page) return;

		if (tab == Tab.ITEM) {
			page = next;
			fillItems();
		} else {
			open(tab, next);
		}
	}

	// Kółko myszy zmienia strony.
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (scrollY != 0) turnPage(scrollY > 0 ? -1 : 1);
		return true;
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

	private Flat flat(Kind kind, String text, int x, int y, int width, Runnable action) {
		return flat(kind, () -> text, x, y, width, action);
	}

	private Flat flat(Kind kind, Supplier<String> text, int x, int y, int width, Runnable action) {
		Flat button = new Flat(font, kind, x, y, width, width == 12 ? 12 : BOX, () -> Component.literal(text.get()), () -> false, action);
		addRenderableWidget(button);
		return button;
	}

	private void segment(String text, int x, int y, int width, BooleanSupplier on, Runnable action) {
		addRenderableWidget(new Flat(font, Kind.NORMAL, x, y + 1, width, 16, () -> Component.literal(text), on, action));
	}

	private void toggle(int index, String text, BooleanSupplier on, Runnable action) {
		int half = w / 2;
		addRenderableWidget(new Flat(font, Kind.SWITCH, left + index % 2 * (half + 2), top + index / 2 * ROW, half - 2, BOX,
				() -> Component.literal(text), on, action));
	}

	private void cycle(int x, int y, int width, String prefix, List<Catalog.Option> options, Supplier<String> value, Consumer<String> setter) {
		flat(Kind.NORMAL, () -> prefix + Catalog.label(options, value.get()), x, y, width, () -> setter.accept(Catalog.next(options, value.get())));
	}

	private EditBox box(int x, int y, int width, String value, int max, Consumer<String> onChange) {
		EditBox box = new EditBox(font, x + 1, y + 1, width - 2, BOX - 2, Component.empty());
		box.setMaxLength(max);
		box.setValue(value);
		box.setResponder(onChange);
		addRenderableWidget(box);
		return box;
	}

	private void decimalBox(int x, int y, int width, double value, DoubleConsumer setter) {
		box(x, y, width, value == 0 ? "" : GiveCommand.number(value), 6, text -> setter.accept(Math.max(0, decimal(text))));
	}

	private void label(String text, int x, int y) {
		label(text, x, y, Flat.TEXT);
	}

	private void label(String text, int x, int y, int color) {
		Component component = Component.literal(text);
		labels.add(new Label(() -> component, x, y + 5, color));
	}

	private int lastRow() {
		return top + (rows - 1) * ROW;
	}

	/** Dolny pasek ze stronami. Zwraca indeks pierwszego elementu. */
	private int pager(int size, int perPage, String hint) {
		pageCount = pages(size, perPage);
		page = clamp(page, 0, pageCount - 1);
		pager(() -> (page + 1) + "/" + pageCount + "  " + hint);
		return page * perPage;
	}

	private void pager(Supplier<String> text) {
		flat(Kind.NORMAL, "<", left, lastRow(), 24, () -> turnPage(-1));
		flat(Kind.NORMAL, ">", left + w - 24, lastRow(), 24, () -> turnPage(1));
		labels.add(new Label(() -> Component.literal(Flat.fit(font, text.get(), w - 60)), left + 32, lastRow() + 5, Flat.DIM));
	}

	private static int pages(int size, int perPage) {
		return Math.max(1, (size + perPage - 1) / perPage);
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
		drawWindow(graphics);
		super.extractRenderState(graphics, mouseX, mouseY, delta);

		for (EditBox box : textBoxes) {
			if (box.isFocused()) lastBox = box;
		}

		for (Label label : labels) graphics.text(font, label.text().get(), label.x(), label.y(), label.color(), true);
		if (tab == Tab.LOOK) drawTooltipPreview(graphics);

		for (int i = 0; i < itemButtons.size(); i++) {
			Entry entry = shown(i);
			if (entry != null && itemButtons.get(i).isHovered()) graphics.setTooltipForNextFrame(font, Component.literal(entry.name()), mouseX, mouseY);
		}
	}

	private void drawWindow(GuiGraphicsExtractor graphics) {
		int bottom = py + ph - FOOTER;
		Flat.rounded(graphics, px - 1, py - 1, pw + 2, ph + 2, 0xFF3A4156);
		Flat.rounded(graphics, px, py, pw, ph, 0xFF171B25);
		graphics.fill(px, py + HEADER, px + side, bottom, 0xFF11141C);
		graphics.fill(px, py + HEADER - 1, px + pw, py + HEADER, 0xFF2B3142);
		graphics.fill(px, bottom, px + pw, bottom + 1, 0xFF2B3142);
		graphics.text(font, "Easy Command", px + 7, py + 5, Flat.ACCENT, true);

		String info = status.isEmpty() ? tab.label : status;
		graphics.text(font, info, px + pw - 22 - font.width(info), py + 5, status.isEmpty() ? Flat.DIM : statusColor, true);

		graphics.fakeItem(preview, px + 6, bottom + 5);
		graphics.enableScissor(px + 26, bottom + 1, px + pw - 164, py + ph);
		graphics.text(font, title(), px + 27, bottom + 9, Flat.TEXT, true);
		graphics.disableScissor();
	}

	private Component title() {
		if (!spec.name.isBlank()) return component(spec.name);
		ItemStack stack = stack(spec.item);
		return stack.isEmpty() ? Component.literal(spec.item) : stack.getHoverName();
	}

	private void drawTooltipPreview(GuiGraphicsExtractor graphics) {
		int x = left + w / 2 + 4;
		int bottom = lastRow() - 4;
		Flat.rounded(graphics, x, top, left + w - x, bottom - top, 0xFF5A2BA8);
		Flat.rounded(graphics, x + 1, top + 1, left + w - x - 2, bottom - top - 2, 0xFF140A1E);
		graphics.enableScissor(x + 2, top + 2, left + w - 2, bottom - 2);
		graphics.text(font, title(), x + 6, top + 6, Flat.TEXT, true);

		for (int i = 0; i < spec.lore.size(); i++) {
			graphics.text(font, component(spec.lore.get(i)), x + 6, top + 19 + i * 10, 0xFFAAAAAA, true);
		}

		graphics.disableScissor();
	}
}
