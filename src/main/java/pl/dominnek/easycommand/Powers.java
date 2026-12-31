package pl.dominnek.easycommand;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Moce po kliknięciu i przy uderzeniu, nieskończone totemy oraz niszczenie nieskończonych itemów. */
public final class Powers {
	/** Cooldowny, których nie widać na itemie: "gracz/item/rodzaj" -> tick końca. */
	private static final Map<String, Integer> COOLDOWNS = new HashMap<>();
	/** Moc sama zadaje obrażenia, więc bez tego wywoływałaby się w kółko. */
	private static boolean busy;

	private Powers() { }

	static void register() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			ItemStack stack = player.getItemInHand(hand);
			HeldTag tag = EasyCommand.tag(stack);
			if (player.isSpectator() || tag.useAbility() == null) return InteractionResult.PASS;
			if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;
			if (player instanceof ServerPlayer serverPlayer) use(serverPlayer, stack, tag);
			return InteractionResult.SUCCESS;
		});

		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (busy || blocked || !(source.getEntity() instanceof LivingEntity attacker) || attacker == entity) return;
			breakInfinite(entity, attacker);
			hit(attacker, entity);
		});

		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> !useTotem(entity, source));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> COOLDOWNS.clear());
	}

	private static void use(ServerPlayer player, ItemStack stack, HeldTag tag) {
		HeldTag.Ability ability = tag.useAbility();
		// Minimum pół sekundy, bo przytrzymany PPM klika kilka razy na sekundę.
		player.getCooldowns().addCooldown(stack, Math.max(10, (int) (ability.cooldown() * 20)));
		EasyCommand.giveAll(player, tag.use(), effectTime(tag, "tu"));
		run(ability, player, null);
	}

	private static void hit(LivingEntity attacker, LivingEntity target) {
		HeldTag tag = EasyCommand.tag(attacker.getMainHandItem());
		HeldTag.Ability ability = tag.hitAbility();
		if (ability == null && tag.hit().isEmpty()) return;
		if (ability != null && !ready(attacker, tag, "hit", ability.cooldown())) return;
		EasyCommand.giveAll(target, tag.hit(), effectTime(tag, "th"));
		if (ability != null) run(ability, attacker, target);
	}

	static int effectTime(HeldTag tag, String key) {
		try {
			return Math.max(1, Math.min(3600, Integer.parseInt(tag.text(key)))) * 20;
		} catch (NumberFormatException e) {
			return 100;
		}
	}

	private static boolean ready(LivingEntity owner, HeldTag tag, String kind, double seconds) {
		if (seconds <= 0) return true;
		int now = owner.level().getServer().getTickCount();
		String key = owner.getUUID() + "/" + tag.uid() + "/" + kind;
		if (COOLDOWNS.getOrDefault(key, 0) > now) return false;
		if (COOLDOWNS.size() > 1000) COOLDOWNS.values().removeIf(end -> end <= now);
		COOLDOWNS.put(key, now + (int) (seconds * 20));
		return true;
	}

	/** target = null, gdy moc odpalił klik. */
	private static void run(HeldTag.Ability ability, LivingEntity owner, LivingEntity target) {
		if (!(owner.level() instanceof ServerLevel level)) return;
		int power = ability.power();
		Vec3 look = owner.getLookAngle();
		busy = true;

		try {
			switch (ability.id()) {
				case "dash" -> {
					move(owner, look.scale(0.5 + power * 0.3).add(0, 0.2, 0));
					effect(level, owner, "cloud", 15, "entity.breeze.jump");
				}
				case "jump" -> {
					move(owner, new Vec3(look.x * 0.3, 0.4 + power * 0.2, look.z * 0.3));
					effect(level, owner, "cloud", 15, "entity.breeze.jump");
				}
				case "teleport" -> teleport(level, owner, power * 5);
				case "fireball" -> {
					LargeFireball ball = new LargeFireball(level, owner, look, Math.max(1, power / 2));
					ball.setPos(owner.getX() + look.x * 1.5, owner.getEyeY() - 0.3 + look.y * 1.5, owner.getZ() + look.z * 1.5);
					level.addFreshEntity(ball);
					effect(level, owner, "flame", 10, "entity.blaze.shoot");
				}
				case "lightning" -> lightning(level, target != null ? target.position() : aim(level, owner, 20 + power * 5), power);
				case "explosion" -> {
					Vec3 at = target != null ? target.position() : aim(level, owner, 5 + power * 3);
					// NONE = nie niszczy bloków.
					level.explode(owner, at.x, at.y + 0.5, at.z, 1 + power * 0.6F, Level.ExplosionInteraction.NONE);
				}
				case "push", "pull" -> {
					double side = ability.id().equals("push") ? 1 : -1;
					List<LivingEntity> targets = target != null ? List.of(target)
							: level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(3 + power));

					for (LivingEntity other : targets) {
						if (other == owner || other.isSpectator()) continue;
						Vec3 away = other.position().subtract(owner.position());
						Vec3 flat = new Vec3(away.x, 0, away.z).normalize();
						move(other, flat.scale(side * (0.4 + power * 0.2)).add(0, 0.35, 0));
					}

					effect(level, owner, "gust", 1, "entity.breeze.wind_burst");
				}
				case "launch" -> {
					if (target != null) move(target, new Vec3(0, 0.4 + power * 0.15, 0));
				}
				case "fire" -> {
					if (target != null) target.igniteForSeconds(power * 2F);
				}
				case "heal", "lifesteal" -> {
					owner.heal(ability.id().equals("heal") ? power * 2F : power);
					effect(level, owner, "heart", 6, "entity.player.levelup");
				}
				default -> { }
			}
		} finally {
			busy = false;
		}
	}

	private static void move(Entity entity, Vec3 speed) {
		entity.setDeltaMovement(speed);
		entity.hurtMarked = true; // wysyła ruch też do samego gracza
		entity.resetFallDistance();
	}

	private static void lightning(ServerLevel level, Vec3 at, int power) {
		for (int i = 0; i < Math.max(1, power / 3); i++) {
			LightningBolt bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, level);
			bolt.setPos(at.x, at.y, at.z);
			level.addFreshEntity(bolt);
		}
	}

	private static Vec3 aim(ServerLevel level, LivingEntity owner, double range) {
		Vec3 from = owner.getEyePosition();
		Vec3 to = from.add(owner.getLookAngle().scale(range));
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner)).getLocation();
	}

	/** Teleport w stronę patrzenia, cofany po kawałku, aż gracz się zmieści. */
	private static void teleport(ServerLevel level, LivingEntity owner, double range) {
		Vec3 from = owner.getEyePosition();
		Vec3 look = owner.getLookAngle();
		double free = aim(level, owner, range).distanceTo(from);

		for (double distance = free; distance > 1; distance -= 0.25) {
			for (double drop = 0; drop <= owner.getEyeHeight(); drop += owner.getEyeHeight() / 2) {
				Vec3 feet = from.add(look.scale(distance)).subtract(0, drop, 0);
				if (!level.noCollision(owner, owner.getBoundingBox().move(feet.subtract(owner.position())))) continue;
				effect(level, owner, "portal", 30, "entity.enderman.teleport");
				owner.teleportTo(feet.x, feet.y, feet.z);
				owner.resetFallDistance();
				effect(level, owner, "portal", 30, "entity.enderman.teleport");
				return;
			}
		}
	}

	static void effect(ServerLevel level, Entity at, String particle, int count, String sound) {
		ParticleOptions options = EasyCommand.simpleParticle(particle);
		if (options != null) level.sendParticles(options, at.getX(), at.getY() + 1, at.getZ(), count, 0.4, 0.5, 0.4, 0.05);
		SoundEvent event = BuiltInRegistries.SOUND_EVENT.getOptional(Identifier.tryParse(sound)).orElse(null);
		if (event != null) level.playSound(null, at.getX(), at.getY(), at.getZ(), event, SoundSource.PLAYERS, 1, 1);
	}

	// ---- nieskończony totem i niszczenie ----

	private static boolean useTotem(LivingEntity entity, DamageSource source) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(entity.level() instanceof ServerLevel level)) return false;
		// Cios itemem, który niszczy totem, najpierw go rozwala, więc już nie uratuje.
		if (source.getEntity() instanceof LivingEntity attacker && attacker != entity) breakInfinite(entity, attacker);

		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack stack = entity.getItemInHand(hand);
			HeldTag tag = EasyCommand.tag(stack);
			double cooldown = tag.totemCooldown();
			// Itemy z 1.2.0: nieskończony totem bez włączonego "Działa jak totem".
			if (cooldown < 0 && tag.infinite() && BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals("minecraft:totem_of_undying")) cooldown = 0;
			if (cooldown < 0 || !ready(entity, tag, "totem", cooldown)) continue;

			entity.setHealth(1);
			entity.removeAllEffects();
			EasyCommand.giveAll(entity, Map.of("regeneration", 2), 900);
			EasyCommand.giveAll(entity, Map.of("absorption", 2), 100);
			EasyCommand.giveAll(entity, Map.of("fire_resistance", 1), 800);
			level.broadcastEntityEvent(entity, (byte) 35); // animacja totemu
			if (entity instanceof Player player && cooldown > 0) player.getCooldowns().addCooldown(stack, (int) (cooldown * 20));
			return true;
		}

		return false;
	}

	private static void breakInfinite(LivingEntity victim, LivingEntity attacker) {
		ItemStack weapon = attacker.getMainHandItem();
		if (weapon.isEmpty() || !(victim.level() instanceof ServerLevel level)) return;
		boolean destroyer = EasyCommand.tag(weapon).destroyer();
		String weaponId = BuiltInRegistries.ITEM.getKey(weapon.getItem()).toString();

		for (EquipmentSlot slot : EasyCommand.SLOTS) {
			ItemStack stack = victim.getItemBySlot(slot);
			HeldTag tag = EasyCommand.tag(stack);
			if (!tag.infinite() || !destroyer && !weaponId.equals(tag.text("kb"))) continue;

			Component name = stack.getHoverName();
			victim.setItemSlot(slot, ItemStack.EMPTY);
			effect(level, victim, "crit", 25, "entity.item.break");
			if (victim instanceof ServerPlayer player) player.sendOverlayMessage(Component.literal("Zniszczono: ").append(name));
			if (attacker instanceof ServerPlayer player) player.sendOverlayMessage(Component.literal("Zniszczyłeś: ").append(name));
		}
	}
}
