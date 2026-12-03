// tests/journal.test.js
const test = require("node:test");
const assert = require("node:assert/strict");
const express = require("express");
const request = require("supertest");
const { JournalService } = require("../services/journalService");
const { createJournalRouter } = require("../routes/journalRoutes");

function createTestApp({ unlockedSet = new Set() } = {}) {
  const savedEntries = [];
  const publishedEvents = [];

  const journalRepository = {
    async findBySessionAndEvidence(sessionId, evidenceId) {
      return savedEntries.find(
        (e) => e.sessionId === sessionId && e.evidenceId === evidenceId
      );
    },
    async findBySession(sessionId) {
      return savedEntries.filter((e) => e.sessionId === sessionId);
    },
    async save(entry) {
      const record = { ...entry, id: savedEntries.length + 1 };
      savedEntries.push(record);
      return record;
    },
  };

  const evidenceService = {
    async isEvidenceUnlocked({ sessionId, evidenceId }) {
      return unlockedSet.has(`${sessionId}:${evidenceId}`);
    },
  };

  const broadcaster = {
    subscribers: new Map(),
    subscribe(sessionId, fn) {
      if (!this.subscribers.has(sessionId)) {
        this.subscribers.set(sessionId, new Set());
      }
      this.subscribers.get(sessionId).add(fn);
      return () => this.subscribers.get(sessionId).delete(fn);
    },
    publish(sessionId, payload) {
      publishedEvents.push({ sessionId, payload });
      const listeners = this.subscribers.get(sessionId);
      if (listeners) {
        for (const fn of listeners) fn(payload);
      }
    },
  };

  const journalService = new JournalService({
    journalRepository,
    evidenceService,
    broadcaster,
  });

  const app = express();
  app.use(express.json());
  app.use(createJournalRouter({ journalService, broadcaster }));

  return { app, publishedEvents };
}

test("Προσθήκη αποκαλυμμένου στοιχείου στο ημερολόγιο και ενημέρωση ομάδας", async () => {
  const { app, publishedEvents } = createTestApp({
    unlockedSet: new Set(["sess-1:ev-101"]),
  });

  const res = await request(app)
    .post("/api/sessions/sess-1/journal")
    .send({ evidenceId: "ev-101", playerId: "player-1" });

  assert.equal(res.status, 201);
  assert.equal(res.body.sessionId, "sess-1");
  assert.equal(res.body.evidenceId, "ev-101");
  assert.equal(res.body.addedBy, "player-1");
  assert.ok(res.body.timestamp);

  assert.equal(publishedEvents.length, 1);
  assert.equal(publishedEvents[0].sessionId, "sess-1");
  assert.equal(publishedEvents[0].payload.type, "JOURNAL_ENTRY_ADDED");
});

test("Απόρριψη προσθήκης μη αποκαλυμμένου στοιχείου με 403", async () => {
  const { app, publishedEvents } = createTestApp({
    unlockedSet: new Set(),
  });

  const res = await request(app)
    .post("/api/sessions/sess-1/journal")
    .send({ evidenceId: "ev-locked", playerId: "player-1" });

  assert.equal(res.status, 403);
  assert.equal(publishedEvents.length, 0);
});
