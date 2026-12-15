@echo off
rem Runs ONLY the Billing - Credit Note Refund test (CreditNoteRefundTest; READ-ONLY: write APIs are aborted in the browser).
rem   Report -> test-output\reports\Billing_Credit_Note_Refund.html
rem Needs DEVHIS_USER and DEVHIS_PASS. Optional: set DEVHIS_URL (default https://devhis.sancyberhad.com), CNS_FROM / CNS_TO (dd/MM/yyyy).
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%DEVHIS_USER%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_USER 2^>nul') do set "DEVHIS_USER=%%b"
if "%DEVHIS_PASS%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_PASS 2^>nul') do set "DEVHIS_PASS=%%b"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
call mvn test "-Dtest=com.kpj.tests.Billing_page.CreditNoteRefundTest" "-Ddevhis.url=%DEVHIS_URL%" -Ddevhis.postrun=off > test-output\creditnoterefund-run.log 2>&1
exit /b %ERRORLEVEL%
:nocreds
echo DEVHIS_USER and DEVHIS_PASS must be set. Nothing was run.
exit /b 1
