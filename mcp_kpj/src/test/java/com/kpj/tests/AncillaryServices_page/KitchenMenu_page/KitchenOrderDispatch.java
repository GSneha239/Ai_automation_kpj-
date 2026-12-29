package com.kpj.tests.AncillaryServices_page.KitchenMenu_page;

import com.kpj.core.DevHisBase;
import com.microsoft.playwright.Request;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;

// The page object has the same simple name — it is referenced by its fully-qualified name.

/**
 * Ancillary Services &gt; Kitchen &amp; Menu &gt; <b>Kitchen Order Dispatch</b> ({@code #/KitchenOrderDispatch}) — FULL WORKFLOW test (KD-01 … KD-32; KD-10 to KD-12 are the Therapeutic Diet, Consistency & Texture and Bed/Age/Diagnosis/Remarks filters),
 * both tabs; the saving cases only run when switched on.
 *
 * <p><b>List of Orders</b>: page load, Total Orders, meal-type columns, Date Range, Refresh, column filters (MRN, Patient Name, Ward, Diet Type,
 * Allergy), Print, Print Inpatient Serving Checklist, the meal-type print with no orders. <b>New Order</b> popup: validations (Meal Type, MRN,
 * menu item), patient search, menu per meal type, Meal For Companion / Patient, Close. <b>Full workflow (SAVES)</b>: KD-22 finds a patient whose
 * meal is pending and whose Diet Sheet has today's Day Specific Menu; KD-23 takes the order from that patient's meal icon (first menu item +
 * Malay special instructions, Save); KD-24 Print Meal Label of the row; KD-25 the meal-type print (labels + special instructions).
 * <b>Preparation</b>: queue per meal type, Save with no items, KD-28 Save of the ordered item (Stand By, Tasted, Completed, temperatures),
 * Print Item Preparation Queue, Print Taste Report / Order List. KD-31 cancels the order taken in KD-23 (clean-up). Prints are captured in the
 * page (no window, no download).</p>
 *
 * <p>When no Day Specific Menu exists for today's weekday (seen on Tuesday 15/12/2026: every meal type empty), KD-23/24/25/28/31 are reported
 * BLOCKED with that reason — an order cannot be placed without a menu.</p>
 *
 * <h3>Data</h3>
 * <ul>
 *   <li>Popup checks use the admitted patient {@code -Dkod.mrn} (default 1100339440) and meal type {@code -Dkod.meal} (default Breakfast).</li>
 *   <li>The full workflow is <b>ON by default</b>: one meal order is placed (KD-23/24/25) and cancelled again (KD-31, also run in a clean-up after the run if an order was left); {@code -Dkod.save=false} turns the order and cancel cases off. {@code -Dkod.prep=true} (with save) also does the Preparation Save KD-28, which cancelling the order does NOT undo. {@code -Dkod.special=} sets the special instructions.</li>
 *   <li>The Date Range case uses {@code -Dkod.from} (default: 30 days ago) to today.</li>
 * </ul>
 *
 * <p>&#9888; By default (when today has a menu; {@code -Dkod.save=false} skips it): one meal order (NEWORDER), which is then cancelled (CANCELORDER);
 * with {@code -Dkod.prep=true} also its preparation details (UPDATEPREPDETAIL), which stay saved.</p>
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.KitchenMenu_page.KitchenOrderDispatch" "-Ddevhis.postrun=off"
 * </pre>
 */
public class KitchenOrderDispatch extends DevHisBase {

    public KitchenOrderDispatch() { super("AncillaryServices_KitchenMenu_KitchenOrderDispatch"); }

    public static void main(String[] args) {
        KitchenOrderDispatch t = new KitchenOrderDispatch();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Pattern API = Pattern.compile("^https?://[^/]+/api/", Pattern.CASE_INSENSITIVE);

    private com.kpj.pages.AncillaryServices_page.KitchenMenu_page.KitchenOrderDispatch k;
    private final LocalDate today = LocalDate.now();
    private final String from = System.getProperty("kod.from", today.minusDays(30).format(DMY));
    /** Patient for the New Order popup checks; when it is not admitted any more KD-17 falls back to a patient from today's list. */
    private String mrn = System.getProperty("kod.mrn", "1100339440");
    private final String meal = System.getProperty("kod.meal", "Breakfast");
    /** The full workflow is ON by default: one meal order is placed (KD-23) and cancelled again (KD-31); -Dkod.save=false turns it off. */
    private final boolean doSave = !"false".equalsIgnoreCase(System.getProperty("kod.save", "true"));
    /** The Preparation Save (KD-28) cannot be undone by cancelling the order: it needs its own switch -Dkod.prep=true (with -Dkod.save=true). */
    private final boolean doPrep = doSave && "true".equalsIgnoreCase(System.getProperty("kod.prep", "false"));
    private final String special = System.getProperty("kod.special", "Kurang garam, tanpa santan");
    /** The Inpatient Serving Checklist header should have about one group per meal type; more cells than this means repeated groups. */
    private static final int CHECKLIST_MAX_HEADER_CELLS = 40;
    /** The server / Day Specific Menu run on Kuala Lumpur time, the browser (order date) on the PC's time: either counts as "today". */
    private final LocalDate todayKl = java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Kuala_Lumpur")).toLocalDate();

    /** The patient / meal the full workflow orders for (found by KD-22), and what it saved. */
    private String slotMrn = "", slotMeal = "", slotPatient = "", orderedItem = "", noMenuReason = "";
    private Object slotMealId = null, slotAdvice = null;
    private boolean orderSaved = false, orderCancelled = false;

    private boolean isToday(String d) { return d.equals(today.toString()) || d.equals(todayKl.toString()); }

    private final List<String> consoleErrors = new CopyOnWriteArrayList<>();
    private final List<String> apiFailures = new CopyOnWriteArrayList<>();
    private final List<String> defects = new ArrayList<>();
    private final List<String> observations = new ArrayList<>();

    private int todayOrders = 0;
    private Map<String, Object> firstRow = new LinkedHashMap<>();
    private List<String> items = new ArrayList<>();

    private static final class R {
        String desc, expected, actual = "", status = "PASS";
        R(String desc, String expected) { this.desc = desc; this.expected = expected; }
        R set(String actual, boolean ok) { this.actual = actual; this.status = ok ? "PASS" : "FAIL"; return this; }
        R set(String actual, String status) { this.actual = actual; this.status = status; return this; }
    }
    private interface Body { R run(); }

    // =================================================================================================================

    @Override
    protected void body() {
        meta("Ancillary Services - Kitchen & Menu - Kitchen Order Dispatch", "Ancillary Services > Kitchen & Menu > Kitchen Order Dispatch",
                "Functional test of the List of Orders (date range, filters, prints, meal labels), the New Order popup (validations, patient and menu) and the "
                        + "Preparation tab (queue and prints). Patient MRN " + mrn + "; " + (doSave ? "one meal order is SAVED and cancelled again" + (doPrep ? ", and its preparation is SAVED (cannot be undone)." : ".")
                        : "no order is saved (-Dkod.save=false was given: the order / cancel cases are skipped)."));
        attachMonitors();
        login();
        step("Login", "Log in with the configured test account (values not shown)", "Authenticated; application shell loaded", "Logged in to " + BASE, "PASS");
        k = new com.kpj.pages.AncillaryServices_page.KitchenMenu_page.KitchenOrderDispatch(page);
        try {
            tc("KD-01 Page Loading", this::pageLoading);
            if (!k.onScreen()) { addSummary("Result", "FAILED — Kitchen Order Dispatch could not be opened; remaining cases not run"); return; }
            k.spyAlerts();
            k.installWriteMonitor();   // from the start: the validation cases (empty Save, Save without item) must not write anything
            tc("KD-02 Today's Orders / Total Orders", this::todayList);
            tc("KD-03 Meal Type Columns", this::mealColumns);
            tc("KD-04 Date Range", this::dateRange);
            tc("KD-05 Refresh", this::refresh);
            tc("KD-06 Filter - MRN", this::filterMrn);
            tc("KD-07 Filter - Patient Name / Ward", this::filterNameWard);
            tc("KD-08 Filter - Diet Type", this::filterDietType);
            tc("KD-09 Filter - Allergy", this::filterAllergy);
            tc("KD-10 Filter - Therapeutic Diet", () -> filterSelectCase("TherapeuticDiet", "Therapeutic Diet"));
            tc("KD-11 Filter - Consistency & Texture Modified Diet", () -> filterSelectCase("ConsistencyTexture", "Consistency & Texture modified Diet"));
            tc("KD-12 Filter - Bed / Age / Diagnosis / Remarks", this::filterOtherColumns);
            tc("KD-13 Print (List of Orders)", this::printList);
            tc("KD-14 Print Inpatient Serving Checklist", this::printChecklist);
            tc("KD-15 Meal-Type Print With No Orders", this::mealPrintNoOrders);
            tc("KD-16 New Order - Popup / Empty Save / Empty MRN", this::newOrderEmpty);
            tc("KD-17 New Order - Patient Search", this::newOrderPatient);
            tc("KD-18 New Order - Menu for the Meal Type", this::newOrderMenu);
            tc("KD-19 New Order - Save Without Item", this::newOrderNoItem);
            tc("KD-20 New Order - Meal For Companion", this::newOrderCompanion);
            tc("KD-21 New Order - Close", this::newOrderClose);
            tc("KD-22 Find a Patient / Meal With Today's Menu", this::findOrderSlot);
            if (doSave) {
                tc("KD-23 Take Order - Save (SAVES)", this::takeOrder);
                tc("KD-24 Print Meal Label (row)", this::printMealLabel);
                tc("KD-25 Meal-Type Print - Meal Label / Special Instructions", this::mealPrintOptions);
            }
            tc("KD-26 Preparation - Queue", this::prepQueue);
            tc("KD-27 Preparation - Save With No Items", this::prepSaveEmpty);
            if (doPrep) tc("KD-28 Preparation - Save (SAVES, cannot be undone)", this::prepSave);
            tc("KD-29 Preparation - Print Item Preparation Queue", this::prepPrintQueue);
            tc("KD-30 Preparation - Print Taste Report / Order List", this::prepReports);
            if (doSave) tc("KD-31 Cancel Order (SAVES)", this::cancelTakenOrder);
            tc("KD-32 Console / Network Errors", this::consoleCheck);
        } finally {
            // Clean-up: an order that was saved must not be left behind when a case threw, timed out or KD-31 was skipped/failed.
            if (orderSaved && !orderCancelled) {
                try { tc("KD-31b Cancel Order (clean-up after the run)", this::cancelTakenOrder); } catch (Throwable ignore) { }
            }
            try { k.disarmPrintCapture(); } catch (Exception ignore) { }
            writeSummary();
        }
    }

    // =================================================================================================================
    // A. List of Orders
    // =================================================================================================================

    private R pageLoading() {
        R r = new R("Open Ancillary Services > Kitchen & Menu > Kitchen Order Dispatch from the sidebar",
                "The List of Orders opens with Date Range, Total Orders, Print Inpatient Serving Checklist, New Order, Print, Refresh and the order table");
        if (!k.navigateViaMenu()) return r.set("Did NOT open — " + k.navNotes + " (" + page.url() + ")", false);
        Map<String, String> b = k.buttons();
        List<String> need = List.of("Print Inpatient Serving Checklist", "New Order", "Print", "Refresh"), missing = new ArrayList<>();
        for (String n : need) if (!b.containsKey(n)) missing.add(n);
        return r.set("Loaded in " + secs(k.lastLoadMs) + "; buttons " + b.keySet() + (missing.isEmpty() ? "" : "; MISSING " + missing), missing.isEmpty());
    }

    private R todayList() {
        R r = new R("Read today's orders (click Refresh if the first load shows none)", "Date Range is off, the date is today, and Total Orders equals the patients listed");
        Map<String, Object> s = k.listState();
        if (n(s.get("list")) <= 0) {
            int api0 = apiFailures.size();
            k.refresh();
            s = k.listState();
            if (n(s.get("list")) > 0) observation("KD-02", "The screen opened with no orders; Refresh then listed " + s.get("list")
                    + (apiFailures.isEmpty() ? "" : " (failed calls so far: " + head(apiFailures, 2) + ")"));
            else if (apiFailures.size() > api0) observation("KD-02", "Refresh failed: " + head(apiFailures.subList(api0, apiFailures.size()), 2));
        }
        todayOrders = n(s.get("list"));
        List<Map<String, Object>> d = k.data("MRN", "PatientName", "Ward", "Bed", "DietType", "Allergy");
        if (!d.isEmpty()) firstRow = d.get(0);
        boolean ok = !Boolean.TRUE.equals(s.get("range")) && isToday(String.valueOf(s.get("orderdate"))) && n(s.get("total")) == todayOrders && n(s.get("rows")) >= todayOrders;
        return r.set("Order date " + s.get("orderdate") + ", range " + s.get("range") + "; Total Orders " + s.get("total") + ", list " + todayOrders + ", table rows " + s.get("rows")
                + (firstRow.isEmpty() ? "" : "; first: " + firstRow.get("MRN") + " " + s(firstRow.get("PatientName"))), todayOrders == 0 ? "MANUAL" : (ok ? "PASS" : "FAIL"));
    }

    private R mealColumns() {
        R r = new R("Read the meal-type columns of the order table", "One column per meal type, each meal type once");
        List<String> cols = k.mealColumns();
        Map<String, Integer> cnt = new LinkedHashMap<>();
        for (String c : cols) cnt.merge(c, 1, Integer::sum);
        List<String> dup = new ArrayList<>();
        cnt.forEach((n, c) -> { if (c > 1) dup.add(n + " ×" + c); });
        if (!dup.isEmpty()) defect("KD-03", "High", cols.size() + " meal-type columns for " + cnt.size() + " meal types — repeated: " + head(dup, 5)
                + " (the Inpatient Serving Checklist prints all of them and becomes unreadable)");
        return r.set(cols.size() + " column(s), " + cnt.size() + " distinct: " + head(cnt.keySet(), 12), !cols.isEmpty() && dup.isEmpty());
    }

    /**
     * Puts the list back on today after the app left it on a past date (KD-04). Everything that follows (New Order, Take Order, Cancel) is refused with
     * "Cannot place order for a past date" while it stays on the past date, so this must work. Calendar first; if the order date is still not today the
     * dates are typed instead (that route brought the screen back in the earlier runs).
     */
    private void resetListToToday() {
        String t = today.format(DMY);
        k.dateRange(true, t, t);
        k.dateRange(false, null, null);
        k.refresh();
        if (!isToday(String.valueOf(k.listState().get("orderdate")))) {
            observations.add("KD-04: the calendar reset did not bring the list back to today; the dates were typed instead");
            k.dateRangeTyped(true, t, t);
            k.dateRange(false, null, null);
            k.refresh();
        }
    }

    private R dateRange() {
        R r = new R("Tick Date Range, From " + from + " To " + today.format(DMY) + "; then untick", "The orders of the period are loaded (at least today's); unticking returns to today's orders");
        String p = k.dateRange(true, from, today.format(DMY));
        Map<String, Object> s = k.listState();
        int ranged = n(s.get("list"));
        k.dateRange(false, null, null);
        Map<String, Object> b = k.listState();
        int back = n(b.get("list"));
        String backDate = String.valueOf(b.get("orderdate"));
        boolean backToday = isToday(backDate);
        if (!backToday) {
            defect("KD-04", "High", "After Date Range is ticked (From " + from + ") and unticked, the list stays on " + backDate + " (" + back + " orders) instead of today ("
                    + todayOrders + " orders); New Order then says \"Cannot place order for a past date\"");
            // The stuck date survives leaving the screen; a today–today range followed by unticking puts the list back on today.
            resetListToToday();
        }
        boolean ok = p.isEmpty() && ranged >= todayOrders && backToday && back == todayOrders;
        return r.set("Range " + s.get("from") + " – " + s.get("to") + ": " + ranged + " order(s), Total Orders " + s.get("total") + (p.isEmpty() ? "" : " (" + p + ")")
                + "; after unticking: order date " + backDate + ", " + back + " order(s)"
                + (backToday ? "" : " — reset with a today–today range: now " + k.listState().get("orderdate") + ", " + k.listState().get("list") + " order(s)"), ok);
    }

    private R refresh() {
        R r = new R("Click Refresh", "Today's orders are loaded again");
        long t0 = System.currentTimeMillis();
        k.refresh();
        int n = n(k.listState().get("list"));
        return r.set(n + " order(s) in " + secs(System.currentTimeMillis() - t0), n == todayOrders);
    }

    private R filterMrn() {
        String m = s(firstRow.get("MRN"));
        R r = new R("Type MRN " + m + " in the MRN column filter; then an unknown MRN", "Only that patient is listed; the unknown MRN lists none");
        if (m.isEmpty()) return r.set("No orders today (KD-02)", "MANUAL");
        k.filterText("MRN", m);
        Set<String> mrns = new TreeSet<>(); for (Map<String, Object> x : k.data("MRN")) mrns.add(s(x.get("MRN")));
        k.filterText("MRN", "0000000000");
        int none = n(k.listState().get("list"));
        k.filterText("MRN", "");
        return r.set("MRN " + m + " → " + mrns + "; unknown → " + none + " row(s)", mrns.equals(Set.of(m)) && none == 0);
    }

    private R filterNameWard() {
        String name = s(firstRow.get("PatientName")), ward = s(firstRow.get("Ward"));
        R r = new R("Type part of the patient name \"" + name + "\"; then the ward \"" + ward + "\"", "Only matching rows are listed");
        if (name.isEmpty()) return r.set("No orders today (KD-02)", "MANUAL");
        String part = name.length() > 6 ? name.substring(0, 6) : name;
        k.filterText("PatientName", part);
        List<String> badN = new ArrayList<>(); for (Map<String, Object> x : k.data("PatientName")) if (!s(x.get("PatientName")).toLowerCase().contains(part.toLowerCase())) badN.add(s(x.get("PatientName")));
        int nN = n(k.listState().get("list"));
        k.filterText("PatientName", "");
        k.filterText("Ward", ward);
        List<String> badW = new ArrayList<>(); for (Map<String, Object> x : k.data("Ward")) if (!s(x.get("Ward")).toLowerCase().contains(ward.toLowerCase())) badW.add(s(x.get("Ward")));
        int nW = n(k.listState().get("list"));
        k.filterText("Ward", "");
        return r.set("Name \"" + part + "\" → " + nN + " row(s)" + (badN.isEmpty() ? "" : " NOT matching " + badN) + "; Ward → " + nW + " row(s)" + (badW.isEmpty() ? "" : " NOT matching " + badW),
                nN > 0 && nW > 0 && badN.isEmpty() && badW.isEmpty());
    }

    private R filterDietType() {
        R r = new R("Pick each Diet Type in the column filter", "Only rows of that diet type are listed");
        List<String> opts = k.filterOptions("DietType");
        if (opts.isEmpty()) return r.set("Diet Type filter has no values", todayOrders == 0 ? "MANUAL" : "FAIL");
        List<String> res = new ArrayList<>(), bad = new ArrayList<>();
        for (String o : opts) {
            String p = k.filterSelect("DietType", o);
            if (!p.isEmpty()) { bad.add(o + ": " + p); continue; }
            Set<String> got = new TreeSet<>(); for (Map<String, Object> x : k.data("DietType")) got.add(s(x.get("DietType")));
            res.add(o + "=" + n(k.listState().get("list")));
            if (!got.isEmpty() && !got.equals(Set.of(o))) bad.add(o + " lists " + got);
        }
        k.filterSelect("DietType", "All");
        return r.set(String.join(", ", res) + (bad.isEmpty() ? "" : "; WRONG: " + bad), bad.isEmpty());
    }

    private R filterAllergy() {
        R r = new R("Tick the Allergy filter", "Only patients with an allergy are listed");
        k.allergyOnly(true);
        List<String> none = new ArrayList<>(); for (Map<String, Object> x : k.data("MRN", "Allergy")) if (s(x.get("Allergy")).isEmpty()) none.add(s(x.get("MRN")));
        int n = n(k.listState().get("list"));
        k.allergyOnly(false);
        return r.set(n + " patient(s) with allergy" + (none.isEmpty() ? "" : "; WITHOUT allergy: " + none), todayOrders == 0 ? "MANUAL" : (none.isEmpty() ? "PASS" : "FAIL"));
    }

    /** A column filter select ({@code Therapeutic Diet}, {@code Consistency &amp; Texture}): every value, then All. */
    private R filterSelectCase(String field, String label) {
        R r = new R("Pick each value of the \"" + label + "\" column filter, then All", "Only rows of that value are listed; All lists every order again");
        List<String> opts = k.filterOptions(field);
        if (opts.isEmpty()) return r.set("The " + label + " filter has no values", todayOrders == 0 ? "MANUAL" : "FAIL");
        if (todayOrders == 0) return r.set("No orders today (KD-02) — " + opts.size() + " value(s) offered: " + head(opts, 8) + "; nothing to compare", "MANUAL");
        List<String> res = new ArrayList<>(), bad = new ArrayList<>();
        for (String o : opts) {
            String p = k.filterSelect(field, o);
            if (!p.isEmpty()) { bad.add(o + ": " + p); continue; }
            Set<String> got = new TreeSet<>();
            for (Map<String, Object> x : k.data(field)) got.add(s(x.get(field)));
            res.add(o + "=" + n(k.listState().get("list")));
            if (!got.isEmpty() && !got.stream().allMatch(g -> g.toLowerCase().contains(o.toLowerCase()))) bad.add(o + " lists " + got);
        }
        k.filterSelect(field, "All");
        int back = n(k.listState().get("list"));
        if (back != todayOrders) bad.add("after All the list holds " + back + " order(s), not " + todayOrders);
        return r.set(String.join(", ", res) + "; after All " + back + (bad.isEmpty() ? "" : "; WRONG: " + head(bad, 6)), bad.isEmpty());
    }

    /** Text column filters Bed, Age, Diagnosis, Remarks: the first order's value, then a value nobody has. */
    private R filterOtherColumns() {
        R r = new R("Type the first order's Bed, Age, Diagnosis and Remarks (part of it) in each column filter; then a value nobody has",
                "Only matching rows are listed; the unknown value lists none");
        if (todayOrders == 0) return r.set("No orders today (KD-02)", "MANUAL");
        Map<String, Object> row = k.data("Bed", "Age", "Diagnosis", "Remarks").get(0);
        List<String> res = new ArrayList<>(), bad = new ArrayList<>();
        for (String f : List.of("Bed", "Age", "Diagnosis", "Remarks")) {
            String v = s(row.get(f));
            if (v.isEmpty()) { res.add(f + ": first order has none (skipped)"); continue; }
            String part = v.length() > 12 ? v.substring(0, 12) : v;
            k.filterText(f, part);
            int n1 = n(k.listState().get("list"));
            List<String> notMatching = new ArrayList<>();
            for (Map<String, Object> x : k.data(f)) if (!s(x.get(f)).toLowerCase().contains(part.toLowerCase())) notMatching.add(s(x.get(f)));
            k.filterText(f, "zzzz-no-such");
            int none = n(k.listState().get("list"));
            k.filterText(f, "");
            res.add(f + " \"" + trim(part, 20) + "\" → " + n1 + " row(s), unknown → " + none);
            if (n1 < 1) bad.add(f + " \"" + part + "\" lists no row although the first order has it");
            if (!notMatching.isEmpty()) bad.add(f + " lists non-matching " + head(notMatching, 2));
            if (none != 0) bad.add(f + " unknown value still lists " + none);
        }
        int back = n(k.listState().get("list"));
        if (back != todayOrders) bad.add("after clearing the filters the list holds " + back + ", not " + todayOrders);
        return r.set(String.join("; ", res) + (bad.isEmpty() ? "" : " — WRONG: " + head(bad, 6)), bad.isEmpty());
    }

    private R printList() {
        R r = new R("Click Print; then filter to an unknown MRN and click Print", "The printed list holds today's orders; with no rows: \"No records to print\"");
        if (todayOrders == 0) return r.set("No orders today (KD-02) — there is nothing to print", "MANUAL");
        k.armPrintCapture();
        k.clickNg("fnPrintListOfOrders();", 15000);
        Map<String, Object> c = k.captured();
        String txt = s(c.get("text"));
        boolean hasRow = firstRow.isEmpty() || txt.contains(s(firstRow.get("MRN")));
        k.filterText("MRN", "0000000000");
        int a0 = k.alerts().size();
        k.armPrintCapture();
        k.clickNg("fnPrintListOfOrders();", 15000);
        List<String> a = since(a0);
        k.filterText("MRN", "");
        boolean warn = a.stream().anyMatch(x -> x.toLowerCase().contains("no records"));
        return r.set("Printed " + c.get("htmlLength") + " chars" + (firstRow.isEmpty() ? "" : ", first MRN present: " + hasRow) + "; empty list → " + (a.isEmpty() ? "no message" : a),
                n(c.get("htmlLength")) > 0 && hasRow && warn);
    }

    private R printChecklist() {
        R r = new R("Click Print Inpatient Serving Checklist", "A readable checklist: today's date, the patients, one column group per meal type");
        k.armPrintCapture();
        k.clickNg("fnPrintInpatientServingChecklist();", 15000);
        Map<String, Object> c = k.captured();
        String txt = s(c.get("text"));
        int cols = n(c.get("tableCols"));
        boolean date = txt.contains(today.format(DMY)) || txt.contains(todayKl.format(DMY));
        boolean pat = firstRow.isEmpty() || txt.contains(s(firstRow.get("MRN")));
        if (cols > CHECKLIST_MAX_HEADER_CELLS) defect("KD-14", "High", "The Inpatient Serving Checklist header has " + cols + " cells (one group per repeated meal type), so the text wraps letter by letter and cannot be read");
        return r.set("Printed " + c.get("htmlLength") + " chars, " + cols + " header cell(s), date " + today.format(DMY) + " shown: " + date + ", first patient shown: " + pat,
                n(c.get("htmlLength")) > 0 && date && pat && cols <= CHECKLIST_MAX_HEADER_CELLS);
    }

    private R printMealLabel() {
        R r = new R("Click Print Meal Label in the row of MRN " + slotMrn, "A meal label is printed with the patient's name and MRN");
        if (!orderSaved) return r.set("Not run — no order was saved (KD-23)", "BLOCKED");
        k.armPrintCapture();
        int a0 = k.alerts().size();
        String m = k.clickMealLabel(slotMrn);
        if (m.isEmpty()) return r.set("No Print Meal Label button in the row of " + slotMrn + " after the order was saved", false);
        Map<String, Object> c = k.captured();
        List<String> a = since(a0);
        String txt = s(c.get("text"));
        boolean ok = n(c.get("htmlLength")) > 0 && a.stream().noneMatch(x -> x.toLowerCase().contains("pop-up"));
        return r.set("Meal " + m + ": label " + c.get("htmlLength") + " chars — " + trim(txt, 160) + (a.isEmpty() ? "" : "; alerts " + a), ok);
    }

    // =================================================================================================================
    // B. New Order
    // =================================================================================================================

    private R newOrderEmpty() {
        R r = new R("Click New Order; Save with nothing filled; click the MRN search with MRN empty", "The New Order popup opens; \"Please select Meal Type\"; \"Please Enter MRN No\"");
        int p0 = k.alerts().size();
        if (!k.openNewOrder()) return r.set("New Order popup did not open — " + k.lastPopupNote + "; alerts " + since(p0), false);
        int a0 = k.alerts().size();
        int w0 = k.writeCount();
        k.clickPopup("fnSaveNewOrder()");
        List<String> a1 = since(a0);
        List<String> w = k.writesSince(w0, 1200);
        if (!w.isEmpty()) defect("KD-16", "High", "Save on an EMPTY New Order form sent a save call to the server: " + w);
        a0 = k.alerts().size();
        k.clickPopup("fnSearchOrderPatient()");
        List<String> a2 = since(a0);
        boolean ok = a1.stream().anyMatch(x -> x.toLowerCase().contains("meal type")) && a2.stream().anyMatch(x -> x.toLowerCase().contains("mrn")) && w.isEmpty();
        return r.set("Save → " + (a1.isEmpty() ? "no message" : a1) + (w.isEmpty() ? "" : "; WRITES " + w) + "; MRN search → " + (a2.isEmpty() ? "no message" : a2) + "; meal types offered " + head(k.mealTypes(), 12), ok);
    }

    private R newOrderPatient() {
        R r = new R("Type MRN " + mrn + " and click the MRN search", "The admitted patient is loaded with the Diet Sheet (diet type)");
        if (!k.popupOpen() && !k.openNewOrder()) return r.set("New Order popup did not open", false);
        k.popupMrn(mrn);
        int a0 = k.alerts().size();
        k.clickPopup("fnSearchOrderPatient()");
        page.waitForTimeout(1500);
        Map<String, Object> p = k.popupState();
        List<String> a = since(a0);
        String note = "";
        String fallback = s(firstRow.get("MRN"));
        if (n(p.get("admissionId")) <= 0 && !fallback.isEmpty() && !fallback.equals(mrn)) {
            // the default patient is not admitted any more: use a patient from today's list instead of failing for data reasons
            note = "MRN " + mrn + " is not admitted (alerts " + a + "); retried with " + fallback + " from today's list. ";
            mrn = fallback;
            k.popupMrn(mrn);
            a0 = k.alerts().size();
            k.clickPopup("fnSearchOrderPatient()");
            page.waitForTimeout(1500);
            p = k.popupState();
            a = since(a0);
        }
        boolean ok = n(p.get("admissionId")) > 0 && !s(p.get("patient")).isEmpty();
        return r.set(note + "Admission " + p.get("admissionId") + ", " + trim(s(p.get("patient")), 80) + ", diet " + p.get("dietType") + ", NBM " + p.get("nbm") + (a.isEmpty() ? "" : "; alerts " + a), ok);
    }

    private R newOrderMenu() {
        // The meal type is -Dkod.meal when given, otherwise Breakfast first and then the other meal types: a Day Specific Menu usually exists for only some meals
        // (confirmed live on a Thursday with a Lunch menu only: Breakfast and Dinner list nothing, Lunch lists its item), so the first meal that HAS a menu is used.
        // The menu list does not depend on the patient.
        R r = new R("Pick a Meal Type (" + meal + " first" + (System.getProperty("kod.meal") == null ? ", then the others until one has a menu" : "") + ")",
                "The menu items of a meal type for today are listed");
        if (!k.popupOpen()) return r.set("New Order popup is not open (KD-16)", "MANUAL");
        List<String> order = new ArrayList<>();
        order.add(meal);
        if (System.getProperty("kod.meal") == null) for (String m : k.mealTypes()) if (!order.contains(m)) order.add(m);
        List<String> tried = new ArrayList<>();
        String usedMeal = meal;
        items = new ArrayList<>();
        Map<String, Object> s = new LinkedHashMap<>();
        for (String m : order) {
            String p = k.pickMealType(m);
            if (!p.isEmpty()) { tried.add(m + ": could not pick (" + p + ")"); continue; }
            page.waitForTimeout(1500);
            s = k.popupState();
            @SuppressWarnings("unchecked") List<String> it = (List<String>) s.get("items");
            items = it == null ? new ArrayList<>() : it;
            tried.add(m + "=" + items.size());
            usedMeal = m;
            if (!items.isEmpty()) break;
        }
        return r.set(usedMeal + ": " + items.size() + " item(s): " + head(items, 8) + "; Meal For " + s.get("mealFor") + "; tried " + tried,
                items.isEmpty() ? "MANUAL" : "PASS");
    }

    private R newOrderNoItem() {
        R r = new R("Click Save with no menu item ticked", "\"Please select at least one menu item\"; nothing is saved");
        if (!k.popupOpen()) return r.set("New Order popup is not open (KD-16)", "MANUAL");
        int a0 = k.alerts().size();
        int w0 = k.writeCount();
        k.clickPopup("fnSaveNewOrder()");
        List<String> a = since(a0);
        List<String> w = k.writesSince(w0, 1200);
        if (!w.isEmpty()) defect("KD-19", "High", "Save with no menu item ticked sent a save call to the server: " + w);
        boolean ok = a.stream().anyMatch(x -> x.toLowerCase().contains("menu item")) && k.popupOpen() && w.isEmpty();
        return r.set("Save → " + (a.isEmpty() ? "no message" : a) + (w.isEmpty() ? "; nothing written" : "; WRITES " + w), ok);
    }

    private R newOrderCompanion() {
        R r = new R("Meal For = Companion; then back to Patient", "Companion hides the patient's allergy / diabetic alerts and loads the full menu of the day; Patient brings the alerts back");
        if (!k.popupOpen()) return r.set("New Order popup is not open (KD-16)", "MANUAL");
        k.mealFor("Companion");
        Map<String, Object> c = k.orderFlags();
        boolean alertsHidden = !Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('#OrderPopupModal .kod-no-note-allergy')].some(e=>e.offsetParent)"));
        k.mealFor("Patient");
        Map<String, Object> p = k.orderFlags();
        return r.set("Companion: meal for " + c.get("mealFor") + ", " + c.get("menu") + " menu item(s), allergy note hidden " + alertsHidden
                + "; Patient: meal for " + p.get("mealFor") + ", " + p.get("menu") + " item(s)", "Companion".equals(c.get("mealFor")) && alertsHidden && "Patient".equals(p.get("mealFor")));
    }

    private R mealPrintNoOrders() {
        R r = new R("Click the print icon of a meal-type column that has no order taken", "\"No <meal> orders available to print\"; no print dialog");
        String empty = "";
        if (k.mealTypeMap().isEmpty()) return r.set("The meal types of the order table could not be read — nothing to check", "MANUAL");
        for (Map.Entry<String, String> e : k.mealTypeMap().entrySet()) {
            boolean taken = false;
            for (Map<String, Object> c : k.cells()) if (e.getKey().equals(s(c.get("mealTypeId"))) && !"red".equalsIgnoreCase(s(c.get("colour"))) && !"grey".equalsIgnoreCase(s(c.get("colour")))) taken = true;
            if (!taken) { empty = e.getValue(); break; }
        }
        if (empty.isEmpty()) return r.set("Every meal type has an order taken today", "MANUAL");
        final String meal0 = empty;
        int a0 = k.alerts().size();
        k.clickMealHeaderPrint(meal0);
        List<String> a = since(a0);
        boolean modal = k.mealPrintModalOpen();
        k.closeMealPrintModal();
        return r.set(meal0 + " → " + (a.isEmpty() ? "no message" : a) + (modal ? "; the print options OPENED" : ""),
                a.stream().anyMatch(x -> x.toLowerCase().contains("no " + meal0.toLowerCase())) && !modal);
    }

    private R findOrderSlot() {
        R r = new R("Look for a patient whose meal is still pending (Take Order) and whose Diet Sheet has today's Day Specific Menu for that meal",
                "A patient / meal type with at least one menu item to order");
        // weekday of the date the screen orders for (its order date); Kuala Lumpur's date when the screen shows none
        LocalDate orderDay = todayKl;
        try { orderDay = LocalDate.parse(String.valueOf(k.listState().get("orderdate"))); } catch (Exception ignore) { }
        String day = orderDay.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH);
        List<String> tried = new ArrayList<>();
        Map<String, Integer> companionMenu = new LinkedHashMap<>();
        for (Map<String, Object> c : k.cells()) {
            if (!"red".equalsIgnoreCase(s(c.get("colour")))) continue;
            int items = k.menuCount(c.get("adviceId"), c.get("mealTypeId"));
            tried.add(s(c.get("mrn")) + " " + s(c.get("meal")) + "=" + items);
            if (items > 0) {
                slotMrn = s(c.get("mrn")); slotMeal = s(c.get("meal")); slotPatient = s(c.get("patient"));
                slotMealId = c.get("mealTypeId"); slotAdvice = c.get("adviceId");
                return r.set("MRN " + slotMrn + " (" + trim(slotPatient, 40) + "), " + slotMeal + ": " + items + " menu item(s) on " + day, true);
            }
            if (tried.size() >= 48) break;
        }
        for (Map.Entry<String, String> e : k.mealTypeMap().entrySet()) companionMenu.put(e.getValue(), k.menuCount(0, e.getKey()));
        noMenuReason = "no Day Specific Menu for " + day + " (patients' diet menus all empty; full menu per meal type " + companionMenu + ")";
        return r.set(tried.size() + " pending patient/meal(s) checked: " + head(tried, 8) + " — " + noMenuReason
                + ". The order / preparation / cancel saves cannot run today (add a " + day + " menu in Day Specific Menu, or run on a day that has one)", "BLOCKED");
    }

    private R takeOrder() {
        R r = new R("Click the pending " + (slotMeal.isEmpty() ? "meal" : slotMeal) + " icon of MRN " + (slotMrn.isEmpty() ? "?" : slotMrn)
                + "; tick the first menu item; Special Instructions \"" + special + "\"; Save",
                "\"Order saved successfully\"; the meal icon changes from Take Order to taken");
        if (slotMrn.isEmpty()) return r.set("Not run — " + noMenuReason, "BLOCKED");
        if (!k.clickCell(slotMrn, slotMealId)) return r.set("The order popup did not open from the meal icon", false);
        Map<String, Object> f0 = k.orderFlags();
        Map<String, Object> ps = k.popupState();
        @SuppressWarnings("unchecked") List<String> menu = (List<String>) ps.get("items");
        if (menu == null || menu.isEmpty()) { k.closePopup(); return r.set("The popup shows no menu item (the menu call said there were some)", false); }
        orderedItem = menu.get(0);
        if (!k.tickItem(0)) { k.closePopup(); return r.set("Could not tick " + orderedItem, false); }
        k.specialInstructions(special);
        int w0 = k.writeCount();
        int a0 = k.alerts().size();
        k.clickPopup("fnSaveNewOrder()");
        List<String> w = k.writesSince(w0, 20000);
        List<String> a = since(a0);
        orderSaved = a.stream().anyMatch(x -> x.toLowerCase().contains("order saved successfully"));
        k.closePopup();
        k.refresh();
        Map<String, Object> c = k.cell(slotMrn, slotMealId);
        String title = c == null ? "(row gone)" : s(c.get("title")) + " / " + s(c.get("colour"));
        boolean taken = c != null && !"red".equalsIgnoreCase(s(c.get("colour")));
        return r.set("Meal for " + f0.get("mealFor") + "; item " + orderedItem + " → " + (a.isEmpty() ? "no message" : a) + "; writes " + w + "; icon now " + title,
                orderSaved && taken && !w.isEmpty());
    }

    private R mealPrintOptions() {
        R r = new R("Click the print icon of the " + slotMeal + " column; Print Meal Label + Print Special Instructions; Print",
                "The options show the ordered count; the labels and the special instructions are printed");
        if (!orderSaved) return r.set("Not run — no order was saved (KD-23)", "BLOCKED");
        k.armPrintCapture();
        int a0 = k.alerts().size();
        k.clickMealHeaderPrint(slotMeal);
        if (!k.mealPrintModalOpen()) return r.set("The print options did not open; " + since(a0), false);
        String info = k.runMealPrint(true, true);
        Map<String, Object> c = k.captured();
        List<String> a = since(a0);
        k.closeMealPrintModal();
        String txt = s(c.get("text"));
        boolean ok = n(c.get("htmlLength")) > 0 && txt.contains(slotMrn) && txt.toLowerCase().contains(special.toLowerCase().split(",")[0]);
        return r.set("\"" + info + "\"; printed " + c.get("htmlLength") + " chars, MRN shown " + txt.contains(slotMrn) + ", special instructions shown "
                + txt.toLowerCase().contains(special.toLowerCase().split(",")[0]) + (a.isEmpty() ? "" : "; alerts " + a), ok);
    }

    private R prepSaveEmpty() {
        R r = new R("Pick a meal type whose queue is empty today; click Save", "\"No items to save\"; nothing is saved");
        String empty = "";
        for (String m : k.prepMealTypes()) { k.pickPrepMeal(m); if (k.prepRows().isEmpty()) { empty = m; break; } }
        if (empty.isEmpty()) return r.set("Every meal type has items in the queue today", "MANUAL");
        int w0 = k.writeCount();
        int a0 = k.alerts().size();
        k.clickNg("fnSaveAllPreparationDetails()", 15000);
        List<String> a = since(a0);
        List<String> w = k.writesSince(w0, 1500);
        return r.set(empty + " → " + (a.isEmpty() ? "no message" : a) + "; writes " + (w.isEmpty() ? "none" : w),
                a.stream().anyMatch(x -> x.toLowerCase().contains("no items to save")) && w.isEmpty());
    }

    private R prepSave() {
        R r = new R("Preparation, meal type " + slotMeal + ": the ordered item " + orderedItem + " — Stand By Portion 1, Tasted, Completed, Cooking 75 °C, Holding 63 °C; Save",
                "\"Preparation details saved successfully\" after the save calls succeed; the row is locked");
        if (!orderSaved) return r.set("Not run — no order was saved (KD-23)", "BLOCKED");
        k.pickPrepMeal(slotMeal);
        k.clickNg("fnLoadPreparationList()", 30000);
        Map<String, Object> row = null;
        for (Map<String, Object> x : k.prepRows()) if (s(x.get("item")).equalsIgnoreCase(orderedItem) && !Boolean.TRUE.equals(x.get("past"))) row = x;
        if (row == null) return r.set("The ordered item " + orderedItem + " is not in today's " + slotMeal + " queue (" + k.prepRows().size() + " row(s))", false);
        if (Boolean.TRUE.equals(row.get("saved"))) return r.set("The row is already saved / locked", "MANUAL");
        if (!k.fillPrepRow(orderedItem, "1", "75", "63")) return r.set("The row's fields could not be filled", false);
        int w0 = k.writeCount();
        int a0 = k.alerts().size();
        k.clickNg("fnSaveAllPreparationDetails()", 20000);
        List<String> a = since(a0);
        List<String> w = k.writesSince(w0, 20000);
        boolean msg = a.stream().anyMatch(x -> x.toLowerCase().contains("saved successfully"));
        boolean writesOk = !w.isEmpty() && w.stream().allMatch(x -> x.contains("HTTP 200") && !x.matches(".*ResultStatus (0|-\\d+)$"));
        if (msg && !writesOk) defect("KD-28", "Medium", "Preparation Save shows \"Preparation details saved successfully\" although the save " + (w.isEmpty() ? "was not sent" : "failed: " + w)
                + " (the message is shown before the save calls return)");
        k.clickNg("fnLoadPreparationList()", 30000);
        boolean locked = false;
        for (Map<String, Object> x : k.prepRows()) if (s(x.get("item")).equalsIgnoreCase(orderedItem) && Boolean.TRUE.equals(x.get("completed"))) locked = true;
        return r.set((a.isEmpty() ? "no message" : a) + "; writes " + w + "; after Refresh the row is " + (locked ? "saved (Completed)" : "NOT saved"), msg && writesOk && locked);
    }

    private R cancelTakenOrder() {
        R r = new R("List of Orders: click the taken " + slotMeal + " icon of MRN " + slotMrn + "; Cancel Order",
                "\"Order cancelled successfully\"; the meal icon shows the order as cancelled");
        if (!orderSaved) return r.set("Not run — no order was saved (KD-23)", "BLOCKED");
        k.tab("ListOfOrders");
        k.refresh();
        if (!k.clickCell(slotMrn, slotMealId)) return r.set("The saved order did not open from its meal icon", false);
        Map<String, Object> f = k.orderFlags();
        if (!Boolean.TRUE.equals(f.get("cancelShown"))) { k.closePopup(); return r.set("The popup shows no Cancel Order (saved " + f.get("saved") + ", past " + f.get("past") + ")", false); }
        int w0 = k.writeCount();
        int a0 = k.alerts().size();
        k.cancelOrder();
        List<String> w = k.writesSince(w0, 20000);
        List<String> a = since(a0);
        k.closePopup();
        k.refresh();
        Map<String, Object> c = k.cell(slotMrn, slotMealId);
        String title = c == null ? "(row gone)" : s(c.get("title")) + " / " + s(c.get("colour"));
        boolean ok = a.stream().anyMatch(x -> x.toLowerCase().contains("cancelled successfully")) && !w.isEmpty();
        if (ok) orderCancelled = true;
        return r.set("Opened: saved " + f.get("saved") + ", " + f.get("selected") + " item(s), special \"" + trim(s(f.get("special")), 40) + "\"; Cancel → "
                + (a.isEmpty() ? "no message" : a) + "; writes " + w + "; icon now " + title, ok);
    }

    private R newOrderClose() {
        R r = new R("Close the New Order popup (×)", "The popup closes and the List of Orders is shown");
        k.closePopup();
        boolean closed = !k.popupOpen();
        k.refresh();
        return r.set("Closed: " + closed + "; " + k.listState().get("list") + " order(s) listed", closed);
    }

    // =================================================================================================================
    // C. Preparation
    // =================================================================================================================

    private R prepQueue() {
        R r = new R("Open the Preparation tab; pick each meal type", "The item preparation queue loads for each meal type");
        k.tab("Preparation");
        Map<String, Object> s0 = k.prepState();
        List<String> metas = k.prepMealTypes();
        List<String> res = new ArrayList<>();
        int withItems = 0;
        for (String m : metas) {   // every meal type, not just the first few
            String p = k.pickPrepMeal(m);
            Map<String, Object> s = k.prepState();
            res.add(m + "=" + (p.isEmpty() ? s.get("rows") : "pick failed"));
            if (n(s.get("rows")) > 0) withItems++;
        }
        boolean ok = !metas.isEmpty() && String.valueOf(s0.get("headers")).contains("Item Name");
        return r.set("Default meal " + s0.get("meal") + "; columns " + head((List<?>) s0.get("headers"), 6) + "; queue rows: " + String.join(", ", res),
                ok ? (withItems > 0 ? "PASS" : "MANUAL") : "FAIL");
    }

    private R prepPrintQueue() {
        R r = new R("Click Print Item Preparation Queue", "The preparation queue is printed");
        k.armPrintCapture();
        int a0 = k.alerts().size();
        k.clickNg("fnPrintPreparationQueue()", 15000);
        Map<String, Object> c = k.captured();
        List<String> a = since(a0);
        return r.set("Printed " + c.get("htmlLength") + " chars" + (a.isEmpty() ? "" : "; alerts " + a), n(c.get("htmlLength")) > 0 || !a.isEmpty());
    }

    private R prepReports() {
        R r = new R("Click Print Taste Report and Print Order List", "Each opens its report (PDF) for the selected date and meal type");
        List<String> res = new ArrayList<>();
        boolean ok = true;
        for (String[] b : new String[][]{{"Taste Report", "fnPrintTasteReport()"}, {"Order List", "fnPrintOrderList()"}}) {
            k.armPrintCapture();
            int a0 = k.alerts().size();
            k.clickNg(b[1], 15000);
            Map<String, Object> c = k.captured();
            List<String> a = since(a0);
            @SuppressWarnings("unchecked") List<String> urls = (List<String>) c.get("urls");
            String url = urls == null || urls.isEmpty() ? "" : urls.get(0);
            if (url.startsWith("/") || url.startsWith("http")) {
                Map<String, Object> f = k.fetchReport(url);
                boolean good = n(f.get("status")) == 200 && n(f.get("size")) > 1000;
                ok &= good;
                res.add(b[0] + " → " + url.replaceAll("\\?.*", "") + " HTTP " + f.get("status") + " " + f.get("type") + " " + f.get("size") + " bytes");
            } else if (n(c.get("htmlLength")) > 0) {
                res.add(b[0] + " → printed HTML " + c.get("htmlLength") + " chars");
            } else {
                res.add(b[0] + " → " + (a.isEmpty() ? "nothing opened" : a));
                if (a.isEmpty()) ok = false;
            }
        }
        k.disarmPrintCapture();
        return r.set(String.join("; ", res), ok);
    }

    // =================================================================================================================
    // helpers
    // =================================================================================================================

    private R consoleCheck() {
        R r = new R("Console errors, page errors and failed API calls collected during the run", "None");
        // Only errors raised while the Kitchen Order Dispatch screen itself is open decide the verdict. Errors from the login / dashboard
        // pages the run passes through (for example a 404 for a static file on #/PatientDashboard) are reported but are not a Kitchen defect.
        List<String> kitchenErrors = new ArrayList<>(), otherErrors = new ArrayList<>();
        for (String e : consoleErrors) (e.contains("KitchenOrderDispatch") ? kitchenErrors : otherErrors).add(e);
        return r.set("Console (Kitchen screen): " + (kitchenErrors.isEmpty() ? "none" : kitchenErrors.size() + " — " + head(kitchenErrors, 4))
                + (otherErrors.isEmpty() ? "" : "; other pages (not counted): " + otherErrors.size() + " — " + head(otherErrors, 4))
                + "; API failures: " + (apiFailures.isEmpty() ? "none" : apiFailures.size() + " — " + head(apiFailures, 4)), kitchenErrors.isEmpty() && apiFailures.isEmpty());
    }

    // The report shows plain step names (like the other screens' reports); the "#" column gives the order. The KD-nn ids stay in the code
    // only and are turned into the step title wherever they would show in the report.
    private final Map<String, String> titles = new LinkedHashMap<>();
    private static final Pattern ID_RE = Pattern.compile("\\bKD-\\d\\d[a-z]?\\b");

    private static String plainName(String s) { return s == null ? "" : s.replaceFirst("^KD-\\d\\d[a-z]?\\s+", ""); }

    private String plain(String s) {
        if (s == null) return "";
        java.util.regex.Matcher m = ID_RE.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String t = titles.get(m.group());
            m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(t == null ? "an earlier step" : "\"" + t + "\""));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** A readable one-line text of an exception: Playwright errors are multi-line ("Error {", message=..., stack=...). */
    private static String errText(Throwable e) {
        StringBuilder sb = new StringBuilder(e.getClass().getSimpleName());
        int n = 0;
        for (String l : String.valueOf(e.getMessage()).split("\\R")) {
            String t = l.trim();
            if (t.isEmpty() || t.startsWith("stack=") || t.startsWith("at ") || t.equals("Error {") || t.equals("}")) continue;
            sb.append(n++ == 0 ? ": " : " | ").append(t);
            if (n >= 5) break;
        }
        return sb.length() > 500 ? sb.substring(0, 500) : sb.toString();
    }

    private void tc(String name, Body b) {
        System.out.println("[KitchenOrderDispatch] --- " + name + " ---");
        titles.put(name.split(" ", 2)[0], plainName(name));
        long t0 = System.currentTimeMillis();
        R r;
        try { r = b.run(); }
        catch (Throwable e) { r = new R("Run " + name, "Case completes").set("ERROR: " + errText(e), false); }
        step(page, plainName(name), plain(r.desc), plain(r.expected), plain(r.actual) + " [execution time " + secs(System.currentTimeMillis() - t0) + "]", r.status);
    }

    private List<String> since(int n0) {
        page.waitForTimeout(500);
        List<String> a = k.alerts();
        List<String> out = new ArrayList<>();
        for (int i = Math.min(n0, a.size()); i < a.size(); i++) out.add(a.get(i).replaceFirst("^\\w*:\\s*", ""));
        return new ArrayList<>(new LinkedHashSet<>(out));
    }

    private void attachMonitors() {
        page.onConsoleMessage(c -> { if ("error".equals(c.type()) && !String.valueOf(c.location()).contains("favicon.ico")) consoleErrors.add(route() + " " + trim(c.text(), 200)); });
        page.onPageError(e -> consoleErrors.add(route() + " page error: " + trim(String.valueOf(e), 200)));
        page.onResponse(resp -> {
            if (!API.matcher(resp.url()).find()) return;
            Request q = resp.request();
            if (resp.status() >= 400) apiFailures.add(route() + " " + q.method() + " " + resp.url().replaceAll("^https?://[^/]+", "").replaceAll("[?#].*$", "") + " → HTTP " + resp.status());
        });
    }

    private void defect(String id, String severity, String text) { String d = "[" + severity + "] " + titles.getOrDefault(id, id) + " — " + plain(text); if (!defects.contains(d)) defects.add(d); }
    @SuppressWarnings("unused")
    private void observation(String id, String text) { String d = titles.getOrDefault(id, id) + " — " + plain(text); if (!observations.contains(d)) observations.add(d); }

    private void writeSummary() {
        addSummary("Application URL", BASE + "/" + com.kpj.pages.AncillaryServices_page.KitchenMenu_page.KitchenOrderDispatch.ROUTE);
        addSummary("Run date", today.toString());
        addSummary("Today's orders", String.valueOf(todayOrders));
        addSummary("New Order popup checks", "patient " + mrn + " / " + meal);
        addSummary("Full-workflow order", !doSave ? "saves are OFF (-Dkod.save=false was given); by default one order is placed and cancelled, -Dkod.prep=true also saves the preparation"
                : slotMrn.isEmpty() ? "BLOCKED: " + noMenuReason
                : "MRN " + slotMrn + " " + slotMeal + ", item " + orderedItem
                        + (orderSaved ? " (saved" + (doPrep ? ", prepared" : "") + (orderCancelled ? ", then cancelled)" : ", NOT cancelled - cancel it by hand)") : " (NOT saved)"));
        addSummary("Data saved", k == null || k.writeLog.isEmpty() ? "none" : String.join(" ; ", k.writeLog));
        addSummary("Application defects found", defects.isEmpty() ? "None" : String.valueOf(defects.size()));
        int i = 1;
        for (String d : defects) addSummary("Defect " + (i++), d);
        i = 1;
        for (String o : observations) addSummary("Observation " + (i++), o);
        addSummary("Console errors", consoleErrors.isEmpty() ? "None" : consoleErrors.size() + " — " + head(consoleErrors, 4));
        addSummary("API failures", apiFailures.isEmpty() ? "None" : apiFailures.size() + " — " + head(apiFailures, 4));
    }

    private String route() {
        try { String u = page.url(); int i = u.indexOf('#'); return "[" + (i >= 0 ? u.substring(i) : u.replaceAll("^https?://[^/]+", "")) + "]"; } catch (Exception e) { return "[?]"; }
    }

    private static int n(Object o) { try { return o instanceof Number ? ((Number) o).intValue() : Integer.parseInt(String.valueOf(o).trim()); } catch (Exception e) { return -1; } }
    private static String secs(long ms) { return ms < 0 ? "—" : String.format(Locale.ROOT, "%.1f s", ms / 1000.0); }
    private static String s(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
    private static String trim(String s, int n) { s = s == null ? "" : s.replaceAll("\\s+", " "); return s.length() > n ? s.substring(0, n) + "…" : s; }
    private static String head(Collection<?> l, int n) {
        if (l == null) return "";
        List<String> x = new ArrayList<>(); for (Object o : l) x.add(String.valueOf(o));
        return x.size() <= n ? String.join("; ", x) : String.join("; ", x.subList(0, n)) + "; … (+" + (x.size() - n) + " more)";
    }
}
