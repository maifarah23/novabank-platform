package com.bank.onboarding.onboardingservice.features.accountopening.entity;

import com.bank.onboarding.onboardingservice.features.accountopening.enums.ApplicationStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "ApplicationStatusHistory", schema = "dbo")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ApplicationStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "HistoryID")
    private Long historyId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ApplicationID", nullable = false, updatable = false)
    private OnboardingApplication application;

    @Column(name = "FromStatus", length = 30, updatable = false)
    private ApplicationStatus fromStatus;

    @Column(name = "ToStatus", nullable = false, length = 30, updatable = false)
    private ApplicationStatus toStatus;

    @Column(name = "ChangedBy", nullable = false, length = 50, updatable = false)
    private String changedBy;

    @Column(name = "ChangeDate", nullable = false, insertable = false, updatable = false)
    private LocalDateTime changeDate;

    @Column(name = "Notes", length = 300, updatable = false)
    private String notes;

    // Only OnboardingApplication (same package) can create a history row
    static ApplicationStatusHistory of(OnboardingApplication application,
                                       ApplicationStatus fromStatus,
                                       ApplicationStatus toStatus,
                                       String changedBy,
                                       String notes) {
        ApplicationStatusHistory history = new ApplicationStatusHistory();
        history.application = application;
        history.fromStatus = fromStatus;
        history.toStatus = toStatus;
        history.changedBy = changedBy;
        history.notes = notes;
        return history;
    }
}
