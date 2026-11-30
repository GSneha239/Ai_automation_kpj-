@echo off
REM ============================================================================
REM  Emergency module  ->  NHIS Test - https://nhistest.sancyberhad.com (admin Tieba)
REM
REM  Runs EVERY flow under com.kpj.tests.Emergency_page
REM  Reports : test-output-emergency-nhistest\reports\<Page>.html
REM            test-output-emergency-nhistest\SUMMARY_REPORT.html
REM  Exit code: 0 = all steps passed, 1 = one or more steps FAILED.
REM
REM  Just double-click this file. The module list lives in module-runner.bat.
REM ============================================================================
call "%~dp0module-runner.bat" nhistest emergency
