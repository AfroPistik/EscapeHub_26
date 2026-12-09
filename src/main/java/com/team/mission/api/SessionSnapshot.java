package com.team.mission.api;

/** Ό,τι χρειάζονται τα άλλα squads από μια session: ποια ομάδα, ποια αποστολή, πού βρίσκεται. */
public record SessionSnapshot(long sessionId, long teamId, String missionId, MissionState state) {
}