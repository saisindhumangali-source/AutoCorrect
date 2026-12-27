# FormSpell — Online Form Validator (AutoCorrect Engine)

A zero-dependency **Java (JDK 24)** spelling-correction engine and web application built around **Levenshtein Edit-Distance Dynamic Programming**, enhanced with **length-based candidate filtering** and **rolling-row space optimization**.

---

## Team

- **Sindhu** (`@saisindhumangali-source`)
- **Vasanth Jadhav**
- **Goutham Akhil**

---

## Problem Statement & Real-World Story

**Use case: Online Form Validator** (cities, states, colleges, and institutions).

Users filling out registration, admission, or KYC forms routinely mistype approved vocabulary values (for example, `"bengalor"` instead of `"Bengaluru"`, `"hyderbad"` instead of `"Hyderabad"`, `"iit bomby"` instead of `"IIT Bombay"`, or `"standford university"` instead of `"Stanford University"`).

**FormSpell** validates a user's entry against an approved vocabulary (`dictionary.txt` — 288 cities, states/UTs, and institutions), calculates Levenshtein edit distance to find valid corrections within threshold `T`, ranks candidates by **edit distance ascending** then **frequency descending**, and displays a clickable **"Did you mean?"** prompt **without silently auto-correcting** the input.

> **Honest scope note:** This project is a faithful model of the edit-distance correction mechanism. Production search engines combine edit distance with language models, phonetic matching, query frequency, and contextual signals.

---

## Why This Algorithm? (Naive vs. Optimized)

### 1. Naive Approach — Full Dictionary 2D DP (`EditDistance.java`)
- Evaluates every single entry in the dictionary (`V` words), even when lengths differ wildly (e.g., comparing `"MIT"` to `"Carnegie Mellon University"`).
- Uses a full 2D DP table `int[m + 1][n + 1]` per call → `O(M × L)` auxiliary memory.

### 2. Optimized Approach — Length Filtering + Rolling-Row DP (`OptimizedEditDistance.java` + `SearchEngine.java`)
- **Length-based candidate pruning (triangle inequality):** Every insertion or deletion changes string length by at most `1`, and every substitution changes length by `0`. Therefore, any entry with `|len(query) - len(word)| > T` is guaranteed to have edit distance `> T` and is skipped before running DP.
- **Rolling-row DP:** Each DP cell depends only on the current row and the previous row. By keeping only two 1D arrays (`previous`, `current`) and **swapping the inputs so `n = min(M, L)`**, auxiliary memory drops from `O(M × L)` to **`O(min(M, L))`**.
- **Single-load dictionary & TimSort:** The dictionary is loaded once at startup and normalized (`trim().toLowerCase(Locale.ROOT)`). Surviving candidates are ranked via `List.sort` (`O(k log k)`) by `(editDistance ASC, frequency DESC, word ASC)`.

---

## Time & Space Complexity

Let `M` = query length, `L` = average dictionary word length, `V` = dictionary size, `T` = maximum permitted edit distance.

| Operation | Naive (Full Dictionary 2D DP) | Optimized (Filtered Rolling-Row DP) |
| :--- | :---: | :---: |
| Candidate filtering | `O(V)` (none) | `O(V)` |
| Distance per candidate | `O(M × L)` | `O(M × L)` worst case |
| Total search | `O(V × M × L)` | `O(V × M × L)` worst case *(much smaller constant in practice)* |
| DP auxiliary space | `O(M × L)` | **`O(min(M, L))`** |
| Dictionary storage | `O(V × L)` | `O(V × L)` |

---

## Trade-Offs & Future Scaling Ideas

- **Pruning vs. rolling rows:** Length filtering reduces **DP calculation count and latency**; rolling rows reduce **auxiliary memory** (and GC allocation pressure). Worst-case time remains `O(V × M × L)` if every word in the dictionary happens to have length within `[M - T, M + T]`.
- **Plain Levenshtein vs. Damerau-Levenshtein:** Standard Levenshtein treats an adjacent transposition (like `"recieve"` → `"receive"`) as **2** edits (`i→e`, `e→i`), so `"relieve"` (distance 1) ranks ahead of `"receive"` (distance 2), and `"receive"` is excluded when `T = 1`. Adding Damerau-Levenshtein transposition (cost 1) is a natural improvement.
- **Beyond linear scans at massive scale:** To scale to millions of words with sub-millisecond latency, replace the full `O(V)` scan with a **BK-tree**, **Trie + Levenshtein automaton**, or **SymSpell** (delete-neighborhood indexing).
- **Per-call array allocation:** Both implementations allocate DP arrays inside each call for thread-safety and simplicity; reusing per-thread `ThreadLocal<int[]>` buffers would cut GC pressure further.

---

## Benchmark Results (1,000 → 500,000 Words)

Benchmark run via [Benchmark.java](Benchmark.java) using **identical dictionaries and queries** for both approaches:
- **Dictionary:** Starts with all 288 real form entries from `dictionary.txt`, expanded deterministically (`seed = 42`) with common English words, compound cities, tech/product terms, and multi-word institutions of widely varying lengths.
- **Queries:** `100` queries per dictionary size (**85** randomly mutated with 1–2 insertions/deletions/substitutions + **15** intentionally unmatchable queries), repeated **5** times (`500` queries per size, `maxDistance = 2`, `topK = 5`), after JVM warm-up.

| Dictionary Size | Naive Avg Latency | Optimized Avg Latency | Reduction | Speedup | Total DP Calcs (Naive → Opt) | Eliminated | Peak Single DP (Naive → Opt) | Cumulative DP Mem (Naive → Opt) | Precision@5 | No-Match FPs |
| :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **1,000** | `2.03 ms` | `0.24 ms` | **88.34%** | **8.57×** | `500,000` → `172,320` | **65.54%** | `3,920 B` → `224 B` | `0.78 GB` → `0.01 GB` | `100.00%` | `0` |
| **10,000** | `25.35 ms` | `3.08 ms` | **87.86%** | **8.23×** | `5,000,000` → `1,475,075` | **70.50%** | `4,060 B` → `232 B` | `9.09 GB` → `0.14 GB` | `100.00%` | `0` |
| **50,000** | `143.60 ms` | `20.26 ms` | **85.89%** | **7.09×** | `25,000,000` → `7,822,590` | **68.71%** | `3,920 B` → `224 B` | `47.13 GB` → `0.79 GB` | `100.00%` | `0` |
| **100,000** | `308.68 ms` | `44.17 ms` | **85.69%** | **6.99×** | `50,000,000` → `14,001,995` | **72.00%** | `4,200 B` → `240 B` | `98.31 GB` → `1.45 GB` | `98.82%` | `0` |
| **500,000** | `2,062.30 ms` | `238.53 ms` | **88.43%** | **8.65×** | `250,000,000` → `74,212,100` | **70.32%** | `4,060 B` → `232 B` | `507.20 GB` → `7.89 GB` | `96.47%` | `0` |

> Raw data: [benchmark_results/results.csv](benchmark_results/results.csv) and [benchmark_results/results.json](benchmark_results/results.json). Naive and Optimized produced **identical Precision@5** at every dictionary size (`Precision@5` dips slightly at 100K/500K only because more synthetic words collide within distance `≤ 2` and outrank the original target on frequency).

### Benchmark Graphs

![Average Query Latency vs Dictionary Size](benchmark_results/latency_vs_size.png)

![Total DP Calculations vs Dictionary Size](benchmark_results/dp_calcs_vs_size.png)

![Cumulative DP Table Memory Allocated vs Dictionary Size](benchmark_results/dp_memory_vs_size.png)

### Resume Bullet
> Developed a spelling-correction engine using Levenshtein Distance DP with candidate filtering and rolling-row optimization, processing a dictionary of **500,000** words and reducing average query latency by **88.4%** (**8.65× speedup**) while eliminating **70.3%** of DP computations compared to exhaustive dictionary matching.

---

## Application Screenshot

> **Action before submission:** Start the app (`java -cp out ApiServer`), open `http://localhost:8080`, capture a screenshot showing a `"Did you mean?"` result and the Naive vs. Optimized comparison card, save it to `docs/screenshot.png`, and uncomment the line below:
>
> `![FormSpell Web UI](docs/screenshot.png)`

---

## Project Structure

```text
AutoCorrect/
├── WordEntry.java              # Immutable vocabulary entry (word, normalized, frequency, category)
├── Suggestion.java             # Ranked suggestion DTO
├── SearchResult.java           # Structured search response + metrics
├── EditDistance.java           # Naive 2D Levenshtein DP
├── OptimizedEditDistance.java  # Rolling-row O(min(M, L)) Levenshtein DP
├── DictionaryReader.java       # UTF-8 CSV loader (2- or 3-col, dedup, skips blanks/comments)
├── SearchEngine.java           # Naive & Optimized search, length filter, TimSort ranking
├── JsonUtil.java               # Zero-dependency JSON serializer
├── ApiServer.java              # REST API + static UI server (HttpServer)
├── Main.java                   # Interactive terminal CLI & one-shot query runner
├── AutoCorrectTest.java        # 94 unit tests (core DP, ranking, edge cases, parser)
├── ApiServerTest.java          # 40 end-to-end HTTP API & static UI integration tests
├── Benchmark.java              # 1K–500K benchmark runner (CSV + JSON export)
├── BenchmarkChartGenerator.java# Zero-dependency PNG chart generator
├── dictionary.txt              # 288 approved cities, states, and institutions
├── web/                        # Functional UI (index.html, styles.css, app.js)
├── benchmark_results/          # results.csv, results.json, and 3 PNG charts
├── Dockerfile                  # Multi-stage Docker build (JDK 24 → JRE 24)
└── render.yaml                 # Render free-tier Blueprint config
```

---

## REST API Endpoints

| Endpoint | Description |
| :--- | :--- |
| `GET /api/health` | Health status and loaded dictionary size |
| `GET /api/stats` | Category counts (`city`, `state`, `institution`) and example typo queries |
| `GET /api/search?q=<query>&maxDistance=2&mode=optimized\|naive&limit=5` | Single-mode search with ranked suggestions & live metrics |
| `GET /api/compare?q=<query>&maxDistance=2&limit=5` | Side-by-side Naive vs. Optimized search + savings summary |
| `GET /api/benchmark` | Serves measured benchmark data (`benchmark_results/results.json`) |

---

## Setup & Run Instructions

**Prerequisites:** Java **24** (or Java **11+** — uses zero external dependencies).

### 1. Compile
```powershell
javac -d out *.java
```
*(If `javac` on Windows hangs via Oracle's `javapath` shim, call `& "C:\Program Files\Java\jdk-24\bin\javac.exe"` and `java.exe` directly.)*

### 2. Run Automated Tests
```powershell
java -cp out AutoCorrectTest   # 94 unit tests
java -cp out ApiServerTest     # 40 API & UI integration tests
```

### 3. Run the Terminal CLI
```powershell
java -cp out Main              # Interactive REPL
java -cp out Main bengalor     # One-shot comparison
```

### 4. Start the Web UI & REST API
```powershell
java -cp out ApiServer
```
Open **`http://localhost:8080`** in your browser.

### 5. Re-run the Benchmark & Regenerate Charts
```powershell
java -cp out Benchmark
java -cp out BenchmarkChartGenerator
```
*(Note: the full `500,000`-word run performs 250M full 2D DP calls and takes ~20–25 minutes on a laptop CPU. Pass custom sizes as arguments for quick checks, e.g., `java -cp out Benchmark 1000 10000`.)*

---

## Verified Math Note on Sample Cases

Automated testing verified two subtle discrepancies against standard Levenshtein rules:
1. **`"amazom"` (`T = 2`)**: `"amazon"` is distance **1** (sub `m→n`), and `"amaze"` is distance **2** (sub `o→e`, delete `m`) — so **both** qualify within `T = 2`.
2. **`"cat"` (`T = 2`)**: `"car"` (sub), `"cart"` (insert `r`), and `"bat"` (sub) are all distance **1** — so they tie and rank by frequency descending: `car (500)`, `cart (200)`, `bat (100)`.
3. **`"recieve"` (`T = 2`)**: `relieve (dist 1)` → `receive (dist 2, freq 900)` → `recipe (dist 2, freq 300)`; `receiver` and `review` are distance `3` (excluded). At `T = 1`, only `relieve` is returned.

---

## Free-Tier Deployment (Render / Railway)

This repo includes a multi-stage [Dockerfile](Dockerfile) and [render.yaml](render.yaml) that serve **both the API and UI from one container**:

1. Push this repository to GitHub.
2. **Option A — Render (free tier):** Go to [render.com](https://render.com) → *New* → *Blueprint* (or *Web Service* from repo) → detect `Dockerfile` → deploy. Health check is `/api/health`.
3. **Option B — Railway (free tier):** Go to [railway.app](https://railway.app) → *New Project* → *Deploy from GitHub repo* → Railway auto-builds the `Dockerfile` and sets `PORT`.

*(Keep a short screen recording of the working app as a demo backup in case free-tier hosting sleeps during evaluation.)*

---

## Interview Prep Quick Reference

1. **Why DP instead of brute-force recursion?**
   Recursion branches into 3 calls (insert, delete, substitute) at every mismatch → `O(3^(M+L))` exponential time with massive overlapping subproblems (`dp[i][j]` is recomputed repeatedly). DP caches each prefix pair once → `O(M × L)`.
2. **How do insert, delete, and substitute map to the recurrence?**
   When `word1[i-1] != word2[j-1]`:
   - Deletion (`word1[i-1]` removed): `dp[i-1][j] + 1`
   - Insertion (`word2[j-1]` added): `dp[i][j-1] + 1`
   - Substitution (`word1[i-1] → word2[j-1]`): `dp[i-1][j-1] + 1`
   Take the minimum of all three. When characters match, copy `dp[i-1][j-1]` with cost `0`.
3. **Why is length filtering (`|M - L| > T`) always safe?**
   Every insert/delete shifts length by `±1` and every substitution by `0`, Thus any sequence of edits transforming length `M` into length `L` must contain at least `|M - L|` edits. If `|M - L| > T`, the minimum edit distance is guaranteed to exceed `T` (zero false negatives).
4. **Why swap strings in `OptimizedEditDistance`?**
   Allocating rows along the shorter string ensures auxiliary space is strictly `O(min(M, L))` even when comparing a 3-letter query like `"MIT"` against a 30-letter institution name.
