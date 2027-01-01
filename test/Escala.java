import java.awt.Graphics2D; import java.awt.Color; import java.awt.Font; import java.awt.image.BufferedImage; import java.io.File; import java.lang.reflect.*; import java.util.*; import java.util.function.BiFunction;
import javax.imageio.ImageIO;
import com.tom.cpl.gui.*; import com.tom.cpl.gui.elements.*; import com.tom.cpl.math.*;
import com.tom.cpm.shared.*; import com.tom.cpm.shared.animation.*; import com.tom.cpm.shared.definition.ModelDefinition;
import com.tom.cpm.shared.gui.GestureGui; import com.tom.cpm.shared.gui.panel.Panel3d; import com.tom.cpm.shared.network.NetHandler; import com.tom.cpm.shared.network.ServerCaps;
import com.tom.cpm.shared.parts.anim.menu.*;
import com.kronalis.cpmmenu.*;

public class Escala {
	static int opt, PW, PH; static Runnable onScale; static boolean recusa;
	static int max(int pw, int ph) { int s = 1; while (pw / (s + 1) >= 320 && ph / (s + 1) >= 240) s++; return s; }
	static int eff() { int m = max(PW, PH); return opt <= 0 ? m : Math.min(opt, m); }
	static Graphics2D g; static final int W = 1400, H = 800;
	static Object proxy(Class<?> c, InvocationHandler h) { return Proxy.newProxyInstance(Escala.class.getClassLoader(), new Class<?>[] {c}, h); }
	static Object def(Method m) { Class<?> r = m.getReturnType(); if (r == boolean.class) return false; if (r == int.class) return 0; if (r == float.class) return 0f; if (r == byte.class) return (byte) 0; return null; }
	static void set(Object o, String f, Object v) throws Exception { Class<?> c = o.getClass(); while (true) try { Field x = c.getDeclaredField(f); x.setAccessible(true); x.set(o, v); return; } catch (NoSuchFieldException e) { c = c.getSuperclass(); } }
	static Object unsafe(Class<?> c) throws Exception { Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); f.setAccessible(true); return ((sun.misc.Unsafe) f.get(null)).allocateInstance(c); }

	public static class Net extends NetHandler<String, Object, Object> {
		public Net() { super((a, b) -> a + b); }
		@Override public boolean hasServerCap(ServerCaps c) { return true; }
		@Override public boolean hasModClient() { return true; }
	}

	public static void main(String[] args) throws Exception {
		BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB); g = img.createGraphics(); g.setFont(new Font("Monospaced", Font.BOLD, 10));
		UIColors colors = new UIColors(); IGui.CtxStack stack = new IGui.CtxStack(W, H); Frame[] frame = new Frame[1];
		NativeGuiComponents nat = new NativeGuiComponents();
		nat.register(Panel3d.class, p -> new Panel3d.Panel3dNative(p) {
			public void render(float t) { Box b = getBounds(); g.setColor(new Color(0x2d5a3d)); g.fillRect(panel.getGui().getOffset().x + b.x + b.w/3, panel.getGui().getOffset().y + b.y + b.h/5, b.w/3, b.h*3/5); }
			public com.tom.cpl.render.RenderTypes<com.tom.cpm.shared.model.render.RenderMode> getRenderTypes() { return null; }
			public com.tom.cpl.render.RenderTypes<com.tom.cpm.shared.model.render.RenderMode> getRenderTypes(String s) { return null; }
			public com.tom.cpl.util.Image takeScreenshot(Vec2i v) { return null; }
			public Mat4f getView() { return null; } public Mat4f getProjection() { return null; }
		});
		IGui gui = (IGui) proxy(IGui.class, (p, m, a) -> {
			if (m.isDefault()) return InvocationHandler.invokeDefault(p, m, a);
			String n = m.getName();
			switch (n) {
			case "getColors": return colors; case "getStack": return stack; case "getNative": return nat; case "getFrame": return frame[0];
			case "getScale": return opt; case "getMaxScale": return max(PW, PH) + 1;
			case "setScale": if (!recusa && opt != (int) a[0]) { opt = (int) a[0]; onScale.run(); } return null;
			case "textWidth": return ((String) a[0]).length() * 6;
			case "i18nFormat": { String k = (String) a[0]; return k.substring(k.lastIndexOf('.') + 1).replace("anim_", ""); }
			case "setupCut": { Box c = ((IGui) p).getContext().cutBox; g.setClip(c.x, c.y, c.w, c.h); return null; }
			case "drawBox": if (a[0] instanceof Integer) { Vec2i o = ((IGui) p).getContext().off; g.setColor(new Color((int) a[4], true)); g.fillRect((int) a[0] + o.x, (int) a[1] + o.y, (int) a[2], (int) a[3]); } return null;
			case "drawText": if (a.length == 4) { Vec2i o = ((IGui) p).getContext().off; g.setColor(new Color((int) a[3], true)); g.drawString((String) a[2], (int) a[0] + o.x, (int) a[1] + o.y + 8); } return null;
			default: return def(m);
			}
		});
		// minecraft falso
		AnimationEngine engine = new AnimationEngine();
		Object render = proxy(Class.forName("com.tom.cpm.shared.MinecraftClientAccess").getMethod("getPlayerRenderManager").getReturnType(), (p, m, a) -> m.getName().equals("getAnimationEngine") ? engine : def(m));
		Net net = new Net();
		ModelDefinition model = (ModelDefinition) unsafe(ModelDefinition.class);
		AnimationRegistry reg = new AnimationRegistry(); set(model, "animations", reg); set(model, "resolveState", ModelDefinition.ModelLoadingState.LOADED);
		Object player = null;
		Object mca = proxy(MinecraftClientAccess.class, (p, m, a) -> {
			if (m.getName().equals("isInGame")) return true;
			if (m.isDefault()) return InvocationHandler.invokeDefault(p, m, a);
			if (m.getName().equals("getPlayerRenderManager")) return render;
			if (m.getName().equals("getNetHandler")) return net;
			if (m.getName().equals("getKeybinds")) return new ArrayList<>(); if (m.getName().equals("getDefinitionLoader")) return unsafe(m.getReturnType());
			return def(m);
		});
		Field inst = null; for (Field f : MinecraftObjectHolder.class.getDeclaredFields()) { f.setAccessible(true); if (f.getName().equals("clientObject")) f.set(null, mca); }
		File cfg = File.createTempFile("cpm", ".json"); cfg.delete();
		com.tom.cpl.config.ModConfigFile mc = new com.tom.cpl.config.ModConfigFile(cfg);
		Object common = proxy(MinecraftCommonAccess.class, (p, m, a) -> m.getName().equals("getConfig") ? mc : def(m));
		for (Field f : MinecraftObjectHolder.class.getDeclaredFields()) { f.setAccessible(true); if (f.getName().equals("commonObject")) f.set(null, common); }
		IKeybind kb = (IKeybind) proxy(IKeybind.class, (p, m, a) -> m.getReturnType() == String.class ? "" : def(m));

		byte[] sync = new byte[40]; reg.setParams(new com.tom.cpm.shared.parts.anim.ParameterDetails(sync, new byte[0])); set(engine, "gestureData", new byte[40]);
		Field cf = null; for (Field f : KMenu.class.getDeclaredFields()) if (f.getName().equals("compact")) cf = f; cf.setAccessible(true); final Field compact = cf;
		for (Field f : Class.forName("com.tom.cpm.shared.KeyBindings").getDeclaredFields()) { f.setAccessible(true); if (f.getType() == IKeybind.class) f.set(null, kb); else if (f.getType() == IKeybind[].class) Arrays.fill((IKeybind[]) f.get(null), kb); }
		int pequenos = 0, compactos = 0, ruins = 0, casos = 0, piscadas = 0;
		for (int animacoes : new int[] {0, 4, 30}) {
			AnimationRegistry r = new AnimationRegistry(); r.setParams(new com.tom.cpm.shared.parts.anim.ParameterDetails(new byte[60], new byte[0])); set(model, "animations", r);
			for (int i = 0; i < animacoes; i++) { BoolParameterToggleButtonData d = new BoolParameterToggleButtonData(); d.setName("A" + i); d.setDef(model); d.parameter = i + 2; d.mask = 1; r.register(d); }
			for (boolean salvo : new boolean[] {false, true}) for (int[] tela : new int[][] {{1920,1080},{1920,1001},{1366,705},{1280,720},{1600,837},{2560,1369},{854,480},{3840,2100},{1000,700}}) for (int esc = 0; esc <= 4; esc++) for (boolean rec : new boolean[] {false, true}) {
				Layout.dir = java.nio.file.Files.createTempDirectory("lay"); PW = tela[0]; PH = tela[1]; opt = esc; recusa = rec;
				if (salvo) Layout.load(960, 540).save();
				GestureGui gg = new GestureGui(gui); frame[0] = gg; set(gg, "def", model); KMenu menu = new KMenu(gg);
				Panel content = new Panel(gui); java.util.List<com.tom.cpm.shared.gui.gesture.IGestureButton> btns = new ArrayList<>(); int[] trocas = {0};
				Runnable init = () -> { int e = eff(), w = (PW + e - 1) / e, h = (PH + e - 1) / e; content.getElements().clear(); content.setBounds(new Box(0, 0, w, h)); menu.build(content, model, btns); };
				onScale = () -> { trocas[0]++; init.run(); };
				init.run(); String antes = null; int vistas = 0;
				for (int t = 0; t < 60; t++) { menu.refreshIfDirty(); int nEl = content.getElements().size(); String v = nEl <= 1 ? null : eff() + "/" + compact.get(menu); if (v != null && !v.equals(antes)) { vistas++; antes = v; } menu.tick(); }
				casos++; if (trocas[0] > 3 || antes == null) { ruins++; if (ruins <= 6) System.out.println("RUIM anim=" + animacoes + " salvo=" + salvo + " " + PW + "x" + PH + " escala=" + esc + " recusa=" + rec + " trocas=" + trocas[0] + " fim=" + antes); }
				if (vistas > 1) piscadas++;
				if (!rec && antes != null) { int e = eff(), min = PH >= 2000 ? 4 : PH > 1100 ? 3 : PH >= 690 && PW >= 1280 ? 2 : 1; if (e < min) { pequenos++; if (pequenos < 6) System.out.println("PEQUENO anim=" + animacoes + " " + PW + "x" + PH + " escala=" + esc + " -> " + antes); } if (antes.endsWith("true") && PW >= 1280) { compactos++; if (compactos < 8) System.out.println("COMPACTO anim=" + animacoes + " salvo=" + salvo + " " + PW + "x" + PH + " escala=" + esc + " -> " + antes); } }
			}
		}
		// fotos: o menu do jogador em 1366x745 com a escala em 1, antes de abrir e depois
		for (int animacoes : new int[] {12, 44}) for (boolean padrao : new boolean[] {false, true}) for (int[] tela : new int[][] {{1366, 745}, {1920, 1001}}) {
			AnimationRegistry r = new AnimationRegistry(); r.setParams(new com.tom.cpm.shared.parts.anim.ParameterDetails(new byte[60], new byte[0])); set(model, "animations", r);
			for (int i = 0; i < animacoes; i++) { BoolParameterToggleButtonData d = new BoolParameterToggleButtonData(); d.setName("Animacao " + i); d.setDef(model); d.parameter = i + 2; d.mask = 1; r.register(d); }
			Layout.dir = java.nio.file.Files.createTempDirectory("lay"); PW = tela[0]; PH = tela[1]; opt = 1; recusa = false;
			if (!padrao) { Layout l = Layout.load(1366, 745); l.sections.clear(); Layout.Section s = Layout.section("Animacoes", "normal", 309f / 1366, 160f / 745); s.cols = 3; s.width = 130; l.sections.add(s); l.tools.x = 302f / 1366; l.tools.y = 60f / 745; l.preview.x = 1185f / 1366; l.preview.y = 105f / 745; l.side.x = 1137f / 1366; l.side.y = 590f / 745; l.models.x = 0; l.models.y = 602f / 745; l.bindings.x = 15f / 1366; l.bindings.y = 16f / 745; l.title = "Menu do CPM"; l.save(); }
			GestureGui gg = new GestureGui(gui); frame[0] = gg; set(gg, "def", model); KMenu menu = new KMenu(gg); Panel content = new Panel(gui); java.util.List<com.tom.cpm.shared.gui.gesture.IGestureButton> btns = new ArrayList<>();
			Runnable init = () -> { int e = eff(), w = (PW + e - 1) / e, h = (PH + e - 1) / e; content.getElements().clear(); content.setBounds(new Box(0, 0, w, h)); menu.build(content, model, btns); }; onScale = init; init.run(); for (int t = 0; t < 20; t++) { menu.refreshIfDirty(); menu.tick(); }
			int w = PW / eff(), h = PH / eff(); g.setClip(0, 0, W, H); g.setColor(new Color(0x14200f)); g.fillRect(0, 0, W, H); menu.beforeDraw(); content.draw(new MouseEvent(-9, -9, 0), 0); menu.afterDraw(); ImageIO.write(img.getSubimage(0, 0, w, h), "png", new File(System.getProperty("fotos", ".") + "/foto_" + animacoes + (padrao ? "_padrao_" : "_dele_") + PW + ".png")); System.out.println("foto " + animacoes + " " + padrao + " " + PW + " escala " + eff());
		}
		System.out.println("casos " + casos + " oscilando/vazios " + ruins + " mostrando mais de uma tela ao abrir " + piscadas + " pequenos demais " + pequenos + " compactos em tela grande " + compactos);
	}
	static Layout layoutOf(KMenu m) throws Exception { Field f = KMenu.class.getDeclaredField("layout"); f.setAccessible(true); return (Layout) f.get(m); }
	static Panel clear(Panel p) { p.getElements().clear(); return p; }
	static void drag(Panel p, int x0, int y0, int x1, int y1) { p.mouseClick(new MouseEvent(x0, y0, 0)); p.mouseDrag(new MouseEvent(x1, y1, 0)); p.mouseRelease(new MouseEvent(x1, y1, 0)); }
	static Box box(Layout.Section s, int w, int h) { return new Box(Math.round(s.x * w), Math.round(s.y * h), 0, 0); }
}
