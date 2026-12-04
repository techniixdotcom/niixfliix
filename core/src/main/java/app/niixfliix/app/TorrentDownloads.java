package app.niixfliix.app;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import app.niixfliix.download.Downloads;
import app.niixfliix.torrent.Magnet;
import app.niixfliix.util.Logs;

/**
 * Torrent downloads to keep: each one's data goes to a folder of its own under {@code root} while it comes
 * in (so pausing and going on later keeps what's done), and is copied to the downloads folder when it's all
 * there, after which the folder goes.
 */
final class TorrentDownloads implements Downloads.Torrents {

	private static final String TAG = "TorrentDownloads";

	private final Core core;
	private final File root;
	private final Set<String> fetching = ConcurrentHashMap.newKeySet();
	private final Set<String> discardWhenDone = ConcurrentHashMap.newKeySet();

	TorrentDownloads(@NonNull Core core, @NonNull File root) {
		this.core = core;
		this.root = root;
	}

	@WorkerThread
	@Nullable
	@Override
	public File fetch(@NonNull String id, @NonNull String magnet, @Nullable Integer fileIdx,
			@NonNull Progress progress) throws IOException {
		Magnet parsed = Magnet.parse(magnet);
		if (parsed == null) {
			throw new IOException("Not a magnet link");
		}
		fetching.add(id);
		try {
			return core.torrentEngine().downloadFile(parsed, fileIdx, folder(id), progress::update);
		} finally {
			fetching.remove(id);
			if (discardWhenDone.remove(id)) {
				delete(folder(id));
			}
		}
	}

	@Override
	public void discard(@NonNull String id) {
		if (fetching.contains(id)) {
			discardWhenDone.add(id);
			return;
		}
		core.io.execute(() -> delete(folder(id)));
	}

	/** Deletes folders of downloads that are no longer listed, left by a crash or an older version. */
	void cleanUp(@NonNull Set<String> listed) {
		File[] dirs = root.listFiles();
		if (dirs == null) {
			return;
		}
		for (File dir : dirs) {
			if (!listed.contains(dir.getName()) && !fetching.contains(dir.getName())) {
				delete(dir);
			}
		}
	}

	@NonNull
	private File folder(@NonNull String id) {
		if (!id.matches("[0-9a-fA-F-]{1,64}")) {
			throw new IllegalArgumentException("Bad download id");
		}
		return new File(root, id);
	}

	private static void delete(File f) {
		File[] children = Files.isSymbolicLink(f.toPath()) ? null : f.listFiles();
		if (children != null) {
			for (File c : children) {
				delete(c);
			}
		}
		if (!f.delete() && f.exists()) {
			Logs.w(TAG, "Could not delete " + f.getName(), null);
		}
	}
}
