package com.nextroundprep.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Account-protection thresholds. */
@ConfigurationProperties(prefix = "nrp.security")
public class SecurityProperties {

    private int maxFailedLoginAttempts = 8;

    private int lockoutMinutes = 15;

    public int getMaxFailedLoginAttempts() {
        return maxFailedLoginAttempts;
    }

    public void setMaxFailedLoginAttempts(int maxFailedLoginAttempts) {
        this.maxFailedLoginAttempts = maxFailedLoginAttempts;
    }

    public int getLockoutMinutes() {
        return lockoutMinutes;
    }

    public void setLockoutMinutes(int lockoutMinutes) {
        this.lockoutMinutes = lockoutMinutes;
    }
}
