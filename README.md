<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/emberr-logo-light.svg" />
  <img src=".github/assets/emberr-logo-dark.svg" width="96" alt="Emberr logo" />
</picture>

# Emberr: Private Workspace

Emberr is a 100% open-source, offline-first, privacy-focused notes and productivity app. It combines a **block-based editor, tasks, reminders, and a calendar** in one place, with your data stored on your device by default.

> **Beta:** Emberr is still in beta. Expect some rough edges and occasional bugs.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/readme-preview-dark.png" />
  <img src=".github/assets/readme-preview-light.png" width="100%" alt="Emberr on a laptop and a phone" />
</picture>

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%257B%2522id%2522%253A%2522com.emberr%2522%252C%2522url%2522%253A%2522https%253A%252F%252Femberr.app%252Fdownload%2522%252C%2522author%2522%253A%2522Emberr%2522%252C%2522name%2522%253A%2522Emberr%2522%252C%2522additionalSettings%2522%253A%2522%257B%255C%2522customLinkFilterRegex%255C%2522%253A%255C%2522Emberr-android%255C%255C%255C%255C.apk%2524%255C%2522%252C%255C%2522versionExtractWholePage%255C%2522%253Atrue%252C%255C%2522versionExtractionRegEx%255C%2522%253A%255C%2522Version%2520(%255C%255C%255C%255Cd%252B%255C%255C%255C%255C.%255C%255C%255C%255Cd%252B%255C%255C%255C%255C.%255C%255C%255C%255Cd%252B)%255C%2522%252C%255C%2522matchGroupToUse%255C%2522%253A%255C%25221%255C%2522%252C%255C%2522versionDetection%255C%2522%253Atrue%257D%2522%257D"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="60" /></a>

<a href="https://x.com/emberr_app"><img src="https://img.shields.io/badge/Follow_on_X-000000?style=for-the-badge&logo=x&logoColor=white" alt="Follow Emberr on X" height="32" /></a>
<a href="https://www.reddit.com/r/Emberr/"><img src="https://img.shields.io/badge/Join_r%2FEmberr-FF4500?style=for-the-badge&logo=reddit&logoColor=white" alt="Join r/Emberr on Reddit" height="32" /></a>
<a href="https://emberr.app/donate"><img src="https://img.shields.io/badge/Donate-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=white" alt="Donate to Emberr" height="32" /></a>

### Why I Built This

Why spend months building this when apps like Notion and Obsidian already exist? Honestly, I just got annoyed.

Most of the popular apps are closed-source, so who knows what they're doing with your data. The open-source ones are cool, but Linux and Android always feel like an afterthought. On top of that, a lot of them are just clunky, slow, and look old.

I started Emberr as a side project to learn more about backend systems and mess around with full-stack stuff. But mainly, I just wanted an app for myself - something private, clean, and fast on the devices I actually use every day.

Figured I might as well share it. If you're also tired of ugly UIs, privacy headaches, or getting ignored as an Android or Linux user, please give Emberr a shot.

## Features

- Block-based editor: checklists, tables, databases, canvases, logins with a password generator, a movie and show watchlist, a reading list for books, and more
- Attach images, documents, and voice notes to any note
- Spaces to keep different parts of your life (work, personal, school) separate
- Daily notes for your thoughts and tasks
- Built-in calendar and reminders, with all-day and repeating events you can drag to move or resize
- People, with assigned tasks, their details, imported from your phone or a .vcf file
- Import notes from Markdown, Obsidian, etc
- Split view on desktop, with up to 4 notes side by side
- 13 color themes, paper texture, interface scale from 80% to 200%, and 18 languages
- Android home screen widgets and App Lock
- Mobile to desktop sync (your data is encrypted and signed, even on public Wi-Fi)
- Self-host your data on your own server (the data is encrypted on the server)
- AI is off by default. If you want it, you can run a local model on your device or use your own API key
- No trackers, no ads, no sharing data to third parties

## Roadmap

### Short term

- UI / UX and performance improvements
- Keyboard shortcuts for the desktop app
- Support for ARM based desktops
- Improved Kanban and gallery views for the database block
- Autofill for the credentials block
- Improved local AI
- Code cleanup

### Long term

- Online account with cloud backup (end to end encrypted, of course)
- Make each note shareable on the web
- Share the same note, folder, or space with other users
- Support for community plugins (if this project gets many users) (2027/28)
- Release for iOS and macOS (if I'm not broke TT) (2027/28)

## Platforms

Android, Linux and Windows for now.
## Tech Stack

- **UI:** Compose Multiplatform (Android & Desktop)
- **Language:** Kotlin, with Coroutines and Flow for async work
- **Local storage:** Room (KMP) for app data, SQLDelight for the AI search index, SQLCipher for database encryption on Android, plain SQLite on desktop
- **Dependency injection:** Koin
- **Networking:** Ktor
- **On-device AI:** llama.cpp based local inference (via llamatik)

## Installation

Every file of the latest release, with its size and SHA-256 checksum, is on the [download page](https://emberr.app/download).

### Android

**Option 1: Google Play**

Install [Emberr: Private Workspace](https://play.google.com/store/apps/details?id=com.emberr) from the Google Play Store and get updates there like any other app.

If you already have the APK installed, it updates in place, so no data will be lost.

**Option 2: Download the APK**

Download [Emberr-android.apk](https://downloads.emberr.app/latest/Emberr-android.apk) and open it on your phone to install it. Android may ask you to allow installing apps from your browser.

**Option 3: Obtainium**

Emberr can be tracked and auto-updated with [Obtainium](https://github.com/ImranR98/Obtainium):

1. On your phone, tap the **Get it on Obtainium** badge at the top of this page, or **Add to Obtainium** on the [download page](https://emberr.app/download).
2. Obtainium opens with Emberr already set up. Tap **Add** and it will install the latest release and keep it updated.

### Linux

**Option 1: Tarball (recommended, adds Emberr to your app menu)**

Download [emberr-x86_64.tar.gz](https://downloads.emberr.app/latest/emberr-x86_64.tar.gz), then run:

```sh
cd ~/Downloads
tar -xzf emberr-x86_64.tar.gz
./emberr-*-x86_64/install.sh
```

It installs for your user only, with no root needed. To remove it, run `uninstall.sh` from the same extracted folder.

**Option 2: AppImage (one file, nothing to install)**

Download [Emberr-x86_64.AppImage](https://downloads.emberr.app/latest/Emberr-x86_64.AppImage), then run:

```sh
cd ~/Downloads
chmod +x Emberr-x86_64.AppImage
./Emberr-x86_64.AppImage
```

### Windows

Download [Emberr-Setup-x86_64.exe](https://downloads.emberr.app/latest/Emberr-Setup-x86_64.exe) and run it.

The installer isn't code-signed yet, so Windows may show "Windows protected your PC". Click **More info**, then **Run anyway**.

### Updates

In-app updates are available for Linux and Windows. On Android, Emberr checks for new versions and opens the release page, or you can let Google Play or Obtainium handle updates.

### Build from source

1. Clone the repository: `git clone https://github.com/emberr-app/Emberr.git`
2. Open the project in Android Studio and let Gradle sync.
3. Run `./gradlew :app:assembleDebug` to build the APK, or `./gradlew :shared:run` to start the desktop app.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) if you would like to help out. Bugs and ideas are welcome on [GitHub issues](https://github.com/emberr-app/Emberr/issues) or [r/Emberr](https://www.reddit.com/r/Emberr/).

## License

Emberr is licensed under the GNU Affero General Public License v3.0. See [LICENSE](LICENSE) for details.


Made by - [Benny](https://github.com/benny10ben)
