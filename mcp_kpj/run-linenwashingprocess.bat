@echo off
rem Runs ONLY the Ancillary Services - Linen - Linen Washing Process test (LinenWashingProcessTest; READ-ONLY: write APIs are aborted in the
rem browser before they reach the server, and only known read calls may reach /api/LinenWashingProcess/).
rem   Console log -> test-output\linenwashingprocess-run.log
rem   Report      -> test-output\reports\Ancillary_Services_Linen_Linen_Washing_Process.html
rem
rem Place this file in the Maven project root (mcp_kpj), next to pom.xml.
rem Needs DEVHIS_USER and DEVHIS_PASS (e.g. once:  setx DEVHIS_USER yourLogin   and   setx DEVHIS_PASS yourPassword).
rem Post-run self-healing is off (FAIL rows are application findings). Save, export and print are never clicked.
rem Optional:  set LWP_STORE=<store name>   store used for the item lookup (default Housekeeping)
rem            set LWP_LOOKUP_TIMEOUT_MS=<ms>   wait for the slow item lookup (default 120000)
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%DEVHIS_USER%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_USER 2^>nul') do set "DEVHIS_USER=%%b"
if "%DEVHIS_PASS%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_PASS 2^>nul') do set "DEVHIS_PASS=%%b"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% > test-output\linenwashingprocess-run.log
call mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.Linen_page.LinenWashingProcessTest" "-Ddevhis.url=%DEVHIS_URL%" -Ddevhis.postrun=off >> test-output\linenwashingprocess-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\linenwashingprocess-run.log
echo Report : %CD%\test-output\reports\Ancillary_Services_Linen_Linen_Washing_Process.html
echo Log    : %CD%\test-output\linenwashingprocess-run.log
exit /b %RC%
:nocreds
echo NOCREDS %DATE% %TIME% - DEVHIS_USER / DEVHIS_PASS not set, nothing was run > test-output\linenwashingprocess-run.log
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
pause
exit /b 1
