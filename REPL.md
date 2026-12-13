# REPL (fork only)

This fork can run any JavaScript you send it inside the running app, over adb. The code reaches everything in the app: Koin's graph, the current Activity, and any class by name. It's the Emacs idea, applied to SimpMusic: drive the app from outside instead of adding a feature for each thing you want. The engine is Rhino, which the app already ships for YouTube's player code.

- **Calling it:** `scripts/simp 'code'` or `scripts/simp < file.js`. That wraps `adb shell content call --uri content://com.maxrave.simpmusic.repl --method eval --extra b64:s:<base64>`. It prints the last expression as text, or the error. The app has to be running.
- **Who can call it:** only adb's shell (uid 2000) and root. `ReplProvider.call` refuses every other app, even though the provider is exported.
- **State:** one shared scope, so what one eval defines is there for the next, until the app's process dies.
- **In scope:** everything in Rhino (`Packages.*`, `java.*`, `importPackage`), plus `simp`:
  - `simp.app`: the Application.
  - `simp.activity`: the resumed Activity, or null.
  - `simp.get("com.maxrave.domain.repository.PlaylistRepository")`: Koin's instance of a class or interface.
  - `simp.await(c => repo.someSuspendFun(arg, c))`: calls a Kotlin suspend function and waits for its result.
  - `simp.first(flow)` and `simp.list(flow)`: the first value of a Flow, or all of a finite one.
  - `simp.main(() => …)`: runs on the main thread and waits, for anything that touches views.
  - `simp.bg(() => …)`: runs on its own thread and returns an id. `simp.job(id)` is then "running", "done: …" or "failed: …".
  - `simp.log(x)`: writes to logcat under `SimpRepl` (`adb logcat -s SimpRepl`).
- **R8:** release builds keep the app's own code whole (`-dontobfuscate`, and `-keep` for `com.maxrave.**` and `org.simpmusic.**` in androidApp/proguard-rules.pro), so its classes and methods are reachable by their source names. Libraries are still shrunk and optimized. Library classes the app never uses may be gone, and their names may not match.

## Keeping the fork easy to merge

Fork changes go in new files where they can (`repl/Repl.kt`, `REPL.md`, `scripts/simp`), with one-line hooks into upstream files (a manifest entry, a few R8 lines). To update, start a branch from upstream and replay the fork's commits onto it, instead of merging upstream into an old fork branch. Remove vocals follows the same pattern since 2026-12-13: its UI is in `InstrumentalActionButton.kt` and `InstrumentalSettings.kt`, its strings in `values/fork_strings.xml`, and in core its token lives in `InstrumentalRepository`, its Koin registration in `InstrumentalModule.kt` and its player source in `InstrumentalSource.kt`. Upstream files carry only one-line calls, each marked `// fork only`. Git's merge driver on time-machine is Mergiraf, which merges by syntax and resolves most of what's left.
