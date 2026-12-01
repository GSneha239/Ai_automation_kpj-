package com.kpj.tests.AncillaryServices_page.MRD_page;

import com.kpj.pages.Inventory_page.InventoryScreen;
import com.kpj.tests.Inventory_page.InventoryReadOnlyCases;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.kpj.pages.AncillaryServices_page.MRD_page.PatientMerge.*;

// The page object is also named PatientMerge — its nested types are imported statically, the class itself is referenced by its fully-qualified name.

/**
 * Ancillary Services &gt; MRD &gt; <b>Patient Merge</b> ({@code #/PatientMerge}) — READ-ONLY functional checks of the lookups and the merge validations, with
 * automated confirmation of the issues seen during the live inspection (01/12/2026).
 *
 * <p>Built on the framework's read-only plumbing ({@link InventoryReadOnlyCases}): one login, every check a JUnit dynamic test with its own report row, the
 * context-wide guard that ABORTS any write API (including {@code /api/PatientMerge/IUD}) before it reaches the server, API / console monitoring and a PNG per
 * FAIL / BLOCKED / SKIPPED check. Report rows follow execution order; the template report shows PASS / FAIL / BLOCKED / SKIPPED counts.</p>
 *
 * <p><b>Never merged.</b> Merge is clicked only while the keep patient is not loaded or the Patient List is empty, where the screen's own first checks stop
 * before any request. A found patient makes the screen send its unsettled-bill check to {@code /api/PatientMerge/IUD}; the guard aborts it (the screen then
 * shows "Error!"), so no duplicate can be added to the Patient List: the Reason / Remark / duplicate-patient / unsettled-bill validations behind it are
 * BLOCKED, with the aborted request as evidence. No Reset control exists (Cancel is the reset): that scenario is SKIPPED.</p>
 *
 * <p>Test data (verified on devhis 01/12/2026): {@code -Dpm.mrnKeep=1100338591}, {@code -Dpm.mrnDuplicate=1000338059}; a lookup that finds nothing makes
 * the dependent checks BLOCKED (test data not available). MRNs and patient details are masked in the report and blurred on screen. Other options:
 * {@code -Dpm.viewport=1366x768}, {@code -Dpm.maxLoadMs=10000}, {@code -Dpm.timeoutMs=60000}.</p>
 *
 * <p>Report {@code test-output/reports/MRD_PatientMerge.html}. Run: {@code run-mrd-patientmerge.bat}, or
 * {@code mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.MRD_page.PatientMerge" -Ddevhis.postrun=off}.</p>
 */
public class PatientMerge extends InventoryReadOnlyCases {

    private static final String LOADS = "Patient Merge page loads";
    private static final String LOAD_TIME = "Page loading time";
    private static final String FIELDS = "Page title, fields and dropdowns";
    private static final String REASONS = "Reason dropdown options";
    private static final String EMPTY_MRN = "Empty MRN validation";
    private static final String INVALID_MRN = "Search using an invalid MRN";
    private static final String LEFT_SEARCH = "Left-side (keep) patient search with a valid MRN";
    private static final String DETAILS = "Patient details displayed after selection";
    private static final String RIGHT_SEARCH = "Right-side (duplicate) patient search with a valid MRN";
    private static final String DIFFERENT = "Different MRNs on both sides";
    private static final String SAME = "Same MRN on both sides";
    private static final String MISSING_PATIENT = "Missing patient details validation on Merge";
    private static final String DUPLICATE_ADD = "Duplicate patient added to the Patient List";
    private static final String REASON_REQUIRED = "Mandatory Reason validation";
    private static final String REMARK_REQUIRED = "Mandatory Remark validation";
    private static final String REASON_FILLS = "Reason fills Remark";
    private static final String CANCEL = "Cancel clears the form";
    private static final String RESET = "Reset functionality";
    private static final String UNSETTLED = "Unsettled-bill validation";

    private static final List<String> LABELS = List.of("Patient Data Merge", "MRN", "Mobile No", "Address", "Patient List", "Reason *", "Remark *");
    private static final Pattern TEST_LEFTOVER = Pattern.compile("^.+\\s(MV[A-Z0-9]{5,}|\\d{3,})$");
    private static final String UNKNOWN_MRN = "9999999999";
    private static final String SKIP = "SKIPPED - ";

    private final String mrnKeep = System.getProperty("pm.mrnKeep", "1100338591");
    private final String mrnDup = System.getProperty("pm.mrnDuplicate", "1000338059");
    private final String viewport = System.getProperty("pm.viewport", "1366x768");
    private final long maxLoadMs = Long.getLong("pm.maxLoadMs", 10000L);
    private final int timeout = Integer.getInteger("pm.timeoutMs", 60000);

    public PatientMerge() {
        super("MRD_PatientMerge", "Ancillary Services - MRD - Patient Merge", "Ancillary Services > MRD > Patient Merge (#/PatientMerge)", "PatientMerge");
        useTemplateReport("Ancillary Services > MRD > Patient Merge - read-only lookup and validation checks (nothing is merged)");
        addKnownDefect("No warning when the same patient is on both sides",
                "The same MRN loads as the patient to keep and as the duplicate with no warning; the screen's Add and Merge code has no same-patient check.",
                SAME, () -> statusOf(SAME));
        addKnownDefect("Unsettled-bill check uses the merge write endpoint",
                "Every successful MRN lookup sends POST /api/PatientMerge/IUD {ExecFlag:\"CheckUnsettledBill\"} - the endpoint that also performs the merge."
                        + " A read check on the write endpoint cannot be verified read-only and is blocked by write protection.",
                UNSETTLED, () -> statusOf(UNSETTLED));
        addKnownDefect("Reason list polluted with test entries",
                "20 of 28 reasons are numbered test entries with cut-off names, e.g. \"Duplicate Registratio 11115128\", \"NRIC Entered Incorrec 13113604\".",
                REASONS, () -> statusOf(REASONS));
    }

    public static void main(String[] args) {
        PatientMerge t = new PatientMerge();
        try { t.run(); } finally { t.stop(); }
    }

    private com.kpj.pages.AncillaryServices_page.MRD_page.PatientMerge pm;

    @Override protected InventoryScreen screen() { return pm; }
    @Override protected String idPrefix() { return "Patient Merge"; }
    @Override protected boolean reportInExecutionOrder() { return true; }

    /** After the framework's ordering, rows whose result starts with {@value #SKIP} are shown as SKIPPED (the base only knows PASS / FAIL / BLOCKED). */
    @Override
    protected List<String[]> reportStepOrder(List<String[]> recorded) {
        List<String[]> rows = super.reportStepOrder(recorded);
        for (String[] r : rows) if (r.length > 5 && r[4] != null && r[4].contains(SKIP)) r[5] = "SKIPPED";
        return rows;
    }

    private Load load;
    private Lookup keep, dup;

    @Override
    protected void runCases() {
        long t0 = System.currentTimeMillis();
        int w0 = blockedWrites.size(), a0 = api.size();
        pm = new com.kpj.pages.AncillaryServices_page.MRD_page.PatientMerge(page);
        addSummary("Viewport", applyViewport());
        addSummary("Browser", browserInfo());
        addSummary("Test data", "keep MRN " + mask(mrnKeep) + ", duplicate MRN " + mask(mrnDup) + " (-Dpm.mrnKeep / -Dpm.mrnDuplicate)");
        addSummary("Read-only scope", "Nothing is merged. Merge is clicked only while the keep patient is not loaded or the Patient List is empty (the screen stops"
                + " before any request). Write APIs, including the unsettled-bill check on /api/PatientMerge/IUD, are aborted by the guard.");
        addSummary("Personal data", "MRNs and patient details are masked in this report and blurred on screen before screenshots.");
        try {
            cases();
        } finally {
            if (pm != null && load != null && load.ok()) { try { pm.clickCancel(); } catch (Exception ignore) { } }
            List<String> writes = writesSince(w0);
            addSummary("Write requests aborted by the guard", writes.isEmpty() ? "none" : writes.size() + " - " + writes.stream().map(PatientMerge::mask).distinct()
                    .collect(Collectors.joining(" ; ")) + " (the screen's unsettled-bill check after each successful lookup / Add; no merge request was sent)");
            List<String> failed = failedApisSince(a0);
            addSummary("API errors during the run", failed.isEmpty() ? "none (HTTP errors)" : String.join(" ; ", failed));
            addSummary("Result counts", "Passed " + count("PASS") + ", Failed " + count("FAIL") + ", Blocked " + count("BLOCKED") + ", Skipped " + count("SKIPPED"));
            addSummary("Duration", String.format(Locale.ROOT, "%.1f s (from opening the screen to the last check)", (System.currentTimeMillis() - t0) / 1000.0));
        }
    }

    private void cases() {
        tc(LOADS, "Verify the Patient Merge page loads successfully",
                "1. Open Ancillary Services in the sidebar. 2. Open MRD. 3. Click Patient Merge. 4. Wait until Merge is shown and the Reason list is loaded.",
                "The screen (state " + STATE + ") opens; its APIs answer HTTP 2xx; no loading indicator stays; no console or script error; no write is attempted.",
                () -> {
                    int a0 = api.size(), w0 = blockedWrites.size();
                    int[] e0 = pm.errorMark();
                    load = pm.open(timeout);
                    addSummary("Page loading time", Load.fmt(load.readyMs) + " from the menu click until the screen was usable; template download " + Load.fmt(load.templateMs));
                    if (!load.ok()) return d(LOADS, "The screen did not open: " + load.error);
                    page.waitForTimeout(800);
                    List<String> bad = failedApisSince(a0), errs = pm.errorsSince(e0), writes = writesSince(w0);
                    boolean ok = pm.onScreen() && !load.stuckLoading && bad.isEmpty() && errs.isEmpty() && writes.isEmpty();
                    return v(LOADS, ok, "Opened " + pm.route() + " in " + Load.fmt(load.readyMs) + "; APIs " + apisSince(a0) + (bad.isEmpty() ? "" : "; FAILED APIs " + bad)
                            + (errs.isEmpty() ? "; no console / script errors" : "; ERRORS " + errs) + (writes.isEmpty() ? "" : "; WRITE ATTEMPTS ABORTED " + writes));
                });
        if (load == null || !load.ok()) return;

        tc(LOAD_TIME, "Record the page loading time",
                "1. Read the time from the Patient Merge menu click until the screen was usable.",
                "Usable within " + maxLoadMs + " ms (limit: -Dpm.maxLoadMs).",
                () -> v(LOAD_TIME, load.readyMs >= 0 && load.readyMs <= maxLoadMs, "Usable after " + Load.fmt(load.readyMs) + "; template " + Load.fmt(load.templateMs)
                        + "; limit " + Load.fmt(maxLoadMs)));

        tc(FIELDS, "Verify the page title, fields and dropdowns",
                "1. Read the browser title and the labels. 2. Check both patient panels (MRN, search, read-only Mobile No and Address), Add, the Patient List table, Reason,"
                        + " Remark, Merge and Cancel. 3. Read the Patient List headings and the Reason entries.",
                "Title \"" + MENU_TEXT + "\"; labels " + LABELS + " shown; every control visible; Mobile No / Address read-only; Patient List headings " + LIST_HEADERS
                        + "; Reason has entries; nothing pre-selected.",
                () -> {
                    String title = pm.browserTitle();
                    List<String> lab = pm.labels();
                    List<String> missingLab = LABELS.stream().filter(l -> !lab.contains(l)).collect(Collectors.toList());
                    Map<String, Boolean> el = pm.elements();
                    List<String> missing = el.entrySet().stream().filter(e -> !e.getValue()).map(Map.Entry::getKey).collect(Collectors.toList());
                    int reasons = pm.reasonOptions().size();
                    String chosen = pm.reasonShown(), remark = pm.remark();
                    boolean ok = MENU_TEXT.equalsIgnoreCase(title) && missingLab.isEmpty() && missing.isEmpty() && reasons > 0 && chosen.isEmpty() && remark.isEmpty();
                    return v(FIELDS, ok, "Title \"" + title + "\"; labels " + (missingLab.isEmpty() ? "all shown" : "MISSING " + missingLab) + "; controls "
                            + (missing.isEmpty() ? "all shown " + el.keySet() : "MISSING " + missing) + "; Patient List headings " + pm.listHeaders() + "; Reason entries "
                            + reasons + (chosen.isEmpty() ? "" : ", PRE-SELECTED \"" + chosen + "\"") + (remark.isEmpty() ? "" : "; Remark pre-filled"));
                });

        tc(REASONS, "Verify the Reason dropdown options",
                "1. Read the Reason entries.",
                "Every reason is a readable merge reason, listed once, with no test leftovers (a name with a number appended or cut off).",
                () -> {
                    List<String> opts = pm.reasonOptions();
                    Set<String> seen = new HashSet<>(), dup = new TreeSet<>();
                    for (String o : opts) if (!seen.add(o.toLowerCase())) dup.add(o);
                    List<String> junk = opts.stream().filter(o -> TEST_LEFTOVER.matcher(o).matches()).collect(Collectors.toList());
                    return v(REASONS, !opts.isEmpty() && dup.isEmpty() && junk.isEmpty(), opts.size() + " reasons" + (dup.isEmpty() ? "" : "; REPEATED " + dup)
                            + (junk.isEmpty() ? "" : "; " + junk.size() + " TEST ENTRIES " + head(junk, 6)) + "; real reasons "
                            + head(opts.stream().filter(o -> !TEST_LEFTOVER.matcher(o).matches()).collect(Collectors.toList()), 8));
                });

        tc(EMPTY_MRN, "Verify the empty MRN validation on both sides",
                "1. Leave the keep MRN empty and click its search. 2. Leave the duplicate MRN empty and click its search. 3. Read the messages and requests.",
                "Each side shows \"Please Enter MRN No!\" (or similar) and sends no lookup.",
                () -> {
                    Lookup l = pm.search(KEEP, "", timeout), r = pm.search(DUP, "", timeout);
                    boolean ok = !l.call.fired() && !r.call.fired() && mentions(l.alerts, "enter.*mr") && mentions(r.alerts, "enter.*mr");
                    return v(EMPTY_MRN, ok, "Keep: " + (l.call.fired() ? "lookup SENT" : "no lookup") + ", messages " + nz(l.alerts) + "; duplicate: "
                            + (r.call.fired() ? "lookup SENT" : "no lookup") + ", messages " + nz(r.alerts));
                });

        tc(INVALID_MRN, "Verify the search with an invalid MRN on both sides",
                "1. Type \"" + UNKNOWN_MRN + "\" (no such patient) on the keep side and search. 2. The same on the duplicate side. 3. Read messages, boxes and requests.",
                "Each side shows \"patient not found\", clears its MRN box, loads no patient and sends nothing to the merge endpoint.",
                () -> {
                    int w0 = blockedWrites.size();
                    Lookup l = pm.search(KEEP, UNKNOWN_MRN, timeout), r = pm.search(DUP, UNKNOWN_MRN, timeout);
                    List<String> writes = writesSince(w0);
                    boolean ok = l.call.status == 200 && r.call.status == 200 && mentions(l.alerts, "not found") && mentions(r.alerts, "not found")
                            && !l.side.patientLoaded && !r.side.patientLoaded && l.side.mrn.isEmpty() && r.side.mrn.isEmpty() && writes.isEmpty();
                    return v(INVALID_MRN, ok, "Keep: HTTP " + l.call.status + ", " + l.call.rows + " row(s), messages " + nz(l.alerts) + ", box " + (l.side.mrn.isEmpty() ? "cleared" : "KEPT")
                            + "; duplicate: HTTP " + r.call.status + ", messages " + nz(r.alerts) + ", box " + (r.side.mrn.isEmpty() ? "cleared" : "KEPT")
                            + (writes.isEmpty() ? "; no merge-endpoint request" : "; MERGE-ENDPOINT REQUEST " + writes));
                });

        tc(LEFT_SEARCH, "Verify the left-side (keep) patient search with a valid MRN",
                "1. Type the keep MRN " + mask(mrnKeep) + " and search. 2. Read the loaded patient and the follow-up requests.",
                "The patient loads (MRN kept in the box, Mobile No / Address / banner filled); the screen's unsettled-bill check is aborted by the guard (no merge).",
                () -> {
                    int w0 = blockedWrites.size();
                    keep = pm.search(KEEP, mrnKeep, timeout);
                    List<String> writes = writesSince(w0);
                    if (keep.call.status == 200 && keep.call.rows == 0) return b(LEFT_SEARCH, "TEST DATA NOT AVAILABLE: keep MRN " + mask(mrnKeep) + " is not found here (-Dpm.mrnKeep).");
                    boolean ok = keep.call.status == 200 && keep.side.shows(mrnKeep) && keep.side.mobileShown && keep.side.addressShown;
                    return v(LEFT_SEARCH, ok, "Lookup HTTP " + keep.call.status + "; patient " + (keep.side.patientLoaded ? "loaded" : "NOT loaded") + ", box " + mask(keep.side.mrn)
                            + ", Mobile No " + (keep.side.mobileShown ? "shown" : "EMPTY") + ", Address " + (keep.side.addressShown ? "shown" : "EMPTY")
                            + "; unsettled-bill check " + (writes.isEmpty() ? "not sent" : "ABORTED by the guard") + "; messages " + nz(keep.alerts)
                            + (writes.isEmpty() ? "" : " (\"Error!\" is the screen's reaction to the aborted check)"));
                });

        tc(DETAILS, "Verify the patient details displayed after selection",
                "1. With the keep patient loaded, read its banner (Name, DOB (Age), Gender, NRIC, MRN...) and compare MRN, Gender and Age with the loaded record.",
                "The banner shows the loaded patient: same MRN, Gender and Age as the record; Name shown. (Values masked.)",
                () -> {
                    if (keep == null || !keep.side.patientLoaded) return b(DETAILS, "No keep patient was loaded (see \"" + LEFT_SEARCH + "\").");
                    Side s = pm.side(KEEP);
                    String bn = s.banner;
                    boolean mrnOk = bn.contains(s.loadedMrn), genderOk = !s.gender.isEmpty() && bn.contains(s.gender), ageOk = !s.age.isEmpty() && bn.replaceAll("\\s+", " ").contains(s.age);
                    boolean nameOk = bn.matches("(?s).*Name\\s*:\\s*\\S+.*");
                    return v(DETAILS, mrnOk && genderOk && ageOk && nameOk, "Banner " + (bn.isEmpty() ? "EMPTY" : "shown") + ": MRN " + ok(mrnOk) + ", Gender " + ok(genderOk)
                            + " (" + s.gender + "), Age " + ok(ageOk) + " (" + s.age + "), Name " + ok(nameOk));
                });

        tc(RIGHT_SEARCH, "Verify the right-side (duplicate) patient search with a valid MRN",
                "1. Type the duplicate MRN " + mask(mrnDup) + " and search. 2. Read the loaded patient and the follow-up requests.",
                "The duplicate patient loads (MRN kept, Mobile No / Address / banner filled); its unsettled-bill check is aborted by the guard.",
                () -> {
                    int w0 = blockedWrites.size();
                    dup = pm.search(DUP, mrnDup, timeout);
                    List<String> writes = writesSince(w0);
                    if (dup.call.status == 200 && dup.call.rows == 0) return b(RIGHT_SEARCH, "TEST DATA NOT AVAILABLE: duplicate MRN " + mask(mrnDup) + " is not found here (-Dpm.mrnDuplicate).");
                    boolean ok = dup.call.status == 200 && dup.side.shows(mrnDup) && dup.side.mobileShown && dup.side.addressShown && !dup.side.banner.isEmpty();
                    return v(RIGHT_SEARCH, ok, "Lookup HTTP " + dup.call.status + "; patient " + (dup.side.patientLoaded ? "loaded" : "NOT loaded") + ", box " + mask(dup.side.mrn)
                            + ", Mobile No " + (dup.side.mobileShown ? "shown" : "EMPTY") + ", Address " + (dup.side.addressShown ? "shown" : "EMPTY") + ", banner "
                            + (dup.side.banner.isEmpty() ? "EMPTY" : "shown") + "; unsettled-bill check " + (writes.isEmpty() ? "not sent" : "ABORTED by the guard")
                            + "; messages " + nz(dup.alerts));
                });

        tc(DIFFERENT, "Verify different MRNs on both sides",
                "1. With the keep and duplicate patients loaded, read both sides.",
                "Both sides hold their own patient at the same time: different MRNs and different banners; loading the duplicate did not change the keep side.",
                () -> {
                    if (keep == null || !keep.side.patientLoaded || dup == null || !dup.side.patientLoaded)
                        return b(DIFFERENT, "Both patients must be loaded first (see the two searches above).");
                    Side l = pm.side(KEEP), r = pm.side(DUP);
                    boolean ok = l.shows(mrnKeep) && r.shows(mrnDup) && !l.loadedMrn.equals(r.loadedMrn) && !l.banner.equals(r.banner);
                    return v(DIFFERENT, ok, "Keep " + mask(l.loadedMrn) + (l.shows(mrnKeep) ? " still loaded" : " CHANGED") + "; duplicate " + mask(r.loadedMrn)
                            + "; banners " + (l.banner.equals(r.banner) ? "IDENTICAL" : "differ"));
                });

        tc(SAME, "Verify the same MRN on both sides is flagged",
                "1. With the keep patient " + mask(mrnKeep) + " loaded, type the same MRN on the duplicate side and search. 2. Read the messages.",
                "The screen warns that the patient to keep and the duplicate are the same patient (and does not offer it for merging).",
                () -> {
                    if (keep == null || !keep.side.patientLoaded) return b(SAME, "No keep patient was loaded (see \"" + LEFT_SEARCH + "\").");
                    Lookup same = pm.search(DUP, mrnKeep, timeout);
                    List<String> warn = same.alerts.stream().filter(a -> a.toLowerCase().matches(".*(same|identical|itself|both).*")).collect(Collectors.toList());
                    return v(SAME, !warn.isEmpty(), "Duplicate side " + (same.side.patientLoaded ? "LOADED the same patient " + mask(same.side.loadedMrn) : "did not load")
                            + "; messages " + nz(same.alerts) + (warn.isEmpty() ? " - NO same-patient warning (Add could not be tried: its unsettled-bill check is"
                            + " blocked by write protection, so a check at Add / Merge time is not verified)" : ""));
                });

        tc(MISSING_PATIENT, "Verify Merge refuses missing patient details (nothing merged)",
                "1. Cancel. 2. Click Merge with no patient loaded. 3. Load the keep patient " + mask(mrnKeep) + ". 4. Click Merge with the Patient List empty."
                        + " (The screen stops at its first checks; no request.)",
                "Step 2 shows \"Please select a patient record to keep before proceeding with merge\"; step 4 shows \"Please select a patient record to proceed with"
                        + " merge\"; no merge request.",
                () -> {
                    pm.clickCancel();
                    int w0 = blockedWrites.size();
                    List<String> none = pm.clickMergeForValidation();
                    Lookup k = pm.search(KEEP, mrnKeep, timeout);
                    if (!k.side.patientLoaded) return b(MISSING_PATIENT, "Merge with nothing loaded: messages " + nz(none) + "; the keep patient could not be loaded for step 4.");
                    if (pm.listRows() != 0) return d(MISSING_PATIENT, "The Patient List is not empty (" + pm.listRows() + ") - step 4 not run so nothing can be merged.");
                    int w1 = blockedWrites.size();
                    List<String> empty = pm.clickMergeForValidation();
                    List<String> mergeWrites = writesSince(w1);
                    boolean ok = mentions(none, "record to keep") && mentions(empty, "patient record to proceed") && mergeWrites.isEmpty();
                    return v(MISSING_PATIENT, ok, "No patient: messages " + nz(none) + "; keep loaded, list empty: messages " + nz(empty)
                            + (mergeWrites.isEmpty() ? "; no merge request" : "; MERGE REQUEST ABORTED " + mergeWrites) + " (writes since step 1: " + writesSince(w0).size()
                            + ", the keep lookup's unsettled-bill check)");
                });

        tc(DUPLICATE_ADD, "Check adding the duplicate patient to the Patient List",
                "1. With the keep patient loaded, load the duplicate " + mask(mrnDup) + ". 2. Click Add. 3. Read the request, the messages and the Patient List.",
                "Add runs the unsettled-bill check and, when settled, lists the duplicate in the Patient List.",
                () -> {
                    Lookup r = pm.search(DUP, mrnDup, timeout);
                    if (!r.side.patientLoaded) return b(DUPLICATE_ADD, "TEST DATA NOT AVAILABLE: duplicate " + mask(mrnDup) + " did not load.");
                    int w0 = blockedWrites.size();
                    List<String> msgs = pm.clickAdd();
                    List<String> writes = writesSince(w0);
                    int rows = pm.listRows();
                    if (!writes.isEmpty() && rows == 0)
                        return b(DUPLICATE_ADD, "Add sent its unsettled-bill check to the merge write endpoint, which write protection aborted: " + mask(String.join(" ; ", writes))
                                + "; messages " + nz(msgs) + "; Patient List stays empty. Not verifiable read-only.");
                    return v(DUPLICATE_ADD, rows == 1, "Patient List rows " + rows + "; messages " + nz(msgs));
                });

        tc(REASON_REQUIRED, "Check the mandatory Reason validation",
                "Not run: Merge checks Reason only after a duplicate is in the Patient List, and adding one needs the unsettled-bill check on the merge write endpoint.",
                "Merge with no Reason shows \"Please enter all required merge details before proceeding.\" and merges nothing.",
                () -> b(REASON_REQUIRED, "Unreachable read-only: the Patient List cannot be filled (Add's check on /api/PatientMerge/IUD is aborted by write protection),"
                        + " and Merge stops at \"Please select a patient record to proceed with merge\" before checking Reason."));

        tc(REMARK_REQUIRED, "Check the mandatory Remark validation",
                "Not run: same precondition as the Reason check (a duplicate in the Patient List).",
                "Merge with an empty Remark shows \"Please enter all required merge details before proceeding.\" and merges nothing.",
                () -> b(REMARK_REQUIRED, "Unreachable read-only for the same reason as \"" + REASON_REQUIRED + "\"."));

        tc(REASON_FILLS, "Verify picking a Reason fills the Remark",
                "1. Pick the first real Reason. 2. Read Remark.",
                "Remark is filled with the chosen reason's text (the user can still edit it).",
                () -> {
                    String first = pm.reasonOptions().stream().filter(o -> !TEST_LEFTOVER.matcher(o).matches()).findFirst().orElse("");
                    if (first.isEmpty()) return b(REASON_FILLS, "No Reason entry to pick.");
                    String err = pm.chooseReason(first);
                    if (!err.isEmpty()) return d(REASON_FILLS, "Could not pick \"" + first + "\": " + err);
                    page.waitForTimeout(400);
                    String remark = pm.remark();
                    return v(REASON_FILLS, first.equals(remark.trim()), "Picked \"" + pm.reasonShown() + "\"; Remark \"" + remark + "\"");
                });

        tc(CANCEL, "Verify Cancel clears the form",
                "1. With patients loaded and a Reason picked, click Cancel. 2. Read both sides, the Patient List, Reason and Remark.",
                "Both MRN boxes, the loaded patients, the Patient List, Reason and Remark are cleared; no request is sent.",
                () -> {
                    int a0 = api.size();
                    pm.clickCancel();
                    Side l = pm.side(KEEP), r = pm.side(DUP);
                    String reason = pm.model(REASON), remark = pm.remark();
                    int rows = pm.listRows();
                    List<String> calls = apisSince(a0).stream().filter(c -> !c.contains("getInternalmsg")).collect(Collectors.toList());
                    boolean ok = l.mrn.isEmpty() && !l.patientLoaded && r.mrn.isEmpty() && !r.patientLoaded && rows == 0 && reason.isEmpty() && remark.isEmpty();
                    return v(CANCEL, ok, "Keep " + (l.mrn.isEmpty() && !l.patientLoaded ? "cleared" : "NOT cleared") + "; duplicate " + (r.mrn.isEmpty() && !r.patientLoaded ? "cleared" : "NOT cleared")
                            + "; list " + rows + "; Reason " + (reason.isEmpty() ? "cleared" : "KEPT") + "; Remark " + (remark.isEmpty() ? "cleared" : "KEPT")
                            + (calls.isEmpty() ? "; no request" : "; requests " + calls));
                });

        tc(RESET, "Check a separate Reset control",
                "1. Look for a Reset button on the screen.",
                "Not applicable when the screen has no Reset control.",
                () -> {
                    boolean reset = Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('[ui-view] button,[ui-view] a')].some(b=>b.offsetParent && /^reset$/i.test((b.textContent||'').trim()))"));
                    return reset ? d(RESET, "A Reset control exists but is not automated yet.")
                            : b(RESET, SKIP + "the screen has no Reset control; Cancel is its reset (covered by \"" + CANCEL + "\").");
                });

        tc(UNSETTLED, "Check the unsettled-bill validation",
                "Not run: the check is POST /api/PatientMerge/IUD {ExecFlag \"CheckUnsettledBill\"} - the merge write endpoint.",
                "A patient with an unsettled bill cannot be added or merged (\"The Bill is not settled for this episode; you cannot merge the patient record!\").",
                () -> {
                    List<String> seen = blockedWrites.stream().filter(w -> w.contains("CheckUnsettledBill")).map(PatientMerge::mask).distinct().collect(Collectors.toList());
                    return b(UNSETTLED, "Not verifiable read-only: the check runs on the merge write endpoint, which write protection aborts. Aborted this run: "
                            + (seen.isEmpty() ? "none" : seen.size() + " - " + head(seen, 3)) + ".");
                });
    }

    // ================================================================ helpers

    private static String nz(List<String> l) { return l == null || l.isEmpty() ? "NONE" : l.toString(); }
    private static String ok(boolean b) { return b ? "matches" : "DOES NOT MATCH"; }

    /** Masks any 7+ digit number: first 3 and last 2 digits kept. */
    static String mask(String s) {
        java.util.regex.Matcher m = Pattern.compile("\\d{7,}").matcher(String.valueOf(s));
        StringBuilder out = new StringBuilder();
        while (m.find()) { String g = m.group(); m.appendReplacement(out, g.substring(0, 3) + "*".repeat(g.length() - 5) + g.substring(g.length() - 2)); }
        m.appendTail(out);
        return out.toString();
    }

    private int[] vp() {
        java.util.regex.Matcher m = Pattern.compile("^(\\d{3,4})x(\\d{3,4})$").matcher(viewport.trim());
        return m.matches() ? new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))} : null;
    }

    private String applyViewport() {
        int[] v = vp();
        if (v != null) {
            try { page.setViewportSize(v[0], v[1]); return "set to " + v[0] + "x" + v[1] + " (-Dpm.viewport); page measures " + windowSize(); }
            catch (Exception e) { return "could not set " + viewport + " (" + oneLine(e.getMessage(), 120) + "); page measures " + windowSize(); }
        }
        return "framework default (maximized window); page measures " + windowSize();
    }

    private String windowSize() {
        try { return String.valueOf(page.evaluate("() => innerWidth+'x'+innerHeight")); } catch (Exception e) { return "unknown"; }
    }

    private String browserInfo() {
        try { return browser == null ? "(shared browser)" : browser.browserType().name() + " " + browser.version(); }
        catch (Exception e) { return "(unavailable: " + e.getMessage() + ")"; }
    }

    // ================================================================ result bookkeeping

    private final Map<String, String> results = new LinkedHashMap<>();
    private final List<String> ran = new ArrayList<>();
    @Override protected Case tc(String id, String scenario, String steps, String expected, java.util.function.Supplier<Outcome> body) {
        ran.add(id);
        return super.tc(id, scenario, steps, expected, body);
    }
    private Outcome v(String check, boolean ok, String actual) { results.put(check, ok ? "PASS" : "FAIL"); return verdict(ok, mask(actual)); }
    private Outcome d(String check, String actual) { results.put(check, "FAIL"); return defect(mask(actual)); }
    private Outcome b(String check, String actual) { results.put(check, actual.startsWith(SKIP) ? "SKIPPED" : "BLOCKED"); return blocked(mask(actual)); }
    private String statusOf(String check) { return results.getOrDefault(check, ran.contains(check) ? "FAIL" : "NOT RUN"); }
    private long count(String status) { return ran.stream().map(this::statusOf).filter(status::equals).count(); }
}
