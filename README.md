# MAF Planner

Native Android study planner (Kotlin, Jetpack Compose, Material 3, Room). Persian (RTL) by default, English optional.

## Get the APK (no Android Studio needed)
1. Create a new GitHub repository and upload all files from this folder (keep the `.github` folder).
2. Open the **Actions** tab -> **Android Build** -> **Run workflow** (it also runs on every push to `main`).
3. When it finishes, open the run and download **MAF-Planner-debug-apk** under *Artifacts*. Unzip it to get `app-debug.apk`.
4. Copy the APK to your phone and install it (allow "install unknown apps" if asked).

If the build fails, open the failed step and send me the error text; I will fix it.

## Implemented (v0.1)
Planner (day/week/list/Jalali calendar, breaks, priorities, missed-task rescheduling), dashboard with real data,
stopwatch/countdown/pomodoro with foreground service + timestamp-based state, session history and productivity flag,
statistics with charts, mistakes and exams with analysis, subjects/topics, goals, MAF import (validated, previewed) and export,
CSV export of sessions, Persian/English, light/dark.

## Not yet implemented
Backup/restore, PDF reports, scheduled reminders (WorkManager), sharing .maf via share sheet, partial task progress,
bundled Persian font (system font is used), signed release workflow.

The project has not been compiled by its author's tools; the first GitHub build is its first real compile.
