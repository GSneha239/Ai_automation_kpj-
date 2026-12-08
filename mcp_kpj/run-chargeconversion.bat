@echo off
rem Runs ONLY the Billing - Charge Conversion test (ChargeConversionTest; READ-ONLY: write APIs are aborted in the
rem browser before they reach the server, and only GetServices may reach /api/ChargeConversion/).
rem   Console log -> test-output\chargeconversion-run.log
rem   Report      -> test-output\reports\Billing_Charge_Conversion.html
rem
rem Place this file in the Maven project root (mcp_kpj), next to pom.xml.
rem Needs DEVHIS_USER and DEVHIS_PASS (e.g. once:  setx DEVHIS_USER yourLogin   and   setx DEVHIS_PASS yourPassword).
rem Post-run self-healing is off (FAIL rows are application findings). No charge is converted: Convert is clicked only for its validation messages.
rem Optional:  set CC_MRN=MRN  for a patient with two payors and services (default 1100338643); CC_SELF_MRN, CC_LARGE_MRN, CC_INVALID_MRN
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%DEVHIS_USER%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_USER 2^>nul') do set "DEVHIS_USER=%%b"
if "%DEVHIS_PASS%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_PASS 2^>nul') do set "DEVHIS_PASS=%%b"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% > test-output\chargeconversion-run.log
call mvn test "-Dtest=com.kpj.tests.Billing_page.ChargeConversionTest" "-Ddevhis.url=%DEVHIS_URL%" -Ddevhis.postrun=off >> test-output\chargeconversion-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\chargeconversion-run.log
echo Report : %CD%\test-output\reports\Billing_Charge_Conversion.html
echo Log    : %CD%\test-output\chargeconversion-run.log
exit /b %RC%
:nocreds
echo NOCREDS %DATE% %TIME% - DEVHIS_USER / DEVHIS_PASS not set, nothing was run > test-output\chargeconversion-run.log
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
pause
exit /b 1
