@echo off
rem KPSS Takip - GitHub'daki son surumu indirir ve uygulamayi yeniden baslatir.
rem Asil isi scripts\guncelle.ps1 yapar.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\guncelle.ps1"
