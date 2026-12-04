package app.niixfliix.ui.common;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import app.niixfliix.addon.model.Meta;

public class SearchOrderTest {

	private static PosterItem movie(String id, String name, int year) {
		Meta m = new Meta();
		m.id = id;
		m.type = Meta.TYPE_MOVIE;
		m.name = name;
		m.releaseInfo = String.valueOf(year);
		return PosterItem.of(m);
	}

	@Test
	public void howTitlesMatch() {
		assertEquals(SearchOrder.EXACT, SearchOrder.match("jurassic park", "Jurassic Park"));
		assertEquals(SearchOrder.EXACT, SearchOrder.match("matrix", "The Matrix"));
		assertEquals(SearchOrder.EXACT, SearchOrder.match("amelie", "Amélie"));
		assertEquals(SearchOrder.STARTS, SearchOrder.match("jurassic park", "Jurassic Park III"));
		assertEquals(SearchOrder.STARTS, SearchOrder.match("jurassic park", "Jurassic Park: The Lost World"));
		assertEquals(SearchOrder.ALL_WORDS, SearchOrder.match("jurassic park", "The Lost World: Jurassic Park"));
		assertEquals(SearchOrder.OTHER, SearchOrder.match("jurassic park", "Jurassic World"));
		assertEquals(SearchOrder.OTHER, SearchOrder.match("jurassic park", "Jurassic Parkour"));
		assertEquals(SearchOrder.OTHER, SearchOrder.match("", "Anything"));
	}

	@Test
	public void theTitleSearchedForComesFirst() {
		List<PosterItem> items = new ArrayList<>(Arrays.asList(
				movie("tt5", "Jurassic World Rebirth", 2025),
				movie("tt4", "Jurassic World", 2015),
				movie("tt3", "Jurassic Park III", 2001),
				movie("tt2", "The Lost World: Jurassic Park", 1997),
				movie("tt1", "Jurassic Park", 1993)));
		SearchOrder.sort(items, "jurassic park", p -> null);
		List<String> ids = new ArrayList<>();
		for (PosterItem p : items) {
			ids.add(p.id);
		}
		assertEquals(Arrays.asList("tt1", "tt3", "tt2", "tt5", "tt4"), ids);
		assertEquals(SearchOrder.EXACT, SearchOrder.best(items, "Jurassic Park", p -> null));
	}

	@Test
	public void theTranslatedNameCountsToo() {
		assertEquals(SearchOrder.EXACT, SearchOrder.match("el padrino", "The Godfather", "El padrino"));
	}
}
