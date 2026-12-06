# Shalat Remote

Infrared remote for the **Samsung UE40D5003BW** (2011 D-series LED TV) by RoseStudios.

The UE40D5003BW has no Wi-Fi or Ethernet, so the phone must have an **IR blaster**.
The app checks this when it starts and shows "IR ready" or "No IR" in the top bar.

## What's in it
- Remote page: power, source, mute, menu, guide, tools, D-pad with OK, return, info, exit, volume and channel rockers, channel list, pre-channel, and the A/B/C/D colour keys
- Numbers page: 0–9, TTX/Mix, Pre-Ch, and volume and channel keys
- More page: USB Media Play transport keys, TV/HDMI/Media.P inputs, P.Size, P.Mode, subtitles, sleep, and separate power on and power off codes
- Service menu (More page): one-tap sequences for Mute 1 8 2 Power, Info Menu Mute Power (both from standby) and Info + Factory (TV on)
- Hold-to-repeat on volume, channel, arrows and seek keys; vibration on press; 1–3 frames per press for range

## Protocol
Samsung32: 38 kHz carrier, address `0x07`, 4.5 ms / 4.5 ms header, bits sent LSB first as
`addr, addr, cmd, ~cmd`. Power = `0xE0E040BF`. Key codes are in `SamsungIr.kt`.

## Build
Push to GitHub. The **Build APK** workflow builds a signed release APK, which you can download
under the run's *Artifacts* section. You can also start it by hand from the Actions tab.
Requires Android 8.0+.
