# Deploy the updated TV feed to Home Assistant

I could not log in to `192.168.1.248`: SSH asks for a key or password, SMB has no share, and the
HA API returns 401. Use one of the ways below. The files are in this folder.

## Files to apply

1. `tvhome_keep.py` -> `/config/tvhome/tvhome_keep.py`
2. Add the Brisbane guide to `/config/secrets.yaml` (see `secrets-snippet.yaml`).

If `epg_urls` already exists, add the Brisbane URL inside the same quotes:

```yaml
epg_urls: "https://i.mjh.nz/au/Brisbane/epg.xml,https://your-existing-iptv-guide.example/epg.xml"
```

Keep the existing IPTV guide. The script reads both guides. The M3U playlists only open the
streams; these cards read the XMLTV guides.

## Way A: File editor (easiest)

1. Settings > Add-ons > Add-on store > **File editor** > Install > Start > Open Web UI.
2. Open `/config/tvhome/tvhome_keep.py`. Select all, paste the contents of `tvhome_keep.py`, save.
3. Open `/config/secrets.yaml`. Add the `epg_urls` line, or append the Brisbane URL to the
   existing line. Save.
4. Developer tools > Services > `shell_command.tvhome_keep` > **Call service**.
5. Open `http://192.168.1.248:8123/local/tvhome_new.json` and look for FTA channels.

No HA restart is needed for the Python file. Restart only if you change `tvhome.yaml`.

## Way B: Samba share

1. Settings > Add-ons > **Samba share** > Install.
2. Configuration: set `username` and `password`; keep the `config` share enabled; Start.
3. On Windows, run `copy-to-ha.ps1` in PowerShell. It asks for the Samba password and copies
   `tvhome_keep.py` to `config\tvhome\`.
   Or open `\\192.168.1.248\config` and copy the file by hand.
4. Edit `config\secrets.yaml` with a UTF-8 editor and add the `epg_urls` line.
5. Run the service as in Way A.

## Way C: Terminal & SSH add-on

1. Open the add-on's terminal.
2. `nano /config/tvhome/tvhome_keep.py`, paste the file, save.
3. `nano /config/secrets.yaml`, add the line, save.
4. Run the service as in Way A.

## What the new script does

- Merges simulcasts of one fixture from different channels. It uses team aliases and merges
  slots that overlap within 15 minutes, and the caption names the other channel.
- Reads every guide in `epg_urls`. The Brisbane FTA guide adds 7, 9, 10, ABC and SBS.
- Keeps the Plex cards and the new-on-Plex tile as before.

## Check

- `curl http://192.168.1.248:8123/local/tvhome_new.json` needs no token. Look for `"channel":"7"`,
  `"9"`, `"10"`, `"ABC"` or `"SBS"` while those channels have a programme.
- The TV polls every 5 minutes. The live card should show FTA channels, and a simulcast should
  say `also` in its caption.
