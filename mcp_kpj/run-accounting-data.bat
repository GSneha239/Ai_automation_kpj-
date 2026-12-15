@echo off
rem Runs ONLY the Billing - Accounting Data test (60 scenarios).
rem NOTE: Save is ALLOWED on this screen and is clicked for real (accounting data is saved). It is never called through the service directly.
rem   Console log -> test-output\billing-accountingdata-run.log
rem   Report      -> test-output\reports\Billing_Accounting_Data.html
rem   FAIL / SKIPPED screenshots -> test-output\screenshots\
rem Needs DEVHIS_USER and DEVHIS_PASS (session:  set DEVHIS_USER=yourLogin  /  set DEVHIS_PASS=yourPassword, or once with setx).
rem DEVHIS_URL defaults to https://hisdemo.sancyberhad.com (override: set DEVHIS_URL=https://devhis.sancyberhad.com).
rem Search window for existing data: last 30 days; change with  set AD_OPTS=-Dad.daysBack=31 -Dad.maxSearchSeconds=15
@echo off
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://hisdemo.sancyberhad.com"
if "%DEVHIS_USER%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_USER 2^>nul') do set "DEVHIS_USER=%%b"
if "%DEVHIS_PASS%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_PASS 2^>nul') do set "DEVHIS_PASS=%%b"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% > test-output\billing-accountingdata-run.log
call mvn test "-Dtest=AccountingDataTest" -Ddevhis.postrun=off -Ddevhis.report.stepNumbers=off -Ddevhis.report.plain=Billing_Accounting_Data %AD_OPTS% >> test-output\billing-accountingdata-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\billing-accountingdata-run.log
echo Report : %CD%\test-output\reports\Billing_Accounting_Data.html
echo Log    : %CD%\test-output\billing-accountingdata-run.log
exit /b %RC%
:nocreds
echo DEVHIS_USER / DEVHIS_PASS are not set. Set them (or use setx once) and run again.
exit /b 2
