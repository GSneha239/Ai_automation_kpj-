@echo off
rem Runs ONLY the Billing - Payment Export Import Settlement FLOW test (WRITES REAL DATA).
rem   Settles a real RM 1.00 on one open payor bill (Export, fill the file, Import, Save).
rem   Logs in automatically with the configured account (same as Inventory_Transfer_ReceiveIssueItemFlow).
rem   Console log -> test-output\billing-paymentexportimport-run.log
rem   Report      -> test-output\reports\Billing_PaymentExportImportSettlement.html
cd /d "%~dp0"
if not exist test-output mkdir test-output
echo START %DATE% %TIME% > test-output\billing-paymentexportimport-run.log
call mvn test "-Dtest=com.kpj.tests.Billing_page.PaymentExportImportSettlement" -Ddevhis.postrun=off >> test-output\billing-paymentexportimport-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\billing-paymentexportimport-run.log
echo Report: %CD%\test-output\reports\Billing_PaymentExportImportSettlement.html
echo Log   : %CD%\test-output\billing-paymentexportimport-run.log
exit /b %RC%
