package com.kronalis.cpmmenu;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.tom.cpl.gui.Frame;
import com.tom.cpl.gui.MouseEvent;
import com.tom.cpl.math.MatrixStack;
import com.tom.cpl.render.VBuffers;
import com.tom.cpm.shared.MinecraftClientAccess;
import com.tom.cpm.shared.animation.AnimationEngine;
import com.tom.cpm.shared.animation.AnimationEngine.AnimationMode;
import com.tom.cpm.shared.animation.AnimationRegistry;
import com.tom.cpm.shared.animation.AnimationState;
import com.tom.cpm.shared.animation.AnimationTrigger;
import com.tom.cpm.shared.animation.CustomPose;
import com.tom.cpm.shared.animation.IAnimation;
import com.tom.cpm.shared.animation.VanillaPose;
import com.tom.cpm.shared.definition.ModelDefinition;
import com.tom.cpm.shared.definition.ModelDefinition.ModelLoadingState;
import com.tom.cpm.shared.gui.ViewportCamera;
import com.tom.cpm.shared.gui.panel.ViewportPanelBase3d;
import com.tom.cpm.shared.parts.anim.menu.AbstractDropdownButtonData;
import com.tom.cpm.shared.parts.anim.menu.AbstractGestureButtonData;
import com.tom.cpm.shared.parts.anim.menu.BoolParameterToggleButtonData;
import com.tom.cpm.shared.parts.anim.menu.CustomPoseGestureButtonData;
import com.tom.cpm.shared.parts.anim.menu.DropdownButtonData;
import com.tom.cpm.shared.parts.anim.menu.LegacyDropdownButtonData;
import com.tom.cpm.shared.parts.anim.menu.ValueParameterButtonData;

/** Boneco ao lado do menu. Toca so a fase principal (sem Setup e sem Finish) e nao muda nada no jogador. */
public class Preview extends ViewportPanelBase3d {
	private final ViewportCamera camera;
	private final ModelDefinition def;
	private AbstractGestureButtonData target;
	/** Opcao da lista que esta sob o mouse; null = a que esta escolhida no momento. */
	private String option;
	private long start = System.currentTimeMillis();

	public Preview(Frame frm, ModelDefinition def, ViewportCamera camera) {
		super(frm);
		this.def = def;
		this.camera = camera;
	}

	public void show(AbstractGestureButtonData d) {
		show(d, null);
	}

	public void show(AbstractGestureButtonData d, String opt) {
		if (d != target || !java.util.Objects.equals(opt, option)) {
			target = d;
			option = opt;
			start = System.currentTimeMillis();
		}
	}

	@Override
	public ViewportCamera getCamera() {
		return camera;
	}

	@Override
	protected ModelDefinition getDefinition() {
		return def;
	}

	@Override
	public void render(MatrixStack stack, VBuffers buf, float partialTicks) {
		if (def.getResolveState() == ModelLoadingState.LOADED) renderModel(stack, buf, partialTicks);
	}

	@Override
	public void draw(MouseEvent event, float partialTicks) {
		super.draw(event, partialTicks);
		String n = target == null ? "Passe o mouse" : target.getName();
		if (target instanceof AbstractDropdownButtonData) {
			String o = shownOption((AbstractDropdownButtonData) target);
			if (!o.isEmpty()) n = o;
		}
		while (n.length() > 1 && gui.textWidth(n) > bounds.w - 6) n = n.substring(0, n.length() - 1);
		gui.drawText(bounds.x + 3, bounds.y + bounds.h - 10, n, Theme.TEXT);
		gui.drawRectangle(bounds.x, bounds.y, bounds.w, bounds.h, Theme.EDGE);
		Theme.corners(gui, bounds.x - 1, bounds.y - 1, bounds.w + 2, bounds.h + 2, Theme.ACCENT);
	}

	private String shownOption(AbstractDropdownButtonData d) {
		if (option != null) return option;
		String now = d.get();
		return now == null ? "" : now;
	}

	@Override
	protected void preRender(MatrixStack stack, VBuffers buf) {
		try {
			animate(System.currentTimeMillis() - start);
		} catch (Exception | LinkageError e) {
			def.resetAnimationPos();
			target = null;
			System.err.println("[KronalisCpmMenu] previa falhou: " + e);
		}
	}

	private void animate(long time) throws ReflectiveOperationException {
		AnimationRegistry reg = def.getAnimations();
		AnimationEngine engine = MinecraftClientAccess.get().getPlayerRenderManager().getAnimationEngine();
		AnimationState state = newState();
		byte[] data = reg.getParams().createSyncParams();
		for (int i = 0; i < data.length; i++) data[i] = engine.getGestureValue(i);
		VanillaPose main = VanillaPose.STANDING;
		CustomPose custom = null;
		if (target instanceof BoolParameterToggleButtonData) {
			BoolParameterToggleButtonData b = (BoolParameterToggleButtonData) target;
			set(data, b.parameter, data.length > b.parameter ? data[b.parameter] | b.mask : 0);
		} else if (target instanceof CustomPoseGestureButtonData) {
			CustomPoseGestureButtonData b = (CustomPoseGestureButtonData) target;
			if (b.isPose()) {
				set(data, 0, b.id);
				custom = reg.getCustomPoses().get(b.getName());
			} else {
				set(data, 1, b.id);
				state.encodedState = b.gid;
			}
		} else if (target instanceof DropdownButtonData) {
			DropdownButtonData b = (DropdownButtonData) target;
			// so a opcao sob o mouse (ou a escolhida), sem ficar trocando
			set(data, b.parameter, Math.max(0, b.opts.indexOf(shownOption(b))));
		} else if (target instanceof LegacyDropdownButtonData) {
			LegacyDropdownButtonData b = (LegacyDropdownButtonData) target;
			String opt = shownOption(b);
			b.parameters.forEach((k, v) -> {
				if (v >= 0) set(data, v, k.equals(opt) ? 1 : 0);
			});
		} else if (target instanceof ValueParameterButtonData) {
			ValueParameterButtonData b = (ValueParameterButtonData) target;
			float k = (time % 4000) / 2000f;
			set(data, b.parameter, (int) ((k > 1 ? 2 - k : k) * b.maxValue));
		}
		state.gestureData = data;

		List<AnimationTrigger> triggers = new ArrayList<>(reg.getPoseAnimations(VanillaPose.GLOBAL));
		triggers.addAll(custom != null ? reg.getPoseAnimations(custom) : reg.getPoseAnimations(main));
		List<Object[]> playing = new ArrayList<>();
		for (AnimationTrigger t : triggers) {
			if (!canPlay(t, state)) continue;
			for (IAnimation a : t.animations) {
				IAnimation main_ = mainStage(a);
				if (main_ != null) playing.add(new Object[] {main_, t});
			}
		}
		playing.sort(Comparator.comparingInt(o -> ((IAnimation) o[0]).getPriority(AnimationMode.GUI)));
		def.resetAnimationPos();
		for (Object[] o : playing) {
			IAnimation a = (IAnimation) o[0];
			play(a, state, ((AnimationTrigger) o[1]).getTime(state, time));
		}
	}

	// O CPM mudou estas três funções na 0.6.26. Por reflexão o menu funciona nas versões antigas e novas.
	private static AnimationState newState() throws ReflectiveOperationException {
		try {
			return AnimationState.class.getConstructor(AnimationMode.class).newInstance(AnimationMode.GUI);
		} catch (NoSuchMethodException old) {
			AnimationState state = AnimationState.class.getConstructor().newInstance();
			state.animationMode = AnimationMode.GUI;
			return state;
		}
	}

	private static boolean canPlay(AnimationTrigger t, AnimationState state) throws ReflectiveOperationException {
		for (Method m : AnimationTrigger.class.getMethods())
			if (m.getName().equals("canPlay") && m.getParameterCount() == 2 && m.getParameterTypes()[0] == AnimationState.class)
				return (Boolean) m.invoke(t, state, AnimationMode.GUI);
		// CPM antigo: canPlay pede um jogador, então a mesma regra é conferida aqui
		String type = t.getClass().getName();
		if (type.endsWith("$LayerTrigger")) {
			int id = (Integer) field(t, "id"), mask = (Integer) field(t, "mask");
			byte v = id < state.gestureData.length ? state.gestureData[id] : 0;
			return (Boolean) field(t, "bitmask") ? (v & mask) == mask : v == mask;
		}
		if (type.endsWith("$GestureTrigger")) {
			int value = (Integer) field(t, "value"), gid = (Integer) field(t, "gid");
			return (state.gestureData.length > 1 && value != 0 && state.gestureData[1] == (byte) value) || (gid != -1 && state.encodedState == gid);
		}
		return true;
	}

	private void play(IAnimation a, AnimationState state, long time) throws ReflectiveOperationException {
		for (Method m : IAnimation.class.getMethods()) {
			if (!m.getName().equals("animate")) continue;
			if (m.getParameterCount() == 4) m.invoke(a, state, time, def, AnimationMode.GUI);
			else m.invoke(a, time, def, AnimationMode.GUI);
			return;
		}
	}

	private static void set(byte[] data, int i, int v) {
		if (i >= 0 && i < data.length) data[i] = (byte) v;
	}

	/** Animacoes com fases vem embrulhadas; devolve so a parte "Animacao" (PLAY). */
	static IAnimation mainStage(IAnimation a) throws ReflectiveOperationException {
		if (!a.getClass().getName().equals("com.tom.cpm.shared.animation.StagedAnimation$Anim")) return a;
		if (!"PLAY".equals(String.valueOf(field(a, "stage")))) return null;
		return mainStage((IAnimation) field(a, "parent"));
	}

	private static Object field(Object o, String name) throws ReflectiveOperationException {
		Field f = o.getClass().getDeclaredField(name);
		f.setAccessible(true);
		return f.get(o);
	}
}
