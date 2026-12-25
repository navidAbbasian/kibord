# Offline browser engine

The server serves the checked-in ES module offline.js. Rebuild it after changing the shared engines, round adapters, protocol or Offline.kt. Use JDK 17 with the Kotlin compiler dependencies in the Gradle cache (see build-offline.py), and put these Maven Central artifacts in a single directory with their original .klib filenames.

- org.jetbrains.kotlin:kotlin-stdlib-js:2.2.20
- org.jetbrains.kotlinx:kotlinx-serialization-core-js:1.8.1
- org.jetbrains.kotlinx:kotlinx-serialization-json-js:1.8.1

From the repository root run `python3 server/tools/build-offline.py /path/to/klibs`. Review the generated diff. Increment the shell version in sw.js whenever cached assets change.

With the test server on 127.0.0.1:18462, Node 22 and Playwright installed, run

    node server/src/test/offline-engine.mjs
    node server/src/test/offline-smoke.cjs
    node server/src/test/offline-smoke.cjs --webkit

The engine test plays bot matches to completion. The browser checks load the library, disconnect, reload and exercise each game's entry flow.
