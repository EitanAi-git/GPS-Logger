# GPS Logger

Live site: https://eitanai-git.github.io/GPS-Logger/

A simple page that shows your phone's GPS position in real time. It can be installed as an app from Chrome (⋮ → Add to home screen → Install).

## Android app (APK)

Download: https://github.com/EitanAi-git/GPS-Logger/releases/download/latest-apk/GPS-Logger.apk

The app shows the same info as the site, plus the real satellites (count and one row per satellite with its signal strength), which a website can't access. It is rebuilt automatically on GitHub whenever the code in `android/` changes.

To install: open the downloaded file on your phone and allow installing from your browser/files app when Android asks.

## Tips

- Tap **Coordinates** to hide or show your location (coordinates, longitude and latitude).
- Tap **Speed** to switch between m/s and km/h.
- In the app, if GPS is still searching it shows a rough position from Wi-Fi/cell towers. "Last fix" says whether it came from GPS or Wi-Fi/cell.

## Reading the satellite rows (app only)

Example: `GpsSatellite0 SNR:31.0 GPS#12 USED`

- **GpsSatellite0** – just the row number in the list.
- **SNR:31.0** – signal strength (dB-Hz). 0 = not heard, under ~20 = weak, 20–30 = okay, 30–40+ = strong.
- **GPS#12** – which satellite: the system (GPS = USA, GLONASS = Russia, Galileo = Europe, BeiDou = China, QZSS = Japan, SBAS = accuracy helpers) and its number in that system.
- **USED** – the phone is using this satellite to calculate your position right now.

GPS needs at least 4 used satellites for a position. Indoors you may only see a few, so go outside or near a window.

## If the app shows no position

1. Settings → Apps → GPS Logger → Permissions → Location: **Allow only while using the app**, and turn **Use precise location** on.
2. Make sure Location is turned on in quick settings.
3. Check the status line: it says if permission was denied, location is off, or it's still waiting for GPS.

## Why the website can't show satellites

Browsers only give websites the final position (latitude, longitude, accuracy, altitude, speed, heading). Satellite count and signal strength are only available to Android apps, so the site shows N/A there.
