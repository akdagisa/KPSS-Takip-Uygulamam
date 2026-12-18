@echo off
rem KPSS Takip - otomatik yedeklerin kaydedilecegi klasoru sec (or. Google Drive).
rem Asil isi scripts\yedek-klasoru.ps1 yapar.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\yedek-klasoru.ps1"
