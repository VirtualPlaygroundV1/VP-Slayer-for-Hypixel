package io.github.virtualplaygroundv1.hypixelslayer.client.mixin;

import io.github.virtualplaygroundv1.hypixelslayer.client.gui.FightPreviewWorld;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Kampfvorschau in der Welt: die nur auf diesem Client erzeugten Vorschau Mobs (negative IDs) sind weder anklickbar noch
 * schiebbar. So kann der Spieler sie nicht schlagen (es geht nie ein Paket an den Server) und sie bewegen ihn nicht.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityPuppetMixin {
	@Inject(method = "isPickable()Z", at = @At("HEAD"), cancellable = true)
	private void hypixelslayer$noPick(CallbackInfoReturnable<Boolean> cir) {
		if (FightPreviewWorld.isPuppet((LivingEntity) (Object) this)) cir.setReturnValue(false);
	}

	@Inject(method = "isPushable()Z", at = @At("HEAD"), cancellable = true)
	private void hypixelslayer$noPush(CallbackInfoReturnable<Boolean> cir) {
		if (FightPreviewWorld.isPuppet((LivingEntity) (Object) this)) cir.setReturnValue(false);
	}
}
