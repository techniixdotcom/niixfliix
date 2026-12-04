package app.niixfliix.download.model;

import androidx.annotation.Nullable;

import java.util.Map;

/** Where a download comes from: a link, or a torrent (its magnet link and which of its files). */
public final class DownloadSource {

	@Nullable public String url;
	@Nullable public Map<String, String> headers;
	@Nullable public String magnet;
	@Nullable public Integer fileIdx;
}
