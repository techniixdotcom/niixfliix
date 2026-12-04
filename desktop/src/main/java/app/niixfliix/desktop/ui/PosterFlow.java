package app.niixfliix.desktop.ui;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;

import app.niixfliix.desktop.gtk.Flow;
import app.niixfliix.desktop.gtk.Widget;
import app.niixfliix.ui.common.PosterItem;

/**
 * Posters in a grid that wraps to the width it's given and is as tall as its lines, for inside a page that
 * scrolls (a title's page). For long lists that scroll on their own, {@link PosterGrid}.
 */
public final class PosterFlow {

	private static final int GAP = 12;

	private final PosterCard.Listener listener;
	private final Flow flow = Flow.create(GAP);
	private final List<PosterCard> cards = new ArrayList<>();
	private List<PosterItem> items = new ArrayList<>();

	public PosterFlow(@NonNull PosterCard.Listener listener) {
		this.listener = listener;
		flow.addClass("poster-flow");
		flow.halign(Widget.ALIGN_FILL);
	}

	@NonNull
	public Widget widget() {
		return flow;
	}

	public void show(@NonNull List<PosterItem> newItems) {
		if (newItems.equals(items) && cards.size() == newItems.size()) {
			refresh();
			return;
		}
		items = new ArrayList<>(newItems);
		if (cards.size() != items.size()) {
			flow.clear();
			cards.clear();
			for (int i = 0; i < items.size(); i++) {
				PosterCard card = new PosterCard(listener);
				cards.add(card);
				flow.add(card.widget());
			}
		}
		refresh();
	}

	/** Shows each poster again, as watched state or the "NEW" mark may have changed. */
	public void refresh() {
		for (int i = 0; i < cards.size() && i < items.size(); i++) {
			cards.get(i).bind(items.get(i));
		}
	}
}
