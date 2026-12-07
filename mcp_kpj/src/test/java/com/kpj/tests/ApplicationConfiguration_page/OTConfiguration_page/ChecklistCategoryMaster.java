package com.kpj.tests.ApplicationConfiguration_page.OTConfiguration_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

// The page object is also named ChecklistCategoryMaster — referenced by its fully-qualified name.

/**
 * Application Configuration &gt; OT Configuration &gt; <b>Checklist Category Master</b>.
 *
 * <ol>
 *   <li>Login (shared {@link LoginPage}, on an OPD counter so the menu exists).</li>
 *   <li>Open <b>Application Configuration</b> → <b>OT Configuration</b> → <b>Checklist Category Master</b>.</li>
 *   <li>Enter the <b>Code</b> and the <b>Remark</b>.</li>
 *   <li>Enter the <b>MIMS GUID</b> and <b>MIMS Description</b>.</li>
 *   <li>Select the <b>MIMS Type</b>.</li>
 *   <li>Click <b>Submit</b> → verify the success toast.</li>
 * </ol>
 *
 * <p>The Code is generated per run, since configuration screens reject a duplicate. Pin one with
 * {@code -Dcode=}.</p>
 *
 * <p>The requested steps do not mention Add; the flow clicks it only if the form is not already on screen
 * and says which it found.</p>
 *
 * <p>&#9888; A successful run CREATES a REAL checklist category in the target environment.</p>
 */
public class ChecklistCategoryMaster extends DevHisBase {

    /** DevHIS only builds the nav menu for an outpatient counter. Override with {@code -Dcounter=}. */
    public static final String COUNTER_FOR_MENU = "OPD-B-01";

    public ChecklistCategoryMaster() { super("ApplicationConfiguration_OTConfiguration_ChecklistCategoryMaster"); }

    public static void main(String[] args) {
        ChecklistCategoryMaster t = new ChecklistCategoryMaster();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Application Configuration - OT Configuration - Checklist Category Master", "Application Configuration > OT Configuration > Checklist Category Master",
                "&#9888; Creates a REAL checklist category: enter Code and Remark, then Submit.");

        String counter = System.getProperty("counter", COUNTER_FOR_MENU);
        String pinnedCode = System.getProperty("code", "");
        String pinnedRemark = System.getProperty("remark", "");
        String pinnedMimsGuid = System.getProperty("mimsguid", "");
        String pinnedMimsDesc = System.getProperty("mimsdesc", "");
        // Distinct from the remark on purpose: the form carries two description boxes, and identical
        // values would hide one being written into the other.

        new LoginPage(page).login(BASE, USER, PASS, counter);
        step("Login", USER + " login (counter " + counter + ")",
                "Authenticated; Patient Dashboard with the navigation menu", "Logged in", "PASS");

        com.kpj.pages.ApplicationConfiguration_page.OTConfiguration_page.ChecklistCategoryMaster tor =
                new com.kpj.pages.ApplicationConfiguration_page.OTConfiguration_page.ChecklistCategoryMaster(page);

        // 1) Navigate
        boolean rendered = tor.navigateViaMenu(BASE);
        if (!rendered) addSummary("OT Configuration submenu offered", tor.lastMenu);
        step(page, "Open Checklist Category Master screen",
                "Click Application Configuration -> OT Configuration -> Checklist Category Master",
                "The Checklist Category Master screen is shown",
                rendered ? "Opened " + page.url()
                           + (tor.lastRoute.isEmpty() ? "" : " (menu route " + tor.lastRoute + ")")
                         : "Did NOT reach the screen (" + page.url() + ") — see the OT Configuration submenu dump",
                rendered ? "PASS" : "FAIL");
        if (!rendered) { addSummary("Result", "FAILED — screen not reached"); return; }

        addSummary("List screen controls", tor.describeControls());
        addSummary("Add", tor.openFormIfNeeded());
        String formControls = tor.describeControls();
        addSummary("Form controls", formControls);

        // The form that actually opened may only carry Code (+ maybe Store) — no Remark, no MIMS
        // GUID/Description, no MIMS Type. Rather than mechanically fail once per missing field, stop here
        // and report it as the one real problem it is: the app opens the wrong (an incomplete) page.
        // Nothing is entered anywhere on a form already known to be wrong.
        if (!tor.hasExpectedFields()) {
            step(page, "Form has the expected fields", "Check for Remark / MIMS GUID / MIMS Description before entering anything",
                    "The form carries Code, Remark, MIMS GUID, MIMS Description and MIMS Type",
                    "FAILS — opens the WRONG (an incomplete) page: Remark/MIMS fields are missing. "
                        + "Form controls: " + formControls,
                    "FAIL");
            addSummary("Result", "FAILED — wrong/incomplete page (Remark/MIMS fields missing)");
            return;
        }

        // 2)-5) Code + Remark, MIMS GUID + Description, MIMS Type, Submit — a pinned -Dcode= is tried once
        // as given; an auto-generated code is retried with a freshly regenerated stamp on "already exists"
        // (this screen's own configuration masters reject a duplicate, and a 5-digit stamp drawn from a
        // 100,000-value range collides often enough across the long history of runs against the same
        // environment).
        final int MAX_ATTEMPTS = pinnedCode.isEmpty() ? 5 : 1;
        String code = "", remark = "", mimsGuid = "", mimsDesc = "", entry = "", mims = "", mimsType = "", toast = "";
        boolean entered = false, mimsOk = false, typeOk = false, ok = false;
        int used = 0;
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            used++;
            String stamp = String.format("%05d", Math.abs((System.nanoTime() + attempt * 104729L) % 100000));
            code = !pinnedCode.isEmpty() ? pinnedCode : "CCM" + stamp;
            remark = !pinnedRemark.isEmpty() ? pinnedRemark : "Auto checklist category " + stamp;
            mimsGuid = !pinnedMimsGuid.isEmpty() ? pinnedMimsGuid : "GUID-" + stamp;
            mimsDesc = !pinnedMimsDesc.isEmpty() ? pinnedMimsDesc : "Auto MIMS description " + stamp;

            entry = tor.enterDetails(code, remark);
            entered = tor.detailsEntered(code, remark);
            mims = tor.enterMims(mimsGuid, mimsDesc);
            mimsOk = tor.mimsEntered(mimsGuid, mimsDesc);
            mimsType = tor.selectMimsType();
            typeOk = tor.mimsTypeSelected();

            toast = tor.submitAndGetToast();
            ok = com.kpj.pages.ApplicationConfiguration_page.OTConfiguration_page.ChecklistCategoryMaster.isSuccess(toast);
            String tl = toast == null ? "" : toast.toLowerCase();
            boolean exists = tl.contains("already") || tl.contains("exist");
            if (ok || !exists) break;
            System.out.println("ChecklistCategoryMaster: attempt " + used + " code=" + code + " — \"" + toast + "\" — regenerating and retrying");
        }

        step(page, "Enter code and remark",
                "Enter the Code " + code + " and the Remark " + remark,
                "Both are entered",
                (entered
                    ? "PASSES because each box accepted its own value and read it back: " + entry
                    : "FAILS because a value did not land in its own field: " + entry)
                    + (used > 1 ? "  [code regenerated " + (used - 1) + "x after 'already exists']" : ""),
                entered ? "PASS" : "FAIL");

        step(page, "Enter MIMS GUID and MIMS Description",
                "Enter the MIMS GUID " + mimsGuid + " and the MIMS Description",
                "Both are entered",
                (mimsOk
                    ? "PASSES because each MIMS box read back its own value, and neither took the "
                      + "record's own Remark — the form carries two description boxes: " + mims
                    : "FAILS because a MIMS value did not land in its own field: " + mims),
                mimsOk ? "PASS" : "FAIL");

        step(page, "Select MIMS Type", "Select the MIMS Type",
                "A MIMS type is selected",
                (typeOk
                    ? "PASSES because the MIMS Type dropdown holds the choice: " + mimsType
                    : "FAILS because no MIMS type could be selected: " + mimsType),
                typeOk ? "PASS" : "FAIL");

        boolean noMessage = !ok && toast != null && toast.toLowerCase().contains("message not found");
        boolean inList = tor.codeInList(code, remark);
        addSummary("List check", tor.lastListCheck);

        String actual = toast == null || toast.isEmpty()
                ? "No message appeared — " + tor.lastSaveDiagnostics
                  + (inList ? " BUT the record IS in the list, so the save worked silently." : "")
                : (ok ? toast
                      : noMessage
                        ? (inList
                            ? "DEFECT: the record IS created (it is in the list) but the toast reads \""
                              + toast + "\" instead of a success message — the screen's result code has no "
                              + "text in the message master."
                            : "Submit answered \"" + toast + "\" and the record is NOT in the list. "
                              + tor.lastListCheck)
                        : "Submit not confirmed — server returned: \"" + toast + "\"");
        // A message containing "undefined" FAILS the step, even though the save goes through: the record
        // identifier is never substituted into the template, so the user is told "undefined" was saved.
        boolean malformed = toast != null && toast.toLowerCase().contains("undefined");
        step(page, "Click Submit & success toast", "Click Submit; wait for the success toast",
                "'... saved successfully' toast",
                (ok ? "PASSES because the screen answered with a success message: " : "FAILS — ") + actual
                    + (malformed
                        ? "  ||  THE MESSAGE IS MALFORMED: it reads \"" + toast + "\", so the screen "
                          + "cannot name what it saved. The step FAILS on the message: a confirmation "
                          + "that names no record is not a valid confirmation, even though the record "
                          + "itself is written."
                        : ""),
                (ok && !malformed) ? "PASS" : "FAIL");

        step(page, "Verify the checklist category was created", "Look for " + code + " in the list",
                "The new checklist category is listed",
                (inList
                    ? "PASSES because the saved record — the code AND its remark — was found in the "
                      + "list: " + tor.lastListCheck
                    : "FAILS because the saved record could not be found in the list. " + tor.lastListCheck),
                inList ? "PASS" : "FAIL");

        addSummary("Code / Remark", code + " / " + remark);
        addSummary("MIMS GUID / Description", tor.lastMims);
        addSummary("MIMS Type", tor.lastMimsType);
        addSummary("Result", ok ? toast : "Not confirmed (\"" + toast + "\")");
    }
}
