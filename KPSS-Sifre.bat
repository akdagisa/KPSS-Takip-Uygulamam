@echo off
rem KPSS Takip - giris bilgilerini (kullanici adi ve sifre) belirler veya yeniler.
rem Asil isi scripts\sifre.ps1 yapar.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\sifre.ps1"
