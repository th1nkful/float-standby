# Float Clock

A bedside clock for the Pixel 8a, modelled on the "Float" face of iOS StandBy in its red Night
Mode. It runs as an Android screen saver (`DreamService`), so it appears by itself when the phone is
charging and idle, and also as an ordinary app.

No permissions, no network access, and no dependencies beyond Jetpack Compose.

## Install and set up

1. Install the APK: `adb install app-release.apk`, or open the file on the phone and allow the install.
2. Open **Float Clock**, tap the clock, then the cog, then **Set as screen saver**, and choose Float Clock.
   (Also under Settings > Display & touch > Screen saver.)
3. On the same screen, set **When to show** to **While charging**. With **While upright and charging**
   it won't start if the phone is lying down.
4. Still there, open **Low light mode** and turn off **Use Low Light mode**. Otherwise Android swaps
   this clock for its own, or turns the screen off, whenever the room is dark.

**Preview** on that screen shows it at once. After that, leave the phone charging and let the screen
time out.

If the always-on display or lock screen appears instead:

- The power button was pressed. It always skips the screen saver; only a timeout starts it.
- Low light mode is still on, or Restrict to wireless charging is on and the phone is on a cable.
- Bedtime mode or another mode is on. These can block screen savers.
- Float Clock was open as an app. It keeps the screen on, so the screen never times out.

Tap for a cog that opens the settings. Swipe up, press the power button, or unplug the phone to leave.

## Building

    ./gradlew :app:assembleRelease        # app/build/outputs/apk/release/app-release.apk
    ./gradlew :app:testDebugUnitTest

Needs JDK 21 and Android SDK platform 37.2.

Builds are signed with `sideload.jks` in the project root if it's there, and otherwise with your
debug key. The key isn't in the repository. Android only installs an update signed with the same key
as the installed copy, so to switch keys, uninstall the app first.

## Releasing

Raise `versionCode` and `versionName` in `app/build.gradle.kts`, commit, then push a matching tag:

    git tag v1.1 && git push origin v1.1

`.github/workflows/release.yml` tests, builds and signs the APK and publishes it as a release. It
needs one repository secret, `SIDELOAD_JKS_BASE64`, holding the output of `base64 sideload.jks`.

## Where things are

| File | Purpose |
| --- | --- |
| `clock/DigitGlyphs.kt` | The ten digit outlines |
| `clock/ClockLayout.kt` | Measured spacing and tilts, and the per-minute pose |
| `clock/DigitContact.kt` | Keeps neighbouring digits touching |
| `clock/ClockPalette.kt` | Colours, sampled from a Night Mode capture |
| `clock/FloatClock.kt` | Drawing and transitions, with Compose previews of known captures |
| `clock/ClockTime.kt` | The time: next-minute timer plus clock and timezone changes |
| `display/Brightness.kt` | Settings and room light to screen brightness |
| `display/Sensors.kt` | Light sensor, and the motion-to-wake sensors |
| `settings/` | Stored settings and the panel |
| `ClockScreen.kt` | Ties it together; shared by the two hosts below |
| `dream/ClockDreamService.kt`, `MainActivity.kt` | Screen saver and app |

## Design notes

**Digits.** Outlines were fitted to several captures of the real face. It uses its own cut of SF
Rounded, which no stock SF file matches, so tracing is closer than the font would be. No font is
included. No capture shows the feet of the 7 and 8, so those are completed by hand.

**Layout.** Across every capture, neighbouring digits overlap by 10% of their height, the gap at the
colon is 4.5%, and each digit is tilted by a whole number of degrees, up to 5. The clock picks new
tilts each minute.

Those boxes aren't always enough: a 7 is hollow under its arm where a 0 bulges. Where the shapes
themselves would overlap by less than 5%, the pair is moved closer.

**Breathing.** Between minutes each digit sways by about a degree and bobs slightly, at its own pace,
at about 15 frames a second. This is this app's own touch, not something measured from the original.
It can be turned off, and then nothing is redrawn between minutes.

**Brightness.** There are two separate controls. *Red intensity* changes the colour drawn. *Screen
brightness* sets `WindowManager.LayoutParams.screenBrightness`, which drives the panel itself. It
overrides adaptive brightness while the clock is showing and lapses when it leaves, so your own
setting is untouched. To go below the panel's minimum, lower the intensity as well. (Android's
"Extra dim" can't be controlled by apps.)

**Orientation.** Android ignores a screen saver's request for landscape. If the window comes up portrait, for
example with rotation lock on, the clock turns itself, using one accelerometer reading.

**Motion to wake.** Apps can't switch the display off while staying in charge of waking it, so the
clock instead goes fully black at minimum brightness; on this OLED, black pixels are off. It wakes
for a knock or movement of the table, a hand near the top of the screen, a light coming on, or a
tap. It can't see someone move across the room: that would need the camera. The sensors run only
while the clock is dark, and never if the setting is off. The accelerometer is then read 100 times
a second, as a knock is over too quickly for anything slower.
