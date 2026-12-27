package com.kronalis.cpmmenu.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.kronalis.cpmmenu.KModels;
import com.kronalis.cpmmenu.ModelsAccess;
import com.kronalis.cpmmenu.ModelsScreen;
import com.tom.cpl.gui.elements.GuiElement;
import com.tom.cpm.shared.gui.ModelsGui;
import com.tom.cpm.shared.gui.panel.ModelsPanel;

@Mixin(value = ModelsGui.class, remap = false)
public abstract class ModelsGuiMixin implements ModelsScreen {
	@Shadow private ModelsPanel panel;
	@Unique private KModels kronalis$models;

	@Inject(method = "initFrame", at = @At("TAIL"), remap = false)
	private void kronalis$install(int width, int height, CallbackInfo ci) {
		ModelsGui frame = (ModelsGui) (Object) this;
		KModels.Parts parts = ((ModelsAccess) panel).kronalis$parts();
		parts.editor = frame.getElements().get(frame.getElements().size() - 1);   // "Open Skin Editor"
		kronalis$models = new KModels(frame, parts, width, height);
		kronalis$models.install(frame.getElements(), panel);
	}

	@Override
	public KModels kronalis$models() {
		return kronalis$models;
	}
}
