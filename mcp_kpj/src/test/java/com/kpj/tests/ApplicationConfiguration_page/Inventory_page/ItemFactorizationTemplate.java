package com.kpj.tests.ApplicationConfiguration_page.Inventory_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

/**
 * Application Configuration &gt; Inventory &gt; <b>Compounding/Repacking Template</b> (the screen that replaced
 * "Item Factorization Compounding Template"): Add, enter the code and name, choose Compounding, fill the finished
 * product, add an ingredient, Submit, verify the success message and that the template is listed.
 *
 * <p>&#9888; A successful run CREATES a REAL template in the target environment.</p>
 */
public class ItemFactorizationTemplate extends DevHisBase {

    public ItemFactorizationTemplate() { super("ApplicationConfiguration_Inventory_ItemFactorizationTemplate"); }

    public static void main(String[] args) {
        ItemFactorizationTemplate t = new ItemFactorizationTemplate();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Application Configuration - Inventory - Compounding/Repacking Template",
                "Application Configuration > Inventory > Compounding/Repacking Template",
                "&#9888; Creates a REAL template: Add, enter the code and name, choose Compounding, fill the finished product, add an ingredient, then Submit.");
        String stamp = String.format("%08d", System.currentTimeMillis() % 100000000L);
        String code = System.getProperty("code", "CRT" + stamp);
        String name = System.getProperty("name", "Auto template " + stamp);

        new LoginPage(page).login(BASE, USER, PASS, System.getProperty("counter", "OPD-B-01"));
        step("Login", USER + " login", "Patient Dashboard with the navigation menu", "Logged in", "PASS");

        com.kpj.pages.ApplicationConfiguration_page.Inventory_page.ItemFactorizationTemplate t =
                new com.kpj.pages.ApplicationConfiguration_page.Inventory_page.ItemFactorizationTemplate(page);

        boolean open = t.navigateViaMenu();
        step(page, "Open Compounding/Repacking Template", "Application Configuration > Inventory > Compounding/Repacking Template",
                "The list of templates is shown", open ? "The list of templates is shown" : "The screen did not open (" + page.url() + ")", open ? "PASS" : "FAIL");
        if (!open) { addSummary("Result", "FAILED - screen not reached"); return; }

        boolean form = t.clickAdd();
        step(page, "Click Add", "Click Add", "The template form is shown", form ? "The template form is shown" : "The form did not open", form ? "PASS" : "FAIL");
        if (!form) { addSummary("Result", "FAILED - form not opened"); return; }

        String entered = t.enterCodeAndName(code, name);
        boolean enteredOk = code.equals(t.value("#crTplCode")) && name.equals(t.value("#crTplName"));
        step(page, "Enter Template Code and Template Name", "Enter " + code + " and \"" + name + "\"", "Both are entered", entered, enteredOk ? "PASS" : "FAIL");

        boolean type = t.selectCompounding();
        step(page, "Select Transaction Type", "Select Compounding", "Finished Product and Ingredients are shown",
                type ? "Compounding is selected; Finished Product and Ingredients are shown" : "The Finished Product part did not appear", type ? "PASS" : "FAIL");
        if (!type) { addSummary("Result", "FAILED - no Finished Product part"); return; }

        String product = t.pickFinishedProduct(0);
        String details = product.isEmpty() ? "" : t.fillProduct("10", "30", "Mix and label. Ref " + stamp);
        step(page, "Fill the Finished Product", "Select an item from the list; enter Quantity to Produce, Storage Shelf Life and Procedure",
                "The item and its details are entered", product.isEmpty() ? "The item box offered no item" : product + " | " + details, product.isEmpty() ? "FAIL" : "PASS");

        String ingredient = t.pickIngredient(1, "2");      // the second entry: the finished product itself is refused as an ingredient
        int rows = ingredient.isEmpty() ? 0 : t.addIngredient();
        step(page, "Add an ingredient", "Select another item, enter the quantity 2 and click +", "The ingredient is added to the table",
                ingredient.isEmpty() ? "The item box offered no item" : ingredient + " | ingredients in the table: " + rows, rows == 1 ? "PASS" : "FAIL");

        String msg = t.submitAndGetMessage();
        boolean ok = msg.toLowerCase().matches(".*(success|template saved).*");
        step(page, "Click Submit & success toast", "Click Submit", "A success message is shown", msg.isEmpty() ? "No message appeared" : msg, ok ? "PASS" : "FAIL");

        String row = t.listedRow(code);
        step(page, "Verify entered data is stored", "Look for " + code + " in the list of templates", "The new template is listed",
                row.isEmpty() ? code + " is not in the list of templates" : "Listed: " + row, row.contains(name) ? "PASS" : "FAIL");

        addSummary("Template", code + " / " + name);
        addSummary("Result", ok ? msg : "Not confirmed (\"" + msg + "\")");
    }
}
