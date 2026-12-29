@echo off
rem Billing - Service Tracking. Nothing is saved or changed.
rem   set DEVHIS_USER=yourLogin   set DEVHIS_PASS=yourPassword
rem   Report -> test-output\reports\Billing_Service_Tracking.html    Log -> test-output\billing-servicetracking-run.log
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%DEVHIS_USER%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_USER 2^>nul') do set "DEVHIS_USER=%%b"
if "%DEVHIS_PASS%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_PASS 2^>nul') do set "DEVHIS_PASS=%%b"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
call mvn test "-Dtest=ServiceTracking" -Ddevhis.postrun=off -Ddevhis.report.stepNumbers=off -Ddevhis.report.plain=Billing_Service_Tracking > test-output\billing-servicetracking-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% >> test-output\billing-servicetracking-run.log
echo Report : %CD%\test-output\reports\Billing_Service_Tracking.html
exit /b %RC%
:nocreds
echo DEVHIS_USER and DEVHIS_PASS must be set. Nothing was run.
exit /b 1
