package pl.dominnek.easycommand.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import pl.dominnek.easycommand.EasyCommand;

/** Nieskończone itemy: użycie (jedzenie, stawianie, rzucanie) ich nie zużywa. */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
	@Inject(method = "consume(ILnet/minecraft/world/entity/LivingEntity;)V", at = @At("HEAD"), cancellable = true)
	private void easycommand$infinite(int amount, LivingEntity owner, CallbackInfo info) {
		if (EasyCommand.tag((ItemStack) (Object) this).infinite()) info.cancel();
	}
}
