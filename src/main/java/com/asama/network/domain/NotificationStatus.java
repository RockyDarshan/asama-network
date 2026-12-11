package com.asama.network.domain;

/** NOTIFIED = passed routing and was sent the post. SKIPPED = evaluated but not sent (audited too). */
public enum NotificationStatus {
    NOTIFIED, SKIPPED
}
