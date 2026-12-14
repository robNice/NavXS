## What's new

### Stability
- Fixed "app not responding" freezes (ANRs) when switching apps or turning the screen on or off. The accessibility service no longer queries the active window on the main thread: queries run in the background and bursts of window events are coalesced.
- Fixed a crash on the Apps and Design tabs when an installed app ships a very large icon (e.g. 6528 × 6528 px). App icons are now scaled down to at most 48 dp when loading.

### Windowed mode
- The buttons now hide while the selected app runs in split screen, freeform or Samsung's pop-up view. This detection existed before but never took effect, because the service could not see the window list.
- Dialogs inside an app no longer count as windowed mode, so the buttons stay visible.
- The accessibility service now declares `flagRetrieveInteractiveWindows`. It only reads the type, position and size of windows, never their content.
