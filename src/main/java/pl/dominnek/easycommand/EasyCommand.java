package pl.dominnek.easycommand;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Easy Command - autor: Dominik (Dominnek). */
public class EasyCommand implements ModInitializer {
	public static final String MOD_ID = "easycommand";
	public static final EquipmentSlot[] SLOTS = {
			EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD,
			EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	private final Map<UUID, Float> lastMaxHealth = new HashMap<>();
	private int ticks;

	@Override
	public void onInitialize() {
		Powers.register();
		Zones.register();

		// Efekty i serca liczy serwer, więc działają w singlu i na serwerach z tym modem.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ticks++;
			if (ticks % 1200 == 0) lastMaxHealth.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);

			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (player.isSpectator()) continue;
				boolean heals = false;

				for (EquipmentSlot slot : SLOTS) {
					HeldTag tag = active(player, slot);
					heals |= tag.healsNewHearts();
					if (ticks % 10 == 0) giveAll(player, tag.held(), 100);
				}

				fillNewHearts(player, heals);
			}
		});
	}

	/** Nowe serca z itemu od razu są pełne. */
	private void fillNewHearts(ServerPlayer player, boolean heals) {
		float max = player.getMaxHealth();
		Float before = lastMaxHealth.put(player.getUUID(), max);
		float gained = max - (before == null ? Math.min(max, 20) : before);
		if (heals && gained > 0 && player.isAlive()) player.setHealth(Math.min(max, player.getHealth() + gained));
	}

	public static HeldTag tag(ItemStack stack) {
		if (stack.isEmpty()) return HeldTag.EMPTY;
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? HeldTag.EMPTY : HeldTag.parse(data.copyTag().getStringOr(HeldTag.KEY, ""));
	}

	/** Tag itemu w slocie, ale tylko jeśli item ma w tym miejscu działać. */
	public static HeldTag active(LivingEntity entity, EquipmentSlot slot) {
		HeldTag tag = tag(entity.getItemBySlot(slot));
		String place = slot == EquipmentSlot.MAINHAND ? "m" : slot == EquipmentSlot.OFFHAND ? "o" : "w";
		return tag.worksIn(place) ? tag : HeldTag.EMPTY;
	}

	public static void giveAll(LivingEntity target, Map<String, Integer> effects, int duration) {
		effects.forEach((name, level) -> give(target, name, level - 1, duration));
	}

	private static void give(LivingEntity target, String name, int amplifier, int duration) {
		Identifier id = Identifier.tryParse(name);
		if (id == null) return;
		Holder<MobEffect> effect = BuiltInRegistries.MOB_EFFECT.get(id).orElse(null);
		if (effect == null) return;

		// Widzenie w ciemności miga, gdy zostaje mniej niż 10 s.
		int time = name.endsWith("night_vision") ? Math.max(duration, 300) : duration;
		int refresh = time == 300 ? 220 : time * 2 / 5;

		// Bez ciągłego odnawiania, bo regeneracja i trucizna nigdy by nie zadziałały.
		MobEffectInstance current = target.getEffect(effect);
		if (current != null && (current.getAmplifier() > amplifier
				|| current.getAmplifier() == amplifier && (current.getDuration() < 0 || current.getDuration() > refresh))) return;
		target.addEffect(new MobEffectInstance(effect, time, amplifier, false, false, true));
	}

	/** Particle z tagu albo null. time zmienia kolor tęczy. */
	public static ParticleOptions particle(HeldTag tag, long time) {
		String name = tag.particle();
		if (name.isEmpty()) return null;
		if (name.equals("rainbow")) return new DustParticleOptions(rainbow(time), 1);

		if (name.equals("dust")) {
			boolean valid = tag.color().matches("[0-9a-fA-F]{6}");
			return new DustParticleOptions(valid ? Integer.parseInt(tag.color(), 16) : 0xFF3030, 1);
		}

		return simpleParticle(name);
	}

	public static ParticleOptions simpleParticle(String name) {
		Identifier id = Identifier.tryParse(name);
		if (id == null) return null;
		return BuiltInRegistries.PARTICLE_TYPE.getOptional(id).orElse(null) instanceof SimpleParticleType simple ? simple : null;
	}

	private static int rainbow(long time) {
		double hue = time % 60 / 60.0 * Math.PI * 2;
		int r = (int) (127.5 + 127.5 * Math.cos(hue));
		int g = (int) (127.5 + 127.5 * Math.cos(hue - Math.PI * 2 / 3));
		int b = (int) (127.5 + 127.5 * Math.cos(hue + Math.PI * 2 / 3));
		return r << 16 | g << 8 | b;
	}
}
