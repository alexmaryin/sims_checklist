# Spec Delta

## Purpose

Defines how the app introduces features through short, one-time onboarding hints that point at a
specific UI element, appear when that element is on screen, are sorted by a deliberate order, and
are remembered across launches.

## ADDED Requirements

### Requirement: Central hint catalog

The system SHALL maintain a single catalog of onboarding hints. Each hint SHALL have a stable identifier, a target screen, a presentation order within that screen, and display text.

#### Scenario: Hints are grouped by screen

- **WHEN** a hint is defined
- **THEN** it declares exactly one target screen and a position in that screen's presentation order

#### Scenario: Stable identity

- **WHEN** the app is updated and a previously defined hint keeps its identifier
- **THEN** the app continues to treat that hint as the same hint for shown-state purposes

#### Scenario: New hint in a later release

- **WHEN** a release adds a new hint to the catalog
- **THEN** that hint is treated as not yet shown, regardless of which other hints were already shown

### Requirement: Hints are presented when their target appears

The system SHALL present a hint that has not yet been marked as shown as soon as the UI element it targets is composed, laid out, and actually visible on screen. Presentation SHALL NOT wait for another hint to be completed or dismissed. For a target inside a scrolling list, the item SHALL be fully inside the viewport and the list SHALL NOT be scrolling before the hint is presented.

#### Scenario: Target appears on a first visit

- **WHEN** the user opens a screen and the target of a pending hint appears
- **THEN** that hint is presented automatically

#### Scenario: Several targets are on screen

- **WHEN** the targets of several pending hints are on screen at the same time
- **THEN** the hint with the lowest presentation order is presented first

#### Scenario: No pending hints

- **WHEN** the user opens a screen and every hint for that screen has already been shown
- **THEN** no hint overlay is presented and the screen behaves normally

#### Scenario: Returning to a screen

- **WHEN** the user leaves a screen and later returns after dismissing a hint
- **THEN** that hint is not presented again

#### Scenario: Target appears later

- **WHEN** the target of a pending hint is not on screen yet and later appears, for example after scrolling a lazy list
- **THEN** the hint is presented when the target is fully visible and the list has stopped scrolling

#### Scenario: Target is composed but not visible

- **WHEN** a lazy list composes an item that is outside the viewport or only partially inside it
- **THEN** no hint is presented for that item, even though its anchor exists in the composition

### Requirement: One hint at a time

The system SHALL present at most one onboarding hint at a time.

#### Scenario: Another target appears while a hint is presented

- **WHEN** the target of another pending hint appears while a hint is already presented
- **THEN** the presented hint remains and the other hint is considered after the presented hint is dismissed

#### Scenario: Navigating away from an active hint

- **WHEN** the user navigates to another screen while a hint overlay is open
- **THEN** the previous overlay is dismissed and at most one hint is visible

### Requirement: List scrolling is paused while a hint is presented

While a hint is presented for an item inside a scrolling list, the system SHALL keep that list from scrolling so the highlighted target stays fully visible and in place.

#### Scenario: User tries to scroll while the hint is shown

- **WHEN** a hint is presented on a list item and the user attempts to scroll the list
- **THEN** the list does not move and the hint remains on its target

#### Scenario: Scrolling after dismissal

- **WHEN** the hint is dismissed
- **THEN** the list scrolls normally again

### Requirement: Consistent hint overlay

Every presented hint SHALL use the same overlay presentation: the hint text and a single control to dismiss the hint. The overlay SHALL NOT require the user to advance through a tour or interact with the highlighted element.

#### Scenario: Any hint is presented

- **WHEN** a hint is presented
- **THEN** the overlay shows its text and a dismiss control, without a tour position indicator or a next-stage control

#### Scenario: Dismissing

- **WHEN** the user activates the dismiss control
- **THEN** only that hint is marked as shown and its overlay closes

#### Scenario: Tapping outside the highlighted target

- **WHEN** the user taps the overlay outside the highlighted target
- **THEN** that hint is marked as shown and its overlay closes

### Requirement: Highlighted target interaction

While a hint is presented, the highlighted target SHALL be visually emphasized. Tapping it SHALL dismiss the hint and SHALL NOT run the target's normal action from that tap.

#### Scenario: Tapping the highlighted target

- **WHEN** a hint is presented and the user taps the highlighted element
- **THEN** the hint is marked as shown and closes

#### Scenario: Normal action after dismissal

- **WHEN** no hint is presented
- **THEN** tapping the element performs its normal action

### Requirement: Hint state is persisted

The system SHALL persist the identifiers of hints that were dismissed. A hint whose identifier is not persisted SHALL be treated as not yet shown.

#### Scenario: Restart preserves progress

- **WHEN** the user dismisses a hint and later restarts the app
- **THEN** that hint is not presented again

#### Scenario: Unfinished hint after leaving

- **WHEN** the user leaves a screen while a hint is presented without dismissing it
- **THEN** that hint remains not yet shown and may be presented on a later visit

#### Scenario: App exits during a hint

- **WHEN** the app is terminated while a hint is presented without the user dismissing it
- **THEN** that hint remains not yet shown after the next launch

### Requirement: Unavailable target handling

If the element targeted by a pending hint is not present, is outside the visible viewport, or is only partially visible, the system SHALL NOT mark that hint as shown. The hint SHALL remain pending and SHALL be presented when the target is fully visible.

#### Scenario: Target is behind a closed menu or dialog

- **WHEN** a pending hint targets an element that exists only after the user opens a menu or dialog
- **THEN** the hint is not marked as shown and no overlay is left blocking the screen

#### Scenario: Target is off-screen in a lazy list

- **WHEN** a pending hint targets a list item that is composed beyond the viewport or only partially inside it
- **THEN** the hint remains pending and is not presented until that item is fully visible and the list is not scrolling

### Requirement: Reset shown hints

The system SHALL provide a way to clear the stored shown-hint state so hints can be presented again.

#### Scenario: Reset

- **WHEN** the user or a developer clears the shown-hint state
- **THEN** every hint in the catalog is treated as not yet shown

#### Scenario: Hints after reset

- **WHEN** the shown-hint state is cleared and the user opens a screen with hints
- **THEN** that screen's hints are presented again as their targets appear
