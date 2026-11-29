Starts a normal 26.3 Fabric dev client with the built Voice Normalizer jar and one voice mod, then drives it from the title screen: checks Voice Normalizer hooked into the voice mod, sends a scream and plugin music through the same entry point the hooks use, and takes a screenshot of every settings page and the voice mod's own menu (Simple Voice Chat's menu, or every tab of Plasmo Voice's settings). It writes `uicheck-result.txt` into the run folder, prints `[uicheck] RESULT PASS` or `FAIL`, and quits.

```
..\..\gradlew.bat :26.3.x-fabric:buildAndCollect   (from the repo root, first)
cd tools/uicheck
..\..\gradlew.bat runClient                        Simple Voice Chat
..\..\gradlew.bat runClient -Pvoice=plasmo         Plasmo Voice
```

Screenshots land in `build/run-svc/screenshots` or `build/run-plasmo/screenshots`. Add `-Pcompanions=<folder>` to load every jar in that folder too, such as the voice changer and Voice Translate, to see the menus side by side; `-Plang=en_us` for English.

No world is joined, so the Players page shows its empty state.

This replaces Fabric's client gametest, which on some machines dies natively while 26.3 loads its fonts, before any test code runs; the plain dev client gets past that more often. The same native crash can still hit this client at startup (an NTSTATUS exit in the Gradle output, nothing from `[uicheck]`); run it again.
