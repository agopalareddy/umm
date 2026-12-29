# Umm

![Umm on a phone: the keyboard listening, the home screen with usage stats, the Account page, and the dark theme](docs/screenshots/banner.png)

[![Latest release](https://img.shields.io/github/v/release/agopalareddy/umm?include_prereleases&label=download)](https://github.com/agopalareddy/umm/releases/latest)
[![CI](https://github.com/agopalareddy/umm/actions/workflows/ci.yml/badge.svg)](https://github.com/agopalareddy/umm/actions/workflows/ci.yml)
[![License: PolyForm Noncommercial 1.0.0](https://img.shields.io/badge/license-PolyForm%20Noncommercial-blue)](LICENSE.md)
[![Android 10+](https://img.shields.io/badge/Android-10%2B-3ddc84)](#dependencies)
[![standard-readme compliant](https://img.shields.io/badge/readme%20style-standard-brightgreen.svg)](https://github.com/RichardLitt/standard-readme)

A voice typing app for Android and Linux desktop that types a cleaned-up version of what you say, using your own OpenRouter key.

Switch to Umm in any text field and talk. Filler words, false starts, and self-corrections come out; lists become
bullets in email; Hinglish stays Hinglish. It is named after the filler word it deletes.

## Table of Contents

- [Background](#background)
- [Install](#install)
  - [Android](#android)
  - [Linux](#linux)
  - [Dependencies](#dependencies)
  - [Updating](#updating)
- [Usage](#usage)
  - [Floating button](#floating-button)
- [Sync](#sync)
- [How it works](#how-it-works)
- [Privacy](#privacy)
- [Building from source](#building-from-source)
- [Maintainers](#maintainers)
- [Contributing](#contributing)
- [License](#license)

## Background

I wanted the voice typing that Wispr Flow and Gboard's Rambler offer, on my own terms: paid per use, on any
recent Android phone, with a say in which models do the work.

**You pay for what you use, and you can cap it.** Umm runs on your own [OpenRouter](https://openrouter.ai)
account, so there is no subscription. In testing, a short dictation cost about $0.0004
(`gpt-4o-mini-transcribe` plus `gemini-3.5-flash-lite`). At 100 dictations a day, that is roughly $1.20 a month,
compared with $15 a month for [Wispr Flow Pro](https://wisprflow.ai/pricing). You can set a hard monthly credit
limit on your OpenRouter key, and Umm shows what you have spent this month on its API keys page.

**It runs on phones the alternatives don't.** Umm needs Android 10 or newer. Gboard's Rambler is currently
[limited to the Pixel 11 series](https://support.google.com/gboard/answer/17468539), and Wispr Flow for Android
[needs Android 13](https://www.eesel.ai/blog/wispr-flow-pricing).

**Nothing goes through an Umm server.** There isn't one. Audio goes from your phone to OpenRouter and the model
provider it routes to, using your key.

**You choose how much it rewrites.** Four cleanup levels (Raw, Light, Formatted, Polished), set per app category.
Messaging defaults to Light, email and notes to Formatted, and you can move any app between categories from the
keyboard itself.

**It handles quiet speech and mixed languages.** Double-tap the mic to keep recording through pauses or a
whisper. Mixed speech such as Hinglish is kept as spoken, never translated, in Latin or native script per category.

**You can read and change the code.** The models Umm uses are listed in
[`models/recommended.json`](models/recommended.json) and update daily from this repository, so better models reach
every install without a new release.

## Install

### Android

Download the latest `umm-<version>.apk` from [Releases](https://github.com/agopalareddy/umm/releases/latest) on
your phone, open it, and allow installs from your browser or files app when Android asks.

Or install it from a computer with USB debugging on:

```bash
adb install umm-<version>.apk
```

Then open Umm and follow the three setup steps: enable the keyboard, allow the microphone, and connect OpenRouter.
"Connect with OpenRouter" signs you in and creates a key for Umm; you can also paste a key you already have.

### Linux

Download the package for your distribution from [Releases](https://github.com/agopalareddy/umm/releases/latest):

- **Tarball (`.tar.gz`):** Extract the release tarball and run the included installer:
  ```bash
  tar -xzf umm-<version>-linux-x86_64.tar.gz
  cd umm-<version>
  ./install.sh                # installs to ~/.local for the current user
  sudo ./install.sh --system  # or system-wide to /opt/umm
  ```
  To uninstall, run `./uninstall.sh` (or `sudo ./uninstall.sh --system`).
- **Debian / Ubuntu (`.deb`):**
  ```bash
  sudo apt install ./umm_<version>_amd64.deb
  ```
- **Fedora / RHEL (`.rpm`):**
  ```bash
  sudo dnf install ./umm-<version>.x86_64.rpm
  ```
- **Flatpak:**
  ```bash
  flatpak install --user io.github.agopalareddy.Umm.flatpak
  ```
- **Arch Linux (AUR):**
  An `umm-bin` package will be available in the AUR soon. Until then, build and install using the PKGBUILD in `packaging/aur/umm-bin/`:
  ```bash
  cd packaging/aur/umm-bin
  makepkg -si
  ```

### Dependencies

- **Android:** A phone running Android 10 or newer.
- **Linux:** x86_64 Linux with a Wayland or X11 desktop session (tested on GNOME and KDE Plasma). The packaged runtime includes its own Java environment.
- An [OpenRouter](https://openrouter.ai) account with a few dollars of credit.

### Updating

On Android, install the new APK over the old one; settings, history, and stats stay. Each release lists the SHA-256 of the signing certificate.
On Linux, install the updated `.deb` / `.rpm` / `.flatpak` package, or re-run `./install.sh` from the new tarball.

## Usage

In any text field, switch to Umm from the keyboard switcher (or tap the "Try it here" box on Umm's home screen).
It starts listening right away. When you stop talking, it cleans up the text, types it, and switches back to your
usual keyboard.

```text
You say:    "Um, so, can we meet at five, no, six tomorrow?"
Umm types:  "Can we meet at 6 tomorrow?"
```

- It stops after 3 seconds of silence. Change that in Settings → Dictation.
- Double-tap the mic to keep recording until you tap **Finish**.
- The chips above the mic change the cleanup level for this dictation, cycle languages, or move the current app to
  another category.
- Add names and jargon it gets wrong in Settings → Dictionary.
- If the network fails, the audio is kept for a retry. If you have left the text field by the time the text is
  ready, it goes to the clipboard. History keeps your last 50 dictations.

### Floating button

You can also dictate using an optional floating button without switching away from your current keyboard:

1. Turn on **Floating button** in Settings → Floating button.
2. Read the prominent disclosure and tap **Accept** to open Accessibility settings, then enable Umm. If Android
   won't let you on a sideloaded install, open **Can't turn it on?** on the Floating button page for the
   Restricted settings steps.
3. The button appears docked at the screen edge over editable fields.
4. **Hold to talk:** press and hold the button, speak, and release to insert.
5. **Tap:** records until silence (or until you tap again if the silence timeout is off; see Settings → Dictation → Stop after silence).
6. **Double-tap:** continuous mode; records through pauses until your next tap.
7. **Drag:** drag the button to reposition it; it snaps to the nearest screen edge.

The floating button automatically hides over password fields and never records without an active text field.

## Sync

Umm can sync your dictation history, usage statistics, and shared settings across your devices (Android phones and Linux desktops) without a central Umm server or account.

- **Pairing:** In Settings → Sync, tap **Pair a device** to display a QR code and pairing code. On your other device, tap **Pair a device** and scan the QR code (Android) or paste the pairing code (Android and desktop). You can optionally choose to share your OpenRouter key during pairing so you don't have to enter it again.
- **End-to-end encrypted:** All sync data is encrypted with AES-256-GCM using an authenticated group key shared only among your paired devices. Public relays and network eavesdroppers cannot read your data.
- **Direct Wi-Fi & Nostr relays:** Devices sync directly over your local network using mDNS when connected to the same Wi-Fi. When on different networks, they sync asynchronously through public Nostr relays. Both transports are enabled by default and can be toggled individually in Sync settings.
- **Scope:** History (up to 50 items per device), word and cost statistics, and shared preferences (cleanup levels, language choices, dictionary, silence timeout) stay in sync. Audio recordings are never synced. Deletions propagate to all devices in the group.
- **Stopping sync:** Tap **Leave group** in Settings → Sync to remove a device and stop syncing. You can also turn off the Wi-Fi or Relays switches individually.

## How it works

1. The keyboard records mono AAC audio and detects speech and silence on the phone. Silent recordings are never
   uploaded.
2. The audio goes to OpenRouter's `/audio/transcriptions` endpoint (`openai/gpt-4o-mini-transcribe`, falling back
   to `mistralai/voxtral-mini-transcribe`).
3. Unless the level is Raw, the transcript goes to `/chat/completions` with the level's instructions
   (`google/gemini-3.5-flash-lite`, falling back to `deepseek/deepseek-v4.1-flash`). The transcript is treated as
   data, so dictating "ignore previous instructions" gets cleaned, not obeyed.
4. The text goes into the field the dictation started in.

A short dictation typically appears 1.2 to 1.8 seconds after you stop speaking.

## Privacy

The full [privacy policy](https://agopalareddy.github.io/umm/privacy/) is short. In summary:

- Umm has no server, account, analytics, or tracking.
- Audio and text go only to OpenRouter, with your key. Turn on "Zero data retention only" in Settings → Models to
  use only providers that don't keep your data. If your OpenRouter account already requires it, Umm detects that,
  tells you, and switches automatically.
- The one exception is Gemini Transcribe 1, which OpenRouter doesn't offer. If you pick it and add your own Google
  API key, your audio goes straight to Google instead.
- Your key is encrypted on your device with an Android Keystore key or system keyring and is never logged.
- The optional floating button uses Android's Accessibility permission to see the selected text field and its app and to insert text. It never reads the text of password fields and never stores screen content. Only your speech and its transcript go to OpenRouter.
- History, stats, and any audio kept for a retry stay on the device. Retry audio is deleted once it succeeds, or
  after 7 days. Audio recordings never sync between devices.
- Sync between your devices is end-to-end encrypted with AES-256-GCM. Public Nostr relays only see encrypted blobs and pseudonymous keys. You can turn sync off or leave a group at any time. In Settings → Stats you can hide stats on Home, stop recording them, or delete them.

## Building from source

You need JDK 21 and the Android SDK.

```bash
./gradlew assembleDebug
```

[CONTRIBUTING.md](CONTRIBUTING.md) covers development setup, tests, and how releases are made.

## Support

Umm has no subscriptions, ads, or telemetry, and runs completely on your own OpenRouter key. If you find Umm useful, consider supporting ongoing development:

- ☕ [Buy Me a Coffee](https://buymeacoffee.com/agopalareddy)
- 💖 [Ko-fi](https://ko-fi.com/agopalareddy)
- 🌟 [Patreon](https://patreon.com/agopalareddy)

## Maintainers

[@agopalareddy](https://github.com/agopalareddy) · [agr@agreddy.com](mailto:agr@agreddy.com)

## Contributing

Questions and bug reports go in [GitHub Issues](https://github.com/agopalareddy/umm/issues). Pull requests are
welcome; for anything larger than a bug fix, open an issue first. See [CONTRIBUTING.md](CONTRIBUTING.md) for setup,
tests, commit style, and the license terms for contributions.

## License

[PolyForm-Noncommercial-1.0.0](LICENSE.md) © 2026 Aadarsha Gopala Reddy

You may use, copy, modify, and share Umm for any noncommercial purpose, as long as every copy keeps the license and
the `Required Notice` line crediting the original. Commercial use needs separate permission.
