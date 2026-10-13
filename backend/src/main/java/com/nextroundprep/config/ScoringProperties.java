package com.nextroundprep.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Default assessment weights (spec 11). Administrators can override these per
 * template; the scoring service normalises whatever weights apply so that
 * unselected sections never silently deflate the overall score.
 */
@ConfigurationProperties(prefix = "nrp.scoring")
public class ScoringProperties {

    private BigDecimal defaultObjectiveWeight = new BigDecimal("30");

    private BigDecimal defaultCodingWeight = new BigDecimal("50");

    private BigDecimal defaultBehavioralWeight = new BigDecimal("20");

    public BigDecimal getDefaultObjectiveWeight() {
        return defaultObjectiveWeight;
    }

    public void setDefaultObjectiveWeight(BigDecimal defaultObjectiveWeight) {
        this.defaultObjectiveWeight = defaultObjectiveWeight;
    }

    public BigDecimal getDefaultCodingWeight() {
        return defaultCodingWeight;
    }

    public void setDefaultCodingWeight(BigDecimal defaultCodingWeight) {
        this.defaultCodingWeight = defaultCodingWeight;
    }

    public BigDecimal getDefaultBehavioralWeight() {
        return defaultBehavioralWeight;
    }

    public void setDefaultBehavioralWeight(BigDecimal defaultBehavioralWeight) {
        this.defaultBehavioralWeight = defaultBehavioralWeight;
    }
}
