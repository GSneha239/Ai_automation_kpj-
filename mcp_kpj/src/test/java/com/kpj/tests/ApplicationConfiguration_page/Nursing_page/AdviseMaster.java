package com.kpj.tests.ApplicationConfiguration_page.Nursing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

// The page object is also named AdviseMaster — referenced by its fully-qualified name.

/**
 * Application Configuration &gt; Nursing &gt; <b>Advise Master</b> ({@code #/AdviseMaster}) — INLINE-ADD screen.
 *
 * <ol>
 *   <li>Open <b>Application Configuration</b> → <b>Nursing</b> → <b>Advise Master</b> (no Add button — the form
 *       is on the screen).</li>
 *   <li>Enter <b>Code*</b> and <b>Remark*</b> (both freshly generated so repeat runs never collide).</li>
 *   <li>Click <b>Submit</b> ({@code fnIUDCommonMaster}); wait for the success toast.</li>
 *   <li>Verify the submitted Code/Remark appear as a row in the screen's own data grid (filters the grid's
 *       Code column rather than scrolling its virtualized row list — confirmed live the grid auto-refreshes
 *       right after save).</li>
 * </ol>
 */
public class AdviseMaster extends DevHisBase {

    public AdviseMaster() { super("ApplicationConfig_Nursing_AdviseMaster"); }

    public static void main(String[] args) {
        AdviseMaster t = new AdviseMaster();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Application Configuration - Nursing - Advise Master",
                "Application Configuration > Nursing > Advise Master",
                "Add an Advise (inline-add): enter Code + Remark, Submit; wait for the success toast.");

        LoginPage loginPage = new LoginPage(page);
        loginPage.login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated; Patient Dashboard", "Logged in", "PASS");

        com.kpj.pages.ApplicationConfiguration_page.Nursing_page.AdviseMaster am =
                new com.kpj.pages.ApplicationConfiguration_page.Nursing_page.AdviseMaster(page);

        // If the app serves a different screen, FAIL and say so plainly rather than filling leftover markup.
        boolean on = am.navigateViaMenu();
        String landed = am.currentScreen();
        step(page, "Open Advise Master screen", "Application Configuration -> Nursing -> Advise Master",
                "The Advise Master screen (inline-add form) is shown",
                on ? "Opened " + landed : "WRONG PAGE - expected Advise Master but the app opened: " + landed,
                on ? "PASS" : "FAIL");
        if (!on) { addSummary("Result", "FAILED - wrong page opened: " + landed); return; }

        String details = am.fillDetails();
        boolean detOk = details.contains("Code=AD") && !details.contains("Remark=(no)");
        step(page, "Enter Code and Remark", "Enter Code* (unique) and Remark*",
                "Code and Remark are entered", details, detOk ? "PASS" : "FAIL");

        String toast = am.submitAndGetToast();
        String tl = toast == null ? "" : toast.toLowerCase();
        boolean ok = tl.contains("saved") || tl.contains("success") || tl.contains("added") || tl.contains("updated");
        String actual = toast == null || toast.isEmpty() ? "No toast appeared"
                : (ok ? toast : "Submit not confirmed - server returned: \"" + toast + "\"");
        // Use the screenshot captured WHILE the toast was on screen — toastr fades before a step screenshot lands.
        if (am.toastPng != null && am.toastPng.length > 0) {
            step(am.toastPng, "Click Submit & success toast", "Click Submit (fnIUDCommonMaster); wait for the success toast",
                    "A '... saved successfully' success toast is shown", actual, ok ? "PASS" : "FAIL");
        } else {
            step(page, "Click Submit & success toast", "Click Submit (fnIUDCommonMaster); wait for the success toast",
                    "A '... saved successfully' success toast is shown", actual, ok ? "PASS" : "FAIL");
        }

        // 4) Verify the submitted Code/Remark actually appear as a row in the screen's own data grid
        //    (the grid auto-refreshes right after save, confirmed live) - not just that a toast appeared.
        if (ok) {
            String gridCheck = am.verifyInGrid(am.lastCode, am.lastRemark);
            boolean gridOk = gridCheck.startsWith("FOUND");
            step(page, "Verify entered data in the grid",
                    "Filter the grid's Code column by the submitted Code and confirm the row's Remark matches",
                    "A row with the submitted Code and Remark appears in the grid",
                    gridCheck, gridOk ? "PASS" : "FAIL");
        }

        addSummary("Advise Code", am.lastCode);
        addSummary("Remark", am.lastRemark);
        addSummary("Route", "#/AdviseMaster (inline-add)");
        addSummary("Result", ok ? toast : (toast == null || toast.isEmpty() ? "Not confirmed" : toast));
    }
}
