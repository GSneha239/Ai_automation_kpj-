@echo off
rem Runs ONLY the Ancillary Services - Equipment/Asset - Preventive Maintenance test (PreventiveMaintenanceTest; READ-ONLY: write APIs are aborted in the browser before they reach the server).
rem   Console log -> test-output\preventivemaintenance-run.log
rem   Report      -> test-output\reports\Ancillary_Services_Equipment_Preventive_Maintenance.html
rem
rem Place this file in the Maven project root (mcp_kpj), next to pom.xml.
rem Needs DEVHIS_USER and DEVHIS_PASS (e.g. once:  setx DEVHIS_USER yourLogin   and   setx DEVHIS_PASS yourPassword).
rem Values saved with setx are picked up here even before the console is restarted. No built-in account is ever used.
rem Post-run self-healing is off (FAIL rows are application findings).
rem
rem Save-validation checks run by default: Save is clicked only to see a validation message, after the write guard
rem is proven; every save request is aborted in the browser, so nothing is saved. To switch them off:
rem     run-preventivemaintenance.bat nosave
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%DEVHIS_USER%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_USER 2^>nul') do set "DEVHIS_USER=%%b"
if "%DEVHIS_PASS%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_PASS 2^>nul') do set "DEVHIS_PASS=%%b"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
set "SAVEFLAG=-Dpm.saveValidation=on"
if /i "%~1"=="nosave" set "SAVEFLAG=-Dpm.saveValidation=off"
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% %SAVEFLAG% > test-output\preventivemaintenance-run.log
call mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.Equipment_page.PreventiveMaintenanceTest" "-Ddevhis.url=%DEVHIS_URL%" -Ddevhis.postrun=off %SAVEFLAG% >> test-output\preventivemaintenance-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\preventivemaintenance-run.log
echo Report : %CD%\test-output\reports\Ancillary_Services_Equipment_Preventive_Maintenance.html
echo Log    : %CD%\test-output\preventivemaintenance-run.log
exit /b %RC%
:nocreds
echo NOCREDS %DATE% %TIME% - DEVHIS_USER / DEVHIS_PASS not set, nothing was run > test-output\preventivemaintenance-run.log
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
pause
exit /b 1
