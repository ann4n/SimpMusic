// Fork only: cache test results, nothing else. Use with `--init-script scripts/test-cache.init.gradle.kts
// --build-cache` on any Gradle run that tests, e.g.
//   ./gradlew --init-script scripts/test-cache.init.gradle.kts --build-cache :aiService:jvmTest
// A test task whose inputs (its classes, dependencies and settings) haven't changed is then loaded
// from Gradle's local cache (~/.gradle/caches/build-cache-1) instead of run again, even after a
// branch switch or in another checkout. Every other task is kept out of the cache: Annan wants test
// caching, not build caching (2026-12-13).
gradle.settingsEvaluated {
    buildCache {
        local {
            isEnabled = true
        }
    }
}

allprojects {
    tasks.configureEach {
        if (this !is Test) {
            outputs.doNotCacheIf("fork test cache: only test results are cached") { true }
        }
    }
}
