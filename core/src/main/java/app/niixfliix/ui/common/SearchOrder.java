package app.niixfliix.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Pattern;

import app.niixfliix.addon.ReleaseOrder;

/**
 * The order of search results: the title that is exactly what was typed first, then titles that start
 * with it, then titles with every word typed, then the rest; newest first within each of those. Case,
 * accents and punctuation don't count ("jurassic park" is "Jurassic Park", "Amélie" is "amelie").
 */
public final class SearchOrder {

	@VisibleForTesting
	static final int EXACT = 0;
	@VisibleForTesting
	static final int STARTS = 1;
	@VisibleForTesting
	static final int ALL_WORDS = 2;
	@VisibleForTesting
	static final int OTHER = 3;

	private static final Pattern MARKS = Pattern.compile("\\p{M}+");
	private static final Pattern NOT_WORD = Pattern.compile("[^\\p{L}\\p{N}]+");
	private static final String[] ARTICLES = {"the ", "a ", "an "};

	private SearchOrder() {
	}

	/** How well {@code title} matches {@code query}: {@link #EXACT} is best. */
	@VisibleForTesting
	static int match(@NonNull String query, @Nullable String title) {
		String q = normalize(query);
		String t = normalize(title);
		if (q.isEmpty() || t.isEmpty()) {
			return OTHER;
		}
		if (t.equals(q) || withoutArticle(t).equals(withoutArticle(q))) {
			return EXACT;
		}
		if (startsWithWords(t, q) || startsWithWords(withoutArticle(t), withoutArticle(q))) {
			return STARTS;
		}
		String padded = " " + t + " ";
		for (String word : q.split(" ")) {
			if (!padded.contains(" " + word + " ")) {
				return OTHER;
			}
		}
		return ALL_WORDS;
	}

	/** The better match of a title's own name and its name in the app's language. */
	public static int match(@NonNull String query, @Nullable String name, @Nullable String translated) {
		return Math.min(match(query, name), match(query, translated));
	}

	/**
	 * Sorts {@code items} for {@code query}; {@code translated} gives a title's name in the app's language,
	 * or null.
	 */
	public static void sort(@NonNull List<PosterItem> items, @NonNull String query,
			@NonNull Function<PosterItem, String> translated) {
		Comparator<PosterItem> byMatch = Comparator.comparingInt(p -> match(query, p.name, translated.apply(p)));
		items.sort(byMatch.thenComparing(ReleaseOrder.newestFirst(p -> p.released)));
	}

	/** The best match in {@code items}, for putting the row with the title searched for first. */
	public static int best(@NonNull List<PosterItem> items, @NonNull String query,
			@NonNull Function<PosterItem, String> translated) {
		int best = OTHER;
		for (PosterItem p : items) {
			best = Math.min(best, match(query, p.name, translated.apply(p)));
		}
		return best;
	}

	private static boolean startsWithWords(String title, String query) {
		return title.startsWith(query) && (title.length() == query.length() || title.charAt(query.length()) == ' ');
	}

	@NonNull
	private static String withoutArticle(@NonNull String text) {
		for (String article : ARTICLES) {
			if (text.startsWith(article) && text.length() > article.length()) {
				return text.substring(article.length());
			}
		}
		return text;
	}

	@NonNull
	@VisibleForTesting
	static String normalize(@Nullable String text) {
		if (text == null) {
			return "";
		}
		String plain = MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("");
		return NOT_WORD.matcher(plain.toLowerCase(Locale.ROOT)).replaceAll(" ").trim();
	}
}
