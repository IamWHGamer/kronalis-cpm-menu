package com.kronalis.cpmmenu;

import java.util.function.BiPredicate;

import com.tom.cpl.gui.IGui;

/**
 * Diminui a escala de GUI so enquanto uma tela do CPM esta aberta, para tudo encolher junto
 * com a janela. O proprio CPM devolve a escala do jogador quando a tela fecha.
 */
final class Scaler {
	private static final int NONE = Integer.MIN_VALUE;
	private Integer player;      // a escala que o jogador escolheu (0 = automatica)
	private int pending = NONE;

	private static int effective(int option, int max) {
		return option <= 0 ? max : Math.min(option, max);
	}

	/** w/h = tamanho atual da tela em pixels de GUI; fits = o menu normal cabe neste tamanho? */
	void plan(IGui gui, int w, int h, BiPredicate<Integer, Integer> fits) {
		int current = gui.getScale();
		if (player == null) player = current;
		int max = Math.max(1, gui.getMaxScale() - 1);
		int now = effective(current, max), wanted = effective(player, max);
		int target = wanted;
		for (int s = wanted; s >= 1; s--) {
			if (fits.test(w * now / s, h * now / s)) {
				target = s;
				break;
			}
		}
		if (target == now) pending = NONE;
		else pending = target == wanted ? player : target;
	}

	/** Chamado no tick do jogo: trocar a escala no meio do desenho nao e seguro. */
	void apply(IGui gui) {
		if (pending == NONE) return;
		int value = pending;
		pending = NONE;
		gui.setScale(value);
	}
}
