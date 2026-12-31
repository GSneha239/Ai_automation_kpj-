package com.kpj.tests.ApplicationConfiguration_page.Equipment_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.ApplicationConfiguration_page.Equipment_page.EquipmentItemMasterPage;
import com.kpj.pages.LoginPage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Application Configuration &gt; Equipment &gt; <b>Equipment Item Master</b>.
 *
 * <p>Login comes from {@code DEVHIS_USER} / {@code DEVHIS_PASS}, the address from the framework ({@code DEVHIS_URL}).
 * Search, open, tab, validation and Back checks never save. The save checks run only when a record is named:</p>
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.ApplicationConfiguration_page.Equipment_page.EquipmentItemMaster" -Ddevhis.postrun=off
 *   add  "-Dequip.item=ITEMCODE"  (or set EQUIP_ITEM) to also save: it changes Power, adds one functional checklist row,
 *   removes that row and puts Power back. Name a record that is safe to edit.
 * </pre>
 */
public class EquipmentItemMaster extends DevHisBase {

    private EquipmentItemMasterPage screen;
    private final List<String> evidence = new ArrayList<>();
    private final List<String> notes = new ArrayList<>();
    private int pass, fail, blocked, skipped;
    private final String stamp = String.valueOf(System.currentTimeMillis() % 1000000);

    public EquipmentItemMaster() { super("ApplicationConfig_Equipment_ItemMaster"); }

    public static void main(String[] args) {
        EquipmentItemMaster t = new EquipmentItemMaster();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    private interface Check { String[] run() throws Exception; }

    private void check(String title, String desc, String expected, Check c) {
        String status, actual;
        try {
            screen.blockAllWrites();
            String[] r = c.run();
            status = r[0];
            actual = r[1];
        } catch (Throwable e) {
            status = "BLOCKED";
            actual = "The automation could not complete this check; see the technical evidence.";
            evidence.add(title + " | " + e);
        } finally {
            screen.blockAllWrites();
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
    private static String[] skip(String why) { return new String[]{"SKIPPED", why}; }

    @Override
    protected void body() {
        String target = System.getProperty("equip.item", System.getenv().getOrDefault("EQUIP_ITEM", "")).trim();
        meta("Application Configuration - Equipment - Equipment Item Master", "Application Configuration > Equipment > Equipment Item Master",
                target.isEmpty() ? "No record was named for editing, so this run saves nothing."
                        : "This run SAVES data on the record " + target + " only, and puts it back as it was.");
        if (blank(System.getenv("DEVHIS_USER")) || blank(System.getenv("DEVHIS_PASS"))) {
            record("Test configuration", "Read the login from the environment", "Login details are set",
                    "DEVHIS_USER and DEVHIS_PASS must be set. Login was not attempted.", "BLOCKED");
            return;
        }
        System.setProperty("devhis.cred.fallbacks", ",");

        screen = new EquipmentItemMasterPage(page);
        new LoginPage(page).login(BASE, USER, PASS);
        screen.installWriteGuard();
        if (!screen.writeGuardVerified()) {
            record("Write protection", "Confirm unwanted saves are stopped", "Protection is active",
                    "The protection could not be confirmed, so nothing else was run.", "BLOCKED");
            return;
        }

        List<Map<String, Object>> all = new ArrayList<>();
        check("Screen opens from the menu", "Open Application Configuration, Equipment, Equipment Item Master", "The screen opens with its records", () -> {
            screen.openList();
            all.addAll(screen.records());
            return result(!all.isEmpty(), "Opened with " + all.size() + " records.");
        });
        if (all.isEmpty()) { finish(); return; }

        listChecks(all);
        String sample = target.isEmpty() || find(all, target) == null ? String.valueOf(all.get(0).get("code")) : target;
        recordChecks(sample, find(all, sample));
        saveChecks(target, find(all, target));
        finish();
    }

    // ---- list ------------------------------------------------------------------

    private void listChecks(List<Map<String, Object>> all) {
        check("List columns", "Look at the column headings", "Item Code, Item Name, Item Group, Item Category, Status and Edit are shown", () -> {
            screen.openList();
            String h = screen.columnHeadings();
            boolean ok = List.of("Item Code", "Item Name", "Item Group", "Item Category", "Status", "Edit").stream().allMatch(h::contains);
            return result(ok, h);
        });

        String name = String.valueOf(all.get(0).get("name"));
        check("Search by item name", "Type a full item name in the Item Name search box", "Only matching items are listed", () -> {
            screen.openList();
            screen.search("Item Name", name);
            List<String> shown = screen.visibleCodes();
            long expected = all.stream().filter(r -> String.valueOf(r.get("name")).toLowerCase().contains(name.toLowerCase())).count();
            boolean ok = shown.size() == expected && shown.contains(String.valueOf(all.get(0).get("code")));
            return result(ok, "Searched '" + name + "': " + shown);
        });

        check("Search for a name that does not exist", "Type a made-up name", "No item is listed", () -> {
            screen.openList();
            screen.search("Item Name", "ZZ-NOT-THERE-" + stamp);
            return result(screen.visibleCodes().isEmpty(), screen.visibleCodes().size() + " items listed.");
        });

        check("Clearing the search", "Search, then empty the search box", "All items are listed again", () -> {
            screen.openList();
            screen.search("Item Name", "ZZ-NOT-THERE-" + stamp);
            screen.search("Item Name", "");
            return result(screen.visibleCodes().size() == all.size(), screen.visibleCodes().size() + " of " + all.size() + " items listed.");
        });

        check("Search by item code", "Look for a search box on the Item Code column", "Items can be searched by code", () -> {
            screen.openList();
            return screen.hasSearchBox("Item Code") ? result(true, "A search box is offered.")
                    : skip("The screen offers no search on Item Code (switched off on purpose in the screen's settings).");
        });

        check("Sorting by item name", "Click the Item Name heading", "Items are listed in name order", () -> {
            screen.openList();
            screen.sortBy("Item Name");
            List<String> names = new ArrayList<>();
            for (String c : screen.visibleCodes()) names.add(String.valueOf(find(all, c).get("name")).toLowerCase());
            List<String> sorted = new ArrayList<>(names);
            sorted.sort(null);
            return result(names.equals(sorted), names.toString());
        });

        check("Item count and pages", "Read the page footer", "The footer count matches the list", () -> {
            screen.openList();
            String t = screen.pagerText();
            if (all.size() > 25) return skip("More than one page exists; page movement is not covered by this check. Footer: " + t);
            return result(t.contains("of " + all.size()), t + ". Only one page, so moving between pages could not be tested.");
        });

        check("Add a new item", "Look for an Add button on the list", "A new equipment item can be added", () -> {
            screen.openList();
            if (screen.hasButton("Add")) return blockedBy("An Add button is now shown. The automation does not cover it yet.");
            return skip("The screen has no Add button. Items come from the inventory Item Master; this screen only records their equipment details.");
        });

        check("Delete an item", "Look for a Delete action on the list", "An equipment item can be deleted, after confirmation", () -> {
            screen.openList();
            if (screen.hasButton("Delete")) return blockedBy("A Delete button is now shown. The automation does not cover it yet.");
            return skip("The screen has no delete for items, so there is no confirmation to test. Only lines inside the tabs can be removed.");
        });
    }

    // ---- one record, without saving --------------------------------------------

    private void recordChecks(String code, Map<String, Object> row) {
        check("Open a record", "Press Edit on " + code, "The record's code and name are shown", () -> {
            screen.open(code);
            String c = screen.value("input[ng-model='item.ItemCode']"), n = screen.value("input[ng-model='item.ItemName']");
            return result(c.equals(code) && n.equals(row.get("name")), c + " - " + n);
        });

        String[][] tabs = {{"Item Details", "#itemDtls"}, {"Details", "#Dtls"}, {"Check List", "#ChkList"},
                {"Insurance, AMC & SLA Details", "#IASdtls"}, {"Peripheral Details", "#priphrlDtls"}};
        for (String[] tab : tabs) {
            check("Tab: " + tab[0], "Open the " + tab[0] + " tab", "The tab's fields are shown", () -> {
                screen.open(code);
                screen.openTab(tab[0]);
                return result(page.locator(tab[1]).isVisible(), page.locator(tab[1]).isVisible() ? "Shown." : "Not shown.");
            });
        }

        String[][] required = {
                {"Model Number", "#equipConfigMNo"}, {"Engineer Name", "#equipConfigEngi"}, {"Commissioning Date", "#equipConfigComDt"},
                {"Commissioning Store", "#equipConfigComStr"}, {"Technical Specification Other Details", "#equipConfigOthDtl"}};
        for (String[] f : required) {
            check(f[0] + " is required", "Empty it and press Update", "A message is shown and nothing is saved", () -> {
                openFilled(code);
                if (f[1].equals("#equipConfigComStr")) screen.chooseIndex(f[1], 0); else screen.type(f[1], "");
                return refusedUpdate();
            });
        }

        check("Negative cost is refused", "Enter -1 as Current Cost and press Update", "A message is shown and nothing is saved", () -> {
            openFilled(code);
            screen.type("#equipConfigCrntCost", "-1");
            if (!screen.value("#equipConfigCrntCost").contains("-")) return result(true, "The field does not accept a minus sign.");
            return refusedUpdate();
        });

        check("Warranty dates in the wrong order", "Enter a From date after the To date and press Update", "A message is shown and nothing is saved", () -> {
            openFilled(code);
            screen.type("#equipConfigWfDt", "31/12/2027");
            screen.type("#equipConfigWtDt", "01/01/2027");
            return refusedUpdate();
        });

        check("Checklist line with nothing entered", "Press Add on the Functional Checklist with empty boxes", "No line is added", () -> {
            screen.open(code);
            screen.openTab("Check List");
            int before = screen.checklistRows().size();
            screen.clearCaptured();
            screen.addChecklistRow();
            String told = screen.messages(1500);
            return result(screen.checklistRows().size() == before && !told.isEmpty(), "Lines " + before + " -> " + screen.checklistRows().size() + ". " + told);
        });

        check("Duplicate and negative checklist lines are refused", "Add a line, then try the same entry again, then a negative quantity (not saved)",
                "Only the first line is added", () -> {
                    screen.open(code);
                    screen.openTab("Check List");
                    int before = screen.checklistRows().size();
                    String item = fillLine("DUP" + stamp, "1");
                    if (item.isEmpty()) return blockedBy("No unused checklist entry is available.");
                    screen.addChecklistRow();
                    if (screen.checklistRows().size() != before + 1) return blockedBy("The first line was not added, so the duplicate could not be tried.");
                    screen.clearCaptured();
                    screen.chooseUnused("#equipFunctionalChkList", namesExcept(item));
                    fillLineBoxes("DUP" + stamp, "1");
                    screen.addChecklistRow();
                    String dup = screen.messages(1500);
                    boolean dupRefused = screen.checklistRows().size() == before + 1;
                    screen.open(code);
                    screen.openTab("Check List");
                    int again = screen.checklistRows().size();
                    fillLine("NEG" + stamp, "-1");
                    screen.clearCaptured();
                    screen.addChecklistRow();
                    String neg = screen.messages(1500);
                    boolean negRefused = screen.checklistRows().size() == again || !screen.checklistRows().get(again).get("quantity").toString().startsWith("-");
                    return result(dupRefused && negRefused, "Duplicate: " + (dupRefused ? "refused. " + dup : "ADDED.") + " Negative quantity: " + (negRefused ? "not added. " + neg : "ADDED."));
                });

        check("Back discards unsaved changes", "Change Power, press Back and reopen the record", "The saved value is shown again", () -> {
            screen.open(code);
            screen.openTab("Details");
            String before = screen.value("#equipConfigPwr");
            screen.type("#equipConfigPwr", "UNSAVED" + stamp);
            screen.back();
            screen.open(code);
            String after = screen.value("#equipConfigPwr");
            return result(after.equals(before), "Before '" + before + "', after '" + after + "'.");
        });
    }

    /** Open the record and fill every required box, so that only the value a check empties is missing. Nothing is saved. */
    private void openFilled(String code) {
        screen.open(code);
        screen.openTab("Details");
        screen.type("#equipConfigMNo", "AUTO-MODEL");
        screen.type("#equipConfigEngi", "Auto Engineer");
        screen.type("#equipConfigComDt", "01/12/2026");
        screen.chooseIndex("#equipConfigComStr", 1);
        screen.type("#equipConfigOthDtl", "Auto other details");
    }

    private String[] refusedUpdate() {
        screen.clearCaptured();
        int before = screen.saveAttempts.size();
        screen.clickUpdate();
        String told = screen.messages(2500);
        boolean sent = screen.saveAttempts.size() > before;
        return result(!sent && !told.isEmpty(), "Message: " + (told.isEmpty() ? "none" : told) + ". Save attempted: " + (sent ? "yes (stopped by the protection)" : "no"));
    }

    private List<String> lineNames() {
        List<String> n = new ArrayList<>();
        screen.checklistRows().forEach(r -> n.add(String.valueOf(r.get("item"))));
        return n;
    }

    /** Every dropdown entry except {@code item} counts as taken, so the same entry is chosen again. */
    @SuppressWarnings("unchecked")
    private List<String> namesExcept(String item) {
        List<String> all = new ArrayList<>((List<String>) page.locator("#equipFunctionalChkList").evaluate("el => [...el.options].map(o => o.text.trim())"));
        all.remove(item);
        return all;
    }

    private String fillLine(String serial, String quantity) {
        String item = screen.chooseUnused("#equipFunctionalChkList", lineNames());
        if (!item.isEmpty()) fillLineBoxes(serial, quantity);
        return item;
    }

    private void fillLineBoxes(String serial, String quantity) {
        screen.type("#equipConfigSrNo1", serial);
        screen.type("#equipConfigPrtNo", "AUTO-" + serial);
        screen.type("#equipConfigPrtSrNo", "AUTO-SN-" + serial);
        screen.type("#equipConfigQty1", quantity);
    }

    // ---- saving -------------------------------------------------------------------

    private void saveChecks(String target, Map<String, Object> row) {
        String[] titles = {"Save a changed value", "Add a checklist line", "Remove that checklist line", "Record is back as it was"};
        if (target.isEmpty() || row == null) {
            for (String t : titles) {
                record(t, "Save on a named record", "The change is kept",
                        target.isEmpty() ? "No record was named for editing (equip.item), so nothing was saved."
                                : "The record " + target + " is not in the list.", "BLOCKED");
            }
            return;
        }
        String id = String.valueOf(row.get("id"));
        String serial = "AUTO" + stamp;
        String newPower = "AUTO-PWR-" + stamp;
        String[] original = {null};
        @SuppressWarnings("unchecked") Map<String, String>[] before = new Map[1];

        check(titles[0], "Change Power and press Update, then reopen", "A success message, and the new value is kept", () -> {
            screen.open(target);
            before[0] = screen.snapshot();
            screen.openTab("Details");
            for (String css : new String[]{"#equipConfigMNo", "#equipConfigEngi", "#equipConfigComDt", "#equipConfigOthDtl"}) {
                if (screen.value(css).isBlank()) return blockedBy("The record lacks a required value, so it was not saved. Name a record with its equipment details filled in.");
            }
            original[0] = screen.value("#equipConfigPwr");
            screen.type("#equipConfigPwr", newPower);
            String answer = save(id);
            screen.open(target);
            String kept = screen.value("#equipConfigPwr");
            return result(kept.equals(newPower), "Server: " + answer + ". Value after reopening: " + kept);
        });
        if (original[0] == null) {
            for (int i = 1; i < titles.length; i++) record(titles[i], "Save on a named record", "The change is kept", "The first save was not made.", "BLOCKED");
            return;
        }

        try {
            check(titles[1], "Add a marked line to the Functional Checklist, press Update, then reopen", "The line is kept", () -> {
                screen.open(target);
                screen.openTab("Check List");
                if (fillLine(serial, "1").isEmpty()) return blockedBy("No unused checklist entry is available.");
                screen.addChecklistRow();
                if (indexOf(serial) < 0) return blockedBy("The line was not added on screen: " + screen.messages(1000));
                String answer = save(id);
                screen.open(target);
                return result(indexOf(serial) >= 0, "Server: " + answer + ". Line " + serial + (indexOf(serial) >= 0 ? " is listed." : " is NOT listed."));
            });
        } finally {
            check(titles[2], "Remove only the line added by this run, press Update, then reopen", "The line is gone", () -> {
                screen.open(target);
                screen.openTab("Check List");
                int i = indexOf(serial);
                if (i < 0) return blockedBy("The line was never saved, so there was nothing to remove.");
                screen.removeChecklistRow(i);
                notes.add("A checklist line is removed at once, with no confirmation pop-up.");
                String answer = save(id);
                screen.open(target);
                return result(indexOf(serial) < 0, "Server: " + answer + (indexOf(serial) < 0 ? ". The line is gone." : ". The line is still listed."));
            });

            check(titles[3], "Put Power back, press Update, then compare every part of the record", "Nothing differs from before the run", () -> {
                screen.open(target);
                screen.openTab("Details");
                screen.type("#equipConfigPwr", original[0]);
                save(id);
                screen.open(target);
                Map<String, String> after = screen.snapshot();
                List<String> changed = new ArrayList<>();
                before[0].forEach((k, v) -> {
                    if (!v.equals(after.get(k))) {
                        changed.add(k);
                        evidence.add(k + " before: " + v);
                        evidence.add(k + " after:  " + after.get(k));
                    }
                });
                return result(changed.isEmpty(), changed.isEmpty() ? "All parts match." : "CHECK BY HAND - parts that differ: " + changed);
            });
        }
    }

    /** Update the one permitted record. */
    private String save(String id) {
        screen.clearCaptured();
        screen.allowUpdateOf(id);
        try {
            String answer = screen.updateAndRead();
            evidence.add("update answer " + answer);
            String told = String.join(" | ", screen.alerts());
            return answer.substring(0, Math.min(answer.length(), 160)) + (told.isEmpty() ? "" : " Message: " + told);
        } finally {
            screen.blockAllWrites();
        }
    }

    private int indexOf(String serial) {
        List<Map<String, Object>> rows = screen.checklistRows();
        for (int i = 0; i < rows.size(); i++) if (serial.equals(rows.get(i).get("srNo"))) return i;
        return -1;
    }

    // ---- helpers ---------------------------------------------------------------

    private static Map<String, Object> find(List<Map<String, Object>> all, String code) {
        return all.stream().filter(r -> code.equals(r.get("code"))).findFirst().orElse(null);
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }

    private void finish() {
        notes.stream().distinct().forEach(n -> addSummary("Observation", n));
        addSummary("Result counts", "PASS " + pass + " / FAIL " + fail + " / BLOCKED " + blocked + " / SKIPPED " + skipped);
        screen.refused.forEach(r -> evidence.add("stopped by protection: " + r));
        try {
            Path f = Paths.get("test-output", "equipment-item-master-evidence.txt");
            Files.createDirectories(f.getParent());
            Files.write(f, evidence);
        } catch (Exception e) {
            System.out.println("Could not write the evidence file: " + e.getMessage());
        }
    }
}
