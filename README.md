# What 2 Watch (beta 0.2)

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
