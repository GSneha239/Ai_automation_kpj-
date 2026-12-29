package com.kpj.tests.AncillaryServices_page.Linen_page;

import com.kpj.pages.AncillaryServices_page.Linen_page.LinenItemMasterPage;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Ancillary Services &gt; Linen &gt; Linen Item Master - non-destructive checks only.
 *
 * <p>One sign-in and one visit to the screen for the whole class. The tests run in order and each carries on from where
 * the one before left off: list, then the Add form, then the charges grid. Save is never pressed. Charges added to the
 * grid stay in the browser and are discarded when it closes.</p>
 *
 * <p>Report statuses: FAIL means the application behaved wrongly. A check that could not run because of the automation
 * is reported BLOCKED as an "automation problem" and still fails the Maven run.</p>
 */
public class LinenItemMaster extends ReadOnlyScenarioTestBase<LinenItemMasterPage> {

    private static final String GROUP = "item.ItemGroupId";
    private static final String SUB_GROUP = "item.ItemCategoryId";
    private static final String ITEM_CLASS = "item.ItemClassId";
    private static final String CATEGORY = "CategoryList.linencategoryid";
    private static final String[][] DROPDOWNS = {{"Item Group", GROUP}, {"Item Sub Group", SUB_GROUP}, {"Item Class", ITEM_CLASS},
            {"Purchase UOM", "item.PurchaseUOMId"}, {"Stocking UOM", "item.StockingUOMId"}, {"Selling UOM", "item.SellingUOMId"}};
    private static final String[] MANDATORY = {"Code", "Item Name", "Item Group", "Item Sub Group", "Item Class",
            "Purchase UOM", "Stocking UOM", "Selling UOM"};

    private int blocked;
    private int automationProblems;
    private int pageLoads;
    private boolean listOpen;
    private boolean formOpen;
    private String category = "";

    public LinenItemMaster() {
        super("AncillaryServices_Linen_LinenItemMaster");
        useTemplateReport("Ancillary Services > Linen > Linen Item Master");
    }

    @Override protected LinenItemMasterPage createScreen(Page page) { return new LinenItemMasterPage(page); }
    @Override protected String reportTitle() { return "Ancillary Services > Linen > Linen Item Master"; }
    @Override protected String reportModule() { return "Ancillary Services - Linen"; }
    @Override protected String reportNote() { return "Screen, form and charges checks. Nothing is saved."; }
    @Override protected String dataSummary() { return "nothing was saved or changed"; }
    @Override protected String readOnlyNote() { return "Save is never pressed and write requests are blocked"; }

    // ---- report ------------------------------------------------------------

    @Override
    public void step(Page p, String name, String desc, String expected, String actual, String status) {
        if ("Read-only guard".equals(name)) {
            name = "Safety lock on saving";
            desc = "Confirm that nothing can be saved";
            expected = "Saving is locked";
            actual = "PASS".equals(status) ? "Safety lock confirmed" : "Safety lock could not be confirmed";
        } else if ("Login".equals(name)) {
            desc = "Sign in to DevHIS";
            if ("PASS".equals(status)) actual = "Signed in";
        }
        super.step(p, name, desc, expected, actual, status);
    }

    /** Technical evidence goes to a separate developer file, not the business report. */
    @Override
    public void addSummary(String key, String value) {
        if (key.startsWith("Developer findings") || key.equals("Blocked write calls")
                || key.equals("Failed API responses") || key.equals("Console errors")) {
            developerNote(key + ": " + value);
            return;
        }
        if (key.equals("Scenarios")) {
            super.addSummary("Page reloads during the run", String.valueOf(pageLoads));
            value = (pass + fail + skipped + blocked) + " - PASS " + pass + " / FAIL " + fail + " / BLOCKED " + blocked
                    + " (automation problems " + automationProblems + ") / SKIPPED " + skipped;
        }
        super.addSummary(key, value);
    }

    private void developerNote(String text) {
        try {
            Files.writeString(reportDir.getParent().resolve("Linen_Item_Master-developer.txt"),
                    LocalDate.now() + " | " + text + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.out.println("Could not write developer evidence: " + e.getMessage());
        }
    }

    // ---- plumbing ----------------------------------------------------------

    /** Run one check and record one report row. */
    private void check(String name, String steps, String expected, Check c) {
        String status, actual;
        if (!notReady.isEmpty()) {
            status = "SKIPPED";
            actual = "SKIPPED - " + notReady;
        } else {
            try {
                String[] r = c.run();
                status = r[0];
                actual = r[1];
            } catch (Throwable e) {
                automationProblems++;
                developerNote(name + ": " + trim(String.valueOf(e.getMessage()).replaceAll("\\s+", " "), 900));
                status = "BLOCKED";
                actual = "BLOCKED - automation problem, not an application defect. Details are in the developer file.";
            }
        }
        step(page, name, steps, expected, actual, status);
        if ("PASS".equals(status)) { pass++; return; }
        if ("SKIPPED".equals(status)) { skipped++; Assumptions.abort(actual); }
        if ("FAIL".equals(status)) fail++;
        else blocked++;
        if (actual.contains("automation problem") || "FAIL".equals(status)) Assertions.fail(name + ": " + actual);
        Assumptions.abort(actual);
    }

    private static String[] blockedBy(String reason) { return new String[]{"BLOCKED", "BLOCKED - " + reason}; }
    private static String[] verdict(boolean ok, String good, String bad) { return ok ? passed(good) : defect(bad); }
    private static final String NO_FORM = "the item form did not open";

    // ==== list ====================================================================

    @Test @Order(1)
    void opensTheScreen() {
        check("Linen Item Master opens from the menu", "Open Ancillary Services, Linen, Linen Item Master",
                "The list screen opens and its data request succeeds", () -> {
                    page.onLoad(p -> pageLoads++);      // counts full reloads from here on
                    listOpen = screen.openList();
                    return verdict(listOpen && screen.lastListStatus == 200, "The list opened",
                            listOpen ? "The list request answered " + screen.lastListStatus : "The screen did not open");
                });
    }

    @Test @Order(2)
    void listShowsColumnsAndControls() {
        check("The list shows its columns and controls", "Review the list screen",
                "Item Code, Item Name, Item Group, Item Category, Status and Edit columns, search boxes and an Add button", () -> {
                    if (!listOpen) return blockedBy("the list screen did not open");
                    List<String> missing = new ArrayList<>();
                    for (String c : new String[]{"Item Code", "Item Name", "Item Group", "Item Category", "Status", "Edit"}) {
                        if (!screen.hasColumn(c)) missing.add(c + " column");
                    }
                    for (String c : new String[]{"Item Name", "Item Group", "Item Category", "Status"}) {
                        if (!screen.hasColumnFilter(c)) missing.add(c + " search box");
                    }
                    if (!screen.addItemButton().isVisible()) missing.add("Add button");
                    return verdict(missing.isEmpty(), "All columns, search boxes and the Add button are shown",
                            "Missing: " + String.join(", ", missing));
                });
    }

    // ==== item form ===============================================================

    @Test @Order(3)
    void addOpensTheForm() {
        check("Add opens the item form", "Press Add", "Item Details and Charges Details tabs are shown", () -> {
            if (!listOpen) return blockedBy("the list screen did not open");
            formOpen = screen.openAddForm();
            return verdict(formOpen && screen.tab("Charges Details").isVisible(), "Both tabs are shown", "A tab is missing");
        });
    }

    @Test @Order(4)
    void fieldsAndMandatoryMarks() {
        check("Fields and mandatory marks are shown", "Review the Item Details tab",
                "Each field has its label, and mandatory fields have an asterisk", () -> {
                    if (!formOpen) return blockedBy(NO_FORM);
                    List<String> problems = new ArrayList<>();
                    for (String c : MANDATORY) {
                        if (!screen.hasLabel(c)) problems.add(c + " is missing");
                        else if (!screen.isMarkedMandatory(c)) problems.add(c + " has no asterisk");
                    }
                    for (String c : new String[]{"Purchase To Stock Conversion Factor", "Stocking To Sale Conversion Factor", "Remark"}) {
                        if (!screen.hasLabel(c)) problems.add(c + " is missing");
                    }
                    return verdict(problems.isEmpty(), "All labels and mandatory marks are shown", String.join(", ", problems));
                });
    }

    @Test @Order(5)
    void captionsAreSpeltCorrectly() {
        check("Field labels are spelt correctly", "Read the Therapeutic Class label", "The label reads Therapeutic Class", () -> {
            if (!formOpen) return blockedBy(NO_FORM);
            if (screen.hasLabel("Therapeutic Class")) return passed("Spelt correctly");
            if (screen.hasLabel("Therauptic Class")) return defect("The label reads 'Therauptic Class'");
            return blockedBy("the label was not on the form");
        });
    }

    @Test @Order(6)
    void dropdownsShowChoices() {
        check("Dropdowns open and show choices", "Open each item dropdown", "Every dropdown shows choices", () -> {
            if (!formOpen) return blockedBy(NO_FORM);
            List<String> empty = new ArrayList<>();
            for (String[] d : DROPDOWNS) if (screen.shownChoices(d[1]) == 0) empty.add(d[0]);
            return verdict(empty.isEmpty(), "All six dropdowns show choices", "No choices in: " + String.join(", ", empty));
        });
    }

    @Test @Order(7)
    void valuesStayWhenSwitchingTabs() {
        check("Values are kept when switching tabs", "Fill in details, open Charges Details and return",
                "The entered values are unchanged", () -> {
                    if (!formOpen) return blockedBy(NO_FORM);
                    screen.textBox("Code").fill("QATEMP");
                    screen.textBox("Item Name").fill("QA TEMPORARY LINEN");
                    String group = screen.choose(GROUP, "Others (Non-inventory)");
                    String itemClass = screen.choose(ITEM_CLASS, "");
                    screen.openChargesDetails();
                    screen.openItemDetails();
                    boolean kept = screen.textBox("Code").inputValue().equals("QATEMP")
                            && screen.textBox("Item Name").inputValue().equals("QA TEMPORARY LINEN")
                            && screen.selected(GROUP).equals(group) && screen.selected(ITEM_CLASS).equals(itemClass);
                    return verdict(kept, "All entered values were kept", "A value changed after switching tabs");
                });
    }

    // ==== charges =================================================================

    @Test @Order(8)
    void chargesAcceptsNumbers() {
        check("Charges accepts numbers", "Type 10, then 10.50, in Charges", "Both amounts are kept as typed", () -> {
            if (!formOpen) return blockedBy(NO_FORM);
            screen.openChargesDetails();
            screen.typeCharge("10");
            String whole = screen.chargeBox().inputValue();
            screen.typeCharge("10.50");
            String decimal = screen.chargeBox().inputValue();
            return verdict(whole.equals("10") && decimal.equals("10.50"), "10 and 10.50 were kept",
                    "The box holds '" + whole + "' and '" + decimal + "'");
        });
    }

    @Test @Order(9)
    void chargesRejectsOtherCharacters() {
        check("Charges does not accept letters or a minus sign", "Type -5abc in Charges", "Only 5 remains", () -> {
            if (!formOpen) return blockedBy(NO_FORM);
            screen.openChargesDetails();
            screen.typeCharge("-5abc");
            String held = screen.chargeBox().inputValue();
            return verdict(held.equals("5"), "Only 5 remained", "The box holds '" + held + "'");
        });
    }

    @Test @Order(10)
    void categoryIsRequired() {
        check("A charge without a category is refused", "Enter an amount and press Add", "Please Select Category Name!", () -> {
            if (!formOpen) return blockedBy(NO_FORM);
            screen.openChargesDetails();
            int before = screen.chargeRows().size();
            screen.typeCharge("10");
            screen.pressAdd();
            boolean told = screen.messageShown("Please Select Category Name");
            boolean unchanged = screen.chargeRows().size() == before;
            return verdict(told && unchanged, "The message was shown and no charge was added",
                    (told ? "" : "The expected message was not shown. ") + (unchanged ? "" : "A charge was added."));
        });
    }

    @Test @Order(11)
    void amountIsRequired() {
        check("A charge without an amount is refused", "Choose a category and press Add", "Please Select Charges!", () -> {
            if (!formOpen) return blockedBy(NO_FORM);
            screen.openChargesDetails();
            int before = screen.chargeRows().size();
            category = screen.choose(CATEGORY, "Bed Linen");
            if (category.isEmpty()) return blockedBy("no charge category is set up in this environment");
            screen.chargeBox().fill("");
            screen.pressAdd();
            boolean told = screen.messageShown("Please Select Charges");
            boolean unchanged = screen.chargeRows().size() == before;
            return verdict(told && unchanged, "The message was shown and no charge was added",
                    (told ? "" : "The expected message was not shown. ") + (unchanged ? "" : "A charge was added."));
        });
    }

    @Test @Order(12)
    void addedChargeIsListed() {
        check("An added charge is listed", "Choose a category, enter 10 and press Add", "The charge appears in the grid", () -> {
            if (!formOpen) return blockedBy(NO_FORM);
            screen.openChargesDetails();
            category = screen.choose(CATEGORY, "Bed Linen");
            if (category.isEmpty()) return blockedBy("no charge category is set up in this environment");
            screen.typeCharge("10");
            screen.pressAdd();
            List<String> rows = screen.chargeRows();
            return verdict(rows.size() == 1 && rows.get(0).contains(category) && rows.get(0).contains("10"),
                    "Listed: " + rows, "The grid shows: " + rows);
        });
    }

    @Test @Order(13)
    void listedChargeCanBeModified() {
        check("A listed charge can be modified", "Press View on the row, change the amount to 15 and press Modify",
                "The same row shows 15", () -> {
                    if (!formOpen) return blockedBy(NO_FORM);
                    screen.openChargesDetails();
                    if (screen.chargeRows().isEmpty()) return blockedBy("there is no charge row to modify");
                    screen.viewFirstCharge();
                    screen.typeCharge("15");
                    screen.pressModify();
                    List<String> rows = screen.chargeRows();
                    return verdict(rows.size() == 1 && rows.get(0).contains("15"), "The row now shows 15", "The grid shows: " + rows);
                });
    }
}
