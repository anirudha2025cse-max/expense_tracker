# ExpenseTracker3

An offline Android ledger for Chittesh. Version **1.2.1 (4)** uses package `in.chittesh.expenses` and supports Android 8.0 (API 26) and later. It tracks INR manually. It has no bank connection, account registration or Internet permission.

## Install and use

Download the signed APK from the owner's verified release. On Windows, compare `Get-FileHash .\ExpenseTracker3-1.2.1.apk -Algorithm SHA256` with the published digest. Check the signing certificate against a trusted fingerprint as described in [Release checks](RELEASE.md). Open the APK on the intended phone and confirm installation. If Android requires permission to install from that source, allow only the trusted installer and revoke that access afterwards.

Use a fresh device or profile for the first production install. Android rejects a conflicting debug signing identity. Stop on a conflict and preserve the existing installation. For future releases choose **Update**.

- **Home** shows spending and independent UPI and Cash balances. Set a starting balance for each method, including zero. A correction sets a new baseline. Only transactions dated strictly after that baseline affect the current balance.
- **Add** records expenses and receipts in paise. Start with zero categories and create your own. A deleted category remains on past expenses.
- **History** supports search and filters. Excel export covers the whole selected period across methods and transaction types, including rows hidden by search. Choose a trusted destination in the Android document picker.
- **Analytics** shows expense breakdowns and daily trends. Receipts do not increase spending.
- **Settings** manages balances, categories, Light/Dark appearance and reminder access.

## Privacy and reminders

The ledger is an app-private file without additional application-level encryption. Android backup and device transfer are excluded by the app's rules. Clearing storage or uninstalling can erase the ledger. XLSX files are readable financial reports without a restore function. A selected provider may sync them.

The ₹1,500 SIP reminder uses the tracked UPI balance. On the third of each month in India the first in-app visit and the 06:00 notification are independent. Notification permission controls alerts. Exact alarm access improves timing, with an inexact fallback. Reboot permission allows rescheduling. Device power restrictions and channel settings can delay or suppress delivery. No money moves.

## Build on Windows

Use JDK 17, Gradle 8.9, Android SDK Platform 35, Build Tools 34.0.0 and Platform Tools. Set JAVA_HOME and ANDROID_HOME for the current shell and put Gradle on PATH. The build uses Android Gradle Plugin 8.7.3 and Windows AAPT2 verification metadata. Check the [official Gradle archive](https://downloads.gradle.org/distributions/gradle-8.9-bin.zip) against SHA-256 `d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab`.

Run from the repository root with access to Google Maven and Maven Central for the first build.

```powershell
gradle -p app --no-daemon --no-scan --dependency-verification strict testDebugUnitTest testReleaseUnitTest lintDebug lintRelease assembleDebug assembleRelease assembleDebugAndroidTest
```

Add `--offline` after populating the cache. Review any verification failure before changing `app/gradle/verification-metadata.xml`. Test and lint reports are in `app/build/reports`. APKs are in `app/build/outputs/apk`. Debug uses a local development key. Release output is unsigned until separately signed.

The [Windows workflow](.github/workflows/android.yml) runs these checks on GitHub when enabled. It builds the Android test APK without running it and verifies the debug signature and APK alignment. It has no production key or publication step.

See [Release checks and updates](RELEASE.md) and [Third-party notices](THIRD_PARTY_NOTICES.md). The source includes a personalized greeting. Review personal information before sharing publicly.
