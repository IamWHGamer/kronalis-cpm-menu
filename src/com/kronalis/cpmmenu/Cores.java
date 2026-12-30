package com.kronalis.cpmmenu;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.tom.cpl.gui.IGui;

/** Cores dos nomes, guardadas por modelo so neste computador. O modelo nunca e alterado. */
public final class Cores {
	static final int MAX_STOPS = 8;
	private static final Pattern HEX = Pattern.compile("(?<![0-9A-Fa-f])[0-9A-Fa-f]{6}(?![0-9A-Fa-f])");
	private static final Pattern SETUP = Pattern.compile("(?i)(?<![a-z])(setup|finish)(?![a-z])");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public static class Model {
		public String sig;
		public Map<String, String> colors = new LinkedHashMap<>();
	}

	public static class Data {
		public Map<String, Model> models = new LinkedHashMap<>();
	}

	private static Data data;

	/** O modelo que esta aberto agora. */
	private final String key, sig;
	private Model model;

	private Cores(String key, String sig, Model model) {
		this.key = key;
		this.sig = sig;
		this.model = model;
	}

	static boolean setupOuFinish(String name) {
		return SETUP.matcher(name).find();
	}

	/**
	 * Acha as cores pelo id de perfil do CPM; se o modelo foi exportado de novo com outro id
	 * (ou nao tem id), acha pelos nomes das animacoes.
	 */
	static Cores forModel(String profileId, Collection<String> actionIds) {
		if (data == null) data = read();
		String sig = String.join("\n", new TreeSet<>(actionIds));
		String key = profileId != null && !profileId.isEmpty() ? profileId : "sig:" + Integer.toHexString(sig.hashCode());
		Model m = data.models.get(key);
		if (m == null) for (Model o : data.models.values()) if (sig.equals(o.sig)) { m = o; break; }
		return new Cores(key, sig, m);
	}

	int[] get(String id) {
		return model == null ? null : parse(model.colors.get(id));
	}

	void set(String id, int[] stops) {
		own();
		if (stops == null || stops.length == 0) model.colors.remove(id);
		else model.colors.put(id, format(stops));
	}

	void clear() {
		own();
		model.colors.clear();
	}

	/** Na primeira mudanca o modelo ganha a propria copia das cores. */
	private void own() {
		Model mine = data.models.get(key);
		if (mine == null) {
			mine = new Model();
			if (model != null) mine.colors.putAll(model.colors);
			data.models.put(key, mine);
		}
		mine.sig = sig;
		model = mine;
	}

	/** Aceita "#F54927", "F54927" ou varias cores juntas (gradiente), com qualquer separador. */
	static int[] parse(String text) {
		if (text == null) return null;
		List<Integer> l = new ArrayList<>();
		Matcher m = HEX.matcher(text);
		while (m.find() && l.size() < MAX_STOPS) l.add(Integer.parseInt(m.group(), 16));
		if (l.isEmpty()) return null;
		return l.stream().mapToInt(Integer::intValue).toArray();
	}

	static String hex(int c) {
		return String.format("#%06X", c & 0xFFFFFF);
	}

	static String format(int[] stops) {
		StringBuilder b = new StringBuilder();
		for (int c : stops) b.append(b.length() == 0 ? "" : ",").append(hex(c));
		return b.toString();
	}

	static int mix(int a, int b, float t) {
		int r = 0;
		for (int s = 0; s <= 16; s += 8) r |= Math.round(((a >> s) & 255) * (1 - t) + ((b >> s) & 255) * t) << s;
		return r;
	}

	/** Cor no ponto t (0..1) do gradiente. */
	static int at(int[] stops, float t) {
		if (stops.length == 1) return stops[0];
		float p = Math.max(0, Math.min(1, t)) * (stops.length - 1);
		int i = Math.min(stops.length - 2, (int) p);
		return mix(stops[i], stops[i + 1], p - i);
	}

	/** Escreve o texto na cor escolhida; com gradiente, letra por letra. */
	static void paint(IGui g, int x, int y, String s, int[] stops, int fallback) {
		if (stops == null) {
			g.drawText(x, y, s, fallback);
		} else if (stops.length == 1) {
			g.drawText(x, y, s, 0xFF000000 | stops[0]);
		} else {
			int n = s.codePointCount(0, s.length());
			for (int i = 0, k = 0; i < s.length(); k++) {
				int end = i + Character.charCount(s.codePointAt(i));
				g.drawText(x + g.textWidth(s.substring(0, i)), y, s.substring(i, end), 0xFF000000 | at(stops, n < 2 ? 0 : k / (n - 1f)));
				i = end;
			}
		}
	}

	private static Path file() {
		if (Layout.dir == null) Layout.dir = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir();
		return Layout.dir.resolve("kronalis-cpm-menu-cores.json");
	}

	private static Data read() {
		Data d = null;
		try {
			if (Files.exists(file())) {
				try (Reader r = Files.newBufferedReader(file(), StandardCharsets.UTF_8)) {
					d = GSON.fromJson(r, Data.class);
				}
			}
		} catch (Exception e) {
			System.err.println("[KronalisCpmMenu] arquivo de cores invalido: " + e);
			try { Files.copy(file(), file().resolveSibling("kronalis-cpm-menu-cores.quebrado.json"), StandardCopyOption.REPLACE_EXISTING); } catch (Exception ignored) {}
		}
		if (d == null) d = new Data();
		if (d.models == null) d.models = new LinkedHashMap<>();
		d.models.values().removeIf(m -> m == null);
		for (Model m : d.models.values()) if (m.colors == null) m.colors = new LinkedHashMap<>();
		return d;
	}

	static void save() {
		if (data == null) return;
		try {
			Files.createDirectories(file().getParent());
			Path tmp = file().resolveSibling("kronalis-cpm-menu-cores.tmp");
			try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
				GSON.toJson(data, w);
			}
			Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
		} catch (Exception e) {
			System.err.println("[KronalisCpmMenu] nao deu para salvar as cores: " + e);
		}
	}

	/** Esquece o que foi lido (usado nos testes). */
	static void reload() {
		data = null;
	}
}
