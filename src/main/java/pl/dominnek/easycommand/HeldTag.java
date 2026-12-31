package pl.dominnek.easycommand;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dane moda zapisane w itemie jako jeden tekst, np. "id=a1b2;p=flame;s=ring;n=2;w=mo;fx=speed:2".
 *
 * <p>p/s/n/c: particle, kształt, ilość, kolor. w: gdzie działa (m ręka, o druga ręka, w założone).
 * fx/fh/fu/fz: efekty przy trzymaniu, uderzeniu, kliknięciu, w strefie. u/hi: moc PPM / przy uderzeniu.
 * z: strefa. i: nieskończony. k: niszczyciel. kb: id itemu, który to niszczy. t: nieskończony totem. h: leczy nowe serca.
 */
public final class HeldTag {
	public static final String KEY = "easycommand";
	public static final HeldTag EMPTY = new HeldTag(Map.of());
	private static final Map<String, HeldTag> CACHE = new ConcurrentHashMap<>();

	/** Moc z siłą 1-10 i cooldownem w sekundach. */
	public record Ability(String id, int power, double cooldown) { }

	/** target: all, me, others, mobs, living. */
	public record Zone(int radius, int seconds, String target, double cooldown) { }

	private final Map<String, String> data;
	private final int amount;
	private final Map<String, Integer> held, hit, use, zoneEffects;
	private final Ability useAbility, hitAbility;
	private final Zone zone;

	private HeldTag(Map<String, String> data) {
		this.data = data;
		amount = clamp(number(text("n"), 2), 1, 5);
		held = effects("fx");
		hit = effects("fh");
		use = effects("fu");
		zoneEffects = effects("fz");
		useAbility = ability("u");
		hitAbility = ability("hi");

		String[] z = text("z").split(":");
		zone = z.length < 4 ? null : new Zone(clamp(number(z[0], 5), 1, 32), clamp(number(z[1], 10), 1, 3600), z[2], decimal(z[3]));
	}

	public static HeldTag parse(String raw) {
		if (raw == null || raw.isEmpty()) return EMPTY;
		if (CACHE.size() > 500) CACHE.clear();
		return CACHE.computeIfAbsent(raw, text -> {
			Map<String, String> data = new LinkedHashMap<>();

			for (String part : text.split(";")) {
				int eq = part.indexOf('=');
				if (eq > 0) data.put(part.substring(0, eq), part.substring(eq + 1));
			}

			return new HeldTag(data);
		});
	}

	public String text(String key) {
		return data.getOrDefault(key, "");
	}

	public String particle() {
		return text("p");
	}

	public String style() {
		return data.getOrDefault("s", "ring");
	}

	public int amount() {
		return amount;
	}

	public String color() {
		return text("c");
	}

	public String uid() {
		return text("id");
	}

	public boolean infinite() {
		return data.containsKey("i");
	}

	public boolean destroyer() {
		return data.containsKey("k");
	}

	public boolean healsNewHearts() {
		return data.containsKey("h");
	}

	/** Cooldown nieskończonego totemu w sekundach albo -1, gdy to nie totem. */
	public double totemCooldown() {
		return data.containsKey("t") ? decimal(text("t")) : -1;
	}

	/** place: m, o albo w. Itemy ze starych wersji moda działają wszędzie. */
	public boolean worksIn(String place) {
		return !data.containsKey("w") || text("w").contains(place);
	}

	public Map<String, Integer> held() {
		return held;
	}

	public Map<String, Integer> hit() {
		return hit;
	}

	public Map<String, Integer> use() {
		return use;
	}

	public Map<String, Integer> zoneEffects() {
		return zoneEffects;
	}

	public Ability useAbility() {
		return useAbility;
	}

	public Ability hitAbility() {
		return hitAbility;
	}

	public Zone zone() {
		return zone;
	}

	private Map<String, Integer> effects(String key) {
		Map<String, Integer> result = new LinkedHashMap<>();

		for (String fx : text(key).split(",")) {
			int colon = fx.lastIndexOf(':');
			if (colon > 0) result.put(fx.substring(0, colon), clamp(number(fx.substring(colon + 1), 1), 1, 255));
		}

		return result;
	}

	private Ability ability(String key) {
		String[] a = text(key).split(":", -1);
		return a.length < 3 ? null : new Ability(a[0], clamp(number(a[1], 3), 1, 10), decimal(a[2]));
	}

	private static int number(String text, int fallback) {
		try {
			return Integer.parseInt(text.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	private static double decimal(String text) {
		try {
			double value = Double.parseDouble(text.trim());
			return value >= 0 && value <= 86400 ? value : 0;
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}
}
