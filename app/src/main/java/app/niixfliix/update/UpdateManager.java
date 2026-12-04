package app.niixfliix.update;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;

import java.util.concurrent.ExecutorService;

import app.niixfliix.BuildConfig;
import app.niixfliix.util.MainQueue;
import okhttp3.OkHttpClient;

/**
 * Looks on GitHub for a newer release. The app never downloads or installs one itself: the user is sent to
 * the release's page to get it, so the app needs no permission to install apps.
 */
public final class UpdateManager {

	public interface CheckCallback {
		@MainThread
		void onResult(@NonNull Releases.CheckResult result);
	}

	private final ExecutorService io;
	private final MainQueue main;
	private final Releases releases;

	public UpdateManager(@NonNull OkHttpClient http, @NonNull ExecutorService io, @NonNull MainQueue main) {
		this.io = io;
		this.main = main;
		releases = new Releases(http, BuildConfig.GITHUB_REPO, BuildConfig.APP_SLUG, BuildConfig.VERSION_NAME, ".apk");
	}

	public void check(@NonNull CheckCallback callback) {
		io.execute(() -> {
			Releases.CheckResult result = releases.check();
			main.post(() -> callback.onResult(result));
		});
	}
}
