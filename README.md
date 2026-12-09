# ClickWheel

An iPod Classic style "now playing" screen for the Galaxy Z Flip 7 cover screen.
It shows and controls whatever is playing: Apple Music, Spotify, YouTube, YouTube Music, downloaded songs, podcasts.

## Controls

- **Center button:** play / pause
- **Bottom of the wheel:** play / pause
- **Left / right of the wheel:** previous / next song
- **MENU:** opens the app that is playing
- **Spin your finger around the wheel:** volume (clockwise = louder)
- **Small round button with three dots:** opens the color panel (10 color schemes, click sound on/off, keep screen on)

## Turning this folder into an app (no coding needed)

1. Make a free account at github.com and create a new **private** repository (call it `clickwheel`).
2. On the repository page, choose **Add file → Upload files** and drag in everything from this folder.
   Check that the `.github` folder is included (on a Mac it is hidden in Finder; press Cmd + Shift + . to show it).
   If it is missing, choose **Add file → Create new file**, name it `.github/workflows/build.yml`, and paste in the contents of that file.
3. Click **Commit changes**. GitHub now builds the app by itself (about 5 minutes). You can watch it on the **Actions** tab.
4. When it has a green tick, open the repository's **Releases** page on your phone and tap **ClickWheel.apk**.

## Installing on the phone

1. Open the downloaded **ClickWheel.apk**. If asked, allow your browser or My Files to install unknown apps.
   Play Protect may warn that it doesn't know the app; choose to install anyway.
2. Open ClickWheel with the phone unfolded and press the center button. Switch on access for ClickWheel.
   - If Android says it is a **restricted setting**: go to Settings → Apps → ClickWheel → ⋮ (top right) → **Allow restricted settings**, then try again.
3. Put it on the cover screen: Good Lock → MultiStar → I ♡ Galaxy Foldable → Launcher Widget → tick ClickWheel.
4. Close the phone, open the MultiStar launcher widget on the cover screen and tap ClickWheel.

## Updating

Change any file on GitHub and commit. A new build appears on the Releases page, and it installs over the old one.
