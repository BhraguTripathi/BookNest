# BookNest — Free Books to Read & Hear

A native **Android** reading and audiobook app built with **Kotlin** and **Jetpack Compose** (Material 3). It brings together millions of free public-domain books, original printed page scans, peer-reviewed university textbooks, and volunteer-read audiobooks inside a clean, minimalist editorial interface.

---

## Branch Guide

| Branch | Contents |
|---|---|
| `main` | Project documentation (`README.md`) and repository configuration (`.gitignore`). |
| `UI` | Complete native Android application source code (Kotlin, Jetpack Compose UI, ViewModels, Room database, Media3 audio player, API clients, bundled fonts, and unit tests). |

> To inspect or run the Android app, switch to the **`UI`** branch:
> ```bash
> git checkout UI
> ```

---

## What the App Does

SpineBrew does not host copyrighted files — it connects directly to **6 free public libraries** (each individually toggleable inside **Profile → Free Book Sources**):

| Source | What It Provides |
|---|---|
| **Open Library** *(always on)* | Catalogue of ~1.8M+ free books, covers, author portraits, subjects, and work descriptions. |
| **Project Gutenberg** | 70,000+ proofread public-domain books rendered cleanly inside the native book reader + free EPUB download links. |
| **Internet Archive (IIIF v3)** | Original printed edition page scans with pinch-to-zoom, double-tap zoom, and Night-mode color inversion. |
| **Open Library Lending** | ~2.9M modern borrowable books launched seamlessly in Chrome Custom Tabs using a free `archive.org` account. |
| **OpenStax** | Peer-reviewed university textbooks from Rice University with web reading and direct PDF downloads. |
| **LibriVox** | Free volunteer-read audiobooks streamed in the background with lock-screen & notification controls. |

---

## App Screens & Features

1. **Onboarding (3 Slides)** — Custom black, white, and coral (`#F26B4E`) Jetpack Compose `Canvas` illustrations introducing reading, exploration, and audio listening, with **Skip** (Guest mode) and **Next →** flows.
2. **Local Sign In / Sign Up** — Clean borderless soft-gray inputs with password visibility toggle, salted SHA-256 on-device authentication, and one-tap **Continue as Guest**.
3. **Home** — Time-of-day greeting header, quick search pill, dark featured / *Continue Reading* hero banner, *Books for you* carousel, *Top Authors* circular portrait carousel, *Free Textbooks*, and genre shelves.
4. **My Library** — Segmented `Reading` / `Saved` / `Finished` tabs, dark *Continue Reading* progress card, 3-column shelf grid with bookmark ribbons, and **Tidy up** removal mode with Undo.
5. **Search & Discover** — Live debounced search across Open Library + OpenStax, filter chips (`All`, `Clean Text`, `Textbooks`, `Audiobooks`, `Borrow Free`), genre tags, and an advanced filter sheet (Era, Sort Order, Language).
6. **Book Detail** — Dark rounded hero header with cover art, metadata pills, coral & charcoal **Ways to Read** action cards (*Read Clean Text*, *Original Pages*, *Listen Audiobook*, *Borrow Free*, *Download EPUB/PDF*), synopsis, reading activity summary, and *More like this*.
7. **Native Book Reader (Text & IIIF Scan)**
   - **Paginated Page-Turn Mode** (`HorizontalPager`) and **Continuous Scroll Mode**.
   - **3 Reading Themes**: White, Paper (Sepia), and Night (with inverted scan color matrix).
   - **Typography Controls (`Aa`)**: Adjustable font size (`14–26 pt`) and **Literata** serif vs **Plus Jakarta Sans** toggle.
   - **Tap any word** for instant dictionary lookup (`api.dictionaryapi.dev` with automatic **Wiktionary** fallback).
   - **Long-press any paragraph** to highlight in 4 colors (Coral, Yellow, Sage, Sky) and attach personal notes, plus Bookmarks and a Chapters / Highlights / Bookmarks drawer.
8. **Background Audiobook Player (Media3)** — Floating Mini-Player bar across all tabs + expandable Full Player sheet with coral-framed cover art, animated waveform visualizer, skip `-15s / +30s`, speed control (`0.8x`–`1.5x`), sleep timer, chapter list, and saved resume position.
9. **Profile & Free Book Sources** — Dark 2×2 reading stats dashboard (weekly time, consecutive daily streak, finished books, highlights), 6 source toggles, time-decayed reading taste chips, reading history, and one-tap **Export Reading Data (JSON)**.

---

## Tech Stack & Architecture

Clean Architecture + **MVVM** + Unidirectional Data Flow (`StateFlow`):

- **Language**: Kotlin `2.0.21` (JDK 17+)
- **UI**: Jetpack Compose BOM `2024.12.01`, Material 3, Navigation Compose, bundled **Plus Jakarta Sans** & **Literata** fonts
- **Dependency Injection**: Hilt (`2.52`) + KSP
- **Local Storage**: Room (`2.6.1`) + Jetpack DataStore Preferences
- **Networking**: Retrofit `2.11`, OkHttp `4.12`, `kotlinx.serialization`
- **Images**: Coil 3 (`coil-compose`, `coil-network-okhttp`)
- **Audio**: AndroidX Media3 (`ExoPlayer` + `MediaSessionService`)
- **External Lending / Textbooks**: AndroidX Chrome Custom Tabs (`androidx.browser`)

### Folder Structure (on the `UI` branch)

```text
app/src/main/java/com/booknest/android/
├── audio/            # Media3 AudiobookPlaybackService & AudiobookController
├── core/ui/          # Color palette, Typography, Theme, Canvas Illustrations & reusable UI components
├── data/
│   ├── catalog/      # Curated classics, Top Authors & OpenStax textbooks
│   ├── local/        # Room database, DAOs, DataStore preferences & PasswordHasher
│   ├── model/        # Immutable domain models
│   ├── remote/       # OpenLibrary, InternetArchive, IIIF v3, GutenbergTextParser & Dictionary APIs
│   └── repository/   # Catalog, Content, Library, Auth & Dictionary repositories
├── di/               # Hilt AppModule
└── feature/          # onboarding, auth, home, library, search, detail, reader, player, profile
```

---

## How to Run & Build

### Prerequisites
- **Android Studio Ladybug** (or newer)
- **JDK 17** or **JDK 21**
- **Android SDK 35** (`minSdk 26` / Android 8.0+)

### 1. Clone & Checkout the `UI` Branch
```bash
git clone https://github.com/BhraguTripathi/SpineBrew.git
cd SpineBrew
git checkout UI
```

### 2. Open in Android Studio
Open the cloned `SpineBrew` folder in Android Studio, allow Gradle to sync, and press **Run** on any Android 8.0+ emulator or physical device.

### 3. Build & Test from the Command Line
```bash
# Run JVM unit tests (Gutenberg parser, OpenLibrary/IIIF/Archive selectors, Dictionary fallback, Streaks & Auth)
./gradlew :app:testDebugUnitTest

# Build debug APK -> app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleDebug
```

Install the generated APK on a connected Android phone:
```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

---

## License

This project is licensed under the MIT License — see the [LICENSE](LICENSE) file for details.
