# Native macOS App (SwiftUI)

`ChefMateMac` is a native macOS app: a SwiftUI shell over the same Kotlin BLoCs, SQLDelight database
and Supabase sync as the other clients. It shares its screens with the iOS SwiftUI app
([ios-swiftui-redesign.md](ios-swiftui-redesign.md)).

It sits **beside** the Compose desktop app (`:client:composeApp:run`), which is still what ships on
the Mac App Store. The two use different bundle ids and sandbox containers, so they never share a
local database or settings.

## Run it

Open `iosApp/iosApp.xcodeproj`, pick the **ChefMateMac** scheme and run. Needs an Apple silicon Mac
on macOS 15 or later. To run on sample data with no backend (debug builds only), add the launch
argument `-screenshotMode`.

## How it fits together

| Piece | Where |
|---|---|
| Kotlin target | `macosArm64()`, registered for every module by `KmpLibraryConventionPlugin` |
| Darwin code shared with iOS | each module's `appleMain` |
| macOS-only Kotlin (graph, `RootBlocProvider`) | `client/composeApp/src/macosMain` |
| Window, sidebar, menu commands | `iosApp/ChefMateMac/Shell` |
| Screens | `iosApp/iosApp/Redesign`, compiled into both apps |
| iOS API stand-ins | `iosApp/ChefMateMac/Compat` |

`RootStackModel` flattens the Decompose stack into navigation entries for both shells. iOS renders
them in a tab bar (`RedesignRootView`), the Mac in a `NavigationSplitView` (`MacRootView`).

### Working on shared screens

- Files under `iosApp/iosApp` compile into **both** apps. Ones that can't (UIKit hosting, App
  Intents, Live Activities) are listed as membership exceptions of the `ChefMateMac` target.
- An iOS-only modifier needs a stand-in in `Compat/SwiftUICompat.swift`; keep `#if os(iOS)` for the
  few places where behavior really differs.
- `Compat/PhoneDesign.swift` gives shared screens the iOS look for unstyled buttons, menus, fields,
  forms and sheets. It shadows `.sheet`, `ToolbarItem` and `ToolbarItemGroup`, so toolbars stay native.
- Links can bring the tabs above screens that were already open. Mac code should use
  `RootStackModel.shownEntries`, not `mainEntries`.
- Compose screens are never hosted on the Mac. A screen without a SwiftUI version shows a
  "Not available on Mac yet" placeholder there.
- An `expect` in a shared module needs a macOS `actual`, in `appleMain` or `macosMain`.

## Not there yet

- **Subscriptions:** purchases-kmp has no macOS artifact. Gated features tell people to subscribe on
  their phone; admin-granted premium works.
- **Crash reporting:** bugsnag-kmp has no macOS artifact.
- **Universal links:** only the `chefmate://` scheme opens the app.
- **Distribution:** no signing profile, Fastlane lane or CI job.
