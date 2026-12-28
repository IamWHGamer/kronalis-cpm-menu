package com.kronalis.cpmmenu.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.kronalis.cpmmenu.KMenu;
import com.tom.cpl.gui.MouseEvent;
import com.tom.cpl.gui.elements.Panel;
import com.tom.cpm.shared.definition.ModelDefinition;
import com.tom.cpm.shared.definition.ModelDefinition.ModelLoadingState;
import com.tom.cpm.shared.gui.GestureGui;
import com.tom.cpm.shared.gui.gesture.IGestureButton;

@Mixin(value = GestureGui.class, remap = false)
public abstract class GestureGuiMixin {
	@Shadow private ModelDefinition def;
	@Shadow private ModelLoadingState state;
	@Shadow private List<IGestureButton> buttons;
	@Unique private KMenu kronalis$menu;

	@Inject(method = "initContent", at = @At("HEAD"), cancellable = true, remap = false)
	private void kronalis$build(Panel p, CallbackInfo ci) {
		if (kronalis$menu == null) kronalis$menu = new KMenu((GestureGui) (Object) this);
		if (kronalis$menu.build(p, def, buttons)) {
			state = def.getResolveState();
			ci.cancel();
		}
	}

	@Inject(method = "initContent", at = @At("TAIL"), remap = false)
	private void kronalis$original(Panel p, CallbackInfo ci) {
		kronalis$menu.addToOriginal(p);
	}

	@Inject(method = "draw", at = @At("HEAD"), remap = false)
	private void kronalis$refresh(MouseEvent event, float partialTicks, CallbackInfo ci) {
		if (kronalis$menu != null) {
			kronalis$menu.refreshIfDirty();
			kronalis$menu.beforeDraw();
		}
	}

	@Inject(method = "draw", at = @At("RETURN"), remap = false)
	private void kronalis$restoreColors(MouseEvent event, float partialTicks, CallbackInfo ci) {
		if (kronalis$menu != null) kronalis$menu.afterDraw();
	}

	@Inject(method = "tick()V", at = @At("HEAD"), remap = false)
	private void kronalis$scale(CallbackInfo ci) {
		if (kronalis$menu != null) kronalis$menu.tick();
	}

	@Inject(method = "valueChanged", at = @At("HEAD"), remap = false)
	private void kronalis$saveProperties(CallbackInfo ci) {
		if (kronalis$menu != null) kronalis$menu.saveProperties(def);
	}
}
