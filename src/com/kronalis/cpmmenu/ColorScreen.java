package com.kronalis.cpmmenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.tom.cpl.gui.MouseEvent;
import com.tom.cpl.gui.elements.GuiElement;
import com.tom.cpl.gui.elements.Panel;
import com.tom.cpl.gui.elements.TextField;
import com.tom.cpl.math.Box;
import com.tom.cpm.shared.parts.anim.menu.AbstractDropdownButtonData;
import com.tom.cpm.shared.parts.anim.menu.AbstractGestureButtonData;
import com.tom.cpm.shared.parts.anim.menu.BoolParameterToggleButtonData;
import com.tom.cpm.shared.parts.anim.menu.CustomPoseGestureButtonData;

/** Tela "Cores": escolhe a cor (ou gradiente) do nome de cada toggle e animacao deste modelo. */
public class ColorScreen extends Panel {
	private static final int ROW = 13;
	private static final int[] PRESETS = {0xFFFFFF, 0xF54927, 0xF5A027, 0xF5E027, 0x4CD964, 0x27D3F5, 0x4C8DF5, 0x9165F5, 0xF06BB5, 0x9AA0AC, 0x222228};
	/** copiar e colar entre itens */
	private static int[] clip;

	static class Entry {
		final String id, name;
		final boolean child;
		Entry(String id, String name, boolean child) { this.id = id; this.name = name; this.child = child; }
	}

	private static class Hit {
		final Box box;
		final Runnable click;
		Hit(Box box, Runnable click) { this.box = box; this.click = click; }
	}

	private final KMenu menu;
	private final Cores cores;
	private final List<Entry> entries;
	private final List<Hit> hits = new ArrayList<>();
	private final TextField hex;
	private int selected, stop, scroll;
	private float h, s, v;
	/** cor de onde sai a fileira de tons */
	private int base;
	private int drag;                                  // 1 = quadrado, 2 = matiz
	private boolean settingText;
	private final int wx, wy, ww, wh, lx, ly, lw, lh, rx, rw, svY, svH, hueY, hexY, stopY, shadeY, presetY, buttonY;

	static List<Entry> entries(Map<String, AbstractGestureButtonData> actions) {
		List<Entry> out = new ArrayList<>();
		actions.forEach((id, d) -> {
			boolean drop = d instanceof AbstractDropdownButtonData;
			if (!drop && !(d instanceof BoolParameterToggleButtonData) && !(d instanceof CustomPoseGestureButtonData)) return;
			if (Cores.setupOuFinish(d.getName())) return;
			out.add(new Entry(id, d.getName(), false));
			if (drop) for (String o : ((AbstractDropdownButtonData) d).getActiveOptions())
				if (!o.isEmpty() && !Cores.setupOuFinish(o)) out.add(new Entry(optionId(id, o), o, true));
		});
		return out;
	}

	static String optionId(String id, String option) {
		return id + "/" + option;
	}

	ColorScreen(KMenu menu, Map<String, AbstractGestureButtonData> actions, int sw, int sh) {
		super(menu.gui);
		this.menu = menu;
		this.cores = menu.cores;
		this.entries = entries(actions);
		setBounds(new Box(0, 0, sw, sh));
		ww = Math.min(sw - 8, 470);
		wh = Math.min(sh - 8, 300);
		wx = (sw - ww) / 2;
		wy = (sh - wh) / 2;
		lx = wx + 6;
		ly = wy + 22;
		lw = Math.min(180, ww * 2 / 5);
		lh = wh - 28;
		rx = lx + lw + 8;
		rw = wx + ww - 6 - rx;
		buttonY = wy + wh - 20;
		presetY = buttonY - 15;
		shadeY = presetY - 15;
		stopY = shadeY - 17;
		hexY = stopY - 19;
		hueY = hexY - 14;
		svY = ly + 20;
		svH = Math.max(24, hueY - 4 - svY);
		hex = new TextField(menu.gui);
		hex.setBounds(new Box(rx + 26, hexY, rw - 26, 15));
		hex.setBackgroundColor(Theme.DEEP);
		hex.setEventListener(this::typed);
		addElement(hex);
		select(0);
	}

	private Entry entry() {
		return entries.isEmpty() ? null : entries.get(selected);
	}

	private int[] stops() {
		Entry e = entry();
		return e == null ? null : cores.get(e.id);
	}

	/** A cor que o seletor esta editando. */
	private int current() {
		int[] c = stops();
		return c == null ? 0xFFFFFF : c[Math.min(stop, c.length - 1)];
	}

	private void select(int i) {
		selected = i;
		stop = 0;
		load(current());
	}

	/** Leva o seletor e o campo HEX para esta cor. */
	private void load(int color) {
		base = color;
		picker(color);
		text(Cores.hex(color));
	}

	private void picker(int color) {
		float r = ((color >> 16) & 255) / 255f, g = ((color >> 8) & 255) / 255f, b = (color & 255) / 255f;
		float max = Math.max(r, Math.max(g, b)), d = max - Math.min(r, Math.min(g, b));
		if (d > 0) {
			float x = max == r ? (g - b) / d : max == g ? (b - r) / d + 2 : (r - g) / d + 4;
			h = ((x / 6) % 1 + 1) % 1;
		}
		s = max == 0 ? 0 : d / max;
		v = max;
	}

	static int hsv(float h, float s, float v) {
		float x = (h % 1) * 6;
		int i = (int) x;
		float f = x - i, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
		float[] c = i == 0 ? new float[] {v, t, p} : i == 1 ? new float[] {q, v, p} : i == 2 ? new float[] {p, v, t}
				: i == 3 ? new float[] {p, q, v} : i == 4 ? new float[] {t, p, v} : new float[] {v, p, q};
		return Math.round(c[0] * 255) << 16 | Math.round(c[1] * 255) << 8 | Math.round(c[2] * 255);
	}

	private void text(String t) {
		settingText = true;
		hex.setText(t);
		settingText = false;
	}

	/** Troca a cor do ponto selecionado do gradiente. */
	private void put(int color) {
		Entry e = entry();
		if (e == null) return;
		int[] c = stops();
		if (c == null) c = new int[] {color};
		stop = Math.min(stop, c.length - 1);
		c[stop] = color;
		cores.set(e.id, c);
	}

	private void typed() {
		if (settingText || entry() == null) return;
		int[] c = Cores.parse(hex.getText());
		if (c == null) return;
		if (c.length == 1) {
			put(c[0]);
			base = c[0];
			picker(c[0]);
		} else {             // varias cores coladas de uma vez: vira o gradiente inteiro
			cores.set(entry().id, c);
			stop = 0;
			base = c[0];
			picker(c[0]);
		}
		Cores.save();
	}

	private void apply(int[] c) {
		if (entry() == null) return;
		cores.set(entry().id, c);
		stop = 0;
		load(current());
		Cores.save();
	}

	private void addStop() {
		int[] c = stops();
		if (c == null) c = new int[] {current()};
		if (c.length >= Cores.MAX_STOPS) return;
		int[] n = java.util.Arrays.copyOf(c, c.length + 1);
		int last = c[c.length - 1];
		n[c.length] = Cores.mix(last, ((last >> 16 & 255) + (last >> 8 & 255) + (last & 255)) > 380 ? 0x000000 : 0xFFFFFF, 0.55f);
		cores.set(entry().id, n);
		stop = c.length;
		load(n[stop]);
		Cores.save();
	}

	private void removeStop() {
		int[] c = stops();
		if (c == null || c.length < 2) return;
		int[] n = new int[c.length - 1];
		for (int i = 0, k = 0; i < c.length; i++) if (i != Math.min(stop, c.length - 1)) n[k++] = c[i];
		cores.set(entry().id, n);
		stop = Math.max(0, stop - 1);
		load(current());
		Cores.save();
	}

	private void close() {
		Cores.save();
		menu.coloring = false;
		menu.markDirty();
	}

	private void button(int x, int y, int w, int hgt, String text, int mx, int my, Runnable r) {
		Box b = new Box(x, y, w, hgt);
		boolean over = b.isInBounds(mx, my);
		Theme.box(gui, x, y, w, hgt, 3, over ? Theme.SEL : Theme.PANEL, over ? Theme.BRIGHT : Theme.EDGE);
		String t = Theme.cut(gui, text, w - 4);
		gui.drawText(x + w / 2 - gui.textWidth(t) / 2, y + hgt / 2 - 4, t, Theme.TEXT);
		hits.add(new Hit(b, r));
	}

	private void swatch(int x, int y, int w, int hgt, int color, boolean mark, Runnable r) {
		gui.drawBox(x, y, w, hgt, mark ? 0xFFFFFFFF : Theme.EDGE);
		gui.drawBox(x + 1, y + 1, w - 2, hgt - 2, 0xFF000000 | color);
		hits.add(new Hit(new Box(x, y, w, hgt), r));
	}

	@Override
	public void draw(MouseEvent event, float partialTicks) {
		int mx = event.x, my = event.y;
		hits.clear();
		Theme.window(gui, wx, wy, ww, wh);
		gui.drawText(wx + 10, wy + 7, Theme.cut(gui, "Cores deste modelo (s\u00f3 voc\u00ea v\u00ea)", ww - 90), Theme.TEXT);
		button(wx + ww - 72, wy + 4, 66, 14, "Concluir", mx, my, this::close);

		// lista
		Theme.box(gui, lx, ly, lw, lh, 4, Theme.DEEP, Theme.EDGE);
		int rows = Math.max(1, (lh - 4) / ROW);
		scroll = Math.max(0, Math.min(scroll, entries.size() - rows));
		for (int i = scroll; i < entries.size() && i < scroll + rows; i++) {
			Entry e = entries.get(i);
			int y = ly + 2 + (i - scroll) * ROW, index = i;
			Box b = new Box(lx + 2, y, lw - 7, ROW);
			if (i == selected) gui.drawBox(b.x, b.y, b.w, b.h, Theme.SEL);
			else if (b.isInBounds(mx, my)) gui.drawBox(b.x, b.y, b.w, b.h, Theme.HOVER);
			int tx = lx + (e.child ? 16 : 6);
			Cores.paint(gui, tx, y + 3, Theme.cut(gui, e.name, lx + lw - 8 - tx), cores.get(e.id), e.child ? Theme.MUTED : Theme.TEXT);
			hits.add(new Hit(b, () -> select(index)));
		}
		if (entries.size() > rows) {
			int bar = Math.max(10, (lh - 4) * rows / entries.size());
			gui.drawBox(lx + lw - 4, ly + 2 + (lh - 4 - bar) * scroll / (entries.size() - rows), 2, bar, Theme.ACCENT);
		}

		Entry e = entry();
		if (e == null) {
			gui.drawText(rx, ly + 6, Theme.cut(gui, "Este modelo n\u00e3o tem anima\u00e7\u00f5es", rw), Theme.MUTED);
			return;
		}
		int[] c = stops();

		// como vai ficar
		Theme.box(gui, rx, ly, rw, 17, 4, Theme.PANEL, Theme.EDGE);
		Cores.paint(gui, rx + 6, ly + 5, Theme.cut(gui, e.name, rw - 12), c, Theme.TEXT);

		// quadrado: saturacao na horizontal, brilho na vertical
		for (int x = 0; x < rw; x += 2) {
			int top = 0xFF000000 | hsv(h, x / (float) Math.max(1, rw - 2), 1);
			gui.drawGradientBox(rx + x, svY, Math.min(2, rw - x), svH, top, top, 0xFF000000, 0xFF000000);
		}
		int px = rx + Math.round(s * (rw - 1)), py = svY + Math.round((1 - v) * (svH - 1));
		gui.drawBox(px - 3, py - 3, 7, 7, v > 0.5f && s < 0.5f ? 0xFF000000 : 0xFFFFFFFF);
		gui.drawBox(px - 2, py - 2, 5, 5, 0xFF000000 | hsv(h, s, v));

		for (int i = 0; i < 6; i++) {
			int a = rx + rw * i / 6, b = rx + rw * (i + 1) / 6;
			int l = 0xFF000000 | hsv(i / 6f, 1, 1), r = 0xFF000000 | hsv((i + 1) / 6f, 1, 1);
			gui.drawGradientBox(a, hueY, b - a, 10, l, r, l, r);
		}
		int hx = rx + Math.round(h * (rw - 1));
		gui.drawBox(hx - 2, hueY - 1, 5, 12, 0xFFFFFFFF);
		gui.drawBox(hx - 1, hueY, 3, 10, 0xFF000000 | hsv(h, 1, 1));

		gui.drawText(rx, hexY + 4, "HEX", Theme.MUTED);

		// pontos do gradiente
		int n = c == null ? 0 : c.length, sx = rx;
		for (int i = 0; i < n; i++, sx += 15) {
			int index = i;
			swatch(sx, stopY, 13, 13, c[i], i == stop, () -> { stop = index; load(current()); });
		}
		button(sx, stopY, 13, 13, "+", mx, my, this::addStop);
		if (n > 1) button(sx + 15, stopY, 13, 13, "-", mx, my, this::removeStop);
		String hint = n > 1 ? "gradiente" : "+ gradiente";
		int hintX = sx + (n > 1 ? 32 : 17);
		if (hintX + gui.textWidth(hint) <= rx + rw) gui.drawText(hintX, stopY + 3, hint, Theme.MUTED);

		// tons do claro ao escuro, e cores prontas
		for (int i = 0; i < 11; i++) {
			int tone = i < 5 ? Cores.mix(base, 0xFFFFFF, (5 - i) * 0.18f) : Cores.mix(base, 0x000000, (i - 5) * 0.18f);
			int a = rx + rw * i / 11, b = rx + rw * (i + 1) / 11;
			swatch(a, shadeY, b - a, 12, tone, i == 5, () -> { put(tone); picker(tone); text(Cores.hex(tone)); Cores.save(); });
		}
		for (int i = 0; i < PRESETS.length; i++) {
			int color = PRESETS[i];
			int a = rx + rw * i / PRESETS.length, b = rx + rw * (i + 1) / PRESETS.length;
			swatch(a + 1, presetY, b - a - 2, 11, color, false, () -> { put(color); load(color); Cores.save(); });
		}

		int bw = (rw - 9) / 4;
		button(rx, buttonY, bw, 14, "Sem cor", mx, my, () -> apply(null));
		button(rx + bw + 3, buttonY, bw, 14, "Copiar", mx, my, () -> { if (stops() != null) clip = stops(); });
		button(rx + 2 * (bw + 3), buttonY, bw, 14, "Colar", mx, my, () -> { if (clip != null) apply(clip.clone()); });
		button(rx + 3 * (bw + 3), buttonY, rw - 3 * (bw + 3), 14, "Limpar", mx, my, () -> menu.confirmClear(() -> {
			cores.clear();
			Cores.save();
			load(current());
		}));

		super.draw(event, partialTicks);
	}

	@Override
	public void mouseClick(MouseEvent e) {
		super.mouseClick(e);
		if (e.isConsumed()) return;
		if (e.btn == 0 && entry() != null && e.x >= rx && e.x < rx + rw) {
			if (e.y >= svY && e.y < svY + svH) drag = 1;
			else if (e.y >= hueY - 1 && e.y < hueY + 11) drag = 2;
			if (drag != 0) {
				pick(e);
				e.consume();
				return;
			}
		}
		if (e.btn != 0) return;
		for (int i = hits.size() - 1; i >= 0; i--) {
			if (hits.get(i).box.isInBounds(e.x, e.y)) {
				hits.get(i).click.run();
				e.consume();
				return;
			}
		}
	}

	private void pick(MouseEvent e) {
		float fx = Math.max(0, Math.min(1, (e.x - rx) / (float) (rw - 1)));
		if (drag == 1) {
			s = fx;
			v = 1 - Math.max(0, Math.min(1, (e.y - svY) / (float) (svH - 1)));
		} else {
			h = Math.min(0.999f, fx);
			if (s == 0 || v == 0) { s = 1; v = 1; }       // em branco ou preto o matiz nao apareceria
		}
		int color = hsv(h, s, v);
		put(color);
		base = color;
		text(Cores.hex(color));
	}

	@Override
	public void mouseDrag(MouseEvent e) {
		if (drag == 0) {
			super.mouseDrag(e);
			return;
		}
		pick(e);
		e.consume();
	}

	@Override
	public void mouseRelease(MouseEvent e) {
		if (drag != 0) {
			drag = 0;
			Cores.save();
		}
		super.mouseRelease(e);
	}

	@Override
	public void mouseWheel(MouseEvent e) {
		if (e.x >= lx && e.x < lx + lw && e.y >= ly && e.y < ly + lh) {
			scroll -= e.btn * 2;
			e.consume();
		}
	}
}
