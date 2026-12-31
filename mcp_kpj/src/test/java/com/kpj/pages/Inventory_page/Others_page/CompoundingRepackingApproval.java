package com.kpj.pages.Inventory_page.Others_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.SelectOption;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Inventory &gt; Others &gt; <b>Compounding/Repacking Approval</b> ({@code #/CompoundingRepackingApproval}) — Page Object.
 *
 * <p>Also drives the parts of <b>Compounding/Repacking</b> ({@code #/ItemFactorizationCompoundingList}) that the approval flow needs:
 * New &rarr; Send for Approval, and Prepare &rarr; Complete. Saving is REAL: Approve deducts stock and Complete adds the finished pack.</p>
 */
public class CompoundingRepackingApproval extends BasePage {

    public static final String LIST = "#/itemfactorizationcompoundinglist";
    public static final String APPROVAL = "#/compoundingrepackingapproval";

    private static final Pattern TXN = Pattern.compile("(CMP|RPK)\\d{7}");

    /** Messages (toasts, banners, windows) the screen showed after the last save action. */
    public String lastMessage = "";
    public String lastTemplate = "";

    public CompoundingRepackingApproval(Page page) { super(page); }

    // ---- navigation --------------------------------------------------------------------------------------------

    private static final String VIS = "const vis=e=>!!e && e.getClientRects().length>0; const norm=s=>(s||'').replace(/\\s+/g,' ').trim();";

    private boolean linkShown(String href) {
        return Boolean.TRUE.equals(page.evaluate("h => {" + VIS + " return [...document.querySelectorAll('a[href]')].some(a=>vis(a) && (a.getAttribute('href')||'').toLowerCase()===h); }", href));
    }

    private boolean clickMenu(String label) {
        return Boolean.TRUE.equals(page.evaluate("t => {" + VIS + " const a=[...document.querySelectorAll('a')].filter(vis).find(x=>norm(x.textContent)===t); if(!a) return false; a.click(); return true; }", label));
    }

    /** Inventory &gt; Others &gt; the screen with this hash, by real menu clicks. */
    public boolean open(String href) {
        try {
            page.waitForFunction("() => window.angular && [...document.querySelectorAll('a')].some(x=>(x.textContent||'').replace(/\\s+/g,' ').trim()==='Inventory')",
                    null, new Page.WaitForFunctionOptions().setTimeout(45000));
        } catch (Exception ignore) { }
        for (int attempt = 0; attempt < 3 && !linkShown(href); attempt++) {
            clickMenu("Inventory");
            page.waitForTimeout(3000);
            if (!linkShown(href)) clickMenu("Others");
            for (int i = 0; i < 40 && !linkShown(href); i++) page.waitForTimeout(250);
        }
        if (!linkShown(href)) return false;
        page.evaluate("h => {" + VIS + " [...document.querySelectorAll('a[href]')].find(a=>vis(a) && (a.getAttribute('href')||'').toLowerCase()===h).click(); }", href);
        String ready = APPROVAL.equals(href) ? "#crAprSearch" : "#crNew";
        try { page.locator(ready).waitFor(new Locator.WaitForOptions().setTimeout(20000)); } catch (Exception e) { return false; }
        waitForAngular(2000);
        return page.url().toLowerCase().endsWith(href);
    }

    // ---- small helpers -----------------------------------------------------------------------------------------

    /** Select the first option whose text contains {@code text}; returns that text, "" when there is none. */
    private String choose(String css, String text) {
        for (int i = 0; i < 40; i++) {
            Object v = page.evaluate("a => {" + VIS + " const e=document.querySelector(a[0]); if(!e) return null; const o=[...e.options].find(x=>norm(x.textContent).toLowerCase()===a[1].toLowerCase())"
                    + " || [...e.options].find(x=>norm(x.textContent).toLowerCase().includes(a[1].toLowerCase())); return o? [o.value, norm(o.textContent)] : null; }", List.of(css, text));
            if (v instanceof List) {
                List<?> l = (List<?>) v;
                page.locator(css).selectOption(new SelectOption().setValue(l.get(0).toString()));
                waitForAngular(2000);
                return l.get(1).toString();
            }
            page.waitForTimeout(250);
        }
        return "";
    }

    private void type(Locator box, String text) {
        box.click();
        box.fill(text);
        box.press("Tab");
        waitForAngular(800);
    }

    private void watchMessages() {
        page.evaluate("() => { document.querySelectorAll('#toast-container .toast').forEach(e=>e.remove()); window.__craSeen=[]; if(window.__craObs) window.__craObs.disconnect();"
                + " const add=()=>document.querySelectorAll('.toast-message, .cr-banner, #crWindow').forEach(e=>{ const m=(e.innerText||'').replace(/\\s+/g,' ').trim(); if(m && !window.__craSeen.includes(m)) window.__craSeen.push(m); });"
                + " window.__craObs=new MutationObserver(add); window.__craObs.observe(document.body,{childList:true,subtree:true,characterData:true}); }");
    }

    /** Click, answer a Yes / OK confirmation if one shows, wait for the screen to answer and return what it said. */
    private String clickAndRead(Locator button) {
        watchMessages();
        button.click();
        boolean answered = false;
        for (int i = 0; i < 48; i++) {
            page.waitForTimeout(250);
            if (!answered) {
                Locator yes = page.locator(".jconfirm button:visible, .ng-confirm-box button:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*(yes|ok|confirm)\\s*$", Pattern.CASE_INSENSITIVE)));
                if (yes.count() > 0) { yes.last().click(); answered = true; continue; }
            }
            Object n = page.evaluate("() => (window.__craSeen||[]).length");
            if (((Number) n).intValue() > 0 && i > 3) break;
        }
        waitForAngular(2500);
        Object r = page.evaluate("() => (window.__craSeen||[]).join(' | ')");
        lastMessage = r == null ? "" : r.toString().replaceAll("KPJ\\s*Portal", "").trim();
        return lastMessage;
    }

    public static String txnIn(String text) {
        Matcher m = TXN.matcher(text == null ? "" : text);
        return m.find() ? m.group() : "";
    }

    // ---- Compounding/Repacking: New -> Send for Approval -------------------------------------------------------

    public boolean openNewForm() {
        page.locator("#crNew").click();
        try { page.locator("#crPlanStore").waitFor(new Locator.WaitForOptions().setTimeout(15000)); } catch (Exception e) { return false; }
        waitForAngular(2000);
        return true;
    }

    public String chooseStore(String store) { return choose("#crPlanStore", store); }

    /** "C" = Compounding, "R" = Repacking. */
    public void chooseType(String type) {
        page.locator("#crType" + type).check();
        waitForAngular(2000);
    }

    /** Try the templates one by one until one has stock for every ingredient; "" when none has. */
    public String chooseTemplateWithStock() {
        page.waitForTimeout(1500);
        List<String> names = new ArrayList<>();
        for (String n : page.locator("#crTemplate option").allInnerTexts()) if (!n.toLowerCase().contains("select") && !n.trim().isEmpty()) names.add(n.trim());
        for (String n : names) {
            if (choose("#crTemplate", n).isEmpty()) continue;
            page.waitForTimeout(1500);
            String tables = String.join(" ", page.locator("table:visible").allInnerTexts()).toLowerCase();
            if (tables.contains("available qty") && !tables.contains("insufficient stock") && !tables.contains("not mapped")) { lastTemplate = n; return n; }
        }
        lastTemplate = "";
        return "";
    }

    /** Some templates leave New Expiry Date empty: pick the 15th of next month from the calendar. Returns the date shown. */
    public String pickExpiryIfEmpty() {
        Locator box = page.locator("#crNewExpiry");
        if (box.count() == 0) return "";                       // Repacking names its box crNewExpiry0 and fills it
        if (!box.inputValue().trim().isEmpty()) return box.inputValue();
        page.locator("cr-date").filter(new Locator.FilterOptions().setHas(box)).locator("button[title='Calendar']").click();
        Locator calendar = page.locator(".uib-datepicker-popup:visible");
        calendar.locator("button.uib-right").click();
        calendar.locator(".uib-day button").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*15\\s*$"))).first().click();
        waitForAngular(1000);
        return box.inputValue();
    }

    public void enterBatchAndRemarks(String batch, String remarks) {
        type(page.locator("input[ng-model='h.newBatchNo']").first(), batch);
        type(page.locator("#crRemarks"), remarks);
    }

    /** Send for Approval (or Save, on a modify); returns the screen's message. */
    public String send() { return clickAndRead(page.locator("#crSend")); }

    /** Transaction number shown after Send for Approval. */
    public String sentNumber() {
        String n = txnIn(lastMessage);
        if (n.isEmpty()) {
            Locator head = page.locator("#crTxnNo:visible, .cr-banner:visible");
            if (head.count() > 0) n = txnIn(String.join(" ", head.allInnerTexts()));
        }
        return n;
    }

    // ---- Approval screen ----------------------------------------------------------------------------------------

    public String chooseApprovalStore(String store) { return choose("#crAprStore", store); }

    /** Show "all", "pending", "approved" or "rejected" and search for one transaction number; returns the row's cells (empty = not listed). */
    public List<String> search(String group, String txn) {
        page.locator("#crGroup" + Character.toUpperCase(group.charAt(0)) + group.substring(1)).check();
        waitForAngular(1500);
        type(page.locator("#crAprTxnNo"), txn);
        page.locator("#crAprSearch").click();
        waitForAngular(2500);
        return cells("#crApprovalList", txn);
    }

    /** Cells of the row holding this transaction number (empty = not listed). */
    public List<String> cells(String table, String txn) {
        Locator row = page.locator(table + " tbody tr").filter(new Locator.FilterOptions().setHasText(txn));
        if (row.count() == 0) return new ArrayList<>();
        List<String> out = new ArrayList<>();
        for (String c : row.first().locator("td").allInnerTexts()) out.add(c.replaceAll("\\s+", " ").trim());
        return out;
    }

    private Locator row(String table, String txn) {
        return page.locator(table + " tbody tr").filter(new Locator.FilterOptions().setHasText(txn)).first();
    }

    public boolean cancelBoxEnabled(String txn) { return row("#crApprovalList", txn).locator("input.cr-cancel-box").isEnabled(); }

    public boolean modifyEnabled(String txn) { return row("#crApprovalList", txn).locator("button.cr-modify").isEnabled(); }

    public void selectRow(String txn) {
        row("#crApprovalList", txn).locator("td").nth(1).click();
        waitForAngular(2000);
    }

    public boolean openModify(String txn) {
        row("#crApprovalList", txn).locator("button.cr-modify").click();
        try { page.locator("#crRemarks").waitFor(new Locator.WaitForOptions().setTimeout(15000)); } catch (Exception e) { return false; }
        waitForAngular(2000);
        return true;
    }

    public void changeRemarks(String remarks) { type(page.locator("#crRemarks"), remarks); }

    public String remarksShown() {
        Locator box = page.locator("textarea[readonly]:visible").first();
        return box.count() == 0 ? "" : box.inputValue();
    }

    /** Base-unit stock of each ingredient line of the selected record, in line order. */
    public List<Double> ingredientStock() {
        List<Double> out = new ArrayList<>();
        Locator rows = page.locator("#crDetails tbody tr");
        for (int i = 0; i < rows.count(); i++) {
            List<String> c = rows.nth(i).locator("td").allInnerTexts();
            if (c.size() < 9 || c.get(0).toLowerCase().contains("finished")) continue;
            Matcher m = Pattern.compile("-?[\\d.]+").matcher(c.get(8).replace(",", ""));
            if (m.find()) out.add(Double.parseDouble(m.group()));
        }
        return out;
    }

    public String approve() { return clickAndRead(page.locator("#crApprove")); }

    public void openReject() {
        page.locator("#crReject").click();
        page.locator("#crReason").waitFor(new Locator.WaitForOptions().setTimeout(10000));
    }

    /** Press Reject in the window with no reason; returns the window's warning ("" when it gave none). */
    public String rejectWithoutReason() {
        page.locator("#crReasonOk").click();
        page.waitForTimeout(1500);
        Locator warn = page.locator("#crWindow p.text-danger");
        return warn.count() == 0 ? "" : warn.first().innerText().trim();
    }

    public String reject(String reason) {
        type(page.locator("#crReason"), reason);
        return clickAndRead(page.locator("#crReasonOk"));
    }

    public boolean approveEnabled() { return page.locator("#crApprove").isEnabled(); }

    public boolean rejectEnabled() { return page.locator("#crReject").isEnabled(); }

    // ---- Compounding/Repacking list: Prepare -> Complete -------------------------------------------------------

    /** Search the main list for this store and status, 100 rows a page. */
    public List<String> findInList(String store, String status, String txn) {
        choose("#crStore", store);
        choose("#crStatus", status);
        page.locator("#crSearch").click();
        waitForAngular(2500);
        Locator size = page.locator(".cr-pg-size:visible");
        if (size.count() > 0) { size.first().selectOption(new SelectOption().setLabel("100")); waitForAngular(2500); }
        return cells("#crList", txn);
    }

    public boolean openPrepare(String txn) {
        row("#crList", txn).locator("button.cr-prepare").click();
        try { page.locator("#crComplete").waitFor(new Locator.WaitForOptions().setTimeout(15000)); } catch (Exception e) { return false; }
        waitForAngular(2000);
        return true;
    }

    public String actualProduced() {
        Locator in = page.locator("input.cr-produced:visible");
        return in.count() == 0 ? "" : in.first().inputValue();
    }

    public String complete() { return clickAndRead(page.locator("#crComplete")); }
}
