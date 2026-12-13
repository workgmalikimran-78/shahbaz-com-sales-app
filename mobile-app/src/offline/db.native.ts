import { type SQLiteDatabase, openDatabaseAsync } from "expo-sqlite";

/**
 * One local SQLite database holds the salesman's offline sales and payment queues. This is
 * deliberately separate from any server-side table - a row here represents "a sale/payment this
 * device wants the server to have", not a cached copy of a server entity. See
 * docs/OFFLINE_SYNC_DESIGN.md.
 */
let databasePromise: Promise<SQLiteDatabase> | null = null;

export function getDatabase(): Promise<SQLiteDatabase> {
  databasePromise ??= openDatabaseAsync("sales_app_offline.db").then(async (db) => {
    await db.execAsync(`
      CREATE TABLE IF NOT EXISTS pending_sales (
        id TEXT PRIMARY KEY NOT NULL,
        customer_id TEXT NOT NULL,
        customer_name TEXT NOT NULL,
        items_json TEXT NOT NULL,
        estimated_grand_total REAL NOT NULL,
        stage TEXT NOT NULL DEFAULT 'DRAFT_PENDING',
        server_sale_id TEXT,
        server_sale_number TEXT,
        error_message TEXT,
        vehicle_no TEXT,
        reference_no TEXT,
        cartage_amount REAL,
        comments TEXT,
        invoice_date TEXT,
        created_at TEXT NOT NULL,
        updated_at TEXT NOT NULL
      );
      CREATE TABLE IF NOT EXISTS pending_payments (
        id TEXT PRIMARY KEY NOT NULL,
        customer_id TEXT NOT NULL,
        customer_name TEXT NOT NULL,
        amount REAL NOT NULL,
        payment_method TEXT NOT NULL,
        allocations_json TEXT NOT NULL,
        stage TEXT NOT NULL DEFAULT 'DRAFT_PENDING',
        server_payment_id TEXT,
        server_payment_number TEXT,
        error_message TEXT,
        notes TEXT,
        discount_amount REAL,
        related_payment_id TEXT,
        payment_date TEXT,
        created_at TEXT NOT NULL,
        updated_at TEXT NOT NULL
      );
    `);
    // No migration framework for this on-device SQLite db - an existing install from before
    // these columns existed would otherwise keep the old schema forever, since
    // CREATE TABLE IF NOT EXISTS is a no-op once the table already exists. Each ALTER is tried
    // independently and failures (column already exists, on a fresh install) are swallowed.
    for (const column of [
      "vehicle_no TEXT",
      "reference_no TEXT",
      "cartage_amount REAL",
      "comments TEXT",
      "invoice_date TEXT",
      // Default 'SYNCED' (not 'DRAFT_SYNCED') preserves pre-existing rows' old behavior: they
      // were queued before drafts could rest unposted, so they should keep auto-chaining to post.
      "intended_stage TEXT NOT NULL DEFAULT 'SYNCED'",
    ]) {
      try {
        await db.execAsync(`ALTER TABLE pending_sales ADD COLUMN ${column};`);
      } catch {
        // Column already exists - expected on every run after the first since the migration.
      }
    }
    for (const column of [
      "notes TEXT",
      "discount_amount REAL",
      "related_payment_id TEXT",
      "payment_date TEXT",
      "intended_stage TEXT NOT NULL DEFAULT 'SYNCED'",
    ]) {
      try {
        await db.execAsync(`ALTER TABLE pending_payments ADD COLUMN ${column};`);
      } catch {
        // Column already exists - expected on every run after the first since the migration.
      }
    }
    // Pre-existing installs' rows predate the draft/post split and were always "record
    // immediately" - PENDING is gone from the stage enum, so remap it forward to the equivalent
    // new starting stage rather than leaving rows the rest of the app's type no longer describes.
    await db.execAsync("UPDATE pending_payments SET stage = 'DRAFT_PENDING' WHERE stage = 'PENDING';");
    return db;
  });
  return databasePromise;
}
