# What 2 Watch (beta 0.6)

## Updating your GitHub repo
1. Upload everything in this folder over the existing files (Add file > Upload files), including `app/w2w-debug.keystore` and the `.github` folder (or edit `.github/workflows/build.yml` by hand and paste in the new one). Commit.
2. **Make the repository public** (Settings > General > Danger Zone > Change visibility). Private repos make the Fire Stick unable to download, because it can't log in. The app contains no secrets.
3. Open the Actions tab and wait for the green check. The APK now appears under **Releases** (right side of the repo's main page).

## Download on the Fire Stick (Downloader app)
Enter this link (swap in your username and repo name):
`https://github.com/YOURNAME/YOURREPO/releases/latest/download/What2Watch.apk`
It always points at the newest build.

## First update only
This build is signed with a fixed key, so future builds install right over it and keep your data. Builds from before this one used a different key, so uninstall the old What 2 Watch once before installing this one.

## Notes
- Sync uses a free shared service (jsonblob.com). Anyone with your sync code can edit your list.
- Stremio progress sync uses Stremio's unofficial web API and may break if they change it.

## If "Create a code" fails: set up your own free sync server (about 5 minutes)
The default shared service can block requests. A free Firebase database is dependable and also gives short codes like `K7QM-4TXP-2HNA`.
1. Go to console.firebase.google.com, sign in with a Google account, click **Create a project** (any name, turn analytics off).
2. Left menu: **Build > Realtime Database > Create database**. Pick any location, choose **locked mode**, then Enable.
3. Open the **Rules** tab, replace everything with the text below, and click **Publish**:
   `{"rules":{"rooms":{"$room":{".read":true,".write":true}}}}`
4. On the **Data** tab, copy the address at the top (looks like `https://yourname-default-rtdb.firebaseio.com`).
5. Paste it between the quotes in `app/src/main/assets/config.js` in your GitHub repo (pencil icon > edit > commit). The next build has it built in for every device.
   (Or paste it into Settings > Sync server on each device.)
Nobody can list your rooms; only someone with your full code can open your list.

## YouTube icons
Paste a YouTube channel link (for example `https://www.youtube.com/@name`) when adding or editing a title and the channel icon is fetched automatically. Video links get their thumbnail. Titles without a link get a best-effort icon search.

## Syncing devices (no accounts, no internet)
Every device runs a tiny private sync service while the app is open. Open **Sync** on each device:
1. Each device shows its own code, like `50-K7QM4T`.
2. On the other device type that code under "Connect to another device" and press Connect.
3. They now merge their lists whenever both are on the same Wi-Fi with the app open (on open, every minute, and shortly after any edit). Edits made while away merge when you are home.
Tips: keep both devices on the same Wi-Fi (not a "guest" network, which often blocks devices from seeing each other). In your router you can reserve a fixed address for the Fire Stick so its code never changes. If a code stops working after a router restart, open Sync on that device and use its new code.
The online sync options remain under "Online sync (advanced)".

## Typing on TV
On Fire TV / Google TV the app uses its own built-in keyboard (press OK on a text box). Settings > Typing on TV can switch back to the system keyboard.

## Performance on Fire TV sticks
The app switches on "Performance mode" automatically on TVs (Settings > Performance mode to change it). It turns off the animated star background, shadows, blur and slide animations, and scrolls instantly. If it is still slow, open Settings, scroll to the bottom, and note the "Browser engine" line, then tell me what it says along with your Fire Stick model.

## In-app updates
Menu (swipe from the left, press Left on the remote, or press the remote's Menu button) > Check for updates. The app asks GitHub for your latest release and, if its build number is higher than the installed one, downloads and opens the installer. Your repository name is filled in automatically by the build. The first time, Android asks you to allow installs from What 2 Watch (Fire TV: Settings > My Fire TV > Developer options > Install unknown apps > What 2 Watch). Version 0.6 itself must be installed manually once; later versions can update from inside the app.

## Remote control
Hold Up/Down to scroll continuously. Menu opens the side menu, Play/Pause spins, Fast-forward/Rewind jump a page. Back twice exits the app. On TVs text boxes use the system keyboard; if it ever fails to appear, Settings > Typing on TV > Built-in keyboard (backup).
