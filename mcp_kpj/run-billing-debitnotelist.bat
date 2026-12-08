@echo off
rem Runs ONLY the Billing - Debit Note List test (FULL - WRITES REAL DATA).
rem   It SAVES 3 real debit notes for patient 1100339089 (bill OPB000000486) and Verifies / Approves / Declines / Rejects them.
rem   Validations only (nothing saved):  set DN_WRITE=off   before running.
rem   Console log -> test-output\billing-debitnotelist-run.log
rem   Report      -> test-output\reports\Billing_DebitNoteList.html
rem Needs DEVHIS_USER and DEVHIS_PASS set first:   set DEVHIS_USER=yourLogin   /   set DEVHIS_PASS=yourPassword
rem DEVHIS_URL defaults to devhis, where the test data (patient / bill) was verified.
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%DN_WRITE%"=="" set "DN_WRITE=on"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% DN_WRITE=%DN_WRITE% > test-output\billing-debitnotelist-run.log
call mvn test "-Dtest=com.kpj.tests.Billing_page.DebitNoteList" -Ddevhis.postrun=off "-Ddn.write=%DN_WRITE%" >> test-output\billing-debitnotelist-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\billing-debitnotelist-run.log
echo Report: %CD%\test-output\reports\Billing_DebitNoteList.html
echo Log   : %CD%\test-output\billing-debitnotelist-run.log
exit /b %RC%
:nocreds
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
exit /b 1
