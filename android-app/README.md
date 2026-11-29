# MBT Bilty – Android app

One app with two sections: **MBT Logistics LLP** and **MBT Logistics (Prop.)**. It shows the bilty (GR generator)
HTML files on the phone.

* The bilty HTML files are **not** stored in this repository (they contain customer details). On each phone,
  open the app and tap **Load Bilty File** for each business, then choose `MBT_LLP_GR_Generator.html` /
  `MBTProp._GR_Generator.html` (send them to the phone on WhatsApp first). Load a newer file the same way later.
* GRs, the register and parties are kept the same as on the computer through `/api/grdata` on mbtlogistics.com
  (same secret key as Website Tracking, `MBT_SYNC_KEY` on Vercel).
* PDFs, Excel files and backups are saved in **Downloads / MBT Bilty** and the share menu opens.
  Print uses Android printing (a printer, or *Save as PDF*).
* Needs Android 10 or newer.

## Getting the APK

GitHub Actions builds it automatically when anything in `android-app/` changes:
**Actions → Build MBT Bilty app → latest run → Artifacts → MBT-Bilty-v1.N** (a zip with the `.apk` inside).
To build again without changes: **Actions → Build MBT Bilty app → Run workflow**.

## Signing key

Builds are signed with `app/test.keystore` (in this public repository) so every new APK installs over the old one.
For a private key, add two repository secrets – `ANDROID_KEYSTORE_BASE64` (the keystore file in base64) and
`ANDROID_KEYSTORE_PASSWORD` (key alias `mbtbilty`). After switching keys, the app must be uninstalled once and
installed again (GRs come back from the website; load the bilty files again).
