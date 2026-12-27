package com.kronalis.cpmmenu;

import java.util.ArrayList;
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
import com.tom.cpl.gui.elements.ScrollPanel;
import com.tom.cpl.gui.elements.Tooltip;
import com.tom.cpl.math.Box;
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
	boolean editing;
	private boolean dirty;
	private Panel content;
	private List<IGestureButton> buttons;
	private final ViewportCamera camera = new ViewportCamera();
	private boolean cameraSet;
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
		if (layout == null) layout = Layout.load(w, h);
		Theme.set(layout.theme);
		ServerStatus status = MinecraftClientAccess.get().getServerSideStatus();
		if (!layout.enabled || def == null || def.getResolveState() != ModelLoadingState.LOADED
				|| status == ServerStatus.OFFLINE || status == ServerStatus.UNAVAILABLE) return false;
		buttons.clear();

		if (layout.showPreview) {
			preview = new Preview(frame, def, camera);
			preview.setBackgroundColor(Theme.DEEP);
			if (!cameraSet) {
				camera.camDist = Math.max(32, layout.previewH / 2.6f);
				cameraSet = true;
			}
			preview.setBounds(clamp(layout.preview, layout.previewW, layout.previewH, w, h));
			preview.show(selected);
		}

		Map<String, AbstractGestureButtonData> actions = actions();
		Set<String> props = new LinkedHashSet<>();
		actions.forEach((k, v) -> { if (v.isProperty()) props.add(k); });
		List<List<String>> lists = layout.resolve(new ArrayList<>(actions.keySet()), props);

		p.addElement(new GuiElement(gui) {
			@Override
			public void draw(MouseEvent event, float partialTicks) {
				gui.drawBox(0, 0, w, h, 0x6607050E);
				if (!editing) Theme.header(gui, layout.title, layout.icon, w / 2, 5);
			}
		}.setBounds(new Box(0, 0, w, h)));

		if (editing) {
			if (preview != null) p.addElement(preview);
			p.addElement(new Editor(this, actions, lists).setBounds(new Box(0, 0, w, h)));
			return true;
		}

		scrollers.clear();
		for (int i = 0; i < layout.sections.size(); i++) buildSection(p, layout.sections.get(i), lists.get(i), actions, w, h);
		if (preview != null) p.addElement(preview);
		buildTools(p, w, h, status);
		this.buttons.forEach(IGestureButton::updateKeybinds);
		return true;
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

	private void buildSection(Panel p, Layout.Section s, List<String> ids, Map<String, AbstractGestureButtonData> actions, int w, int h) {
		if (ids.isEmpty()) return;
		int sw = sectionWidth(s);
		int sh = Math.min(sectionHeight(s, ids.size()), h - 4);
		Box b = clamp(s, sw, sh, w, h);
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
			GuiElement e = GestureGuiButtons.make(frame, d);
			if (e == null) continue;
			Panel tile = new Panel(gui) {
				@Override
				public void draw(MouseEvent event, float partialTicks) {
					if (event.isHovered(bounds)) hover(d);
					super.draw(event, partialTicks);
					// o controle do CPM continua cuidando do clique e das teclas; por cima vai o visual novo
					card(d, bounds, event.isHovered(bounds));
				}

				@Override
				public void mouseClick(MouseEvent event) {
					if (event.isHovered(bounds)) selected = d;
					super.mouseClick(event);
				}
			};
			tile.setBounds(new Box((n % s.cols) * (s.width + GAP), (n / s.cols) * (TILE_H + GAP), s.width, TILE_H));
			e.setBounds(new Box(0, 0, s.width, TILE_H));
			tile.addElement(e);
			inner.addElement(tile);
			buttons.add((IGestureButton) e);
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
		gui.drawText(b.x + 6, ty, Theme.cut(gui, d.getName(), b.w - 8 - right), usable ? Theme.TEXT : Theme.MUTED);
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

	private Panel group(Panel p, Layout.Pos pos, int bw, int bh, int w, int h) {
		Panel g = new Panel(gui) {
			@Override
			public void draw(MouseEvent event, float partialTicks) {
				Theme.window(gui, bounds.x, bounds.y, bounds.w, bounds.h);
				super.draw(event, partialTicks);
			}
		};
		g.setBounds(clamp(pos, bw, bh, w, h));
		p.addElement(g);
		return g;
	}

	static final int TOOLS_W = 412, TOOLS_H = 32, SIDE_W = 172, SIDE_H = 116, MODELS_W = 172, MODELS_H = 74, BIND_W = 108, BIND_H = 32;

	/** Os mesmos botoes do menu original, cada grupo onde o jogador quiser. */
	private void buildTools(Panel p, int w, int h, ServerStatus status) {
		Panel t = group(p, layout.tools, TOOLS_W, TOOLS_H, w, h);
		button(t, gui.i18nFormat("button.cpm.anim_reset_gesture"), 6, 6, 100, () -> {
			MinecraftClientAccess.get().getPlayerRenderManager().getAnimationEngine().clearGesture(def);
			dirty = true;
		});
		button(t, gui.i18nFormat("button.cpm.anim_reset_pose"), 110, 6, 100, () -> {
			MinecraftClientAccess.get().getPlayerRenderManager().getAnimationEngine().clearCustomPose(def);
			dirty = true;
		});
		Checkbox names = new Controls.KSwitch(gui, gui.i18nFormat("button.cpm.render_name"));
		names.setBounds(new Box(214, 6, 100, 20));
		names.setSelected(Player.isEnableNames());
		names.setAction(() -> {
			boolean v = !names.isSelected();
			names.setSelected(v);
			Player.setEnableNames(v);
		});
		t.addElement(names);
		button(t, "Editar menu", 320, 6, 86, () -> { editing = true; dirty = true; });

		Panel s = group(p, layout.side, SIDE_W, SIDE_H, w, h);
		Button props = button(s, gui.i18nFormat("button.cpm.modelProperties"), 6, 6, 160, () -> MinecraftClientAccess.get().openGui(ModelPropertiesGui::new));
		if (status != ServerStatus.INSTALLED || !MinecraftClientAccess.get().getNetHandler().hasServerCap(ServerCaps.GESTURES)) {
			props.setEnabled(false);
			props.setTooltip(new Tooltip(frame, gui.i18nFormat("label.cpm.feature_unavailable")));
		}
		button(s, gui.i18nFormat("button.cpm.safetySettings"), 6, 27, 160, () -> MinecraftClientAccess.get().openGui(SettingsGui::safetySettings));
		button(s, gui.i18nFormat("button.cpm.socialMenu"), 6, 48, 160, () -> MinecraftClientAccess.get().openGui(SocialGui::new));
		button(s, gui.i18nFormat("button.cpm.reload_models"), 6, 69, 160, MinecraftClientAccess.get().getDefinitionLoader()::clearCache);
		String k = "";
		for (com.tom.cpl.gui.IKeybind kb : Keys.all()) if (kb.getName().startsWith("renderToggle")) k = kb.getBoundKey();
		if (k.isEmpty()) k = gui.i18nFormat("label.cpm.key_unbound");
		Checkbox render = new Controls.KSwitch(gui, gui.i18nFormat("button.cpm.render_models", k));
		render.setBounds(new Box(6, 90, 160, 20));
		render.setSelected(Player.isEnableRendering());
		render.setAction(() -> {
			boolean v = !render.isSelected();
			render.setSelected(v);
			Player.setEnableRendering(v);
		});
		s.addElement(render);

		boolean testing = TestIngameManager.isTesting();
		int my = testing ? 48 : 6;
		Panel m = group(p, layout.models, MODELS_W, testing ? MODELS_H : 32, w, h);
		Button skin = button(m, gui.i18nFormat("button.cpm.models"), 6, my, 160, () -> MinecraftClientAccess.get().openGui(ModelsGui::new));
		if (status != ServerStatus.INSTALLED) {
			skin.setEnabled(false);
			skin.setTooltip(new Tooltip(frame, gui.i18nFormat("label.cpm.feature_unavailable")));
		}
		if (testing) {
			button(m, gui.i18nFormat("button.cpm.open_editor"), 6, 27, 160, () -> MinecraftClientAccess.get().openGui(EditorGui::new));
			button(m, gui.i18nFormat("button.cpm.effect.setFpHandPos"), 6, 6, 160, () -> MinecraftClientAccess.get().openGui(FirstPersonHandPosGui::new));
		}

		Panel b = group(p, layout.bindings, BIND_W, BIND_H, w, h);
		button(b, gui.i18nFormat("button.cpm.bindingAndInfo"), 6, 6, 100, this::openBindings);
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
