<p align="center"><img src="res/mipmap-xxxhdpi/launcher.png" width="88" alt="LifeOS icon"></p>
<h1 align="center">LifeOS</h1>
<p align="center">Plan your day, build habits and keep track of money on Android.</p>
<p align="center"><strong><a href="https://github.com/mohammadbharmal36-oss/LifeOS/raw/refs/heads/main/apk/LifeOS-2.3.1.apk">Download LifeOS 2.3.1 APK</a></strong> · Android 8+ · <a href="docs/DEVELOPMENT.md">Developer guide</a></p>

## Inside the app

| Today | Habits | Focus | Wallet |
|:---:|:---:|:---:|:---:|
| ![Daily progress and shortcuts](docs/images/home.png) | ![Reading streak](docs/images/habits.png) | ![25-minute focus session](docs/images/focus.png) | ![Monthly spending and balances](docs/images/wallet.png) |

*Captured from the bundled WebView pages in Chromium with sample entries.*

- **Plan your day** with tasks, reminders and shopping lists. Try typing “Remind me to call Mom tomorrow at 6 pm” in Ask LifeOS.
- **Track progress** with daily habit check-ins, focus sessions, goals, journal entries and weekly summaries.
- **Manage money** by logging expenses, loans and partial repayments. The wallet separates what you owe from what others owe you.
- **Work offline** without an account. To sync across devices, open **Home → Sync** and sign in with email and password.

## Install

> **Upgrading from an older version?** Export vault files first. Version 2.1 removes the document vault. Keep your existing installation and data if Android rejects an update.

1. Download the APK above on a phone with an up-to-date Android System WebView.
2. Open the file and follow Android’s installation prompts. If required, allow installs from your download app temporarily.
3. Open LifeOS and add a task. Allow notifications if you want reminders.

<details>
<summary>Verify the APK download</summary>

Run `sha256sum apk/LifeOS-2.3.1.apk` from the repository root and compare the result with

```
6ca3ad85504e25007a476f1d3eee3985c28b6a094784cac1b513f04095494b0a
```
</details>

## Reminders

Open **Settings → Reminders** and allow notifications. Use **Send test** to check delivery. Tasks without a time, overdue tasks and due goals use 9 AM. Unfinished habits use 8 PM unless you set a custom time on the habit. Journal reminders are optional. Tap a notification to open its section.

Reminders run offline on each phone using the latest local data. Android may delay delivery without precise timing access. Reopen LifeOS after force-stopping it or changing permissions.

## Data and privacy

LifeOS stores records locally in SQLite. Signing in merges local records with the configured Supabase account. Deletions sync too. Disconnecting leaves local data readable and the installation tied to its first account. Use a personal device. Local storage has no additional app-level encryption.

## Build and test

[Main.java](Main.java) hosts the planner and wallet in Android WebView and handles native features. [Cloud.java](Cloud.java) connects local records to the [Supabase schema](supabase.sql). The interface lives in [assets](assets/).

On Linux, install Java 17, zip, Android SDK platform 35, build-tools 35.0.0 and ECJ 3.33.0. Set `ANDROID_HOME` and `ECJ_JAR`. For a separate deployment, configure your own Supabase project as described in the [developer guide](docs/DEVELOPMENT.md).

```sh
bash build.sh
# Output in build/LifeOS-2.3.1.apk

python -m pip install playwright
python -m playwright install chromium
python test.py
python wallet_test.py
python account_test.py
```

The build script generates a local development key. Keep it private and use a dedicated signing key for distribution. The browser tests simulate account calls. See the guide for database tests and two-device sync checks.

Built by [Mohammad Bharmal](https://github.com/mohammadbharmal36-oss).
