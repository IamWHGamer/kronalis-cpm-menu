package com.kronalis.cpmmenu;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.tom.cpl.config.ConfigEntry;
import com.tom.cpl.gui.IGui;
import com.tom.cpl.gui.MouseEvent;
import com.tom.cpl.gui.elements.Button;
import com.tom.cpl.gui.elements.Checkbox;
import com.tom.cpl.gui.elements.GuiElement;
import com.tom.cpl.gui.elements.Panel;
import com.tom.cpl.gui.elements.PopupMenu;
import com.tom.cpl.gui.elements.ScrollPanel;
import com.tom.cpl.gui.elements.Tooltip;
import com.tom.cpl.math.Box;
import com.tom.cpl.math.Vec2i;
import com.tom.cpm.shared.MinecraftClientAccess;
import com.tom.cpm.shared.MinecraftClientAccess.ServerStatus;
import com.tom.cpm.shared.config.ConfigKeys;
import com.tom.cpm.shared.config.ModConfig;
import com.tom.cpm.shared.config.Player;
import com.tom.cpm.shared.definition.ModelDefinition;
import com.tom.cpm.shared.definition.ModelDefinition.ModelLoadingState;
import com.tom.cpm.shared.editor.TestIngameManager;
import com.tom.cpm.shared.editor.gui.EditorGui;
import com.tom.cpm.shared.editor.gui.FirstPersonHandPosGui;
import com.tom.cpm.shared.gui.GestureGui;
import com.tom.cpm.shared.gui.ModelPropertiesGui;
import com.tom.cpm.shared.gui.ModelsGui;
import com.tom.cpm.shared.gui.SettingsGui;
import com.tom.cpm.shared.gui.SocialGui;
import com.tom.cpm.shared.gui.ViewportCamera;
import com.tom.cpm.shared.gui.gesture.BindingsInfoPopup;
import com.tom.cpm.shared.gui.gesture.GestureGuiButtons;
import com.tom.cpm.shared.gui.gesture.IGestureButton;
import com.tom.cpm.shared.network.ServerCaps;
import com.tom.cpm.shared.parts.anim.menu.AbstractDropdownButtonData;
import com.tom.cpm.shared.parts.anim.menu.AbstractGestureButtonData;
import com.tom.cpm.shared.parts.anim.menu.BoolParameterToggleButtonData;
import com.tom.cpm.shared.parts.anim.menu.CustomPoseGestureButtonData;
import com.tom.cpm.shared.gui.gesture.IGestureButtonContainer.BoundKeyInfo;

public class KMenu {
	static final int TILE_H = 30, GAP = 4, TITLE = 18, PAD = 6;
	final GestureGui frame;
	final IGui gui;
	Layout layout;
	ModelDefinition def;
	boolean editing, coloring;
	Cores cores;
	private boolean dirty;
	private Panel content;
	private List<IGestureButton> buttons;
	private final ViewportCamera camera = new ViewportCamera();
	private boolean cameraSet;
	private int screenW, screenH;
	/** janela pequena: os blocos soltos nao cabem, entao o menu se reorganiza sozinho */
	private boolean compact, options;
	private final Scaler scaler = new Scaler();
	private long loadingSince;
	Preview preview;
	private AbstractGestureButtonData selected, hovered;
	private final Map<String, Integer> scroll = new LinkedHashMap<>();
	private final Map<String, ScrollPanel> scrollers = new LinkedHashMap<>();

	public KMenu(GestureGui frame) {
		this.frame = frame;
		this.gui = frame.getGui();
	}

	static String id(AbstractGestureButtonData d) {
		String k = d.getKeybindId();
		return k != null ? k : "v" + d.getName();
	}

	public boolean build(Panel p, ModelDefinition def, List<IGestureButton> buttons) {
		this.content = p;
		this.def = def;
		this.buttons = buttons;
		this.preview = null;
		int w = p.getBounds().w, h = p.getBounds().h;
		if (layout == null || w != screenW || h != screenH) {
			if (editing) layout.save();
			layout = Layout.load(w, h);   // as posicoes padrao dependem do tamanho da janela
			screenW = w;
			screenH = h;
			cameraSet = false;
		}
		Theme.set(layout.theme);
		ServerStatus status = MinecraftClientAccess.get().getServerSideStatus();
		if (layout.enabled && def != null && (def.getResolveState() == ModelLoadingState.NEW || def.getResolveState() == ModelLoadingState.RESOLVING)) {
			// modelo carregando: espera um pouco em vez de piscar o menu original
			if (loadingSince == 0) loadingSince = System.nanoTime();
			if (loading()) {
				buttons.clear();
				background(p, w, h);
				return true;
			}
		} else loadingSince = 0;
		if (!layout.enabled || def == null || def.getResolveState() != ModelLoadingState.LOADED
				|| status == ServerStatus.OFFLINE || status == ServerStatus.UNAVAILABLE) return false;
		buttons.clear();

		Map<String, AbstractGestureButtonData> actions = actions();
		cores = Cores.forModel(def.getAnimations().getProfileId(), actions.keySet());
		Set<String> props = new LinkedHashSet<>();
		actions.forEach((k, v) -> { if (v.isProperty()) props.add(k); });
		List<List<String>> lists = layout.resolve(new ArrayList<>(actions.keySet()), props);
		if (editing) scaler.forget();
		if (!editing && !coloring) scaler.plan(gui, w, h, new ArrayList<>(actions.keySet()), (sw, sh) -> fitsAt(sw, sh, actions, props, false),
				(sw, sh) -> fitsAt(sw, sh, actions, props, true));
		if (!editing && !coloring && scaler.waiting()) {
			background(p, w, h);
			return true;
		}
		// do jeito que o jogador montou; se nao cabe, os blocos andam para o lugar livre mais perto
		spots = spots(lists, w, h, false);
		if (spots == null && (spots = spots(lists, w, h, true)) != null && editing) {
			// editar parte do que esta na tela
			spots.write(layout, w, h);
			spots = natural(lists, w, h);
		}
		compact = spots == null;
		if (compact) editing = false;
		else if (layout.showPreview && !coloring) makePreview(spots.preview);

		p.addElement(new GuiElement(gui) {
			@Override
			public void draw(MouseEvent event, float partialTicks) {
				gui.drawBox(0, 0, w, h, 0x6607050E);
				if (!editing && !coloring && !compact && spots.header) Theme.header(gui, layout.title, layout.icon, w / 2, 5);
			}
		}.setBounds(new Box(0, 0, w, h)));

		if (coloring) {
			editing = false;
			scrollers.clear();
			p.addElement(new ColorScreen(this, actions, w, h));
			return true;
		}

		if (editing) {
			if (preview != null) p.addElement(preview);
			p.addElement(new Editor(this, actions, lists).setBounds(new Box(0, 0, w, h)));
			return true;
		}

		scrollers.clear();
		if (compact) {
			buildCompact(p, lists, actions, w, h, status);
			this.buttons.forEach(IGestureButton::updateKeybinds);
			return true;
		}
		for (int i = 0; i < layout.sections.size(); i++) buildSection(p, layout.sections.get(i), lists.get(i), actions, spots.sections[i]);
		if (preview != null) p.addElement(preview);
		buildTools(p, spots, status);
		this.buttons.forEach(IGestureButton::updateKeybinds);
		return true;
	}

	private void background(Panel p, int w, int h) {
		p.addElement(new GuiElement(gui) {
			@Override
			public void draw(MouseEvent event, float partialTicks) {
				gui.drawBox(0, 0, w, h, 0x6607050E);
			}
		}.setBounds(new Box(0, 0, w, h)));
	}

	private boolean loading() {
		return loadingSince > 0 && System.nanoTime() - loadingSince < 3_000_000_000L;
	}

	Map<String, AbstractGestureButtonData> actions() {
		Map<String, AbstractGestureButtonData> m = new LinkedHashMap<>();
		for (AbstractGestureButtonData d : def.getAnimations().getNamedActions()) if (d.canShow()) m.put(id(d), d);
		return m;
	}

	static int sectionWidth(Layout.Section s) {
		return s.cols * (s.width + GAP) + GAP;
	}

	static int sectionHeight(Layout.Section s, int items) {
		int rows = Math.max(1, Math.min(s.rows, (items + s.cols - 1) / s.cols));
		return TITLE + rows * (TILE_H + GAP) + GAP;
	}

	static Box clamp(Layout.Pos p, int bw, int bh, int w, int h) {
		int x = Math.max(0, Math.min(Math.round(p.x * w), w - bw));
		int y = Math.max(0, Math.min(Math.round(p.y * h), h - bh));
		return new Box(x, y, bw, bh);
	}

	private void buildSection(Panel p, Layout.Section s, List<String> ids, Map<String, AbstractGestureButtonData> actions, Box b) {
		if (ids.isEmpty()) return;
		int sw = b.w, sh = b.h;
		Panel box = new Panel(gui) {
			@Override
			public void draw(MouseEvent event, float partialTicks) {
				Theme.window(gui, bounds.x, bounds.y, bounds.w, bounds.h);
				boolean art = Theme.icon(gui, layout.icon, bounds.x + 9, bounds.y + 4);
				gui.drawText(bounds.x + (art ? 24 : 10), bounds.y + 6, Theme.cut(gui, s.title, bounds.w - 50), Theme.TEXT);
				String count = String.valueOf(ids.size());
				gui.drawText(bounds.x + bounds.w - 12 - gui.textWidth(count), bounds.y + 6, count, Theme.MUTED);
				super.draw(event, partialTicks);
			}
		};
		box.setBounds(b);
		Panel inner = new Panel(gui);
		int rows = (ids.size() + s.cols - 1) / s.cols;
		inner.setBounds(new Box(0, 0, sw - GAP, rows * (TILE_H + GAP)));
		int n = 0;
		for (String k : ids) {
			AbstractGestureButtonData d = actions.get(k);
			if (!tile(inner, d, (n % s.cols) * (s.width + GAP), (n / s.cols) * (TILE_H + GAP), s.width)) continue;
			n++;
		}
		ScrollPanel scp = new ScrollPanel(gui);
		scp.setBounds(new Box(GAP, TITLE, sw - GAP, sh - TITLE - GAP));
		scp.setDisplay(inner);
		Integer old = scroll.get(s.title);
		if (old != null) scp.setScrollY(old);
		scrollers.put(s.title, scp);
		box.addElement(scp);
		p.addElement(box);
	}

	private boolean tile(Panel inner, AbstractGestureButtonData d, int x, int y, int tw) {
		GuiElement e = GestureGuiButtons.make(frame, d);
		if (e == null) return false;
		Panel tile = new Panel(gui) {
			@Override
			public void draw(MouseEvent event, float partialTicks) {
				if (event.isHovered(bounds)) hover(d);
				super.draw(event, partialTicks);
				// o controle do CPM continua cuidando do clique e das teclas; por cima vai o visual novo
				card(d, bounds, event.isHovered(bounds));
				if (d instanceof AbstractDropdownButtonData) dropdownColors((AbstractDropdownButtonData) d, bounds);
			}

			@Override
			public void mouseClick(MouseEvent event) {
				if (event.isHovered(bounds)) selected = d;
				if (d instanceof AbstractDropdownButtonData && openOptions((AbstractDropdownButtonData) d, bounds, event)) return;
				super.mouseClick(event);
			}
		};
		tile.setBounds(new Box(x, y, tw, TILE_H));
		e.setBounds(new Box(0, 0, tw, TILE_H));
		tile.addElement(e);
		inner.addElement(tile);
		buttons.add((IGestureButton) e);
		return true;
	}

	/** O CPM desenha o titulo e a opcao escolhida; aqui eles sao pintados por cima, no mesmo lugar. */
	private void dropdownColors(AbstractDropdownButtonData d, Box b) {
		int[] title = cores.get(id(d));
		if (title != null) Cores.paint(gui, b.x, b.y, d.getName(), title, Theme.TEXT);
		String sel = d.get();
		if (sel == null || sel.isEmpty()) return;
		int[] c = cores.get(ColorScreen.optionId(id(d), sel));
		if (c != null) Cores.paint(gui, b.x + b.w / 2 - gui.textWidth(sel) / 2, b.y + 10 + (b.h - 10) / 2 - 4, sel, c, Theme.TEXT);
	}

	/** Lista propria: cada linha na sua cor, e a previa mostra a opcao que esta sob o mouse. */
	private boolean openOptions(AbstractDropdownButtonData d, Box b, MouseEvent evt) {
		if (evt.isConsumed() || !evt.isInBounds(new Box(b.x, b.y + 10, b.w, b.h - 10))) return false;
		List<String> options = d.getActiveOptions();
		PopupMenu menu = new PopupMenu(gui, frame);
		for (String o : options) {
			String label = o.isEmpty() ? gui.i18nFormat("label.cpm.layerNone") : o;
			int[] c = o.isEmpty() ? null : cores.get(ColorScreen.optionId(id(d), o));
			menu.add(new Button(gui, label, () -> {
				d.set(o);
				frame.valueChanged();
				menu.close();
				markDirty();
			}) {
				@Override
				public void draw(MouseEvent event, float partialTicks) {
					boolean hot = event.isHovered(bounds);
					if (hot && preview != null) preview.show(d, o);
					gui.drawBox(bounds.x, bounds.y, bounds.w, bounds.h, hot ? Theme.BRIGHT : Theme.EDGE);
					gui.drawBox(bounds.x + 1, bounds.y + 1, bounds.w - 2, bounds.h - 2, hot ? Theme.SEL : Theme.PANEL);
					Cores.paint(gui, bounds.x + bounds.w / 2 - gui.textWidth(label) / 2, bounds.y + bounds.h / 2 - 4, label, c, Theme.TEXT);
				}
			});
		}
		Vec2i p = evt.getPos();
		menu.display(p.x - evt.x + b.x, p.y - evt.y + b.y + b.h, b.w);
		evt.consume();
		return true;
	}

	private void makePreview(Box b) {
		preview = new Preview(frame, def, camera);
		preview.setBackgroundColor(Theme.DEEP);
		if (!cameraSet) {
			camera.camDist = Math.max(32, b.h / 2.6f);
			cameraSet = true;
		}
		preview.setBounds(b);
		preview.show(selected);
	}

	/** O menu normal caberia numa tela deste tamanho? */
	private boolean fitsAt(int w, int h, Map<String, AbstractGestureButtonData> actions, Set<String> props, boolean pack) {
		Layout current = layout;
		layout = Layout.load(w, h);   // igual ao que build() fara nesse tamanho, senao a previsao erra
		try {
			return spots(layout.resolve(new ArrayList<>(actions.keySet()), props), w, h, pack) != null;
		} finally {
			layout = current;
		}
	}

	public void tick() {
		if (scaler.apply(gui)) dirty = true;
		if (loadingSince > 0 && !loading()) {
			loadingSince = -1;   // demorou demais: mostra o menu original
			dirty = true;
		}
	}

	/** Onde cada bloco do menu solto fica nesta tela. */
	private static final class Spots {
		Box preview, tools, side, models, bindings;
		Box[] sections;
		/** o titulo, no alto e no meio, tem lugar */
		boolean header = true;

		List<Box> all() {
			List<Box> l = new ArrayList<>(Arrays.asList(preview, tools, side, models, bindings));
			l.addAll(Arrays.asList(sections));
			l.removeIf(java.util.Objects::isNull);
			return l;
		}

		void write(Layout to, int w, int h) {
			put(to.preview, preview, w, h);
			put(to.tools, tools, w, h);
			put(to.side, side, w, h);
			put(to.models, models, w, h);
			put(to.bindings, bindings, w, h);
			for (int i = 0; i < sections.length; i++) put(to.sections.get(i), sections[i], w, h);
		}

		private static void put(Layout.Pos p, Box b, int w, int h) {
			if (b == null) return;
			p.x = b.x / (float) w;
			p.y = b.y / (float) h;
		}
	}

	private Spots spots;

	/** Cada bloco no lugar que o jogador escolheu, mesmo que um passe por cima do outro. */
	private Spots natural(List<List<String>> lists, int w, int h) {
		Spots s = new Spots();
		if (layout.showPreview) s.preview = clamp(layout.preview, layout.previewW, layout.previewH, w, h);
		s.tools = clamp(layout.tools, TOOLS_W, TOOLS_H, w, h);
		s.side = clamp(layout.side, SIDE_W, SIDE_H, w, h);
		s.models = clamp(layout.models, MODELS_W, TestIngameManager.isTesting() ? MODELS_H : 32, w, h);
		s.bindings = clamp(layout.bindings, BIND_W, BIND_H, w, h);
		s.sections = new Box[layout.sections.size()];
		for (int i = 0; i < s.sections.length; i++) {
			Layout.Section x = layout.sections.get(i);
			if (!lists.get(i).isEmpty()) s.sections[i] = clamp(x, sectionWidth(x), Math.min(sectionHeight(x, lists.get(i).size()), h - 4), w, h);
		}
		return s;
	}

	/** Os lugares dos blocos sem um passar por cima do outro, ou null. pack = pode tirar do lugar que o jogador escolheu. */
	private Spots spots(List<List<String>> lists, int w, int h, boolean pack) {
		if (w < TOOLS_W || h < SIDE_H + TOOLS_H) return null;
		int most = 1;
		for (int i = 0; i < layout.sections.size(); i++) {
			Layout.Section s = layout.sections.get(i);
			if (lists.get(i).isEmpty()) continue;
			if (sectionWidth(s) > w || !pack && sectionHeight(s, lists.get(i).size()) > h) return null;
			most = Math.max(most, Math.min(s.rows, (lists.get(i).size() + s.cols - 1) / s.cols));
		}
		if (!pack) {
			Spots s = natural(lists, w, h);
			List<Box> b = s.all();
			for (int i = 0; i < b.size(); i++) for (int j = i + 1; j < b.size(); j++) if (overlap(b.get(i), b.get(j))) return null;
			return s;
		}
		// primeiro com as listas inteiras; depois com menos linhas a vista (o resto rola)
		for (int rows = most; rows >= Math.min(3, most); rows--) for (boolean header : new boolean[] {true, false}) {
			Spots best = null;
			long cost = Long.MAX_VALUE;
			for (int order = 0; order < 4; order++) {
				Spots t = natural(lists, w, h);
				for (Box b : t.sections) if (b != null) b.h = Math.min(b.h, TITLE + rows * (TILE_H + GAP) + GAP);
				long c = arrange(t, order, header, w, h);
				if (c >= 0 && c < cost) {
					cost = c;
					best = t;
				}
			}
			if (best != null) {
				best.header = header;
				return best;
			}
		}
		return null;
	}

	/** Poe um bloco de cada vez no lugar livre mais perto de onde ele estava; o quanto andaram, ou -1 se algum nao coube. */
	private static long arrange(Spots s, int order, boolean header, int w, int h) {
		List<Box> lists = Arrays.asList(s.sections), next = new ArrayList<>(), done = new ArrayList<>();
		if (header) done.add(new Box(w / 2 - 70, 0, 140, 24));
		next.add(s.tools);
		switch (order) {
			case 0 -> {
				next.addAll(lists);
				next.addAll(Arrays.asList(s.preview, s.side, s.models, s.bindings));
			}
			case 1 -> {
				next.addAll(Arrays.asList(s.side, s.preview));
				next.addAll(lists);
				next.addAll(Arrays.asList(s.models, s.bindings));
			}
			case 2 -> {
				next.addAll(Arrays.asList(s.bindings, s.side, s.models, s.preview));
				next.addAll(lists);
			}
			default -> {
				next.addAll(Arrays.asList(s.bindings, s.preview, s.side));
				next.addAll(lists);
				next.add(s.models);
			}
		}
		long total = 0;
		for (Box b : next) {
			if (b == null) continue;
			// um lugar bom encosta na borda da tela ou em outro bloco
			Set<Integer> xs = new LinkedHashSet<>(Arrays.asList(b.x, 0, w - b.w)), ys = new LinkedHashSet<>(Arrays.asList(b.y, 0, h - b.h));
			for (Box d : done) {
				xs.add(d.x + d.w + 2);
				xs.add(d.x - b.w - 2);
				ys.add(d.y + d.h + 2);
				ys.add(d.y - b.h - 2);
			}
			long near = Long.MAX_VALUE;
			int bx = 0, by = 0;
			for (int x : xs) for (int y : ys) {
				if (x < 0 || y < 0 || x + b.w > w || y + b.h > h) continue;
				long far = (long) (x - b.x) * (x - b.x) + (long) (y - b.y) * (y - b.y);
				if (far >= near) continue;
				boolean free = true;
				for (Box d : done) free &= x >= d.x + d.w || d.x >= x + b.w || y >= d.y + d.h || d.y >= y + b.h;
				if (!free) continue;
				near = far;
				bx = x;
				by = y;
			}
			if (near == Long.MAX_VALUE) return -1;
			total += near;
			b.x = bx;
			b.y = by;
			done.add(b);
		}
		return total;
	}

	static boolean overlap(Box a, Box b) {
		return Math.min(a.x + a.w, b.x + b.w) - Math.max(a.x, b.x) > 6 && Math.min(a.y + a.h, b.y + b.h) - Math.max(a.y, b.y) > 6;
	}

	/** Janela pequena: barra em cima, barra embaixo, listas roladas no meio e a previa ao lado se couber. */
	private void buildCompact(Panel p, List<List<String>> lists, Map<String, AbstractGestureButtonData> actions, int w, int h, ServerStatus status) {
		int third = (w - 8 - 2 * GAP) / 3, x2 = 4 + third + GAP, x3 = x2 + third + GAP, last = w - 4 - x3;
		button(p, gui.i18nFormat("button.cpm.anim_reset_gesture"), 4, 3, third, this::resetGesture);
		button(p, gui.i18nFormat("button.cpm.anim_reset_pose"), x2, 3, third, this::resetPose);
		namesSwitch(p, x3, 3, last);
		modelsButton(p, status, 4, h - 23, third);
		button(p, gui.i18nFormat("button.cpm.bindingAndInfo"), x2, h - 23, third, this::openBindings);
		button(p, options ? "Anima\u00e7\u00f5es" : "Op\u00e7\u00f5es", x3, h - 23, last, () -> { options = !options; dirty = true; });

		int top = 26, mh = h - top - 26;
		int pw = layout.showPreview && w >= 320 ? Math.max(84, Math.min(layout.previewW, w / 4)) : 0;
		int aw = w - 8 - (pw > 0 ? pw + GAP : 0);
		int iw = aw - 2 * PAD - 4;

		Panel inner = new Panel(gui);
		int y = 0;
		if (options) {
			y = buildOptions(inner, status, iw);
		} else {
			int cols = Math.max(1, (iw + GAP) / (100 + GAP)), tw = (iw - (cols - 1) * GAP) / cols;
			for (int i = 0; i < layout.sections.size(); i++) {
				List<String> ids = lists.get(i);
				if (ids.isEmpty()) continue;
				String title = layout.sections.get(i).title;
				inner.addElement(new GuiElement(gui) {
					@Override
					public void draw(MouseEvent event, float partialTicks) {
						boolean art = Theme.icon(gui, layout.icon, bounds.x + 1, bounds.y);
						gui.drawText(bounds.x + (art ? 16 : 2), bounds.y + 2, Theme.cut(gui, title, bounds.w - 18), Theme.TEXT);
					}
				}.setBounds(new Box(0, y, iw, 12)));
				y += 14;
				int n = 0;
				for (String k : ids) if (tile(inner, actions.get(k), (n % cols) * (tw + GAP), y + (n / cols) * (TILE_H + GAP), tw)) n++;
				y += (n + cols - 1) / cols * (TILE_H + GAP) + 2;
			}
		}
		inner.setBounds(new Box(0, 0, iw + 2, Math.max(y, 1)));

		Panel box = new Panel(gui) {
			@Override
			public void draw(MouseEvent event, float partialTicks) {
				Theme.window(gui, bounds.x, bounds.y, bounds.w, bounds.h);
				super.draw(event, partialTicks);
			}
		};
		box.setBounds(new Box(4, top, aw, mh));
		ScrollPanel scp = new ScrollPanel(gui);
		scp.setBounds(new Box(PAD, PAD, aw - PAD - 3, mh - 2 * PAD));
		scp.setDisplay(inner);
		String key = options ? "\0options" : "\0lists";
		Integer old = scroll.get(key);
		if (old != null) scp.setScrollY(old);
		scrollers.put(key, scp);
		box.addElement(scp);
		p.addElement(box);
		if (pw > 0) {
			makePreview(new Box(w - 4 - pw, top, pw, mh));
			p.addElement(preview);
		}
	}

	private int buildOptions(Panel p, ServerStatus status, int iw) {
		int cols = iw >= 290 ? 2 : 1, bw = (iw - (cols - 1) * GAP) / cols;
		int[] n = {0};
		java.util.function.Supplier<int[]> next = () -> {
			int[] at = {(n[0] % cols) * (bw + GAP), (n[0] / cols) * 22};
			n[0]++;
			return at;
		};
		int[] at = next.get();
		propertiesButton(p, status, at[0], at[1], bw);
		at = next.get();
		button(p, gui.i18nFormat("button.cpm.safetySettings"), at[0], at[1], bw, () -> MinecraftClientAccess.get().openGui(SettingsGui::safetySettings));
		at = next.get();
		button(p, gui.i18nFormat("button.cpm.socialMenu"), at[0], at[1], bw, () -> MinecraftClientAccess.get().openGui(SocialGui::new));
		at = next.get();
		button(p, gui.i18nFormat("button.cpm.reload_models"), at[0], at[1], bw, MinecraftClientAccess.get().getDefinitionLoader()::clearCache);
		at = next.get();
		renderSwitch(p, at[0], at[1], bw);
		at = next.get();
		button(p, "Cores", at[0], at[1], bw, this::openColors);
		at = next.get();
		Button edit = button(p, "Editar menu", at[0], at[1], bw, () -> {});
		edit.setEnabled(false);
		edit.setTooltip(new Tooltip(frame, "Aumente a janela para editar o menu"));
		if (TestIngameManager.isTesting()) {
			at = next.get();
			button(p, gui.i18nFormat("button.cpm.open_editor"), at[0], at[1], bw, () -> MinecraftClientAccess.get().openGui(EditorGui::new));
			at = next.get();
			button(p, gui.i18nFormat("button.cpm.effect.setFpHandPos"), at[0], at[1], bw, () -> MinecraftClientAccess.get().openGui(FirstPersonHandPosGui::new));
		}
		return (n[0] + cols - 1) / cols * 22;
	}

	private void resetGesture() {
		MinecraftClientAccess.get().getPlayerRenderManager().getAnimationEngine().clearGesture(def);
		dirty = true;
	}

	private void resetPose() {
		MinecraftClientAccess.get().getPlayerRenderManager().getAnimationEngine().clearCustomPose(def);
		dirty = true;
	}

	private void namesSwitch(Panel p, int x, int y, int w) {
		Checkbox names = new Controls.KSwitch(gui, gui.i18nFormat("button.cpm.render_name"));
		names.setBounds(new Box(x, y, w, 20));
		names.setSelected(Player.isEnableNames());
		names.setAction(() -> {
			boolean v = !names.isSelected();
			names.setSelected(v);
			Player.setEnableNames(v);
		});
		p.addElement(names);
	}

	private void renderSwitch(Panel p, int x, int y, int w) {
		String k = "";
		for (com.tom.cpl.gui.IKeybind kb : Keys.all()) if (kb.getName().startsWith("renderToggle")) k = kb.getBoundKey();
		if (k.isEmpty()) k = gui.i18nFormat("label.cpm.key_unbound");
		Checkbox render = new Controls.KSwitch(gui, gui.i18nFormat("button.cpm.render_models", k));
		render.setBounds(new Box(x, y, w, 20));
		render.setSelected(Player.isEnableRendering());
		render.setAction(() -> {
			boolean v = !render.isSelected();
			render.setSelected(v);
			Player.setEnableRendering(v);
		});
		p.addElement(render);
	}

	private void propertiesButton(Panel p, ServerStatus status, int x, int y, int w) {
		Button props = button(p, gui.i18nFormat("button.cpm.modelProperties"), x, y, w, () -> MinecraftClientAccess.get().openGui(ModelPropertiesGui::new));
		if (status != ServerStatus.INSTALLED || !MinecraftClientAccess.get().getNetHandler().hasServerCap(ServerCaps.GESTURES)) {
			props.setEnabled(false);
			props.setTooltip(new Tooltip(frame, gui.i18nFormat("label.cpm.feature_unavailable")));
		}
	}

	private void modelsButton(Panel p, ServerStatus status, int x, int y, int w) {
		Button skin = button(p, gui.i18nFormat("button.cpm.models"), x, y, w, () -> MinecraftClientAccess.get().openGui(ModelsGui::new));
		if (status != ServerStatus.INSTALLED) {
			skin.setEnabled(false);
			skin.setTooltip(new Tooltip(frame, gui.i18nFormat("label.cpm.feature_unavailable")));
		}
	}

	private void card(AbstractGestureButtonData d, Box b, boolean hot) {
		boolean toggle = d instanceof BoolParameterToggleButtonData;
		if (!toggle && !(d instanceof CustomPoseGestureButtonData)) return;   // slider e lista suspensa
		ServerStatus status = MinecraftClientAccess.get().getServerSideStatus();
		boolean usable = !toggle || MinecraftClientAccess.get().getNetHandler().hasServerCap(ServerCaps.GESTURES);
		boolean on = toggle && usable && ((BoolParameterToggleButtonData) d).getValue();
		int edge = hot ? Theme.BRIGHT : on || d == selected ? Theme.ACCENT : Theme.EDGE;
		Theme.box(gui, b.x, b.y, b.w, b.h, 5, on ? Theme.ON : hot ? Theme.HOVER : Theme.PANEL, edge);
		BoundKeyInfo key = frame.getBoundKey(d.getKeybindId());
		String bound = key == null ? null : key.bound;
		int right = toggle ? 24 : 14;
		int ty = b.y + b.h / 2 - (bound == null ? 4 : 9);
		Cores.paint(gui, b.x + 6, ty, Theme.cut(gui, d.getName(), b.w - 8 - right), usable ? cores.get(id(d)) : null, usable ? Theme.TEXT : Theme.MUTED);
		if (bound != null) gui.drawText(b.x + 6, ty + 11, Theme.cut(gui, bound, b.w - 8 - right), Theme.MUTED);
		if (toggle) Theme.toggle(gui, b.x + b.w - 23, b.y + b.h / 2 - 5, on);
		else Theme.play(gui, b.x + b.w - 11, b.y + b.h / 2 - 3, hot ? Theme.BRIGHT : Theme.ACCENT);
	}

	public void beforeDraw() {
		if (layout != null && layout.enabled) Theme.apply(gui.getColors());
	}

	public void afterDraw() {
		Theme.restore(gui.getColors());
	}

	void hover(AbstractGestureButtonData d) {
		hovered = d;
		if (preview != null) preview.show(d);
	}

	private Button button(Panel p, String text, int x, int y, int w, Runnable r) {
		Button b = new Controls.KButton(gui, text, r);
		b.setBounds(new Box(x, y, w, 20));
		p.addElement(b);
		return b;
	}

	private Panel group(Panel p, Box at) {
		Panel g = new Panel(gui) {
			@Override
			public void draw(MouseEvent event, float partialTicks) {
				Theme.window(gui, bounds.x, bounds.y, bounds.w, bounds.h);
				super.draw(event, partialTicks);
			}
		};
		g.setBounds(at);
		p.addElement(g);
		return g;
	}

	static final int TOOLS_W = 466, TOOLS_H = 32, SIDE_W = 172, SIDE_H = 116, MODELS_W = 172, MODELS_H = 74, BIND_W = 108, BIND_H = 32;

	/** Os mesmos botoes do menu original, cada grupo onde o jogador quiser. */
	private void buildTools(Panel p, Spots at, ServerStatus status) {
		Panel t = group(p, at.tools);
		button(t, gui.i18nFormat("button.cpm.anim_reset_gesture"), 6, 6, 100, this::resetGesture);
		button(t, gui.i18nFormat("button.cpm.anim_reset_pose"), 110, 6, 100, this::resetPose);
		namesSwitch(t, 214, 6, 100);
		button(t, "Cores", 320, 6, 50, this::openColors);
		button(t, "Editar menu", 374, 6, 86, () -> { editing = true; dirty = true; });

		Panel s = group(p, at.side);
		propertiesButton(s, status, 6, 6, 160);
		button(s, gui.i18nFormat("button.cpm.safetySettings"), 6, 27, 160, () -> MinecraftClientAccess.get().openGui(SettingsGui::safetySettings));
		button(s, gui.i18nFormat("button.cpm.socialMenu"), 6, 48, 160, () -> MinecraftClientAccess.get().openGui(SocialGui::new));
		button(s, gui.i18nFormat("button.cpm.reload_models"), 6, 69, 160, MinecraftClientAccess.get().getDefinitionLoader()::clearCache);
		renderSwitch(s, 6, 90, 160);

		boolean testing = TestIngameManager.isTesting();
		int my = testing ? 48 : 6;
		Panel m = group(p, at.models);
		modelsButton(m, status, 6, my, 160);
		if (testing) {
			button(m, gui.i18nFormat("button.cpm.open_editor"), 6, 27, 160, () -> MinecraftClientAccess.get().openGui(EditorGui::new));
			button(m, gui.i18nFormat("button.cpm.effect.setFpHandPos"), 6, 6, 160, () -> MinecraftClientAccess.get().openGui(FirstPersonHandPosGui::new));
		}

		Panel b = group(p, at.bindings);
		button(b, gui.i18nFormat("button.cpm.bindingAndInfo"), 6, 6, 100, this::openBindings);
	}

	private void openColors() {
		coloring = true;
		dirty = true;
	}

	void confirmClear(Runnable yes) {
		com.tom.cpl.gui.elements.ConfirmPopup.confirm(frame, "Tirar todas as cores deste modelo?", yes);
	}

	private void openBindings() {
		StringBuilder keys = new StringBuilder(gui.i18nFormat("label.cpm.quick_key_short") + ":");
		for (com.tom.cpl.gui.IKeybind kb : Keys.all()) {
			if (!kb.getName().startsWith("qa_")) continue;
			String k = kb.getBoundKey();
			if (k.isEmpty()) k = gui.i18nFormat("label.cpm.key_unbound");
			keys.append("\\" + gui.i18nFormat("key.cpm." + kb.getName()) + ": " + k);
		}
		String info = gui.i18nFormat("label.cpm.quick_key_info") + "\\" + gui.i18nFormat("tooltip.cpm.gestureQuickAccess");
		frame.openPopup(new BindingsInfoPopup(frame, gui.i18nFormat("button.cpm.bindingAndInfo"), info, keys.toString()));
	}

	/** No menu original (desligado), deixa um botao para voltar. */
	public void addToOriginal(Panel p) {
		if (layout == null || layout.enabled) return;
		button(p, "Menu Kronalis", 10, 34, 100, () -> {
			layout.enabled = true;
			layout.save();
			dirty = true;
		});
	}

	void markDirty() {
		dirty = true;
	}

	public void refreshIfDirty() {
		if (!dirty || content == null) return;
		dirty = false;
		if (editing) layout.save();   // fechar com ESC no meio da edicao nao perde nada
		scrollers.forEach((t, p) -> scroll.put(t, p.getScrollY()));
		content.getElements().clear();
		scrollers.clear();
		if (!build(content, def, buttons)) frame.init(content.getBounds().w, content.getBounds().h);
	}

	/** Properties ligadas por aqui ficam salvas, como na tela de Properties do CPM. */
	public void saveProperties(ModelDefinition def) {
		if (def == null || def.getAnimations().getProfileId() == null) return;
		ConfigEntry ce = ModConfig.getCommonConfig().getEntry(ConfigKeys.MODEL_PROPERTIES)
				.getEntry(def.getAnimations().getProfileId()).getEntry(ConfigKeys.MODEL_PROPERTIES_VALUES);
		for (AbstractGestureButtonData d : def.getAnimations().getNamedActions()) if (d.isProperty()) d.storeTo(ce);
	}
}
