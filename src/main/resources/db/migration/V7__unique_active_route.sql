-- Two ACTIVE routes with the same discipline, hold colour and grade are not allowed. Archived routes don't count,
-- so an identical route can be set again after the old one was archived.
-- If identical active routes already exist, this fails with "could not create unique index" and the app does not
-- start: archive the extra routes by hand first (deliberately not done automatically, archiving cannot be undone).
CREATE UNIQUE INDEX uq_route_active_identity ON route (discipline, hold_colour, grade_id) WHERE archived = false;
