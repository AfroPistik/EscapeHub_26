package com.team.journal;

/** Body του POST. Ο χρήστης δεν έρχεται από τον client· άγνωστα πεδία αγνοούνται. */
public record AddJournalEntryRequest(String evidenceId) {}