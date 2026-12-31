package pl.dominnek.easycommand.spec;

import java.util.List;

/**
 * Gotowe komendy. W szablonie &lt;0&gt; to pierwsze pole, &lt;0t&gt; kolorowy tekst,
 * &lt;0b&gt; tak/nie, &lt;0n&gt; nazwa moba (puste = brak).
 */
public final class CommandTemplates {
	private CommandTemplates() { }

	/** options to podpowiedzi pod strzałką, można też wpisać coś innego. */
	public record Field(String label, String value, List<String> options) { }

	public record Template(String label, String pattern, List<Field> fields) { }

	public record Group(String label, String hint, List<Template> templates) { }

	private static final List<String> WHO = List.of("@s", "@a", "@p", "@r", "@e[type=!player,distance=..20]");
	private static final List<String> YES_NO = List.of("nie", "tak");
	private static final List<String> HERE = List.of("~ ~ ~", "~ ~5 ~", "^ ^ ^5");
	private static final List<String> BLOCKS = List.of("stone", "air", "glass", "diamond_block", "gold_block", "barrier", "water", "lava");
	private static final List<String> MOBS = List.of("zombie", "skeleton", "creeper", "spider", "enderman", "villager", "iron_golem",
			"wither", "warden", "ender_dragon", "cow", "pig", "sheep", "chicken", "horse", "wolf", "cat", "tnt", "lightning_bolt", "armor_stand");

	private static Field field(String label, String value, String... options) {
		return new Field(label, value, List.of(options));
	}

	private static Field pick(String label, List<String> options) {
		return new Field(label, options.get(0), options);
	}

	public static final List<Group> GROUPS = List.of(
			new Group("Gracz", "Wybierz komendę", List.of(
					new Template("Tryb gry", "gamemode <0> <1>", List.of(
							field("Tryb", "creative", "creative", "survival", "adventure", "spectator"), pick("Kto", WHO))),
					new Template("Teleport", "tp <0> <1>", List.of(pick("Kto", WHO), field("Gdzie", "~ ~10 ~", "~ ~10 ~", "0 100 0", "@p"))),
					new Template("Teleport do gracza", "tp <0> <1>", List.of(pick("Kto", WHO), field("Do kogo", "@p", "@p", "@r", "Steve"))),
					new Template("Losowy teleport", "spreadplayers ~ ~ 0 <0> false <1>", List.of(field("Jak daleko", "1000", "100", "1000", "10000"), pick("Kto", WHO))),
					new Template("Daj efekt", "effect give <0> <1> <2> <3> <4>", List.of(
							pick("Kto", WHO), new Field("Efekt", "speed", Catalog.EFFECTS), field("Sekundy", "60", "10", "60", "600", "infinite"),
							field("Moc (0 = I)", "1", "0", "1", "4", "9"), field("Ukryj bąbelki", "true", "true", "false"))),
					new Template("Usuń efekty", "effect clear <0>", List.of(pick("Kto", WHO))),
					new Template("Ulecz do pełna", "effect give <0> instant_health 1 20", List.of(pick("Kto", WHO))),
					new Template("Najedz", "effect give <0> saturation 1 20", List.of(pick("Kto", WHO))),
					new Template("Exp", "experience add <0> <1> <2>", List.of(
							pick("Kto", WHO), field("Ile", "30", "10", "30", "100"), field("Czego", "levels", "levels", "points"))),
					new Template("Ustaw exp", "experience set <0> <1> <2>", List.of(pick("Kto", WHO), field("Ile", "0", "0", "30", "100"), field("Czego", "levels", "levels", "points"))),
					new Template("Daj zwykły item", "give <0> <1> <2>", List.of(pick("Kto", WHO), field("Item", "diamond", "diamond", "netherite_ingot", "golden_apple", "enchanted_golden_apple", "ender_pearl", "totem_of_undying", "elytra", "firework_rocket"), field("Ile", "64", "1", "16", "64"))),
					new Template("Wyczyść eq", "clear <0>", List.of(pick("Kto", WHO))),
					new Template("Zabierz item", "clear <0> <1> <2>", List.of(pick("Kto", WHO), field("Item", "diamond", "diamond", "dirt", "cobblestone"), field("Ile", "64", "1", "64"))),
					new Template("Włóż w slot", "item replace entity <0> <1> with <2>", List.of(pick("Kto", WHO), field("Slot", "armor.head", "armor.head", "armor.chest", "armor.legs", "armor.feet", "weapon.mainhand", "weapon.offhand"), field("Item", "diamond_helmet", "diamond_helmet", "elytra", "carved_pumpkin", "shield"))),
					new Template("Enchant w ręce", "enchant <0> <1> <2>", List.of(
							pick("Kto", WHO), new Field("Enchant", "sharpness", Catalog.ENCHANTS.stream().map(Catalog.Enchant::id).toList()), field("Poziom", "5"))),
					new Template("Zmień atrybut", "attribute <0> <1> base set <2>", List.of(
							pick("Kto", WHO.subList(0, 3)), new Field("Atrybut", "scale", Catalog.STATS.stream().map(Catalog.Stat::id).toList()), field("Wartość", "2"))),
					new Template("Reset atrybutu", "attribute <0> <1> base reset", List.of(pick("Kto", WHO.subList(0, 3)), new Field("Atrybut", "scale", Catalog.STATS.stream().map(Catalog.Stat::id).toList()))),
					new Template("Obrażenia", "damage <0> <1> <2>", List.of(
							pick("Komu", WHO), field("Ile", "5", "1", "5", "10", "100"), field("Typ", "generic", "generic", "magic", "lava", "fall", "lightning_bolt"))),
					new Template("Zabij", "kill <0>", List.of(new Field("Kogo", "@e[type=!player,distance=..20]", WHO))),
					new Template("Spawn gracza", "spawnpoint <0> <1>", List.of(pick("Kto", WHO.subList(0, 3)), field("Gdzie", "~ ~ ~"))),
					new Template("Daj osiągnięcia", "advancement grant <0> everything", List.of(pick("Kto", WHO))),
					new Template("Zabierz osiągnięcia", "advancement revoke <0> everything", List.of(pick("Kto", WHO))),
					new Template("Daj receptury", "recipe give <0> *", List.of(pick("Kto", WHO))),
					new Template("Oglądaj oczami", "spectate <0>", List.of(field("Kogo", "@e[type=!player,limit=1,sort=nearest]", "@e[type=!player,limit=1,sort=nearest]", "@p", "@r"))),
					new Template("Przestań oglądać", "spectate", List.of()))),
			new Group("Świat", "Wybierz komendę", List.of(
					new Template("Pora dnia", "time set <0>", List.of(field("Pora", "day", "day", "noon", "night", "midnight"))),
					new Template("Dodaj czas", "time add <0>", List.of(field("Ile (d/s/t)", "1d", "1d", "6000", "60s"))),
					new Template("Zatrzymaj czas", "time pause", List.of()),
					new Template("Wznów czas", "time resume", List.of()),
					new Template("Pogoda", "weather <0>", List.of(field("Pogoda", "clear", "clear", "rain", "thunder"))),
					new Template("Zasada gry", "gamerule <0> <1>", List.of(
							field("Zasada", "keep_inventory", "keep_inventory", "mob_griefing", "advance_time", "advance_weather", "natural_health_regeneration",
									"fall_damage", "fire_damage", "pvp", "spawn_mobs", "immediate_respawn", "random_tick_speed", "command_blocks_work", "send_command_feedback"),
							field("Wartość", "true", "true", "false", "3", "0"))),
					new Template("Poziom trudności", "difficulty <0>", List.of(field("Poziom", "normal", "peaceful", "easy", "normal", "hard"))),
					new Template("Domyślny tryb", "defaultgamemode <0>", List.of(field("Tryb", "survival", "survival", "creative", "adventure", "spectator"))),
					new Template("Spawn świata", "setworldspawn <0>", List.of(field("Gdzie", "~ ~ ~"))),
					new Template("Granica świata", "worldborder set <0> <1>", List.of(field("Szerokość", "1000"), field("Sekundy", "0", "0", "60"))),
					new Template("Środek granicy", "worldborder center <0>", List.of(field("Gdzie", "~ ~", "~ ~", "0 0"))),
					new Template("Prędkość gry", "tick rate <0>", List.of(field("Ticki (20 = norma)", "20", "5", "10", "20", "40", "100"))),
					new Template("Zamroź grę", "tick freeze", List.of()),
					new Template("Odmroź grę", "tick unfreeze", List.of()),
					new Template("Przewiń czas", "tick sprint <0>", List.of(field("Ile (d/s/t)", "60s", "60s", "1d"))),
					new Template("Znajdź budowlę", "locate structure <0>", List.of(
							field("Budowla", "stronghold", "stronghold", "fortress", "bastion_remnant", "ancient_city", "trial_chambers", "mansion", "monument", "#village", "end_city"))),
					new Template("Znajdź biom", "locate biome <0>", List.of(field("Biom", "cherry_grove", "cherry_grove", "mushroom_fields", "badlands", "ice_spikes", "pale_garden", "deep_dark", "jungle"))),
					new Template("Seed", "seed", List.of()),
					new Template("Ładuj chunk", "forceload add <0>", List.of(field("Gdzie", "~ ~", "~ ~", "0 0"))),
					new Template("Przestań ładować", "forceload remove all", List.of()))),
			new Group("Bloki/moby", "Wybierz komendę", List.of(
					new Template("Wypełnij bloki", "fill <0> <1> <2> <3>", List.of(
							field("Od", "~-5 ~-1 ~-5"), field("Do", "~5 ~-1 ~5"), pick("Blok", BLOCKS),
							field("Tryb", "replace", "replace", "hollow", "outline", "keep", "destroy"))),
					new Template("Postaw blok", "setblock <0> <1> <2>", List.of(
							field("Gdzie", "~ ~-1 ~"), pick("Blok", BLOCKS), field("Tryb", "replace", "replace", "destroy", "keep"))),
					new Template("Skopiuj budowlę", "clone <0> <1> <2>", List.of(field("Od", "~-5 ~ ~-5"), field("Do", "~5 ~5 ~5"), field("Dokąd", "~20 ~ ~"))),
					new Template("Zmień biom", "fillbiome <0> <1> <2>", List.of(field("Od", "~-16 ~-16 ~-16"), field("Do", "~16 ~16 ~16"), field("Biom", "cherry_grove", "cherry_grove", "mushroom_fields", "snowy_plains", "desert", "jungle"))),
					new Template("Postaw budowlę", "place structure <0> <1>", List.of(field("Budowla", "village_plains", "village_plains", "igloo", "desert_pyramid", "jungle_pyramid", "pillager_outpost", "trial_chambers", "ancient_city", "end_city"), field("Gdzie", "~ ~ ~"))),
					new Template("Postaw drzewo", "place feature <0> <1>", List.of(field("Co", "cherry", "cherry", "fancy_oak", "mega_spruce", "mega_jungle_tree", "dark_oak", "huge_red_mushroom"), field("Gdzie", "~ ~ ~"))),
					new Template("Przywołaj moba", "summon <0> <1> {<2n>NoAI:<3b>,Glowing:<4b>,Invulnerable:<5b>,PersistenceRequired:1b}", List.of(
							pick("Mob", MOBS), pick("Gdzie", HERE), field("Nazwa (&kolory)", "&c&lBoss"),
							pick("Stoi w miejscu", YES_NO), pick("Świeci", YES_NO), pick("Nieśmiertelny", YES_NO))),
					new Template("Zabij moby", "kill @e[type=<0>]", List.of(field("Rodzaj", "zombie", "zombie", "creeper", "skeleton", "!player"))),
					new Template("Usuń leżące itemy", "kill @e[type=item]", List.of()),
					new Template("Wsiądź", "ride <0> mount <1>", List.of(pick("Kto", WHO.subList(0, 1)), field("Na co", "@e[type=!player,limit=1,sort=nearest]", "@e[type=!player,limit=1,sort=nearest]", "@e[type=pig,limit=1,sort=nearest]"))),
					new Template("Zsiądź", "ride <0> dismount", List.of(pick("Kto", WHO.subList(0, 1)))),
					new Template("Zmień dane moba", "data merge entity <0> <1>", List.of(field("Który", "@e[type=!player,limit=1,sort=nearest]"), field("Dane", "{NoAI:1b}", "{NoAI:1b}", "{NoAI:0b}", "{Silent:1b}", "{Glowing:1b}", "{Invulnerable:1b}"))),
					new Template("Pokaż dane moba", "data get entity <0>", List.of(field("Który", "@e[type=!player,limit=1,sort=nearest]", "@e[type=!player,limit=1,sort=nearest]", "@s"))),
					new Template("Dodaj tag", "tag <0> add <1>", List.of(pick("Kto", WHO), field("Tag", "vip"))),
					new Template("Usuń tag", "tag <0> remove <1>", List.of(pick("Kto", WHO), field("Tag", "vip"))))),
			new Group("Ekran", "Napisy, paski, tabele", List.of(
					new Template("Napis na ekranie", "title <0> <1> <2t>", List.of(
							pick("Kto", WHO), field("Rodzaj", "title", "title", "subtitle", "actionbar"), field("Tekst (&kolory)", "&6&lSiema!"))),
					new Template("Czas napisu", "title <0> times <1> <2> <3>", List.of(pick("Kto", WHO), field("Pojawianie", "10t"), field("Trwanie", "70t"), field("Znikanie", "20t"))),
					new Template("Usuń napis", "title <0> clear", List.of(pick("Kto", WHO))),
					new Template("Wiadomość", "tellraw <0> <1t>", List.of(new Field("Kto", "@a", WHO), field("Tekst (&kolory)", "&aHej &lwszystkim"))),
					new Template("Powiedz", "say <0>", List.of(field("Tekst", "Siema"))),
					new Template("Prywatna", "msg <0> <1>", List.of(pick("Kto", WHO), field("Tekst", "hej"))),
					new Template("Dźwięk", "playsound <0> <1> <2>", List.of(
							field("Dźwięk", "entity.ender_dragon.growl", "entity.ender_dragon.growl", "entity.player.levelup", "block.bell.use", "entity.wither.spawn", "ui.toast.challenge_complete"),
							field("Kanał", "master", "master", "music", "ambient"), new Field("Kto", "@a", WHO))),
					new Template("Wycisz dźwięki", "stopsound <0>", List.of(pick("Kto", WHO))),
					new Template("Particle", "particle <0> <1> <2> <3> <4> <5>", List.of(
							field("Particle", "flame", "flame", "heart", "end_rod", "explosion", "totem_of_undying", "cherry_leaves"), pick("Gdzie", HERE),
							field("Rozrzut", "1 1 1"), field("Prędkość", "0.1"), field("Ile", "50"), field("Widoczność", "force", "force", "normal"))),
					new Template("Bossbar: zrób", "bossbar add <0> <1t>", List.of(field("Id", "moj:pasek"), field("Tekst (&kolory)", "&c&lBoss"))),
					new Template("Bossbar: komu", "bossbar set <0> players <1>", List.of(field("Id", "moj:pasek"), new Field("Kto", "@a", WHO))),
					new Template("Bossbar: ile", "bossbar set <0> value <1>", List.of(field("Id", "moj:pasek"), field("Ile (max 100)", "50", "0", "25", "50", "100"))),
					new Template("Bossbar: kolor", "bossbar set <0> color <1>", List.of(field("Id", "moj:pasek"), field("Kolor", "red", "red", "blue", "green", "pink", "purple", "white", "yellow"))),
					new Template("Bossbar: usuń", "bossbar remove <0>", List.of(field("Id", "moj:pasek"))),
					new Template("Tabela: zrób", "scoreboard objectives add <0> <1>", List.of(field("Nazwa", "punkty"), field("Co liczy", "dummy", "dummy", "deathCount", "playerKillCount", "totalKillCount", "health"))),
					new Template("Tabela: pokaż", "scoreboard objectives setdisplay <0> <1>", List.of(field("Gdzie", "sidebar", "sidebar", "list", "below_name"), field("Nazwa", "punkty"))),
					new Template("Tabela: punkty", "scoreboard players <0> <1> <2> <3>", List.of(field("Co", "add", "add", "set", "remove"), pick("Kto", WHO), field("Nazwa", "punkty"), field("Ile", "1", "1", "10", "100"))),
					new Template("Tabela: usuń", "scoreboard objectives remove <0>", List.of(field("Nazwa", "punkty"))),
					new Template("Drużyna: zrób", "team add <0>", List.of(field("Nazwa", "czerwoni"))),
					new Template("Drużyna: dołącz", "team join <0> <1>", List.of(field("Nazwa", "czerwoni"), pick("Kto", WHO))),
					new Template("Drużyna: kolor", "team modify <0> color <1>", List.of(field("Nazwa", "czerwoni"), field("Kolor", "red", "red", "blue", "green", "yellow", "gold", "aqua", "light_purple", "white"))),
					new Template("Drużyna: prefix", "team modify <0> prefix <1t>", List.of(field("Nazwa", "czerwoni"), field("Tekst (&kolory)", "&c[RED] "))),
					new Template("Drużyna: usuń", "team remove <0>", List.of(field("Nazwa", "czerwoni"))))),
			new Group("Serwer", "Bany, OP, whitelista: tylko serwer", List.of(
					new Template("Kto jest online", "list", List.of()),
					new Template("Wyrzuć", "kick <0> <1>", List.of(field("Nick", "Steve"), field("Powód", "Bez powodu"))),
					new Template("Zbanuj", "ban <0> <1>", List.of(field("Nick", "Steve"), field("Powód", "Cheaty"))),
					new Template("Odbanuj", "pardon <0>", List.of(field("Nick", "Steve"))),
					new Template("Daj OP", "op <0>", List.of(field("Nick", "Steve"))),
					new Template("Zabierz OP", "deop <0>", List.of(field("Nick", "Steve"))),
					new Template("Whitelista", "whitelist <0>", List.of(field("Co", "on", "on", "off", "list", "reload"))),
					new Template("Whitelista: dodaj", "whitelist add <0>", List.of(field("Nick", "Steve"))),
					new Template("Whitelista: usuń", "whitelist remove <0>", List.of(field("Nick", "Steve"))),
					new Template("Zapisz świat", "save-all", List.of()),
					new Template("Przeładuj datapacki", "reload", List.of()),
					new Template("Wersja serwera", "version", List.of()))));

	public static List<Template> all() {
		return GROUPS.stream().flatMap(group -> group.templates().stream()).toList();
	}

	public static String build(Template template, List<String> values) {
		String result = template.pattern();

		for (int i = 0; i < values.size(); i++) {
			String value = values.get(i).trim();
			result = result.replace("<" + i + ">", value)
					.replace("<" + i + "t>", ColorText.toSnbt(value, null))
					.replace("<" + i + "b>", value.equals("tak") ? "1b" : "0b")
					.replace("<" + i + "n>", value.isEmpty() ? "" : "CustomName:" + ColorText.toSnbt(value, null) + ",CustomNameVisible:1b,");
		}

		return result.trim();
	}

	/** type: command_block, chain_command_block albo repeating_command_block. */
	public static String commandBlock(String type, String command, boolean alwaysActive, boolean conditional) {
		String clean = command.trim().replaceFirst("^/", "");
		return "give @s " + type + "[block_entity_data={id:\"minecraft:command_block\",Command:" + ColorText.quote(clean)
				+ ",auto:" + (alwaysActive ? "1b" : "0b") + "}" + (conditional ? ",block_state={conditional:\"true\"}" : "") + "] 1";
	}
}
