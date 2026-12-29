package com.kpj.pages.ApplicationConfiguration_page.Inventory_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.util.List;

/**
 * Application Configuration &gt; Inventory &gt; <b>Compounding/Repacking Template</b> (#/CompoundingRepackingTemplate).
 * This screen replaced "Item Factorization Compounding Template": there is no Store any more, a Transaction Type
 * (Compounding / Repacking) decides which part is shown, and items are picked from the list each item box opens.
 */
public class ItemFactorizationTemplate extends BasePage {

    public static final String ROUTE = "#/CompoundingRepackingTemplate";
    private static final String FP_NAME = "input[ng-model=\"box['fp:name']\"]";
    private static final String ING_NAME = "input[ng-model=\"box['ing:name']\"]";
    private static final String ING_QTY = "input[ng-model=\"ent['ing:qty']\"]";
    private static final String CHOICE = "[ng-mousedown*='srPick']";

    public ItemFactorizationTemplate(Page page) { super(page); }

    /** Through the module menu. */
    public boolean navigateViaMenu() {
        for (int i = 0; i < 3 && !onList(); i++) {
            expandMenuEntry(null, "^Application Configuration$");
            waitForAngular(800);
            expandMenuEntry("^Application Configuration$", "^Inventory$");
            waitForAngular(1200);
            page.evaluate("(h) => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(a) a.click(); }", ROUTE);
            try {
                page.waitForFunction("() => [...document.querySelectorAll(\"button[ng-click='fnTemplateEdit()']\")].some(b=>b.offsetParent!==null)",
                        null, new Page.WaitForFunctionOptions().setTimeout(15000));
            } catch (Exception ignore) { }
        }
        waitForAngular(1200);
        return onList();
    }

    public boolean onList() {
        return page.url().contains("CompoundingRepackingTemplate") && visible("button[ng-click='fnTemplateEdit()']");
    }

    public boolean clickAdd() {
        page.locator("button[ng-click='fnTemplateEdit()']").first().click();
        try { page.locator("#crTplCode").waitFor(new Locator.WaitForOptions().setTimeout(10000)); } catch (Exception e) { return false; }
        return true;
    }

    public String enterCodeAndName(String code, String name) {
        page.locator("#crTplCode").fill(code);
        page.locator("#crTplName").fill(name);
        return "Template Code \"" + value("#crTplCode") + "\", Template Name \"" + value("#crTplName") + "\"";
    }

    public String value(String css) { return page.locator(css).first().inputValue(); }

    /** Transaction Type = Compounding; true once the Finished Product and Ingredients parts are shown. */
    public boolean selectCompounding() {
        page.locator("#crTplTypeC").check();
        try { page.locator(FP_NAME).waitFor(new Locator.WaitForOptions().setTimeout(8000)); } catch (Exception e) { return false; }
        return page.locator("#crTplTypeC").isChecked();
    }

    /** Pick the {@code index}-th item of the list the Finished Product box opens. Returns the item text, or "" when none is offered. */
    public String pickFinishedProduct(int index) { return pick(FP_NAME, index); }

    public String fillProduct(String qty, String days, String procedure) {
        page.locator("input[ng-model='template.doc.makes']").fill(qty);
        page.locator("#crTplShelf").fill(days);
        page.locator("#crTplProcedure").fill(procedure);
        return "Quantity to Produce " + value("input[ng-model='template.doc.makes']") + ", Storage Shelf Life " + value("#crTplShelf") + " days, Procedure \"" + value("#crTplProcedure") + "\"";
    }

    public String pickIngredient(int index, String qty) {
        String item = pick(ING_NAME, index);
        if (!item.isEmpty()) page.locator(ING_QTY).fill(qty);
        return item;
    }

    /** Click + and return how many ingredient rows the table then holds. */
    public int addIngredient() {
        page.locator("button[ng-click=\"fnTplAddIng('ing')\"]").click();
        waitForAngular(1000);
        return ingredientRows();
    }

    public int ingredientRows() {
        Object n = page.evaluate("() => { const sc=angular.element(document.querySelector('#crTplCode')).scope(); return (((sc.template||{}).doc||{}).ingredients||[]).length; }");
        return n instanceof Number ? ((Number) n).intValue() : 0;
    }

    /** Submit and return the message shown (toast, or the notice inside the page). */
    public String submitAndGetMessage() {
        page.evaluate("() => { window.__crMsg=[]; if(window.__crObs) window.__crObs.disconnect(); const add=()=>document.querySelectorAll('#toast-container .toast, .cr .alert').forEach(e=>{"
                + " const t=(e.innerText||'').replace(/\\s+/g,' ').trim(); if(t && e.offsetParent!==null && !window.__crMsg.includes(t)) window.__crMsg.push(t); });"
                + " window.__crObs=new MutationObserver(add); window.__crObs.observe(document.body,{childList:true,subtree:true,characterData:true}); }");
        page.locator("#crTplSubmit").click();
        for (int i = 0; i < 40; i++) {
            Object m = page.evaluate("() => (window.__crMsg||[]).join(' | ')");
            if (m != null && !m.toString().isEmpty()) return m.toString();
            page.waitForTimeout(400);
        }
        return "";
    }

    /** The list row that carries this code, or "" when it is not listed. */
    public String listedRow(String code) {
        for (int i = 0; i < 20; i++) {
            Object r = page.evaluate("(c) => { const x=[...document.querySelectorAll('.cr tbody tr')].find(t=>t.offsetParent!==null && [...t.cells].some(d=>d.innerText.trim()===c)); return x ? x.innerText.replace(/\\s+/g,' ').trim() : ''; }", code);
            if (r != null && !r.toString().isEmpty()) return r.toString();
            page.waitForTimeout(500);
        }
        return "";
    }

    private boolean visible(String css) {
        Locator l = page.locator(css);
        return l.count() > 0 && l.first().isVisible();
    }

    /** Open an item box, wait for its list and take one entry with the mouse. Letters are typed only when the empty box offers nothing. */
    private String pick(String box, int index) {
        for (String typed : List.of("", "a", "syp", "tab", "cream")) {
            Locator in = page.locator(box).first();
            page.locator("#crTplName").click();          // leave the box, so that clicking it opens the list again
            in.click();
            if (!typed.isEmpty()) { in.fill(""); in.pressSequentially(typed, new Locator.PressSequentiallyOptions().setDelay(120)); }
            for (int i = 0; i < 16 && page.locator(CHOICE).count() <= index; i++) page.waitForTimeout(500);
            if (page.locator(CHOICE).count() <= index) continue;
            Locator choice = page.locator(CHOICE).nth(index);
            String text = choice.innerText().replaceAll("\\s+", " ").trim();
            choice.click();
            waitForAngular(900);
            if (!in.inputValue().trim().isEmpty()) return text;
        }
        return "";
    }
}
