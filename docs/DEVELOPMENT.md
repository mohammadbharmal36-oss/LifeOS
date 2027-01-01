# LifeOS 2.3.1

Offline Android planner and wallet with optional Supabase synchronization. Package com.lifeos.daily, version code 7. Android 8 or newer with a current Android System WebView.

## Upgrade

Export anything you need from the old vault before updating. Its interface and file import and export code are gone. No document bytes or metadata are synced. Previously stored files are left in app-private storage and become inaccessible through this version. Install over LifeOS 1.1 or 2.0 to keep SQLite data. Do not uninstall or clear app storage to fix update errors.

## Cloud setup

The included Android build uses the dedicated LifeOS Mumbai project. The database migration is already applied. Only the public project URL and publishable key belong in Cloud.java. Never put provider secrets, database passwords or service role credentials there.

Open Home → Sync. Stay signed out for local-only use. Email registration and password login are available. If email confirmation is required, open the verification link, then return to LifeOS and sign in. The default Supabase site redirect can go to localhost until a web landing page is configured.

## Data model

Signing in merges the local dataset with the authenticated user's cloud records. One installation is bound to the first account to prevent accidental uploading to a second user. Disconnect removes local session tokens and stops sync. It preserves readable local data, including offline edits, and the owner binding. This is intended for personal devices. It is not a screen lock. SQLite and session preferences use private Android storage without extra app-level encryption.

The app persists changes before requesting sync. It retries on resume, after writes, roughly every 45 seconds in the foreground and through a network-constrained periodic Android job. Android power settings and force-stop can delay background jobs. The Sync page shows connection status. Each sync compares the last acknowledged dataset with the current dataset, sends both to the authenticated RPC and applies the returned snapshot transactionally. This design is for personal datasets and transfers the full dataset each time. It is not a versioned backup. Deletions propagate.

Tasks, appointments, reminder times, habits and check-in dates, shopping, journal, goals, timers, focus history, expenses, lending, borrowing, repayments and preferences sync. Streaks, reports, balances and widget totals are calculated from those records. Android permissions, widget placement and notification delivery remain device-specific. Edits to different records merge. Concurrent changes to the same ordinary record use the last submitted edit. Habit check-ins and payments merge separately. Review overpayments if two devices recorded the same real payment. Time-based planner IDs can collide if created in the same millisecond on separate devices.

## Build

Use Linux with Java 17, zip, Android SDK platform 35, Android build-tools 35.0.0 and Eclipse ECJ 3.33.0. Set ANDROID_HOME to the SDK root and ECJ_JAR to the absolute .jar path, then run bash build.sh. The signed result is build/LifeOS-2.3.1.apk. A locally generated development key will differ from the supplied APK's key. Keep your own signing key private. For your own backend, run supabase.sql once on an empty Supabase project and replace HOST and KEY in Cloud.java.

## Verification

Run pip install playwright and playwright install chromium, then python test.py, python wallet_test.py and python account_test.py. Set CHROME to an alternative Chromium executable if needed. Tests cover bundled UI and simulated account calls. sync_test.sql exercises server-side account isolation, habit merging, deletes and repayments inside a rolled-back test transaction. Use a disposable test database for development.

Before relying on sync, use two Android devices and a disposable account. Confirm successful sign-in, add an expense and habit on one phone offline, add a goal on the other and reconnect both. Tap Sync now on each and compare balances and history. Test edits, deletes, device reboot and reconnection. Live Android authentication and background execution were not tested during packaging.
