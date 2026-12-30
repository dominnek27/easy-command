package pl.dominnek.easycommand.client;

import java.util.Random;

/** Kształty particlesów. Pozycje są względem stóp gracza. */
public final class ParticleShapes {
	private static final Random RANDOM = new Random();

	private ParticleShapes() { }

	public interface Sink {
		void add(double x, double y, double z);
	}

	/** @param yaw obrót gracza w stopniach */
	public static void emit(String style, long tick, int amount, float yaw, Sink sink) {
		double rad = Math.toRadians(yaw);
		double fx = -Math.sin(rad), fz = Math.cos(rad); // przód
		double rx = -Math.cos(rad), rz = -Math.sin(rad); // prawo
		double time = tick * 0.2;

		switch (style) {
			case "spiral" -> {
				for (int i = 0; i < amount; i++) {
					double t = time + i * Math.PI * 2 / amount;
					circle(t, 0.8, ((tick * 0.04 + (double) i / amount) % 1) * 2.1, sink);
				}
			}
			case "helix" -> {
				double height = (tick * 0.04 % 1) * 2.1;

				for (int i = 0; i < amount; i++) {
					double t = time + i * 0.08;
					circle(t, 0.7, height, sink);
					circle(t + Math.PI, 0.7, height, sink);
				}
			}
			case "halo" -> {
				for (int i = 0; i < amount; i++) circle(time + i * Math.PI * 2 / amount, 0.35, 2.15, sink);
			}
			case "wings" -> {
				if (tick % 4 != 0) return;
				int feathers = 3 + amount;
				double flap = 0.75 + 0.2 * Math.sin(tick * 0.15);

				for (int side = -1; side <= 1; side += 2) {
					for (int f = 0; f < feathers; f++) {
						double angle = Math.toRadians(65 - 100.0 * f / (feathers - 1));
						double length = 1.35 - 0.6 * f / (feathers - 1);

						for (double d = 0.3; d <= length; d += 0.2) {
							double out = Math.cos(angle) * d * flap * side;
							double back = 0.3 + 0.15 * d;
							sink.add(rx * out - fx * back, 1.2 + Math.sin(angle) * d, rz * out - fz * back);
						}
					}
				}
			}
			case "aura" -> {
				for (int i = 0; i < amount; i++) {
					circle(RANDOM.nextDouble() * Math.PI * 2, 0.5 + RANDOM.nextDouble() * 0.5, RANDOM.nextDouble() * 2, sink);
				}
			}
			case "hand" -> {
				if (tick % 2 != 0) return;

				for (int i = 0; i < amount; i++) {
					double d = 0.55 + RANDOM.nextDouble() * 0.6;
					sink.add(rx * 0.4 + fx * d, 0.75 + d * 0.5, rz * 0.4 + fz * d);
				}
			}
			case "trail" -> {
				for (int i = 0; i < amount; i++) {
					sink.add((RANDOM.nextDouble() - 0.5) * 0.6, 0.08, (RANDOM.nextDouble() - 0.5) * 0.6);
				}
			}
			default -> {
				for (int i = 0; i < amount * 2; i++) circle(time + i * Math.PI / amount, 0.9, 1.0, sink);
			}
		}
	}

	private static void circle(double angle, double radius, double height, Sink sink) {
		sink.add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
	}
}
