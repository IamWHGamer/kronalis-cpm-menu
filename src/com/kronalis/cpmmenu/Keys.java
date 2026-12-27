package com.kronalis.cpmmenu;

import java.util.ArrayList;
import java.util.List;

import com.tom.cpl.gui.IKeybind;
import com.tom.cpm.shared.MinecraftClientAccess;

/** As teclas mudaram de lugar entre o CPM 0.6.27 e o 0.6.28; isto funciona nos dois. */
final class Keys {
	static List<IKeybind> all() {
		List<IKeybind> out = new ArrayList<>();
		try {
			Object mc = MinecraftClientAccess.get();
			Object list = MinecraftClientAccess.class.getMethod("getKeybinds").invoke(mc);
			for (Object o : (List<?>) list) out.add((IKeybind) o);
			return out;
		} catch (NoSuchMethodException newer) {
			try {
				Class<?> kb = Class.forName("com.tom.cpm.shared.KeyBindings", true, MinecraftClientAccess.class.getClassLoader());
				IKeybind render = (IKeybind) kb.getField("renderToggleBinding").get(null);
				if (render != null) out.add(render);
				for (IKeybind k : (IKeybind[]) kb.getField("quickAccess").get(null)) if (k != null) out.add(k);
			} catch (ReflectiveOperationException e) {
				System.err.println("[KronalisCpmMenu] teclas nao encontradas: " + e);
			}
		} catch (ReflectiveOperationException e) {
			System.err.println("[KronalisCpmMenu] teclas nao encontradas: " + e);
		}
		return out;
	}
}
