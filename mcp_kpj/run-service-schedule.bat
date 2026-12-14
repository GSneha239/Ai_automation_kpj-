@echo off
rem Runs ONLY the Billing - Service Schedule test (READ-ONLY - write calls are aborted in the browser; only searches and temporary filters are used;
rem the Save / Clear / scheduling controls are never touched).
rem   Console log -> test-output\billing-serviceschedule-run.log
rem   Report      -> test-output\reports\Billing_Service_Schedule.html
rem   FAIL / SKIPPED screenshots -> test-output\screenshots\
rem Needs DEVHIS_USER and DEVHIS_PASS (session:  set DEVHIS_USER=yourLogin  /  set DEVHIS_PASS=yourPassword, or once with setx).
rem DEVHIS_URL defaults to https://hisdemo.sancyberhad.com (override: set DEVHIS_URL=https://devhis.sancyberhad.com).
rem Existing data is found with a read-only search over the last 365 days; change with  set SS_OPTS=-Dss.daysBack=730 -Dss.scanPlans=400
@echo off
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://hisdemo.sancyberhad.com"
if "%DEVHIS_USER%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_USER 2^>nul') do set "DEVHIS_USER=%%b"
if "%DEVHIS_PASS%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_PASS 2^>nul') do set "DEVHIS_PASS=%%b"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% > test-output\billing-serviceschedule-run.log
call mvn test "-Dtest=ServiceScheduleTest" -Ddevhis.postrun=off -Ddevhis.report.stepNumbers=off -Ddevhis.report.plain=Billing_Service_Schedule %SS_OPTS% >> test-output\billing-serviceschedule-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\billing-serviceschedule-run.log
echo Report : %CD%\test-output\reports\Billing_Service_Schedule.html
echo Log    : %CD%\test-output\billing-serviceschedule-run.log
exit /b %RC%
:nocreds
echo NOCREDS %DATE% %TIME% - DEVHIS_USER / DEVHIS_PASS not set, nothing was run > test-output\billing-serviceschedule-run.log
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
exit /b 1
