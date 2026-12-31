@echo off
rem Runs ONLY Inventory - POS - Dispense Process (READ-ONLY: nothing is dispensed, saved or cancelled).
rem   Console log -> test-output\dispenseprocess-run.log
rem   Report      -> test-output\reports\POS_DispenseProcess.html
rem Set first:  set DEVHIS_USER=yourLogin   and   set DEVHIS_PASS=yourPassword
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% > test-output\dispenseprocess-run.log
call mvn test "-Dtest=com.kpj.tests.Inventory_page.DispenseProcess" -Ddevhis.postrun=off >> test-output\dispenseprocess-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\dispenseprocess-run.log
echo Report: %CD%\test-output\reports\POS_DispenseProcess.html
echo Log   : %CD%\test-output\dispenseprocess-run.log
exit /b %RC%
:nocreds
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
exit /b 1
