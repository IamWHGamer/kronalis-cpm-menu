package com.kronalis.cpmmenu;

import com.tom.cpl.gui.IGui;

/** Cores usadas enquanto o CPM monta a lista de modelos. */
public final class ListColors {
	public static void apply(IGui gui) {
		Layout l = Layout.read();
		if (l != null && l.models_screen != null && !l.models_screen.enabled) return;
		Theme.set(l == null ? "#9165F5" : l.theme);
		Theme.apply(gui.getColors());
		gui.getColors().button_hover = Theme.BRIGHT;   // cor do nome do modelo em uso
	}

	public static void restore(IGui gui) {
		Theme.restore(gui.getColors());
	}
}
