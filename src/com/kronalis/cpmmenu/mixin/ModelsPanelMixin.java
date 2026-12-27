package com.kronalis.cpmmenu.mixin;

import java.util.List;
import java.util.function.Consumer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.kronalis.cpmmenu.KModels;
import com.kronalis.cpmmenu.ListColors;
import com.kronalis.cpmmenu.ModelsAccess;
import com.tom.cpl.gui.elements.Button;
import com.tom.cpl.gui.elements.ScrollPanel;
import com.tom.cpl.math.Vec2i;
import com.tom.cpm.shared.gui.panel.ModelDisplayPanel;
import com.tom.cpm.shared.gui.panel.ModelsPanel;

@Mixin(value = ModelsPanel.class, remap = false)
public abstract class ModelsPanelMixin implements ModelsAccess {
	@Shadow private ScrollPanel list;
	@Shadow private ModelDisplayPanel display;
	@Shadow private Button set;
	@Shadow private Button upload;
	@Shadow private Button simpleSkin;
	@Shadow private List<Consumer<Vec2i>> sizeSetters;
	@Shadow private Vec2i size;

	@Override
	public KModels.Parts kronalis$parts() {
		KModels.Parts p = new KModels.Parts();
		p.list = list;
		p.preview = display;
		p.apply = set;
		p.upload = upload;
		p.skin = simpleSkin;
		p.resizeList = s -> {
			size = s;
			sizeSetters.forEach(c -> c.accept(s));
		};
		return p;
	}

	/** A lista escolhe as cores quando e montada, entao o tema entra aqui tambem. */
	@Inject(method = "loadModelList", at = @At("HEAD"), remap = false)
	private void kronalis$colors(CallbackInfo ci) {
		ListColors.apply(((ModelsPanel) (Object) this).getGui());
	}

	@Inject(method = "loadModelList", at = @At("RETURN"), remap = false)
	private void kronalis$restore(CallbackInfo ci) {
		ListColors.restore(((ModelsPanel) (Object) this).getGui());
	}
}
