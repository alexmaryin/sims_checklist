# Tasks

## 1. Settings persistence and onboarding state

- [x] 1.1 Add `AppSettings` with `shownOnboardingHints` and `AppSettingsRepository` using `<appDataDir>/settings.json`, including defaults for missing/corrupt data, cached reads, synchronized updates, temp-file plus atomic replace, and reset. Verify `AppSettingsRepositoryTest` covers first run, restart persistence, corrupt/empty file fallback, unknown fields, concurrent marks, reset, and a failed write leaving the previous settings readable.
- [x] 1.2 Add `OnboardingController` with `isShown`, `markShown`, and `reset`. Verify unit tests cover a hint becoming shown, duplicate marking being a no-op, and reset clearing only onboarding progress.
- [x] 1.3 Add `di/settingsModule.kt` and register it in both `AppAndroid` and desktop `main.kt`. Verify the desktop app starts without Koin resolution errors and the shared module compiles.
- [x] 1.4 Update `docs/storage.md` with `settings.json`, its purpose, and its shape. Verify the documented path and JSON example match the implemented model.

## 2. Hint catalog and reusable host

- [x] 2.1 Add `OnboardingScreen` and the `OnboardingHint` enum with the existing `MainMenu` hint, including screen, order, text, optional title, and placement. Verify a unit test asserts unique enum IDs, non-blank text, and stable ordering within each screen.
- [x] 2.2 Extract hint selection into a plain function. Verify unit tests cover lowest-order selection, skipping already-shown hints, skipping hints whose anchor is not on screen, and the no-pending case.
- [ ] 2.3 Add `LocalOnboardingRevealState` and `Modifier.onboardingHint(...)` with a no-op fallback outside a host. Verify the shared module compiles and the modifier resolves the host state in a desktop smoke check.
- [x] 2.4 Implement `OnboardingHost` with one `Reveal` instance, a snapshot loop that presents a pending hint when its anchor appears, dismissal on target tap, outside tap, or the dismiss control, and serial presentation so only one overlay is active. Verify the host compiles and its selection tests pass.
- [x] 2.5 Implement the shared balloon with optional title, text, and a dismiss control, plus placement mapping to the matching arrow direction. Verify the rendering compiles and the placement mapping has unit coverage.
- [ ] 2.6 Verify with a conditional or lazy-list anchor that a hint is not marked shown while the anchor is absent, and is presented once the anchor appears. Verify the overlay closes without blocking the screen.
- [x] 2.7 Gate hints inside lazy lists on actual viewport visibility with `LazyListState.rememberVisibleAnchor`, and pause list scrolling while a hint is presented. Verify a composed but off-screen or partially visible item does not trigger a hint.

## 3. Main screen migration and developer workflow

- [x] 3.1 Expose `val onboarding: OnboardingController` on `MainEventExecutor` and inject it in `AircraftList`. Verify the shared module compiles and the main screen can read the controller.
- [ ] 3.2 Wrap `AircraftListScreen` content in `OnboardingHost(..., OnboardingScreen.Main)`. Verify on desktop that the first launch shows the main-menu hint once and a restart after completion shows no hint.
- [ ] 3.3 Remove the local `Reveal`, `LaunchedEffect`, and inline balloon from `MainToolsMenu`, and add `Modifier.onboardingHint(OnboardingHint.MainMenu)` to the launcher. Verify tapping the highlighted launcher dismisses the hint without opening the menu, and the menu opens normally after the hint is dismissed.
- [x] 3.4 Remove the obsolete `commonUi/reveals/Keys.kt` and any remaining references. Verify a repository search finds no `commonUi.reveals` usage and the shared module builds.
- [ ] 3.5 Add a `BuildKonfig.DEBUG`-guarded reset action near the existing debug database action. Verify reset makes the main-menu hint appear again on the next screen entry.
- [x] 3.6 Document the three-step process for adding a hint (catalog entry, anchor modifier, host wrapper if the screen has none) in `docs/onboarding.md`. Verify the examples match the implemented APIs and the screen-wrapping rule is stated.

## 4. Integration verification

- [x] 4.1 Run `.\gradlew.bat :shared:desktopTest` and confirm all settings, controller, state-holder, and catalog tests pass.
- [x] 4.2 Run `.\gradlew.bat :android:assembleDebug` and confirm the Android build succeeds with the new DI module and host.
- [ ] 4.3 Run the scenario matrix on desktop and Android: a hint appears when its target appears; dismissing one hint does not mark other hints shown; the next available hint is presented in order; tap-target and outside-tap dismiss without running the target action; restart does not repeat a dismissed hint; leaving mid-hint repeats it later; reset replays it; a lazy-list target presents its hint only when fully visible and scrolling has stopped, and the list is paused while the hint is shown; a composed but off-screen or partially visible item does not trigger a hint; a screen with no pending hints shows no overlay.
- [x] 4.4 Run `openspec validate "add-onboarding-hints" --strict` and confirm the change remains valid after implementation.

## Workflow follow-up

- Archive the change after the project's review requirements are satisfied.
- Verify the archived onboarding and settings specs are present under `openspec/specs/`.
