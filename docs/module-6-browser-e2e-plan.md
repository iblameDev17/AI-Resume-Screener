# Module 6 Browser E2E Handoff

This handoff is for Antigravity/browser verification only. Do not start Module 7 from this document.

## Scope

Verify the Recruitment Chat UI against a local backend with seeded or manually prepared test data. Do not connect to live Neon unless the operator explicitly chooses to run the separate manual SQL verification script.

## Required Checks

1. Open the app and authenticate as a recruiter.
2. Navigate to Recruitment Chat.
3. Confirm the first visible state does not expose embedding model names, embedding dimensions, source hashes, or configuration hashes.
4. Select a job with no prepared knowledge and confirm the chat input is disabled with a clear prepare-first message.
5. Click the refresh icon to prepare candidate knowledge and confirm duplicate clicks do not start duplicate visible operations.
6. Confirm READY and PARTIAL states allow questions; EMPTY, NOT_PREPARED, INDEXING, STALE, and FAILED states block questions.
7. Ask a question and confirm the assistant response includes grounded source citations with candidate name, resume file name, and excerpt.
8. Confirm pressing Enter sends a question and Shift+Enter inserts a newline.
9. Switch jobs while status/session loading is in flight and confirm old sessions/messages do not appear in the new job.
10. Create and delete a chat session; confirm the delete icon has an accessible name and the deleted session disappears.
11. Delete a resume used in older citations, reopen the chat, and confirm deleted-source excerpts are scrubbed.
12. Confirm the UI remains usable on a narrow mobile viewport without overlapping controls.

## Explicit Non-Scope

- Do not verify Module 7 behavior.
- Do not run destructive database cleanup outside disposable/local data.
- Do not paste real candidate private data into prompts or screenshots.
- Do not expose raw embedding vectors, model internals, hashes, or stack traces in screenshots.

## Evidence to Capture

- Screenshot of each major status state if available.
- Screenshot of one answered question with citations.
- Screenshot or accessibility tree evidence for the delete conversation button label.
- Notes on any console errors, failed requests, overlap, or stale job/session state.