package pl.dominnek.easycommand.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

import pl.dominnek.easycommand.EasyCommand;
import pl.dominnek.easycommand.HeldTag;

/** Particlesy jednego gracza. Przesuwa je razem z nim, więc kształt nie zostaje w tyle przy bieganiu. */
final class ParticleTrail {
	private final List<Particle> following = new ArrayList<>();
	private final Player player;
	private double x, y, z;

	ParticleTrail(Player player) {
		this.player = player;
		x = player.getX();
		y = player.getY();
		z = player.getZ();
	}

	boolean belongsTo(Player other) {
		return player == other;
	}

	void tick(Minecraft client, long time) {
		double dx = player.getX() - x, dy = player.getY() - y, dz = player.getZ() - z;
		x += dx;
		y += dy;
		z += dz;
		following.removeIf(particle -> !particle.isAlive());

		if (dx * dx + dy * dy + dz * dz > 100) {
			following.clear(); // teleport
		} else {
			for (Particle particle : following) particle.move(dx, dy, dz);
		}

		if (player.isSpectator() || player.isInvisible()) return;
		for (EquipmentSlot slot : EasyCommand.SLOTS) spawn(client, EasyCommand.active(player, slot), time);
	}

	private void spawn(Minecraft client, HeldTag tag, long time) {
		ParticleOptions options = EasyCommand.particle(tag, time);
		if (options == null) return;
		boolean stays = tag.style().equals("trail");

		ParticleShapes.emit(tag.style(), time, tag.amount(), tag.style().equals("hand") ? player.getYRot() : player.yBodyRot, (px, py, pz) -> {
			Particle particle = client.particleEngine.createParticle(options, x + px, y + py, z + pz, 0, 0, 0);
			if (particle == null || stays) return;
			// Krótkie życie, żeby kształt był wyraźny i obracał się z graczem.
			particle.setLifetime(tag.style().equals("wings") ? 5 : 12);
			following.add(particle);
		});
	}
}
