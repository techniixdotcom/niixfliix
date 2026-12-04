package app.niixfliix.update;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import app.niixfliix.BuildConfig;
import app.niixfliix.R;
import app.niixfliix.app.AppGraph;

public final class UpdatePrompt {

	private static final int MAX_NOTES = 2000;

	private UpdatePrompt() {
	}

	public static void check(@NonNull Activity activity) {
		Toast.makeText(activity, R.string.update_checking, Toast.LENGTH_SHORT).show();
		AppGraph.get().updates().check(result -> {
			if (!alive(activity)) {
				return;
			}
			if (result.release != null) {
				offer(activity, result.release);
			} else if (result.status == Releases.Status.UP_TO_DATE) {
				Toast.makeText(activity, R.string.update_none, Toast.LENGTH_SHORT).show();
			} else {
				new MaterialAlertDialogBuilder(activity)
						.setTitle(R.string.update_check_failed)
						.setMessage(explain(activity, result))
						.setPositiveButton(R.string.action_ok, null)
						.show();
			}
		});
	}

	public static void checkQuietly(@NonNull Activity activity) {
		AppGraph.get().updates().check(result -> {
			if (result.release != null && alive(activity)) {
				offer(activity, result.release);
			}
		});
	}

	private static void offer(Activity activity, Releases.Release release) {
		String notes = release.notes.length() > MAX_NOTES ? release.notes.substring(0, MAX_NOTES) + "…" : release.notes;
		new MaterialAlertDialogBuilder(activity)
				.setTitle(activity.getString(R.string.update_available, release.version))
				.setMessage(notes.isEmpty() ? activity.getString(R.string.update_no_notes) : notes)
				.setPositiveButton(R.string.update_open_github, (d, w) -> openPage(activity, release))
				.setNegativeButton(R.string.update_later, null)
				.show();
	}

	/** The release's page on GitHub, where the APK is downloaded and installed by hand. */
	private static void openPage(Activity activity, Releases.Release release) {
		String page = release.pageUrl != null ? release.pageUrl
				: "https://github.com/" + BuildConfig.GITHUB_REPO + "/releases/latest";
		Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(page))
				.addCategory(Intent.CATEGORY_BROWSABLE);
		try {
			activity.startActivity(view);
		} catch (ActivityNotFoundException e) {
			Toast.makeText(activity, R.string.error_no_app_for_link, Toast.LENGTH_LONG).show();
		}
	}

	@NonNull
	private static String explain(@NonNull Activity activity, @NonNull Releases.CheckResult result) {
		String repo = BuildConfig.GITHUB_REPO;
		String version = result.version != null ? result.version : "";
		switch (result.status) {
			case REPO_NOT_FOUND:
				return activity.getString(R.string.update_repo_not_found, repo);
			case NO_RELEASES:
				return activity.getString(R.string.update_no_releases, repo);
			case NO_FILE:
				return activity.getString(R.string.update_no_apk, version);
			case NO_CHECKSUM:
				return activity.getString(R.string.update_no_checksum, version);
			case RATE_LIMITED:
				return activity.getString(R.string.update_rate_limited);
			case NETWORK:
			default:
				return activity.getString(R.string.update_network);
		}
	}

	private static boolean alive(Activity activity) {
		return !activity.isFinishing() && !activity.isDestroyed();
	}
}
