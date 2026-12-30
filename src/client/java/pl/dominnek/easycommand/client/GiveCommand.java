package pl.dominnek.easycommand.client;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import pl.dominnek.easycommand.HeldTag;

/** Zamienia ItemSpec na komendę /give (bez ukośnika). */
public final class GiveCommand {
	private static final Map<String, Defaults> DEFAULTS = loadDefaults();

	private GiveCommand() { }

	private static class Defaults {
		List<Mod> mods = List.of();
		String slot;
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

	public static String build(ItemSpec s) {
		Defaults defaults = DEFAULTS.getOrDefault(s.item, new Defaults());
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

		if (s.totem) {
			c.add("death_protection={death_effects:[{type:\"minecraft:clear_all_effects\"},"
					+ "{type:\"minecraft:apply_effects\",effects:["
					+ "{id:\"minecraft:regeneration\",amplifier:1,duration:900,show_icon:true},"
					+ "{id:\"minecraft:absorption\",amplifier:1,duration:100,show_icon:true},"
					+ "{id:\"minecraft:fire_resistance\",duration:800,show_icon:true}]}]}");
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

		if (!s.stats.isEmpty()) c.add("attribute_modifiers=[" + stats(s, defaults) + "]");

		if (s.hideDetails) {
			c.add("tooltip_display={hidden_components:[\"minecraft:unbreakable\",\"minecraft:enchantments\","
					+ "\"minecraft:attribute_modifiers\",\"minecraft:dyed_color\"]}");
		}

		String tag = tag(s).write();
		if (!tag.isEmpty()) c.add("custom_data={" + HeldTag.KEY + ":" + ColorText.quote(tag) + "}");

		return "give @s " + s.item + (c.isEmpty() ? "" : "[" + String.join(",", c) + "]") + " " + Math.max(1, s.count);
	}

	public static HeldTag tag(ItemSpec s) {
		String color = s.particle.equals("dust") && ColorText.isHex(s.color) ? s.color : "";
		return new HeldTag(s.particle, s.style, s.amount, color, new LinkedHashMap<>(s.effects));
	}

	/** Komponent nadpisuje domyślne staty itemu, więc trzeba je dopisać z powrotem. */
	private static String stats(ItemSpec s, Defaults defaults) {
		List<String> list = new ArrayList<>();
		for (Mod m : defaults.mods) list.add(modifier(m.type, m.amount, m.operation, m.slot, m.id));

		String slot = !s.slot.equals("auto") ? s.slot : defaults.slot != null ? defaults.slot : "mainhand";

		for (Catalog.Stat stat : Catalog.STATS) {
			Double value = s.stats.get(stat.id());
			if (value == null || value == 0) continue;
			list.add(modifier("minecraft:" + stat.id(), stat.percent() ? value / 100 : value,
					stat.percent() ? "add_multiplied_base" : "add_value", slot, "easycommand:" + stat.id()));
		}

		return String.join(",", list);
	}

	private static String modifier(String type, double amount, String operation, String slot, String id) {
		return "{type:\"" + type + "\",amount:" + java.math.BigDecimal.valueOf(amount).toPlainString() + "d,operation:\"" + operation
				+ "\",slot:\"" + slot + "\",id:\"" + id + "\"}";
	}

	public static boolean isId(String text) {
		return text.matches("([a-z0-9_.-]+:)?[a-z0-9_./-]+");
	}

	public static String fullId(String text) {
		return text.contains(":") ? text : "minecraft:" + text;
	}
}
