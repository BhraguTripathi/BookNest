# Contributing to BookNest

Thank you for your interest in contributing to **BookNest**! Follow the steps below to set up the project locally, run tests, and submit a Pull Request.

---

## Prerequisites

- **Android Studio**: Ladybug (2024.2) or newer
- **JDK**: Java 17 (matches `compileOptions` / `jvmTarget = "17"`) or Java 21
- **Android SDK**: `compileSdk 35`, `targetSdk 35`, `minSdk 26` (Android 8.0+)
- **Gradle**: `8.9` (bundled via the Gradle Wrapper — no global Gradle installation needed)

---

## 1. Fork and Clone the Repository

1. Fork the repository on GitHub (`https://github.com/BhraguTripathi/BookNest`).
2. Clone your fork locally and add the upstream remote:

```bash
git clone https://github.com/<your-username>/BookNest.git
cd BookNest
git remote add upstream https://github.com/BhraguTripathi/BookNest.git
```

3. Create a feature or bug-fix branch from `main`:

```bash
git checkout main
git pull upstream main
git checkout -b feat/your-feature-name
```

---

## 2. Build the Android Project Locally

Open the project folder in Android Studio and let Gradle sync, or build from the command line using the Gradle Wrapper:

**macOS / Linux:**
```bash
./gradlew assembleDebug
```

**Windows (PowerShell / CMD):**
```powershell
.\gradlew.bat assembleDebug
```

To verify ProGuard/R8 rules for release builds:
```bash
./gradlew assembleRelease
```

---

## 3. Run Unit Tests

Run all local JVM unit tests before opening a Pull Request:

**macOS / Linux:**
```bash
./gradlew test
```

**Windows (PowerShell / CMD):**
```powershell
.\gradlew.bat test
```

To run only the debug unit test suite:
```bash
./gradlew :app:testDebugUnitTest
```

---

## 4. Guidelines Before Submitting

- Keep changes focused and follow the existing MVVM + Repository architecture and Kotlin/Compose conventions.
- Add or update unit tests in `app/src/test/` for new business logic or bug fixes.
- If you modify any Room `@Entity`, bump the database version in `BookNestDatabase.kt`, provide an explicit `Migration`, and commit the exported schema JSON under `app/schemas/`.
- Respect public-domain and Controlled Digital Lending boundaries: never cache or download borrowed Internet Archive editions to persistent storage.
- Use clear, descriptive commit messages (e.g., `feat: ...`, `fix: ...`, `chore: ...`, `docs: ...`).

---

## 5. Open a Pull Request

1. Push your branch to your fork:
   ```bash
   git push origin feat/your-feature-name
   ```
2. Open a Pull Request against `main` on GitHub.
3. In your PR description, include:
   - A concise summary of what changed and why.
   - How you tested the change (e.g., `./gradlew test`, device/emulator testing).
   - Before/after screenshots or screen recordings for UI changes.

By contributing to BookNest, you agree that your contributions will be licensed under the [MIT License](LICENSE).
