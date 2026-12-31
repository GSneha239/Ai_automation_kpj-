package com.kpj.tests.Billing_page;

import com.kpj.pages.Billing_page.PortedBillingScreen;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.assertions.PlaywrightAssertions;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Report plumbing for the converted Billing suites. One sign-in per class; each test reopens the screen from the menu.
 * PASS; FAIL = a check on the application did not hold; BLOCKED = an external prerequisite (data, access, open till);
 * SKIPPED = deliberately not run. An automation error is reported as FAIL and labelled as such.
 */
public abstract class PortedBillingTestBase<P extends PortedBillingScreen> extends ReadOnlyScenarioTestBase<P> {

    /** Thrown by a test that needs data this environment does not have. */
    protected static final class Blocked extends RuntimeException {
        Blocked(String reason) { super(reason); }
    }

    /** A test that is deliberately not run. */
    protected static final class Excluded extends RuntimeException {
        Excluded(String reason) { super(reason); }
    }

    protected interface Body { String run() throws Exception; }

    private final String id;
    private final String title;
    private int blockedCount;
    private final List<String> automationProblems = new ArrayList<>();

    protected PortedBillingTestBase(String id, String title) {
        super(id);
        this.id = id;
        this.title = title;
        useTemplateReport(title);
    }

    @BeforeAll
    static void assertionTimeout() { PlaywrightAssertions.setDefaultAssertionTimeout(15000); }

    @Override protected String reportTitle() { return title; }
    @Override protected String reportModule() { return "Billing"; }

    /** Runs after each test that reached the screen, whatever its result. */
    protected void afterCheck() { }

    protected static void is(boolean ok, String problem) { Assertions.assertTrue(ok, problem); }
    protected static void same(Object expected, Object actual, String problem) { Assertions.assertEquals(expected, actual, problem); }

    protected void check(String name, String steps, String expected, Body body) {
        String status, actual;
        boolean automation = false;
        if (!notReady.isEmpty()) {
            status = "SKIPPED";
            actual = "SKIPPED - " + notReady;
        } else {
            try {
                screen.openFresh();
                try {
                    actual = body.run();
                    status = "PASS";
                } finally {
                    afterCheck();
                }
            } catch (Excluded e) {
                status = "SKIPPED";
                actual = "SKIPPED - " + e.getMessage();
            } catch (Blocked | PortedBillingScreen.Unavailable e) {
                status = "BLOCKED";
                actual = "BLOCKED - " + e.getMessage();
            } catch (AssertionError e) {
                status = "FAIL";
                actual = "Application problem: " + trim(String.valueOf(e.getMessage()).replaceAll("\\s+", " "), 300);
                developerNote(name + ": " + e.getMessage());
            } catch (Throwable e) {
                automation = true;
                automationProblems.add(name);
                developerNote(name + ": " + e.getMessage());
                status = "FAIL";
                actual = "Automation error, not yet confirmed as an application defect: "
                        + trim(String.valueOf(e.getMessage()).replaceAll("\\s+", " "), 200);
            }
        }
        if ("FAIL".equals(status) && !automation) {
            String seen = actual.replace("Application problem: ", "");
            addKnownDefect(name + ": " + seen, seen, name, () -> "FAIL");
        }
        step(page, name, steps, expected, actual, status);
        if ("PASS".equals(status)) { pass++; return; }
        if ("SKIPPED".equals(status)) skipped++;
        else if ("FAIL".equals(status)) fail++;
        else blockedCount++;
        if (automation || "FAIL".equals(status)) Assertions.fail(name + ": " + actual);
        Assumptions.abort(actual);
    }

    @Override
    public void step(Page p, String name, String desc, String expected, String actual, String status) {
        if ("Read-only guard".equals(name)) {
            name = "Safety lock on saving";
            desc = "Confirm that nothing can be changed";
            expected = "Changes are locked";
            actual = "PASS".equals(status) ? "Safety lock confirmed" : "Safety lock could not be confirmed";
        } else if ("Login".equals(name)) {
            desc = "Sign in to DevHIS";
            if ("PASS".equals(status)) actual = "Signed in";
        }
        super.step(p, name, desc, expected, actual, status);
    }

    @Override
    public void addSummary(String key, String value) {
        if (key.startsWith("Developer findings") || key.equals("Failed API responses") || key.equals("Console errors") || key.equals("Blocked write calls")) {
            developerNote(key + ": " + value);
            return;
        }
        if (key.equals("Scenarios")) {
            super.addSummary("Automation problems (not application defects)", automationProblems.isEmpty() ? "none" : String.join("; ", automationProblems));
            value = (pass + fail + skipped + blockedCount) + " - PASS " + pass + " / FAIL " + fail + " / BLOCKED " + blockedCount + " / SKIPPED " + skipped;
        }
        super.addSummary(key, value);
    }

    private void developerNote(String text) {
        try {
            Files.writeString(reportDir.getParent().resolve(id + "-developer.txt"), LocalDate.now() + " | " + text + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.out.println("Could not write developer evidence: " + e.getMessage());
        }
    }
}
