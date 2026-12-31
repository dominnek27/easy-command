package pl.dominnek.easycommand.spec;

import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import pl.dominnek.easycommand.HeldTag;

/** Zamienia ItemSpec na komendę /give (bez ukośnika). */
public final class GiveCommand {
	private static final Map<String, Defaults> DEFAULTS = loadDefaults();

	private static final String TOTEM = "minecraft:totem_of_undying";

	private GiveCommand() { }

	private static boolean isTotem(ItemSpec s) {
		return s.totem || s.item.equals(TOTEM);
	}

	private static class Defaults {
		List<Mod> mods = List.of();
		String slot;
		int durability;
	}

	private static class Mod {
		String type;
		double amount;
		String id;
		String operation;
		String slot;
	}

	private static Map<String, Defaults> loadDefaults() {
		try (Reader reader = new InputStreamReader(
				GiveCommand.class.getResourceAsStream("/easycommand_defaults.json"), StandardCharsets.UTF_8)) {
			return new Gson().fromJson(reader, new TypeToken<Map<String, Defaults>>() { }.getType());
		} catch (Exception e) {
			throw new IllegalStateException("Brak easycommand_defaults.json", e);
		}
	}

	private static Defaults defaults(ItemSpec s) {
		return DEFAULTS.getOrDefault(s.item, new Defaults());
	}

	/** Gdzie item działa. Zbroja domyślnie założona, reszta w głównej ręce. */
	public static String where(ItemSpec s) {
		if (s.where != null) return s.where;
		return defaults(s).slot != null || s.glider ? "w" : "m";
	}

	public static int baseDurability(ItemSpec s) {
		return defaults(s).durability;
	}

	/** Wartość statystyki gracza z tym itemem, zanim cokolwiek dodamy. */
	public static double base(ItemSpec s, Catalog.Stat stat) {
		double value = stat.base();

		for (Mod m : defaults(s).mods) {
			if (m.type.equals("minecraft:" + stat.id()) && m.operation.equals("add_value")) value += m.amount;
		}

		return value;
	}

	/**
	 * Komendy dające cały zestaw. Każda sztuka niestackowalnego itemu dostaje własne id,
	 * bo bonusy o tym samym id nadpisują się zamiast sumować.
	 */
	public static List<String> all(ItemSpec s, boolean stackable) {
		boolean separate = !stackable || !s.stats.isEmpty() || s.durability > 0;
		if (!separate) return List.of(build(s, newId(), "@s", s.count));
		List<String> commands = new ArrayList<>();
		for (int i = 0; i < Math.min(36, s.count); i++) commands.add(build(s, newId(), "@s", 1));
		return commands;
	}

	public static String newId() {
		return UUID.randomUUID().toString().substring(0, 8);
	}

	public static String build(ItemSpec s, String uid, String target, int count) {
		Defaults defaults = defaults(s);
		List<String> c = new ArrayList<>();

		if (!s.name.isBlank()) c.add("custom_name=" + ColorText.toSnbt(s.name, null));

		if (!s.lore.isEmpty()) {
			List<String> lines = new ArrayList<>();
			for (String line : s.lore) lines.add(ColorText.toSnbt(line, "gray"));
			c.add("lore=[" + String.join(",", lines) + "]");
		}

		if (s.unbreakable) c.add("unbreakable={}");
		if (s.fireproof) c.add("damage_resistant={types:\"#minecraft:is_fire\"}");

		if (s.glider) {
			c.add("glider={}");
			// Zwykłego itemu nie da się założyć, a szybować można tylko z czymś założonym.
			if (defaults.slot == null) c.add("equippable={slot:\"chest\"}");
		}

		// Totem z cooldownem obsługuje mod, więc zwykły totem gry trzeba wtedy wyłączyć.
		// Bez cooldownu zostaje, żeby na serwerze bez moda zadziałał chociaż raz.
		boolean realTotem = s.item.equals(TOTEM);
		boolean modOnly = s.infinite && s.totemCooldown > 0;

		if (s.totem && !realTotem && !modOnly) {
			c.add("death_protection={death_effects:[{type:\"minecraft:clear_all_effects\"},"
					+ "{type:\"minecraft:apply_effects\",effects:["
					+ "{id:\"minecraft:regeneration\",amplifier:1,duration:900,show_icon:true},"
					+ "{id:\"minecraft:absorption\",amplifier:1,duration:100,show_icon:true},"
					+ "{id:\"minecraft:fire_resistance\",duration:800,show_icon:true}]}]}");
		} else if (realTotem && modOnly) {
			c.add("!death_protection");
		}

		if (!s.glint.equals("auto")) c.add("enchantment_glint_override=" + s.glint.equals("on"));
		if (!s.rarity.equals("auto")) c.add("rarity=" + s.rarity);
		if (isId(s.model)) c.add("item_model=" + ColorText.quote(fullId(s.model)));
		if (ColorText.isHex(s.dye)) c.add("dyed_color=" + Integer.parseInt(s.dye, 16));

		if (s.durability > 0) {
			// Item z wytrzymałością nie może się stackować.
			c.add("max_stack_size=1");
			c.add("max_damage=" + s.durability);
		}

		if (!s.enchants.isEmpty()) {
			List<String> list = new ArrayList<>();
			s.enchants.forEach((id, level) -> list.add("\"minecraft:" + id + "\":" + level));
			c.add("enchantments={" + String.join(",", list) + "}");
		}

		if (!s.stats.isEmpty()) c.add("attribute_modifiers=[" + stats(s, defaults, uid) + "]");

		if (s.hideDetails) {
			c.add("tooltip_display={hidden_components:[\"minecraft:unbreakable\",\"minecraft:enchantments\","
					+ "\"minecraft:attribute_modifiers\",\"minecraft:dyed_color\"]}");
		}

		String tag = tag(s, uid);

		if (!tag.isEmpty()) {
			// Własna grupa, żeby cooldown nie blokował wszystkich itemów tego typu.
			double cooldown = Math.max(!s.useAbility.isEmpty() ? s.useCooldown : 0, s.zone ? s.zoneCooldown : 0);
			cooldown = Math.max(cooldown, isTotem(s) && s.infinite ? s.totemCooldown : 0);

			if (cooldown > 0 || !s.useAbility.isEmpty()) {
				c.add("use_cooldown={seconds:" + number(Math.max(0.5, cooldown)) + "f,cooldown_group:\"easycommand:" + uid + "\"}");
			}

			c.add("custom_data={" + HeldTag.KEY + ":" + ColorText.quote(tag) + "}");
		}

		return "give " + target + " " + s.item + (c.isEmpty() ? "" : "[" + String.join(",", c) + "]") + " " + Math.max(1, count);
	}

	/** Dane dla moda, opis kluczy jest w HeldTag. */
	static String tag(ItemSpec s, String uid) {
		Map<String, String> d = new LinkedHashMap<>();

		if (!s.particle.isEmpty()) {
			d.put("p", s.particle);
			d.put("s", s.style);
			d.put("n", "" + s.amount);
			if (s.particle.equals("dust") && ColorText.isHex(s.color)) d.put("c", s.color);
		}

		effects(d, "fx", s.effects);
		effects(d, "fh", s.hitEffects);
		if (!s.hitEffects.isEmpty()) d.put("th", "" + s.hitSeconds);

		if (!s.useAbility.isEmpty()) {
			d.put("u", s.useAbility + ":" + s.usePower + ":" + number(s.useCooldown));
			effects(d, "fu", s.useEffects);
			if (!s.useEffects.isEmpty()) d.put("tu", "" + s.useSeconds);
		}

		if (!s.hitAbility.isEmpty()) d.put("hi", s.hitAbility + ":" + s.hitPower + ":" + number(s.hitCooldown));

		if (s.zone) {
			d.put("z", s.zoneRadius + ":" + s.zoneSeconds + ":" + s.zoneTarget + ":" + number(s.zoneCooldown));
			effects(d, "fz", s.zoneEffects);
		}

		if (s.infinite) {
			d.put("i", "1");
			if (isId(s.breaker)) d.put("kb", fullId(s.breaker));
			if (isTotem(s)) d.put("t", number(s.totemCooldown));
		}

		if (s.destroyer) d.put("k", "1");
		if (s.stats.getOrDefault("max_health", 0.0) > 0) d.put("h", "1");
		if (d.isEmpty()) return "";

		d.put("w", where(s));
		d.put("id", uid);
		List<String> parts = new ArrayList<>();
		d.forEach((key, value) -> parts.add(key + "=" + value));
		return String.join(";", parts);
	}

	private static void effects(Map<String, String> data, String key, Map<String, Integer> effects) {
		List<String> list = new ArrayList<>();
		effects.forEach((id, level) -> list.add(id + ":" + level));
		if (!list.isEmpty()) data.put(key, String.join(",", list));
	}

	/** Komponent nadpisuje domyślne staty itemu, więc trzeba je dopisać z powrotem. */
	private static String stats(ItemSpec s, Defaults defaults, String uid) {
		List<String> list = new ArrayList<>();
		for (Mod m : defaults.mods) list.add(modifier(m.type, m.amount, m.operation, m.slot, m.id));

		String where = where(s);
		List<String> slots = new ArrayList<>();
		boolean main = where.contains("m"), off = where.contains("o"), worn = where.contains("w");

		if (main && off && worn) {
			slots.add("any");
		} else {
			if (main || off) slots.add(main && off ? "hand" : main ? "mainhand" : "offhand");
			if (worn) slots.add(defaults.slot != null ? defaults.slot : s.glider ? "chest" : "armor");
		}

		for (Catalog.Stat stat : Catalog.STATS) {
			Double value = s.stats.get(stat.id());
			if (value == null || value == 0) continue;

			for (String slot : slots) {
				list.add(modifier("minecraft:" + stat.id(), stat.percent() ? value / 100 : value,
						stat.percent() ? "add_multiplied_base" : "add_value", slot, "easycommand:" + uid + "." + stat.id() + "." + slot));
			}
		}

		return String.join(",", list);
	}

	private static String modifier(String type, double amount, String operation, String slot, String id) {
		return "{type:\"" + type + "\",amount:" + BigDecimal.valueOf(amount).toPlainString() + "d,operation:\"" + operation
				+ "\",slot:\"" + slot + "\",id:\"" + id + "\"}";
	}

	/** Liczba bez zbędnych zer, np. 3 albo 1.5. */
	public static String number(double value) {
		return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
	}

	public static boolean isId(String text) {
		return text.matches("([a-z0-9_.-]+:)?[a-z0-9_./-]+");
	}

	public static String fullId(String text) {
		return text.contains(":") ? text : "minecraft:" + text;
	}
}
