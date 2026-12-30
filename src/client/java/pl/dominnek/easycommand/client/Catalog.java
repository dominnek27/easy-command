package pl.dominnek.easycommand.client;

import java.util.List;

/** Listy opcji w menu. Nazwy sprawdzone z rejestrami Minecrafta 26.2. */
public final class Catalog {
	private Catalog() { }

	public record Stat(String id, String label, boolean percent) { }

	public record Option(String id, String label) { }

	public static final List<String> ENCHANTS = List.of(
			"sharpness", "smite", "bane_of_arthropods", "fire_aspect", "knockback", "looting", "sweeping_edge",
			"unbreaking", "mending", "efficiency", "fortune", "silk_touch",
			"protection", "fire_protection", "blast_protection", "projectile_protection", "thorns",
			"feather_falling", "depth_strider", "frost_walker", "soul_speed", "swift_sneak", "respiration", "aqua_affinity",
			"power", "punch", "flame", "infinity", "multishot", "piercing", "quick_charge",
			"loyalty", "riptide", "channeling", "impaling", "density", "breach", "wind_burst", "lunge",
			"luck_of_the_sea", "lure", "binding_curse", "vanishing_curse");

	public static final List<Stat> STATS = List.of(
			new Stat("attack_damage", "Obrażenia", false),
			new Stat("attack_speed", "Szybkość ataku", false),
			new Stat("max_health", "Życie (2 = serce)", false),
			new Stat("movement_speed", "Szybkość %", true),
			new Stat("jump_strength", "Skok %", true),
			new Stat("scale", "Wielkość gracza %", true),
			new Stat("armor", "Pancerz", false),
			new Stat("armor_toughness", "Twardość pancerza", false),
			new Stat("entity_interaction_range", "Zasięg bicia", false),
			new Stat("block_interaction_range", "Zasięg bloków", false),
			new Stat("attack_knockback", "Odrzut", false),
			new Stat("block_break_speed", "Kopanie %", true),
			new Stat("gravity", "Grawitacja %", true),
			new Stat("step_height", "Wysokość kroku", false),
			new Stat("safe_fall_distance", "Bezp. upadek", false),
			new Stat("luck", "Szczęście", false));

	public static final List<String> EFFECTS = List.of(
			"speed", "strength", "regeneration", "resistance", "fire_resistance", "night_vision", "jump_boost", "haste",
			"water_breathing", "invisibility", "slow_falling", "absorption", "health_boost", "saturation", "luck",
			"dolphins_grace", "conduit_power", "hero_of_the_village", "glowing", "levitation",
			"slowness", "weakness", "poison", "wither", "hunger", "blindness", "darkness", "nausea");

	public static final List<Option> PARTICLES = List.of(
			new Option("", "Brak"),
			new Option("dust", "Kolorowy pył"), new Option("rainbow", "Tęcza"),
			new Option("flame", "Ogień"), new Option("small_flame", "Mały ogień"),
			new Option("soul_fire_flame", "Ogień dusz"), new Option("copper_fire_flame", "Zielony ogień"),
			new Option("soul", "Dusze"), new Option("sculk_soul", "Dusze sculk"),
			new Option("heart", "Serca"), new Option("end_rod", "Białe iskry"),
			new Option("electric_spark", "Prąd"), new Option("firework", "Fajerwerk"),
			new Option("totem_of_undying", "Totem"), new Option("enchant", "Runy"),
			new Option("enchanted_hit", "Magiczne ciosy"), new Option("crit", "Kryty"),
			new Option("portal", "Portal"), new Option("reverse_portal", "Odwrócony portal"),
			new Option("witch", "Czary"), new Option("note", "Nutki"),
			new Option("happy_villager", "Zielone gwiazdki"), new Option("angry_villager", "Złe chmurki"),
			new Option("cherry_leaves", "Wiśnia"), new Option("snowflake", "Śnieg"),
			new Option("cloud", "Chmury"), new Option("smoke", "Dym"), new Option("large_smoke", "Duży dym"),
			new Option("lava", "Lawa"), new Option("dripping_lava", "Krople lawy"),
			new Option("dripping_water", "Krople wody"), new Option("falling_obsidian_tear", "Łzy obsydianu"),
			new Option("glow", "Blask"), new Option("wax_on", "Wosk"), new Option("scrape", "Miedź"),
			new Option("crimson_spore", "Czerwone zarodniki"), new Option("warped_spore", "Niebieskie zarodniki"),
			new Option("nautilus", "Nautilus"), new Option("damage_indicator", "Obrażenia"),
			new Option("squid_ink", "Atrament"), new Option("glow_squid_ink", "Świecący atrament"),
			new Option("item_slime", "Slime"), new Option("infested", "Srebrne rybiki"),
			new Option("trial_spawner_detection", "Trial"), new Option("trial_spawner_detection_ominous", "Zły trial"),
			new Option("firefly", "Świetliki"));

	public static final List<Option> STYLES = List.of(
			new Option("ring", "Obręcz"), new Option("spiral", "Spirala"), new Option("helix", "Podwójna spirala"),
			new Option("halo", "Aureola"), new Option("wings", "Skrzydła"), new Option("aura", "Aura"),
			new Option("hand", "Przy ręce"), new Option("trail", "Ślad pod nogami"));

	public static final List<Option> GLINT = List.of(
			new Option("auto", "domyślnie"), new Option("on", "tak"), new Option("off", "nie"));

	public static final List<Option> RARITY = List.of(
			new Option("auto", "domyślna"), new Option("common", "zwykła"), new Option("uncommon", "niezwykła"),
			new Option("rare", "rzadka"), new Option("epic", "epicka"));

	public static final List<Option> SLOTS = List.of(
			new Option("auto", "auto"), new Option("mainhand", "główna ręka"), new Option("offhand", "druga ręka"),
			new Option("hand", "obie ręce"), new Option("armor", "zbroja"), new Option("any", "wszędzie"));

	public static int indexOf(List<Option> options, String id) {
		for (int i = 0; i < options.size(); i++) {
			if (options.get(i).id().equals(id)) return i;
		}

		return 0;
	}

	public static String label(List<Option> options, String id) {
		return options.get(indexOf(options, id)).label();
	}

	public static String next(List<Option> options, String id) {
		return options.get((indexOf(options, id) + 1) % options.size()).id();
	}
}
