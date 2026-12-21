<p align="center">
  <img src="logo.svg" width="128" height="128" alt="Barakah App Icon" />
</p>

<h1 align="center">Barakah (بَرَكَة)</h1>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android" />
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/UI-Jetpack_Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Privacy-100%25-4CAF50?style=flat-square&logo=shield-halved&logoColor=white" alt="Privacy First" />
  <img src="https://img.shields.io/badge/License-GPL--3.0-blue?style=flat-square" alt="License" />
  <a href="https://github.com/ismo-lab/barakah/actions/workflows/android.yml"><img src="https://github.com/ismo-lab/barakah/actions/workflows/android.yml/badge.svg" alt="Android CI" /></a>
</p>

**Barakah** is a privacy-respecting, open-source (GPL-3.0) Islamic companion application for Android. Its source is free software; bundled Quran translations, tafsir, and supplications keep their own attribution and terms, listed below. By pairing Material 3 aesthetics with local offline-first reliability, **Barakah** serves as an advertisement-free spiritual toolkit for daily routines.

**Get the app:** the latest signed APK is on the [Releases](https://github.com/ismo-lab/barakah/releases) page as `Barakah-v<version>.apk`, or install from [F-Droid](https://f-droid.org/packages/dev.barakah.app/).

## 🌟 Key Features

* **Home Dashboard**: View real-time prayer schedule trackers, choose voluntary (Nawafil) prayers to track, configure high-fidelity Mecca Al-Haram Adhan background play, and set flexible reminder notifications.
* **Hijri Calendar**: The home screen shows today's Hijri date, and the occasions list is dated from it. Dates come from a bundled Umm al-Qura table, so all devices agree without needing a platform calendar. A ±2-day shift in Settings lines the calendar up with the moon sighting your community follows.
* **Quran Reader**: Access the complete Holy Quran text alongside tafsir in Arabic, English, Urdu, Bengali, Kurdish, Persian, Indonesian, Russian and Turkish, adjustable font scaling, and an optional Uthmani-script face (Amiri Quran) applied to the Quran text alone.
* **Qiblah Compass**: Locate the Kaaba directions instantly using interactive, hardware-sensor calibrated alignment with physical haptic vibrations.
* **Haptic Tasbih**: Maintain focus during remembrance with a digital counter (misbaha) supporting custom targets and discrete haptic pulses.
* **Duas (Supplications)**: Read through compiled *Hisnul Muslim* (حصن المسلم) supplications organized by daily activities and scenarios.
* **Home-Screen Widgets**: Three of them - the daily prayer times, a live countdown to the next prayer, and the voluntary (Nawafil) times.
* **Any Window Size**: The layout follows the window it is given rather than a fixed orientation. A phone keeps the bottom bar, a tablet or unfolded foldable gets a navigation rail, and a list with a detail view shows both side by side once there is room for them, so nothing is stretched across a wide screen or squeezed into a narrow one.

---

## 🛠 Building & Running the Tests

You need JDK 17 and an Android SDK with API 37 installed. The tests additionally need JDK 21,
because Robolectric sandboxes Android 36 only on 21 and above. There are no API keys to obtain
and no Google Play Services dependency.

```bash
./gradlew assembleDebug     # debug APK:   app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease   # release APK: app/build/outputs/apk/release/app-release.apk
./gradlew test              # unit and screenshot tests, on JDK 21
./gradlew lintDebug         # Android Lint
```

The offline city catalog is committed gzipped as `app/src/main/assets/cities500.sqlite.tgz` (not
`.gz`, which AGP gunzips during asset merge), so building needs no network and the APK does not carry
55 MB of stored SQLite pages. It is unpacked to app storage on first search. `python tools/build_city_database.py` (Python 3.12+) regenerates it from
the GeoNames exports; pass `--source` and `--alternate-names-source` to reuse saved exports instead of
downloading them. The SHA-256 of the built database is stored beside it in `cities500.version` and
versions the on-device cache, so any rebuild that changes the catalog replaces an older cached copy
on its next search. The Hijri table is regenerated with `python tools/generate_hijri_table.py`.

Signing: the build needs a keystore. CI decodes the release key to `app/keystore.jks` before
Gradle runs and that file wins if present. Otherwise one is materialised from
`debug.keystore.base64` or `debug.keystore`, and a throwaway key is generated under
`build/signing/` when neither exists, so an APK built on one machine will not install over one
built on another. Pass `-PsigningDisabled` to skip signing entirely, which is what a build that
will be signed elsewhere (F-Droid) does.

Version numbers live in `app/version.properties` and are the only input to the build, so a rebuild
of a tag always produces the same `versionCode` — which F-Droid requires, since it refuses a code it
has already published. A release is a tag, not a push: bump `BUILD_NUMBER`, `VERSION_CODE` and
`VERSION_NAME` (`./gradlew incrementBuildNumber` rewrites all three, and the `incrementMinorVersion`
/ `incrementMajorVersion` tasks do what their names say), commit, then tag that commit
`v<versionName>`. CI builds and tests on every push to `main`, but only publishes from a tag, and it
fails if the tag and the file disagree. Moving between the GitHub APK and the F-Droid build needs an
uninstall either way, since they are signed with different keys. The build recipe is in
[docs/fdroid/dev.barakah.app.yml](docs/fdroid/dev.barakah.app.yml).

The screenshot tests compare against the reference images in `app/src/test/screenshots`, which
were recorded on CI. They can fail on another machine, because the rendered image depends on the
runner's fonts and SDK image; dispatch the workflow with `record_screenshots` to make new ones.

---

## 🔒 Privacy Guarantee

* **No Network Permission**: Barakah does not declare `android.permission.INTERNET`, so it has no way to send anything anywhere, even in principle. The Quran, tafseer, supplications and the city catalog are all bundled in the APK. Android cloud backup and device-to-device transfer are disabled, so app data stays on the device.
* **Zero Telemetry**: No user tracking, analytics nodes, or telemetry collection processes.
* **Offline Processing**: Real-time astronomical coordinates and physical tracking parameters remain completely local on-device.
* **Forever Ad-Free & Free**: Absolutely zero ads, monetization models, or dark UI design patterns.

---

## 📚 Attributions & Dataset Sources

Barakah relies gratefully on the efforts of the global FOSS Islamic developer community for its offline-ready datasets, reference scripts, and audio assets:

- **Hisnul Muslim Supplications**: [HisnElMuslim](https://github.com/asellam/HisnElMuslim) (MIT) for the Arabic; [Islamic Pro Azkar API](https://github.com/YousefAsalya/Islamic-Pro-azkar-API) (MIT) for the English
- **Holy Quran Database**: [Quran-Data](https://github.com/rn0x/Quran-Data)
- **Holy Quran Database & Tafsir**: [Quran-Data](https://github.com/rn0x/Quran-Data) (MIT) for the Arabic text and the Sahih International English translation, attributed to Saheeh International; [tafsir_api](https://github.com/spa5k/tafsir_api) (MIT) for the Arabic *Tafsir al-Jalalayn*, a classical work in the public domain, and for the English *Tafsir al-Jalalayn* translation published by [altafsir.com](https://www.altafsir.com/), which is non-free and covered by the app's `NonFreeAssets` declaration; the Urdu *As-Saadi* edition V1.0.0, the Swahili As-Saadi tafsir, the German Bubenheim & Elyas translation and the Sorani Kurdish Bamoki translation come from [QuranEnc](https://quranenc.com/en/browse/urdu_saadi), whose terms permit unmodified republication with attribution. English, Urdu, Malay, Swahili and Russian (Elmir Kuliev) translations from [Tanzil](https://tanzil.net) are used under Tanzil's non-commercial terms; the app links back to [tanzil.net/trans](https://tanzil.net/trans/) in Settings > About.
- **Quran Script Font**: [Amiri Quran](https://github.com/aliftype/amiri) © Khaled Hosny and the Amiri Project Authors, licensed under the [SIL Open Font License 1.1](https://openfontlicense.org). The bundled licence text is in [docs/AmiriQuran-OFL.txt](docs/AmiriQuran-OFL.txt).
- **Astronomical Mathematics**: the prayer-time solar geometry is implemented in this repository, following the [PrayTimes](http://praytimes.org/) method by Hamid Zarrabi-Zadeh. No third-party prayer-time library is bundled. Country defaults and the meaning of each method are documented in [docs/PRAYER_METHODS.md](docs/PRAYER_METHODS.md).
- **Adhan Audio Assets**: [Islamic call to prayer from the Prophet's Mosque](https://commons.wikimedia.org/wiki/File:33937_ejaz215_call-to-prayer-from-the-prophet-s-mo.ogg) by ejaz215 (CC BY 3.0, originally from [Freesound](https://freesound.org/people/ejaz215/sounds/33937/)) for regular prayers, and [Eid al-Fitr Fajr azan at Malmö Mosque](https://commons.wikimedia.org/wiki/File:Eid_al-Fitr_Fajr_azan_at_Malm%C3%B6_Mosque_-_19_August_2012.webm) by Islamic Center Malmö / Besim Azemi (CC BY 3.0) for Fajr. See [docs/ADHAN_AUDIO_ATTRIBUTION.md](docs/ADHAN_AUDIO_ATTRIBUTION.md).
- **Hijri Calendar Data**: the bundled Umm al-Qura month table is generated from [umalqura/umalqura](https://github.com/umalqura/umalqura) by Alaa Masoud (MIT). Licence text in [docs/UMMALQURA_DATA_LICENSE.txt](docs/UMMALQURA_DATA_LICENSE.txt).
- **Offline City Search, Localized Names, and City Timezones**: [GeoNames cities500](https://download.geonames.org/export/dump/cities500.zip) and [GeoNames alternateNamesV2](https://download.geonames.org/export/dump/alternateNamesV2.zip), © GeoNames, licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The bundled catalog keeps canonical city records separate from language-tagged alternate names. Arabic labels use GeoNames entries tagged as Arabic; when no localized name exists, the app shows the canonical city name instead of guessing from its script. The catalog contains populated places with a population above 500 or designated capitals. It is broad global coverage, but does not claim to include every named village or settlement. GPS mode uses the device's configured timezone; manual city selections use the IANA timezone ID supplied with each city record.

---

## 📄 License

This project is licensed under the GNU General Public License v3.0 - see the [LICENSE](LICENSE) file for details.

---

Made as a humble contribution to the Muslim Ummah. May Allah grant Barakah in our lives. 🤲

---

**A note on Google AI Studio:** Barakah started as a small personal app built with Google AI Studio. As it grew into a full application, development moved away from that platform. Any Google AI Studio note or reference left in the repository is historical, not a description of how the project is built today.
