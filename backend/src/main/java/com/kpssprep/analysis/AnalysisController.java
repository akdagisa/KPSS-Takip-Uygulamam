package com.kpssprep.analysis;

import com.kpssprep.analysis.AnalysisDtos.WeakTopicReport;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {

    private final WeakTopicService weakTopics;

    public AnalysisController(WeakTopicService weakTopics) {
        this.weakTopics = weakTopics;
    }

    @GetMapping("/weak-topics")
    public WeakTopicReport weakTopics() {
        return weakTopics.analyze();
    }
}
