package com.kpj.tests.ApplicationConfiguration_page.MRD_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

// The page object is also named RequestReasonMaster — referenced by its fully-qualified name.

/**
 * Application Configuration &gt; MRD &gt; <b>Request Reason Master</b> ({@code #/RequestReasonMaster}) —
 * INLINE-ADD.
 *
 * <ol>
 *   <li>Open <b>Application Configuration</b> → <b>MRD</b> → <b>Request Reason Master</b>.</li>
 *   <li>Enter <b>Code*</b> and <b>Remark*</b>.</li>
 *   <li>Click <b>Submit</b>; the toast must be a SUCCESS message — any other message fails the step.</li>
 *   <li>Verify the submitted Code/Remark appear as a row in the screen's own data grid (filters the grid's
 *       Code column rather than scrolling its virtualized row list).</li>
 * </ol>
 */
public class RequestReasonMaster extends DevHisBase {

    public RequestReasonMaster() { super("ApplicationConfig_MRD_RequestReasonMaster"); }

    public static void main(String[] args) {
        RequestReasonMaster t = new RequestReasonMaster();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Application Configuration - MRD - Request Reason Master",
                "Application Configuration > MRD > Request Reason Master",
                "Add a Request Reason (inline-add): enter Code + Remark, Submit; wait for the success toast.");

        LoginPage loginPage = new LoginPage(page);
        loginPage.login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated; Patient Dashboard", "Logged in", "PASS");

        com.kpj.pages.ApplicationConfiguration_page.MRD_page.RequestReasonMaster rr =
                new com.kpj.pages.ApplicationConfiguration_page.MRD_page.RequestReasonMaster(page);

        // If the app serves a different screen, FAIL and say so plainly rather than filling leftover markup.
        boolean on = rr.navigateViaMenu();
        String landed = rr.currentScreen();
        String why = rr.showsCodeStoreLeftover()
                ? " - the app served the leftover generic commonmaster form (Code* + Store*) with NO Remark field"
                : "";
        step(page, "Open Request Reason Master screen",
                "Application Configuration -> MRD -> Request Reason Master",
                "The Request Reason Master screen (Code + Remark) is shown",
                on ? "Opened " + landed
                   : "WRONG PAGE - expected Request Reason Master but the app opened: " + landed + why
                     + " || " + rr.describeForm(),
                on ? "PASS" : "FAIL");
        if (!on) { addSummary("Result", "FAILED - the page is wrong: " + landed + why); return; }

        String formBefore = rr.fillDetails();
        boolean fillOk = formBefore.contains("Code=RR") && !formBefore.contains("(no field)");
        String formOffered = fillOk ? "" : " || form offered: " + rr.describeForm();
        String toast = rr.submitAndGetToast();

        // Step 3 is recorded AFTER Submit so it reports the Code/Remark that were really submitted (the page
        // object changes them and retries on "already exists") with the filled-form screenshot taken just
        // before that Submit.
        String details = rr.lastDetails;
        boolean detOk = details.contains("Code=RR") && !details.contains("(no field)");
        String detActual = details + (rr.submitAttempts > 1 ? "  [details changed " + (rr.submitAttempts - 1) + "x after 'already exists']" : "") + formOffered;
        if (rr.filledPng != null && rr.filledPng.length > 0) {
            step(rr.filledPng, "Enter Code and Remark", "Enter Code* (unique) and Remark*",
                    "Code and Remark are entered", detActual, detOk ? "PASS" : "FAIL");
        } else {
            step(page, "Enter Code and Remark", "Enter Code* (unique) and Remark*",
                    "Code and Remark are entered", detActual, detOk ? "PASS" : "FAIL");
        }
        String tl = toast == null ? "" : toast.toLowerCase();
        // The message itself is the assertion: ONLY a success toast passes.
        boolean ok = tl.contains("saved") || tl.contains("success") || tl.contains("added") || tl.contains("updated");
        String actual = toast == null || toast.isEmpty() ? "No toast appeared"
                : (ok ? toast : "WRONG MESSAGE - expected a success message but the app showed: \"" + toast + "\"");
        // Use the screenshot captured WHILE the toast was on screen — toastr fades before a step screenshot lands.
        if (rr.toastPng != null && rr.toastPng.length > 0) {
            step(rr.toastPng, "Click Submit & success toast", "Click Submit; wait for the success toast",
                    "A '... saved successfully' success toast is shown", actual, ok ? "PASS" : "FAIL");
        } else {
            step(page, "Click Submit & success toast", "Click Submit; wait for the success toast",
                    "A '... saved successfully' success toast is shown", actual, ok ? "PASS" : "FAIL");
        }

        // Verify the submitted Code/Remark actually appear as a row in the screen's own data grid (the grid
        // auto-refreshes right after save) - not just that a toast appeared.
        if (ok) {
            String gridCheck = rr.verifyInGrid(rr.lastCode, rr.lastRemark);
            boolean gridOk = gridCheck.startsWith("FOUND");
            step(page, "Verify entered data in the grid",
                    "Filter the grid's Code column by the submitted Code and confirm the row's Remark matches",
                    "A row with the submitted Code and Remark appears in the grid",
                    gridCheck, gridOk ? "PASS" : "FAIL");
        }

        addSummary("Code", rr.lastCode);
        addSummary("Remark", rr.lastRemark);
        addSummary("Route", "#/RequestReasonMaster (inline-add)");
        addSummary("Result", ok ? toast
                : "FAILED - the app did not show a success message: " + (toast == null || toast.isEmpty() ? "(no toast)" : "\"" + toast + "\""));
    }
}
