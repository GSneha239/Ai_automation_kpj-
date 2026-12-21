package com.kpj.tests.Billing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

// The page object is also named DenominationMaster - referenced by its fully-qualified name.

/**
 * Billing &gt; <b>Denomination Master</b>, recorded from the user's session (2026-12-21):
 *
 * <ol>
 *   <li>Open the side menu, click <b>Billing</b> &rarr; <b>Denomination Master</b>.</li>
 *   <li>Click <b>Add</b> - the <b>Add Denomination</b> pop-up opens (Currency Ringgit Malaysia and Type Note are already chosen).</li>
 *   <li>Enter a <b>Denomination Label</b> (e.g. RM10) and its <b>Value (RM)</b> (e.g. 10).</li>
 *   <li>Click <b>Submit</b> &rarr; success toast "Record saved successfully.".</li>
 *   <li>Check the list for the saved denomination.</li>
 * </ol>
 *
 * <p>WRITES one real denomination. The label/value come from a pool of real Malaysian notes (RM1 ... RM100); when the server says the
 * denomination already exists the next one is tried, then generated values (RM1000+) so a run never fails only because the list is full.</p>
 */
public class DenominationMaster extends DevHisBase {

    /** Real Malaysian banknotes: label, value (RM). */
    private static final String[][] NOTES = {
            {"RM1", "1"}, {"RM2", "2"}, {"RM5", "5"}, {"RM10", "10"}, {"RM20", "20"}, {"RM50", "50"}, {"RM100", "100"}
    };
    private static final int MAX_ATTEMPTS = 30;

    public DenominationMaster() { super("Billing_DenominationMaster"); }

    public static void main(String[] args) {
        DenominationMaster t = new DenominationMaster();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Billing - Denomination Master", "Billing > Denomination Master",
                "Add a denomination: open the screen from the Billing menu, click Add, enter Denomination Label + Value (RM), Submit, verify the success toast and the list.");

        LoginPage loginPage = new LoginPage(page);
        loginPage.login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated; Patient Dashboard", "Logged in", "PASS");

        com.kpj.pages.Billing_page.DenominationMaster dm = new com.kpj.pages.Billing_page.DenominationMaster(page);

        // 1) Navigate
        boolean onScreen = dm.navigateViaMenu();
        if (!onScreen) addSummary("Menu offered", dm.lastMenu);
        step(page, "Open Denomination Master", "Open the side menu, click Billing -> Denomination Master",
                "The Denomination Master screen is shown",
                onScreen ? "Opened " + page.url() + " - filters: " + dm.filters() : "Did NOT reach the screen (" + page.url() + ") - see the menu dump",
                onScreen ? "PASS" : "FAIL");
        if (!onScreen) { addSummary("Result", "FAILED - screen not reached"); return; }

        // 2) Add
        boolean added = dm.clickAdd();
        step(page, "Click Add", "Click Add", "The Add Denomination pop-up opens",
                added ? "Add Denomination pop-up open - " + dm.popupDefaults() : "The pop-up did NOT open", added ? "PASS" : "FAIL");
        if (!added) return;

        // 3) + 4) Enter label + value, Submit - next denomination when the server says it exists
        String fill = "", toast = "";
        boolean ok = false, exists = false;
        int used = 0;
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String label, value;
            if (attempt < NOTES.length) { label = NOTES[attempt][0]; value = NOTES[attempt][1]; }
            else { int v = 1000 + (attempt - NOTES.length) * 50; label = "RM" + v; value = String.valueOf(v); }
            if (attempt > 0 && !dm.popupOpen() && !dm.clickAdd()) break;
            fill = dm.fillDetails(label, value);
            used++;
            toast = dm.submitAndGetToast();
            String tl = toast == null ? "" : toast.toLowerCase();
            ok = tl.contains("saved") || tl.contains("success") || tl.contains("added") || tl.contains("updated");
            exists = tl.contains("exist") || tl.contains("already") || tl.contains("duplicate");
            if (ok || !exists) break;
            System.out.println("DenominationMaster: " + label + " / " + value + " already exists - trying the next one");
        }

        boolean fillOk = fill != null && fill.contains("Label=RM") && !fill.contains("(no");
        step(page, "Enter Denomination Label and Value (RM)", "Type the Denomination Label and the Value (RM) of a banknote",
                "Both boxes hold the typed values", fill + (used > 1 ? "  [" + (used - 1) + " earlier denomination(s) already existed]" : ""), fillOk ? "PASS" : "FAIL");

        String actual = toast == null || toast.isEmpty() ? "No toast appeared"
                : (ok ? toast : (exists ? "Still 'already exists' after " + used + " attempt(s): \"" + toast + "\"" : "Save not confirmed - the screen said: \"" + toast + "\""));
        step(page, "Click Submit and verify the success toast", "Click Submit; wait for the success toast",
                "A 'Record saved successfully.' toast", actual, ok ? "PASS" : "FAIL");

        // 5) list
        if (ok) {
            String row = dm.findInList(dm.lastLabel, dm.lastValue);
            boolean found = row != null && !row.isEmpty();
            step(page, "Check the list for the saved denomination", "Click Search and find the row with the saved label",
                    "The new denomination " + dm.lastLabel + " is listed",
                    found ? "Found: " + row : "Saved (toast confirmed) but " + dm.lastLabel + " was not found in the list (" + dm.listRowCount() + " row(s) shown)",
                    found ? "PASS" : "FAIL");
            addSummary("Listed row", found ? row : "Not located");
        } else if (dm.popupOpen()) {
            dm.cancelPopup();
        }
        addSummary("Denomination", dm.lastLabel + " = RM " + dm.lastValue);
        addSummary("Attempts", String.valueOf(used));
        addSummary("Result", ok ? toast : "Not confirmed (\"" + toast + "\")");
    }
}
