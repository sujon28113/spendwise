<p><picture>
  <source media="(max-width: 600px)" srcset="docs/readme/hello-phone.webp">
  <img src="docs/readme/hello.webp" width="100%" align="top" alt="What’s SpendWise? Every taka in view. A cycle rickshaw on the Dhaka waterfront.">
</picture></p>

# SpendWise · A budget planner for Bangladesh

You paid cash for the ride, used bKash for lunch and settled the electricity bill through Nagad. How much can you spend tomorrow?

**SpendWise** is an Android expense tracker that brings those payments into one ledger. Record purchases in Bangladeshi taka (BDT), set a monthly limit and see a daily allowance alongside your balance.

<p align="center">
  <a href="https://github.com/sujon28113/spendwise/releases/download/v1.0/SpendWise-1.0.apk"><img width="245" src="docs/readme/download.svg" alt="Download SpendWise 1.0 for Android"></a>
  <br>
  Android 7.0+ · <a href="https://github.com/sujon28113/spendwise/releases/tag/v1.0">Release notes and checksum</a> · <a href="#installation">Installation</a>
</p>

<!-- Keep the pictures adjacent. The WebPs include the gutters, and reduced-motion sources come first. -->
<p><picture>
  <source media="(max-width: 600px) and (prefers-color-scheme: dark)" srcset="docs/readme/day-dark-phone.webp">
  <source media="(prefers-color-scheme: dark)" srcset="docs/readme/day-dark.webp">
  <source media="(max-width: 600px)" srcset="docs/readme/day-phone.webp">
  <img src="docs/readme/day.webp" width="100%" align="top" alt="Show me a day in Dhaka. SpendWise · Lunch, rides, and goals.">
</picture><picture>
  <source media="(max-width: 600px) and (prefers-reduced-motion: reduce)" srcset="docs/readme/ledger-phone.webp">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/ledger.webp">
  <source media="(max-width: 600px)" srcset="docs/readme/ledger-phone-loop.webp">
  <img src="docs/readme/ledger-loop.webp" width="100%" align="top" alt="Home switches between monthly and weekly spending. Lunch in Dhanmondi cost ৳680 via bKash. The ride was paid in cash. Bank transfers don’t count as income.">
</picture><picture>
  <source media="(max-width: 600px)" srcset="docs/readme/planning-phone.webp">
  <img src="docs/readme/planning.webp" width="100%" align="top" alt="The grocery budget has ৳3,750 left. Saving ৳10,500 a month for six months covers the remaining ৳63,000 for a laptop.">
</picture><picture>
  <source media="(max-width: 600px) and (prefers-reduced-motion: reduce)" srcset="docs/readme/privacy-phone.webp">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/privacy.webp">
  <source media="(max-width: 600px)" srcset="docs/readme/privacy-phone-loop.webp">
  <img src="docs/readme/privacy-loop.webp" width="100%" align="top" alt="Tap the eye on Home to hide or reveal your balance and other amounts.">
</picture></p>

Choose **Explore with Sample BDT Data** on first launch to try this example. Switch between **Monthly** and **Weekly** on Home, or tap the eye to hide amounts.

<details>
<summary><b>Follow the money through the sample ledger</b></summary>

- **Transactions** · Find the ৳680 lunch under Food and Dining. The ৳5,000 moved from BRAC Bank to bKash is a transfer, so it doesn’t inflate your income.
- **Budget** · A ৳4,250 trip to the bazar leaves ৳3,750 of the ৳8,000 grocery budget. Compare that with the overall limit of ৳45,000.
- **Goals** · The laptop costs ৳95,000 and you’ve saved ৳32,000. Try the contribution calculator. To cover the remaining ৳63,000 in six months, set aside ৳10,500 a month.

</details>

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
