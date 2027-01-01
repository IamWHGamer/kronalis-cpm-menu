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
	private boolean off;          // o jogo nao aceitou trocar a escala: fica como esta
	private int waited;
	/** menor escala em que o menu, de verdade, nao coube nesta janela: nao sobe ate ela de novo */
	private int failed = Integer.MAX_VALUE, failedW, failedH;
	private Object failedFor;

	private static int effective(int option, int max) {
		return option <= 0 ? max : Math.min(option, max);
	}

	/** content = o que esta no menu (se mudar, vale tentar de novo); w/h = tamanho atual da tela em pixels de GUI; fits = o menu normal cabe neste tamanho? */
	void plan(IGui gui, int w, int h, Object content, BiPredicate<Integer, Integer> fits) {
		pending = NONE;
		waited = 0;
		if (off) return;
		int current = gui.getScale();
		if (player == null) player = current;
		int max = Math.max(1, gui.getMaxScale() - 1);
		int now = effective(current, max), wanted = effective(player, max);
		int pw = w * now, ph = h * now;
		if (!content.equals(failedFor) || Math.abs(pw - failedW) > 2 * max || Math.abs(ph - failedH) > 2 * max) {
			failed = Integer.MAX_VALUE;
			failedFor = content;
			failedW = pw;
			failedH = ph;
		}
		if (!fits.test(w, h)) failed = Math.min(failed, now);
		int target = wanted;
		for (int s = wanted; s >= 1; s--) {
			if (s < failed && fits.test(w * now / s, h * now / s)) {
				target = s;
				break;
			}
		}
		if (target != now) pending = target == wanted ? player : target;
	}

	/** A escala ainda vai mudar: desenhar agora so piscaria a tela no tamanho errado. */
	boolean waiting() {
		return waited > 0 || pending != NONE;
	}

	/** O menu foi editado: o que nao cabia pode caber agora. */
	void forget() {
		failedFor = null;
	}

	/** Chamado no tick do jogo: trocar a escala no meio do desenho nao e seguro. true = a tela precisa ser montada de novo. */
	boolean apply(IGui gui) {
		// depois da troca a tela e montada de novo (plan zera a espera); se nao for, mostra assim mesmo
		if (waited > 0 && ++waited > 6) {
			waited = 0;
			off = true;
			return true;
		}
		if (pending == NONE) return false;
		int value = pending;
		pending = NONE;
		waited = 1;
		gui.setScale(value);
		return false;
	}
}
