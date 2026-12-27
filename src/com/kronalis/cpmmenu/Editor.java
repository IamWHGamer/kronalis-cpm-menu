package com.kronalis.cpmmenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import com.tom.cpl.gui.MouseEvent;
import com.tom.cpl.gui.elements.GuiElement;
import com.tom.cpl.gui.elements.InputPopup;
import com.tom.cpl.math.Box;
import com.tom.cpm.shared.parts.anim.menu.AbstractGestureButtonData;

/** Modo "Editar menu": tudo se arrasta. */
public class Editor extends GuiElement {
	private final KMenu menu;
	private final Map<String, AbstractGestureButtonData> actions;
	private final List<List<String>> lists;
	/** areas clicaveis do ultimo desenho; a ultima da lista fica por cima */
	private final List<Hit> hits = new ArrayList<>();
	private Hit drag;
	private int dragDX, dragDY, mx, my;
	private boolean moved;
	private int trayScroll;

	private static class Hit {
		Box box;
		Runnable click;
		BiConsumer<Integer, Integer> move;   // arrastar um bloco
		String item;                          // arrastar uma animacao
		Layout.Section section;
		boolean tray;
		Hit(Box box) { this.box = box; }
	}

	public Editor(KMenu menu, Map<String, AbstractGestureButtonData> actions, List<List<String>> lists) {
		super(menu.gui);
		this.menu = menu;
		this.actions = actions;
		this.lists = lists;
		// grava a ordem atual nas listas (ids de outros modelos continuam la)
		for (int i = 0; i < lists.size(); i++) {
			Layout.Section s = menu.layout.sections.get(i);
			List<String> merged = new ArrayList<>(lists.get(i));
			for (String k : s.items) if (!actions.containsKey(k)) merged.add(k);
			s.items = merged;
		}
	}

	private Hit hit(int x, int y, int w, int h) {
		Hit r = new Hit(new Box(x, y, w, h));
		hits.add(r);
		return r;
	}

	private void small(int x, int y, int w, String text, Runnable r) {
		Hit h = hit(x, y, w, 12);
		h.click = r;
		boolean over = h.box.isInBounds(mx, my);
		Theme.box(gui, x, y, w, 12, 3, over ? Theme.SEL : Theme.PANEL, over ? Theme.BRIGHT : Theme.EDGE);
		gui.drawText(x + w / 2 - gui.textWidth(text) / 2, y + 2, text, Theme.TEXT);
	}

	private String cut(String s, int w) {
		if (gui.textWidth(s) <= w) return s;
		while (s.length() > 1 && gui.textWidth(s + "..") > w) s = s.substring(0, s.length() - 1);
		return s + "..";
	}

	private void chip(int x, int y, int w, int h, String id, Layout.Section s, boolean tray) {
		AbstractGestureButtonData d = actions.get(id);
		Hit r = hit(x, y, w, h);
		r.item = id;
		r.section = s;
		r.tray = tray;
		boolean over = r.box.isInBounds(mx, my);
		if (over && drag == null) menu.hover(d);
		Theme.box(gui, x, y, w, h, 3, d.isProperty() ? Theme.ON : Theme.PANEL, over ? Theme.BRIGHT : Theme.EDGE);
		gui.drawText(x + 4, y + h / 2 - 4, cut(d.getName(), w - 8), 0xffffffff);
	}

	private void frameBox(int x, int y, int w, int h, String title, BiConsumer<Integer, Integer> move) {
		Theme.window(gui, x, y, w, h);
		gui.drawBox(x + 4, y + KMenu.TITLE - 1, w - 8, 1, Theme.EDGE);
		Hit r = hit(x, y, w, KMenu.TITLE);
		r.move = move;
		gui.drawText(x + 10, y + 6, cut("\u2630 " + title, w - 20), Theme.TEXT);
	}

	private void block(Layout.Pos pos, int w, int h, String title, String inside) {
		int sw = bounds.w, sh = bounds.h;
		Box b = KMenu.clamp(pos, w, h, sw, sh);
		frameBox(b.x, b.y, w, Math.max(h, KMenu.TITLE), title, (x, y) -> place(pos, x, y));
		int ty = b.y + KMenu.TITLE + 4;
		for (String line : inside.split("\n")) {
			if (ty + 8 > b.y + h) break;
			gui.drawText(b.x + 8, ty, cut(line, w - 16), Theme.MUTED);
			ty += 11;
		}
	}

	private void place(Layout.Pos pos, int x, int y) {
		pos.x = Math.max(0, Math.round(x / 2f) * 2) / (float) bounds.w;
		pos.y = Math.max(0, Math.round(y / 2f) * 2) / (float) bounds.h;
	}

	@Override
	public void draw(MouseEvent event, float partialTicks) {
		mx = event.x;
		my = event.y;
		hits.clear();
		Layout l = menu.layout;
		int sw = bounds.w, sh = bounds.h;

		block(l.tools, KMenu.TOOLS_W, KMenu.TOOLS_H + KMenu.TITLE, "Reset / Nomes", "Reset Gesture, Reset Pose, Render Names, Editar menu");
		block(l.side, KMenu.SIDE_W, KMenu.SIDE_H, "Settings", "Model Properties\nSafety Settings\nSocial Settings\nReload Models\nRender Models");
		block(l.models, KMenu.MODELS_W, KMenu.MODELS_H, "Modelos / Editor", "Models\nSkin Editor / M\u00e3o FP");
		block(l.bindings, KMenu.BIND_W, KMenu.BIND_H + KMenu.TITLE, "Bindings", "Bindings & Info");

		if (l.showPreview) {
			Box b = KMenu.clamp(l.preview, l.previewW, l.previewH, sw, sh);
			int ty = Math.max(0, b.y - KMenu.TITLE);
			Theme.box(gui, b.x, ty, b.w, KMenu.TITLE, 4, Theme.BG, Theme.ACCENT);
			Hit r = hit(b.x, ty, b.w, KMenu.TITLE);
			r.move = (x, y) -> place(l.preview, x, y + KMenu.TITLE);
			gui.drawText(b.x + 6, ty + 5, "\u2630 Pr\u00e9via", Theme.TEXT);
			small(b.x + b.w - 30, ty + 3, 12, "-", () -> resizePreview(-20));
			small(b.x + b.w - 16, ty + 3, 12, "+", () -> resizePreview(20));
		}

		for (int i = 0; i < l.sections.size(); i++) {
			Layout.Section s = l.sections.get(i);
			List<String> ids = lists.get(i);
			int w = Math.max(KMenu.sectionWidth(s), 200);
			int rows = Math.max(1, (ids.size() + s.cols - 1) / s.cols);
			int h = Math.min(KMenu.TITLE + 16 + rows * 18 + 4, sh - 4);
			Box b = KMenu.clamp(s, w, h, sw, sh);
			Hit area = hit(b.x, b.y, w, h);
			area.section = s;
			frameBox(b.x, b.y, w, h, s.title, (x, y) -> place(s, x, y));
			int by = b.y + KMenu.TITLE + 2;
			small(b.x + 2, by, 14, "<", () -> { s.cols = Math.max(1, s.cols - 1); menu.markDirty(); });
			gui.drawText(b.x + 18, by + 2, s.cols + " col", 0xffcccccc);
			small(b.x + 46, by, 14, ">", () -> { s.cols = Math.min(6, s.cols + 1); menu.markDirty(); });
			small(b.x + 62, by, 30, s.rows + " lin", () -> { s.rows = s.rows >= 10 ? 2 : s.rows + 1; menu.markDirty(); });
			small(b.x + 94, by, 14, "-", () -> { s.width = Math.max(60, s.width - 10); menu.markDirty(); });
			gui.drawText(b.x + 110, by + 2, "larg", 0xffcccccc);
			small(b.x + 136, by, 14, "+", () -> { s.width = Math.min(160, s.width + 10); menu.markDirty(); });
			small(b.x + 152, by, 28, "Nome", () -> menu.frame.openPopup(new InputPopup(menu.frame, "Nome da lista", n -> {
				if (!n.trim().isEmpty()) s.title = n.trim();
				menu.markDirty();
			}, null)));
			if (l.sections.size() > 1) small(b.x + w - 16, by, 12, "x", () -> {
				l.sections.remove(s);
				// as animacoes dela voltam para as listas automaticas
				if (l.sections.stream().noneMatch(o -> o.auto != null)) l.sections.get(0).auto = "normal";
				menu.markDirty();
			});
			int cw = (w - 4) / s.cols;
			for (int k = 0; k < ids.size(); k++) {
				int cy = by + 14 + (k / s.cols) * 18;
				if (cy + 16 > b.y + h) break;
				chip(b.x + 2 + (k % s.cols) * cw, cy, cw - 2, 16, ids.get(k), s, false);
			}
		}

		// bandeja de escondidas
		List<String> hidden = new ArrayList<>();
		for (String k : l.hidden) if (actions.containsKey(k)) hidden.add(k);
		int trayH = 34;
		int trayX = 166, trayW = Math.max(120, sw - 332);
		Theme.box(gui, trayX, sh - trayH, trayW, trayH, 5, Theme.BG, 0xff8a3a5a);
		Hit tray = hit(trayX, sh - trayH, trayW, trayH);
		tray.tray = true;
		gui.drawText(trayX + 4, sh - trayH + 3, "Escondidas: arraste para c\u00e1 para tirar do menu", 0xffff9999);
		int tx = trayX + 4;
		trayScroll = Math.max(0, Math.min(trayScroll, Math.max(0, hidden.size() - 1)));
		for (int k = trayScroll; k < hidden.size() && tx + 80 <= trayX + trayW; k++, tx += 82) chip(tx, sh - 18, 80, 16, hidden.get(k), null, true);

		// barra de cima
		String[] labels = {"Concluir", "+ Lista", l.showPreview ? "Pr\u00e9via: sim" : "Pr\u00e9via: n\u00e3o", "Restaurar padr\u00e3o", "Menu original"};
		Runnable[] acts = {
			() -> { menu.editing = false; l.save(); menu.markDirty(); },
			() -> { l.sections.add(Layout.section("Lista " + (l.sections.size() + 1), null, 0.3f, 0.45f)); menu.markDirty(); },
			() -> { l.showPreview = !l.showPreview; menu.markDirty(); },
			() -> {
				Layout.delete();
				menu.layout = Layout.load(sw, sh);
				Theme.set(menu.layout.theme);
				menu.markDirty();
			},
			() -> { l.enabled = false; menu.editing = false; l.save(); menu.markDirty(); }};
		int total = -2;
		for (String t : labels) total += gui.textWidth(t) + 10;
		String help = "Arraste \u2630 para mover blocos, e as anima\u00e7\u00f5es para trocar de lista (bot\u00e3o direito esconde)";
		int barW = Math.max(total, gui.textWidth(help)) + 8;
		Theme.window(gui, sw / 2 - barW / 2, 0, barW, 30);
		gui.drawText(sw / 2 - gui.textWidth(help) / 2, 3, help, Theme.BRIGHT);
		int bx = sw / 2 - total / 2;
		for (int i = 0; i < labels.length; i++) {
			int bw = gui.textWidth(labels[i]) + 8;
			small(bx, 15, bw, labels[i], acts[i]);
			bx += bw + 2;
		}

		StyleBar.draw(menu.frame, l, mx, sh - trayH - 17, sw / 2, this::small, () -> {
			l.save();
			menu.markDirty();
		});

		if (drag != null && drag.item != null && moved) {
			Theme.box(gui, mx - 40, my - 8, 80, 16, 3, Theme.ACCENT, Theme.BRIGHT);
			gui.drawText(mx - 36, my - 4, cut(actions.get(drag.item).getName(), 72), 0xffffffff);
		}
	}

	private void resizePreview(int d) {
		Layout l = menu.layout;
		l.previewH = Math.max(110, Math.min(330, l.previewH + d));
		l.previewW = l.previewH * 12 / 17;
		menu.markDirty();
	}

	private Hit at(int x, int y) {
		for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).box.isInBounds(x, y)) return hits.get(i);
		return null;
	}

	@Override
	public void mouseClick(MouseEvent e) {
		if (e.isConsumed()) return;
		Hit h = at(e.x, e.y);
		if (h == null) return;
		if (h.click != null) {
			h.click.run();
			e.consume();
			return;
		}
		if (h.item != null && e.btn == 1) {       // botao direito: esconder / devolver
			Layout.Section back = h.tray ? auto(h.item) : null;
			menu.layout.move(h.item, back, null);
			menu.markDirty();
			e.consume();
			return;
		}
		if (e.btn == 0 && (h.item != null || h.move != null)) {
			drag = h;
			moved = false;
			dragDX = e.x - h.box.x;
			dragDY = e.y - h.box.y;
			e.consume();
		}
	}

	private Layout.Section auto(String id) {
		String kind = actions.get(id).isProperty() ? "prop" : "normal";
		for (Layout.Section s : menu.layout.sections) if (kind.equals(s.auto)) return s;
		return menu.layout.sections.get(0);
	}

	@Override
	public void mouseDrag(MouseEvent e) {
		if (drag == null) return;
		moved = true;
		if (drag.move != null) drag.move.accept(e.x - dragDX, e.y - dragDY);
		e.consume();
	}

	@Override
	public void mouseRelease(MouseEvent e) {
		if (drag == null) return;
		Hit d = drag;
		drag = null;
		if (d.item != null && moved) {
			Hit to = at(e.x, e.y);
			if (to != null && to.tray) menu.layout.move(d.item, null, null);
			else if (to != null && to.section != null) menu.layout.move(d.item, to.section, to.item);
		}
		menu.markDirty();
		e.consume();
	}

	@Override
	public void mouseWheel(MouseEvent e) {
		Hit h = at(e.x, e.y);
		if (h != null && h.tray) {
			trayScroll -= e.btn;
			e.consume();
		}
	}
}
