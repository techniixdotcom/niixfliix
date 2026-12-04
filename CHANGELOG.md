# Changelog

What changed in each version. A version's section becomes its release notes on GitHub and in the
apps' update dialog: `./BUILD.sh` publishes it, and refuses to publish a version without one.

## 1.20.2

## 1.20.1

## 1.17.3

- Android: the app no longer downloads and installs updates itself, and no longer asks for permission to install apps, so Google Play Protect stops warning about it. It still tells you when there's a new version, and "Download from GitHub" opens the release's page to download it by hand
- Torrents can be downloaded too, not only direct (debrid) links: from a stream's menu, and in quick and series downloads when there's no direct link. The file comes in in full through the built-in engine, next to whatever plays, keeps what it has while paused, and is copied to the downloads folder when it's all there
- More like this and Related movies are grids instead of rows that scroll sideways
- Linux: the genre chips in Discover and the source and genre chips in Live are one line that scrolls sideways (mouse wheel or touchpad), like on Android, instead of wrapping onto several lines
- Linux: the mouse wheel scrolls Home's rows sideways, a card per notch; at a row's end it scrolls the page again. The crash log wraps its lines instead of scrolling sideways
- Search puts the title you typed first: an exact match ("Jurassic Park"), then titles starting with it ("Jurassic Park III"), then ones with every word, newest first within each
- Search no longer hangs when you correct a typo or type slowly: a search for what was typed a moment ago no longer starts once you've typed on, so the newest one goes straight away (and one you go back to is answered from memory), and the results so far stay on screen until the new ones are in
- Search answers at once, also on a phone with many stream add-ons: looking up streams (which debrid add-ons can take long over) has threads of its own and no longer holds up search, Discover and Home
- Related movies and the Wikidata part of More like this no longer go missing after a while: the app asked Wikidata ahead of time for too many titles, and Wikidata then refused every query for a while. It now asks ahead for only a few, the light Related movies query goes first, and when Wikidata asks to wait the app waits instead of asking again
- Search results are a grid with Movies and Series tabs (the tab with the title you typed is picked by itself), and an empty search field is Discover again. Recent searches are gone, and so is their entry in Settings

## 1.17.2

- "More like this" shows up straight away: the row is there with placeholders as soon as a title opens, the titles from the same genres fill it within moments, and the closest matches from Wikidata move to the front when they're in. The Wikidata lookup starts the moment the title opens, and for the titles on Home's banner and the first ones to continue watching even before that; once found, a title's matches show at once the next time
- The Wikidata lookup is given as long as Wikidata needs, instead of being cut off after 15 seconds and started again on every visit
- Download from the long-press menu (right-click on Linux): a movie, or for a series this season, the whole series, or pick episodes. Episodes have Download in their own menu too
- On a series' page the watched button marks the season on show; long-press the picture at the top (click the poster on Linux) to mark the whole series. Marking as watched leaves episodes that aren't out yet alone, so they show as new when they come
- A "NEW" ribbon across the poster's corner when every episode of a series was watched and a new one is out, in Library and Discover, for saved series and series you've watched
- Related movies: a film's page has a row with the rest of its series and its other versions (remakes, other adaptations), oldest first
- Linux: the Live tab looks like the Android one, with chips for the source and genre above a grid
- Linux: the mouse wheel scrolls More like this and Related movies sideways, a card per notch; at the row's end it scrolls the page again
- Search is no longer a tab of its own: it's at the top of Discover, under the title and above Movies / Series. The results show in place of the browsing; Back goes back to it

## 1.17.1

- Linux: an update is only installed when it's signed with the app's own Linux key (each release has a .flatpak.sig next to the bundle). Versions up to 1.17.0 update to it as before
- Android: an update signed with a new key is accepted when this app's key approved the new one, the way Android itself allows a key change
