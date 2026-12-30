package pl.dominnek.easycommand.client;

import java.util.ArrayList;
import java.util.List;

/** Tekst z kodami: &6 kolor, &l pogrubienie, &r reset, &#ff8800 dowolny kolor. Działa też §. */
public final class ColorText {
	public static final String CODES = "0123456789abcdef";
	public static final int[] RGB = {
			0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
			0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
	};
	private static final String[] NAMES = {
			"black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple", "gold", "gray",
			"dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow", "white"
	};

	private ColorText() { }

	/** color = -1 oznacza kolor domyślny. */
	public record Part(String text, int color, boolean bold, boolean italic, boolean underline, boolean strike, boolean magic) { }

	public static List<Part> parse(String input) {
		List<Part> parts = new ArrayList<>();
		StringBuilder text = new StringBuilder();
		int color = -1;
		boolean bold = false, italic = false, underline = false, strike = false, magic = false;

		for (int i = 0; i < input.length(); i++) {
			char c = input.charAt(i);
			int newColor = -2;
			int skip = 0;
			char format = 0;

			if ((c == '&' || c == '§') && i + 1 < input.length()) {
				char code = Character.toLowerCase(input.charAt(i + 1));

				if (code == '#' && i + 8 <= input.length() && isHex(input.substring(i + 2, i + 8))) {
					newColor = Integer.parseInt(input.substring(i + 2, i + 8), 16);
					skip = 7;
				} else if (CODES.indexOf(code) >= 0) {
					newColor = RGB[CODES.indexOf(code)];
					skip = 1;
				} else if ("lonmkr".indexOf(code) >= 0) {
					format = code;
					skip = 1;
				}
			}

			if (skip == 0) {
				text.append(c);
				continue;
			}

			if (!text.isEmpty()) {
				parts.add(new Part(text.toString(), color, bold, italic, underline, strike, magic));
				text.setLength(0);
			}

			// Kolor nie kasuje pogrubienia, więc &l&6 i &6&l dają to samo.
			if (newColor >= 0) color = newColor;

			switch (format) {
				case 'l' -> bold = true;
				case 'o' -> italic = true;
				case 'n' -> underline = true;
				case 'm' -> strike = true;
				case 'k' -> magic = true;
				case 'r' -> {
					color = -1;
					bold = italic = underline = strike = magic = false;
				}
				default -> { }
			}

			i += skip;
		}

		if (!text.isEmpty()) parts.add(new Part(text.toString(), color, bold, italic, underline, strike, magic));
		return parts;
	}

	public static String toSnbt(String input, String baseColor) {
		StringBuilder out = new StringBuilder("{text:\"\",italic:false");
		if (baseColor != null) out.append(",color:\"").append(baseColor).append('"');
		List<Part> parts = parse(input);

		if (!parts.isEmpty()) {
			out.append(",extra:[");

			for (int i = 0; i < parts.size(); i++) {
				Part p = parts.get(i);
				if (i > 0) out.append(',');
				out.append("{text:").append(quote(p.text()));
				if (p.color() >= 0) out.append(",color:\"").append(colorName(p.color())).append('"');
				if (p.bold()) out.append(",bold:true");
				if (p.italic()) out.append(",italic:true");
				if (p.underline()) out.append(",underlined:true");
				if (p.strike()) out.append(",strikethrough:true");
				if (p.magic()) out.append(",obfuscated:true");
				out.append('}');
			}

			out.append(']');
		}

		return out.append('}').toString();
	}

	public static String quote(String text) {
		return '"' + text.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
	}

	public static boolean isHex(String text) {
		return text.matches("[0-9a-fA-F]{6}");
	}

	private static String colorName(int rgb) {
		for (int i = 0; i < RGB.length; i++) {
			if (RGB[i] == rgb) return NAMES[i];
		}

		return String.format("#%06X", rgb);
	}
}
