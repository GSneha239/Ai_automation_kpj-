@echo off
rem Runs ONLY the Billing - Credit Note Settlement test (CreditNoteSettlementTest; READ-ONLY: write APIs are aborted in the
rem browser before they reach the server, and only known read calls may reach /api/Bill/ and /api/InternalMessaging/).
rem   Console log -> test-output\creditnotesettlement-run.log
rem   Report      -> test-output\reports\Billing_Credit_Note_Settlement.html
rem
rem Place this file in the Maven project root (mcp_kpj), next to pom.xml.
rem Needs DEVHIS_USER and DEVHIS_PASS (e.g. once:  setx DEVHIS_USER yourLogin   and   setx DEVHIS_PASS yourPassword).
rem Post-run self-healing is off (FAIL rows are application findings). No credit note is settled: Save and the Approved checkbox are never used.
rem Optional:  set CNS_FROM=dd/MM/yyyy   start of the search range (default 01/01/2026)
rem            set CNS_TO=dd/MM/yyyy     end of the search range (default today)
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%DEVHIS_USER%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_USER 2^>nul') do set "DEVHIS_USER=%%b"
if "%DEVHIS_PASS%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_PASS 2^>nul') do set "DEVHIS_PASS=%%b"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% > test-output\creditnotesettlement-run.log
call mvn test "-Dtest=com.kpj.tests.Billing_page.CreditNoteSettlementTest" "-Ddevhis.url=%DEVHIS_URL%" -Ddevhis.postrun=off >> test-output\creditnotesettlement-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\creditnotesettlement-run.log
echo Report : %CD%\test-output\reports\Billing_Credit_Note_Settlement.html
echo Log    : %CD%\test-output\creditnotesettlement-run.log
exit /b %RC%
:nocreds
echo NOCREDS %DATE% %TIME% - DEVHIS_USER / DEVHIS_PASS not set, nothing was run > test-output\creditnotesettlement-run.log
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
pause
exit /b 1
