package app.niixfliix.download;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DownloadsTest {

	@Test
	public void aTorrentsFileKeepsItsRealExtension() {
		assertEquals("Show.s1e2.mp4", Downloads.withExtension("Show.s1e2.mkv", "Show.S01E02.1080p.WEB.mp4"));
		assertEquals("Film.mkv", Downloads.withExtension("Film.mkv", "film.2020.MKV"));
		assertEquals("Film.avi", Downloads.withExtension("Film", "Film.avi"));
		assertEquals("Film.mkv", Downloads.withExtension("Film.mkv", "readme"));
		assertEquals("Film.mkv", Downloads.withExtension("Film.mkv", "Film.exe"));
	}
}
