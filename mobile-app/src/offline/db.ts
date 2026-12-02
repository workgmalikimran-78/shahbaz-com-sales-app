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
        stage TEXT NOT NULL DEFAULT 'PENDING',
        server_payment_id TEXT,
        server_payment_number TEXT,
        error_message TEXT,
        created_at TEXT NOT NULL,
        updated_at TEXT NOT NULL
      );
    `);
    // No migration framework for this on-device SQLite db - an existing install from before
    // these 3 columns existed would otherwise keep the old pending_sales schema forever, since
    // CREATE TABLE IF NOT EXISTS is a no-op once the table already exists. Each ALTER is tried
    // independently and failures (column already exists, on a fresh install) are swallowed.
    for (const column of ["vehicle_no TEXT", "reference_no TEXT", "cartage_amount REAL"]) {
      try {
        await db.execAsync(`ALTER TABLE pending_sales ADD COLUMN ${column};`);
      } catch {
        // Column already exists - expected on every run after the first since the migration.
      }
    }
    return db;
  });
  return databasePromise;
}
