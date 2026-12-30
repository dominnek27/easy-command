package pl.dominnek.easycommand.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

/** Zapisane itemy w config/easycommand.json. */
public final class Presets {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private final Path file;
	public final Map<String, ItemSpec> items = new LinkedHashMap<>();

	public Presets(Path file) {
		this.file = file;

		try {
			if (Files.exists(file)) {
				Map<String, ItemSpec> loaded = GSON.fromJson(Files.readString(file), new TypeToken<LinkedHashMap<String, ItemSpec>>() { }.getType());
				if (loaded != null) loaded.forEach((name, spec) -> {
					if (spec != null) items.put(name, spec);
				});
				return;
			}
		} catch (Exception e) {
			// Zepsuty plik zostaje jako kopia, żeby nic nie zginęło.
			try {
				Files.move(file, file.resolveSibling("easycommand.zepsuty-" + System.currentTimeMillis() + ".json"));
			} catch (Exception ignored) {
				return;
			}
		}

		examples();
	}

	public boolean save() {
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(items));
			return true;
		} catch (Exception e) {
			return false;
		}
	}

	public static ItemSpec copy(ItemSpec spec) {
		return GSON.fromJson(GSON.toJson(spec), ItemSpec.class);
	}

	private void examples() {
		ItemSpec sword = new ItemSpec();
		sword.name = "&#ffcc00&lMiecz Bogów";
		sword.lore.addAll(List.of("&7Wykuty w &6złotym ogniu", "", "&c+20 obrażeń"));
		sword.unbreakable = true;
		sword.hideDetails = true;
		sword.enchants.put("sharpness", 10);
		sword.enchants.put("fire_aspect", 5);
		sword.stats.put("attack_damage", 20.0);
		sword.particle = "flame";
		sword.style = "spiral";
		sword.effects.put("strength", 2);
		items.put("Miecz Bogów", sword);

		ItemSpec wings = new ItemSpec();
		wings.item = "minecraft:netherite_chestplate";
		wings.name = "&d&lAnielska Zbroja";
		wings.lore.add("&fLata jak elytra");
		wings.unbreakable = true;
		wings.glider = true;
		wings.stats.put("max_health", 20.0);
		wings.particle = "dust";
		wings.color = "ffffff";
		wings.style = "wings";
		wings.amount = 3;
		items.put("Anielska Zbroja", wings);

		ItemSpec stick = new ItemSpec();
		stick.item = "minecraft:stick";
		stick.name = "&b&lPatyk Prędkości";
		stick.glint = "on";
		stick.enchants.put("knockback", 10);
		stick.particle = "electric_spark";
		stick.style = "hand";
		stick.effects.put("speed", 5);
		items.put("Patyk Prędkości", stick);
	}
}
