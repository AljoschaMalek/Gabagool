# Gabagool

Fast, local-first Android nutrition & weight-trend tracker built in Kotlin + Jetpack Compose — designed as a zero-bloat personal replacement for Cronometer.

## Features (v0.2.0)
- **Local Food Database (German + English friendly):** Pre-seeded with ~38 whole-food staples (*Magerquark, Skyr, Haferflocken, Flohsamenschalen, Hähnchenbrust, Eier, Kartoffeln, Whey*, etc.) with shorthand aliases (`mq`, `hf`, `fs`, `ei`) and German + English names.
- **Fast Shorthand Quick-Add & Inline Kitchen Math:** Type `mq 250`, `hf 500/3`, `whey 1.5x`, or `ei 3` directly into the quick-add bar. Spaces and units work too (`mq 500 / 3`, `kart 1.5 kg`). Numbers up to 10 count portions, except for spoon-sized foods, where 5 and up means grams (`oil 10` is 10 g).
- **Barcode Scanner (CameraX + ML Kit + Open Food Facts):** Checks your local Room DB first, falls back to Open Food Facts (great German supermarket coverage), and caches products locally forever.
- **Kitchen Scale "Bowl Mode":** Enter cumulative scale readings (`0 → 250 → 310 → 325`) without hitting tare to log an entire bowl at once.
- **Batch-Cook / Pot-Weight Recipes:** Add raw ingredients, weigh the finished cooked pot, and log any scooped gram portion accurately.
- **3-Second Quick Estimate & Meal Presets:** Log rough estimates (`Döner`, restaurant meals) or repeat yesterday / saved presets with `0.5x–2x` multipliers.
- **4:00 AM Configurable Day Rollover & Weekly Calorie Bank:** Late-night snacks stay on the right logical day, plus a rolling bank over the last 7 finished days that ignores unlogged ones.
- **Gabagool Facts:** The day as a nutrition label, with the budget as a salami at 100 kcal per slice. Protein and fiber can go by their RPG names (*Armor*, *Hunger Shield*), and a Maintenance Day gets a longer salami.
- **Undo and Edit:** Tap a logged item to change its amount, swipe it left to remove it. Logging and removing can be undone.
- **"What Fits Remaining Macros?" Solver:** Pure-math 1- and 2-item combinations from your tagged staples to land right on your remaining calories & protein.
- **Gap-Safe Weight Trend & Adaptive TDEE:** Continuous-time exponential moving average (`1 - exp(-Δt / τ)`) handles skipped weigh-in days gracefully and estimates your real maintenance calories from about 10 days of data (4+ weigh-ins, 5+ logged days).
- **Generic Recurring Reminders:** Schedule local Android notifications for anything (hydration, weigh-ins, fiber, meals) with custom times and day-of-week masks.
- **Backwards-Compatible Data & Versioned JSON Backups:**
  - Canonical metric storage (`g`, `kg`, `kcal`) so switching display units (`kg/lb`, `g/oz`, `kcal/kJ`) converts all history seamlessly.
  - Retroactive unit/nutrition adjustment policy when editing existing foods or default portions.
  - Explicit Room schema exports (`app/schemas/`) + versioned JSON export/import backup pipeline.
  - All UI copy externalized in `strings.xml` for clean future German (`values-de`) localization.

## Build
```bash
./gradlew testDebugUnitTest assembleDebug
```
The debug APK is output to `app/build/outputs/apk/debug/app-debug.apk`.

## Credits
Typeface: [Archivo](https://github.com/Omnibus-Type/Archivo), SIL Open Font License 1.1 (`art/fonts/Archivo-OFL.txt`).
