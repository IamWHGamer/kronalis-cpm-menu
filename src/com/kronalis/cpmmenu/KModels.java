package com.kronalis.cpmmenu;

import java.io.File;

import com.tom.cpm.shared.MinecraftClientAccess;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import com.tom.cpl.gui.Frame;
import com.tom.cpl.gui.IGui;
import com.tom.cpl.gui.MouseEvent;
import com.tom.cpl.gui.elements.GuiElement;
import com.tom.cpl.gui.elements.Panel;
import com.tom.cpl.math.Box;
import com.tom.cpl.math.Vec2i;

/** Personalizacao da tela "Models" do CPM: move e redimensiona o que o CPM ja criou. */
public class KModels {
	/** As partes da tela, todas do proprio CPM. upload/skin so existem offline. */
	public static class Parts {
		public GuiElement list, preview, apply, upload, skin, editor;
		public Consumer<Vec2i> resizeList;
	}

	private final Frame frame;
	private final IGui gui;
	private final Parts p;
	private final int w, h;
	Layout layout;
	boolean editing;
	/** onde o CPM tinha colocado cada coisa */
	private final Box list0, preview0, apply0, editor0;
	private final Scaler scaler;

	/** A mesma tela e remontada a cada mudanca de tamanho; o ajuste de escala precisa sobreviver a isso. */
	private static final java.util.Map<Frame, Scaler> SCALERS = new java.util.WeakHashMap<>();

	public void tick() {
		scaler.apply(gui);
	}

	/** a escala ainda vai mudar: nada e desenhado ate la */
	public boolean waiting() {
		return scaler.waiting();
	}

	public KModels(Frame frame, Parts parts, int w, int h) {
		this.frame = frame;
		this.gui = frame.getGui();
		this.p = parts;
		this.w = w;
		this.h = h;
		// tela pequena: diminui a escala ate a lista e a previa terem espaco de sobra
		this.scaler = SCALERS.computeIfAbsent(frame, f -> new Scaler());
		scaler.plan(gui, w, h, "models", (sw, sh) -> sw >= 640 && sh >= 360, (sw, sh) -> sw >= 630 && sh >= 330);
		list0 = parts.list.getBounds();
		preview0 = parts.preview.getBounds();
		apply0 = parts.apply.getBounds();
		editor0 = parts.editor.getBounds();
		layout = Layout.load(w, h);
		Theme.set(layout.theme);
	}

	/** Coloca o fundo atras e o modo de edicao na frente. */
	public void install(List<GuiElement> elements, GuiElement panel) {
		int modelsPanel = elements.indexOf(panel);
		GuiElement back = new GuiElement(gui) {
			@Override
			public void draw(MouseEvent event, float partialTicks) {
				background();
			}
		};
		back.setBounds(new Box(0, 0, w, h));
		elements.add(Math.max(0, modelsPanel), back);
		elements.add(new Overlay().setBounds(new Box(0, 0, w, h)));
		arrange();
	}

	public void beforeDraw() {
		if (layout.models_screen.enabled) Theme.apply(gui.getColors());
	}

	public void afterDraw() {
		Theme.restore(gui.getColors());
	}

	private Box place(Layout.Pos pos, int bw, int bh, Box def) {
		if (pos == null) return new Box(clamp(def.x, w - bw), clamp(def.y, h - bh), bw, bh);
		return new Box(clamp(Math.round(pos.x * w), w - bw), clamp(Math.round(pos.y * h), h - bh), bw, bh);
	}

	private static int clamp(int v, int max) {
		return Math.max(0, Math.min(v, max));
	}

	void arrange() {
		arrange(layout.models_screen.enabled);
		// numa janela pequena as posicoes salvas podem se sobrepor: volta para o arranjo do CPM
		if (layout.models_screen.enabled && !editing && crowded()) arrange(false);
	}

	private boolean crowded() {
		Box[] b = {p.list.getBounds(), p.preview.getBounds(), p.apply.getBounds(), p.editor.getBounds()};
		for (int i = 0; i < b.length; i++) for (int j = i + 1; j < b.length; j++) if (KMenu.overlap(b[i], b[j])) return true;
		return false;
	}

	private void arrange(boolean on) {
		Layout.Models m = layout.models_screen;
		int lw = on && m.listW > 0 ? Math.min(m.listW, w - 4) : list0.w;
		int lh = on && m.listH > 0 ? Math.min(m.listH, h - 4) : list0.h;
		Box l = place(on ? m.list : null, lw, lh, list0);
		p.list.setBounds(l);
		p.resizeList.accept(new Vec2i(lw, lh));
		int ps = on && m.previewSize > 0 ? Math.min(m.previewSize, Math.min(w, h) - 4) : preview0.w;
		Box pv = place(on ? m.preview : null, ps, ps, preview0);
		p.preview.setBounds(pv);
		if (on && p.preview instanceof Panel) ((Panel) p.preview).setBackgroundColor(Theme.DEEP);
		// Apply (e upload) acompanham a previa ate voce arrastar para outro lugar
		int bw = p.upload != null ? 204 : apply0.w;
		Box follow = new Box(pv.x + pv.w / 2 - (p.upload != null ? 102 : bw / 2), pv.y + pv.h + 10, bw, 20);
		Box a = place(on ? m.apply : null, bw, 20, follow);
		p.apply.setBounds(new Box(a.x, a.y, p.upload != null ? 100 : a.w, 20));
		if (p.upload != null) p.upload.setBounds(new Box(a.x + 104, a.y, 100, 20));
		p.editor.setBounds(place(on ? m.editor : null, editor0.w, 20, editor0));
	}

	private void background() {
		if (!layout.models_screen.enabled) return;
		gui.drawBox(0, 0, w, h, 0x7007050E);
		Box l = p.list.getBounds(), pv = p.preview.getBounds();
		Theme.window(gui, l.x - 6, l.y - 6, l.w + 12, l.h + 12);
		Theme.window(gui, pv.x - 4, pv.y - 4, pv.w + 8, pv.h + 8);
		Theme.header(gui, layout.title, layout.icon, pv.x + pv.w / 2, Math.max(2, pv.y - 26));
	}

	private void changed() {
		layout.save();
		Theme.set(layout.theme);
		arrange();
	}

	private class Overlay extends GuiElement {
		private final List<Box> boxes = new ArrayList<>();
		private final List<Runnable> clicks = new ArrayList<>();
		private final List<BiConsumer<Integer, Integer>> moves = new ArrayList<>();
		private BiConsumer<Integer, Integer> drag;
		private int dx, dy, mx, my;

		Overlay() {
			super(KModels.this.gui);
		}

		private void hit(int x, int y, int bw, int bh, Runnable click, BiConsumer<Integer, Integer> move) {
			boxes.add(new Box(x, y, bw, bh));
			clicks.add(click);
			moves.add(move);
		}

		private void small(int x, int y, int bw, String text, Runnable r) {
			hit(x, y, bw, 12, r, null);
			boolean over = mx >= x && my >= y && mx < x + bw && my < y + 12;
			Theme.box(gui, x, y, bw, 12, 3, over ? Theme.SEL : Theme.PANEL, over ? Theme.BRIGHT : Theme.EDGE);
			gui.drawText(x + bw / 2 - gui.textWidth(text) / 2, y + 2, text, Theme.TEXT);
		}

		/** Faixa que arrasta um bloco, com botoes opcionais de tamanho. */
		private void handle(GuiElement e, String title, Consumer<Layout.Pos> store, String[] labels, Runnable[] acts) {
			Box b = e.getBounds();
			int ty = Math.max(0, b.y - 14);
			int bw = Math.max(b.w, 60);
			Theme.box(gui, b.x, ty, bw, 14, 4, Theme.BG, Theme.ACCENT);
			gui.drawText(b.x + 4, ty + 3, Theme.cut(gui, "\u2630 " + title, bw - 8), Theme.TEXT);
			gui.drawRectangle(b.x, b.y, b.w, b.h, Theme.ACCENT);
			hit(b.x, ty, bw, b.y + b.h - ty, null, (x, y) -> {
				store.accept(new Layout.Pos(Math.max(0, x) / (float) w, Math.max(0, y + b.y - ty) / (float) h));
				arrange();
			});
			if (labels != null) {
				int x = b.x + bw;
				for (int i = labels.length - 1; i >= 0; i--) {
					int lw = gui.textWidth(labels[i]) + 6;
					x -= lw + 1;
					small(x, ty + 1, lw, labels[i], acts[i]);
				}
			}
		}

		@Override
		public void draw(MouseEvent event, float partialTicks) {
			mx = event.x;
			my = event.y;
			boxes.clear();
			clicks.clear();
			moves.clear();
			Layout.Models m = layout.models_screen;
			if (!editing) {
				Box e = p.editor.getBounds();
				int bx = clamp(e.x + e.w + 3, w - 80);
				String folder = "Abrir player_models";
				int fw = gui.textWidth(folder) + 12;
				boolean beside = bx + 83 + fw <= w;
				small(beside ? bx + 83 : clamp(bx, w - fw), beside ? e.y + 4 : e.y + 18, fw, folder, () -> {
					File dir = new File(MinecraftClientAccess.get().getGameDir(), "player_models");
					dir.mkdirs();
					gui.openURL0(dir.toURI().toString());
				});
				small(bx, e.y + 4, 80, m.enabled ? "Personalizar" : "Menu Kronalis", () -> {
					m.enabled = true;
					editing = true;
					changed();
				});
				return;
			}
			gui.drawBox(0, 0, w, h, 0x50000000);
			Box l = p.list.getBounds();
			handle(p.list, "Lista", x -> m.list = x, new String[] {"L-", "L+", "A-", "A+"}, new Runnable[] {
				() -> { m.listW = Math.max(140, l.w - 20); changed(); }, () -> { m.listW = Math.min(w - 4, l.w + 20); changed(); },
				() -> { m.listH = Math.max(90, l.h - 20); changed(); }, () -> { m.listH = Math.min(h - 4, l.h + 20); changed(); }});
			Box pv = p.preview.getBounds();
			handle(p.preview, "Pr\u00e9via", x -> m.preview = x, new String[] {"-", "+"}, new Runnable[] {
				() -> { m.previewSize = Math.max(80, pv.w - 20); changed(); }, () -> { m.previewSize = Math.min(Math.min(w, h) - 4, pv.w + 20); changed(); }});
			handle(p.apply, "Apply", x -> m.apply = x, null, null);
			handle(p.editor, "Skin Editor", x -> m.editor = x, null, null);

			String[] labels = {"Concluir", "Restaurar esta tela", "Menu original"};
			Runnable[] acts = {
				() -> { editing = false; changed(); },
				() -> { layout.models_screen = new Layout.Models(); changed(); },
				() -> { m.enabled = false; editing = false; changed(); }};
			int total = -2;
			for (String t : labels) total += gui.textWidth(t) + 10;
			Theme.window(gui, w / 2 - total / 2 - 6, h - 40, total + 12, 38);
			int x = w / 2 - total / 2;
			for (int i = 0; i < labels.length; i++) {
				int bw = gui.textWidth(labels[i]) + 8;
				small(x, h - 34, bw, labels[i], acts[i]);
				x += bw + 2;
			}
			StyleBar.draw(frame, layout, mx, h - 18, w / 2, this::small, KModels.this::changed);
		}

		@Override
		public void mouseClick(MouseEvent e) {
			if (e.isConsumed()) return;
			for (int i = boxes.size() - 1; i >= 0; i--) {
				if (!boxes.get(i).isInBounds(e.x, e.y)) continue;
				if (clicks.get(i) != null) clicks.get(i).run();
				else if (e.btn == 0) {
					drag = moves.get(i);
					Box b = boxes.get(i);
					dx = e.x - b.x;
					dy = e.y - b.y;
				}
				e.consume();
				return;
			}
			if (editing) e.consume();   // editando, nada da tela de baixo recebe clique
		}

		@Override
		public void mouseDrag(MouseEvent e) {
			if (drag != null) drag.accept(e.x - dx, e.y - dy);
			if (editing) e.consume();
		}

		@Override
		public void mouseRelease(MouseEvent e) {
			if (drag != null) layout.save();
			drag = null;
			if (editing) e.consume();
		}

		@Override
		public void mouseWheel(MouseEvent e) {
			if (editing) e.consume();
		}
	}
}
