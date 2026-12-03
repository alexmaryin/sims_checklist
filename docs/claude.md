Thanks, that's the helper I needed:

```kotlin
private fun Modifier.onboardingHintFirstOnly(index: Int, hint: OnboardingHint): Modifier =
    if (index == 0) onboardingHint(hint) else this
```

The plan is to stop passing `index` and have the *list* produce a predicate. The first matching index is computed once per list instead of once per item, and the predicates stay composable.

### 1. Predicates built from the list

```kotlin
/** Answers "should the modifier apply to the item at this position?" */
typealias ItemPredicate<T> = (index: Int, item: T) -> Boolean

/** The first item of the whole list. */
fun <T> List<T>.first(): ItemPredicate<T> = { index, _ -> index == 0 }

/** The first item matching [condition]. The index is resolved once, not per item. */
fun <T> List<T>.firstWhere(condition: (T) -> Boolean): ItemPredicate<T> {
    val firstIndex = indexOfFirst(condition)
    return { index, _ -> index == firstIndex }
}

/** The first item of every run with the same [key], e.g. a section start. */
fun <T, K> List<T>.firstOfEachGroup(key: (T) -> K): ItemPredicate<T> =
    { index, item -> index == 0 || key(this[index - 1]) != key(item) }

// optional combinators
infix fun <T> ItemPredicate<T>.and(other: ItemPredicate<T>): ItemPredicate<T> =
    { i, item -> this(i, item) && other(i, item) }

infix fun <T> ItemPredicate<T>.or(other: ItemPredicate<T>): ItemPredicate<T> =
    { i, item -> this(i, item) || other(i, item) }

operator fun <T> ItemPredicate<T>.not(): ItemPredicate<T> =
    { i, item -> !this(i, item) }
```

### 2. Generalized helper (replaces `onboardingHintFirstOnly`)

```kotlin
/** Adds [hint] to this chain for the items accepted by [predicate]. */
@Composable
private fun <T> Modifier.onboardingHintWhen(
    hint: OnboardingHint,
    predicate: ItemPredicate<T>,
    index: Int,
    item: T,
): Modifier = if (predicate(index, item)) onboardingHint(hint) else this
```

### 3. Usage in your `LazyColumn`

The `LazyColumn { }` content lambda isn't composable, so there's no `remember` here. It doesn't need one, because the lambda is re-run only when the list or scroll state changes, and building each predicate is a single O(n) pass.

```kotlin
LazyColumn(...) {
    val aircraft = state.value.aircraftList
    val isFirst = aircraft.first()
    val isFirstCustom = aircraft.firstWhere { it.photo.startsWith(CUSTOM_PREFIX) }

    itemsIndexed(aircraft) { index, item ->
        Card(
            modifier = Modifier
                .clickable { component(MainScreenEvent.SelectAircraft(item.id)) }
                .onboardingHintWhen(OnboardingHint.Checklist, isFirst, index, item)
                .padding(1.dp)
        ) {
            // ...
            IconButton(
                onClick = { component(MainScreenEvent.SelectFuelCalculator(item.id)) },
                modifier = Modifier.onboardingHintWhen(OnboardingHint.FuelCalculator, isFirst, index, item)
            ) { /* ... */ }
        }
    }
}
```

Your second case, "first item of a given type", is `isFirstCustom` above. You could attach it to the delete `IconButton` with a new hint (for example `OnboardingHint.RemoveCustom`), so the hint appears on the first user-added aircraft rather than on a bundled one.

### Notes

- **Combining:** `aircraft.first() or aircraft.firstWhere { ... }` gives "first overall or first custom", and `!aircraft.first()` gives everything except the first.
- **Sealed item types:** if the list ever mixes types, `inline fun <T, reified R : T> List<T>.firstOfType() = firstWhere { it is R }` is a one-line addition.
- **Empty or no match:** `indexOfFirst` returns `-1`, which no index equals, so the predicate is simply never true.
- **Dropping the `item` parameter:** you don't strictly need it in `ItemPredicate` for these three predicates, since all the information is in `index`. I kept it so conditions that depend on the item (such as `firstOfEachGroup`) fit the same type. If you'd rather keep it minimal, use `typealias ItemPredicate = (Int) -> Boolean` and drop `item` everywhere.