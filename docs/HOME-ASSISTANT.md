# Home Assistant integration (optional)

The launcher works on its own. With Home Assistant (HA) you also get an info and action panel, "keep watching" cards from Plex,
alert cards over any app, a sleep timer and a nightly reboot. Nothing on the TV holds a token: the TV only reads two small
JSON files that HA writes into its public `www` folder, and HA talks to the TV through its built-in
**Android Debug Bridge** integration.

```
HA automation --writes--> /config/www/tvhome.json -----> launcher polls every 15 s   (info and action panel + cover)
                                                              every 3 s while the panel is open
HA script     --writes--> /config/www/tvhome_keep.json -> launcher polls every 5 min (continue watching)
HA script     --writes--> /config/www/tvhome_new.json  -> same poll          (live now + new on Plex)
HA scripts    --adb broadcast--> TV ----------------------> alert card over whatever is playing
```

## 1. Connect the Fire TV to HA
Settings > Devices & services > Add > **Android Debug Bridge**: host = the TV's IP, device class = Fire TV, port 5555.
Give the TV a fixed IP (DHCP reservation outside the DHCP pool). Accept the "Allow USB debugging" prompt on the TV.
This gives `media_player.<name>` which the scripts below use. If the TV's IP changes, remove and re-add the entry.

## 2. Install the package
1. Copy `homeassistant/tvhome.yaml` to `/config/packages/tvhome.yaml` and make sure `configuration.yaml` has
   `homeassistant:` / `packages: !include_dir_named packages`.
2. Copy `homeassistant/tvhome_keep.py` to `/config/tvhome/tvhome_keep.py`. If you cannot reach
   the HA files, [`homeassistant/deploy/`](../homeassistant/deploy/DEPLOY.md) has the exact files
   and steps, including the Brisbane FTA guide line.
3. Edit the lines marked `CHANGE` in `tvhome.yaml` (your Fire TV entities, your weather / power sensors).
4. Developer tools > YAML > Check configuration, then restart HA once (a new `shell_command` needs a restart).
5. In the launcher config set `ha_json_url` to `http://<ha-ip>:8123/local/tvhome.json`, `keep_json_url` to
   `http://<ha-ip>:8123/local/tvhome_keep.json` and (optionally) `new_json_url` to
   `http://<ha-ip>:8123/local/tvhome_new.json`. For pressable chips, set `ha_action_url` to the action
   webhook below. Rebuild and reinstall.

## 3. The info panel (`tvhome.json`)
Keys (all optional; an empty or missing value hides that tile):

| key | example | shown as |
|---|---|---|
| `temp`, `feels` | `22`, `21` | 72sp temperature, condition and "feels" beside it |
| `solar`, `battery`, `house` | `3.2`, `72`, `1.4` | top row of tiles: kW (one decimal), %, kW; while producing, `solar` also prints beside the battery line as `☀ 3.2 kW` |
| `bat_power` | `1916` | signed watts: the battery mark is green charging, orange discharging, red below 20%; the words stay white |
| `car`, `car_charging` | `54`, `1` | an EV's charge after the house load on Home, the screensaver and the Tizen pills: `🦈 54%`, green with `⚡` while `car_charging` is 1, amber under 25%; empty hides it. `ages.car` dims it only after a day, since a car reports when it wakes |
| `inside`, `ac`, `ac_to` | `24.5`, `cool`, `20` | bottom row: indoor temperature, air-con state and its set temperature; "Air con cooling to 20°" on Home and the screensaver |
| `bins` | `General bins - out tonight` | "General" with `Tonight` / `Tomorrow` under it, in the one accent colour |
| `rain` | `Dry right now - 0.0 mm today` | one line; a dry forecast collapses to "No rain expected" |
| `next`, `next_at` | `Next: 6:30pm Training`, `1793239200` | one line, bracketed codes removed, "· in 2 h" from `next_at` |
| `wind`, `wind_unit`, `humidity` | `14`, `km/h`, `62` | one line: "14 km/h · 62% humidity" |
| `sunrise_at`, `sunset_at` | `1793239200` | one line: "Sunrise 6:12 AM · Sunset 6:12 PM", in the TV's 12/24-hour format |
| `energy_today`, `battery_left` | `46.7`, `8 h 38 m` | one line "46.7 kWh today · 9 h left", the runway rounded to whole hours |
| `self_powered` | `99` | the screensaver's line under the graph: "30.3 kWh today · 99% self-powered" |
| `car_left`, `car_range` | `06:45`, `59` | beside the car on the screensaver: "Full in 6 h 45 m" while it charges, otherwise "59 km electric" |
| `vacuum` | `cleaning` | a robot vacuum's state on the screensaver: Cleaning, Heading home, Paused, Needs help or Docked |
| `events` | `[{"when": "All week", "title": "School holidays"}, {"when": "5:00pm", "title": "Dinner"}]` | the day's events on the screensaver, those with the same `when` on one line, three lines at most; without it the saver shows `next` |
| `people`, `people_names` | `1`, `Matt` | last line: "Matt is home", "Matt & Caitlyn are home", "1 person home" - hidden when you have no person entities |
| `alert` | `Washing done` | one amber pill beside the greeting; bins due tonight make their own |
| `actions` | see "Quick actions" | up to four pressable chips in the sheet |
| `spark` | `[0, 0.4, 1.8, ...]` | solar kW, oldest first; the energy card's curve |
| `media_title`, `media_artist`, `media_art` | `Do I Wanna Know?`, `Arctic Monkeys · Lounge`, a URL | the now-playing card on the Tizen dashboard; empty hides it |
| `eth_mbps` | `1000` | the Ethernet pill's link rate, used only when the TV cannot read its own |
| `ages` | `{"solar": 2400}` | a value older than 15 minutes dims to 40% and its label becomes `40m ago` |

The panel is a frosted sample of the wallpaper, the values are white, the labels are white at 60%, and exactly one
accent colour (amber) is used - only where something needs attention (bins due, rain on the way, an action that is
on). Values in kW are rounded to one decimal place. The sheet polls every 15 seconds, and every **3 seconds while it
is open**; a changed temperature or energy figure pulses where it stands.

The sheet reads top to bottom: the large temperature, the action grid, one wide energy card (solar now, the day's
curve, battery and house), three larger tiles (inside, air con, bins), then the weather and calendar lines.

The weather line only appears once your snapshot sends `wind`, `humidity`, `sunrise_at` or `sunset_at`; the solar
line once it sends `energy_today`; the last line once it sends `people`. Nothing has to be there: a line
with no data hides itself. `bat_power` only colours the battery mark - without it the charge still shows, in white,
with a neutral mark. `people_names` is only used while it agrees with `people`, so a half-written snapshot can
never say somebody is in when they are not.

The sheet's content must fit a 1080p TV's 540dp of screen: it is measured to nothing if it grows past that, so extra
values belong in a line rather than in another row of tiles.

The screensaver reads the same snapshot. Under the clock it shows the outside temperature, condition and
inside temperature, then a row of battery percentage, solar output and house load, and under that the day's
generation and the battery's runway (`energy_today`, `battery_left`). The battery mark follows `bat_power`
exactly as it does on the home screen; the battery, solar and house values dim after 15 minutes, the weather
after an hour, and solar disappears at night rather than printing 0 kW. Any remote button leaves the saver.

**The screensaver as a dashboard.** Set `saver_title` in the launcher config for a heading, and `day_json_url` for a
small graph of the day in the right-hand corner. The file holds one figure in kW per ten minutes since midnight:

```json
{"date": "2027-01-02", "solar": [0, 0, 0.4], "house": [0.8, 0.7, 0.9]}
```

A file from another day, or none, hides the graph. Home Assistant's `statistics_short_term` table already has the
five-minute averages to fill it from. Between 22:00 and 06:00 (while "dim at night" is on) the saver shows only the
clock, the painting and any warning.

The Tizen dashboard ([tizen/](../tizen/README.md)) reads this same file and nothing else, so a sensor you add here
appears there without a second feed. It draws only what the snapshot carries and removes an element whose key is
empty — there is no demo data on screen.

The Ethernet pill names the network and its rate ("Ethernet · Link 1 Gbps"). Fire OS refuses the driver's
`/sys/class/net/<iface>/speed` file to apps and to the ADB shell alike, and its network capabilities advertise a flat
100 Mbps for every wired adapter, so the launcher also reads the USB adapter's ids: a Realtek RTL8153 (or an ASIX
AX88179) is a gigabit part, and the pill prints 1 Gbps instead of the 100 Mbps floor. `eth_mbps` is an optional
override for a firmware that reports only that floor and an adapter the ids do not know; a real sysfs rate or a
recognised gigabit part wins.

The same file feeds the cover screen shown right after you press Home.
Update speed is limited by your sensors (cloud inverter integrations often update every 5 minutes; local Modbus/MQTT is much faster).

### Quick actions
Set `ha_action_url` in the launcher config to one webhook. The snapshot may then carry up to four actions. The panel
draws them as a 2x2 grid. OK on a chip POSTs `{"id":"lights_lounge"}` to `ha_action_url`, then reads the snapshot
again. `active` tints the chip amber. Icons: `light`, `ac`, `garage`, `scene`, `lock`, `power`, `ps5`; an unknown
name gets the power mark. The launcher also adds a PS5 chip when `ps5_url` is set, so a profile with only that
webhook still has one action.

A ready-to-use four-chip set is Lights, Air con, Garage and PS5. The PS5 chip calls the existing PS5 webhook. Put this
in a new `/config/packages/tvhome_actions.yaml`:
```yaml
rest_command:
  tvhome_ps5_wake:
    url: "http://<ha-ip>:8123/api/webhook/<ps5-webhook-id>"   # the webhook your old PS5 button called
    method: POST
    payload: '{"id": "ps5"}'
    content_type: "application/json"
    timeout: 5

automation:
  - id: tvhome_actions
    alias: "TV home: panel actions"
    mode: queued
    max: 4
    triggers:
      - trigger: webhook
        webhook_id: tvhome_action_x7Rq2      # make up your own; must match ha_action_url
        allowed_methods: [POST]
        local_only: true
    variables:
      cmd: "{{ trigger.json.id | default('') }}"
    actions:
      - variables:
          # The three entities the chips control. CHANGE them to yours; the PS5 chip needs none.
          entity: "{{ {'lights_lounge': 'light.lounge', 'aircon': 'climate.lounge', 'garage': 'cover.garage'}.get(cmd, '') }}"
      - choose:
          # An id this panel never sends: log it and stop.
          - conditions: "{{ cmd not in ['lights_lounge', 'aircon', 'garage', 'ps5'] }}"
            sequence:
              - action: system_log.write
                data:
                  message: "TV home action: unknown id '{{ cmd }}'"
                  level: warning

          # Pressed before its entity id was edited: say what to fix, instead of an error in the log.
          - conditions: "{{ cmd != 'ps5' and not has_value(entity) }}"
            sequence:
              - action: persistent_notification.create
                data:
                  notification_id: "tvhome_action_{{ cmd }}"
                  title: "TV home: the {{ cmd }} chip is not set up"
                  message: >-
                    The chip points at {{ entity or 'no entity' }}, which Home Assistant does not have.
                    Edit /config/packages/tvhome_actions.yaml and set the real entity id.
          - conditions: "{{ cmd == 'lights_lounge' }}"
            sequence:
              - action: light.toggle
                target: {entity_id: "{{ entity }}"}
          - conditions: "{{ cmd == 'aircon' }}"
            sequence:
              - action: climate.toggle
                target: {entity_id: "{{ entity }}"}
          - conditions: "{{ cmd == 'garage' }}"
            sequence:
              - action: cover.toggle
                target: {entity_id: "{{ entity }}"}
          - conditions: "{{ cmd == 'ps5' }}"
            sequence:
              - action: rest_command.tvhome_ps5_wake
```
Add this block inside the existing `snap:` dictionary; keep the 12-space indent:
```yaml
            actions:
              - id: lights_lounge
                label: Lights
                sub: "{{ states('light.lounge') | title if has_value('light.lounge') else 'Not set' }}"
                icon: light
                active: "{{ is_state('light.lounge', 'on') }}"
              - id: aircon
                label: Air con
                sub: "{{ states('climate.lounge') | title if has_value('climate.lounge') else 'Not set' }}"
                icon: ac
                active: "{{ is_state('climate.lounge', 'cool') or is_state('climate.lounge', 'heat') }}"
              - id: garage
                label: Garage
                sub: "{{ states('cover.garage') | title if has_value('cover.garage') else 'Not set' }}"
                icon: garage
                active: "{{ is_state('cover.garage', 'open') }}"
              - id: ps5
                label: PS5
                sub: "Wake"
                icon: ps5
                active: false
```
**Deploy it:**
1. Copy the package to `/config/packages/tvhome_actions.yaml` and set the PS5 URL and the three entity ids in it.
2. Paste the `actions:` block into the existing `snap:` in `/config/packages/tvhome.yaml`, and set the same three
   entity ids there. The ids must match in both files: the map decides what a press does, the snapshot decides what
   the chip shows and whether it is amber.
3. In the launcher config set `ha_action_url` to the same webhook, for example
   `http://<ha-ip>:8123/api/webhook/tvhome_action_x7Rq2`.
4. Check the configuration (Developer Tools > YAML > Check configuration), restart Home Assistant, then look for
   "TV home: panel actions" under Settings > Automations. Without the restart the webhook is not registered, and
   Home Assistant still answers 200 to a webhook nobody is listening on, so the chip would do nothing with no error.
5. Rebuild and install the launcher on the TV, open the panel and press one chip. The snapshot is rebuilt every 15
   seconds, so the chip's own state can take that long to change; a second press in that window toggles the device
   back.

A chip whose entity is not set still shows its label; the missing state appears only in its accessibility text, and a
press creates a notification that names the line to edit. A webhook id is a secret, so keep the real one in the
launcher config and in `/config/packages`, not in a public repository. `local_only: true` accepts the TV's request
from the LAN.

Weather warnings suit `alert`. In Australia the Bureau publishes each live warning as a CAP file on its anonymous
FTP server (`ftp.bom.gov.au/anon/gen/fwo`, `ID<state>*.cap.xml`, free for personal use). A small script on a
ten-minute `shell_command` can keep the ones whose `AMOC-AreaCode` is your district, and a REST sensor can hand the
first unexpired one to `alert` as two or three words ("Storm warning": the pill is 180dp wide). Use `script.tv_alert`
with `kind: warn` for the severe ones.

`alert` is a one-off string for the amber pill beside the greeting. When it is empty, bins due tonight or today make
"Bins tonight" on their own. `spark` is optional: give it up to 96 solar kW values, oldest first, and the energy card
draws that curve. Without it the TV keeps its own one-minute samples for a rolling day and draws the last six hours.

## 4. Keep watching, live now and new on Plex
Add to `secrets.yaml` (never commit it):
```
plex_token: <your Plex token>
plex_url: http://<plex-server-ip>:32400
ha_base_url: http://<ha-ip>:8123
epg_urls: https://<provider>/epg.xml,https://i.mjh.nz/au/Brisbane/epg.xml    # optional, see "Live now"
```
Set both to an IP, not a hostname: `ha_base_url` becomes the address inside every image URL the TV downloads,
and Fire OS does not always resolve `homeassistant.local`. The script falls back to `http://localhost:32400` for Plex
and `http://homeassistant.local:8123` for HA when a key is missing, and prints a warning when it does.

[How to find a Plex token](https://support.plex.tv/articles/204059436-finding-an-authentication-token-x-plex-token/).
`tvhome_keep.py` picks the newest part-watched TV episode (library names via env `PLEX_LIBS`, default `TV Shows`) and a
part-watched movie; failing that it shows a "Live TV" card that opens TiviMate. Netflix does not expose watch history, so an
optional **manual** card is available: put `Title|Season line|netflix-title-id` into `input_text.tv_netflix_card`.

The same run writes `tvhome_new.json`: five recent film releases plus five episodes that aired in the last 60 days, one
card per series. It is deliberately not just "recently added" — a 1994 film imported this week or an old series being
backfilled stays out, because the banner is meant to show what is genuinely new.

### The hero banner
`new_json_url` and `keep_json_url` feed **one** wide banner above the dock, one title at a time, in this order: live
sport and films, then what you are part-way through, then what is new on Plex (eight at most, so it comes back round
in a little over a minute). Each frame carries its artwork, a source chip (`LIVE ON TIVIMATE`, `CONTINUE WATCHING`,
`NEW ON PLEX`), the title or its clearlogo, and a single meta line - `LIVE · 7AFL · Ends 10:24 AM` or
`PLEX · S1 · E1 · 13 min left` - with a slim progress bar when there is progress. It crossfades in 600 ms, drifts
slowly inwards for the whole dwell, changes every nine seconds, and **holds still while focused** so OK always opens
what you can see. Left/Right on the D-pad steps it by hand; the dots show where you are. Down goes to the dock, Up
comes back.

Set `new_json_url` to `http://<ha-ip>:8123/local/tvhome_new.json`. Optional env: `PLEX_NEW_LIBS` (comma-separated
section names; default every movie/show section), `PLEX_NEW_MOVIES` and `PLEX_NEW_EPISODES`. The list only downloads
artwork again when a title is added or removed, so a quiet library costs a couple of API calls per run.

### Live now
Put the XMLTV guides (the same URLs TiviMate uses) in `epg_urls`, comma separated, and live programmes join the head of
the banner: live sport first, then one film. List every guide you want: the IPTV guide and the Brisbane FTA guide
(`https://i.mjh.nz/au/Brisbane/epg.xml`). The M3U playlists only open the streams; these cards read the XMLTV guides,
so a guide that is not in `epg_urls` never appears here. Each frame gets a red **LIVE** chip and the meta line
`<channel logo> · until <time>`; OK opens TiviMate, at whatever channel it was last on — Android does not let another
app deep-link into TiviMate's player. The feed's caption carries the end time, written from the HA host's clock; the
feed also carries the epoch, and the launcher formats that in the device's own time zone and 12/24-hour setting when a
live caption is absent. A frame carries its end time, so the TV drops it once the programme has finished rather than
waiting for the next ten-minute refresh. If the guide has no still for a programme, the channel logo is shown contained instead of being
cropped to fill the space. The caption's channel name is the guide's logo too when one exists - `[7AFL] · until 21:39` -
so a live card is readable from across the room without reading a channel name; the text is still the fallback when
the guide carries no icon. A mark whose own pixels are near-black gets a light rounded plate behind it, because most
EPG logos are drawn for a white page and vanish on the card's glass.

What counts: sport categories (cricket, rugby, football/AFL, golf, racing, the US leagues) with a live tag, a "v" fixture
or a named sport, plus films in a Movie category. Replays, classics, highlights, countdowns and studio shows are
dropped, as are 24/7 filler channels, shopping and the empty "Stan Sport Event 12" placeholders. The same match on a
simulcast channel appears once: the fixture is reduced to its team names (common short forms and nicknames included),
so `Australia v BLACKCAPS` on Sky Sport and `AUS v NZL First Test Day 2` on Fox Cricket merge, and the meta names the
other channel (`Sky Sport 9 · also Fox Cricket · until ...`). A 15-minute window on both the start and the end keeps
two different fixtures with the same teams apart. `LIVE_COUNT` sets how many live cards are mixed in (default `10`, so the row can
show eight to ten channels when the guide has that many).

The guides are cached in `/config/.tvhome_epg/` and downloaded again only when the server says they changed; the iptv4u
guide is 11 MB, so that matters. Point `EPG_URLS` at a local file to try a guide before committing to it.

| setting | default | what it does |
|---|---|---|
| `PLEX_LIBS` | `TV Shows` | sections the keep-watching card may pick an episode from |
| `PLEX_COUNT` | `1` | how many episode cards to build |
| `PLEX_NEW_LIBS` | all movie/show sections | sections that feed the new-on-Plex tile |
| `PLEX_NEW_MOVIES` | `5` | film cards (released this year or last only) |
| `PLEX_NEW_EPISODES` | `5` | episode entries, one per series |
| `PLEX_NEW_DAYS` | `60` | an episode counts as new if it aired inside this many days |
| `LIVE_COUNT` | `10` | live programmes mixed in ahead of the new-on-Plex ones |
| `EPG_URLS` | `epg_urls` secret | guide URLs, if you would rather set them in the shell command |

## 5. Alerts over any app
```
service: script.tv_alert
data: {title: "Doorbell pushed", text: "Someone is at the front door", kind: doorbell, seconds: 10,
       image: "http://192.168.1.10:8123/local/tv_doorbell.jpg"}
```
`kind`: `doorbell` (red), `motion` (amber), `warn`, `info`. It shows on every Fire TV that is on, top right, with a countdown bar.
`image` is optional: a still the TV downloads and draws under the words. The card itself appears the moment the
script runs and the picture joins it a moment later, so a camera that is slow (or having a bad day) never delays
the doorbell. Any snapshot Home Assistant can serve works - a camera's still written to `/config/www/`, or a
still-image URL from an NVR - and leaving `image` out gives the text-only card.
The launcher needs the "display over other apps" permission (the install script grants it:
`adb shell appops set com.mihir.tvhome SYSTEM_ALERT_WINDOW allow`). Use it for doorbells, bins, finished washing, timers.
Only the TV's shell (ADB, which is what the command above uses) and system apps can send a card: the receiver in
`launcher/AndroidManifest.xml` requires `android.permission.DUMP`, which an ordinary installed app does not hold, so nothing
on the TV can spoof a card. If you have a sender that is not the shell and stops working, remove that attribute and rebuild.
Snapshots are downloaded with a size cap and shrunk to a sane resolution, and cards are rate-limited, so a stuck
integration cannot flood the screen or exhaust the TV's memory.
Brand badges (`brand: google`) need logo files you add yourself under `launcher/profiles/<name>/assets/brands/<brand>.png`.

## 6. Other helpers
- `script.tv_sleep_timer` (`tv`, `minutes`): turns a TV off after N minutes; running it again restarts the timer.
- Nightly reboot at 4am keeps a Stick snappy.
- Anything that sends an ADB command can use the TV: `androidtv.adb_command` with `am start -n <package>/<activity>` etc.

## Troubleshooting
- Panel empty: open `http://<ha-ip>:8123/local/tvhome.json` in a browser. 404 means the automation or shell command is not running
  (check the HA log for `write_tvhome`). Templates must use `base64_encode` (not `b64encode`), and templated shell commands
  need `sh -c '...'` to use pipes.
- Cards not updating: run `shell_command.tvhome_keep` from Developer tools > Actions and read the response. A line
  starting `warning: no plex_url` or `warning: no ha_base_url` means that key is missing from `secrets.yaml`.
- Cards show titles but no artwork (blank gradient, or the new-on-Plex banner with no still): the image URLs in the JSON
  point at a host the TV cannot reach. Check `ha_base_url` — it must be `http://<lan-ip>:8123`, not `homeassistant.local`.
- Alerts do nothing: the TV must be on and ADB connected (`media_player` not `unavailable`); check the overlay permission.
  The broadcast must come from the TV's shell (see section 5) — an app on the TV cannot send cards.
