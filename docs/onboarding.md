# Onboarding hints

Onboarding hints are short, one-time callouts that point at a UI element. They are presented
once per install, in catalog order, and remembered in `settings.json` (see
[storage.md](storage.md)).

The hint overlay is not implemented per screen. A single `OnboardingHost` owns the Reveal state,
the overlay, and the sequencing; feature composables only mark their anchor. Adding a hint takes
three steps.

## 1. Add a catalog entry

Add an enum constant to `OnboardingHint` in
`shared/src/commonMain/kotlin/commonUi/onboarding/OnboardingHint.kt`:

```kotlin
enum class OnboardingHint(
    val screen: OnboardingScreen,
    val order: Int,
    val text: String,
    val title: String? = null,
    val placement: OnboardingPlacement = OnboardingPlacement.Bottom,
) {
    MainMenu(
        screen = OnboardingScreen.Main,
        order = 10,
        text = "All helpful functions are live here",
        placement = OnboardingPlacement.Start,
    ),

    NewFeature(
        screen = OnboardingScreen.Main,
        order = 20,
        title = "New feature",
        text = "Try the new tool here",
    ),
}
```

- The enum constant name is the persisted identifier. Renaming it deliberately makes the hint
  unshown again, which is how a redesigned hint is replayed.
- `screen` selects which screen's tour presents the hint.
- `order` positions the hint within that screen; lower values are presented first.
- `title` is optional. `placement` defaults to `Bottom` with the balloon below the target.
- Each hint must have exactly one anchor on its screen, because Reveal keys are unique inside one
  Reveal state.

## 2. Mark one anchor

Apply `Modifier.onboardingHint(...)` to the element the hint points at:

```kotlin
IconButton(
    modifier = Modifier.onboardingHint(OnboardingHint.NewFeature),
    onClick = { /* normal action */ },
) {
    Icon(painter = painterResource(Res.drawable.new_tool), contentDescription = "New tool")
}
```

The anchor registers itself with the host and stays a no-op outside an `OnboardingHost`, so the
composable can be previewed or reused without onboarding wiring.

Prefer anchors that are always composed and visible. A target that only exists after opening a
menu or while a lazy list item is on screen is not found: the hint stays unshown and is retried on
a later visit, but it will not interrupt the user during the current one.

## 3. Wrap the screen (once per screen)

Wrap the root content of the screen in `OnboardingHost`. If the screen already has a host, only
step 1 and step 2 are needed.

```kotlin
@Composable
fun AircraftListScreen(component: MainEventExecutor) {
    OnboardingHost(
        controller = component.onboarding,
        screen = OnboardingScreen.Main,
    ) {
        AircraftListContent(component)
    }
}
```

The controller comes from the feature component and is backed by Koin:

```kotlin
val onboarding: OnboardingController
```

## Behavior

- Pending hints are `catalogFor(screen) - shown`, sorted by `order`.
- `Next` (or tapping the highlighted target) marks the current hint shown and moves on.
- `Skip`, or tapping outside the target, marks the current and all remaining hints on that screen
  as shown.
- The last hint shows `Done` instead of `Next`.
- Leaving the screen or killing the app during a hint leaves it unshown; it is presented again on
  the next visit.
- A target that never becomes available stops the tour for that visit without marking the hint.
- Reset shown hints with the debug-only `Reset onboarding hints` action on the main screen. The
  reset takes effect the next time a screen is opened.
