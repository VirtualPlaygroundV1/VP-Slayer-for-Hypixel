package io.github.virtualplaygroundv1.hypixelslayer.client.mixin;

import io.github.virtualplaygroundv1.hypixelslayer.client.bosshelp.BossHelper;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Große Bildschirm-Titel mitlesen (z. B. die Anweisung der Vampire-Fähigkeit Impel). */
@Mixin(Hud.class)
public abstract class HudMixin {
	@Inject(method = "setTitle(Lnet/minecraft/network/chat/Component;)V", at = @At("HEAD"))
	private void hypixelslayer$title(Component title, CallbackInfo ci) {
		BossHelper.onTitle(title, false);
	}

	@Inject(method = "setSubtitle(Lnet/minecraft/network/chat/Component;)V", at = @At("HEAD"))
	private void hypixelslayer$subtitle(Component subtitle, CallbackInfo ci) {
		BossHelper.onTitle(subtitle, true);
	}
}
