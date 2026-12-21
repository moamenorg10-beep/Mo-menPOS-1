# Step 08 - AppIcons as vector drawables (plan 3.4)

Goal: replace the generated Kotlin `ImageVector` definitions (`ui/icons/AppIcons*.kt`, ~120 icons) with Android vector drawables
under `app/src/main/res/drawable/` (names `ic_<name>.xml`, `android:autoMirrored="true"` where the Kotlin version used autoMirror).

Do:
1. Convert each icon's path data to a vector drawable (same viewport 24x24 and fill). Write a small throwaway script for this; do
   not commit the script.
2. Keep call sites unchanged where possible: keep the `Icons.Default.X` style accessors implemented with
   `ImageVector.vectorResource(R.drawable.ic_x)` only if every call site is inside a composable; if some call sites are outside
   composition, migrate them to `painterResource`/`vectorResource` at the call site.
3. Delete `AppIcons*.kt`, `AppIconsPart*.kt` and their baseline entries.
4. If conversion cannot be done without changing behaviour or visuals, stop early, leave the Kotlin icons, document why in
   `docs/ROADMAP.md`, and finish green. Do not leave a half-converted state.
