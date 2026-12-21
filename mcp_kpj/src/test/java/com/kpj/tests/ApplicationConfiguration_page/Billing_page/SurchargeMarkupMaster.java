package com.kpj.tests.ApplicationConfiguration_page.Billing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.util.List;

// The page object is also named SurchargeMarkupMaster - referenced by its fully-qualified name.

/**
 * Application Configuration &gt; Billing &gt; <b>Surcharge Markup Master</b>.
 *
 * <ol>
 *   <li>Application Configuration &rarr; Billing &rarr; Surcharge Markup Master.</li>
 *   <li>Click <b>Add</b>.</li>
 *   <li>Enter a <b>Code</b> and a <b>Description</b> that are not in the list yet.</li>
 *   <li>Select the <b>Markup Type</b> (Emergency / Out of Office Hour / Holiday).</li>
 *   <li>Enter the <b>Markup %</b>.</li>
 *   <li>Click <b>Save</b> &rarr; success toast. Then Back and check the list.</li>
 * </ol>
 *
 * <p>WRITES one real surcharge markup. The code and description are checked against every Code/Description already in the list first
 * (and retried with new ones if the server still says they exist).</p>
 */
public class SurchargeMarkupMaster extends DevHisBase {

    private static final int MAX_ATTEMPTS = 20;
    // Holiday needs a From and To date ("Please enter the holiday From and To date!"), so the plain flow uses Emergency
    private static final String[] TYPES = {"Emergency"};
    private static final String[] NAMES = {"Night Surcharge", "Weekend Surcharge", "Public Holiday Surcharge", "After Hours Surcharge", "Urgent Care Surcharge"};

    public SurchargeMarkupMaster() { super("ApplicationConfig_Billing_SurchargeMarkupMaster"); }

    public static void main(String[] args) {
        SurchargeMarkupMaster t = new SurchargeMarkupMaster();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Application Configuration - Billing - Surcharge Markup Master", "Application Configuration > Billing > Surcharge Markup Master",
                "Add a surcharge markup: Add, enter a unique Code and Description, select the Markup Type, enter the Markup %, Save, verify the success toast and the list.");

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated; Patient Dashboard", "Logged in", "PASS");

        com.kpj.pages.ApplicationConfiguration_page.Billing_page.SurchargeMarkupMaster sm =
                new com.kpj.pages.ApplicationConfiguration_page.Billing_page.SurchargeMarkupMaster(page);

        boolean onScreen = sm.navigateViaMenu();
        if (!onScreen) addSummary("Menu offered", sm.lastMenu);
        List<String> existing = onScreen ? sm.existingValues() : List.of();
        step(page, "Open Surcharge Markup Master", "Click Application Configuration -> Billing -> Surcharge Markup Master",
                "The Surcharge Markup Master list is shown",
                onScreen ? "Opened " + page.url() + " (" + sm.listRowCount() + " row(s) drawn)" : "Did NOT reach the screen (" + page.url() + ") - see the menu dump",
                onScreen ? "PASS" : "FAIL");
        if (!onScreen) { addSummary("Result", "FAILED - screen not reached"); return; }

        boolean added = sm.clickAdd() && sm.waitForForm();
        step(page, "Click Add", "Click Add", "The Surcharge Markup add form opens",
                added ? "Add form open (" + page.url() + ")" : "The add form did NOT open (" + page.url() + ")", added ? "PASS" : "FAIL");
        if (!added) return;

        String stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyMMddHHmmss"));
        String code = "", desc = "", type = "", pct = "", toast = "";
        boolean ok = false, exists = false, fillOk = false;
        int used = 0;
        String fillText = "";
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            // unique: the run time (+ the attempt) is in both; also checked against what the list already holds
            code = "SM" + stamp.substring(2) + (attempt > 0 ? String.valueOf(attempt) : "");
            desc = NAMES[(int) ((System.currentTimeMillis() / 1000 + attempt) % NAMES.length)] + " " + stamp + (attempt > 0 ? "-" + attempt : "");
            for (int k = 0; k < 50 && (existing.contains(code.toUpperCase()) || existing.contains(desc.toUpperCase())); k++) { code += "X"; desc += "X"; }
            if (attempt > 0 && !sm.formOpen() && !(sm.clickAdd() && sm.waitForForm())) break;
            String cd = sm.enterCodeAndDescription(code, desc);
            type = sm.selectMarkupType(TYPES[(int) ((System.currentTimeMillis() / 1000 + attempt) % TYPES.length)]);
            pct = sm.enterPercentage(String.valueOf(10 + (int) (System.currentTimeMillis() / 1000 % 6) * 5));
            fillText = cd + " | Markup Type=" + type + " | Markup %=" + pct;
            fillOk = !fillText.contains("(no") && cd.contains("Code=" + code) && !type.isEmpty() && !type.startsWith("--") && !type.startsWith("(no") && !pct.isEmpty();
            used++;
            if (!fillOk) break;
            toast = sm.saveAndGetToast();
            String tl = toast == null ? "" : toast.toLowerCase();
            ok = tl.contains("saved") || tl.contains("success") || tl.contains("added") || tl.contains("updated");
            exists = tl.contains("exist") || tl.contains("already") || tl.contains("duplicate");
            if (ok || !exists) break;
            System.out.println("SurchargeMarkupMaster: " + code + " / " + desc + " already exists - changing the details");
        }

        step(page, "Enter Code, Description, Markup Type and Markup %", "Enter a unique Code and Description, select the Markup Type, enter the Markup %",
                "All four fields hold the entered values (the Code and Description are not in the list yet)",
                fillText + (used > 1 ? "  [details changed " + (used - 1) + "x after 'already exists']" : ""), fillOk ? "PASS" : "FAIL");
        if (!fillOk) { addSummary("Result", "FAILED - the form could not be filled: " + fillText); return; }

        String actual = toast == null || toast.isEmpty() ? "No toast appeared"
                : (ok ? toast : (exists ? "Still 'already exists' after " + used + " attempt(s): \"" + toast + "\"" : "Save not confirmed - the screen said: \"" + toast + "\""));
        step(page, "Click Save and verify the success toast", "Click Save; wait for the success toast", "A success toast such as 'Record saved successfully.'",
                actual, ok ? "PASS" : "FAIL");

        if (ok) {
            boolean back = sm.clickBack();
            String row = back ? sm.findRow(code) : "";
            boolean found = !row.isEmpty();
            step(page, "Check the list for the saved record", "Back on the list (the app returns there after saving, else click Back); find the row with the saved Code",
                    "The new Surcharge Markup " + code + " is listed",
                    !back ? "The list did not show (" + page.url() + ")" : (found ? "Found: " + row : "Saved (toast confirmed) but " + code + " was not found in the list"),
                    found ? "PASS" : "FAIL");
            addSummary("Listed row", found ? row : "Not located");
        }
        addSummary("Code", code);
        addSummary("Description", desc);
        addSummary("Markup Type", type);
        addSummary("Markup %", pct);
        addSummary("Result", ok ? toast : "Not confirmed (\"" + toast + "\")");
    }
}
