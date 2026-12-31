package com.kpj.tests.AncillaryServices_page.Linen_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.util.List;
import java.util.Random;

// The page object is also named IssueForWashing - referenced by its fully-qualified name.

/**
 * Ancillary Services &gt; Linen &gt; <b>Issue For Washing</b> (steps recorded from the user, 2026-12-31).
 *
 * <ol>
 *   <li>Ancillary Services &rarr; Linen &rarr; Issue For Washing, click <b>New</b>.</li>
 *   <li>Select the From Store; To Store keeps its default.</li>
 *   <li>Type Item Code, Item Name, Quantity and Rate; press <b>Enter</b> &rarr; the item is listed.</li>
 *   <li>Select its Category, enter the Unit Purchase Price, enter Remarks.</li>
 *   <li>Click <b>Save</b> &rarr; success toast; the issue is in the list.</li>
 * </ol>
 *
 * <p>WRITES one real linen issue per run (the screen has no delete). Item, quantity and rate vary per run. Options: -Difw.from= , -Difw.to= .</p>
 */
public class IssueForWashing extends DevHisBase {

    /** Item Code, Item Name, usual price (RM) - bed linen, to match the category. */
    private static final String[][] ITEMS = {
            {"LN001", "Bed Sheet Single", "12.50"}, {"LN002", "Pillow Case", "4.50"}, {"LN003", "Hospital Blanket", "18.00"},
            {"LN004", "Draw Sheet", "8.50"}, {"LN005", "Mattress Cover", "22.00"}, {"LN006", "Bed Sheet Fitted", "14.00"},
    };
    private static final String FROM = System.getProperty("ifw.from", "Rehab & Physiotherapy");
    private static final String TO = System.getProperty("ifw.to", "Pharmacy Main Store");

    public IssueForWashing() { super("AncillaryServices_Linen_IssueForWashing"); }

    public static void main(String[] args) {
        IssueForWashing t = new IssueForWashing();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Ancillary Services - Linen - Issue For Washing", "Ancillary Services > Linen > Issue For Washing",
                "Issue one linen item for washing: New, From Store, item + Enter, Category, price, Remarks, Save, verify the success toast and the list.");

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated; Patient Dashboard", "Logged in", "PASS");

        com.kpj.pages.AncillaryServices_page.Linen_page.IssueForWashing ifw =
                new com.kpj.pages.AncillaryServices_page.Linen_page.IssueForWashing(page);

        if (!check("Open Issue For Washing", "Click Ancillary Services -> Linen -> Issue For Washing", "The Issue For Washing list is shown",
                ifw.navigateViaMenu(), "Page: " + page.url())) return;

        boolean form = ifw.clickNew();
        String warning = ifw.newToasts();
        if (!check("Click New", "Click New", "The Issue For Washing form opens", form,
                (form ? "The form is open" : "The form did NOT open") + (warning.isEmpty() ? "" : ". Message shown: \"" + warning + "\""))) return;

        String from = ifw.selectStore("FromStore", FROM);
        String to = ifw.store("ToStore");
        if (!to.equals(TO)) to = ifw.selectStore("ToStore", TO);
        if (!check("Select From Store and To Store", "Select From Store " + FROM + "; To Store " + TO, "Both stores are selected",
                from.equals(FROM) && to.equals(TO), "From Store = " + from + " | To Store = " + to)) return;

        Random rnd = new Random();
        String[] item = ITEMS[rnd.nextInt(ITEMS.length)];
        String qty = String.valueOf(2 + rnd.nextInt(19));
        String price = item[2];
        List<String> held = ifw.typeItem(item[0], item[1], qty, price);
        String code = held.get(0), name = held.get(1);          // a picked suggestion replaces both
        if (!check("Enter Item Code, Item Name, Quantity and Rate", "Type " + String.join(", ", item[0], item[1], qty, price), "All four boxes hold the values",
                !code.isEmpty() && !name.isEmpty() && held.get(2).equals(qty) && same(held.get(3), price),
                "Item Code = " + code + " | Item Name = " + name + " | Quantity = " + held.get(2) + " | Rate = " + held.get(3))) return;

        List<String> rows = ifw.pressEnter();
        String[] cells = rows.isEmpty() ? new String[0] : rows.get(0).split(" \\| ", -1);
        if (!check("Press Enter to add the item to the list", "Press Enter in the Rate box", "One row with the item and its quantity is listed",
                rows.size() == 1 && cells[0].equals(code) && cells[1].equals(name) && cells[3].equals(qty), rows.isEmpty() ? "No row was added" : "Listed: " + rows)) return;
        boolean carried = same(cells[4], price);
        step(page, "Rate is carried to the list", "Read the Unit Purchase Price of the new row", "It shows the Rate typed above (" + price + ")",
                "It shows " + cells[4] + (carried ? "" : " - the app ignores the Rate typed above, so it is entered again in the row"), carried ? "PASS" : "WARN");

        String category = ifw.selectCategory("Bed Linen");
        if (!check("Select the Category", "Select Bed Linen in the row", "The Category is selected", !category.isEmpty(),
                category.isEmpty() ? "No Category could be selected" : "Category = " + category)) return;

        ifw.enterRowPrice(price);
        double total = Math.round(Integer.parseInt(qty) * Double.parseDouble(price) * 100) / 100.0;
        String shownTotal = ifw.formTotal();
        cells = ifw.rows().get(0).split(" \\| ", -1);
        if (!check("Enter the Unit Purchase Price", "Type " + price + " in the row and leave the box", "Total Amount = " + qty + " x " + price + " = " + total,
                same(cells[4], price) && same(cells[5], total + "") && same(shownTotal, total + ""),
                "Price = " + cells[4] + " | Row total = " + cells[5] + " | Total Amount = " + shownTotal)) return;

        String remarks = "Soiled linen for washing - " + name + " x " + qty;
        String typed = ifw.enterRemarks(remarks);
        check("Enter Remarks", "Type \"" + remarks + "\"", "The Remarks are entered", typed.equals(remarks), "Remarks = " + typed);

        String toast = ifw.saveAndGetToast();
        boolean saved = toast.toLowerCase().contains("success");
        check("Click Save and verify the success toast", "Click Save; wait for the toast", "The toast \"Linen item issue washing detail saved Successfully.\" appears",
                saved, toast.isEmpty() ? "No toast appeared (save call: " + (ifw.lastSaveAnswer.isEmpty() ? "none sent" : ifw.lastSaveAnswer) + ")" : "Toast: \"" + toast + "\"");
        addSummary("Item", code + " " + name + " x " + qty + " @ RM " + price);
        addSummary("Result", saved ? toast : "Not confirmed (\"" + toast + "\")");
        if (!saved) return;

        String listed = ifw.onList() ? ifw.findNewest(from, to, qty, total) : "";
        check("Check the list for the saved issue", "Back on the list, Search by both stores", "The issue is listed with quantity " + qty + " and total " + total,
                !listed.isEmpty(), listed.isEmpty() ? "Saved, but the issue is not in the list" : "Found: " + listed);
    }

    private boolean check(String name, String desc, String expected, boolean ok, String actual) {
        step(page, name, desc, expected, actual, ok ? "PASS" : "FAIL");
        if (!ok) addSummary("Stopped / failed at", name);
        return ok;
    }

    private static boolean same(String a, String b) {
        try { return Math.abs(Double.parseDouble(a) - Double.parseDouble(b)) < 0.005; } catch (Exception e) { return false; }
    }
}
