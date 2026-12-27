package com.kronalis.cpmmenu;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

/** Tudo que o jogador personaliza. Posicoes em fracao da tela (0..1). */
public class Layout {
	public boolean enabled = true;
	public String title = "Kronalis Menu", theme = "#9165F5", icon = "lobo";
	public Models models_screen = new Models();
	public List<Section> sections = new ArrayList<>();
	public Set<String> hidden = new LinkedHashSet<>();
	public Pos preview, tools, side, models, bindings;
	public boolean showPreview = true;
	public int previewW = 120, previewH = 170;

	/** Tela "Models". Posicao nula = onde o CPM colocaria. */
	public static class Models {
		public boolean enabled = true;
		public Pos list, preview, apply, editor;
		public int listW, listH, previewSize;
	}

	public static class Pos {
		public float x, y;
		public Pos() {}
		public Pos(float x, float y) { this.x = x; this.y = y; }
	}

	public static class Section extends Pos {
		public String title = "Lista";
		public String auto;          // "normal", "prop" ou null: recebe sozinha as animacoes novas
		public int cols = 2, rows = 8, width = 110;
		public List<String> items = new ArrayList<>();
	}

	public static Path dir;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private static Path file() {
		if (dir == null) dir = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir();
		return dir.resolve("kronalis-cpm-menu.json");
	}

	/** Le o arquivo de novo (a outra tela pode ter mudado o tema); se nao der, fica com o que ja tinha. */
	public static Layout load(int w, int h, Layout old) {
		Layout l = read();
		if (l == null) l = old != null ? old : new Layout();
		l.fill(w, h);
		return l;
	}

	public static Layout load(int w, int h) {
		return load(w, h, null);
	}

	static Layout read() {
		Layout l = null;
		try {
			if (Files.exists(file())) {
				try (Reader r = Files.newBufferedReader(file(), StandardCharsets.UTF_8)) {
					l = GSON.fromJson(r, Layout.class);
				}
			}
		} catch (Exception e) {
			System.err.println("[KronalisCpmMenu] layout invalido, usando o padrao: " + e);
			try { Files.copy(file(), file().resolveSibling("kronalis-cpm-menu.quebrado.json"), java.nio.file.StandardCopyOption.REPLACE_EXISTING); } catch (Exception ignored) {}
		}
		return l;
	}

	static void delete() {
		try {
			Files.deleteIfExists(file());
		} catch (java.io.IOException ignored) {
		}
	}

	private void fill(int w, int h) {
		if (models_screen == null) models_screen = new Models();
		if (title == null) title = "Kronalis Menu";
		if (theme == null) theme = "#9165F5";
		if (icon == null) icon = "lobo";
		if (sections == null) sections = new ArrayList<>();
		if (hidden == null) hidden = new LinkedHashSet<>();
		if (sections.isEmpty()) {
			// duas listas centradas no espaco que sobra ao lado da previa
			float free = showPreview && w < 760 ? w - previewW - 12 : w;
			float x = Math.max(2, free / 2f - 236);
			sections.add(section("Anima\u00e7\u00f5es", "normal", x / w, 68f / h));
			sections.add(section("Properties", "prop", (x + 240) / w, 68f / h));
		}
		for (Section s : sections) if (s.items == null) s.items = new ArrayList<>();
		if (preview == null) preview = new Pos((w - previewW - 8f) / w, 0.14f);
		if (tools == null) tools = new Pos((w / 2f - 206) / w, 30f / h);
		if (side == null) side = new Pos((w - 174f) / w, (h - 118f) / h);
		if (models == null) models = new Pos(0, (h - 34f) / h);
		if (bindings == null) bindings = new Pos(4f / w, 2f / h);
	}

	public static Section section(String title, String auto, float x, float y) {
		Section s = new Section();
		s.title = title;
		s.auto = auto;
		s.x = Math.max(0, x);
		s.y = y;
		return s;
	}

	public void save() {
		try {
			Files.createDirectories(file().getParent());
			try (Writer wr = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
				GSON.toJson(this, wr);
			}
		} catch (Exception e) {
			System.err.println("[KronalisCpmMenu] nao deu para salvar o layout: " + e);
		}
	}

	/** Coloca cada animacao disponivel em exatamente uma lista (ou nenhuma, se escondida). */
	public List<List<String>> resolve(List<String> available, Set<String> properties) {
		List<List<String>> out = new ArrayList<>();
		Set<String> used = new LinkedHashSet<>(hidden);
		for (Section s : sections) {
			List<String> l = new ArrayList<>();
			for (String id : s.items) if (available.contains(id) && used.add(id)) l.add(id);
			out.add(l);
		}
		for (String id : available) {
			if (used.contains(id)) continue;
			String kind = properties.contains(id) ? "prop" : "normal";
			int target = -1;
			for (int i = 0; i < sections.size(); i++) if (kind.equals(sections.get(i).auto)) { target = i; break; }
			if (target == -1) for (int i = 0; i < sections.size(); i++) if (sections.get(i).auto != null) { target = i; break; }
			if (target == -1 && !sections.isEmpty()) target = 0;
			if (target >= 0) { out.get(target).add(id); used.add(id); }
		}
		return out;
	}

	/** Move uma animacao para a lista dada, antes de "before" (ou no fim). */
	public void move(String id, Section to, String before) {
		if (id.equals(before)) return;
		hidden.remove(id);
		for (Section s : sections) s.items.remove(id);
		if (to == null) { hidden.add(id); return; }
		int i = before == null ? -1 : to.items.indexOf(before);
		if (i < 0) to.items.add(id); else to.items.add(i, id);
	}
}
