package app.niixfliix.ui.search;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import app.niixfliix.R;
import app.niixfliix.addon.MetaFinder;
import app.niixfliix.addon.Translations;
import app.niixfliix.addon.model.Catalog;
import app.niixfliix.addon.model.InstalledAddon;
import app.niixfliix.addon.model.Meta;
import app.niixfliix.app.AppGraph;
import app.niixfliix.app.Constant;
import app.niixfliix.ui.Formats;
import app.niixfliix.ui.Images;
import app.niixfliix.ui.common.CatalogSource;
import app.niixfliix.ui.common.Grids;
import app.niixfliix.ui.common.PosterAdapter;
import app.niixfliix.ui.common.PosterItem;
import app.niixfliix.ui.common.QueueMenu;
import app.niixfliix.ui.common.SearchOrder;
import app.niixfliix.ui.details.DetailsActivity;

/**
 * Search, at the top of Discover. While the field has text, its results take the place of the browsing
 * below it: a tab per type (Movies, Series, and any other type that was found) over a grid of posters. An
 * empty field is plain Discover again. {@link Listener#onSearchShown} says which of the two shows.
 */
public final class SearchPanel implements PosterAdapter.Listener {

	public interface Listener {
		/** {@code shown}: the search results are in place of the browsing. */
		void onSearchShown(boolean shown);
	}

	private static final String[] ALWAYS = {Meta.TYPE_MOVIE, Meta.TYPE_SERIES};

	private final AppGraph graph = AppGraph.get();
	private final Fragment host;
	private final Listener listener;
	private final Runnable searchNow = this::search;
	/** What this search found so far, per type. */
	private final Map<String, List<PosterItem>> found = new HashMap<>();
	private final Set<String> foundIds = new HashSet<>();
	/** Ids found, of any type, so a title found by its name in the app's language isn't looked up again. */
	private final Set<String> anyIds = new HashSet<>();
	/** What shows: the last search's results stay until this one finds something. */
	private Map<String, List<PosterItem>> shown = new LinkedHashMap<>();
	/** Which search {@link #shown} is from. */
	private int shownGeneration = -1;
	private final EditText input;
	private final View area;
	private final ChipGroup types;
	private final RecyclerView results;
	private final TextView status;
	private final PosterAdapter adapter;
	@Nullable private String type;
	/** The type tab was picked by hand, so new results don't move to another. */
	private boolean typePicked;
	private boolean showing;
	private boolean settingTabs;
	/** Read by the look-ups too: one for an older search doesn't start. */
	private volatile int generation;
	private int pending;

	public SearchPanel(@NonNull Fragment host, @NonNull View view, @NonNull Listener listener) {
		this.host = host;
		this.listener = listener;
		input = view.findViewById(R.id.search_input);
		area = view.findViewById(R.id.search_area);
		types = view.findViewById(R.id.search_types);
		results = view.findViewById(R.id.results);
		status = view.findViewById(R.id.status);
		results.setLayoutManager(new GridLayoutManager(view.getContext(), Grids.posterSpan(view.getContext())));
		adapter = new PosterAdapter(true, this);
		results.setAdapter(adapter);
		Images.pauseWhileFlinging(results);
		types.setOnCheckedStateChangeListener((group, ids) -> {
			if (settingTabs || ids.isEmpty()) {
				return;
			}
			Chip chip = group.findViewById(ids.get(0));
			if (chip != null && !chip.getTag().equals(type)) {
				type = (String) chip.getTag();
				typePicked = true;
				showType(true);
			}
		});
		input.addTextChangedListener(new TextWatcher() {
			@Override
			public void beforeTextChanged(CharSequence s, int start, int count, int after) {
			}

			@Override
			public void onTextChanged(CharSequence s, int start, int before, int count) {
			}

			@Override
			public void afterTextChanged(Editable s) {
				graph.main.removeCallbacks(searchNow);
				if (query().isEmpty()) {
					backToBrowsing();
				} else {
					graph.main.postDelayed(searchNow, Constant.SEARCH_DEBOUNCE_MS);
				}
			}
		});
		input.setOnEditorActionListener((v, actionId, event) -> {
			if (actionId == EditorInfo.IME_ACTION_SEARCH) {
				graph.main.removeCallbacks(searchNow);
				search();
				hideKeyboard();
				return true;
			}
			return false;
		});
	}

	/** Stops a search that's still to start; call when the view goes. */
	public void release() {
		graph.main.removeCallbacks(searchNow);
		generation++;
	}

	/** Whether the search results show, in place of the browsing. */
	public boolean isShown() {
		return showing;
	}

	public void searchFor(@NonNull String text) {
		input.setText(text);
		input.setSelection(input.length());
		graph.main.removeCallbacks(searchNow);
		search();
	}

	/** Back to browsing: empties the field and hides the keyboard. */
	public void close() {
		input.clearFocus();
		hideKeyboard();
		input.setText(null);
		backToBrowsing();
	}

	public void refreshWatched() {
		adapter.refreshWatched();
	}

	@NonNull
	private String query() {
		return input.getText() != null ? input.getText().toString().trim() : "";
	}

	private void backToBrowsing() {
		graph.main.removeCallbacks(searchNow);
		generation++;
		shown = new LinkedHashMap<>();
		found.clear();
		foundIds.clear();
		anyIds.clear();
		type = null;
		typePicked = false;
		adapter.replace(new ArrayList<>());
		status.setVisibility(View.GONE);
		setShown(false);
	}

	private void setShown(boolean show) {
		area.setVisibility(show ? View.VISIBLE : View.GONE);
		if (show != showing) {
			showing = show;
			listener.onSearchShown(show);
		}
	}

	private void hideKeyboard() {
		if (host.getActivity() != null) {
			WindowCompat.getInsetsController(host.requireActivity().getWindow(), input)
					.hide(WindowInsetsCompat.Type.ime());
		}
	}

	private void search() {
		String q = query();
		if (q.isEmpty() || host.getView() == null) {
			return;
		}
		int requestGeneration = ++generation;
		found.clear();
		foundIds.clear();
		anyIds.clear();
		setShown(true);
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
			showNothing(R.string.search_no_sources);
		} else if (shown.isEmpty()) {
			showTabs();
			setStatus(R.string.search_searching);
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
		if (host.getView() == null || requestGeneration != generation) {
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
		if (host.getView() == null || requestGeneration != generation) {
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
			showNothing(R.string.search_no_results);
		} else if (pending <= 0 && shownGeneration == requestGeneration) {
			showType(false);
		}
	}

	/** The type with the title searched for: the one whose best match is best, Movies before Series on a tie. */
	@Nullable
	private String bestType(Map<String, List<PosterItem>> byType, String q, Function<PosterItem, String> translated) {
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
		boolean same = types.getChildCount() == wanted.size();
		for (int i = 0; same && i < wanted.size(); i++) {
			same = wanted.get(i).equals(types.getChildAt(i).getTag());
		}
		if (!same) {
			types.removeAllViews();
			for (String t : wanted) {
				Chip chip = (Chip) host.getLayoutInflater().inflate(R.layout.item_filter_chip, types, false);
				chip.setId(View.generateViewId());
				chip.setText(Formats.typeLabel(host.requireContext(), t));
				chip.setTag(t);
				types.addView(chip);
			}
		}
		for (int i = 0; i < types.getChildCount(); i++) {
			Chip chip = (Chip) types.getChildAt(i);
			if (type.equals(chip.getTag()) && !chip.isChecked()) {
				chip.setChecked(true);
			}
		}
		settingTabs = false;
	}

	private void showType(boolean toTop) {
		List<PosterItem> list = type != null ? shown.get(type) : null;
		adapter.replace(list != null ? list : new ArrayList<>());
		if (toTop) {
			results.scrollToPosition(0);
		}
		if (list != null && !list.isEmpty()) {
			status.setVisibility(View.GONE);
		} else if (pending > 0) {
			setStatus(R.string.search_searching);
		} else {
			setStatus(R.string.search_no_results);
		}
	}

	private void showNothing(int text) {
		shown = new LinkedHashMap<>();
		shownGeneration = generation;
		adapter.replace(new ArrayList<>());
		showTabs();
		setStatus(text);
	}

	private void setStatus(int text) {
		status.setText(text);
		status.setVisibility(View.VISIBLE);
	}

	@Override
	public void onPosterClick(@NonNull PosterItem item) {
		DetailsActivity.start(host.requireContext(), item);
	}

	@Override
	public boolean onPosterLongClick(@NonNull PosterItem item) {
		QueueMenu.show(host.requireContext(), item, null, null, () -> {
			if (host.getView() != null) {
				adapter.refreshWatched();
			}
		});
		return true;
	}
}
