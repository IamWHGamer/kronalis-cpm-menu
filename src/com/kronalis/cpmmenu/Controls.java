package com.kronalis.cpmmenu;

import com.tom.cpl.gui.IGui;
import com.tom.cpl.gui.MouseEvent;
import com.tom.cpl.gui.elements.Button;
import com.tom.cpl.gui.elements.Checkbox;
import com.tom.cpl.gui.elements.Tooltip;

/** Botao e chave no estilo Kronalis, com o mesmo comportamento dos do CPM. */
final class Controls {
	static class KButton extends Button {
		private Tooltip tip;

		KButton(IGui gui, String name, Runnable action) {
			super(gui, name, action);
		}

		@Override
		public void setTooltip(Tooltip t) {
			tip = t;
		}

		@Override
		public void draw(MouseEvent event, float partialTicks) {
			boolean hot = enabled && event.isHovered(bounds);
			if (tip != null && event.isHovered(bounds)) tip.set();
			Theme.box(gui, bounds.x, bounds.y, bounds.w, bounds.h, 4, hot ? Theme.SEL : enabled ? Theme.PANEL : Theme.DISABLED, hot ? Theme.BRIGHT : Theme.EDGE);
			String s = Theme.cut(gui, name, bounds.w - 6);
			gui.drawText(bounds.x + bounds.w / 2 - gui.textWidth(s) / 2, bounds.y + bounds.h / 2 - 4, s,
					!enabled ? 0xFF7D768F : hot ? 0xFFFFFFFF : Theme.TEXT);
		}
	}

	static class KSwitch extends Checkbox {
		KSwitch(IGui gui, String name) {
			super(gui, name);
		}

		@Override
		public void draw(MouseEvent event, float partialTicks) {
			boolean hot = event.isHovered(bounds);
			Theme.box(gui, bounds.x, bounds.y, bounds.w, bounds.h, 4, hot ? Theme.HOVER : Theme.PANEL, hot ? Theme.BRIGHT : Theme.EDGE);
			Theme.toggle(gui, bounds.x + bounds.w - 22, bounds.y + bounds.h / 2 - 5, isSelected());
			gui.drawText(bounds.x + 5, bounds.y + bounds.h / 2 - 4, Theme.cut(gui, getText(), bounds.w - 29), Theme.TEXT);
		}
	}
}
