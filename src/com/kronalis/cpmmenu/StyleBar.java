package com.kronalis.cpmmenu;

import com.tom.cpl.gui.Frame;
import com.tom.cpl.gui.elements.InputPopup;

/** A barrinha "Titulo / Tema / Cor / Icone" do modo de edicao. */
final class StyleBar {
	interface Small {
		void add(int x, int y, int w, String text, Runnable r);
	}

	static void draw(Frame frame, Layout l, int mx, int y, int cx, Small small, Runnable changed) {
		int theme = -1;
		for (int i = 0; i < Theme.ACCENTS.length; i++) if (Theme.ACCENTS[i].equalsIgnoreCase(l.theme)) theme = i;
		int icon = 0;
		for (int i = 0; i < Theme.ICONS.length; i++) if (Theme.ICONS[i].equals(l.icon)) icon = i;
		int nextTheme = (theme + 1) % Theme.ACCENTS.length, nextIcon = (icon + 1) % Theme.ICONS.length;
		String[] labels = {"T\u00edtulo...", "Tema: " + (theme < 0 ? "Sua cor" : Theme.NAMES[theme]), "Cor...", "\u00cdcone: " + Theme.ICONS[icon]};
		Runnable[] acts = {
			() -> frame.openPopup(new InputPopup(frame, "T\u00edtulo do menu (vazio esconde)", t -> {
				l.title = t.trim();
				changed.run();
			}, null)),
			() -> {
				l.theme = Theme.ACCENTS[nextTheme];
				Theme.set(l.theme);
				changed.run();
			},
			() -> frame.openPopup(new InputPopup(frame, "Cor em hex, ex: #FF8800", t -> {
				if (t.trim().matches("#?[0-9a-fA-F]{6}")) {
					l.theme = "#" + t.trim().replace("#", "").toUpperCase();
					Theme.set(l.theme);
					changed.run();
				}
			}, null)),
			() -> {
				l.icon = Theme.ICONS[nextIcon];
				changed.run();
			}};
		int total = -2;
		for (String s : labels) total += frame.getGui().textWidth(s) + 12;
		Theme.box(frame.getGui(), cx - total / 2 - 4, y - 2, total + 8, 16, 4, Theme.BG, Theme.ACCENT);
		int x = cx - total / 2;
		for (int i = 0; i < labels.length; i++) {
			int w = frame.getGui().textWidth(labels[i]) + 10;
			small.add(x, y, w, labels[i], acts[i]);
			x += w + 2;
		}
	}
}
