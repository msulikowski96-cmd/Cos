import app from "./app";
import { logger } from "./lib/logger";
import { bootstrapAuth } from "./lib/auth";
import { dbMode, initDatabase } from "@workspace/db";
import { startTierCollector } from "./tier/collector";

const rawPort = process.env["PORT"];

if (!rawPort) {
  throw new Error(
    "PORT environment variable is required but was not provided.",
  );
}

const port = Number(rawPort);

if (Number.isNaN(port) || port <= 0) {
  throw new Error(`Invalid PORT value: "${rawPort}"`);
}

await initDatabase();
await bootstrapAuth();

app.listen(port, (err) => {
  if (err) {
    logger.error({ err }, "Error listening on port");
    process.exit(1);
  }

  logger.info({ port }, "Server listening");
  // zbieranie meczów do tier listy w tle (tylko z bazą PostgreSQL albo TIER_COLLECTOR=on)
  startTierCollector({ hasDatabase: dbMode === "postgres", log: (msg) => logger.info(msg) });
});
