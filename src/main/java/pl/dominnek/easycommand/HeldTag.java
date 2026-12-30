package pl.dominnek.easycommand;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Dane moda zapisane w itemie jako jeden tekst, np. "p=flame;s=ring;n=2;c=ff0000;fx=speed:2". */
public record HeldTag(String particle, String style, int amount, String color, Map<String, Integer> effects) {
	public static final String KEY = "easycommand";
	public static final HeldTag EMPTY = new HeldTag("", "ring", 2, "", Map.of());
	private static final Map<String, HeldTag> CACHE = new ConcurrentHashMap<>();

	public static HeldTag parse(String raw) {
		if (raw == null || raw.isEmpty()) return EMPTY;
		if (CACHE.size() > 500) CACHE.clear();
		return CACHE.computeIfAbsent(raw, HeldTag::read);
	}

	private static HeldTag read(String raw) {
		String particle = "", style = "ring", color = "";
		int amount = 2;
		Map<String, Integer> effects = new LinkedHashMap<>();

		for (String part : raw.split(";")) {
			int eq = part.indexOf('=');
			if (eq < 0) continue;
			String value = part.substring(eq + 1);

			switch (part.substring(0, eq)) {
				case "p" -> particle = value;
				case "s" -> style = value;
				case "c" -> color = value;
				case "n" -> amount = clamp(number(value, 2), 1, 5);
				case "fx" -> {
					for (String fx : value.split(",")) {
						int colon = fx.lastIndexOf(':');
						if (colon > 0) effects.put(fx.substring(0, colon), clamp(number(fx.substring(colon + 1), 1), 1, 255));
					}
				}
				default -> { }
			}
		}

		return new HeldTag(particle, style, amount, color, effects);
	}

	public String write() {
		StringBuilder out = new StringBuilder();

		if (!particle.isEmpty()) {
			out.append("p=").append(particle).append(";s=").append(style).append(";n=").append(amount);
			if (!color.isEmpty()) out.append(";c=").append(color);
		}

		if (!effects.isEmpty()) {
			if (!out.isEmpty()) out.append(';');
			out.append("fx=");
			boolean first = true;

			for (Map.Entry<String, Integer> fx : effects.entrySet()) {
				if (!first) out.append(',');
				first = false;
				out.append(fx.getKey()).append(':').append(fx.getValue());
			}
		}

		return out.toString();
	}

	private static int number(String text, int fallback) {
		try {
			return Integer.parseInt(text.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}
}
