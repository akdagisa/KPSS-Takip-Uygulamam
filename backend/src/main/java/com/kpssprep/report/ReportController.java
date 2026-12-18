package com.kpssprep.report;

import com.kpssprep.report.ReportDtos.PeriodReport;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    /** ?date=2026-12-18 -> o tarihin içinde olduğu hafta (Pzt-Paz). Boşsa bu hafta. */
    @GetMapping("/weekly")
    public PeriodReport weekly(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return reports.weekly(date);
    }

    /** ?month=2026-12. Boşsa bu ay. */
    @GetMapping("/monthly")
    public PeriodReport monthly(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return reports.monthly(month);
    }
}
