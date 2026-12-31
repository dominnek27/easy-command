package pl.dominnek.easycommand.test;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.ParseResults;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import pl.dominnek.easycommand.EasyCommand;
import pl.dominnek.easycommand.spec.CommandTemplates;
import pl.dominnek.easycommand.spec.GiveCommand;
import pl.dominnek.easycommand.spec.ItemSpec;
import pl.dominnek.easycommand.spec.Presets;

/** Sprawdza moda na prawdziwym serwerze, zanim GitHub wyda nową wersję. */
public class EasyCommandGameTest {
	private static LivingEntity mob(GameTestHelper helper, int x) {
		LivingEntity mob = helper.spawn(EntityTypes.HUSK, x, 2, 2);
		run(helper, "data merge entity " + mob.getUUID() + " {NoAI:1b,PersistenceRequired:1b}");
		for (EquipmentSlot slot : EasyCommand.SLOTS) mob.setItemSlot(slot, ItemStack.EMPTY);
		return mob;
	}

	private static void run(GameTestHelper helper, String command) {
		MinecraftServer server = helper.getLevel().getServer();
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
	}

	/** Wkłada item dokładnie taki, jaki dałoby menu. */
	private static void equip(GameTestHelper helper, LivingEntity mob, String slotName, EquipmentSlot slot, ItemSpec spec) {
		String give = GiveCommand.build(spec, GiveCommand.newId(), "@s", 1);
		String item = give.substring("give @s ".length(), give.length() - " 1".length());
		run(helper, "item replace entity " + mob.getUUID() + " " + slotName + " with " + item);
		check(helper, !mob.getItemBySlot(slot).isEmpty(), "Gra nie przyjęła itemu: " + item);
	}

	private static void kill(GameTestHelper helper, LivingEntity mob) {
		mob.hurtServer(helper.getLevel(), mob.damageSources().generic(), 100000);
	}

	private static void check(GameTestHelper helper, boolean ok, String message) {
		helper.assertTrue(ok, Component.literal(message));
	}

	private static ItemSpec infiniteTotem(double cooldown) {
		ItemSpec spec = new ItemSpec();
		spec.item = "minecraft:totem_of_undying";
		spec.infinite = true; // celowo bez spec.totem
		spec.totemCooldown = cooldown;
		return spec;
	}

	@GameTest(maxTicks = 100)
	public void infiniteTotemSavesManyTimes(GameTestHelper helper) {
		LivingEntity mob = mob(helper, 2);
		equip(helper, mob, "weapon.offhand", EquipmentSlot.OFFHAND, infiniteTotem(0));
		kill(helper, mob);
		check(helper, mob.isAlive(), "Totem nie uratował za pierwszym razem");
		check(helper, !mob.getOffhandItem().isEmpty(), "Totem się zużył");

		helper.runAfterDelay(40, () -> {
			kill(helper, mob);
			check(helper, mob.isAlive() && !mob.getOffhandItem().isEmpty(), "Totem nie uratował za drugim razem");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void totemCooldownWorks(GameTestHelper helper) {
		LivingEntity mob = mob(helper, 2);
		equip(helper, mob, "weapon.mainhand", EquipmentSlot.MAINHAND, infiniteTotem(60));
		kill(helper, mob);
		check(helper, mob.isAlive(), "Totem z cooldownem nie uratował");

		helper.runAfterDelay(40, () -> {
			kill(helper, mob);
			check(helper, !mob.isAlive(), "Totem zadziałał mimo cooldownu");
			helper.succeed();
		});
	}

	@GameTest
	public void breakerDestroysTotem(GameTestHelper helper) {
		LivingEntity victim = mob(helper, 2);
		LivingEntity attacker = mob(helper, 4);
		ItemSpec totem = infiniteTotem(0);
		totem.breaker = "minecraft:mace";
		equip(helper, victim, "weapon.offhand", EquipmentSlot.OFFHAND, totem);
		ItemSpec mace = new ItemSpec();
		mace.item = "minecraft:mace";
		equip(helper, attacker, "weapon.mainhand", EquipmentSlot.MAINHAND, mace);
		victim.hurtServer(helper.getLevel(), victim.damageSources().mobAttack(attacker), 100000);
		check(helper, victim.getOffhandItem().isEmpty(), "Buzdygan nie zniszczył totemu");
		check(helper, !victim.isAlive(), "Zniszczony totem i tak uratował");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void heartsStack(GameTestHelper helper) {
		LivingEntity mob = mob(helper, 2);
		float base = mob.getMaxHealth();
		ItemSpec sword = new ItemSpec();
		sword.stats.put("max_health", 10.0);
		ItemSpec helmet = new ItemSpec();
		helmet.item = "minecraft:diamond_helmet";
		helmet.stats.put("max_health", 6.0);
		equip(helper, mob, "weapon.mainhand", EquipmentSlot.MAINHAND, sword);
		equip(helper, mob, "armor.head", EquipmentSlot.HEAD, helmet);

		helper.runAfterDelay(5, () -> {
			check(helper, mob.getMaxHealth() == base + 16, "Serca się nie sumują: " + mob.getMaxHealth());
			mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		});
		helper.runAfterDelay(10, () -> {
			check(helper, mob.getMaxHealth() == base + 6, "Zdjęcie miecza zabrało też serca z hełmu: " + mob.getMaxHealth());
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void zoneAppearsAndDisappears(GameTestHelper helper) {
		BlockPos floor = helper.absolutePos(new BlockPos(3, 1, 3));
		run(helper, "setblock " + floor.getX() + " " + floor.getY() + " " + floor.getZ() + " stone");
		LivingEntity mob = mob(helper, 5);
		FakePlayer player = FakePlayer.get(helper.getLevel());

		ItemSpec spec = new ItemSpec();
		spec.item = "minecraft:emerald_block";
		spec.infinite = true;
		spec.zone = true;
		spec.zoneSeconds = 2;
		spec.zoneCooldown = 0;
		spec.zoneTarget = "mobs";
		spec.zoneEffects.put("speed", 3);
		equip(helper, mob, "weapon.mainhand", EquipmentSlot.MAINHAND, spec);
		ItemStack stack = mob.getMainHandItem().copy();
		mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);

		InteractionResult result = UseBlockCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false));
		check(helper, result == InteractionResult.SUCCESS, "Bloku strefy nie da się postawić");
		check(helper, stack.getCount() == 1, "Nieskończony blok się zużył");
		check(helper, !helper.getLevel().getBlockState(floor.above()).isAir(), "Blok się nie pojawił");

		helper.runAfterDelay(20, () -> check(helper, !mob.getActiveEffects().isEmpty(), "Strefa nie daje efektów"));
		helper.runAfterDelay(60, () -> {
			check(helper, helper.getLevel().getBlockState(floor.above()).isAir(), "Blok strefy nie zniknął");
			helper.succeed();
		});
	}

	@GameTest
	public void everyUseAbilityRuns(GameTestHelper helper) {
		LivingEntity mob = mob(helper, 2);
		FakePlayer player = FakePlayer.get(helper.getLevel());
		BlockPos at = helper.absolutePos(new BlockPos(3, 2, 3));

		for (String ability : List.of("dash", "jump", "teleport", "push", "pull", "heal", "effects")) {
			ItemSpec spec = new ItemSpec();
			spec.useAbility = ability;
			spec.useEffects.put("speed", 1);
			equip(helper, mob, "weapon.mainhand", EquipmentSlot.MAINHAND, spec);
			ItemStack stack = mob.getMainHandItem().copy();
			player.setPos(at.getX(), at.getY(), at.getZ());
			player.setItemInHand(InteractionHand.MAIN_HAND, stack);
			check(helper, use(helper, player) == InteractionResult.SUCCESS, "Moc nie działa: " + ability);
			check(helper, player.getCooldowns().isOnCooldown(stack), "Brak cooldownu: " + ability);
			check(helper, use(helper, player) == InteractionResult.FAIL, "Moc działa mimo cooldownu: " + ability);
		}

		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		helper.succeed();
	}

	private static InteractionResult use(GameTestHelper helper, FakePlayer player) {
		return UseItemCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND);
	}

	/** Składnia wszystkich komend z menu, z domyślnymi wartościami. */
	@GameTest
	public void everyCommandIsValid(GameTestHelper helper) {
		List<String> commands = new ArrayList<>();

		for (CommandTemplates.Template template : CommandTemplates.all()) {
			commands.add(CommandTemplates.build(template, template.fields().stream().map(CommandTemplates.Field::value).toList()));
		}

		new Presets(java.nio.file.Path.of("brak-takiego-pliku.json")).items.values()
				.forEach(spec -> commands.add(GiveCommand.build(spec, GiveCommand.newId(), "@s", 1)));
		commands.add(CommandTemplates.commandBlock("repeating_command_block", "say \"hej\"", true, true));

		MinecraftServer server = helper.getLevel().getServer();
		List<String> bad = new ArrayList<>();

		for (String command : commands) {
			// Te wymagają istniejącej tabeli albo drużyny.
			if (command.startsWith("scoreboard") || command.startsWith("team")) continue;
			ParseResults<CommandSourceStack> parsed = server.getCommands().getDispatcher().parse(command, server.createCommandSourceStack());
			if (parsed.getReader().canRead() || parsed.getContext().getLastChild().getCommand() == null) bad.add(command + " " + parsed.getExceptions().values());
		}

		check(helper, bad.isEmpty(), "Złe komendy: " + String.join(" | ", bad));
		helper.succeed();
	}
}
