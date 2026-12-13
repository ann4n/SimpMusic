// Fork only: download every playlist in Library > Your YouTube Playlists the way the playlist
// screen's download button does, so each lands in Downloaded Playlists.
//   scripts/simp < scripts/download-youtube-playlists.js     defines `dl`
//   scripts/simp 'dl.pass()'                                 starts a pass in the background (prints its
//                                                            job id; simp.job(id)) over every library playlist
//   scripts/simp 'dl.status()'                               one line per playlist, from the database
//   scripts/simp 'dl.pass({ authors: ["Your Name"], titles: ["Some playlist"] })'   only those (plus
//                                                            Liked Music), from now on
// One playlist at a time: a PlaylistViewModel opens it (getData), presses download if it isn't
// downloaded (STATE_DOWNLOADED, 3), waits until its songs are queued, then is cleared. Leaving a
// playlist on screen early cancels that queueing, which is one way a download "cancels by itself";
// here nothing clears the view model before then. Keeping them all alive instead froze the app on
// 2026-12-13: 47 view models each re-scanned their songs on the main thread on every download update.
// Opening a playlist whose songs are all downloaded is also what turns it blue, so a later pass
// finishes the job. States: 0 not downloaded, 1 preparing, 2 downloading, 3 downloaded.
var dl = (function () {
    var Thread = java.lang.Thread;
    var repo = simp.get("com.maxrave.domain.repository.PlaylistRepository");
    // ViewModel's clear() is internal (its JVM name is mangled), so find it on the class itself.
    var clearMethod = null;
    function clear(vm) {
        if (clearMethod == null) {
            for (var c = vm.getClass(); c != null && clearMethod == null; c = c.getSuperclass()) {
                if (("" + c.getName()) != "androidx.lifecycle.ViewModel") continue;
                c.getDeclaredMethods().forEach(function (m) {
                    if (("" + m.getName()).indexOf("clear") == 0 && m.getParameterCount() == 0) clearMethod = m;
                });
            }
            clearMethod.setAccessible(true);
        }
        simp.main(function () { clearMethod.invoke(vm); });
    }
    var list = [];
    var running = false;

    function entity(vm) { return vm.getPlaylistEntity().getValue(); }
    function state(vm) { var e = entity(vm); return e == null ? -1 : e.getDownloadState(); }
    function loaded(vm) {
        return vm.getUiState().getValue().getClass().getSimpleName() == "Success" && entity(vm) != null;
    }
    function exhausted(vm) { return ("" + vm.getTracksListState().getValue()) == "PAGINATION_EXHAUST"; }

    function one(p) {
        var vm = simp.get("com.maxrave.simpmusic.viewModel.PlaylistViewModel");
        var id = "" + p.getBrowseId();
        try {
            simp.main(function () { vm.getData(id); });
            for (var i = 0; i < 120 && !loaded(vm); i++) Thread.sleep(500);
            if (!loaded(vm)) return "didn't load";
            Thread.sleep(2000); // the already-downloaded check in getData
            if (state(vm) == 3) return "downloaded";
            simp.main(function () { vm.downloadFullPlaylist(); });
            // getFullTracks pages through the playlist, then queues every song
            for (var j = 0; j < 600 && !exhausted(vm); j++) Thread.sleep(500);
            Thread.sleep(5000);
            return "pressed (" + (exhausted(vm) ? "all pages read" : "pages still loading") + ")";
        } finally {
            clear(vm);
        }
    }

    // Which library playlists to download: all of them, or `{ authors: [...], titles: [...] }`
    // for the ones by those authors or with those titles. Liked Music is always in.
    var scope = null;

    function wanted(p) {
        if (scope == null || ("" + p.getBrowseId()) == "VLLM") return true;
        return (scope.authors || []).indexOf("" + p.getAuthor()) >= 0 || (scope.titles || []).indexOf("" + p.getTitle()) >= 0;
    }

    function pass(only) {
        if (running) return "a pass is already running";
        if (only !== undefined) scope = only;
        running = true;
        return simp.bg(function () {
            try {
                var found = simp.first(repo.getLibraryPlaylist());
                list = [];
                for (var k = 0; found != null && k < found.size(); k++) if (wanted(found.get(k))) list.push(found.get(k));
                var results = [];
                for (var i = 0; i < list.length; i++) {
                    var p = list[i];
                    var r = one(p);
                    simp.log("dl: " + p.getTitle() + ": " + r);
                    results.push(r);
                }
                return results.filter(function (r) { return r == "downloaded"; }).length + "/" + results.length + " downloaded";
            } finally {
                running = false;
            }
        });
    }

    function states() {
        return list.map(function (p) {
            var e = simp.first(repo.getPlaylist("" + p.getBrowseId()));
            return e == null ? -1 : e.getDownloadState();
        });
    }

    function status() {
        var s = states();
        return list.map(function (p, i) { return s[i] + "  " + p.getTitle(); }).join("\n");
    }

    function done() { return list.length > 0 && !running && states().every(function (s) { return s == 3; }); }

    return { pass: pass, status: status, states: states, done: done, isRunning: function () { return running; } };
})();
