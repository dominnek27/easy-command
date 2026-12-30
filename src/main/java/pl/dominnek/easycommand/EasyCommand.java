package pl.dominnek.easycommand;

import java.util.Map;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Easy Command - autor: Dominik (Dominnek). */
public class EasyCommand implements ModInitializer {
	public static final String MOD_ID = "easycommand";
	public static final EquipmentSlot[] SLOTS = {
			EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD,
			EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	private int ticks;

	@Override
	public void onInitialize() {
		// Efekty daje serwer, więc działają w singlu i na serwerach z tym modem.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (++ticks % 10 != 0) return;

			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (player.isSpectator()) continue;

				for (EquipmentSlot slot : SLOTS) {
					for (Map.Entry<String, Integer> fx : tag(player, slot).effects().entrySet()) {
						apply(player, fx.getKey(), fx.getValue() - 1);
					}
				}
			}
		});
	}

	public static HeldTag tag(Player player, EquipmentSlot slot) {
		ItemStack stack = player.getItemBySlot(slot);
		if (stack.isEmpty()) return HeldTag.EMPTY;
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? HeldTag.EMPTY : HeldTag.parse(data.copyTag().getStringOr(HeldTag.KEY, ""));
	}

	private static void apply(ServerPlayer player, String name, int amplifier) {
		Identifier id = Identifier.tryParse(name);
		if (id == null) return;
		Holder<MobEffect> effect = BuiltInRegistries.MOB_EFFECT.get(id).orElse(null);
		if (effect == null) return;

		// Widzenie w ciemności miga, gdy zostaje mniej niż 10 s.
		boolean nightVision = name.endsWith("night_vision");
		int duration = nightVision ? 300 : 100;
		int refresh = nightVision ? 220 : 40;

		MobEffectInstance current = player.getEffect(effect);
		if (current != null && (current.getAmplifier() > amplifier
				|| current.getAmplifier() == amplifier && (current.getDuration() < 0 || current.getDuration() > refresh))) return;
		player.addEffect(new MobEffectInstance(effect, duration, amplifier, false, false, true));
	}
}
