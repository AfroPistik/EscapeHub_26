package com.team.mission.api;

public sealed interface ApplyResult permits Applied, Rejected, StepAccepted, ContributionAccepted {}
