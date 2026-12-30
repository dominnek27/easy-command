package pl.dominnek.easycommand.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Wszystko, co ustawia się w menu. Zapisywane też jako preset (Gson). */
public class ItemSpec {
	public String item = "minecraft:golden_sword";
	public int count = 1;
	public String name = "";
	public List<String> lore = new ArrayList<>();

	public boolean unbreakable;
	public boolean fireproof;
	public boolean glider;
	public boolean totem;
	public boolean hideDetails;
	public String glint = "auto";
	public String rarity = "auto";
	public String model = "";
	public String dye = "";
	public int durability;

	public Map<String, Integer> enchants = new LinkedHashMap<>();
	public Map<String, Double> stats = new LinkedHashMap<>();
	public String slot = "auto";

	public String particle = "";
	public String style = "ring";
	public int amount = 2;
	public String color = "ff3030";
	public Map<String, Integer> effects = new LinkedHashMap<>();

	public String loreLine(int index) {
		return index < lore.size() ? lore.get(index) : "";
	}

	public void setLoreLine(int index, String text) {
		while (lore.size() <= index) lore.add("");
		lore.set(index, text);
		while (!lore.isEmpty() && lore.get(lore.size() - 1).isEmpty()) lore.remove(lore.size() - 1);
	}
}
