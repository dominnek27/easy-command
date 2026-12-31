package pl.dominnek.easycommand;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/** Bloki strefy: po postawieniu dają efekty dookoła, a po czasie znikają. */
public final class Zones {
	private record Active(ServerLevel level, BlockPos pos, Block block, HeldTag tag, UUID owner, int end) { }

	private static final List<Active> ACTIVE = new ArrayList<>();

	private Zones() { }

	static void register() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			ItemStack stack = player.getItemInHand(hand);
			HeldTag tag = EasyCommand.tag(stack);
			if (player.isSpectator() || tag.zone() == null || !(stack.getItem() instanceof BlockItem item)) return InteractionResult.PASS;
			if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;

			BlockPos pos = level.getBlockState(hit.getBlockPos()).canBeReplaced() ? hit.getBlockPos() : hit.getBlockPos().relative(hit.getDirection());
			if (!level.getBlockState(pos).canBeReplaced() || !level.getEntitiesOfClass(LivingEntity.class, box(pos, 0)).isEmpty()) return InteractionResult.FAIL;

			if (player instanceof ServerPlayer serverPlayer) {
				ServerLevel serverLevel = serverPlayer.level();
				if (!serverLevel.setBlockAndUpdate(pos, item.getBlock().defaultBlockState())) return InteractionResult.FAIL;
				int now = serverLevel.getServer().getTickCount();
				ACTIVE.add(new Active(serverLevel, pos, item.getBlock(), tag, player.getUUID(), now + tag.zone().seconds() * 20));
				Powers.effect(serverLevel, player, "happy_villager", 5, "block.beacon.activate");
				int cooldown = (int) (tag.zone().cooldown() * 20);
				if (cooldown > 0) player.getCooldowns().addCooldown(stack, cooldown);
				stack.consume(1, player); // nieskończony zostaje w ręce
			}

			return InteractionResult.SUCCESS;
		});

		// Rozwalony blok strefy po prostu znika, inaczej dałoby się go kopiować.
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> {
			for (Active zone : ACTIVE) {
				if (zone.level() == level && zone.pos().equals(pos)) {
					level.removeBlock(pos, false);
					return false;
				}
			}

			return true;
		});

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			int now = server.getTickCount();

			for (Iterator<Active> all = ACTIVE.iterator(); all.hasNext();) {
				Active zone = all.next();

				if (now >= zone.end()) {
					remove(zone);
					all.remove();
				} else if (zone.level().isLoaded(zone.pos())) {
					if (!standing(zone)) all.remove();
					else tick(zone, now);
				}
			}
		});

		// Przed wyłączeniem świata bloki znikają, żeby nie zostały na zawsze.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			ACTIVE.forEach(Zones::remove);
			ACTIVE.clear();
		});
	}

	private static boolean standing(Active zone) {
		return zone.level().getBlockState(zone.pos()).getBlock() == zone.block();
	}

	private static void remove(Active zone) {
		if (standing(zone)) zone.level().removeBlock(zone.pos(), false);
	}

	private static void tick(Active zone, int now) {
		int radius = zone.tag().zone().radius();
		double x = zone.pos().getX() + 0.5, y = zone.pos().getY() + 0.2, z = zone.pos().getZ() + 0.5;

		if (now % 5 == 0) {
			ParticleOptions particle = EasyCommand.particle(zone.tag(), now);
			if (particle == null) particle = EasyCommand.simpleParticle("happy_villager");
			int points = 8 + radius * 4;

			for (int i = 0; i < points && particle != null; i++) {
				double angle = Math.PI * 2 * i / points + now * 0.02;
				zone.level().sendParticles(particle, x + Math.cos(angle) * radius, y, z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
			}
		}

		if (now % 10 != 0) return;

		for (LivingEntity entity : zone.level().getEntitiesOfClass(LivingEntity.class, box(zone.pos(), radius))) {
			double dx = entity.getX() - x, dz = entity.getZ() - z;
			if (dx * dx + dz * dz > radius * radius || !matches(zone, entity)) continue;
			EasyCommand.giveAll(entity, zone.tag().zoneEffects(), 60);
		}
	}

	private static boolean matches(Active zone, LivingEntity entity) {
		boolean player = entity instanceof Player;
		if (entity.isSpectator()) return false;

		return switch (zone.tag().zone().target()) {
			case "me" -> entity.getUUID().equals(zone.owner());
			case "others" -> player && !entity.getUUID().equals(zone.owner());
			case "mobs" -> !player;
			case "living" -> true;
			default -> player;
		};
	}

	private static AABB box(BlockPos pos, double grow) {
		return new AABB(pos.getX() - grow, pos.getY() - grow, pos.getZ() - grow,
				pos.getX() + 1 + grow, pos.getY() + 1 + grow, pos.getZ() + 1 + grow);
	}
}
