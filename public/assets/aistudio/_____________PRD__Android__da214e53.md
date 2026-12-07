# আমার বাজার (Amar Bazar) — Product Requirements Document

**Platform:** Android (native) · **Language of UI:** Bengali (বাংলা) · **Storage:** local database only (offline-first) **Reference design:** the file `bazar.html` (web prototype). The Android app must match its layout, colors, spacing, labels and behavior exactly. Open that file in a browser side by side while building.

> How to use this document: give this PRD **and** the `bazar.html` file to an AI coding tool (Claude Code, Cursor, Android Studio Gemini, etc.). Ask it to build the app step by step following Section 14 (Build order). All Bengali strings in quotes are the exact UI text to use.

---

## 1. Product overview

A personal monthly grocery (বাজার) planner and expense tracker. The user keeps a monthly shopping list grouped into categories, marks items as bought, records actual prices, tracks extra (unplanned) expenses, sees a dashboard of spending against a monthly budget, and can browse the full history of any past month. Prices are managed through a separate **unit price list** so that changing a unit price automatically updates every total in the app.

### Goals

- Plan the monthly bazar by category and know the total cost before shopping.
- Check items off while shopping and record the real price paid.
- Always see: total planned, amount bought so far, amount remaining, budget left.
- Keep a permanent month-by-month history.
- Work 100% offline; all data saved in a local database on the phone.

### Non-goals (v1)

- No login, no cloud sync, no multi-user, no ads, no web backend.

---

## 2. Tech stack (required)

| Area | Choice |
| --- | --- |
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 (custom theme, see Section 3) |
| Architecture | MVVM, single-activity, Navigation Compose, StateFlow |
| Local DB | Room (SQLite) with migrations |
| Small settings | DataStore (current month key, theme override) |
| DI | Hilt (or manual DI) |
| Min SDK | 26 · Target SDK latest |
| Font | Hind Siliguri (bundle in `res/font`), fallback Noto Sans Bengali / system |
| Theme | Follows system light/dark automatically |

All amounts are stored as `Double` (or `Long` paisa-free integer taka plus decimal where needed); the display rounds to whole taka.

---

## 3. Design system (must match bazar.html)

### 3.1 Color tokens

| Token | Light | Dark |
| --- | --- | --- |
| background `bg` | #F4F7F5 | #0E1512 |
| card surface `card` | #FFFFFF | #17211C |
| text `tx` | #14231C | #E8F1EC |
| muted text `mu` | #6B7C74 | #8FA299 |
| primary `pr` | #0F9D68 | #2FC58A |
| primary container `pr2` | #D9F3E8 | #17352A |
| accent (extra expenses) `ac` | #F59E0B | #F59E0B |
| danger `rd` | #E5484D | #E5484D |
| border `bd` | #E2E9E5 | #25332C |

Hero card gradient (both themes): linear 135° from #0F9D68 to #087A50, white text. Disable-button / delete tint: background #FDE8E8, text = danger.

### 3.2 Shape, spacing, typography

- Screen horizontal padding 14dp, top 12dp, bottom 96dp (space for bottom nav). Content max width 520dp, centered.
- Cards: radius 18dp, 1dp border `bd`, padding 14dp, 12dp bottom margin.
- Inputs/selects/buttons: radius 12dp, 1dp border, height ≈ 48dp, background `bg`.
- Bottom sheet: top radius 22dp, padding 18dp, dim scrim 45% black.
- Progress bars: height 8dp, radius 6dp, track `pr2`, fill `pr`.
- Check box: 26dp square, radius 8dp, 2dp border `bd`; when done: filled `pr`, white ✓.
- Chip: radius 20dp, bg `pr2`, text `pr`, 12sp.
- Text sizes: screen title 18sp bold; big hero number 28sp bold; card values 16sp bold; labels 13sp; muted small 12sp.
- FAB (extended): bottom-right, 18dp from right, above bottom nav; bg `pr`, white bold text, radius 16dp, elevation 6dp.

### 3.3 Bottom navigation (5 tabs, always visible)

| Order | Icon | Label | Screen |
| --- | --- | --- | --- |
| 1 | 🏠 | হোম | Dashboard |
| 2 | 📝 | তালিকা | Shopping list |
| 3 | ➕ | অতিরিক্ত | Extra expenses |
| 4 | 💲 | ইউনিট | Unit prices |
| 5 | 🗓️ | ইতিহাস | History |

Active tab: color `pr`, bold. Inactive: `mu`. Bar bg `card`, top border `bd`.

### 3.4 Top header (on every screen)

Left: "🛒 " + screen title. Right (all screens except History): month switcher `‹  <month name year>  ›` — two 38dp square buttons (radius 12dp, bordered) around the month label (14sp bold, min width 92dp, centered). Screen titles: Dashboard "ড্যাশবোর্ড", List "বাজারের তালিকা", Extra "অতিরিক্ত", Unit "ইউনিট প্রাইস", History "ইতিহাস".

---

## 4. Number, date and text formatting (global rules)

- **Bengali digits:** convert 0-9 to ০-৯ everywhere (including inputs' displayed text on cards; input fields themselves may show Latin digits while typing).
- **Rounding:** displayed amounts are rounded to whole taka. Quantities keep up to 4 decimals (trailing zeros removed).
- **Grouping:** thousands separator every 3 digits, e.g. ১,০৫০ and ১১,০৬০.
- **Currency:** prefix "৳" → `৳১,০৫০`.
- **Month label:** `<Bengali month> <Bengali year>`, e.g. "অক্টোবর ২০২৬". Months: জানুয়ারি, ফেব্রুয়ারি, মার্চ, এপ্রিল, মে, জুন, জুলাই, আগস্ট, সেপ্টেম্বর, অক্টোবর, নভেম্বর, ডিসেম্বর.
- Month key format: `YYYY-MM` (e.g. `2026-10`).

---

## 5. Units and conversion (core business logic)

### 5.1 Unit list (fixed, in this order, used in every dropdown)

`কেজি`, `গ্রাম`, `লিটার`, `পিস`, `প্যাকেট`, `খাচি`, `বস্তা`, `সেট`, `সরাসরি টাকা` (called DIRECT below).

### 5.2 Conversion factor to base unit

- `factor(গ্রাম) = 0.001` (1 গ্রাম = 0.001 কেজি). All other units: factor = 1.
- Weight group = {কেজি, গ্রাম}. Two units are *compatible* if they are equal or both in the weight group. কেজি and লিটার are **not** compatible (no conversion).
- Base unit of an item's price: কেজি if its price unit is in the weight group, otherwise the unit itself.

### 5.3 Item pricing model

Each item has two independent parts:

1. **Price definition (Unit tab):** `rate` = price per **1 base unit** (e.g. ৳৪০০ per কেজি), plus a display reference `refQty` + `refUnit` (what the user typed, e.g. 100 গ্রাম).
2. **Buy quantity (List tab):** `buyQty` + `buyUnit` (what the user will buy, e.g. 250 গ্রাম).

Formulas:

- `refPrice = rate × refQty × factor(refUnit)` (the price shown in the Unit tab input)
- `estimated = if buyUnit == DIRECT: rate else rate × buyQty × factor(buyUnit)`
- `cost(item) = actualPrice ?? estimated`
- DIRECT items: `buyQty = 1`, `refQty = 1`; `rate` holds the total taka amount.

Example: ধনে গুড়া — user enters ref 100 গ্রাম = ৳৪০ → `rate = 40 / (100 × 0.001) = 400` per কেজি. Unit tab header shows "৳৪০০ /কেজি". Buying 250 গ্রাম → ৳১০০; buying 1 কেজি → ৳৪০০.

---

## 6. Data model (Room)

```kotlin
@Entity data class CategoryEntity(@PrimaryKey(autoGenerate=true) val id:Long=0, val name:String, val emoji:String, val sortOrder:Int)

@Entity data class MonthEntity(@PrimaryKey val key:String /* "2026-10" */, val budget:Double)

@Entity(indices=[Index("monthKey"),Index("categoryId")])
data class ItemEntity(
  @PrimaryKey(autoGenerate=true) val id:Long=0,
  val monthKey:String, val categoryId:Long, val name:String,
  val buyQty:Double, val buyUnit:String,        // list tab
  val rate:Double, val refQty:Double, val refUnit:String, // unit tab
  val estimated:Double,                          // derived, stored for fast queries
  val actualPrice:Double?,                       // null = use estimated
  val done:Boolean, val disabled:Boolean, val sortOrder:Int)

@Entity data class ExtraExpenseEntity(@PrimaryKey(autoGenerate=true) val id:Long=0, val monthKey:String, val title:String, val amount:Double, val date:String /* yyyy-MM-dd */)
```

- `UnitType` enum with Bengali label, factor, group.
- Items belong to a month (each month has its own copy so history never changes).
- Settings in DataStore: `currentMonthKey` (defaults to the real current month).
- Whenever `rate`, `buyQty`, `buyUnit` change → recompute `estimated` in the repository (single place, `PriceCalculator`).
- Use a Room transaction for any multi-row change.
- Provide DB migrations; never drop data on version bump.

---

## 7. Month handling

- App opens on the real current month (or last viewed month).
- `‹` goes to the previous month, `›` to the next; there is no limit.
- **First visit to a month that has no data:** create it automatically by copying the nearest earlier month: same budget, same items (same categories, units, rates, buy quantities), with `done=false`, `actualPrice=null`, `disabled` preserved? → **reset to false**, and no extra expenses. If no earlier month exists, create it from the seed data (Section 13) with budget ৳১০,০০০.
- Editing a month never changes other months.

---

## 8. Screens and features

### 8.1 Dashboard (হোম)

All numbers use only **active (not disabled)** items.

1. **Hero card (green gradient, tappable):** left a circular progress ring (92dp) showing `spent / budget` as a percentage (white ring on translucent track; turns light red #FFB4B4 if over 100%, ring capped at full). Right: small text "এ মাসের মোট খরচ", big `spent`, small "বাজেট ৳X ✎". Tapping opens the **Budget sheet** (Section 9.4).
   - `spent = Σ cost(done active items) + Σ extra expenses`.
2. **Three small cards in a row:** "বাকি" = `budget − spent` (red if negative, green otherwise); "বাজার" = Σ cost(done active items); "অতিরিক্ত" = Σ extras (accent color).
3. **Total bazar card:** title "মোট বাজার (সক্রিয় আইটেম)" with `plan = Σ estimated(active items)` on the right; progress bar = `bought / plan`; row "কেনা হয়েছে" = bought amount (green, bought = Σ cost of done active items); row "এখনো বাকি" = Σ estimated of active items not yet done; footer "X/Y আইটেম কেনা" plus " · Nটি বাদ" when N items are disabled.
4. **Category spending card** "সেকশন অনুযায়ী খরচ": for each category that has active items or spending, one row: `<emoji> <name>` left, `bought / planned` right (e.g. "৳৩০০ / ৳১,১৬০"), and a bar whose width = `bought / max over all categories of max(bought, planned)`.
5. **Recent extras card** "সাম্প্রতিক অতিরিক্ত খরচ": last 3 extras (title, date, amount) and a green link "সব দেখুন" → Extra tab. Empty text: "কিছু নেই".

### 8.2 Shopping list (তালিকা)

- One card per category (all categories shown, even empty). Header (tappable to expand/collapse, default expanded): `<emoji> <name>` left; right: `done/activeCount` (only active items counted) + small ✎ button (edit category) + ▾/▸.
- Empty expanded category shows muted text "খালি — আইটেম যোগ করুন".
- **Item row:** \[check box\] \[name (bold) + small line\] \[price bold\] \[eye button 👁️/🙈\].
  - Small line = `buyQty buyUnit` (Bengali digits, e.g. "৫ কেজি"; DIRECT items show "সরাসরি টাকা") followed by `  · ৳rate/baseUnit ` (not shown for DIRECT).
  - Price shown = `cost(item)`.
  - Tapping the check box toggles `done`. When marking done, price is the estimated unless an actual price was entered. Un-checking clears `actualPrice`. Disabled items cannot be checked.
  - Done rows: name struck through and muted.
  - Tapping the name/price opens the **Item sheet** (9.1).
  - **Eye button:** toggles `disabled` for this month only. Disabled row is drawn at 45% opacity, shows 🙈, cannot be checked, and is **excluded from every total, count and chart** on all screens.
- Bottom of the list: dashed full-width button "＋ নতুন ক্যাটেগরি" (9.5). Floating button "＋ আইটেম" (9.2).

### 8.3 Extra expenses (অতিরিক্ত)

- Card with title "অতিরিক্ত খরচ" and the month's total (accent color, bold).
- List of extras, newest first: title, date, amount. Tapping one asks a confirm dialog "মুছে ফেলবেন?" and deletes on OK. Muted hint under the card: "মুছতে আইটেমে ট্যাপ করুন".
- Empty: "এ মাসে কোনো অতিরিক্ত খরচ নেই".
- FAB "＋ খরচ যোগ" opens the **Extra sheet** (9.3). Extras count toward `spent` and the dashboard.

### 8.4 Unit prices (ইউনিট) — price list only, **no buying quantities**

- Top card: label "ইউনিটের ধরন (ফিল্টার)", a dropdown with "সব আইটেম" + the 9 units (filters by `refUnit`), and caption "Nটি আইটেম — ওপরে ডানে প্রতি একক্রের দাম দেখায়" (use: "…ওপরে ডানে প্রতি এককের দাম দেখায়").
- One card per item (disabled items at 45% opacity). Card header: name left; **right: `৳rate` + " /" + base unit** (e.g. "৳৪০০ /কেজি"); for DIRECT show only `৳rate`.
- Card controls row: `[refQty input 70dp]` `[unit dropdown, flexible]` `[price input 92dp]` (the ref qty input is hidden for DIRECT). Caption: "এই পরিমাণের দাম (৳)" (DIRECT: "মোট টাকা").
- Behaviors (apply immediately on field commit, then recompute all dependent values, estimated prices and every screen):
  1. **Change price input** → `rate = price / (refQty × factor(refUnit))`.
  2. **Change refQty** → rate stays the same; the price field updates to `rate × newQty × factor(refUnit)` (e.g. 100 গ্রাম/৳৪০ → 200 গ্রাম shows ৳৮০).
  3. **Change unit within weight group** (কেজি↔গ্রাম) → convert refQty (`refQty × factor(old) / factor(new)`), rate unchanged, displayed price unchanged (100 গ্রাম/৳৪০ → 0.1 কেজি/৳৪০).
  4. **Change unit to another group** → keep the displayed price, recompute `rate = price / (refQty × factor(new))`; set the item's `buyUnit = new unit` (buy quantity kept).
  5. **Change unit to DIRECT** → `refQty=1`, `buyQty=1`, `buyUnit=DIRECT`, `rate = current displayed price`.
  6. After any change, if the buy unit is no longer compatible with the price unit, set `buyUnit = refUnit`.
  7. If the item is done and its `actualPrice` was null or equal to the old estimated price, keep it following the new estimated price; a manually entered different actual price is preserved.

---

## 9. Bottom sheets / dialogs (modal bottom sheet, title 18sp bold)

Fields are labeled (13sp muted) above each input. Buttons at the bottom in one row: \[মুছুন (red tint, only when deletable)\] \[বাতিল (neutral)\] \[সেভ (primary)\]. Saving closes the sheet and re-renders everything. Tapping the scrim cancels.

### 9.1 Item sheet (title "আইটেম") — opened from the list

Fields in order:

1. "নাম" — text.
2. "কতটুকু কিনবেন (পরিমাণ)" — decimal number (`buyQty`).
3. "একক" — dropdown limited to compatible units: weight items → \[কেজি, গ্রাম\]; DIRECT → \[সরাসরি টাকা\]; any other item → its own unit only.
4. "হিসাবকৃত দাম (৳) — ইউনিট ট্যাব থেকে অটো, এডিট যাবে না" — **read-only (disabled)** field showing `estimated`.
5. "আসল দাম (৳) — দাম বদলালে এখানে লিখুন (খালি = অটো)" — decimal; shows empty when it equals the estimate. Saved value overrides `estimated` in all totals for this month.
6. "সেকশন" — dropdown of categories. Buttons: মুছুন (deletes the item from this month), বাতিল, সেভ.

### 9.2 New item sheet (title "নতুন আইটেম")

Fields: "নাম"; "একক" (all 9 units); "১ একক-এর দাম (৳) — সরাসরি টাকা হলে মোট" (decimal → `rate = price / factor(unit)`, `refQty=1`, `refUnit=unit`); "কতটুকু কিনবেন (পরিমাণ)" (default 1; ignored for DIRECT); "সেকশন". Empty name → nothing is saved. Every item must always have a unit.

### 9.3 Extra sheet (title "অতিরিক্ত খরচ")

Fields: "কী কারণে?" (text), "টাকা (৳)" (decimal), "তারিখ" (date picker, default today). Saved only if title is non-empty and amount > 0.

### 9.4 Budget sheet (title "মাসের বাজেট")

Field "বাজেট (৳)" — decimal. Saves `MonthEntity.budget` of the current month only.

### 9.5 Category sheets

- New: title "নতুন ক্যাটেগরি", fields "নাম", "ইমোজি" (default 📦).
- Edit: title "ক্যাটেগরি এডিট", same fields + মুছুন. **Delete is allowed only if no item in any month uses the category;** otherwise show an alert: "এই ক্যাটেগরিতে আইটেম আছে। আগে আইটেমগুলো অন্য ক্যাটেগরিতে সরান।" Categories are global (shared by all months).

---

## 10. History (ইতিহাস)

- Shows every month that exists in the database, newest first. No month switcher in the header here.
- Each month card (tappable): left month label, right chip "X/Y কেনা" (done/active items); progress bar = `spent / budget` (capped at 100%); bottom row: small text "বাজার ৳A + অতিরিক্ত ৳B" and bold total `spent`.
- Tapping a card sets that month as the current month and opens the List tab. All edits on past months are allowed.

---

## 11. Local database & data safety

- Everything is stored in Room only; the app works fully offline and requests no network permission.
- Writes happen immediately on every change (no save button for toggles/inputs on cards).
- Add **Export / Import backup** in a Settings screen reachable from a ⚙️ icon in the dashboard header: export all tables to one JSON file via the Android share sheet / Storage Access Framework; import replaces or merges after confirmation ("ব্যাকআপ রিস্টোর করবেন? বর্তমান ডেটা মুছে যাবে"). Optional: enable Android Auto Backup for the DB.
- Include a unit test suite for `PriceCalculator` (Section 12 cases).

---

## 12. Acceptance tests (must pass)

1. ধনে গুড়া: ref 100 গ্রাম = ৳৪০ → rate 400/কেজি; header "৳৪০০ /কেজি"; buy 250 গ্রাম → ৳১০০; buy 1 কেজি → ৳৪০০.
2. Change ref qty to 200 গ্রাম → price field shows ৳৮০, header still ৳৪০০/কেজি.
3. Change unit from গ্রাম to কেজি → ref becomes 0.1 কেজি, price field still ৳৪০.
4. হলুদ: 0.5 কেজি = ৳১৬০ → rate 320/কেজি; list shows ৳১৬০ when buying 0.5 কেজি.
5. DIRECT item (দারচিনি, এলাচ, তেজপাতা, ৳১৫০): shows only "সরাসরি টাকা" in list and no quantity input in unit tab.
6. Disabling an item removes its price from plan, bought, remaining, category bars and counts (e.g. "৫/৩৪" becomes "৫/৩৩" with "· ১টি বাদ").
7. Entering an actual price ৳১২০ for an item estimated ৳১০০ makes the dashboard "বাজার" use ৳১২০; clearing the field returns to ৳১০০.
8. Changing a unit price in the Unit tab updates the list, dashboard, category card and history totals immediately.
9. Opening an empty future month copies items from the previous month with all checks and actual prices cleared and empties extras.
10. Killing and reopening the app keeps all data.
11. Dark and light themes match the token table.

---

## 13. Seed data (first launch, month = current month, budget ৳১০,০০০)

Categories in order: 🌶️ মসলা · 🌾 ডাল ও চাল · 🛢️ তেল-চিনি-লবণ · 🐟 মাছ · 🥩 মাংস · 🥚 ডিম ও সবজি · 🍜 নাস্তা · 🧼 পরিষ্কার সামগ্রী · 📦 অন্যান্য. Columns: item · buy qty & unit · total ৳ for that quantity (derive `rate` = total ÷ (qty × factor)). Reference unit = buy unit (except ধনে গুড়া/তিল/তিশি/মেথি/চিয়াসিড whose reference is the gram quantity shown).

| Category | Items (qty unit = ৳total) |
| --- | --- |
| মসলা | পেয়াজ ৬ কেজি=৩০০ · রসুন ২ কেজি=২০০ · আদা ০.৫ কেজি=৮০ · জিরা ০.৫ কেজি=১৯০ · দারচিনি, এলাচ, তেজপাতা সরাসরি টাকা=১৫০ · শুকনা মরিচ সরাসরি টাকা=৪০ · ধনে গুড়া ১০০ গ্রাম=৪০ · হলুদ ০.৫ কেজি=১৬০ |
| ডাল ও চাল | চাল ১ বস্তা=১৩০০ · আটা ১৫ কেজি=৬০০ · মুগডাল ০.৫ কেজি=৯০ · মসুর ডাল ০.৫ কেজি=৭০ · ছোলার ডাল ০.৫ কেজি=৬০ |
| তেল-চিনি-লবণ | সয়াবিন তেল ৫ লিটার=১০৫০ · চিনি ১ কেজি=১২০ · লবণ ২ কেজি=৮০ |
| মাছ | রুই মাছ ৪ পিস=১২০০ · পাকাল ১ কেজি=১০০০ · জিয়েল ১ কেজি=৩০০ · টাকি ১ কেজি=২৫০ · বাটা ১ কেজি=৩০০ · ইলিশ ৪ পিস=১৬০০ · চিংড়ি ০.৫ কেজি=৪০০ · টেংরা ১ কেজি=৭০০ |
| মাংস | ব্রয়লার মুরগি (২ কেজি) ১ পিস=৩৬০ · সোনালী মুরগি (১.৫ কেজি) ১ পিস=৫০০ · গরু ১.৫ কেজি=১২০০ · খাসি ১ কেজি=১৩০০ · ঘেলু ২ পিস=৪০০ · ফেকসা ২.৫ কেজি=৬০০ · কলিজা সরাসরি টাকা=৪০০ · পা সরাসরি টাকা=০ · ভুঁড়ি সরাসরি টাকা=০ |
| ডিম ও সবজি | ডিম ৩ খাচি=১১০০ · আলু ৫ কেজি=১৫০ · কাঁচা সবজি ২ কেজি=১২০ |
| নাস্তা | সেমাই ২ প্যাকেট=৯০ · নুডলস ২ প্যাকেট=১৬০ · সুজি ০.৫ কেজি=৫০ · মুড়ি ২ কেজি=২০০ · ছোলাচুর ০.৫ কেজি=১০০ · বিস্কুট ৪ প্যাকেট=২০০ |
| পরিষ্কার সামগ্রী | সাবান ৪ পিস=২০০ · ভিম ৫ পিস=৫০ · হুইল পাউডার ২ কেজি=২৫০ · হারপিক ২ পিস=২০০ |
| অন্যান্য | খেজুর ১ কেজি=৬০০ · সাদা তিল ১০০ গ্রাম=৪০ · তিশি ১০০ গ্রাম=৩০ · মেথি ২০০ গ্রাম=৪০ · চিয়াসিড ২৫০ গ্রাম=১১০ · কলা সরাসরি টাকা=২০০ · ডায়াবেটিস বিস্কুট সরাসরি টাকা=০ |

Note: these prices are estimates read from a handwritten list; the user will edit them in the app.

---

## 14. Suggested build order (give to the AI tool step by step)

1. Project setup: Compose, Material3 theme with the color tokens (light/dark), Hind Siliguri font, Navigation Compose with the 5-tab bottom bar.
2. `UnitType`, `PriceCalculator` and its unit tests (Section 5, 12).
3. Room: entities, DAOs, repository, seed loader, month auto-creation (Section 7), DataStore for current month.
4. Shared UI: Bengali number formatter, `AppCard`, `AppBottomSheet`, header with month switcher, FAB.
5. Dashboard screen (8.1).
6. List screen with categories, item rows, eye button, item/new item/category sheets (8.2, 9.1, 9.2, 9.5).
7. Unit screen with all conversion behaviors (8.4).
8. Extra expenses screen and sheet (8.3, 9.3) and budget sheet (9.4).
9. History screen (10).
10. Backup export/import (11), polish, empty states, dark mode check, run acceptance tests (12).

**Final check:** compare every screen against `bazar.html` for layout, colors, spacing and Bengali text.
