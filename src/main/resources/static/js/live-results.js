(function () {
    var page = document.querySelector("[data-results-url]");
    if (!page) return;

    var url = page.dataset.resultsUrl;
    var list = document.getElementById("group-results");
    var empty = document.getElementById("empty-results");
    var answered = document.getElementById("answered-count");
    var members = document.getElementById("member-count");
    var INTERVAL_MS = 20000;
    var timer = null;
    var lastData = null;

    function el(tag, className, text) {
        var node = document.createElement(tag);
        if (className) node.className = className;
        if (text !== undefined) node.textContent = text; // textContent, so names can't inject HTML
        return node;
    }

    function card(item, index) {
        var li = el("li", "form-section result-card" + (index === 0 ? " top-pick" : ""));

        var img = el("img", "result-image");
        img.src = item.imageUrl || "";
        img.alt = item.name;
        li.appendChild(img);

        var body = el("div", "result-body");
        body.appendChild(el("p", "result-rank", index === 0 ? "🏆 Top pick" : "Option " + (index + 1)));
        body.appendChild(el("h2", null, item.name));
        body.appendChild(el("p", "result-country", item.country));
        body.appendChild(el("p", "result-score", item.groupScore + "% group match"));
        body.appendChild(el("p", "good-match",
            item.goodMatchCount + " of " + item.members.length + " rate it 60%+"));

        var scores = el("ul", "member-scores");
        item.members.forEach(function (m) {
            var row = el("li");
            row.appendChild(el("span", null, m.username));
            var right = el("span");
            if (!m.weatherMatches) right.appendChild(el("small", "weather-note", "not their weather"));
            right.appendChild(el("span", "badge", m.score + "%"));
            row.appendChild(right);
            scores.appendChild(row);
        });
        body.appendChild(scores);

        li.appendChild(body);
        return li;
    }

    function render(data) {
        var json = JSON.stringify(data);
        if (json === lastData) return; // nothing changed: leave the page alone
        lastData = json;

        answered.textContent = data.answeredCount;
        members.textContent = data.memberCount;
        list.replaceChildren.apply(list, data.results.map(card));
        empty.hidden = data.results.length > 0;
    }

    function refresh() {
        fetch(url, { headers: { "Accept": "application/json" } })
            .then(function (res) {
                if (res.status === 404) {          // removed from the group (or it was deleted)
                    location.href = "/groups";
                    throw new Error("gone");
                }
                if (!res.ok) throw new Error("HTTP " + res.status);
                return res.json(); // also throws if we got the login page back
            })
            .then(render)
            .catch(function () { /* keep showing the last results */ });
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