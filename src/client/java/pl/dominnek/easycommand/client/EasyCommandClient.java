package pl.dominnek.easycommand.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

import pl.dominnek.easycommand.EasyCommand;
import pl.dominnek.easycommand.spec.Presets;

/** Easy Command - autor: Dominik (Dominnek). */
public class EasyCommandClient implements ClientModInitializer {
	public static Presets presets;
	private final Map<UUID, ParticleTrail> trails = new HashMap<>();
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

			if (client.level == null) {
				trails.clear();
				return;
			}

			if (client.isPaused()) return;
			ticks++;
			trails.values().removeIf(trail -> client.level.players().stream().noneMatch(trail::belongsTo));

			for (Player player : client.level.players()) {
				trails.computeIfAbsent(player.getUUID(), id -> new ParticleTrail(player)).tick(client, ticks);
			}
		});
	}
}
