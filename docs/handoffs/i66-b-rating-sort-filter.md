Slice: i66-b
Branch: claude/i66-b-rating-sort-filter
Issue: #66. Last slice: PR body uses `Closes #66`.
Depends on: i66-a (`RatingRepository.ratings()`). No Room change in this slice.
Gate: the automated gate in docs/WORKFLOW.md. Fadli checks the release on his phone.

I66-B SORT AND FILTER BY RATING

WHAT FADLI WANTS
"Rating" as a sort option and a "minimum rating" filter in the Sort & Filter sheet of the Library tracks list.

PM DECISIONS
1. Sort `RATING` (new `SortOrder` entry, last in the list): highest rating first, unrated tracks after all rated ones, ties by title (lowercase), like the other orders. `SortDirection.REVERSED` reverses the rated part (lowest first) but unrated tracks still stay last.
2. Filter "minimum rating": off (default), or 1 to 5 stars. When set to N, only tracks rated N or higher are shown; unrated tracks are hidden. It combines with "favorites only" as AND. In the sheet it is one row of choices (off, 1-5) in the existing filter section, built from existing sheet parts (`OptionRow` style), not a new visual language. 48dp targets, TalkBack labels ("minimum rating 3 of 5", "minimum rating off").
3. Persisted with the other sort/filter choices in `PreferencesRepository` (new key, default off). `SortFilterDraft` gets the field; `reset()` turns it off; `isModified()` sees it.
4. A minimum rating that empties the list shows the existing filtered-empty state, no new copy beyond what that state already says (if it names only favorites, make its copy generic, e.g. "no songs match this filter").

SCOPE
- `SortOrder.RATING`, `SortFilterDraft.minRating: Int?`, `PreferencesRepository` key, `LibraryViewModel` combines the ratings flow into the sort/filter (dispatcher injection for any `combine`/`flowOn`, per the hard rules), the pure sort/filter function in `LibraryViewModel.kt` takes the ratings map.
- `SortFilterSheet`: sort option "rating", filter row "minimum rating", passing the new value through `onApply`.

TESTS FIRST (test-writer)
- Pure sort/filter: rating order with unrated last and title ties; reversed keeps unrated last; min rating 3 hides unrated and 1-2; AND with favorites only.
- `SortFilterDraft`: reset clears minRating, isModified sees it.
- `LibraryViewModel`: a rating change re-sorts the list; the preference round-trips.
- Screenshots: Sort & Filter sheet with the new option and filter row. Record, then LOOK.

DONE MEANS
- `ci` green. Sorting by rating and filtering by minimum rating work in the Library tracks list and survive an app restart (prefs); on-device behaviour stated as unverified in docs/status/i66-b.md.
- PR `## Catatan rilis` (plain Indonesian), e.g.: "Di Urut & Filter sekarang ada urutan berdasarkan rating dan filter rating minimal."

NOT IN THIS SLICE
- Rating markers in rows, smart shuffle (#67), Room changes, new dependency.
