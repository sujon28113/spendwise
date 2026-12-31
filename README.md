<p align="center"><img src="docs/readme/spendwise.webp" width="100%" alt="SpendWise — a cycle rickshaw by the lake in Dhaka"></p>

# SpendWise · A budget planner for Bangladesh

You paid cash for the ride, used bKash for lunch and settled the electricity bill through Nagad. How much can you spend tomorrow?

**SpendWise** is an Android expense tracker that brings those payments into one ledger. Record purchases in Bangladeshi taka (BDT), set a monthly limit and see a daily allowance alongside your balance.

<p align="center">
  <a href="https://github.com/sujon28113/spendwise/releases/download/v1.0/SpendWise-1.0.apk"><img width="245" src="docs/readme/download.svg" alt="Download SpendWise 1.0 for Android"></a>
  <br>
  Android 7.0+ · <a href="https://github.com/sujon28113/spendwise/releases/tag/v1.0">Release notes and checksum</a> · <a href="#installation">Installation</a>
</p>

<picture>
  <source media="(max-width: 600px)" srcset="docs/readme/tour-phone.webp">
  <img src="docs/readme/tour.webp" width="100%" alt="A day in Dhaka • SpendWise home, monthly budget and savings goals">
</picture>

Choose **Explore with Sample BDT Data** on first launch to follow along. The examples below come from the app’s sample ledger.

<picture>
  <source media="(max-width: 600px)" srcset="docs/readme/transactions-phone.webp">
  <img src="docs/readme/transactions.webp" width="100%" alt="Lunch in Dhanmondi • Transaction history in Bangladeshi taka">
</picture>

Open **Transactions** and find the ৳680 lunch under Food and Dining. It came out of bKash. The ৳5,000 you moved from BRAC Bank to bKash is a transfer, so it doesn’t inflate your income.

<picture>
  <source media="(max-width: 600px)" srcset="docs/readme/budget-phone.webp">
  <img src="docs/readme/budget.webp" width="100%" alt="What’s left for the bazar? Monthly budget, daily allowance and category limits">
</picture>

A ৳4,250 trip to the bazar used just over half of an ৳8,000 grocery budget. Open **Budget** to check what’s left for groceries, then compare it with your ৳45,000 overall limit. The daily allowance shows how far the rest has to stretch.

<picture>
  <source media="(max-width: 600px)" srcset="docs/readme/goals-phone.webp">
  <img src="docs/readme/goals.webp" width="100%" alt="Six months to a new laptop • Savings goals and contributions">
</picture>

The laptop costs ৳95,000 and you’ve saved ৳32,000. That leaves ৳63,000 to go. In **Goals**, try the contribution calculator to see what it would take to buy it in six months. That’s ৳10,500 a month.

<details>
<summary><b>Open the full Android screenshots</b></summary>

Screens captured from the Compose UI with Robolectric and sample BDT data. Select a screen to see it at full size.

<a href="docs/readme/home.png"><img src="docs/readme/home.png" width="18%" alt="Home screen"></a> <a href="docs/readme/transactions.png"><img src="docs/readme/transactions.png" width="18%" alt="Transactions screen"></a> <a href="docs/readme/budget.png"><img src="docs/readme/budget.png" width="18%" alt="Budget screen"></a> <a href="docs/readme/goals.png"><img src="docs/readme/goals.png" width="18%" alt="Goals screen"></a> <a href="docs/readme/more.png"><img src="docs/readme/more.png" width="18%" alt="More screen"></a>

</details>

## Beyond the daily ledger

| | What you can do |
| --- | --- |
| 📊 Analytics | Compare income and spending, then check which categories took the biggest share. |
| 🗓️ Bills | Set reminders for electricity and gas, and track recurring payments like broadband. |
| 🤝 Lending | Keep separate records of money you lent and money you borrowed. |
| 🧾 Reports | Export transactions to CSV or save a monthly PDF report. |
| 🔐 Backups | Save a JSON backup before changing phones. Keep the file and any backup password safe. |

**Do I need to connect a bank or mobile wallet?** No. Cash, bKash, Nagad and bank accounts are manual ledgers. SpendWise doesn’t move money or automatically import payments.

**Where does my data go?** The ledger uses a local Room database. Optional Google Drive backups and AI requests use online services. Avoid including sensitive details in AI prompts. Availability depends on service configuration.

## Installation

1. Download **SpendWise-1.0.apk** from the [GitHub release](https://github.com/sujon28113/spendwise/releases/tag/v1.0).
2. Open the APK on Android 7.0 or later. If Android asks, allow installation from the app you used to open the file. You can turn this permission off afterward.
3. Choose **Start with Clean Ledger** for your own accounts or **Explore with Sample BDT Data** for a tour.

> **Coming from a debug build?** Back up your ledger and copy the backup off the device first. Android may require you to uninstall the debug build because its signing key differs. Uninstalling deletes local app data.

<details>
<summary>For developers</summary>

SpendWise uses Kotlin, Jetpack Compose, Room and WorkManager. The [Android build configuration](app/build.gradle.kts) targets API 36 and compiles against 36.1. The [CI workflow](.github/workflows/build-apk.yml) shows the Java 17 setup, Gradle installation and local debug keystore generation.

For a debug build, install the Gradle version in [gradle-wrapper.properties](gradle/wrapper/gradle-wrapper.properties), create the debug keystore as shown in CI and run `gradle assembleDebug`. Google services may require separate configuration for your signing certificate.

</details>

[Report a problem or suggest a feature](https://github.com/sujon28113/spendwise/issues) · Please remove personal financial details from screenshots.
