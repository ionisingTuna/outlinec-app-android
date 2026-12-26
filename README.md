# Outlinec

https://github.com/user-attachments/assets/1480d231-143f-4e8e-ba90-600887050a47

[Watch the 8 second promo](promo/promo.mp4)

A minimal Android outliner MVP: nested bullet outlines with indent/outdent,
collapse/expand, edit, delete, and automatic local saving (JSON in app storage).

Built in one pass, no third-party dependencies: plain Java + the Android SDK,
programmatic UI, minSdk 24, targetSdk 34.

## Screenshots

![Synthetic Outlinec screenshot with a fictional nested outline](screenshots/synthetic-outline.png)

![Synthetic Outlinec screenshot with a fictional rename dialog](screenshots/synthetic-edit.png)

Synthetic screenshots with fictional notes.

## Features

- Tap an item to select it; tap again to collapse/expand its children
- Add creates a child of the selected item (top-level when nothing is selected)
- Out / In buttons move items between outline levels
- Long-press or Edit to rename; Delete removes an item (confirms when it has children)
- Everything persists automatically between launches

## Build

Gradle 8.2+ and the Android SDK (platform 34, build-tools 34):

    gradle assembleDebug

Output: `app/build/outputs/apk/debug/app-debug.apk` (debug-signed).

## Architecture

```mermaid
flowchart TD
    A["MainActivity.java: native Android outline UI"] --> B["Select, add, rename or move a bullet"]
    B --> C["Update the nested outline"]
    C <-->|"Read and save"| D["JSON in app storage"]
    C --> E["Redraw the list and collapsed branches"]
```

## Local setup

```mermaid
flowchart TD
    A["Gradle 8.2+ and Android SDK / build tools 34"] --> B["gradle assembleDebug"]
    B --> C["app/build/outputs/apk/debug/app-debug.apk"]
    C --> D["Install the debug APK on an Android device or emulator"]
```
