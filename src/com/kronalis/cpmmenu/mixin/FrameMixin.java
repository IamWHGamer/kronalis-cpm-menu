package com.kronalis.cpmmenu.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.kronalis.cpmmenu.ModelsScreen;
import com.tom.cpl.gui.Frame;

/** Pinta a tela "Models" (e os popups dela) com o tema durante o desenho. */
@Mixin(value = Frame.class, remap = false)
public abstract class FrameMixin {
	@Inject(method = "tick()V", at = @At("HEAD"), remap = false)
	private void kronalis$scale(CallbackInfo ci) {
		if (this instanceof ModelsScreen s && s.kronalis$models() != null) s.kronalis$models().tick();
	}

	@Inject(method = "draw(IIF)V", at = @At("HEAD"), cancellable = true, remap = false)
	private void kronalis$before(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
		if (this instanceof ModelsScreen s && s.kronalis$models() != null) {
			if (s.kronalis$models().waiting()) ci.cancel();
			else s.kronalis$models().beforeDraw();
		}
	}

	@Inject(method = "draw(IIF)V", at = @At("RETURN"), remap = false)
	private void kronalis$after(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
		if (this instanceof ModelsScreen s && s.kronalis$models() != null) s.kronalis$models().afterDraw();
	}
}
