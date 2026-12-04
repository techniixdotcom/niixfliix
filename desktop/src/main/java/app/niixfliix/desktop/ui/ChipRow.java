package app.niixfliix.desktop.ui;

import androidx.annotation.NonNull;

import app.niixfliix.desktop.gtk.Box;
import app.niixfliix.desktop.gtk.Controller;
import app.niixfliix.desktop.gtk.Scroller;
import app.niixfliix.desktop.gtk.Widget;

/**
 * Chips on one line that scrolls sideways when they don't fit, like on Android: with the mouse wheel (up
 * and down both move it), a touchpad or dragging the focus along with the keyboard. No scrollbar shows.
 */
public final class ChipRow {

	private static final double WHEEL_STEP = 120;

	private final Box line = Box.row(8);
	private final Scroller scroll = Scroller.sidewaysNoBar(line);

	public ChipRow() {
		line.halign(Widget.ALIGN_START);
		scroll.hexpand(true);
		scroll.addClass("chip-row");
		Controller wheel = Controller.scroll(Controller.SCROLL_VERTICAL | Controller.SCROLL_HORIZONTAL);
		wheel.onScroll((dx, dy) -> {
			Scroller.Adjustment h = scroll.hadjustment();
			double max = Math.max(h.lower(), h.upper() - h.pageSize());
			if (max <= h.lower()) {
				return false;
			}
			boolean wheelNotches = wheel.scrollUnit() == Controller.SCROLL_UNIT_WHEEL;
			double delta = (Math.abs(dx) > Math.abs(dy) ? dx : dy) * (wheelNotches ? WHEEL_STEP : 1);
			h.value(Math.max(h.lower(), Math.min(max, h.value() + delta)));
			return true;
		});
		scroll.addController(wheel);
	}

	@NonNull
	public Widget widget() {
		return scroll;
	}

	public void add(@NonNull Widget chip) {
		line.add(chip);
	}

	public void clear() {
		line.clear();
		scroll.hadjustment().value(0);
	}

	public void visible(boolean visible) {
		scroll.visible(visible);
	}
}
