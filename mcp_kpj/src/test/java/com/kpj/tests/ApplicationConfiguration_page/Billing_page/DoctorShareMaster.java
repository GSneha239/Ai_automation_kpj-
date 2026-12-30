package com.kpj.tests.ApplicationConfiguration_page.Billing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.ApplicationConfiguration_page.Billing_page.DoctorShareMaster.Share;
import com.kpj.pages.LoginPage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// The page object has the same simple name — referenced by its fully-qualified name.

/**
 * Application Configuration &gt; Billing &gt; <b>Doctor Share</b> — full flow.
 *
 * <p>Search services and doctors, check the Apply panel's validation, save a share by percentage and by amount,
 * reopen to prove it is stored, try invalid values in the grid rows, and try removing a share.</p>
 *
 * <p>SAVES REAL DATA on every run. It only changes ONE doctor who has no share, and puts that doctor back to 0 at
 * the end. Every other doctor's share is compared before and after. Selection: {@code -Dshare.policy=},
 * {@code -Dshare.group=} (the group should hold one service).</p>
 */
public class DoctorShareMaster extends DevHisBase {

    static final String POLICY = System.getProperty("share.policy", "SELFPAY / CASH CUSTOMER");
    static final String GROUP = System.getProperty("share.group", "Diagnostic Services");
    static final String SUB_GROUP = System.getProperty("share.subgroup", GROUP);

    private com.kpj.pages.ApplicationConfiguration_page.Billing_page.DoctorShareMaster ds;

    private final List<String> failed = new ArrayList<>();
    /** Every row as it was before the first Save. */
    private final Map<String, Share> baseline = new HashMap<>();
    private Share target;
    private boolean saved;

    public DoctorShareMaster() { super("ApplicationConfiguration_Billing_DoctorShare"); }

    public static void main(String[] args) {
        DoctorShareMaster t = new DoctorShareMaster();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() {
        try { run(); } finally { stop(); }
        org.junit.jupiter.api.Assertions.assertTrue(failed.isEmpty(), "Failed steps: " + failed);
    }

    private boolean check(String name, String desc, String expected, boolean pass, String actual) {
        step(name, desc, expected, actual, pass ? "PASS" : "FAIL");
        if (!pass) failed.add(name);
        return pass;
    }

    // ---- helpers -----------------------------------------------------------------------------------------------

    /** Pricing Policy + Group + Sub Group, Search, tick the service, Payable Type Doctor, Search. */
    private String load() {
        if (!ds.choose("tariffid", POLICY)) return problem("Pricing Policy could not be selected");
        if (!ds.choose("specializationid", GROUP)) return problem("Group could not be selected");
        if (!ds.choose("subspecializationid", SUB_GROUP)) return problem("Sub Group could not be selected");
        ds.searchServices();
        String service = ds.tickFirstService();
        if (service.isEmpty()) return problem("No service was listed");
        if (!ds.choose("payabletypeid", "Doctor")) return problem("Payable Type could not be selected");
        if (!ds.searchDoctors()) return problem("No doctor was listed");
        return service;
    }

    private String loadProblem = "";

    private String problem(String what) {
        loadProblem = what;
        return "";
    }

    private List<Share> targetRows() {
        List<Share> out = new ArrayList<>();
        for (Share s : ds.shares()) if (s.payableId == target.payableId) out.add(s);
        out.sort((a, b) -> a.classId - b.classId);
        return out;
    }

    private static String show(List<Share> rows) {
        StringBuilder b = new StringBuilder();
        for (Share s : rows) b.append(b.length() == 0 ? "" : "; ").append(s.className).append(": ").append(s.percentage).append("% = ").append(s.amount).append(" of ").append(s.rate);
        return b.toString();
    }

    private static boolean same(double a, double b) { return Math.abs(a - b) < 0.01; }

    /** Rows of OTHER doctors that differ from what was there before the first Save. */
    private int othersChanged() {
        int n = 0;
        for (Share s : ds.shares()) {
            if (s.payableId == target.payableId) continue;
            Share was = baseline.get(s.key());
            if (was == null || !same(was.percentage, s.percentage) || !same(was.amount, s.amount) || was.selected != s.selected) n++;
        }
        return n;
    }

    /** Never save unless only the test doctor differs. */
    private String guardedSave() {
        int n = othersChanged();
        if (n > 0) {
            check("Safety stop before Save", "Compare every other doctor before saving", "Only the test doctor is changed", false, n + " other rows are changed, so Save was not clicked");
            return "";
        }
        saved = true;
        return ds.save();
    }

    private static boolean success(String message) { return message.toLowerCase().contains("saved successfully"); }

    /** Save, reopen the screen and return the test doctor's stored rows (empty when it could not be reopened). */
    private List<Share> reopen() {
        for (int attempt = 1; attempt <= 2; attempt++) {
            if (!load().isEmpty()) return targetRows();
            addSummary("Reopen problem " + (++reopenProblems), loadProblem);
            ds.refresh();
        }
        return new ArrayList<>();
    }

    private int reopenProblems;

    /** The later sections need the doctor rows on screen. */
    private boolean listed() {
        if (!targetRows().isEmpty() || !reopen().isEmpty()) return true;
        return check("Doctor rows are listed", "Search the service and doctors again", "The rows are listed", false, loadProblem);
    }

    private Share pickTarget() {
        List<Share> all = ds.shares();
        for (Share s : all) {
            if (s.doctor.isEmpty() || s.rate <= 0 || !ds.inApplyList(s.payableId)) continue;
            boolean free = true;
            for (Share o : all) {
                if (o.payableId == s.payableId && (o.amount != 0 || o.percentage != 0)) free = false;
                // the grid filter matches part of a name, so the name must not be inside another doctor's name
                if (o.payableId != s.payableId && o.doctor.toLowerCase().contains(s.doctor.toLowerCase())) free = false;
            }
            if (free) return s;
        }
        return null;
    }

    // ---- flow --------------------------------------------------------------------------------------------------

    private void applyValidation() {
        ds.openApplyPanel();
        if (!check("Choose the doctor in Apply", "Open Apply and select " + target.doctor, "The doctor is selected", ds.chooseApplyDoctor(target.payableId), target.doctor)) return;

        String above = String.valueOf((int) target.rate + 100);
        String[][] bad = {{"%", "abc", "letters as a percentage"}, {"%", "-5", "a negative percentage"}, {"A", above, "an amount above the service rate"}, {"A", "abc", "letters as an amount"}};
        for (String[] b : bad) {
            String said = ds.apply(b[0].equals("%"), b[1]);
            List<Share> rows = targetRows();
            boolean unchanged = rows.stream().allMatch(s -> s.amount == 0 && s.percentage == 0);
            check("Apply refuses " + b[2], "Apply " + b[1], "A warning and no change", !said.isEmpty() && unchanged, (said.isEmpty() ? "No warning. " : said + ". ") + show(rows));
        }
    }

    /** Apply a value to the test doctor, save and check it is still there after reopening. */
    private boolean applyAndSave(boolean asPercentage, String value) {
        String what = asPercentage ? value + "%" : "amount " + value;
        ds.openApplyPanel();
        if (!ds.chooseApplyDoctor(target.payableId)) {
            return check("Choose the doctor in Apply", "Select " + target.doctor, "The doctor is selected", false, "Not selected, so Apply was not clicked");
        }
        String said = ds.apply(asPercentage, value);
        double v = Double.parseDouble(value);
        List<Share> rows = targetRows();
        boolean filled = !rows.isEmpty() && rows.stream().allMatch(s -> same(asPercentage ? s.percentage : s.amount, v));
        if (!check("Apply " + what, "Apply " + what + " for " + target.doctor, "Both rows of that doctor are filled and no one else changes", filled && othersChanged() == 0,
                show(rows) + ". Other rows changed: " + othersChanged() + (said.isEmpty() ? "" : ". " + said))) return false;

        String message = guardedSave();
        if (!check("Save " + what, "Click Save", "Doctor Share Saved Successfully", success(message), message.isEmpty() ? "No message" : message)) return false;

        rows = reopen();
        boolean kept = !rows.isEmpty() && rows.stream().allMatch(s -> same(asPercentage ? s.percentage : s.amount, v));
        return check(what + " is stored", "Search the same service and doctor again", "The saved share is shown and no one else changed", kept && othersChanged() == 0,
                (rows.isEmpty() ? "The screen could not be reopened: " + loadProblem : show(rows)) + ". Other rows changed: " + (rows.isEmpty() ? "-" : othersChanged()));
    }

    private void rowValidation() {
        if (!listed()) return;
        String first = targetRows().get(0).className;
        String second = targetRows().get(targetRows().size() - 1).className;
        String above = String.valueOf((int) target.rate + 100);

        if (!check("Open the doctor's rows", "Filter by " + target.doctor + " and click +", "The class rows open", ds.openDoctor(target.doctor), target.doctor)) return;

        // 1. amount above the service rate and a negative amount
        ds.typeInRow(first, false, above);
        ds.typeInRow(second, false, "-50");
        String message = guardedSave();
        List<Share> rows = reopen();
        if (rows.isEmpty()) { check("Reopen after invalid amounts", "Search again", "The rows are listed", false, "Could not reopen"); return; }
        check("Amount above the service rate is refused", first + " Share Amount " + above + ", then Save", "Not saved, a share cannot be more than the service rate",
                rows.get(0).amount <= rows.get(0).rate, "Stored " + rows.get(0).amount + " for a rate of " + rows.get(0).rate + ". " + message);
        check("Negative amount is refused", second + " Share Amount -50, then Save", "Not saved", rows.get(rows.size() - 1).amount >= 0,
                "Stored " + rows.get(rows.size() - 1).amount + ". " + message);

        // 2. percentage above 100 and letters
        if (!ds.openDoctor(target.doctor)) return;
        ds.typeInRow(first, true, "150");
        String shown = ds.typeInRow(second, false, "abc");
        check("Letters are refused in Share Amount", second + " Share Amount abc", "The letters are not accepted", !shown.equalsIgnoreCase("abc"), "The box shows \"" + shown + "\"");
        message = guardedSave();
        rows = reopen();
        if (rows.isEmpty()) { check("Reopen after invalid percentage", "Search again", "The rows are listed", false, "Could not reopen"); return; }
        check("Percentage above 100 is refused", first + " Share Percentage 150, then Save", "Not saved", rows.get(0).percentage <= 100,
                "Stored " + rows.get(0).percentage + "% = " + rows.get(0).amount + ". " + message);
    }

    private void removeShare() {
        if (!listed() || !applyAndSave(true, "10")) return;
        if (!ds.openDoctor(target.doctor)) return;
        for (Share s : targetRows()) ds.untickRow(s.className);
        String message = guardedSave();
        List<Share> rows = reopen();
        boolean removed = !rows.isEmpty() && rows.stream().allMatch(s -> s.amount == 0 && s.percentage == 0);
        check("Unticking a doctor removes the share", "Untick Isselected on both rows, then Save", "The doctor has no share after reopening", removed,
                (rows.isEmpty() ? "Could not reopen" : show(rows)) + ". " + message);
    }

    /** Put the test doctor back to 0, whatever happened above. */
    private void restore() {
        if (!saved || target == null) return;
        List<Share> rows = new ArrayList<>();
        try {
            if (ds.open() && !load().isEmpty() && ds.openDoctor(target.doctor)) {
                for (Share s : targetRows()) ds.typeInRow(s.className, true, "0");
                guardedSave();
                rows = reopen();
            }
        } catch (RuntimeException e) {
            addSummary("Restore error", e.getMessage());
        }
        boolean back = !rows.isEmpty() && rows.stream().allMatch(s -> s.amount == 0 && s.percentage == 0);
        check("Test doctor is put back to 0", "Set both rows of " + target.doctor + " to 0 and Save", "Share is 0 and no one else changed", back && othersChanged() == 0,
                rows.isEmpty() ? "CHECK BY HAND: could not restore " + target.doctor : show(rows) + ". Other rows changed: " + othersChanged());
    }

    @Override
    protected void body() {
        meta("Application Configuration - Billing - Doctor Share", "Application Configuration > Billing > Doctor Share",
                "Full flow with real saves: search, apply, save, reopen, invalid values, remove. Policy " + POLICY + ", group " + GROUP + ".");

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated", "Logged in", "PASS");

        ds = new com.kpj.pages.ApplicationConfiguration_page.Billing_page.DoctorShareMaster(page);
        if (!check("Open Doctor Share from the menu", "Application Configuration > Billing > Doctor Share", "The screen opens", ds.open(), page.url())) return;

        String warn = ds.searchServicesWithoutSelection();
        check("Search needs Pricing Policy and Group", "Click Search with nothing selected", "A warning is shown", warn.toLowerCase().contains("select"), warn.isEmpty() ? "No warning" : warn);

        String service = load();
        if (!check("List services and doctors", POLICY + ", " + GROUP + ", " + SUB_GROUP + ", Search, tick the service, Payable Type Doctor, Search",
                "A service and its doctors are listed", !service.isEmpty(), service.isEmpty() ? "No service or no doctor listed" : service + ", " + ds.shares().size() + " doctor rows")) return;
        if (!check("Only one service is used", "Count the services", "The group holds one service, so Save touches only it", ds.serviceCount() == 1, ds.serviceCount() + " services")) return;

        for (Share s : ds.shares()) baseline.put(s.key(), s);
        target = pickTarget();
        if (!check("Find a doctor without a share", "Look for a doctor whose share is 0", "One is found", target != null, target == null ? "Every doctor already has a share" : target.doctor)) return;
        addSummary("Service", service);
        addSummary("Test doctor", target.doctor);

        try {
            applyValidation();
            applyAndSave(true, "10");
            if (listed()) applyAndSave(false, "25");
            rowValidation();
            removeShare();
        } finally {
            restore();
            addSummary("Result", failed.isEmpty() ? "All steps passed" : "Failed: " + String.join("; ", failed));
        }
    }
}
