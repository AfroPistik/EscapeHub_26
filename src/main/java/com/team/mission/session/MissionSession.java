package com.team.mission.session;

import com.team.mission.api.MissionState;
import com.team.mission.model.Status;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.generator.EventType;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

@Entity
@Table(name = "mission_sessions")
public class MissionSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Optimistic locking: αν δύο ενέργειες γράψουν ταυτόχρονα, η δεύτερη αποτυγχάνει (409). */
    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(name = "mission_id", nullable = false, length = 100)
    private String missionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MissionSessionStatus status;

    @Column(name = "started_by", nullable = false)
    private Long startedBy;

    @Generated(event = EventType.INSERT)
    @Column(name = "started_at", nullable = false, insertable = false, updatable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "revealed_evidence_ids", nullable = false)
    private List<String> revealedEvidenceIds = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "unlocked_stage_ids", nullable = false)
    private List<String> unlockedStageIds = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "solved_puzzle_ids", nullable = false)
    private List<String> solvedPuzzleIds = new ArrayList<>();

    public Long getId() {
        return id;
    }

    public long getVersion() {
        return version;
    }

    public Long getTeamId() {
        return teamId;
    }

    public void setTeamId(Long teamId) {
        this.teamId = teamId;
    }

    public String getMissionId() {
        return missionId;
    }

    public void setMissionId(String missionId) {
        this.missionId = missionId;
    }

    public MissionSessionStatus getStatus() {
        return status;
    }

    public void setStatus(MissionSessionStatus status) {
        this.status = status;
    }

    public Long getStartedBy() {
        return startedBy;
    }

    public void setStartedBy(Long startedBy) {
        this.startedBy = startedBy;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    /** Η αποθηκευμένη πρόοδος ως {@link MissionState} για τη μηχανή αποστολής. */
    public MissionState toState() {
        return new MissionState(
                Set.copyOf(revealedEvidenceIds),
                Set.copyOf(unlockedStageIds),
                Set.copyOf(solvedPuzzleIds),
                Status.valueOf(status.name()));
    }

    /**
     * Αποθηκεύει τα σύνολα της νέας κατάστασης. Το status και η ώρα ολοκλήρωσης
     * ενημερώνονται από το MissionSessionCompletionService (#164).
     */
    public void updateProgress(MissionState state) {
        this.revealedEvidenceIds = new ArrayList<>(new TreeSet<>(state.revealedEvidenceIds()));
        this.unlockedStageIds = new ArrayList<>(new TreeSet<>(state.unlockedStageIds()));
        this.solvedPuzzleIds = new ArrayList<>(new TreeSet<>(state.solvedPuzzleIds()));
    }
}