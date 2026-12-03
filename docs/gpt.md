I've looked at your `AircraftListScreen.kt` Currently, you have this extension:

```
@Composable
private fun Modifier.onboardingHintFirstOnly(
    index: Int,
    hint: OnboardingHint
): Modifier =
    if (index == 0) onboardingHint(hint) else this
```

I would separate **the condition determining which item is selected** from **the conditional application of a modifier**. This gives you a reusable solution without coupling the `Modifier` extension to the list structure.

## **1. Generic functional Modifier extension**

You can introduce an extension that works with any modifier, not just onboarding hints:

```
@Composable
inline fun Modifier.applyIf(
    predicate: () -> Boolean,
    block: @Composable Modifier.() -> Modifier
): Modifier =
    if (predicate()) block(this) else this
```

Now you can use it for any condition and any modifier.

**First item of the whole list:**

```
Modifier
    .applyIf({ index == 0 }) {
        onboardingHint(OnboardingHint.Checklist)
    }
    .padding(1.dp)
```

**First item matching a specific condition:**

In your project, for example, custom aircraft are identified using `CUSTOM_PREFIX`.

Calculate the index before constructing the `LazyColumn`:

```
val aircraftList = state.value.aircraftList

val firstCustomIndex = remember(aircraftList) {
    aircraftList.indexOfFirst {
        it.photo.startsWith(CUSTOM_PREFIX)
    }
}
```

Then inside `itemsIndexed`:

```
Modifier
    .applyIf({ index == firstCustomIndex }) {
        onboardingHint(OnboardingHint.RemoveAircraft)
    }
```

Here, `RemoveAircraft` is an illustrative new onboarding hint.

If no item matches the predicate, `indexOfFirst` returns `-1`, so the modifier will not be applied to any item.

## **2. A more readable domain-specific extension**

If you want to preserve the concise syntax of your existing onboarding code, you can build another extension on top of `applyIf`:

```
@Composable
inline fun Modifier.onboardingHintIf(
    hint: OnboardingHint,
    predicate: () -> Boolean
): Modifier =
    applyIf(predicate) {
        onboardingHint(hint)
    }
```

Now the usage becomes particularly clean.

First aircraft:

```
Modifier.onboardingHintIf(OnboardingHint.Checklist) {
    index == 0
}
```

First custom aircraft:

```
Modifier.onboardingHintIf(OnboardingHint.RemoveAircraft) {
    index == firstCustomIndex
}
```

Any arbitrary condition:

```
Modifier.onboardingHintIf(OnboardingHint.FuelCalculator) {
    index == 0 && someCondition
}
```

## **3. First item of every type**

If you also want to identify the first occurrence of every item type, you can create a generic collection extension:

```
inline fun <T, K> List<T>.firstIndicesBy(
    selector: (T) -> K
): Map<K, Int> =
    buildMap {
        this@firstIndicesBy.forEachIndexed { index, item ->
            val key = selector(item)

            if (key !in this) {
                put(key, index)
            }
        }
    }
```

For example, consider the following list:

Index

Aircraft

Type

0

Boeing 737

&#x20;First of its type

Bundled

1

Airbus A320

Bundled

2

Challenger 650

&#x20;First of its type

Custom

3

Boeing 727

Custom

4

Boeing 777

Bundled

Calculate the indices:

```
val firstIndices = remember(aircraftList) {
    aircraftList.firstIndicesBy {
        it.photo.startsWith(CUSTOM_PREFIX)
    }
}
```

Or, assuming your model has a `type` property:

```
val firstIndices = remember(aircraftList) {
    aircraftList.firstIndicesBy { it.type }
}
```

Then:

```
Modifier.onboardingHintIf(hint) {
    index == firstIndices[item.type]
}
```

The indices of all types are calculated in a single O(n) traversal, with an average O(1) lookup for each item.

## **4. Important consideration with LazyColumn**

I would avoid doing something like this:

```
Modifier.onboardingHintIf(hint) {
    index == aircraftList.indexOfFirst {
        it.photo.startsWith(CUSTOM_PREFIX)
    }
}
```

Although it works, it unnecessarily searches the list whenever the corresponding predicate is evaluated.

Also, avoid using a mutable predicate that remembers whether a matching item has already been encountered. `LazyColumn` does not guarantee that items will be composed sequentially, and recomposition can occur independently.

Calculating indices outside `LazyColumn` makes the result deterministic regardless of scrolling and recomposition. Using `remember(aircraftList)` assumes that your list is replaced rather than mutated in place.

## **What I would use in your project**

For your current requirements, I would keep just these two reusable extensions:

```
@Composable
inline fun Modifier.applyIf(
    predicate: () -> Boolean,
    block: @Composable Modifier.() -> Modifier
): Modifier =
    if (predicate()) block(this) else this


@Composable
inline fun Modifier.onboardingHintIf(
    hint: OnboardingHint,
    predicate: () -> Boolean
): Modifier =
    applyIf(predicate) {
        onboardingHint(hint)
    }
```

And use the standard Kotlin `indexOfFirst` to determine the target item.

This approach is declarative, stateless, composable, compatible with Kotlin Multiplatform, and easily extensible. It also makes your original `onboardingHintFirstOnly` extension redundant without introducing unnecessary abstractions.
