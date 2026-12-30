package pl.dominnek.easycommand.client;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

import pl.dominnek.easycommand.EasyCommand;
import pl.dominnek.easycommand.HeldTag;

/** Easy Command - autor: Dominik (Dominnek). */
public class EasyCommandClient implements ClientModInitializer {
	public static Presets presets;
	private long ticks;

	@Override
	public void onInitializeClient() {
		presets = new Presets(FabricLoader.getInstance().getConfigDir().resolve("easycommand.json"));
		Updater.init();

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(EasyCommand.MOD_ID, "main"));
		KeyMapping open = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.easycommand.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (open.consumeClick()) {
				if (client.player != null) client.gui.setScreen(new EasyScreen());
			}

			if (client.level == null || client.isPaused()) return;
			ticks++;

			for (Player player : client.level.players()) {
				if (player.isSpectator() || player.isInvisible()) continue;
				for (EquipmentSlot slot : EasyCommand.SLOTS) spawn(client.level, player, EasyCommand.tag(player, slot));
			}
		});
	}

	private void spawn(ClientLevel level, Player player, HeldTag tag) {
		ParticleOptions particle = particle(tag);
		if (particle == null) return;

		ParticleShapes.emit(tag.style(), ticks, tag.amount(), player.getYRot(), (x, y, z) ->
				level.addParticle(particle, player.getX() + x, player.getY() + y, player.getZ() + z, 0, 0, 0));
	}

	private ParticleOptions particle(HeldTag tag) {
		if (tag.particle().isEmpty()) return null;

		if (tag.particle().equals("rainbow")) {
			return new DustParticleOptions(java.awt.Color.HSBtoRGB(ticks % 60 / 60F, 1, 1) & 0xFFFFFF, 1);
		}

		if (tag.particle().equals("dust")) {
			int color = ColorText.isHex(tag.color()) ? Integer.parseInt(tag.color(), 16) : 0xFF3030;
			return new DustParticleOptions(color, 1);
		}

		Identifier id = Identifier.tryParse(tag.particle());
		if (id == null) return null;
		return BuiltInRegistries.PARTICLE_TYPE.getOptional(id).orElse(null) instanceof SimpleParticleType simple ? simple : null;
	}
}
