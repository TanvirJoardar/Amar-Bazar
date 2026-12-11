# Google AI Studio Prompt — Offline Meal Planner (Android)

> **কীভাবে ব্যবহার করবেন:** AI Studio-তে আপনার Android প্রজেক্টের কোড আপলোড/পেস্ট করুন, সাথে `offline_meal_planner.html` ফাইলটিও attach করুন (এটি কাজ করা reference implementation), তারপর নিচের `=== PROMPT START ===` থেকে `=== PROMPT END ===` পর্যন্ত পুরোটা কপি করে দিন। `[FILL IN]` লেখা জায়গাগুলো নিজের তথ্য দিয়ে বদলে নিন।

=== PROMPT START ===

# ROLE
You are a senior Android engineer. Add a fully **offline, rule-based Meal Plan Generator** to my EXISTING Android app. Do NOT rewrite or break existing features. Follow the app's existing architecture, language, DI, navigation, theming and naming conventions.

# PROJECT CONTEXT (fill in)
- App language: [FILL IN: Kotlin / Java]
- UI toolkit: [FILL IN: Jetpack Compose / XML Views]
- Architecture: [FILL IN: MVVM / MVI / other]
- Local DB: [FILL IN: Room / SQLite / other]
- Min SDK: [FILL IN]
- Navigation: [FILL IN]
- Where the new feature should live: [FILL IN: new screen reachable from ... ]

**First step:** inspect the existing project, then reply with a short list of your assumptions and the file plan (which files you will add/modify). Then implement. If something essential is missing from the project info above, choose the most conventional option, state it, and continue (do not stop to ask).

# HARD REQUIREMENTS
1. 100% offline. No network calls, no AI/LLM/API calls, no Gemini. Pure deterministic-rules + randomness in local code.
2. The generator must run **off the main thread** (coroutines / executor) and show a progress state.
3. All UI text is **Bengali** (labels given below). Dates formatted with locale `bn-BD`. Make sure a Bengali-capable font renders correctly.
4. Persist locally: (a) food selection checklist, (b) curry→fish mapping, (c) last generated plan (optional but desirable), (d) generator settings.
5. Keep Generator and Validator as **separate modules**. The Validator is the final judge: a plan is never shown as "valid" unless the Validator passes it.
6. Add unit tests for the rule engine and generator (details at the end).

---

# 1. FOOD DATABASE (seed data — exact, do not add or drop items)

Each item: `id`, `name`, `group`, `type`, `selected` (default `true`), `canonical` (computed).

**canonical(name)** = lowercase → remove all whitespace → remove every occurrence of the words `দিয়ে`, `দিয়া`, `রান্না`, `ভাজি`, `তরকারি`.
Two foods are the "same food" if `id` is equal OR `canonical` is equal (and non-empty).

**Groups:** `BREAKFAST` (সকালের খাবার), `BHORTA` (ভর্তা), `FRY` (ভাজি), `CURRY` (তরকারি), `MEAT` (মাংস), `EGG` (ডিম), `FISH` (মাছ), `DAL` (ডাল), `SALAD` (সালাদ).
**Types:** `VEG`, `EGG`, `MEAT`, `FISH`, `DAL`, `BHORTA`, `OTHER`.

UI sections: **"সকালের খাবার"** (only the 19 BREAKFAST items) and **"দুপুরের খাবার"** (all other groups).

## 1.1 BREAKFAST — সকালের খাবার (19)  (group=BREAKFAST)
| id | name | type |
|---|---|---|
| B01 | ডিম ভাজি | EGG |
| B02 | দুধ দিয়ে রুটি | OTHER |
| B03 | হোটেল থেকে ডাল ভাজি | OTHER |
| B04 | ধাপড়া | OTHER |
| B05 | সেমাই | OTHER |
| B06 | সুজি | OTHER |
| B07 | কলা ঘণ্টো | VEG |
| B08 | আলু ঘণ্টো | VEG |
| B09 | আলু ভাজি | VEG |
| B10 | ধুন্দল ভাজি | VEG |
| B11 | ঢেঁড়স ভাজি | VEG |
| B12 | বরবটি আলু ভাজি | VEG |
| B13 | শিম আলু ভাজি | VEG |
| B14 | ডাল দিয়ে পালং শাক | VEG |
| B15 | পেঁপে ভাজি | VEG |
| B16 | বুটের ডাল | DAL |
| B17 | রাতের তরকারি | OTHER |
| B18 | ডিম দিয়ে ভাত ভাজি | EGG |
| B19 | আলু পরোটা | VEG |

(Breakfast is exactly ONE item from this list. No roti is added separately.)

## 1.2 LUNCH — ভর্তা (7)  (group=BHORTA, type=BHORTA)
BH01 আলু ভর্তা · BH02 বেগুন ভর্তা · BH03 ডাল ভর্তা · BH04 পেঁপে ভর্তা · BH05 শিম ভর্তা · BH06 ওল ভর্তা · BH07 মাছ ভর্তা
(BH07 "মাছ ভর্তা" is type BHORTA, NOT FISH — it does not count as a fish day.)

## 1.3 LUNCH — ভাজি (13)  (group=FRY, type=VEG)
F01 বরবটি · F02 শিম · F03 লালশাক · F04 সবুজ শাক · F05 পালং শাক · F06 ভেন্ডি · F07 পাতাকপি · F08 চামড়া ভাজি · F09 পটল ভাজি · F10 মিষ্টি কুমড়া ভাজি · F11 কচুর পাতা ঘণ্ট · F12 পাতাকপি-ডাল ভাজি · F13 ফুলকপি-আলু ভাজি

## 1.4 LUNCH — তরকারি (20)  (group=CURRY)
type=VEG for all except: **C14, C15 → EGG**, **C20 → FISH**.
C01 ফুলকপি · C02 লাউ · C03 বেগুন · C04 মিচুড়ি · C05 পটল · C06 মিষ্টি কুমড়া · C07 টমেটো · C08 কচুর লতি · C09 কচুর মুখি · C10 ওল · C11 পুঁইশাক · C12 মিষ্টি কুমড়ার শাক · C13 কাঁচা কলা · **C14 ডিম ডাল (EGG)** · **C15 ডিম আলু (EGG)** · C16 পালং শাক · C17 মেটে আলু · C18 শিম · C19 মুলা-বেগুন · **C20 মুড়ো ঘণ্টো (FISH)**

## 1.5 LUNCH — মাংস (9)  (group=MEAT, type=MEAT)
M01 গরুর মাংস · M02 গরুর কলিজা · M03 গরুর ফেফসা · M04 গরুর মগজ · M05 খাসির পা · M06 ভুঁড়ি · M07 ব্রয়লার মুরগি · M08 সোনালী মুরগি · M10 হাঁস

## 1.6 LUNCH — ডিম (1)  (group=EGG, type=EGG)
M09 ডিম

## 1.7 LUNCH — মাছ (12)  (group=FISH, type=FISH)
FI02 রুই · FI03 তেলাপিয়া · FI04 টাকি · FI05 চিংড়ি · FI06 পাবদা · FI07 পুটি · FI08 বাটা · FI09 বেলে · FI10 টেংরা · FI11 পাকাল · FI12 জিয়েল · FI13 ইলিশ
(FI01 "মুড়ো ঘণ্টো" no longer exists in FISH — it was moved to CURRY as C20.)

## 1.8 LUNCH — সালাদ (3)  (group=SALAD, type=VEG)
S01 শসা · S02 গাজর · S03 লেবু

## 1.9 LUNCH — ডাল (1)  (group=DAL, type=DAL)
D01 ডাল রান্না

**Totals:** Breakfast 19; Lunch groups: ভর্তা 7, ভাজি 13, তরকারি 20, মাংস 9, ডিম 1, মাছ 12, সালাদ 3, ডাল 1 = 66. Grand total 85.

---

# 2. TURN THE CHECKLIST INTO A FEATURE

- A **Food Checklist screen**: two headed sections ("সকালের খাবার (selected/total)", "দুপুরের খাবার (selected/total)"), inside lunch each group has a sub-header with `selected/total`. Each row = checkbox + name + small id code.
- Buttons: "সব Select", "সব Unselect". Selection saved immediately.
- The generator uses ONLY items with `selected == true`.

# 3. CURRY ↔ FISH MAPPING

- Data: `Map<curryId, Set<fishId>>` for ALL 20 curries. **Default for every curry = all 12 fish allowed.**
- UI section "তরকারি ↔ মাছ ম্যাপিং": one expandable row per curry (collapsed shows name + chip "মাছ n/12"; chip turns red when n = 0). Expanded: a **multi-select list of all 12 fish** (checkboxes, 2 columns) plus buttons "সব মাছ" and "কোনোটি নয়". Fish currently Unselected in the main checklist are shown dimmed but still editable. Keep expanded/collapsed state when the list refreshes.
- Semantics: on a **fish day**, the generator picks a curry, then picks **one fish at random** from that curry's allowed fish **∩ currently selected fish**. A curry with an empty effective set is never used on a fish day.
- The mapping applies **only** to the fish combo. Egg days / bhorta dinners ignore it.
- The Validator also rejects any fish-day whose (fish, curry) pair violates the mapping.

---

# 4. DAY STRUCTURES

A day object: `{ date, kind: NORMAL|BHORTA, breakfast, lunch:{ fry, main[], bhortas[], dal, salad }, dinner }`.
Lunch always includes rice (ভাত) implicitly — do not store rice as an item.

## 4.1 NORMAL day
- **Breakfast:** exactly 1 selected BREAKFAST item.
- **Lunch:** 1 fry (FRY group) **+ exactly one of these 3 combos** (`combo`):
  - `MEAT`: `main = [1 MEAT item]`
  - `FISH`: `main = [1 FISH item, 1 CURRY item]` — pair must satisfy the mapping (§3). The curry may be ANY curry (including C14, C15, C20) as long as the mapping allows it.
  - `EGG`: `main = [M09 ডিম, 1 CURRY item whose type == VEG]` (so C14, C15, C20 can NOT be used here; C14/C15 are not "egg items" — only M09 is.)
  - **Optional dal:** D01 (see weekly quota §5.8).
  - **Optional salad:** 1 SALAD item (random chance, see settings).
- **Dinner:** none.

## 4.2 BHORTA day (ভর্তার দিন)
- **Breakfast:** exactly 1 selected BREAKFAST item.
- **Lunch:** exactly **2 different BHORTA items + D01 dal** (dal is mandatory). No fry, no main (meat/fish/egg), no salad.
- **Dinner:** exactly **1 CURRY item with type VEG** (so never C14/C15/C20).
- A bhorta day is possible only if: ≥2 BHORTA selected AND D01 selected AND ≥1 VEG curry selected. Otherwise silently skip bhorta days and show a notice ("ভর্তার দিন বাদ দেওয়া হয়েছে: ...").

---

# 5. HARD RULES (a plan violating any of these is INVALID)

**5.1 Structure** — each day matches §4 exactly.
**5.2 Same-day uniqueness** — across ALL items of one day (breakfast, fry, main, bhortas, dal, salad, dinner) no two foods may be "same food" (same id OR same canonical).
**5.3 Previous-day non-repetition** — no food (by id OR canonical) used on day *i* may appear anywhere (breakfast/lunch/dinner) on day *i−1*.
**5.4 No consecutive days of the same kind** — for each of: fish day, meat day, egg day, bhorta day. Definitions over ALL meals of a day:
  - fish day = any item with `type == FISH` (includes C20 মুড়ো ঘণ্টো)
  - meat day = any item with `type == MEAT`
  - egg day = any item with `type == EGG` (includes B01, B18, M09, C14, C15)
  - bhorta day = `kind == BHORTA`
**5.5 Meat day ⇒ no চামড়া ভাজি (F08)** as the fry.
**5.6 Fish-curry mapping** — §3.
**5.7 Dinner rule** — normal day: none; bhorta day: one VEG curry.
**5.8 Weekly dal quota** — setting `dalMin` (0–3, default 2). Split the plan into consecutive 7-day chunks starting at day 1 (the same chunks used in the UI weeks). For a chunk of length `len`, required dal days = `floor(dalMin × len / 7)`. A "dal day" = a day whose lunch contains D01 (bhorta days always count). Every chunk must reach its required count.
  Note: since there is only one dal item and rule 5.3 applies, dal can never be on two consecutive days.

**Month boundary:** the previous month's last day is unknown → rule 5.3/5.4 cannot be checked for day 1; show a small note about this in the validation report.

## Soft goals (never fail a plan for these)
- Spread usage evenly: prefer items used least so far in the plan.
- Meat / fish / egg variety; do not overuse the same item.
- Bhorta days should be occasional.

---

# 6. GENERATOR ALGORITHM (implement exactly this idea)

**Settings:** plan type (month / week / custom N days, 1–90), start date, `dalMin` (0/1/2/3, default 2), `saladP` ∈ {0 (কখনো নয়), 0.4 (মাঝে মাঝে, default), 0.85 (প্রায় প্রতিদিন)}, `maxAttempts` ∈ {100, 500 (default), 1500, 3000}.

**Pools** (from SELECTED items only):
```
breakfast, fry, meat, bhorta, dal, salad
eggItems  = selected group EGG                      // only M09
curry     = selected group CURRY
vegCurry  = curry where type == VEG
fishCurry = [ {curry c, fish list = selectedFish ∩ allowed(c)} for c in curry if that list is not empty ]
combos    = [MEAT if meat non-empty,
             FISH if fishCurry non-empty,
             EGG  if eggItems non-empty AND vegCurry non-empty]
bhortaOk  = bhorta.size >= 2 AND dal non-empty AND vegCurry non-empty
```

**Required-selection validation (before generating) — return clear Bengali errors:**
- breakfast empty → "কমপক্ষে ১টি সকালের খাবার Select করুন।"
- fry empty → "কমপক্ষে ১টি ভাজি Select করুন।"
- combos empty → "দুপুরের জন্য অন্তত একটি কম্বিনেশন দরকার: মাংস, অথবা (মাছ + তরকারি), অথবা (ডিম + নিরামিষ তরকারি)। মাছের জন্য “তরকারি ↔ মাছ ম্যাপিং”-ও দেখুন।"
- any week requires dal (`floor(dalMin*len/7) > 0`) but D01 not selected → error telling to select "ডাল রান্না" or set dalMin = 0.

**Pre-plan dal days** (per attempt): for each 7-day chunk choose `need = floor(dalMin*len/7)` days at random such that no two chosen days are adjacent (also not adjacent across chunk borders); retry up to 40 times, else the attempt fails. Result = `dalDays` (set of day indexes).

**Day sampling:**
```
sampleNormal(i):
  combo = random(combos)
  main  = combo==MEAT ? [random(meat)]
        : combo==FISH ? (fc = random(fishCurry); [random(fc.fish), fc.curry])
        : [random(eggItems), random(vegCurry)]
  return NORMAL{ breakfast=random(breakfast), fry=random(fry), main,
                 dal = (i in dalDays) ? random(dal) : null,
                 salad = (salad non-empty AND rand()<saladP) ? random(salad) : null }
sampleBhorta(i):
  return BHORTA{ breakfast=random(breakfast), bhortas=2 distinct random, dal=random(dal),
                 dinner=random(vegCurry) }
```

**Candidates for day i:**
```
bhortaAllowed = bhortaOk AND prev.kind != BHORTA
                AND ( i in dalDays OR (i-1 not in dalDays AND i+1 not in dalDays) )
repeat up to 1500 tries, collect up to 15 DISTINCT valid candidates:
    day = (bhortaAllowed AND rand()<0.2) ? sampleBhorta(i) : sampleNormal(i)
    keep if sameDayValid(day) AND previousDayValid(day, prev)
sort ascending by score = sum(usageCount[itemId] for items in day) + rand()*2
```

**Backtracking (DFS), per attempt:**
```
dfs(i):
  if i == n: return true
  nodes++ ; if nodes > n*8+80: aborted=true; return false
  for cand in candidates(i):
     plan.push(cand); usage += cand
     if dfs(i+1): return true
     plan.pop(); usage -= cand
     if aborted: return false
  return false
```
**Outer loop:** `for attempt in 1..maxAttempts` (stop after 12 seconds total): build `dalDays`; run `dfs(0)`; if it succeeds, run the full `validatePlan()` — accept only if zero errors. If all attempts fail, return a Bengali failure message including the best depth reached ("সর্বোচ্চ X/N দিন পর্যন্ত") and likely causes (too few items, previous-day rule, consecutive rule, dal quota). **Never save or show an invalid plan as successful.**

**validatePlan(plan, dalMin)** returns a list of errors `{rule, date, message}` (not just boolean). It re-checks 5.1–5.8 independently of the generator.

---

# 7. SCREEN / UI SPEC (Bengali)

**Generator screen** (left panel on tablet / top section on phone):
- "Plan Type": segmented control → মাসিক / সাপ্তাহিক / কাস্টম দিন. Month picker (default: current month), week start date, custom days (1–90) + start date.
- "সপ্তাহে ন্যূনতম ডাল রান্নার দিন": 0 / 1 / 2 / 3 (default 2). Helper: "ভর্তার দিনের ডালও এই হিসাবে ধরা হয়।"
- "সালাদ (ঐচ্ছিক)": কখনো নয় / মাঝে মাঝে / প্রায় প্রতিদিন.
- "Generation attempt limit": 100 / 500 / 1500 / 3000.
- Buttons: "Meal Plan তৈরি", "আবার Validate", "Reset Plan".
- Stats row: Selected items · পরিকল্পিত দিন · ডালের দিন · ভর্তার দিন.
- Rule notice card (short summary of the structure).

**Result:** cards per 7-day week. Header: "সপ্তাহ N", date range, "ডাল X দিন (ন্যূনতম Y)". Each day card shows: date label (bn-BD, e.g. "মঙ্গলবার ১ ডিসেম্বর"), a coloured **day tag**, then three rows: "সকালের খাবার", "দুপুর · ভাত", "রাতের খাবার" (— if none). Last week shows only the remaining days.

**Day tag colours** (background / text):
- সাধারণ · মাংস → `#FDE8E8` / `#B42318`
- সাধারণ · মাছ → `#E0F2FE` / `#0369A1`
- সাধারণ · ডিম → `#FEF3C7` / `#92400E`
- ভর্তার দিন → `#FFF2E5` / `#9A4B00`

**Item chips** (each item is its own rounded pill; long-press / tooltip shows the role name):
- সকালের খাবার → `#EEF2FF` / `#3730A3`
- ভাজি → `#DCFCE7` / `#166534`
- মাংস → `#FDE8E8` / `#B42318`
- মাছ → `#E0F2FE` / `#0369A1`
- ডিম → `#FEF3C7` / `#92400E`
- তরকারি (also dinner curry) → `#EDE9FE` / `#5B21B6`
- ভর্তা → `#FFEDD5` / `#9A3412`
- ডাল → `#FEF9C3` / `#854D0E`
- সালাদ → `#CCFBF1` / `#115E59`
Show a small colour **legend** above the results. Chip colour for the main item follows the combo (meat/fish/egg); the curry paired with fish/egg is the তরকারি colour.
(Provide dark-theme variants consistent with the app's theme.)

**Validation Report** below the plan: green "সব Hard Rules Pass করেছে · N দিন পরীক্ষা করা হয়েছে" with the checked-rules list, or red with every violation (rule, date, message).

**Export:** JSON, CSV (UTF-8 with BOM, columns: Date, Day Type, Breakfast, Lunch, Dinner; Lunch items joined by " + "), and system share/print. JSON schema per day:
```json
{ "date":"2026-12-01", "dayType":"NORMAL|BHORTA", "lunchCombo":"MEAT|FISH|EGG|null",
  "breakfast":"…",
  "lunch":{ "base":"ভাত","fry":"…|null","main":["…"],"bhortas":["…"],"dal":"…|null","salad":"…|null" },
  "dinner":{"curry":"…"} | null }
```

**Loading/empty/error states:** progress indicator while generating; empty state text "বাম পাশ থেকে খাবার Select করে সময়সীমা নির্ধারণ করুন, তারপর “Meal Plan তৈরি” চাপুন।"; errors in a red card.

---

# 8. DATA & ARCHITECTURE (suggested; adapt to my project)

- `FoodItem(id, name, group, type, canonical, isSelected)` seeded once from §1 (idempotent seeding; app updates must not wipe the user's selections).
- `CurryFishMapping(curryId, fishId)` rows (or JSON in DataStore).
- `MealPlanSettings` (DataStore/SharedPreferences).
- Optional `SavedMealPlan` (date range + JSON).
- Modules: `FoodRepository`, `FoodSelectionManager`, `MealRuleEngine` (pure functions: `sameDayValid`, `previousDayValid`, `comboOf`, `weeklyDalCheck`), `MealCandidateGenerator`, `MealBacktrackingEngine`, `MealValidator` (returns error list), `MealPlanRepository`, `MealPlannerViewModel`, `MealPlannerScreen`, `FoodChecklistScreen`, `CurryFishMappingScreen`.
- Keep rule engine free of Android dependencies so it is unit-testable on the JVM.
- Use a seedable `Random` interface so tests are reproducible.

---

# 9. ACCEPTANCE TESTS (write these as unit tests and make them pass)

1. With ALL items selected, generate a 31-day plan 100 times (random seeds). Every plan: `validatePlan` returns 0 errors; every normal day has fry + exactly one valid combo; every bhorta day has 2 distinct bhorta + dal + 1 VEG dinner curry; no day has dinner except bhorta days.
2. No food (id or canonical) appears on two consecutive days; no two consecutive fish/meat/egg/bhorta days.
3. No meat day uses F08.
4. Weekly dal quota is met for every 7-day chunk (and the proportional quota for a short last chunk) for `dalMin` = 0, 1, 2, 3.
5. Mapping: set C01 → {FI13, FI02}, C02 → {} and everything else → {}; generate 40 plans: every fish day pairs C01 only with FI13/FI02; C02 never appears on a fish day.
6. C14, C15, C20 never appear in an EGG combo and never as a bhorta dinner.
7. All mappings empty → plan is still generated (no fish days) without error.
8. Minimal selection example must succeed for 14 days: B01,B02,B03,F01,F02,M01,FI02,C01,C02,D01,S01 selected (with the default mapping).
9. No VEG curry selected → bhorta days skipped + notice; no meat/fish/egg combo available → the specific Bengali error from §6.
10. Plan types: week (7 days), custom (1–90), month (28–31 days, correct number of days for the month).
11. Generation never blocks the UI thread; cancelling/leaving the screen cancels the job.
12. App restart keeps: selections, mapping, settings.

# 10. DELIVERABLES / OUTPUT FORMAT

1. A short plan of changed/added files.
2. Complete, compilable code for every added/changed file (no `...` placeholders, no pseudo-code), including DB migration/seed, DI wiring, navigation entry, string resources (Bengali), colours/theme entries, and the unit tests.
3. A short "How to verify" checklist.
4. List any assumption you made and anything you could not do.

Do not remove or alter unrelated existing code. Do not add any network/AI dependency.

=== PROMPT END ===

---

## আপনার জন্য নোট (প্রম্পটের বাইরে)

- AI Studio-তে প্রজেক্টের মূল ফাইলগুলো (ViewModel/Room/Navigation/Theme) আপলোড করলে আউটপুট অনেক নির্ভুল হবে।
- `offline_meal_planner.html` সাথে দিলে AI Studio JavaScript-এর কাজ করা লজিক দেখে হুবহু Kotlin/Java-তে অনুবাদ করতে পারবে — এটাই সবচেয়ে নিরাপদ উপায়।
- বড় আউটপুট এক উত্তরে না এলে বলুন: "এখন শুধু Rule Engine + Generator + tests দাও", তারপর "এখন UI screens দাও"।
