# What 2 Watch (beta 0.1)

Android app (phone + Fire TV / Google TV) that wraps the What 2 Watch web UI in a native shell.

## Get the APK without installing anything (GitHub does the build)
1. Make a free GitHub account, create a new **private** repository.
2. Upload everything in this folder (drag the *contents* in). The hidden `.github` folder must go too. If it didn't upload: in the repo choose Add file > Create new file, name it `.github/workflows/build.yml`, and paste in the file of the same name from this zip.
3. Open the **Actions** tab > "Build APK" > wait about 5 minutes for the green check (or click "Run workflow").
4. Open the finished run, download **What2Watch-APK** (a zip with `app-debug.apk` inside).

## Install
- **Phone:** copy the APK over, tap it, allow "install unknown apps" when asked.
- **Fire Stick:** Settings > My Fire TV > Developer options > turn on "Install unknown apps" for Downloader. Put the APK somewhere with a direct link (e.g. a GitHub release asset or your cloud storage), open it in Downloader, install. Find the app under Settings > Applications > Manage Installed Applications.
- **Onn / Google TV:** same idea with the Downloader app, or `adb install app-debug.apk`.

## Beta notes
- List and settings are stored on each device. Sync uses a shared "room code" through the free jsonblob.com service (anyone with the code can read and edit that list).
- Poster search needs a free TMDB key (Settings).
- Stremio episode auto-sync is not in this beta. Progress is tracked inside the app, and "Open on Stremio" launches the title when it has an IMDb ID.
