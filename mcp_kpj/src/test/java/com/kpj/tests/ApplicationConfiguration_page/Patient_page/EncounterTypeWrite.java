package com.kpj.tests.ApplicationConfiguration_page.Patient_page;

import com.kpj.core.DevHisBase;
import com.kpj.core.Reasons;
import com.kpj.pages.LoginPage;
import com.microsoft.playwright.Playwright;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Application Configuration &gt; Patient &gt; <b>Encounter Type</b> - WRITE-ENABLED suite.
 *
 * <p>&#9888; SAVES a real Encounter Type each run, edits only that record, and leaves it Inactive (the screen has no delete).</p>
 *
 * <pre>
 *   set DEVHIS_USER, DEVHIS_PASS   (DEVHIS_URL optional)
 *   mvn test "-Dtest=com.kpj.tests.ApplicationConfiguration_page.Patient_page.EncounterTypeWrite" -Ddevhis.postrun=off
 *   Microsoft Edge: add "-Ddevhis.browser=edge" (headed). Without it the framework's usual Chromium is used.
 *   "-Det.location=none" saves without the location line (a path the screen allows), so Edit, Cancel and duplicate
 *   checks can be run while Add with a location line is rejected by the server. It does NOT test the location mapping.
 *   report:   test-output/reports/ApplicationConfig_Patient_EncounterType_Write.html
 *   evidence: test-output/encountertype-write-evidence.txt
 * </pre>
 */
public class EncounterTypeWrite extends DevHisBase {

    private static final String STORE = System.getProperty("et.store", "Pharmacy Main Store");
    private static final String APPLIES = "OP";
    private static final boolean WITH_LOCATION = !"none".equalsIgnoreCase(System.getProperty("et.location", "line"));

    private int pass, fail, blocked, skipped;
    private final List<String> evidence = new ArrayList<>();
    private final List<String> defects = new ArrayList<>();
    private com.kpj.pages.ApplicationConfiguration_page.Patient_page.EncounterTypeWrite et;

    private final String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("ddHHmmss"));
    private final String code = "AW" + stamp;
    private final String name = "Auto Write " + stamp;
    private final String edited = "Auto Edited " + stamp;
    private final String prefix = "W" + stamp.substring(4);
    private boolean created;

    public EncounterTypeWrite() { super("ApplicationConfig_Patient_EncounterType_Write"); }

    public static void main(String[] args) {
        EncounterTypeWrite t = new EncounterTypeWrite();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    /**
     * {@code -Ddevhis.browser=edge} launches the installed Microsoft Edge (headed); no property (or {@code chromium})
     * keeps the framework's usual browser. A shared RunAll browser is left as it is.
     */
    @Override
    public void start() {
        String choice = System.getProperty("devhis.browser", "").trim().toLowerCase();
        if (page != null || choice.isEmpty() || choice.equals("chromium")) {
            super.start();
            return;
        }
        if (!choice.equals("edge") && !choice.equals("msedge")) {
            throw new IllegalArgumentException("Unknown devhis.browser '" + choice + "'. Use edge or chromium.");
        }
        Reasons.clear();
        pw = Playwright.create();
        browser = pw.chromium().launch(launchOptions().setChannel("msedge").setHeadless(false).setExecutablePath(null));
        ctx = browser.newContext(contextOptions());
        page = ctx.newPage();
        ensureLargeWindow(page);
        System.out.println("Browser launched: Microsoft Edge " + browser.version());
    }

    /** What the run actually used, read from the browser itself. */
    private String browserName() {
        String agent = String.valueOf(page.evaluate("() => navigator.userAgent"));
        return (agent.contains("Edg/") ? "Microsoft Edge " : "Chromium ") + page.context().browser().version();
    }

    private interface Check { String[] run() throws Exception; }

    private void check(String title, String desc, String expected, Check c) {
        String status, actual;
        try {
            String[] r = c.run();
            status = r[0];
            actual = r[1];
        } catch (Throwable e) {
            status = "BLOCKED";
            actual = "The automation could not complete this check; see the technical evidence.";
            evidence.add(title + " | " + e);
        }
        record(title, desc, expected, actual, status);
    }

    private void record(String title, String desc, String expected, String actual, String status) {
        step(page, title, desc, expected, actual, status);
        evidence.add(status + " | " + title + " | " + actual);
        switch (status) {
            case "PASS": pass++; break;
            case "BLOCKED": blocked++; break;
            case "SKIPPED": skipped++; break;
            default: fail++;
        }
    }

    private static String[] result(boolean ok, String actual) { return new String[]{ok ? "PASS" : "FAIL", actual}; }
    private static String[] blockedBy(String why) { return new String[]{"BLOCKED", why}; }
    private static String[] noRecord() { return blockedBy("The test record was not created, so this could not be tested."); }

    private static boolean configured(String env, String property) {
        String p = System.getProperty(property), e = System.getenv(env);
        return (p != null && !p.isBlank()) || (e != null && !e.isBlank());
    }

    @Override
    protected void body() {
        meta("Application Configuration - Patient - Encounter Type (add, edit, remove)", "Application Configuration > Patient > Encounter Type",
                "This run SAVES data. It adds one test Encounter Type, edits only that record and leaves it Inactive. Existing records are not changed.");
        addSummary("Browser", browserName());

        if (!configured("DEVHIS_USER", "devhis.user") || !configured("DEVHIS_PASS", "devhis.pass")) {
            record("Test configuration", "Read the login from the environment", "Login details are set",
                    "DEVHIS_USER and DEVHIS_PASS must be set. Login was not attempted.", "BLOCKED");
            return;
        }
        System.setProperty("devhis.cred.fallbacks", ",");
        addSummary("Location line", WITH_LOCATION ? "filled in" : "left out (location mapping NOT tested in this run)");

        et = new com.kpj.pages.ApplicationConfiguration_page.Patient_page.EncounterTypeWrite(page);
        et.installOwnershipGuard();
        new LoginPage(page).login(BASE, USER, PASS);

        boolean[] opened = {false};
        check("Screen opens from the menu", "Open Application Configuration, Patient, Encounter Type", "The screen opens with its records",
                () -> {
                    et.fresh();
                    opened[0] = true;
                    return result(true, "Opened with " + et.form.tableRows().size() + " records.");
                });
        if (!opened[0]) {
            record("Add, edit and remove", "All remaining checks", "Run", "The screen did not open.", "BLOCKED");
            finish();
            return;
        }

        try {
            validation();
            addAndEdit();
        } finally {
            removeTestRecord();
            finish();
        }
    }

    // ---- required fields -----------------------------------------------------

    private void validation() {
        missing("All fields empty", false, false, false);
        missing("Code is required", false, true, true);
        missing("Encounter Type is required", true, false, true);
        missing("Store is required", true, true, false);
    }

    private void missing(String title, boolean withCode, boolean withName, boolean withStore) {
        check(title, "Submit the form with a required value left out", "A message is shown and nothing is saved",
                () -> {
                    et.fresh();
                    String c = "AM" + stamp;
                    et.claim(c);   // if the form wrongly saved, the record is ours and will be made Inactive
                    if (withCode) et.screen.type("Code", c);
                    if (withName) et.screen.type("Encounter Type", "Auto Missing " + stamp);
                    if (withStore && !et.form.selectStore(STORE)) return blockedBy("The store '" + STORE + "' could not be selected.");
                    int before = et.savesSent();
                    String toast = et.form.submitAndGetToast();
                    String beside = et.fieldMessages();
                    boolean sent = et.savesSent() > before;
                    boolean told = !toast.isEmpty() || !beside.isEmpty();
                    return result(!sent && told, "Message: " + (told ? (toast + " " + beside).trim() : "none") + ". Save attempted: " + (sent ? "yes" : "no"));
                });
    }

    // ---- add / duplicate / edit / cancel ---------------------------------------

    private void addAndEdit() {
        check("Add a new record", "Enter a unique Code and name, Store and location line, then Submit",
                "A success message, and the record is listed as Active",
                () -> {
                    et.fresh();
                    et.claim(code);
                    et.screen.type("Code", code);
                    et.screen.type("Encounter Type", name);
                    if (!et.form.selectStore(STORE)) return blockedBy("The store '" + STORE + "' could not be selected.");
                    et.setStatus(true);
                    if (WITH_LOCATION) et.fillLocation(APPLIES, STORE, prefix);
                    String toast = et.form.submitAndGetToast();
                    et.fresh();   // read back from the server
                    List<Map<String, Object>> rows = et.search(code);
                    created = !rows.isEmpty();
                    et.adopt(code);
                    boolean ok = rows.size() == 1 && name.equals(rows.get(0).get("remark"))
                            && com.kpj.pages.ApplicationConfiguration_page.Patient_page.EncounterTypeWrite.isActive(rows.get(0));
                    String rejected = serverRejection();
                    if (rejected != null) {
                        defects.add("Adding an Encounter Type" + (WITH_LOCATION ? " with a location line" : "") + " fails on the server: " + rejected
                                + " The screen only shows 'Error!'.");
                        return result(false, rejected + " Records found for " + code + ": " + rows.size() + ". The save was not retried.");
                    }
                    return result(ok, "Message: '" + toast + "'. Records found for " + code + ": " + rows.size()
                            + (rows.isEmpty() ? "" : " (" + rows.get(0).get("remark") + ")"));
                });

        check("Saved values are kept", "Reopen the new record", "Every field shows what was entered",
                () -> {
                    if (!created) return noRecord();
                    open();
                    Map<String, String> v = et.screen.snapshot();
                    boolean ok = code.equals(v.get("Code")) && name.equals(v.get("Encounter Type")) && "true".equals(v.get("Status"))
                            && (!WITH_LOCATION || (STORE.equals(v.get("Store")) && APPLIES.equals(v.get("Applicable For"))
                                    && STORE.equals(v.get("Location Store")) && prefix.equals(v.get("Prefix"))));
                    return result(ok, v.toString());
                });

        check("Duplicate code is refused", "Add a second record using the test record's code", "A message, and still only one record",
                () -> {
                    if (!created) return noRecord();
                    et.fresh();
                    et.screen.type("Code", code);
                    et.screen.type("Encounter Type", "Auto Duplicate " + stamp);
                    if (!et.form.selectStore(STORE)) return blockedBy("The store '" + STORE + "' could not be selected.");
                    et.setStatus(true);
                    if (WITH_LOCATION) et.fillLocation(APPLIES, STORE, prefix);
                    int before = et.savesSent();
                    String toast = et.form.submitAndGetToast();
                    boolean sent = et.savesSent() > before;
                    et.fresh();
                    int n = et.search(code).size();
                    et.adopt(code);
                    boolean told = toast.toLowerCase().matches(".*(exist|duplicate|already).*");
                    if (n == 1 && !sent && !told) return blockedBy("The duplicate was not sent for saving, so the check was not exercised. Message: '" + toast + "'");
                    return result(n == 1 && told, "Message: '" + toast + "'. Records with this code: " + n);
                });

        check("Edit the test record", "Change the Encounter Type name and Submit", "A success message, and the new name is listed",
                () -> {
                    if (!created) return noRecord();
                    open();
                    if (!code.equals(et.screen.snapshot().get("Code"))) return blockedBy("The form did not hold the test record, so nothing was submitted.");
                    et.screen.type("Encounter Type", edited);
                    if (!WITH_LOCATION && !et.form.selectStore(STORE)) return blockedBy("The store '" + STORE + "' could not be selected.");
                    String toast = et.form.submitAndGetToast();
                    et.fresh();
                    List<Map<String, Object>> rows = et.search(code);
                    boolean ok = rows.size() == 1 && edited.equals(rows.get(0).get("remark"));
                    return result(ok, "Message: '" + toast + "'. Listed name: " + (rows.isEmpty() ? "(not found)" : rows.get(0).get("remark")));
                });

        check("Edited values are kept", "Reopen the edited record", "The new name is shown and the other values are unchanged",
                () -> {
                    if (!created) return noRecord();
                    open();
                    Map<String, String> v = et.screen.snapshot();
                    boolean ok = edited.equals(v.get("Encounter Type"))
                            && (!WITH_LOCATION || (STORE.equals(v.get("Store")) && APPLIES.equals(v.get("Applicable For"))
                                    && prefix.equals(v.get("Prefix"))));
                    return result(ok, v.toString());
                });

        check("Cancel discards unsaved changes", "Change the name and prefix, then press Cancel",
                "Every field returns to its saved value and nothing is saved",
                () -> {
                    if (!created) return noRecord();
                    open();
                    Map<String, String> before = et.screen.snapshot();
                    int sent = et.savesSent();
                    et.screen.type("Encounter Type", before.get("Encounter Type") + " ZZ");
                    et.screen.typePrefix("ZZ");
                    et.screen.cancel();
                    Map<String, String> after = et.screen.snapshot();
                    List<String> diff = new ArrayList<>();
                    before.forEach((k, v) -> { if (!v.equals(after.get(k))) diff.add(k + " was '" + v + "', now '" + after.get(k) + "'"); });
                    boolean ok = diff.isEmpty() && et.savesSent() == sent;
                    if (!ok) defects.add("Cancel on an existing record does not restore every field: " + String.join("; ", diff));
                    return result(ok, diff.isEmpty() ? "All fields restored." : String.join("; ", diff));
                });

        check("Cancelled changes are not saved", "Reopen the record after Cancel", "The saved values are unchanged",
                () -> {
                    if (!created) return noRecord();
                    open();
                    Map<String, String> v = et.screen.snapshot();
                    return result(edited.equals(v.get("Encounter Type")) && (!WITH_LOCATION || prefix.equals(v.get("Prefix"))),
                            "Name: " + v.get("Encounter Type") + "; Prefix: " + v.get("Prefix"));
                });
    }

    /** A short, business-readable form of a server error on a save, or null when no save failed. */
    private String serverRejection() {
        for (String line : et.saveLog) {
            if (!line.startsWith("answer 5")) continue;
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                    "UNIQUE KEY constraint '([^']+)'.*?duplicate key value is (\\([^)]*\\))").matcher(line);
            return m.find() ? "The server rejected the save: duplicate database key " + m.group(2) + " (" + m.group(1) + ")."
                    : "The server rejected the save with an internal error.";
        }
        return null;
    }

    /** Fresh screen with the test record open. */
    private void open() {
        et.fresh();
        et.search(code);
        et.screen.edit(code);
    }

    // ---- removal ---------------------------------------------------------------

    private void removeTestRecord() {
        record("Delete the test record", "Permanently delete the record added by this run", "The record is removed from the list",
                "This screen offers no delete for Encounter Types. The record is made Inactive instead (next check).", "BLOCKED");

        check("Make the test record Inactive", "Untick Status on the test record, Submit, then search for it",
                "The record is listed as Inactive",
                () -> {
                    if (!created) {   // the add check may have stopped after the save: look for the record anyway
                        et.fresh();
                        if (et.search(code).isEmpty()) return noRecord();
                        et.adopt(code);
                    }
                    open();
                    if (!code.equals(et.screen.snapshot().get("Code"))) return blockedBy("The form did not hold the test record, so nothing was submitted.");
                    et.setStatus(false);
                    if (!WITH_LOCATION && !et.form.selectStore(STORE)) return blockedBy("The store '" + STORE + "' could not be selected.");
                    String toast = et.form.submitAndGetToast();
                    et.fresh();
                    List<Map<String, Object>> rows = et.search(code);
                    boolean ok = !rows.isEmpty() && rows.stream()
                            .noneMatch(com.kpj.pages.ApplicationConfiguration_page.Patient_page.EncounterTypeWrite::isActive);
                    return result(ok, "Message: '" + toast + "'. " + rows.size() + " record(s) found for " + code + ", still active: "
                            + rows.stream().filter(com.kpj.pages.ApplicationConfiguration_page.Patient_page.EncounterTypeWrite::isActive).count());
                });
    }

    /** Anything this run left active (including a record saved by a failed validation or duplicate check) is reported for manual cleanup. */
    private List<String> leftActive() {
        List<String> left = new ArrayList<>();
        try {
            et.fresh();
            for (String c : new String[]{code, "AM" + stamp}) {
                if (et.search(c).stream().anyMatch(com.kpj.pages.ApplicationConfiguration_page.Patient_page.EncounterTypeWrite::isActive)) left.add(c);
            }
        } catch (Exception e) {
            left.add("unknown - check the list for " + code + " and AM" + stamp);
            evidence.add("cleanup check | " + e);
        }
        return left;
    }

    private void finish() {
        check("No existing record was touched", "Review every save the screen tried to send", "Only the test record was saved",
                () -> result(et.refused.isEmpty(), et.refused.isEmpty() ? "Every save belonged to this run's test record."
                        : et.refused.size() + " save(s) that did not match the test record were stopped before reaching the server."));
        check("Nothing is left active", "Search for the test records", "No test record is Active",
                () -> {
                    List<String> left = leftActive();
                    return result(left.isEmpty(), left.isEmpty() ? "No test record is Active." : "Make these Inactive by hand: " + left);
                });

        addSummary("Test record", created ? code + " (" + edited + ")" : "not created");
        for (String d : defects) addSummary("Known Defect", d);
        addSummary("Result counts", "PASS " + pass + " / FAIL " + fail + " / BLOCKED " + blocked + " / SKIPPED " + skipped);

        evidence.addAll(et.saveLog);
        evidence.add("Console/URL at end: " + page.url());
        try {
            Path f = Paths.get("test-output", "encountertype-write-evidence.txt");
            Files.createDirectories(f.getParent());
            Files.write(f, evidence);
        } catch (Exception e) {
            System.out.println("Could not write the evidence file: " + e.getMessage());
        }
    }
}
