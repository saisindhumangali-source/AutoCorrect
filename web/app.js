(() => {
  const form = document.getElementById("searchForm");
  const queryInput = document.getElementById("queryInput");
  const clearBtn = document.getElementById("clearBtn");
  const maxDistanceSelect = document.getElementById("maxDistanceSelect");
  const modeSelect = document.getElementById("modeSelect");
  const limitSelect = document.getElementById("limitSelect");
  const dictBadge = document.getElementById("dictBadge");
  const exampleChips = document.getElementById("exampleChips");
  const errorBanner = document.getElementById("errorBanner");
  const resultsSection = document.getElementById("resultsSection");
  const statusBanner = document.getElementById("statusBanner");
  const queryMeta = document.getElementById("queryMeta");
  const suggestionsContainer = document.getElementById("suggestionsContainer");
  const metricsContainer = document.getElementById("metricsContainer");
  const introCard = document.getElementById("introCard");
  const benchmarkBody = document.getElementById("benchmarkBody");
  const benchmarkConfig = document.getElementById("benchmarkConfig");

  let benchmarkLoaded = false;

  // --- Tabs ---
  document.querySelectorAll(".tab").forEach((tab) => {
    tab.addEventListener("click", () => {
      document.querySelectorAll(".tab").forEach((t) => {
        t.classList.remove("active");
        t.setAttribute("aria-selected", "false");
      });
      document.querySelectorAll(".tab-panel").forEach((p) => p.classList.remove("active"));

      tab.classList.add("active");
      tab.setAttribute("aria-selected", "true");
      const target = tab.dataset.tab;
      document.getElementById(`tab-${target}`).classList.add("active");

      if (target === "benchmark" && !benchmarkLoaded) {
        loadBenchmark();
      }
    });
  });

  // --- Init Stats ---
  async function loadStats() {
    try {
      const res = await fetch("/api/stats");
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = await res.json();

      const cats = Object.entries(data.categories || {})
        .map(([k, v]) => `${v} ${k}`)
        .join(" • ");
      dictBadge.textContent = `${data.dictionarySize} entries (${cats})`;

      exampleChips.innerHTML = "";
      (data.examples || []).forEach((word) => {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "chip";
        btn.textContent = word;
        btn.addEventListener("click", () => {
          queryInput.value = word;
          runSearch();
        });
        exampleChips.appendChild(btn);
      });
    } catch (err) {
      dictBadge.textContent = "API unavailable";
      showError(`Could not load vocabulary stats: ${err.message}`);
    }
  }

  // --- Search ---
  async function runSearch() {
    const q = queryInput.value.trim();
    hideError();

    if (!q) {
      resultsSection.classList.add("hidden");
      introCard.classList.remove("hidden");
      return;
    }

    const maxDistance = maxDistanceSelect.value;
    const mode = modeSelect.value;
    const limit = limitSelect.value;

    const url =
      mode === "compare"
        ? `/api/compare?q=${encodeURIComponent(q)}&maxDistance=${maxDistance}&limit=${limit}`
        : `/api/search?q=${encodeURIComponent(q)}&maxDistance=${maxDistance}&mode=${mode}&limit=${limit}`;

    try {
      const res = await fetch(url);
      const data = await res.json();
      if (!res.ok) {
        throw new Error(data.error || `HTTP ${res.status}`);
      }

      introCard.classList.add("hidden");
      resultsSection.classList.remove("hidden");

      renderStatus(data);
      renderSuggestions(data);

      if (mode === "compare") {
        renderCompareMetrics(data);
      } else {
        renderSingleMetrics(data);
      }
    } catch (err) {
      showError(`Search request failed: ${err.message}`);
    }
  }

  function renderStatus(data) {
    statusBanner.className = "banner";
    statusBanner.innerHTML = "";

    if (data.exactMatch && data.suggestions.length > 0) {
      statusBanner.classList.add("banner-ok");
      statusBanner.innerHTML = `<span><strong>Valid entry:</strong> "${escapeHtml(
        data.suggestions[0].word
      )}" matches an approved ${escapeHtml(data.suggestions[0].category)}.</span>`;
    } else if (data.didYouMean) {
      statusBanner.classList.add("banner-didyoumean");
      const text = document.createElement("span");
      text.innerHTML = `Did you mean: <strong>${escapeHtml(data.didYouMean)}</strong>?`;

      const applyBtn = document.createElement("button");
      applyBtn.type = "button";
      applyBtn.className = "btn-inline";
      applyBtn.textContent = `Use "${data.didYouMean}"`;
      applyBtn.addEventListener("click", () => {
        queryInput.value = data.didYouMean;
        runSearch();
      });

      statusBanner.appendChild(text);
      statusBanner.appendChild(applyBtn);
    } else {
      statusBanner.classList.add("banner-empty");
      statusBanner.textContent = `No suitable suggestions found for "${data.query}" within edit distance ${data.maxDistance}.`;
    }
  }

  function renderSuggestions(data) {
    const modeLabel = modeSelect.value === "compare" ? "Naive & Optimized agree" : `${data.mode} mode`;
    queryMeta.textContent = `Query: "${data.query}" • T = ${data.maxDistance} • ${modeLabel}`;

    if (!data.suggestions || data.suggestions.length === 0) {
      suggestionsContainer.innerHTML =
        '<p class="muted" style="margin:0;">Try increasing Max Distance (T) or check spelling.</p>';
      return;
    }

    const rows = data.suggestions
      .map((s, idx) => {
        const catClass = `cat-${s.category}`;
        const distClass = `dist-${Math.min(3, s.editDistance)}`;
        return `
          <tr>
            <td><strong>#${idx + 1}</strong></td>
            <td><strong>${escapeHtml(s.word)}</strong></td>
            <td><span class="cat-badge ${catClass}">${escapeHtml(s.category)}</span></td>
            <td><span class="dist-pill ${distClass}">${s.editDistance}</span></td>
            <td>${s.frequency.toLocaleString()}</td>
            <td><button type="button" class="use-btn" data-word="${escapeHtml(s.word)}">Select</button></td>
          </tr>`;
      })
      .join("");

    suggestionsContainer.innerHTML = `
      <div class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Rank</th>
              <th>Suggested Entry</th>
              <th>Category</th>
              <th>Edit Distance</th>
              <th>Frequency</th>
              <th>Action</th>
            </tr>
          </thead>
          <tbody>${rows}</tbody>
        </table>
      </div>`;

    suggestionsContainer.querySelectorAll(".use-btn").forEach((btn) => {
      btn.addEventListener("click", () => {
        queryInput.value = btn.dataset.word;
        runSearch();
      });
    });
  }

  function renderCompareMetrics(data) {
    const n = data.naive.metrics;
    const o = data.optimized.metrics;
    const s = data.summary;

    const dpPct = n.dpCalculations > 0 ? Math.round((o.dpCalculations / n.dpCalculations) * 100) : 0;
    const memPct =
      n.estimatedDpMemoryBytes > 0
        ? Math.max(2, Math.round((o.estimatedDpMemoryBytes / n.estimatedDpMemoryBytes) * 100))
        : 0;

    metricsContainer.innerHTML = `
      <div class="metrics-grid">
        <div class="metric-box naive">
          <h3>Naive Scan <span class="metric-tag tag-naive">2D DP</span></h3>
          <div class="metric-row"><span>Latency</span><strong>${n.latencyMs.toFixed(4)} ms</strong></div>
          <div class="metric-row"><span>DP Calculations</span><strong>${n.dpCalculations.toLocaleString()}</strong></div>
          <div class="metric-row"><span>Candidates Eliminated</span><strong>${n.eliminatedCandidates.toLocaleString()}</strong></div>
          <div class="metric-row"><span>Peak Single DP Buffer</span><strong>${n.estimatedDpMemoryBytes.toLocaleString()} B</strong></div>
        </div>

        <div class="metric-box optimized">
          <h3>Optimized Engine <span class="metric-tag tag-opt">Filter + 1D</span></h3>
          <div class="metric-row"><span>Latency</span><strong>${o.latencyMs.toFixed(4)} ms</strong></div>
          <div class="metric-row"><span>DP Calculations</span><strong>${o.dpCalculations.toLocaleString()}</strong></div>
          <div class="metric-row"><span>Candidates Eliminated</span><strong>${o.eliminatedCandidates.toLocaleString()}</strong></div>
          <div class="metric-row"><span>Peak Single DP Buffer</span><strong>${o.estimatedDpMemoryBytes.toLocaleString()} B</strong></div>
        </div>
      </div>

      <div class="savings-strip">
        <div class="savings-item">
          <span class="val">${s.eliminationPercent.toFixed(1)}%</span>
          <span class="lbl">Candidates Eliminated</span>
        </div>
        <div class="savings-item">
          <span class="val">${s.dpReductionPercent.toFixed(1)}%</span>
          <span class="lbl">DP Calls Saved</span>
        </div>
        <div class="savings-item">
          <span class="val">${s.memoryReductionFactor.toFixed(1)}×</span>
          <span class="lbl">Less Peak DP Memory</span>
        </div>
      </div>

      <div class="bars-wrap">
        <div class="bar-row">
          <div class="bar-meta"><span>DP Calculations (Naive: ${n.dpCalculations.toLocaleString()} vs Optimized: ${o.dpCalculations.toLocaleString()})</span><span>${dpPct}% of Naive</span></div>
          <div class="bar-track"><div class="bar-fill bar-naive" style="width:100%"></div></div>
          <div class="bar-track"><div class="bar-fill bar-opt" style="width:${dpPct}%"></div></div>
        </div>
        <div class="bar-row">
          <div class="bar-meta"><span>Peak DP Table Buffer (Naive: ${n.estimatedDpMemoryBytes.toLocaleString()} B vs Optimized: ${o.estimatedDpMemoryBytes.toLocaleString()} B)</span><span>${memPct}% of Naive</span></div>
          <div class="bar-track"><div class="bar-fill bar-naive" style="width:100%"></div></div>
          <div class="bar-track"><div class="bar-fill bar-opt" style="width:${memPct}%"></div></div>
        </div>
      </div>
    `;
  }

  function renderSingleMetrics(data) {
    const m = data.metrics;
    const isOpt = data.mode === "optimized";
    metricsContainer.innerHTML = `
      <div class="metric-box ${isOpt ? "optimized" : "naive"}">
        <h3>${isOpt ? "Optimized Engine" : "Naive Scan"}
          <span class="metric-tag ${isOpt ? "tag-opt" : "tag-naive"}">${isOpt ? "Filter + 1D" : "2D DP"}</span>
        </h3>
        <div class="metric-row"><span>Latency</span><strong>${m.latencyMs.toFixed(4)} ms</strong></div>
        <div class="metric-row"><span>DP Calculations</span><strong>${m.dpCalculations.toLocaleString()}</strong></div>
        <div class="metric-row"><span>Candidates Eliminated</span><strong>${m.eliminatedCandidates.toLocaleString()}</strong></div>
        <div class="metric-row"><span>Peak Single DP Buffer</span><strong>${m.estimatedDpMemoryBytes.toLocaleString()} B</strong></div>
      </div>
    `;
  }

  // --- Benchmark ---
  async function loadBenchmark() {
    try {
      const res = await fetch("/api/benchmark");
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = await res.json();
      const c = data.config;
      benchmarkConfig.textContent = `${c.queriesPerSize} queries × ${c.repetitions} repetitions (${c.typoQueries} typos + ${c.noMatchQueries} no-match), T = ${c.maxDistance}`;

      benchmarkBody.innerHTML = data.results
        .map(
          (r) => `
          <tr>
            <td><strong>${r.dictionarySize.toLocaleString()}</strong></td>
            <td>${r.naiveAvgLatencyMs.toFixed(2)} ms</td>
            <td><strong>${r.optimizedAvgLatencyMs.toFixed(2)} ms</strong></td>
            <td style="color: var(--opt); font-weight: 700;">-${r.latencyReductionPct.toFixed(1)}%</td>
            <td><strong>${r.speedupFactor.toFixed(2)}×</strong></td>
            <td>${formatCompact(r.naiveTotalDpCalcs)} → ${formatCompact(r.optimizedTotalDpCalcs)}</td>
            <td>${r.eliminationPct.toFixed(1)}%</td>
            <td>${r.naivePeakDpBytes.toLocaleString()} B → ${r.optimizedPeakDpBytes.toLocaleString()} B</td>
            <td>${r.precisionAt5Optimized.toFixed(1)}%</td>
          </tr>`
        )
        .join("");

      benchmarkLoaded = true;
    } catch (err) {
      benchmarkBody.innerHTML = `<tr><td colspan="9" style="color: var(--err-text);">Could not load benchmark results: ${escapeHtml(err.message)}</td></tr>`;
    }
  }

  // --- Helpers ---
  function showError(msg) {
    errorBanner.textContent = msg;
    errorBanner.classList.remove("hidden");
  }

  function hideError() {
    errorBanner.classList.add("hidden");
  }

  function formatCompact(num) {
    if (num >= 1_000_000) return `${(num / 1_000_000).toFixed(1)}M`;
    if (num >= 1_000) return `${(num / 1_000).toFixed(1)}K`;
    return String(num);
  }

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  // --- Events ---
  form.addEventListener("submit", (e) => {
    e.preventDefault();
    runSearch();
  });

  clearBtn.addEventListener("click", () => {
    queryInput.value = "";
    hideError();
    resultsSection.classList.add("hidden");
    introCard.classList.remove("hidden");
    queryInput.focus();
  });

  [maxDistanceSelect, modeSelect, limitSelect].forEach((el) => {
    el.addEventListener("change", () => {
      if (queryInput.value.trim()) runSearch();
    });
  });

  loadStats();
})();
