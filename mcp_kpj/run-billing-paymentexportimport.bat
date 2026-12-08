@echo off
rem Runs ONLY the Billing - Payment Export Import Settlement test (FULL - WRITES REAL DATA).
rem   The last scenario SAVES a real RM 1.00 settlement on the first open bill of payor AIA BHD. (INDIVIDUAL).
rem   No save:  set PEI_WRITE=off   before running.
rem   Console log -> test-output\billing-paymentexportimport-run.log
rem   Report      -> test-output\reports\Billing_PaymentExportImport.html
rem Needs DEVHIS_USER and DEVHIS_PASS set first:   set DEVHIS_USER=yourLogin   /   set DEVHIS_PASS=yourPassword
rem DEVHIS_URL defaults to devhis, where the test data (payors / bills) was verified.
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%PEI_WRITE%"=="" set "PEI_WRITE=on"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% PEI_WRITE=%PEI_WRITE% > test-output\billing-paymentexportimport-run.log
call mvn test "-Dtest=com.kpj.tests.Billing_page.PaymentSettlement.PaymentExportImport" -Ddevhis.postrun=off "-Dpei.write=%PEI_WRITE%" >> test-output\billing-paymentexportimport-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\billing-paymentexportimport-run.log
echo Report: %CD%\test-output\reports\Billing_PaymentExportImport.html
echo Log   : %CD%\test-output\billing-paymentexportimport-run.log
exit /b %RC%
:nocreds
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
exit /b 1
