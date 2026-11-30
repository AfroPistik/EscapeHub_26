package com.team.mission.api;

public sealed interface Action permits SubmitAnswer, InspectItem, CombineEvidence {}