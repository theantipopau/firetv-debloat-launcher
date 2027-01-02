# Changelog

All notable changes to the Fire TV Debloat Launcher. Versions match `versionName` in
[`launcher/AndroidManifest.xml`](launcher/AndroidManifest.xml).

## 1.7.15 — 2027-01-02

### Fixed
- **The cursor could jump from the dock to the clock by itself.** When Fire OS reported an app change, which it often
  does just after a restart, the dock was rebuilt and the cursor did not come back to the app it was on.

## 1.7.14 — 2027-01-02

### Added
- **The screen behind follows the card you are on.** Resting on a live, Plex or Continue Watching card puts its
  picture across the whole screen; moving between cards dissolves one into the next, and leaving brings the
  wallpaper back.
- **The dock lights up in the app's colour.** A soft pool under the focused tile glides with the cursor and catches
  the edge of the glass.

## 1.7.13 — 2027-01-02

### Added
- **The screensaver doubles as a dashboard.** A heading of your own (`saver_title`), a small graph of the day's
  solar and house load (`day_json_url`), five days' forecast, the car and the robot vacuum, and the whole day's
  events instead of only the next. All optional, and nothing sits in a box.
- **Quiet motion on the screensaver.** The words arrive after the painting, the graph draws itself from midnight to
  now (again with each new painting), a dot marks now, and figures that change dissolve instead of jumping.
- **Nine paintings of Australia and New Zealand**, by Streeton, McCubbin, Roberts, Withers, Piguenit, Johnstone and
  Blomfield.
- **The air con says what it is set to** (`ac_to`): "Air con cooling to 20°" on Home and the screensaver.
- **The Home Assistant panel** has the same solar and house graph and a five-day forecast with icons, and its rows
  arrive one after another.

### Changed
- Late at night the screensaver keeps only the clock, the painting and any weather warning.
- Paintings are a little brighter and drawn in full colour, so skies no longer band; eleven of the older files are
  replaced with larger copies.
- An event that runs for days can say "All week".

## 1.7.12 — 2026-12-28

### Added
- **Settings backup.** Settings has Back up settings and Restore settings (OK twice). The main row, hidden
  apps, switches and wallpaper go to `Download/TVHome/settings.json`, which outlives an uninstall. Home
  Assistant data and launch history stay out of it, and a restore ignores anything it does not recognise.
- **Weather warnings, by way of `alert`.** docs/HOME-ASSISTANT.md shows how the Bureau of Meteorology's free
  warning files can fill the amber pill, and pop up a card for a severe one nearby.
- **The screensaver suits the moment.** Half the time it picks a painting for the hour or the sky: a
  nocturne at night, a sunrise at breakfast, Turner's rain in the rain. A weather warning shows under the
  weather line, in amber.

### Changed
- **The car's mark is drawn, not an emoji**: a shark fin over water, in the same line style as the other marks.
- **Paintings move and change more gently.** Each drifts towards a different part of its canvas, and one
  dissolves into the next over four seconds rather than two.

### Fixed
- **Amazon's home stayed up for about a minute after a restart.** The launcher now opens as soon as its
  Home-key service connects, instead of waiting for Fire OS to announce that it has booted.
- A long warning in the amber pill is no longer cut short.
- An alert in the amber pill on bin night hid the bins reminder altogether. The line stays now.

## 1.7.11 — 2026-12-22

### Added
- **Card pictures are composed, not cropped.** Each Now card's artwork is built off-thread into one
  card-shaped image: the picture at the right, framed on the faces in it (Android's own detector),
  melting into a dark tone of its own colours under the words. Stills are decoded at full size first,
  so they are sharper than the half-size ones they replace.
- **Minutes left** in a live programme's last hour: "Fox League · until 10:00 · 32 min left".
- **The battery mark fills to its charge** on Home and the screensaver.
- **Rain looks like rain:** soft streaks that fade at both ends, each as long as the drop falls in one
  frame, most of them far off and a few near, leaning a little as the wind moves. It was ruled lines.
- **The day's solar and the battery's runway on Home:** "5.3 kWh today · Full in 8 h 38 m" takes the
  line that only said the air con was off. A runway of a day or more is left out: it is
  a passing cloud, not a forecast.
- **The screensaver dims from 22:00 to 06:00**, painting and type both. Settings can turn it off.
- **Settings:** every row has a mark, says what it does, and shows its value at the right, switches as
  a lit or dark pill. New rows: Wallpaper (OK for the next photo, seen behind the sheet), Main row
  (puts the apps back, on a second OK), Screensaver after 3, 5, 10 or 20 minutes, Start screensaver
  and Dim at night. The version is under the title.

### Changed
- The shade under the clock, the dock and the screensaver's words is the picture's own colour taken
  nearly to black, not plain black. The status marks are larger and the date a weight heavier.
- Screensaver paintings dissolve into each other instead of through black, and drift for the whole
  ten minutes at one step a second (it was four a second for two minutes, then still).
- Whole temperatures drop the ".0", and the screensaver words the weather as Home does.
- More air around the card's chip; long titles stop short of the picture's subject.
- The screensaver reads Home Assistant every minute, not every five.

### Fixed
- **Check for updates opens that page**, through the action Fire OS declares for it. It guessed from
  activity names, found none and stopped at My Fire TV.
- **The main row could go back to its default unasked:** holding OK on the gear reset it. That
  shortcut is gone; the reset is a row in Settings. The row and the hidden apps also have a file of
  their own, saved at once, instead of sharing one rewritten with every Home Assistant snapshot.
- Closing Settings returns the cursor to the gear, and moving an app out of the row leaves it on the
  neighbour.
- Home and a cold start land on the first app of the row, not on "Details".
- `install-tv.py` reboots the TV as it says: a wrong argument was swallowed, so it never did.
- **The Now cards were missing for five minutes after a restart:** the feed's clock counts from boot
  and started at nought. Their pictures also load side by side now, and each card shows when its own
  are in.
- **One failed request no longer hides both cards** for five minutes. The cards stay and the feed is
  asked again in 30 seconds. A picture that failed to load is retried too.
- **A stopped Home Assistant no longer looks live.** The snapshot's ages stood still when it stopped
  being written; the file's own age now counts, so old figures dim.
- A channel's mark after a still was blown up and cut off, and a dark mark vanished on dark glass.
- A finished programme leaves its card within a minute, focused or not; the progress bar moves while
  the card is up, not only when it turns.
- Artwork is kept between feeds instead of downloading every picture every five minutes, and the
  snapshot is saved only when it changed.

## 1.7.10 — 2026-12-13

### Added
- **A bolt while the car charges:** "🦈 54% ⚡" on Home, the screensaver and the Samsung pill.

### Fixed
- **The car's figure was cut off.** Battery, sun, house and car on one line ran past the status
  column's fixed width, leaving only the shark. The column (and the Home-key cover) now grows to
  fit its widest line, never narrower than before.
- The car reads Home Assistant's real BYD ids (`sensor.byd_shark_battery_level`,
  `binary_sensor.byd_shark_charging`), not the `shark_6` names 1.7.9 guessed.

## 1.7.9 — 2026-12-13

### Added
- **The car on the battery line.** A small shark and the Shark 6's charge, "🦈 72%", after the
  house load on Home, on the screensaver's energy row and as a pill on the Samsung. Green while it
  charges, amber under 25%, dimmed after a day without a report. Hidden until Home Assistant's BYD
  Vehicle integration reports `sensor.shark_6_battery_level`; the snapshot now sends `car` and
  `car_charging`.
- **Live progress.** The guide now sends each programme's start, so the live card's progress bar
  shows how far through it is.
- **Posters fit the card.** A portrait still (the guide's sport posters are 960x1440) used to be
  cropped to a blurry band from its middle. Now its colours, blurred, fill the card and the whole
  poster stands sharp at the right end.
- **Push-in on focus.** A focused card's artwork drifts 6% closer over nine seconds, as the tvOS
  top shelf does; a transform only, so nothing is redrawn.

### Changed
- The LIVE and NEW ON PLEX chips are 12sp in a slimmer pad, so they no longer press against the
  card's top edge.

### Fixed
- **An idle home battery no longer looks offline.** Its 0 W power sensors never change at night,
  so the battery line dimmed as stale. Freshness now also counts the house load, which comes from
  the same integration.
- The screensaver said "Idle left" when the battery estimate was a state rather than a time; it
  now says "Battery idle".
- **Samsung:** the house pill stretched across the screen while the house drew from the grid: its
  `grid` class shared a name with the app grid's layout rule. It is `ongrid` now. The solar pill
  hides at night instead of reading "Solar 0.0 kW", as on the Fire TV.

## 1.7.8 — 2026-12-11

### Added
- **Twelve more canvases, at TV size.** The screensaver's gallery grows to 24 public-domain works:
  Monet, Seurat, Pissarro, Sisley, Homer, Constable, Inness, Hiroshige and Church. Each file is a
  2560x1440 centre crop, re-encoded once, so the set adds 6.4 MB to the APK. Every new canvas is
  credited as it comes up, on the Fire TV and the Samsung alike. `tools/fetch_art.py` downloads the
  set again from Wikimedia Commons.
- **The Home Assistant deploy steps are in the repo.** `homeassistant/deploy/` has the updated
  `tvhome_keep.py`, the `epg_urls` line for the Brisbane FTA guide, a Samba copy script and the
  exact steps.

### Changed
- **The Now cards say what they are, and a live card shows its progress.** A red LIVE chip and an
  amber NEW ON PLEX chip replace the 8dp dot and the long eyebrow. A live card draws a 2dp bar
  along its bottom edge from the guide's start and end, so the time left is visible without reading
  the clock. `tvhome_keep.py` now sends each live programme's start time. When the guide has no
  still, the channel's mark sits faint on the glass as a watermark instead of a bright plate.
- **A long card title shrinks before it is cut.** It steps from 20sp down to 16sp, then takes an
  ellipsis, instead of cutting at the first size.
- **Two guides, one fixture.** Live cards merge a fixture that several channels describe
  differently: "Australia v BLACKCAPS" and "AUS v NZL First Test Day 2" become one card, and its
  meta names the other channel (`Sky Sport 9 · also Fox Cricket · until ...`). The merge uses team
  names and common short forms; a 15-minute window on the start and end keeps separate fixtures
  apart.
- **Both guides are in the docs.** The IPTV guide and the Brisbane FTA guide must both be in
  `epg_urls`; the M3U playlist only opens the stream and does not feed these cards.

### Fixed
- **The alert card clears Home's top-right controls.** It sits below them now, so their four glass
  buttons no longer show through its pane.
- **The top-right Settings pill no longer clips.** The cluster measures again when the chip's
  label appears, so the white capsule stays inside the glass at its right edge.
- **The Settings rows have no outlines and the list has no dark foot.** The focused row is a
  quiet fill, the bottom fade is gone, and the list scrolls the focused row clear of the sheet's
  foot; a thin rule marks the list edge.
- **The last Settings row is whole.** The D-pad chain reaches it, and a focused row now scrolls
  clear of the list edge, so its caption and highlight are not cut. The list opens at the top
  again after a visit that ended at the bottom.
- **A live still fills the card even when it has transparency.** Only a guide's `artfit` channel
  mark stays contained at the right; treating every alpha image as a logo shrank some stills to a
  corner.
- **The dock and the apps grid wrap.** LEFT from the dock's first tile lands on All apps at the
  far right, and RIGHT returns. In the apps grid, LEFT from a row's first tile lands on its last,
  and RIGHT returns.

## 1.7.7 — 2026-12-11

### Changed
- **A visual pass over Home and Settings.** A pause no longer leaves Home faded behind the Home
  Assistant sheet. Settings is a lit glass pane with a soft focus row and a list that fades at its
  edges. Apps without banner art get a neutral plate and their own icon, a banner with no artwork
  is no longer shown as a blank colour card, grid names stay visible, the night solar line stays
  visible, and the saver's painting credit sits on a dark capsule. The network chip now opens
  Settings on the Network row; Amazon's network page is one press from there.
- **The dock and the Now cards share one pane of glass** - a lit top edge, a tinted body and a
  darker foot. A card keeps that shape while it is focused.
- **The greeting has no comma.** It reads "Good morning Hurleys", on the Fire TV and the Samsung
  dashboard alike.

## 1.7.6 — 2026-12-10

### Added
- **The Home Assistant panel can act, not only report.** A snapshot may carry up to four
  `actions` (id, label, icon, active), and the sheet shows them as a 2x2 grid. OK POSTs
  `{"id":"..."}` to the one `ha_action_url` webhook, then refreshes the sheet. A profile's
  `ps5_url` adds a PS5 chip by itself. Focus stays inside the grid, so the D-pad cannot wander
  behind the sheet.
- **One amber alert pill** beside the greeting for `alert` (washing, door, anything) and for bins
  due tonight. It replaces the duplicate bins line while it is up.
- **An energy card with a day's shape.** Solar, battery and house share one wide card; the solar
  curve is drawn from the snapshot's optional `spark` array or from the TV's own last six hours of
  readings. Inside, air con and bins are three larger tiles below it.

### Changed
- The sheet polls every 3 seconds while it is open (15 seconds at rest), and a changed
  temperature or energy figure pulses in place. One fetch is in flight at a time, and the Plex
  keep-watching feed keeps its own five-minute clock instead of riding the faster panel poll.
- The four top-right controls are one quiet glass cluster instead of four loose circles, and the
  left wallpaper wash is deeper behind bright skies.
- The energy card puts the day's total on its lower line, not beside the 26sp live figure, where a
  large total touched it.

## 1.7.5 — 2026-12-10

### Added
- **Home remembers your dock app.** The app under the cursor is saved when Home is left, so a
  cold start comes back to it instead of the first dock tile; a grid app does not move the opening
  screen. Settings is grouped under "TV and network", "Home screen" and "Amazon" so ten rows are
  easier to scan.
- **The Amazon Appstore now has a tile.** Fire OS gives the Appstore only a phone `LAUNCHER`
  entry, so the leanback app list never showed it. `launcher_only_apps` in `config.xml` names the
  packages to add this way (the Appstore by default), and its tile opens the store's own screen
  (`com.amazon.venezia.ade.ADEHomeActivity`) instead of Amazon's home apps grid, which this
  launcher covers at once. The tile appears whenever the package is installed, even on a build
  that exposes no launcher activity; `amzn://apps/android` is the second way in.

### Changed
- A non-banner app tile in the apps grid draws only its icon or name on focus: the 10sp name inside
  the plate was unreadable from the couch and repeated the caption under the focused card.
- **App tiles are cached per package**, so hiding, reordering or installing an app reuses the
  decoded banners instead of loading every tile again, and a burst of package events makes one
  rebuild instead of one per event. Both installers AOT-compile the launcher before the reboot.

### Fixed
- The cursor stays on the app you move on the main row, instead of jumping to the first tile.
- `--ei wall 0` opened the second wallpaper: the jump advances by one photo, so the requested
  index was off by one. Passing 0 selects the first photo now.
- The apps grid and its heading sit on the 60dp safe margin instead of 48dp, so a TV's overscan
  cannot cut their outer columns.

Ideas from other open-source TV launchers, no code copied: cached app tiles (GlowHome), remembered
focus (CleanYourTV), grouped Settings (LTvLauncher), batched app-list reloads (megalauncher).

## 1.7.4 — 2026-11-22

### Added
- **Grid draw in amber.** The house figure (Home, screensaver and the Samsung) turns amber while
  the house pulls more than 0.1 kW from the grid; white while sun and battery cover it. Home
  Assistant's TV snapshot now sends `grid`.
- **Two more photos** (Panixersee, and the view from Suur Munamägi), found by running
  make-depth's skyline test over Wikimedia Commons featured landscapes.
- **The depth clock on the Home-key cover**, so the trees are already in front of the time when
  Home appears.
- **The Home-key cover shows the real lines** under the clock (weather, battery, solar, house)
  as the launcher last drew them, instead of grey bars, so nothing jumps when Home takes over.
- **Samsung screensaver:** all twelve paintings, and the rain falls over them while it rains.

### Changed
- **Samsung focus is lighter.** The tile's shadow is its own layer that only fades, and the sheen
  that slid along the tile is gone: both repainted the tile every frame on a TV that paints in
  software. The Now Showing cards switch their shadow instead of animating it.
- The credits list the eight paintings added in 1.7.2.

### Fixed
- The depth clock no longer hides half the time: make-depth's limit drops from 40% to 20% of the
  digits, which keeps the ridge and the treeline in front of the digits' feet only.

## 1.7.3 — 2026-11-21

### Added
- **The house's power on Home.** The battery line reads "Battery 10%  ☀ 2.1 kW  ⌂ 3.1 kW", the load
  the screensaver already showed. It dims when stale and hides at zero.
- **Menu button.** The remote's ☰ button opens the focused app's menu (the same as holding OK), or
  Settings anywhere else on Home.
- **Edge bump.** Pressing past the end of a row nudges the tile that way and back, as tvOS does,
  instead of nothing happening.

## 1.7.2 — 2026-11-13

### Added
- **Storms.** In thunder or lightning weather the rain gets the odd flash: two flickers a beat apart,
  then 8 to 25 seconds of dark. Fire TV and Samsung. Preview with `--es preview storm`.
- **Rain on the screensaver.** The paintings get the same rain (and lightning) while it rains.
- **Eight more paintings on the screensaver**, all public domain, from Wikimedia Commons: Van Gogh's
  Starry Night over the Rhône, Monet's Impression, Sunrise and Water Lily Pond, Hokusai's Great Wave,
  Turner's Rain, Steam and Speed, Cole's The Oxbow, Bierstadt's Among the Sierra Nevada and
  Friedrich's Moonrise by the Sea. Twelve in all, each credited as it comes up.
- **Soundscape.** Settings → Soundscape steps through Rain, Fireplace and Brown noise, made on the
  TV from random numbers (no recordings), at the TV's media volume. It keeps playing over Home, the
  screensaver and the dark screen, stops when you open an app, and stops by itself after three hours.
- **Screen dark.** Settings → Screen dark turns the picture black while the soundscape plays. Any
  button brings Home back.
- **Depth clock.** On a photo whose land reaches the clock (the clifftop golf course, the misty
  forest), the treeline stands in front of the bottom of the digits, and follows the photo's slow
  zoom, parallax, fade and time-of-day tint. `tools/make-depth.py` finds the skyline and writes a
  small mask per photo, only where land covers 4-40% of the digits. Jump to a photo with
  `--ei wall N` (0-based).

### Changed
- The Settings list scrolls under its title: with ten rows it was taller than the screen.
- Settings rises into place as it opens and sinks as it closes, instead of switching on and off.
- A focused app tile with a coloured plate casts light in its own colour onto the photo below it.

### Fixed
- **Moving along the dock is smooth on the Stick.** Three in four frames missed their deadline; now
  about one in seven does (median frame 33 ms to 13 ms). The left and bottom washes are painted into
  each photo once, off screen, instead of being drawn as two full-screen gradients on every frame,
  and the clock block's shadowed text is kept in a layer instead of being re-blurred every frame.
- Rain on the Fire TV draws in three batches instead of 90 separate smoothed lines (it took the
  worst frames to 150 ms), and on the Samsung as CSS streaks instead of a canvas (8 fps to 45).

## 1.7.1 — 2026-11-13

### Added
- **Time of day.** A soft wash over the wallpaper follows the sun: deep blue at night, warm orange
  as dawn comes, a hint of gold in the last hour of daylight and pink-violet at sunset. It uses the
  sunrise and sunset Home Assistant already sends (the next of each: if the sunrise comes first the
  sun is down), so it needs no location. Colour changes take four seconds, so dusk arrives rather
  than switches on. The Samsung dashboard does the same.
- **Rain on screen.** While the weather is rainy, pouring or stormy, slanted streaks fall over the
  wallpaper (a shower is 45, a downpour or storm 90). They draw only while the home screen is
  showing. Rain on the Samsung is a small canvas scaled up.
- Settings → Weather and time of day turns both off (Settings sheet on the Samsung).
- Preview without waiting for the weather: `am start -n com.mihir.tvhome/.MainActivity --es preview
  rain|pour|night|dawn|golden|dusk|clear`.

## 1.7 — 2026-11-12

The light pass: what the glass, the shadows and the transitions do, plus a doorbell card that shows up
before its camera does.

### Added
- **Glass with a lit edge.** The dock pill, the Now cards and the Home-key cover's pill draw a gradient
  now - a lighter top edge, the wallpaper-tinted body, a darker foot - instead of one flat 35% black. The
  tint still eases with each new photo; only the light on it has a shape. The 44dp round chips stay flat,
  where a gradient is invisible.
- **Motion: Full / Reduced** in Settings, beside Navigation sounds. Reduced keeps the fades and the focus
  cue and drops the lean, the sheen, the parallax and the launch zoom; the launcher also follows Android's
  own "remove animations" switch, which it ignored until now.
- **The photo leans with the cursor.** It moves up to 8dp against the focus, and 5dp when the cursor drops
  below the fold, so the glass and the type sit in front of it rather than on it. It leans once per
  arrival - on a row change, or on the first move after half a second's pause - so holding right along the
  dock is one lean, not eight. The drift starts at 1.03 now, which is what leaves the photo room to move.
- **A vignette on the screensaver**, drawn once as a cached ellipse: the paintings are brighter than the
  photographs were, and the corners are where the credit used to fight them.
- **Check for updates** in Settings. Fire OS offers no intent for that page and its activity names move
  between builds, so the row asks the settings package what it declares and ranks the candidates by what
  they name: system, software, firmware and device update pages first, then About, while anything calling
  itself an app, channel or HUD update is rejected rather than opened. On the two Fire OS 7.7 builds here no
  such page exists at all, so it opens My Fire TV - which lands on About with Check for Updates already
  highlighted on the Stick, and on the About row on the Cube - with the settings grid as the last resort.
  Every candidate it sees is logged under `TvHome` with its rank and whether it is exported, so a build
  that does have an update page can be pinned from logcat without another release.

### Changed
- **Artwork fades in when it arrives**, on the resume tiles, instead of being assigned between two frames.
  It was the most visible jolt left on the screen.
- **Continue Watching springs.** Its tiles used to snap to 1.06 because a property animator on the holder
  never rendered inside the scroll view; a ValueAnimator driving the scale does, so the row moves at
  `MS_FOCUS` the way the dock does instead of cutting.
- **Numbers fade where they stand** (90ms out, 160ms in) when a Home Assistant poll replaces them, and a
  status line fades itself in the first time it has something to say.
- **The dock's focus shadow takes the tile's colour** - 18% of it, filtered on the view so the shadow
  bitmap stays one per size. A grey or near-black banner keeps the neutral shadow.
- **One sheen per arrival,** gated at 450ms, instead of one on every tile in a held pass, which read as
  shimmer rather than as light crossing glass.
- **The Home handoff has no seam.** The launcher starts on the photo the cover had already decoded, in the
  same process, instead of decoding the same file again behind a black root.
- **Idle goes straight to the screensaver.** Since 1.5.4 a minute untouched filled the screen with whichever
  card was showing - and on this home that is the Live now card, so an idle TV showed a channel and its
  programme rather than the paintings. That step is gone: nothing takes the screen before the art saver,
  which still starts after three minutes. The full-screen card face and the key that only dismissed it went
  with it.

### Fixed
- **A doorbell card no longer waits for its camera.** The receiver fetched the snapshot before it drew the
  card, with 2.5s and 3.5s timeouts in front of it; the words now go up immediately and the picture joins
  the same card when it decodes, matched by a token so a late picture cannot land on a newer alert.
- **`script.tv_alert` can send a snapshot at all.** It never passed `--es image`, though the receiver has
  accepted one since 1.3, so a doorbell card from Home Assistant could not carry a picture. `image` is a
  field now, and the docs and the example automation show how to point it at a still.
- **`python launcher/build_win.py` writes where it says it does.** Its last copy was relative to the shell,
  so running it from the repo root - as the README says - left a second APK beside the repo and left
  `launcher/out/tvhome.apk` at whatever was there before, while still printing "copied to launcher/out/".
- **Profile builds work from the repo root.** `build_win.py <profile>` copied the profile's res and assets
  to shell-relative paths, so the copy landed in `E:\tv-home\build` while aapt2 looked for
  `launcher\build\res_<profile>`; the build only worked from inside `launcher/`. Every path it assembles is
  absolute now, and the per-TV APKs carry their own profile (device name, dock order, Home Assistant URL).

## 1.5.5 — 2026-11-09

### Added
- **Forecast line.** The Home Assistant detail sheet gains one line for the days ahead: "Tue 30° ·
  Wed 32° · Thu 29°" (the highs; today is the big number above it). The sheet only has room for three.
  A missing or short `forecast` in the snapshot hides it; there is never a half row. Home Assistant
  fills `forecast` (five days) hourly from the daily weather forecast.
- **Samsung idle mode and gallery.** The Tizen dashboard now does what the Fire TV learned in 1.5.3
  and 1.5.4: after a minute the showing card fills the screen, and after six the four paintings
  fade through under a big clock with the weather and energy lines. The first key press only wakes
  the screen. The paintings are copied from the launcher's assets when the widget is packaged.
- The Samsung's detail sheet shows the same forecast line.

### Tried and left out
- **Watch Next resume rows.** Fire OS has the Android TV provider, but Netflix and YouTube write
  nothing to it, so there is nothing to read.
- **A now-playing pill.** Fire OS apps deactivate their media session when they leave the screen, so
  Android never lists them to a launcher. Only background audio would show.

## 1.5.4 — 2026-11-08

### Added
- **Idle mode.** After a minute untouched on the home screen, the card that is showing fills the
  screen, as Apple TV's top shelf does: its picture loaded at full size, a soft floor of shade, and
  the card's own lines ("Live now", the title, the channel and end time). It follows the card as it
  turns. The first press only brings the home screen back; the screensaver still starts at 3 minutes.
- **Apps open out of their tile.** OK on a dock or All apps tile grows a copy of it toward the
  middle of the screen and dissolves into black while the app starts, instead of a hard cut.
- **Navigation sounds.** A quiet tick as focus moves (a touch lower going left or up) and a softer
  one for OK, synthesised in the app and played at the TV's own volume. Settings → Navigation sounds
  turns them off.

### Changed
- Plex stills in the Home Assistant feed are 1280x720 (were 720x405), so they stay sharp full screen.

## 1.5.3 — 2026-11-08

### Added
- **The screensaver is a gallery.** It shows four public-domain paintings (Van Gogh, Whistler,
  Turner, Constable) from `launcher/assets/art/`, never the same one twice in a row; the home screen
  keeps the landscape photographs. The title and painter fade in at the top right and leave after
  12 seconds.
- **The house at a glance on the screensaver**: battery, solar output and house load on one line
  under the weather, then the day's generation and the battery's runway. Solar hides at night, and
  each value dims when its sensor goes quiet. A 12-hour TV shows AM/PM beside the clock.
- **"Details ›"** appears beside the greeting while the status block has focus, so it is clear OK
  opens the sheet.

### Fixed
- **Battery runway wording** on the Fire TV and the Samsung: a sensor that already writes a sentence
  ("Full in 8 h 8 m", "Empty in 5 h") keeps its words instead of gaining a second "left".

## 1.5.2 — 2026-11-01

### Added
- **All apps at the end of the dock.** Right past the last app there is one more stop, a square
  glass plate with the grid mark; OK opens All apps without a trip to the top buttons (which stay).
  The Home-key cover draws the same plate so the dock keeps its width.
- **Free-to-air TV.** A round aerial button joins the top row when `aerial_url` is set: it posts
  `?key=KEY_TV` to the Home Assistant webhook that switches the Samsung to its aerial through
  SmartThings, the same one the Samsung dashboard uses. TiviMate keeps its "Live TV" name in the dock.
- **Rain in the status block, while it is coming**: "Rain on the way · 0.8 mm in 3 h" under the
  weather, with a blue rain mark. A dry forecast adds nothing; the sheet keeps the whole forecast.

### Changed
- **The battery mark says the direction.** A bolt inside the battery while charging, and a small
  house after the percentage while it powers the house, instead of ↑ and ↓. Producing solar uses the
  sheet's solar-panel mark, in sun yellow.
- **Card changes no longer stack two titles**: the old card leaves in 160 ms while the new one fades in.

## 1.5.1 — 2026-10-31

### Changed
- **The home screen is drawn at 0.8x.** At Fire OS's own 960x540dp everything read as zoomed in
  next to the Samsung dashboard (clock 1.5x, status lines 1.7x, tiles 1.6x). One scale now shrinks
  every size together, on the home screen and the Home-key cover alike; the safe margins keep their
  physical size (60dp at 0.8x is the old 48dp). The Live now / Plex cards sit on the dock's glass
  and stretch between the margins, the dock is centred under them, and its tiles are 104x59dp.
  The screensaver keeps the TV's own size. Frame times on the Stick are unchanged by it (it is
  bound by driving a 4K panel: about 30 ms a frame before and after).

### Fixed
- **The weather no longer dims as stale while it is current.** Forecast sources publish every 30-60
  minutes, so the 15-minute rule greyed the outside temperature most of the time. Weather gets an
  hour (launcher and Samsung); everything else keeps 15 minutes.
- **The Live now / Plex cards wait for the remote to pause** before turning, instead of crossfading
  a full-card picture under a focus move. Moving along the dock on the Cube: frames over 16 ms fell
  from 24 to between 2 and 13 per pass.

## 1.5 — 2026-10-31

An Apple TV-style pass over the whole home screen, and the Samsung dashboard brought up to match.

### Changed
- **The dock reads like tvOS.** Only the focused app is named. Focus is depth instead of a white
  ring and glow: the tile grows 1.10 with a small overshoot, leans a few degrees the way the cursor
  travelled, casts a shadow and gets one sheen sweep. The shadow is a pre-drawn picture faded in,
  so the GPU no longer recomputes it every frame. Tiles are 90x51dp so the dock sits inside the
  48dp safe margins with the clock and the cards.
- **Live now and Now Showing cards fill with their artwork**, Apple TV Up Next style, with the
  words on a darkened left. Logos and transparent channel marks sit contained at the right end.
- **Glass takes the wallpaper's colour**: the dock, the cards and the top buttons are tinted with a
  dark version of the photo's average and ease over with each new wallpaper. The Home-key cover
  reads the same colour.
- **All apps, Settings and the network chip are round glass buttons** that become white labelled
  pills under focus. Ethernet has a real port icon; producing solar uses the sun mark.
- **Type:** the clock tracks tighter (home, cover and saver), card titles slightly tighter, and the
  greeting is a quieter 18sp caption with a comma ("Good evening, Hurleys").
- **One motion scale:** three speeds (focus, reveal, fade) instead of about thirty, fades drawn on
  GPU layers, and the screen arrives top to bottom with the dock's tiles one after another. The
  minute rolls over, and OK springs a tile back to its focused size.
- **Continue Watching** uses the dock's focus language: a light edge, a shadow and a sheen.
- **Readability:** stronger lower and left washes; stale values dim to 55% instead of 40%; sheet
  rows spread their tiles when one is missing; the next event drops "in N min" before it is cut.
- **The wired pill says "Gigabit adapter"** for a recognised USB adapter instead of a link rate it
  never measured. A real or snapshot-supplied rate still reads "Link ...".

### Fixed
- **The wallpaper's slow zoom redrew the whole screen 60 times a second at idle.** It now steps
  once a second (the screensaver four times a second): idle frames on the Cube fell from 302 to 19
  per 5 seconds, and a typical frame while moving along the dock from 9.4 to 6.4 ms.
- **The screensaver opens on the home screen's photo** and fades it in, instead of cutting to a
  random one.
- **`tools/install-tv.py` checks its own work.** It waits for the reboot, presses Home and reports
  whether the Home-key service is bound and the launcher is in front. Any install that skips the
  reboot leaves Home on Amazon's launcher.

### Samsung (Tizen) dashboard
- Installed and running on a 2020 75TU8000 for the first time; [tizen/INSTALL.md](tizen/INSTALL.md)
  records what it took (a dead SDK mirror, an admin-only package manager, developer mode sent from
  `tools/tizen.py devmode`).
- **Black screen on the 2020 set fixed**: its Chromium 69 has no CSS `inset`, so the wallpaper had
  no size.
- **Sources first in the dock**: Fire TV (HDMI 1) and Live TV (the aerial) press their remote key
  through a Home Assistant webhook (`--control-url`), then Samsung TV Plus and the apps.
- **Live now on TV / Now Showing on Plex cards** from the Fire TV's own feed; the detail sheet on
  OK; the greeting (`--family`); tinted glass; round buttons; spring and lean focus; a stepped
  wallpaper zoom; restyled All apps and Settings; Back closes any sheet.
- A missed snapshot read keeps the last good one, dimmed, and says "offline" instead of blanking.

## 1.4.1 — 2026-10-29

### Added
- **The wired pill says its link rate.** It reads `Ethernet · Link 100 Mbps` on the Cube, the same way the Wi-Fi pill
  has always shown its own rate. Fire OS refuses `/sys/class/net/<iface>/speed` to apps and to the ADB shell alike,
  so the number comes from Android: an Ethernet network carries its negotiated speed as its link bandwidth. A firmware
  that reports neither can be covered by an optional `eth_mbps` in `tvhome.json`; the TV's own rate wins when it has
  one.

### Fixed
- **A dark channel logo is no longer lost on the glass.** EPG marks are drawn for white pages, and several of the
  guide's (Fox Cricket, Sky Racing, 7AFL) are near-black: the caption samples the mark's own opaque pixels and, when
  it is too dark to read, sets it on a light rounded plate. Logos that already read stay bare. Marks are trimmed of
  their transparent margins and measured from their own aspect (the guide's icons run from 237x413 to 1001x370), so
  a 22dp box holds the mark rather than its frame.
- **The status block's glass wraps its last line.** The highlight used to be inset 17dp from the block's own
  bottom to keep a gutter above the cards, which cut through "Air con off" whenever the bins line was hidden. It is
  the block's box again, with 12dp of padding under the words; the card row keeps its own 14dp gutter.
- **The battery line reads like the others.** "House 56%" took the battery state as its text colour, so it sat
  quieter than the weather and air-con lines and dimmed whenever the SOC entity went quiet. The words are white now
  and the battery mark carries the state: green charging, orange supplying the house, red under 20%, neutral when
  idle. The direction comes from an optional `bat_power` (signed watts) in `tvhome.json`; the package template and
  [the docs](docs/HOME-ASSISTANT.md) show it. On the TVs the snapshot now measures battery freshness from the
  charge and discharge power sensors, so a percentage that only moves at the odd percent no longer looks stale.

### Changed
- **More to rotate through: ten live channels, and ten new titles.** `tvhome_keep.py` now takes up to 10 live
  programmes (`LIVE_COUNT`, was 4), and the launcher shows up to 10 live and 10 new-on-Plex cards (was 7 and 5), so
  five new films and five new episodes all get a turn instead of being cut at five.
- **The screensaver speaks the home screen's type.** Inter Light for the clock, Inter Regular for the date and the
  two lines, the home's 48dp safe margin and 56dp floor, the weather in white and only the next event in amber. A
  long event keeps its line by shrinking from 18sp to 14sp before it would be cut. The block also stays in its
  corner and drifts 24dp either way instead of jumping to a new random spot every 30 seconds.

## 1.4 — 2026-10-29

### Added
- **The rotating cards alternate.** Live and New on Plex used to turn together, so both sides of the row
  changed on the same frame. They now sit on one 10-second grid: live on the beat, Plex half a beat later. The
  grid is shared rather than counted per card, so a re-arm (new guide data, focus leaving, the screen waking)
  lands on that card's own slot instead of quietly putting the two back in step.
- **A live card wears its channel's logo.** The line under the title was `7AFL · until 21:39`; the channel's
  name is now the guide's own logo, sitting on the caption's baseline, with the time after it. `tvhome_keep.py`
  saves the channel icon next to the still (new `badge` key in `tvhome_new.json`), so the card keeps its
  programme still as artwork; a guide with no icon falls back to the old text and nothing else changes.
- **The Home Assistant sheet says more.** Under the tiles: the weather outside ("4 km/h · 56% humidity"), the sun
  ("Sunrise 05:02 · Sunset 18:08"), the day's solar ("47.7 kWh today"), who is home by name ("Matt is home") and what
  Plex is playing elsewhere in the house ("Plex · Chuck · S01E02"). All of it comes from `tvhome.json` as new
  optional keys; a line with no data hides itself, and the names are only used while they agree with the count.
- **The battery's runway says whole hours.** "29 h left" shares the energy line with the day's solar instead of
  being cut off at "30 h 23 m i…" — the minutes were the only thing that did not fit.
- **`tools/install-tv.py`** installs an APK on a Fire TV and reboots it. Fire OS only re-attaches a package's
  accessibility service at boot, so an install that skips the reboot leaves the Home button on Amazon's launcher -
  that is the whole reason the script exists.

### Fixed
- **The Home Assistant sheet can no longer be cut off.** Its content had grown past a 1080p TV's 492dp of usable
  height, and Android measures the overflow to zero: the last lines vanished without a trace. The condition and
  "feels" share a line now, the weather lives in the sheet's line style rather than a third row of tiles, and the
  sheet's text drops Android's extra font padding - with Inter's own metrics, six tile cells and seven lines fit
  with room to spare.
- **Bins say "Tonight" when they are out tonight.** The old rule folded "tonight" into "today", so a bin standing
  at the kerb for tomorrow's collection was announced as due today.
- **The cover's spinner no longer sits on the dock's glass.** "Please wait, Home loading…" with the wheel beside it
  sits on the floor beneath the pill, where the glass cannot cross it.
- **Home closes the sheet.** Pressing Home with the panel open used to leave it standing over the screen.
- **The Inputs menu no longer lands in the middle of the home screen.** It anchored to the Settings row that asked
  for it, and that row is hidden by the time the popup opens, so the popup was placed on stale coordinates - on the
  Cube it appeared as a white pill floating over the Now Showing cards. It anchors to the Settings pill now, in the
  sheet's glass rather than a grey phone menu, with 18sp rows. Selecting an input that Fire OS refuses (the Cube's
  phantom HDMI1, whose player logs "No tune target found") now says so instead of doing nothing.

### Changed
- **The card row's gaps are one number.** 14dp between the two cards and 14dp from the row down to the dock's
  glass, the same gutter the dock keeps between its own tiles, with the cards at 425dp so both ends still land on
  the 48dp margin. Focusing a card no longer scales it into the gutter, so the spacing is identical whether a card
  is highlighted or not: focus is the rim and a lighter glass, in place. (Before: 36dp between the cards, 9dp above
  the dock, and a focused card grew ~4dp into both.)
- **The clock follows the TV, and the TV's 12/24-hour setting is the only switch.** 24-hour shows "21:35",
  12-hour "9:35 pm"; the sun times in the sheet and the whole Inputs menu follow the same setting, so there is
  no second preference to keep in sync. On a TV that is set to 12-hour, `adb shell settings put system
  time_12_24 24` switches it (and `12` goes back).
- **The Home Assistant sheet's content sits lower in its glass.** The hero's cap leaves more air above it than its
  digits use, so an even 16dp/16dp padding made the block read as high. It is 25dp above and 7dp below now: the
  text and tiles move down 9dp, the sum stays 32dp, and the glass itself does not move or resize.

## 1.3.3 — 2026-10-29

### Fixed
- **The Home Assistant sheet no longer shows the hero through it.** The tint goes from 90% black to 98% #0E0E10,
  which also removed the page dots and the dock's tiles that were ghosting through as "tile backgrounds".
- **The dark strip down the sheet's left edge is gone.** It was `setElevation` on a background without an outline:
  API 28 draws that shadow as a plain rectangle, straight edges and all. The sheet keeps its hairline instead.
- **The glance strip has no focus slab.** The 12% white box behind it read as a stray panel over bright art; the
  4% step is the cue now.
- **Continue Watching tiles really scale on focus.** The property animator never moved them inside the scroll view;
  the holder's scale is set directly (measured 368×208 at 1.06 → 390×220 in the screenshot). The Plex badge moved
  to the top-right at 22dp, the title is 20sp SemiBold, and the floor gradient covers the lower 60% at 85% black.
- **The cover's dock is the home dock.** The corner clip lived only in `MainActivity`, so the cover's banner tiles
  were square; it now lives in `AppTile` with the radius, and both read `DOCK_FOCUS_SCALE` / `DOCK_FOCUS_LIFT` from
  `HomeTheme`. The resume row is pinned to `CW_H` on both sides, which removed a 6px lift of the whole dock.
- **Live stills no longer show a broadcast title.** The guide's art is a poster with the event name printed in it.
  Live frames now anchor the image to the bottom (cropping the top band) and the bar sits on a 70% scrim over
  200dp. Plex art, which has no text, is untouched.

### Changed
- The panel's stale ages now come from `last_updated` in Home Assistant rather than `last_changed` (deployed); a
  battery that only moves at the odd percent is no longer dimmed for being quiet. The FoxESS battery entity had not
  reported for 2.6h at the time of writing, so it still dims — truthfully.

## 1.3.2 — 2026-10-29

### Fixed
- **The Home-key cover is now the screen behind it.** Both are built from one `HomeTheme`: the same top bar and
  clock formatter, the real dock icons from `PackageManager`, the last hero backdrop cached as a downscaled JPEG,
  and Continue Watching as skeletons (or hidden when the last list was empty). The old "Opening Home…" line, the
  54sp clock, the letter-spaced greeting and the emoji panel are gone; a 24dp spinner appears bottom-right after
  1.5s, and the cover fades out as soon as the launcher draws.
- **Continue Watching reads as Plex.** Each tile carries Plex's installed icon top-left, the episode still (then the
  show backdrop, never a cropped poster), a bottom gradient, and a 4dp progress bar inset inside the tile so the
  focus rim can never paint over it.
- **The top bar holds up over bright artwork.** A 180dp scrim under it, 24dp between glance items with a thin
  separator, 32dp before the clock, "Bins today/tomorrow" in the accent colour only when it is due, and the same
  15-minute staleness dimming the panel uses (now measured from `last_updated`, so a battery that only moves at the
  odd percent is not dimmed for being quiet).
- **The Home Assistant sheet fits its content** instead of leaving half of it empty, hides the top bar while open,
  and reads the bins tile as "Tomorrow" over "General bins".
- **Long hero titles shrink to fit.** 48sp down to 36sp before wrapping, two lines maximum, then an ellipsis; the
  live meta line picks up an EPG subtitle when the guide has one.

### Added (testing)
- `tests/run.sh` now also covers the title auto-size rules and the Continue Watching artwork order plus the
  glance strip's staleness dimming (86 checks).

## 1.3 — 2026-10-29

### Added
- **Live now in the rotating tile.** `tvhome_keep.py` reads the XMLTV guides named by `epg_urls` in
  `secrets.yaml` (or `EPG_URLS`), and puts what is on right now in front of the new-on-Plex cards: live sport
  first — cricket, rugby, football/AFL, racing and the US leagues all match — then one film when one is airing.
  Each card carries a red-dot **LIVE ON TIVIMATE** chip and a "channel · until 21:35" caption, and opens TiviMate.
  With no programme still in the guide, the channel logo fills the card, contained instead of cropped.
  Simulcasts collapse to a single card; replays, studio shows, 24/7 filler channels and empty "Stan Sport
  Event 12" placeholders are dropped. Every card knows when it ends, so the TV stops offering a programme once
  it has finished instead of waiting for the next refresh.
- The tile now reads "live now, then new on Plex". With no guide configured, or nothing live, it behaves exactly
  as it did in 1.2.
- Guides are cached in `/config/.tvhome_epg/` and downloaded again only when the server reports a change — the
  iptv4u guide on its own is 11 MB, which is worth not fetching every ten minutes.

### Fixed
- **A reboot landed on Amazon's home.** Fire OS launches its own launcher at boot even when another home is
  installed and selected, so the app now takes the screen back nine seconds after boot, and checks once more at
  26 seconds in case Amazon came back after it. `tools/firetv-install.sh` also selects it as the home activity
  (`cmd package set-home-activity`), so the system has a preferred home as well as the accessibility service.

### Changed
- **Inter, in four static weights** (Light, Regular, Medium, SemiBold; SIL OFL, licence in `LICENSES/`). The whole
  screen now uses one type scale: clock 96sp Light, temperature 72sp Light, headings 28sp SemiBold, body 22sp,
  captions 18sp, nothing smaller. The clock, temperature and every figure use tabular numerals, so nothing shifts
  as digits change. Small-caps labels use about half the old letter-spacing.
- **The Home Assistant panel is a 3-column tile grid** instead of stacked coloured lines: solar, battery and house
  load; inside, AC and bins. Monochrome line icons (Material Symbols Rounded), white values, 60% white labels, and
  one accent colour used only for alerts. kW values are rounded to one decimal. Rain collapses to "No rain
  expected" when there is none. Calendar text loses its bracketed codes and gains relative time ("· in 2 h"). A
  value whose entity has not changed for 15 minutes dims to 40% and shows how old it is.
- **Frosted glass instead of a flat black card.** The panel samples a pre-blurred copy of the current wallpaper at
  its own position, with a 12% hairline and a 24dp radius, and the dock sits on its own gradient. RenderEffect needs
  API 31 and this build targets 28 (Fire OS 7), so the blur is pre-computed off the main thread; until it exists the
  panel falls back to 55% black.
- **One hero banner replaces the tile row.** Live programmes, continue-watching and new-on-Plex now share a single
  wide banner above the dock, one at a time, with a source chip, the title or its clearlogo, one meta line and dots.
  It crossfades in 600 ms, drifts slowly inwards, changes every nine seconds, holds still while focused, and steps
  with Left/Right. Eight frames at most.
- **Dock focus is light, not a border.** The focused tile scales to 1.08, lifts 4dp with a soft shadow, and takes one
  sheen sweep in 170 ms; the heavy focus ring and its dark variant for pale icons are gone. Tiles share a 14dp radius.
- The app-name heading that used to float above the dock is gone; the banner carries the title instead.
- Wi-Fi reports `Link 720 Mbps` (or just the network name when the driver will not say), so it cannot be mistaken
  for the broadband speed. Guide end times are formatted on the TV in its own zone and 12/24-hour setting, and use
  the same format as the clock.
- Artwork is reused between runs, and a single failed image is retried on the next run without re-downloading
  the ones that worked.

### Added (testing)
- `tests/run.sh` runs 23 plain-JVM checks over the rules that are easy to get silently wrong: guide times converted
  from a UK and a New Zealand feed into the TV's zone, 12/24-hour formatting, calendar cleaning, relative times, kW
  rounding and the staleness threshold. No Gradle, no JUnit: the launcher has neither.

## 1.2 — 2026-10-28

### Added
- **A rotating "new on Plex" banner.** With `new_json_url` set, the keep-watching row opens with a two-slot wide card —
  hairline frame, larger logo, "NEW ON PLEX" chip — that crossfades through the newest movies and episodes in your Plex
  libraries every seven seconds. It holds still while focused, so OK always opens what is on screen, and titles the row
  is already showing are skipped rather than duplicated next to themselves.
- `tvhome_keep.py` now writes `tvhome_new.json` on the same run: five recent film releases (this year or last) plus
  five episodes that aired in the past 60 days, one card per series. Old titles being imported or backfilled are
  filtered out by release/air date, so the tile shows what is actually new rather than what Plex scanned last.
  `PLEX_NEW_MOVIES`, `PLEX_NEW_EPISODES`, `PLEX_NEW_DAYS` and `PLEX_NEW_LIBS` tune it. Artwork only downloads again
  when the list changes, so a quiet library costs a couple of API calls per run.

### Fixed
- `tvhome_keep.py` warns when `plex_url` or `ha_base_url` is missing from `secrets.yaml` instead of quietly falling
  back to `localhost:32400` / `homeassistant.local:8123` — the second one produced cards with titles but no artwork,
  because Fire OS could not resolve that name for the images.
- The two feeds race at startup; if the resume cards arrived first they kept their full count and slid under the
  weather panel once the banner appeared. The row is now trimmed to one resume card when the banner is present.

### Changed
- The keep row shows one resume card beside the banner: a two-slot card plus one 16:9 card is what fits in front of the
  weather panel. Without `new_json_url` the row is unchanged (up to five resume cards).

## 1.1.1 — 2026-10-28

### Fixed
- **Home went to Amazon's launcher after an update.** Android turns a package's accessibility services off when that
  package is updated, and Fire OS only attaches them again at boot, so the first Home press after an update landed on
  Amazon instead of the cover. `tools/firetv-install.sh` now reboots the TV when it finishes, the app re-arms the
  service from `MY_PACKAGE_REPLACED` where the system honours it, and the install docs say to reboot after a manual
  `adb install -r`. Both TVs were restored and verified after this change.

## 1.1 — 2026-10-28

### Added
- **The Home key now lands on a finished screen.** The cover the Home-key service paints while the launcher
  starts used to be a plain backdrop; it now reproduces the home screen — wallpaper, greeting and clock, weather
  panel, top-right pills and the dock band — so pressing Home no longer flashes an empty screen on the way in.
  The wallpaper is decoded ahead of time, so the press costs no hitch.
- Show logos inside the keep-watching cards. Plex and Netflix hand over a transparent PNG for the title, which is
  now what the card shows; our own text only stands in when there is none.
- A progress track under each card, inset from the rounded corners.
- Twelve new wallpapers: nature and landscape photography plus public-domain paintings (Turner, Whistler,
  Constable, Van Gogh). Credits for every file are in
  [`launcher/WALLPAPER-CREDITS.md`](launcher/WALLPAPER-CREDITS.md).
- This changelog.

### Changed
- **Keep-watching row rebuilt.** The old card was 200×62 dp — a 3.2:1 window onto 16:9 artwork, with the label, the
  show logo and the episode line stacked in the same 62 dp. It is now a 16:9 still with the logo inside it and the
  episode line underneath. This release also slims the card to 156 dp so the row reads as secondary to the app
  title.
- **The Inputs pill only appears where it can work.** It is shown when the device reports a real HDMI passthrough
  input, excluding ARC and Amazon's own inputs: the Cube has one, the Stick has nothing to switch to, so no pill.
- The dock tray and the info panel sit above the photo with elevation, and the app title fades instead of swapping
  when the name changes.
- All network traffic goes through one helper that enforces http(s), a byte cap, a decode-pixel cap and timeouts, so
  a bad URL in the Home Assistant JSON costs a card, not the launcher.
- Alert cards are gated behind `android.permission.DUMP`: only the TV's shell (ADB, which is what Home Assistant
  uses) and system apps can trigger one, so an installed app cannot spoof a doorbell. Payloads are length-capped,
  rate-limited, and brand images come from an allowlist.

### Fixed
- **Uninstall did nothing.** Holding OK → Uninstall closed the menu and left you where you were: Fire OS accepts the
  `ACTION_DELETE` intent from a third-party caller and then drops it, so the installer never appears. Uninstall now
  opens the app's own Settings page, where the Uninstall row works.
- The Home-key service no longer rewrites the accessibility list with our service alone; every other enabled service
  is preserved.
- Keep-watching captions had a drop shadow wider than the type itself, which smeared them into a double image.
- The keep-watching row no longer overflows: it is limited to the five cards that fit.
- Dock ↔ keep-watching focus is routed explicitly. The framework's focus search kept falling back to the top bar
  even with the next-focus ids set, and the ends of the row now hold instead of jumping rows.
- Uploads to the TV verify size and md5 before installing, so a truncated push can no longer leave the previous
  build installed while reporting success.

### Removed
- The eight NASA wallpapers; the slideshow is nature and art only now.

## 1.0

Initial public release.
