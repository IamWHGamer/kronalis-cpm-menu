import java.awt.Graphics2D; import java.awt.Color; import java.awt.Font; import java.awt.image.BufferedImage; import java.io.File; import java.lang.reflect.*; import java.util.*; import java.util.function.BiFunction;
import javax.imageio.ImageIO;
import com.tom.cpl.gui.*; import com.tom.cpl.gui.elements.*; import com.tom.cpl.math.*;
import com.tom.cpm.shared.*; import com.tom.cpm.shared.animation.*; import com.tom.cpm.shared.definition.ModelDefinition;
import com.tom.cpm.shared.gui.GestureGui; import com.tom.cpm.shared.gui.panel.Panel3d; import com.tom.cpm.shared.network.NetHandler; import com.tom.cpm.shared.network.ServerCaps;
import com.tom.cpm.shared.parts.anim.menu.*;
import com.kronalis.cpmmenu.*;

public class T {
	static Graphics2D g; static final int W = 854, H = 480;
	static Object proxy(Class<?> c, InvocationHandler h) { return Proxy.newProxyInstance(T.class.getClassLoader(), new Class<?>[] {c}, h); }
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
			case "getScale": return 1; case "getMaxScale": return 2; case "getColors": return colors; case "getStack": return stack; case "getNative": return nat; case "getFrame": return frame[0];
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
		for (Field f : Class.forName("com.tom.cpm.shared.KeyBindings").getDeclaredFields()) { f.setAccessible(true); if (f.getType() == IKeybind.class) f.set(null, kb); else if (f.getType() == IKeybind[].class) Arrays.fill((IKeybind[]) f.get(null), kb); }
		// animacoes
		byte[] sync = new byte[40]; reg.setParams(new com.tom.cpm.shared.parts.anim.ParameterDetails(sync, new byte[0])); set(engine, "gestureData", new byte[40]);
		int n = 2;
		for (String s : new String[] {"MASK","Piscar","Almas da boca","Trajado","Roupa preta","Praia","Sem Camisa","Cavaleiro das Almas","Necromante","Lanterna","Asas"}) {
			BoolParameterToggleButtonData d = new BoolParameterToggleButtonData(); d.setName(s); d.setDef(model); d.parameter = n++; d.mask = 1;
			d.isProperty = n > 5; reg.register(d);
		}
		for (String s : new String[] {"Patada","Esmagar","Mordida","Rugido das Almas"}) { CustomPoseGestureButtonData d = CustomPoseGestureButtonData.gesture(); d.setName(s); d.setDef(model); d.id = n++; reg.register(d); }
		DropdownButtonData dd = new DropdownButtonData(); dd.setName("Expressoes"); dd.setDef(model); dd.parameter = n++; dd.add(""); dd.add("Bravo"); reg.register(dd);

		Layout.dir = java.nio.file.Files.createTempDirectory("lay");
		GestureGui gg = new GestureGui(gui); frame[0] = gg;
		set(gg, "def", model); KMenu menu = new KMenu(gg);
		Panel content = new Panel(gui); content.setBounds(new Box(0, 0, W, H));
		java.util.List<com.tom.cpm.shared.gui.gesture.IGestureButton> btns = new ArrayList<>();
		System.out.println("build " + menu.build(content, model, btns));
		BiFunction<String, Integer, Void> shot = (name, x) -> { try { g.setClip(0,0,W,H); g.setColor(new Color(0x14200f)); g.fillRect(0, 0, W, H); menu.beforeDraw(); content.draw(new MouseEvent(x, 140, 0), 0); menu.afterDraw(); ImageIO.write(img, "png", new File(name)); } catch (Exception e) { throw new RuntimeException(e); } return null; };
		shot.apply("normal.png", 400);
		// clicar num toggle liga o valor e salva
		{ Layout l0 = layoutOf(menu); Box s0 = box(l0.sections.get(0), W, H); content.mouseClick(new MouseEvent(s0.x + 30, s0.y + 30, 0)); } menu.refreshIfDirty();
		System.out.println("param2=" + engine.getGestureValue(2));
		// botao Editar menu
		Field ed = KMenu.class.getDeclaredField("editing"); ed.setAccessible(true); ed.set(menu, true); menu.build(clear(content), model, btns);
		shot.apply("edit.png", 400);
		// arrastar a primeira animacao da lista 1 para a lista 2, e depois a lista 1 inteira
		Field lf = KMenu.class.getDeclaredField("layout"); lf.setAccessible(true); Layout l = (Layout) lf.get(menu);
		Box a = box(l.sections.get(0), W, H), b = box(l.sections.get(1), W, H);
		System.out.println("antes " + l.sections.get(0).items + " | " + l.sections.get(1).items);
		drag(content, a.x + 20, a.y + 42, b.x + 30, b.y + 42); menu.refreshIfDirty(); shot.apply("edit2.png", 0);
		System.out.println("depois " + l.sections.get(0).items + " | " + l.sections.get(1).items);
		drag(content, a.x + 40, a.y + 5, a.x - 60, a.y + 105); menu.refreshIfDirty(); shot.apply("edit3.png", 0);
		System.out.println("lista1 pos " + l.sections.get(0).x * W + "," + l.sections.get(0).y * H);
		// esconder com botao direito
		a = box(l.sections.get(0), W, H); content.mouseClick(new MouseEvent(a.x + 20, a.y + 42, 1)); menu.refreshIfDirty(); shot.apply("edit4.png", 0);
		System.out.println("escondidas " + l.hidden);
		// concluir salva e volta
		{ int cx = 0; for (int x = 0; x < W && (Boolean) ed.get(menu); x += 4) { content.mouseClick(new MouseEvent(x, 20, 0)); cx = x; } System.out.println("concluir em x=" + cx + " restaurou cores=" + (colors.button_fill == 0xff888888)); } menu.refreshIfDirty(); shot.apply("final.png", a.x + 20);
		for (String th : new String[] {"#3FBF7F", "#E5484D", "#E0A52E"}) {
			Layout l2 = layoutOf(menu); l2.theme = th; l2.icon = th.equals("#3FBF7F") ? "lua" : th.equals("#E5484D") ? "cristal" : "lobo"; l2.title = "Meu Menu";
			Method ts = Class.forName("com.kronalis.cpmmenu.Theme").getDeclaredMethod("set", String.class); ts.setAccessible(true); ts.invoke(null, th); l2.save();
			Field lf2 = KMenu.class.getDeclaredField("layout"); lf2.setAccessible(true); lf2.set(menu, null);
			menu.build(clear(content), model, btns); shot.apply("tema" + th.substring(1) + ".png", -50);
		}
		models(gui, gg, img, colors);
		System.out.println("salvo: " + java.nio.file.Files.size(Layout.dir.resolve("kronalis-cpm-menu.json")) + " editing=" + ed.get(menu));
	}
	static class Fake extends Panel { Fake(IGui g, Box b) { super(g); setBounds(b); } }
	static void models(IGui gui, GestureGui gg, BufferedImage img, UIColors colors) throws Exception {
		KModels.Parts p = new KModels.Parts();
		Vec2i[] listSize = new Vec2i[1];
		Panel list = new Fake(gui, new Box(20, 40, W / 2 - 30, H - 50));
		int d = Math.min(W / 2 - 40, H - 100);
		Panel prev = new Fake(gui, new Box(W / 2 + 10, H / 2 - d / 2, d, d)); prev.setBackgroundColor(0xff333333);
		p.list = list; p.preview = prev;
		p.apply = new Button(gui, "Apply", null).setBounds(new Box(W / 2 + d / 2 - 50, H / 2 + d / 2 + 10, 100, 20));
		p.editor = new Button(gui, "Open Skin Editor", null).setBounds(new Box(0, 0, 100, 20));
		p.resizeList = s -> { listSize[0] = s; list.getElements().clear(); for (int i = 0; i < (s.y - 4) / 44; i++) { Box row = new Box(2, 2 + i * 44, s.x - 4, 40); Button b = new Button(gui, "Modelo " + (i + 1), null); b.setBounds(row); list.addElement(b); } };
		KModels km = new KModels(gg, p, W, H);
		Panel root = new Panel(gui); root.setBounds(new Box(0, 0, W, H));
		root.addElement(list); root.addElement(prev); root.addElement(p.apply); root.addElement(p.editor);
		km.install(root.getElements(), list);
		Runnable draw = () -> { g.setClip(0, 0, W, H); g.setColor(new Color(0x14200f)); g.fillRect(0, 0, W, H); km.beforeDraw(); root.draw(new MouseEvent(0, 0, 0), 0); km.afterDraw(); };
		draw.run(); ImageIO.write(img, "png", new File("models.png"));
		root.mouseClick(new MouseEvent(110, 8, 0)); draw.run(); ImageIO.write(img, "png", new File("models_edit.png"));
		Box a = list.getBounds(); drag(root, a.x + 10, a.y - 8, a.x + 80, a.y + 22); draw.run();
		System.out.println("lista models movida: " + a.x + "," + a.y + " -> " + list.getBounds().x + "," + list.getBounds().y);
		Box b = list.getBounds(); int before = b.w;
		for (int x = b.x + b.w; x > b.x + 20 && list.getBounds().w == before && list.getBounds().h == b.h; x -= 3) { root.mouseClick(new MouseEvent(x, b.y - 8, 0)); root.mouseRelease(new MouseEvent(x, b.y - 8, 0)); draw.run(); }
		System.out.println("lista models tamanho: " + before + "x" + b.h + " -> " + list.getBounds().w + "x" + list.getBounds().h + " cores ok=" + (colors.button_fill == 0xff888888));
	}
	static Layout layoutOf(KMenu m) throws Exception { Field f = KMenu.class.getDeclaredField("layout"); f.setAccessible(true); return (Layout) f.get(m); }
	static Panel clear(Panel p) { p.getElements().clear(); return p; }
	static void drag(Panel p, int x0, int y0, int x1, int y1) { p.mouseClick(new MouseEvent(x0, y0, 0)); p.mouseDrag(new MouseEvent(x1, y1, 0)); p.mouseRelease(new MouseEvent(x1, y1, 0)); }
	static Box box(Layout.Section s, int w, int h) { return new Box(Math.round(s.x * w), Math.round(s.y * h), 0, 0); }
}
