package pl.dominnek.easycommand.client;

import java.util.List;

/** Listy opcji w menu. Nazwy sprawdzone z rejestrami Minecrafta 26.2. */
public final class Catalog {
	private Catalog() { }

	public record Stat(String id, String label, boolean percent, double base) { }

	public record Enchant(String id, int max) { }

	public record Option(String id, String label) { }

	/** Enchant i jego najwyższy zwykły poziom. */
	public static final List<Enchant> ENCHANTS = List.of(
			new Enchant("sharpness", 5), new Enchant("smite", 5), new Enchant("bane_of_arthropods", 5),
			new Enchant("fire_aspect", 2), new Enchant("knockback", 2), new Enchant("looting", 3),
			new Enchant("sweeping_edge", 3), new Enchant("unbreaking", 3), new Enchant("mending", 1),
			new Enchant("efficiency", 5), new Enchant("fortune", 3), new Enchant("silk_touch", 1),
			new Enchant("protection", 4), new Enchant("fire_protection", 4), new Enchant("blast_protection", 4),
			new Enchant("projectile_protection", 4), new Enchant("thorns", 3), new Enchant("feather_falling", 4),
			new Enchant("depth_strider", 3), new Enchant("frost_walker", 2), new Enchant("soul_speed", 3),
			new Enchant("swift_sneak", 3), new Enchant("respiration", 3), new Enchant("aqua_affinity", 1),
			new Enchant("power", 5), new Enchant("punch", 2), new Enchant("flame", 1),
			new Enchant("infinity", 1), new Enchant("multishot", 1), new Enchant("piercing", 4),
			new Enchant("quick_charge", 3), new Enchant("loyalty", 3), new Enchant("riptide", 3),
			new Enchant("channeling", 1), new Enchant("impaling", 5), new Enchant("density", 5),
			new Enchant("breach", 4), new Enchant("wind_burst", 3), new Enchant("lunge", 3),
			new Enchant("luck_of_the_sea", 3), new Enchant("lure", 3), new Enchant("binding_curse", 1),
			new Enchant("vanishing_curse", 1));

	/** base = wartość gracza bez żadnych itemów, w procentach albo punktach. */
	public static final List<Stat> STATS = List.of(
			new Stat("attack_damage", "Obrażenia", false, 1),
			new Stat("attack_speed", "Szybkość ataku", false, 4),
			new Stat("max_health", "Życie (2 = serce)", false, 20),
			new Stat("movement_speed", "Szybkość", true, 100),
			new Stat("jump_strength", "Skok", true, 100),
			new Stat("scale", "Wielkość gracza", true, 100),
			new Stat("armor", "Pancerz", false, 0),
			new Stat("armor_toughness", "Twardość panc.", false, 0),
			new Stat("entity_interaction_range", "Zasięg bicia", false, 3),
			new Stat("block_interaction_range", "Zasięg bloków", false, 4.5),
			new Stat("attack_knockback", "Odrzut", false, 0),
			new Stat("block_break_speed", "Kopanie", true, 100),
			new Stat("gravity", "Grawitacja", true, 100),
			new Stat("step_height", "Wys. kroku", false, 0.6),
			new Stat("safe_fall_distance", "Bezp. upadek", false, 3),
			new Stat("luck", "Szczęście", false, 0));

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

	public static final List<Option> USE_ABILITIES = List.of(
			new Option("", "Brak"), new Option("dash", "Zryw do przodu"), new Option("jump", "Wyskok w górę"),
			new Option("teleport", "Teleport"), new Option("fireball", "Kula ognia"), new Option("lightning", "Piorun"),
			new Option("explosion", "Wybuch"), new Option("push", "Odepchnij"), new Option("pull", "Przyciągnij"),
			new Option("heal", "Lecz siebie"), new Option("effects", "Tylko efekty"));

	public static final List<Option> HIT_ABILITIES = List.of(
			new Option("", "Brak"), new Option("lightning", "Piorun"), new Option("explosion", "Wybuch"),
			new Option("launch", "Podrzuć"), new Option("fire", "Podpal"), new Option("push", "Odepchnij"),
			new Option("pull", "Przyciągnij"), new Option("lifesteal", "Kradnij życie"));

	public static final List<Option> ZONE_TARGETS = List.of(
			new Option("all", "wszyscy gracze"), new Option("me", "tylko ja"), new Option("others", "inni gracze"),
			new Option("mobs", "moby"), new Option("living", "gracze i moby"));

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
