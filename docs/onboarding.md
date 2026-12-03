# Onboarding hints

Onboarding hints are short, one-time callouts that point at a UI element. They are presented
once per install, as soon as their target appears on screen, and remembered in `settings.json`
(see [storage.md](storage.md)).

The hint overlay is not implemented per screen. A single `OnboardingHost` owns the Reveal state,
the overlay, and the hint selection; feature composables only mark their anchor. Adding a hint
takes three steps.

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
- `screen` selects which screen's host presents the hint.
- `order` sorts hints within that screen; the lowest pending hint is presented first when several
  targets are on screen at the same time.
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

Prefer anchors that are part of the screen hierarchy rather than inside a closed menu or dialog.
The hint is presented only when the anchor is actually visible: an anchor inside a lazy list that is
composed off-screen or only partially visible does not trigger a hint.

For list items, gate the anchor on the item being fully visible and the list being idle, and lock
the list while the hint is shown:

```kotlin
val listState = rememberLazyListState()
val firstProcedure by listState.rememberVisibleAnchor(items) { it.category == Category.PROCEDURE }
val overlayShown = LocalOnboardingRevealState.current?.isVisible == true

LazyColumn(state = listState, userScrollEnabled = !overlayShown) {
    itemsIndexed(items) { index, item ->
        Card(
            modifier = Modifier.onboardingHintIfOnly(OnboardingHint.Procedure) { index == firstProcedure }
        ) { /* ... */ }
    }
}
```

`rememberVisibleAnchor` returns the item index only while that item is completely inside the
viewport and the list is not scrolling; otherwise it returns `-1`, so no anchor is registered.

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

- Each pending hint is presented on its own when its target appears on screen. Hints are not
  chained into a tour, so the user does not have to complete one hint before another can appear.
- When several pending targets are on screen, the lowest `order` is presented first. Only one
  hint balloon is shown at a time; dismissing it presents the next available pending hint.
- `Got it`, tapping the highlighted target, or tapping outside the balloon marks the hint as shown
  and closes it. The highlighted element's normal action does not run from that tap.
- A hint whose target is not fully visible is simply not presented; it remains pending and appears
  when the target is fully visible and, for a list, no longer scrolling. Items composed by a lazy
  list outside the viewport do not trigger a hint.
- While a hint is presented on a list item, the list does not scroll, so the highlighted item stays
  in place.
- Leaving the screen or killing the app during a hint leaves it unshown; it is presented again
  when its target appears on a later visit.
- Reset shown hints with the debug-only `Reset onboarding hints` action on the main screen. The
  reset takes effect the next time a screen is opened.
