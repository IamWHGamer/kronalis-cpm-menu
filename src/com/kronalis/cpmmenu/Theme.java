package com.kronalis.cpmmenu;

import com.tom.cpl.gui.IGui;
import com.tom.cpl.gui.UIColors;

/** Mesma cara do Kronalis WaterMedia Compat e do Nexo Creative. */
public final class Theme {
	public static final String[] NAMES = {"Roxo", "Azul", "Verde", "Vermelho", "Rosa", "Dourado", "Cinza"};
	public static final String[] ACCENTS = {"#9165F5", "#4C8DF5", "#3FBF7F", "#E5484D", "#F06BB5", "#E0A52E", "#9AA0AC"};
	public static final String[] ICONS = {"lobo", "lua", "cristal", "nenhum"};

	public static int BG, PANEL, EDGE, ACCENT, BRIGHT, SEL, HOVER, ON, DISABLED, DEEP, TEXT, MUTED, OFF;

	static {
		set("#9165F5");
	}

	/** Todas as cores do menu saem de uma cor de destaque so. */
	static void set(String hex) {
		int a;
		try {
			a = Integer.parseInt(hex.replace("#", "").trim(), 16) & 0xFFFFFF;
		} catch (RuntimeException e) {
			a = 0x9165F5;
		}
		ACCENT = 0xFF000000 | a;
		BRIGHT = mix(a, 0xFFFFFF, 0.30f);
		BG = mix(0x0A0A10, a, 0.04f) & 0x00FFFFFF | 0xF2000000;
		DEEP = mix(0x08070C, a, 0.03f);
		PANEL = mix(0x17161F, a, 0.10f);
		DISABLED = mix(0x151419, a, 0.06f);
		HOVER = mix(0x17161F, a, 0.24f);
		ON = mix(0x17161F, a, 0.32f);
		SEL = mix(0x17161F, a, 0.52f);
		EDGE = mix(0x25242E, a, 0.26f);
		OFF = mix(0x3E3D48, a, 0.14f);
		TEXT = mix(0xFFFFFF, a, 0.07f);
		MUTED = mix(0xAAA9B4, a, 0.12f);
	}

	private static int mix(int x, int y, float t) {
		int r = 0;
		for (int s = 0; s <= 16; s += 8) r |= Math.round(((x >> s) & 255) * (1 - t) + ((y >> s) & 255) * t) << s;
		return 0xFF000000 | r;
	}

	/** Iconezinhos de 11x11 pixels: . vazio, a destaque, b claro, w branco, k escuro */
	private static final String[] LOBO = {
		"a.........a", "aa.......aa", "aba.....aba", "abaaaaaaaba", "aaaaaaaaaaa", "aakaaaaakaa",
		"aakaaaaakaa", "abaawwwaaba", ".aawwkwwaa.", "..awwwwwa..", "....www...."};
	private static final String[] LUA = {
		"....aaa....", "..aaaa...w.", ".aaab...www", ".aab.....w.", "aaab.......", "aaab.......",
		"aaabb......", ".aaabb...ab", ".aaaabbbaa.", "..aaaaaaa..", "....aaa...."};
	private static final String[] CRISTAL = {
		".....w.....", "....bwa....", "...bbwaa...", "..bbbwaaa..", ".bbbbwaaaa.", "wwwwwwwwwww",
		".aaaabbbbb.", "..aaabbbb..", "...aabbb...", "....abb....", ".....b....."};

	static boolean icon(IGui g, String name, int x, int y) {
		String[] art = "lua".equals(name) ? LUA : "cristal".equals(name) ? CRISTAL : "nenhum".equals(name) ? null : LOBO;
		if (art == null) return false;
		for (int r = 0; r < art.length; r++) {
			for (int c = 0; c < art[r].length(); c++) {
				char p = art[r].charAt(c);
				if (p != '.') g.drawBox(x + c, y + r, 1, 1, p == 'a' ? ACCENT : p == 'b' ? BRIGHT : p == 'w' ? 0xFFFFFFFF : 0xFF17121F);
			}
		}
		return true;
	}

	/** O titulo no topo; vazio esconde. */
	static void header(IGui g, String title, String icon, int cx, int y) {
		if (title == null || title.isEmpty()) return;
		int iw = "nenhum".equals(icon) ? 0 : 15;
		int tw = g.textWidth(title) + iw + 16;
		int x = cx - tw / 2;
		box(g, x, y, tw, 19, 5, BG, EDGE);
		g.drawBox(x + 10, y, tw - 20, 1, ACCENT);
		icon(g, icon, x + 7, y + 4);
		g.drawText(x + 8 + iw, y + 6, title, TEXT);
	}

	private static UIColors saved;

	/** Pinta os controles do proprio CPM (dropdown, slider, popups) enquanto o menu e desenhado. */
	static void apply(UIColors c) {
		if (saved != null) restore(c);
		saved = new UIColors();
		copy(c, saved);
		c.button_border = EDGE;
		c.button_fill = PANEL;
		c.button_hover = SEL;
		c.button_disabled = DISABLED;
		c.button_text_color = TEXT;
		c.button_text_hover = 0xFFFFFFFF;
		c.button_text_disabled = 0xFF7D768F;
		c.slider_bar = DEEP;
		c.label_text_color = TEXT;
		c.panel_background = DEEP;
		c.menu_bar_background = PANEL;
		c.popup_border = ACCENT;
		c.popup_background = DEEP;
		c.select_background = SEL;
	}

	static void restore(UIColors c) {
		if (saved == null) return;
		copy(saved, c);
		saved = null;
	}

	private static void copy(UIColors from, UIColors to) {
		for (java.lang.reflect.Field f : UIColors.class.getFields()) {
			try {
				f.setInt(to, f.getInt(from));
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
		}
	}

	static void round(IGui g, int x, int y, int w, int h, int r, int color) {
		if (w <= 0 || h <= 0) return;
		r = Math.min(r, Math.min(w, h) / 2);
		g.drawBox(x, y + r, w, h - 2 * r, color);
		for (int i = 0; i < r; i++) {
			double d = r - i - 0.5;
			int in = (int) Math.round(r - Math.sqrt(r * r - d * d));
			g.drawBox(x + in, y + i, w - 2 * in, 1, color);
			g.drawBox(x + in, y + h - 1 - i, w - 2 * in, 1, color);
		}
	}

	/** Caixa arredondada com borda. */
	static void box(IGui g, int x, int y, int w, int h, int r, int fill, int edge) {
		round(g, x, y, w, h, r, edge);
		round(g, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), fill);
	}

	/** Os cantinhos destacados da janela. */
	static void corners(IGui g, int x, int y, int w, int h, int color) {
		int n = 7;
		g.drawBox(x + 2, y + 2, n, 1, color);
		g.drawBox(x + 2, y + 2, 1, n, color);
		g.drawBox(x + w - 2 - n, y + 2, n, 1, color);
		g.drawBox(x + w - 3, y + 2, 1, n, color);
		g.drawBox(x + 2, y + h - 3, n, 1, color);
		g.drawBox(x + 2, y + h - 2 - n, 1, n, color);
		g.drawBox(x + w - 2 - n, y + h - 3, n, 1, color);
		g.drawBox(x + w - 3, y + h - 2 - n, 1, n, color);
	}

	static void window(IGui g, int x, int y, int w, int h) {
		box(g, x, y, w, h, 6, BG, EDGE);
		g.drawBox(x + 14, y, w - 28, 1, ACCENT);
		corners(g, x, y, w, h, ACCENT);
	}

	/** Triangulo "play", o simbolo do Kronalis Cinema. */
	static void play(IGui g, int x, int y, int color) {
		for (int i = 0; i < 4; i++) g.drawBox(x + i, y + i, 1, 7 - 2 * i, color);
	}

	/** Chave liga/desliga. */
	static void toggle(IGui g, int x, int y, boolean on) {
		round(g, x, y, 18, 10, 5, on ? ACCENT : OFF);
		round(g, on ? x + 9 : x + 1, y + 1, 8, 8, 4, on ? 0xFFFFFFFF : MUTED);
	}

	static String cut(IGui g, String s, int w) {
		if (g.textWidth(s) <= w) return s;
		while (s.length() > 1 && g.textWidth(s + "..") > w) s = s.substring(0, s.length() - 1);
		return s + "..";
	}
}
