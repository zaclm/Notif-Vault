<div align="center">

<img src="docs/icon.png" width="96" height="96" alt="Notif Vault icon" />

# Notif Vault

**An Android app that keeps a searchable history of your notifications — including the messages people delete after sending them.**

![Android](https://img.shields.io/badge/Android-6.0%2B-3DDC84?logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Java-no%20libraries-orange)
![APK size](https://img.shields.io/badge/APK-~90%20KB-blue)
![No internet](https://img.shields.io/badge/Internet%20permission-none-brightgreen)
![Languages](https://img.shields.io/badge/UI-EN%20%7C%20FR%20%7C%20AR-7C9CFF)
![License](https://img.shields.io/badge/License-GPL--3.0-blue)

</div>

---

## Watch the video

[![Watch the Notif Vault video: 88 seconds, with sound](docs/ad-thumbnail.jpg)](docs/notif-vault-ad.mp4)

*Click the picture to play the 88-second tour: setup, history, deleted messages, search, backup and privacy.*

## What it does

A notification disappears the moment you swipe it, the sender deletes the message, or the app
clears it. Notif Vault quietly saves every notification from the apps **you** choose, so you
can scroll back, search it, and read what was there — even after it's gone.

| | |
|---|---|
| **App picker** | Choose exactly which apps to record, or flip one switch to record them all |
| **Full history** | Every notification as a card: app, sender, conversation, time, full text and image |
| **Deleted messages** | Chat messages are saved the instant they arrive, so a "deleted for everyone" message stays readable — and gets flagged |
| **Images** | Big notification pictures, photo previews and contact photos, whenever Android provides them |
| **Search & filters** | Full-text search, plus filters by app, date range, deleted-only and with-images |
| **Backup & export** | CSV export (opens in Excel, Arabic included) and full ZIP backups with images you can restore |
| **Auto-delete** | Clear entries older than 7, 30, 90 or 365 days — or keep everything forever |
| **Private by design** | No internet permission at all. Nothing can leave your phone |

## How it reads your notifications

Notif Vault registers as a **notification listener** (`NotificationListenerService`) — the same
system API used by smartwatches and car dashboards. Once you grant access, Android hands it a
copy of each notification as it is posted.

**Chat apps (WhatsApp, Messenger, Telegram, Instagram…)** — these post a single notification per
conversation that contains the last few messages (`MessagingStyle`). Notif Vault splits that
bundle apart and stores **each message as its own entry**, with its sender, conversation and
original timestamp. Re-posts of the same conversation never create duplicates.

**Every other app** — the title, the expanded ("big") text or inbox lines, and the sub-text are
saved as one entry. Identical re-posts within 30 minutes are ignored, so progress updates
and repeated alerts don't flood your history.

**Ongoing notifications** (music players, downloads, navigation) are skipped by default.

## Catching deleted messages

When someone deletes a message they sent, the chat app quietly re-posts its notification
without that message. Because Notif Vault already saved it, the text stays in your history.

It also compares each update with the previous one: if a message disappears from the **middle**
of the list (rather than simply scrolling off the top as newer messages arrive), it gets a
red **"Deleted by sender?"** tag. Use the **Deleted** filter to see only those.

> The tag is a strong hint, not proof — an app can also drop a message for its own reasons.
> Messages you never received a notification for (muted chats, chat open on screen) can't be
> captured.

## Images

| Image | Saved? |
|---|---|
| Big picture in an expanded notification | ✅ |
| Contact / group photo (large icon) | ✅ — stored once per conversation |
| App icon | Shown live from the installed app, not stored |
| Photos inside chat messages | Only if the sending app lets other apps open them — WhatsApp usually doesn't |

Images are downscaled to 1600 px and kept in the app's private storage.





## Install

Notif Vault isn't on the Play Store — install the APK directly:

1. Download **`NotifVault.apk`** from the [**Releases**](../../releases) page.
2. Open it on your phone. If asked, allow your browser or file manager to **install unknown apps**.
3. If **Play Protect** shows a warning, tap **More details → Install anyway**.
   *(If there's no such button: Play Store → profile → Play Protect → ⚙ → turn off
   "Scan apps with Play Protect", install, then turn it back on.)*
4. Open Notif Vault → **Enable access** → switch **Notif Vault** on.
   *(Android 13+: if it says "Restricted setting", go to Settings → Apps → Notif Vault → ⋮ →
   **Allow restricted settings**, then try again.)*
5. Tap **Pick apps** and tick the apps you want to keep.

That's it — new notifications from those apps now appear in the history.

## Keep it recording (important)

Many phones stop background apps to save battery — and a stopped app records nothing.
Open **⚙ Settings → Keep it running** in Notif Vault: every step below has a button there
that jumps to the right screen.

### Samsung (Galaxy, One UI)

1. **Battery → Unrestricted** — *Settings → Apps → Notif Vault → Battery → **Unrestricted***
2. **Never sleeping apps** — *Settings → Battery (or Device care → Battery) → Background usage
   limits → **Never sleeping apps** → **+** → Notif Vault*
3. On the same screen, turn off **Put unused apps to sleep**
4. *(Optional)* Open **Recents**, tap the Notif Vault icon above its card → **Keep open**

> Samsung's menu names change slightly between One UI versions. If you can't find a step,
> search for "sleeping apps" in the Settings search bar.

### Xiaomi, Redmi, Poco (MIUI / HyperOS)

1. **Autostart** → on
2. **Battery saver** → *No restrictions*
3. **Lock the app in Recents** — open Recents, long-press (or pull down) the Notif Vault card, tap the lock

### Oppo, Realme, OnePlus, Vivo, Huawei, Honor

Look for the same three things under *Settings → Apps → Notif Vault*: **Auto-launch / Autostart**
on, **Battery** set to *Unrestricted / Allow background activity*, and lock the app in Recents.

**Still missing notifications?** Use **Settings → Restart recording** in the app, or turn
Notif Vault's notification access off and on again.

## Settings

| Setting | Default | What it does |
|---|---|---|
| Apps to keep | none | Which apps are recorded |
| Record all apps | off | Ignore the list and record every app |
| Ignore ongoing notifications | on | Skip music, downloads and other persistent notifications |
| Save images | on | Keep pictures and contact photos |
| Auto-delete old entries | never | 7 / 30 / 90 / 365 days |
| Export as CSV | — | Text-only spreadsheet of your whole history |
| Full backup (ZIP) | — | History + images in one file |
| Restore a backup | — | Imports a ZIP backup, skipping anything already saved |
| Restart recording | — | Forces Android to reconnect the listener |
| Delete all history | — | Wipes every entry and image (asks first) |

**Tip:** long-press any card to delete it; tap it for the full text with **Copy** and **Share**.

## Languages

The interface follows your phone's language: **English**, **Français** and **العربية**
(with full right-to-left layout).

## Privacy

- The app **does not request internet access**, so it physically cannot upload anything.
- Everything lives in the app's private storage (SQLite database + an image folder).
- No analytics, no ads, no account, no third-party libraries.
- Backups are only created when you export one, to a location you pick.
- Uninstalling the app deletes all saved notifications.

## Notes & limitations

- **Android only.** iOS doesn't allow any app to read other apps' notifications.
- Only notifications that arrive **after** you grant access are saved.
- What gets saved depends on what each app puts in its notification — some apps show
  "New message" instead of the actual text when their privacy setting is on.
- Not affiliated with WhatsApp, Meta, Google or any app it records.

## Build from source

No Android Studio or Gradle needed — the app is plain Java with no dependencies and builds
with the stock Android SDK tools. On Ubuntu/Debian:

```bash
sudo apt install android-sdk-platform-23 android-sdk-build-tools apksigner zipalign default-jdk-headless
git clone https://github.com/zaclm/Notif-Vault.git
cd Notif-Vault
./build.sh        # → NotifVault.apk
```

`build.sh` runs `aapt → javac → dx → zipalign → apksigner`. On first run it creates your own
signing key: `release.keystore` plus `keystore.properties` (its password). Both are git-ignored
and must never be committed. Back them up: Android only installs updates signed with the same
key, so losing them means users have to uninstall before updating.

## Project structure

```
AndroidManifest.xml          App manifest — listener service, activities, permissions
build.sh                     Gradle-free build script (aapt, javac, dx, zipalign, apksigner)
src/com/zac/notifvault/
  NotifListener.java         Receives notifications, splits chat messages, detects deletions
  Db.java                    SQLite storage, queries and cleanup
  Images.java                Saves notification images, async thumbnail loading
  MainActivity.java          History list, search and filter chips
  DetailActivity.java        Full view of one notification — copy, share, delete
  AppPickerActivity.java     Choose which apps to record
  SettingsActivity.java      Options, Xiaomi helpers, backup/restore
  Backup.java                CSV export, ZIP backup and restore
  Cleanup.java               Auto-delete and orphaned-image removal
  Prefs.java                 Settings storage
  Ui.java                    Code-built dark UI components
  BootReceiver.java          Reconnects the listener after a reboot or update
res/
  values/ values-fr/ values-ar/   English, French and Arabic strings
  drawable-*/                     Launcher icon
docs/                        README images and the promo video
LICENSE                      GNU GPL v3.0
```

**Permissions used:** notification access (granted by you in Android settings) and
`RECEIVE_BOOT_COMPLETED` (reconnect after a reboot). That's all — no internet, storage,
contacts, location or battery-exemption permissions.

## License

Notif Vault is free software, released under the **[GNU General Public License v3.0](LICENSE)**.

You may use, study, change and share it. If you distribute a modified version — including
publishing it in an app store — you must release your source code under the same license.

The **Notif Vault name and icon** are not covered by the license: please use a different name
and icon for your own builds.
