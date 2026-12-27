# MelodyHUD — Forge 1.20.1

A client-side Minecraft music HUD prototype with a clean, Apple Music-inspired visual direction.

## Current milestone (0.1.0)
- Forge 1.20.1 / Forge 47.2.0
- Java 17
- Toggleable in-game music card (default key: H)
- Track title, artist and progress-bar UI scaffold
- No external network calls or credentials in this prototype

## Build
1. Install a Java 17 JDK.
2. Open this folder in IntelliJ IDEA or import it as a Gradle project.
3. Run `gradlew genIntellijRuns` (or `gradlew genEclipseRuns`) if needed.
4. Run `gradlew runClient` to test.
5. Run `gradlew build`; the mod JAR will be in `build/libs/`.

On Windows, use `gradlew.bat` instead of `gradlew`.

## Spotify integration — planned next milestone
The HUD is currently a UI prototype; it does not yet connect to Spotify.
The next milestone will add a local authenticated bridge for Spotify Web API / Web Playback
and a browser-player integration path. Spotify account permissions and API requirements
will be respected; never paste access tokens into source files or share them in chat.
