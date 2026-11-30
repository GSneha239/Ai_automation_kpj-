@echo off
REM ============================================================================
REM  Billing module  ->  devhis (default URL built into the jar)
REM
REM  Runs EVERY flow under com.kpj.tests.Billing_page
REM  Reports : test-output-billing-devhis\reports\<Page>.html
REM            test-output-billing-devhis\SUMMARY_REPORT.html
REM  Exit code: 0 = all steps passed, 1 = one or more steps FAILED.
REM
REM  Just double-click this file. The module list lives in module-runner.bat.
REM ============================================================================
call "%~dp0module-runner.bat" devhis billing
