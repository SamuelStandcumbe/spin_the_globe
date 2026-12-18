(function () {
    // ----- Success messages fade out after a few seconds -----
    document.querySelectorAll(".groups-page .success").forEach(function (msg) {
        setTimeout(function () {
            msg.classList.add("fade-out");
            setTimeout(function () { msg.remove(); }, 600); // after the fade finishes
        }, 5000);
    });

    // ----- Live updates -----
    if (!document.querySelector("[data-live]")) return;

    var INTERVAL_MS = 15000;
    var timer = null;

    function refresh() {
        fetch(location.href, { headers: { "Accept": "text/html" }, cache: "no-store" })
            .then(function (res) {
                if (!res.ok) throw new Error("HTTP " + res.status);
                return res.text();
            })
            .then(function (res) {
                if (res.status === 404) {          // removed from the group (or it was deleted)
                    location.href = "/groups";
                    throw new Error("gone");
                }
                if (!res.ok) throw new Error("HTTP " + res.status);
                return res.text();
            })
            .catch(function () { /* offline or logged out: keep what's on screen */ });
    }

    function start() { if (!timer) timer = setInterval(refresh, INTERVAL_MS); }
    function stop() { clearInterval(timer); timer = null; }

    document.addEventListener("visibilitychange", function () {
        if (document.hidden) {
            stop();
        } else {
            refresh();
            start();
        }
    });

    if (!document.hidden) start();
})();