#!/usr/bin/env bash
# Fails when the Room @Database version is bumped without the exported schema
# JSON for the new version and a JVM migration test change in the same diff.
# Usage: scripts/check-room-schema.sh <base-sha>
set -euo pipefail

BASE="${1:-}"
DB=app/src/main/java/com/fadhli/sonata/data/db/SonataDatabase.kt
SCHEMA_DIR=app/schemas/com.fadhli.sonata.data.db.SonataDatabase

if [ -z "$BASE" ] || [ "$BASE" = "0000000000000000000000000000000000000000" ] || ! git cat-file -e "$BASE^{commit}" 2>/dev/null; then
  echo "No usable base commit; skipping Room schema guard."
  exit 0
fi

version_of() { sed -n 's/^[[:space:]]*version = \([0-9]\+\),.*/\1/p' | head -n1; }

old=$(git show "$BASE:$DB" 2>/dev/null | version_of || true)
new=$(version_of < "$DB")

if [ -z "$old" ] || [ -z "$new" ] || [ "$old" = "$new" ]; then
  echo "Room version unchanged (${old:-?} -> ${new:-?})."
  exit 0
fi

echo "Room version bumped $old -> $new; checking schema JSON, migration and migration test."
fail=0

if [ ! -f "$SCHEMA_DIR/$new.json" ] || git diff --quiet "$BASE" -- "$SCHEMA_DIR/$new.json" 2>/dev/null && git cat-file -e "$BASE:$SCHEMA_DIR/$new.json" 2>/dev/null; then
  echo "::error::Missing new exported schema $SCHEMA_DIR/$new.json."
  fail=1
fi

if ! grep -Eq "AutoMigration\(from = $old, to = $new|Migration\($old, ?$new\)|MIGRATION_${old}_${new}" "$DB" app/src/main -r; then
  echo "::error::No migration $old -> $new found in app/src/main."
  fail=1
fi

if ! git diff --name-only "$BASE" -- 'app/src/test' | grep -qi 'migration'; then
  echo "::error::No migration test (app/src/test/**/*Migration*) was added or changed in this diff."
  fail=1
fi

exit $fail
