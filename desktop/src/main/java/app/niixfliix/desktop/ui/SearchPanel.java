package app.niixfliix.desktop.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import app.niixfliix.addon.MetaFinder;
import app.niixfliix.addon.Translations;
import app.niixfliix.addon.model.Catalog;
import app.niixfliix.addon.model.InstalledAddon;
import app.niixfliix.addon.model.Meta;
import app.niixfliix.app.Constant;
import app.niixfliix.desktop.DesktopGraph;
import app.niixfliix.desktop.gtk.Box;
import app.niixfliix.desktop.gtk.Button;
import app.niixfliix.desktop.gtk.Entry;
import app.niixfliix.desktop.gtk.Label;
import app.niixfliix.desktop.gtk.Layers;
import app.niixfliix.desktop.gtk.Widget;
import app.niixfliix.desktop.i18n.I18n;
import app.niixfliix.ui.common.CatalogSource;
import app.niixfliix.ui.common.PosterItem;
import app.niixfliix.ui.common.SearchOrder;

/**
 * Search, at the top of Discover. While the field has text, its results take the place of the browsing
 * below it: a tab per type (Movies, Series, and any other type that was found) over a grid of posters. An
 * empty field is plain Discover again. {@link Listener#onSearchShown} says which of the two shows.
 */
public final class SearchPanel implements PosterCard.Listener {

	public interface Listener {
		/** {@code shown}: the search results are in place of the browsing. */
		void onSearchShown(boolean shown);
	}

	public static final int FIELD_WIDTH = 720;
	private static final String[] ALWAYS = {Meta.TYPE_MOVIE, Meta.TYPE_SERIES};

	private final DesktopGraph graph = DesktopGraph.get();
	private final Listener listener;
	private final Entry input = Entry.search(I18n.t("search_hint"), Constant.SEARCH_DEBOUNCE_MS);
	private final Box types = Box.row(8);
	private final List<Button> typeButtons = new ArrayList<>();
	private final List<String> typeKeys = new ArrayList<>();
	private final PosterGrid grid = new PosterGrid(this);
	private final Label status = Label.wrapping(null, "empty-text");
	private final Box area = Box.column(0);
	/** What this search found so far, per type. */
	private final Map<String, List<PosterItem>> found = new HashMap<>();
	private final Set<String> foundIds = new HashSet<>();
	/** Ids found, of any type, so a title found by its name in the app's language isn't looked up again. */
	private final Set<String> anyIds = new HashSet<>();
	/** What shows: the last search's results stay until this one finds something. */
	private Map<String, List<PosterItem>> shown = new LinkedHashMap<>();
	/** Which search {@link #shown} is from. */
	private int shownGeneration = -1;
	@Nullable private String type;
	/** The type tab was picked by hand, so new results don't move to another. */
	private boolean typePicked;
	private boolean showing;
	private boolean settingTabs;
	/** Read by the look-ups too: one for an older search doesn't start. */
	private volatile int generation;
	private int pending;
	private String searched = "";

	public SearchPanel(@NonNull Listener listener) {
		this.listener = listener;
		input.addClass("search-field");
		input.size(FIELD_WIDTH, -1).halign(Widget.ALIGN_START);
		input.onSearch(() -> {
			if (query().isEmpty()) {
				backToBrowsing();
			} else if (!query().equals(searched)) {
				search();
			}
		});
		input.onActivate(this::search);
		input.onStopSearch(() -> {
			if (showing) {
				close();
			}
		});
		types.halign(Widget.ALIGN_START);
		types.margins(0, 24, 8, 24);
		status.center();
		status.halign(Widget.ALIGN_CENTER).valign(Widget.ALIGN_CENTER).margin(32);
		status.canTarget(false);
		status.visible(false);
		Layers center = Layers.overlay(grid.view(), status);
		center.vexpand(true);
		area.add(types, center);
		area.vexpand(true);
		area.visible(false);
	}

	/** The search field, for above the browsing. */
	@NonNull
	public Widget field() {
		return input;
	}

	/** The type tabs and the results grid, for in place of the browsing. */
	@NonNull
	public Widget area() {
		return area;
	}

	/** Whether the search results show, in place of the browsing. */
	public boolean isShown() {
		return showing;
	}

	public void focus() {
		input.grabFocus();
	}

	public void searchFor(@NonNull String text) {
		input.text(text);
		search();
	}

	/** Back to browsing: empties the field. */
	public void close() {
		input.text("");
		backToBrowsing();
	}

	public void onShown() {
		grid.refresh();
		grid.onShown();
	}

	@NonNull
	private String query() {
		return input.text().trim();
	}

	private void backToBrowsing() {
		generation++;
		searched = "";
		shown = new LinkedHashMap<>();
		shownGeneration = -1;
		found.clear();
		foundIds.clear();
		anyIds.clear();
		type = null;
		typePicked = false;
		grid.show(new ArrayList<>());
		status.visible(false);
		setShown(false);
	}

	private void setShown(boolean show) {
		area.visible(show);
		if (show != showing) {
			showing = show;
			listener.onSearchShown(show);
		}
	}

	private void search() {
		String q = query();
		if (q.isEmpty()) {
			return;
		}
		int requestGeneration = ++generation;
		searched = q;
		found.clear();
		foundIds.clear();
		anyIds.clear();
		setShown(true);
		grid.onShown();
		pending = 0;
		for (InstalledAddon addon : graph.addons.active()) {
			if (addon.manifest == null) {
				continue;
			}
			for (Catalog catalog : addon.manifest.validCatalogs()) {
				if (catalog.worksForSearch()) {
					pending++;
					searchCatalog(addon, catalog, q, requestGeneration);
				}
			}
		}
		if (pending > 0 && graph.translations.language() != null) {
			pending++;
			searchLocalTitles(q, requestGeneration);
		}
		if (pending == 0) {
			showNothing(I18n.t("search_no_sources"));
		} else if (shown.isEmpty()) {
			showTabs();
			setStatus(I18n.t("search_searching"));
		}
	}

	private void searchLocalTitles(String q, int requestGeneration) {
		graph.searchIo.execute(() -> {
			if (requestGeneration != generation) {
				return;
			}
			List<Translations.Found> titles = graph.translations.search(q);
			graph.main.post(() -> onLocalTitles(requestGeneration, titles));
		});
	}

	private void onLocalTitles(int requestGeneration, List<Translations.Found> titles) {
		if (requestGeneration != generation) {
			return;
		}
		for (Translations.Found title : titles) {
			if (anyIds.contains(title.imdbId)) {
				continue;
			}
			pending++;
			graph.searchIo.execute(() -> {
				if (requestGeneration != generation) {
					return;
				}
				Meta meta = findMeta(title);
				List<Meta> result = meta != null ? Collections.singletonList(meta) : Collections.emptyList();
				graph.main.post(() -> onResults(requestGeneration, result));
			});
		}
		onResults(requestGeneration, Collections.emptyList());
	}

	@Nullable
	private Meta findMeta(Translations.Found title) {
		String other = Meta.TYPE_SERIES.equals(title.type) ? Meta.TYPE_MOVIE : Meta.TYPE_SERIES;
		for (String t : new String[] {title.type, other}) {
			Meta meta = MetaFinder.find(graph.addons, graph.addonClient, t, title.imdbId);
			if (meta != null) {
				if (meta.id == null) {
					meta.id = title.imdbId;
				}
				if (meta.type == null) {
					meta.type = t;
				}
				return meta;
			}
		}
		return null;
	}

	private void searchCatalog(InstalledAddon addon, Catalog catalog, String q, int requestGeneration) {
		graph.searchIo.execute(() -> {
			if (requestGeneration != generation) {
				return;
			}
			List<Meta> metas = CatalogSource.fetch(graph.addonClient, addon, catalog,
					Collections.singletonMap(Catalog.EXTRA_SEARCH, q));
			List<Meta> result = metas != null ? metas : Collections.emptyList();
			graph.main.post(() -> onResults(requestGeneration, result));
		});
	}

	private void onResults(int requestGeneration, List<Meta> metas) {
		if (requestGeneration != generation) {
			return;
		}
		pending--;
		boolean added = false;
		for (Meta m : metas) {
			if (m.id == null || m.type == null || m.type.isEmpty() || !foundIds.add(m.type + "|" + m.id)) {
				continue;
			}
			anyIds.add(m.id);
			found.computeIfAbsent(m.type, t -> new ArrayList<>()).add(PosterItem.of(m));
			added = true;
		}
		if (added) {
			String q = query();
			Function<PosterItem, String> translated = item -> graph.translations.name(item.id);
			Map<String, List<PosterItem>> sorted = new LinkedHashMap<>();
			for (Map.Entry<String, List<PosterItem>> e : found.entrySet()) {
				List<PosterItem> list = new ArrayList<>(e.getValue());
				SearchOrder.sort(list, q, translated);
				sorted.put(e.getKey(), list);
			}
			boolean newSearch = shownGeneration != requestGeneration;
			shown = sorted;
			shownGeneration = requestGeneration;
			if (!typePicked) {
				type = bestType(sorted, q, translated);
			}
			showTabs();
			showType(newSearch);
		} else if (pending <= 0 && found.isEmpty()) {
			showNothing(I18n.t("search_no_results"));
		} else if (pending <= 0 && shownGeneration == requestGeneration) {
			showType(false);
		}
	}

	/** The type with the title searched for: the one whose best match is best, Movies before Series on a tie. */
	@NonNull
	private static String bestType(Map<String, List<PosterItem>> byType, String q,
			Function<PosterItem, String> translated) {
		String best = null;
		int bestMatch = Integer.MAX_VALUE;
		for (String t : tabTypes(byType)) {
			List<PosterItem> list = byType.get(t);
			if (list == null || list.isEmpty()) {
				continue;
			}
			int match = SearchOrder.best(list, q, translated);
			if (match < bestMatch) {
				bestMatch = match;
				best = t;
			}
		}
		return best != null ? best : Meta.TYPE_MOVIE;
	}

	/** Movies and Series always, then any other type found. */
	@NonNull
	private static List<String> tabTypes(Map<String, List<PosterItem>> byType) {
		List<String> out = new ArrayList<>();
		Collections.addAll(out, ALWAYS);
		for (String t : byType.keySet()) {
			if (!out.contains(t)) {
				out.add(t);
			}
		}
		return out;
	}

	private void showTabs() {
		List<String> wanted = tabTypes(shown);
		if (type == null || !wanted.contains(type)) {
			type = Meta.TYPE_MOVIE;
		}
		settingTabs = true;
		if (!wanted.equals(typeKeys)) {
			types.clear();
			typeButtons.clear();
			typeKeys.clear();
			for (String t : wanted) {
				Button chip = Button.toggle(Fmt.typeLabel(t), "chip");
				if (!typeButtons.isEmpty()) {
					chip.group(typeButtons.get(0));
				}
				chip.onToggled(() -> {
					if (!settingTabs && chip.isActive() && !t.equals(type)) {
						type = t;
						typePicked = true;
						showType(true);
					}
				});
				typeButtons.add(chip);
				typeKeys.add(t);
				types.add(chip);
			}
		}
		for (int i = 0; i < typeKeys.size(); i++) {
			if (typeKeys.get(i).equals(type) && !typeButtons.get(i).isActive()) {
				typeButtons.get(i).active(true);
			}
		}
		settingTabs = false;
	}

	private void showType(boolean toTop) {
		List<PosterItem> list = type != null ? shown.get(type) : null;
		grid.show(list != null ? list : new ArrayList<>());
		if (toTop) {
			grid.scrollToTop();
		}
		if (list != null && !list.isEmpty()) {
			status.visible(false);
		} else if (pending > 0) {
			setStatus(I18n.t("search_searching"));
		} else {
			setStatus(I18n.t("search_no_results"));
		}
	}

	private void showNothing(String text) {
		shown = new LinkedHashMap<>();
		shownGeneration = generation;
		grid.show(new ArrayList<>());
		showTabs();
		setStatus(text);
	}

	private void setStatus(String text) {
		status.text(text);
		status.visible(true);
	}

	@Override
	public void onPosterClick(@NonNull PosterItem item) {
		MainWindow.get().openDetails(item);
	}

	@Override
	public void onPosterMenu(@NonNull PosterItem item, @NonNull Widget card, double x, double y) {
		PosterMenu.show(card, x, y, item, null, null, grid::refresh);
	}
}
