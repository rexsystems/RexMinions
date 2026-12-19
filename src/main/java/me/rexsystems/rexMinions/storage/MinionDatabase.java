package me.rexsystems.rexMinions.storage;

import me.rexsystems.rexMinions.RexMinions;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * SQLite storage. Writes never run on a server thread: saves are coalesced per minion and flushed
 * by one background thread every settings.save-interval-seconds, and on shutdown.
 */
public final class MinionDatabase {

    /** Columns added after 1.0.0, with their SQL type. Added with ALTER TABLE when missing. */
    private static final Map<String, String> ADDED_COLUMNS = new LinkedHashMap<>();

    static {
        ADDED_COLUMNS.put("skin", "TEXT NOT NULL DEFAULT ''");
        ADDED_COLUMNS.put("upgrades", "TEXT NOT NULL DEFAULT ''");
        ADDED_COLUMNS.put("fuel", "TEXT");
        ADDED_COLUMNS.put("fuel_left", "INTEGER NOT NULL DEFAULT 0");
        ADDED_COLUMNS.put("fuel_speed", "DOUBLE NOT NULL DEFAULT 1");
        ADDED_COLUMNS.put("stat_actions", "INTEGER NOT NULL DEFAULT 0");
        ADDED_COLUMNS.put("stat_items", "INTEGER NOT NULL DEFAULT 0");
        ADDED_COLUMNS.put("stat_earned", "DOUBLE NOT NULL DEFAULT 0");
        ADDED_COLUMNS.put("placed_at", "INTEGER NOT NULL DEFAULT 0");
    }

    private final RexMinions plugin;
    private final Map<UUID, StoredMinion> pending = new ConcurrentHashMap<>();
    private ScheduledExecutorService writer;
    private Connection connection;

    public MinionDatabase(RexMinions plugin) {
        this.plugin = plugin;
    }

    public synchronized void open() throws SQLException {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            throw new SQLException("Could not create the data folder.");
        }
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException ex) {
            throw new SQLException("SQLite driver is missing from the jar.", ex);
        }
        File file = new File(plugin.getDataFolder(), "minions.db");
        connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout=5000");
            statement.execute("PRAGMA journal_mode=WAL");
            statement.execute("PRAGMA synchronous=NORMAL");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS minions (
                        id TEXT PRIMARY KEY,
                        type TEXT NOT NULL,
                        level INTEGER NOT NULL,
                        world TEXT NOT NULL,
                        x DOUBLE NOT NULL,
                        y DOUBLE NOT NULL,
                        z DOUBLE NOT NULL,
                        yaw DOUBLE NOT NULL,
                        owner TEXT NOT NULL,
                        tool TEXT,
                        storage TEXT,
                        link_world TEXT,
                        link_x INTEGER,
                        link_y INTEGER,
                        link_z INTEGER,
                        balance DOUBLE NOT NULL DEFAULT 0,
                        cursor INTEGER NOT NULL DEFAULT 0
                    )
                    """);
        }
        migrate();
        startWriter();
    }

    private void migrate() throws SQLException {
        Set<String> present = new HashSet<>();
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("PRAGMA table_info(minions)")) {
            while (result.next()) {
                present.add(result.getString("name").toLowerCase(java.util.Locale.ROOT));
            }
        }
        int added = 0;
        for (Map.Entry<String, String> column : ADDED_COLUMNS.entrySet()) {
            if (present.contains(column.getKey())) {
                continue;
            }
            try (Statement statement = connection.createStatement()) {
                statement.execute("ALTER TABLE minions ADD COLUMN " + column.getKey() + " " + column.getValue());
                added++;
            }
        }
        if (added > 0) {
            plugin.getLogger().info("Upgraded minions.db (" + added + " new column(s)). Existing minions were kept.");
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE INDEX IF NOT EXISTS minions_owner ON minions(owner)");
        }
    }

    private void startWriter() {
        writer = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "RexMinions-DB");
            thread.setDaemon(true);
            return thread;
        });
        long interval = Math.max(1, plugin.config().saveIntervalSeconds());
        writer.scheduleWithFixedDelay(this::flushSafely, interval, interval, TimeUnit.SECONDS);
    }

    private void flushSafely() {
        try {
            flush();
        } catch (Throwable failure) {
            plugin.getLogger().warning("Could not write minions.db: " + failure.getMessage());
        }
    }

    public synchronized List<StoredMinion> loadAll() {
        List<StoredMinion> rows = new ArrayList<>();
        if (connection == null) {
            return rows;
        }
        try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM minions");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                try {
                    rows.add(read(result));
                } catch (RuntimeException broken) {
                    plugin.getLogger().warning("Skipped a broken row in minions.db: " + broken.getMessage());
                }
            }
        } catch (SQLException ex) {
            plugin.getLogger().warning("Could not read minions.db: " + ex.getMessage());
        }
        return rows;
    }

    private static StoredMinion read(ResultSet result) throws SQLException {
        return new StoredMinion(
                UUID.fromString(result.getString("id")),
                result.getString("type"),
                result.getInt("level"),
                result.getString("world"),
                result.getDouble("x"),
                result.getDouble("y"),
                result.getDouble("z"),
                (float) result.getDouble("yaw"),
                UUID.fromString(result.getString("owner")),
                result.getString("tool"),
                result.getString("storage"),
                result.getString("link_world"),
                boxed(result, "link_x"),
                boxed(result, "link_y"),
                boxed(result, "link_z"),
                result.getDouble("balance"),
                result.getInt("cursor"),
                text(result.getString("skin")),
                text(result.getString("upgrades")),
                result.getString("fuel"),
                result.getLong("fuel_left"),
                result.getDouble("fuel_speed"),
                result.getLong("stat_actions"),
                result.getLong("stat_items"),
                result.getDouble("stat_earned"),
                result.getLong("placed_at")
        );
    }

    /** Queues a write. The latest snapshot of a minion wins; nothing touches the disk on this thread. */
    public void save(StoredMinion row) {
        if (row == null || row.id() == null) {
            return;
        }
        pending.put(row.id(), row);
    }

    /** Writes queued saves soon instead of waiting for the interval. */
    public void requestFlush() {
        ScheduledExecutorService current = writer;
        if (current != null && !current.isShutdown()) {
            current.execute(this::flushSafely);
        }
    }

    public void delete(UUID id) {
        if (id == null) {
            return;
        }
        pending.remove(id);
        ScheduledExecutorService current = writer;
        if (current == null || current.isShutdown()) {
            deleteNow(id);
            return;
        }
        current.execute(() -> deleteNow(id));
    }

    private synchronized void deleteNow(UUID id) {
        if (connection == null) {
            return;
        }
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM minions WHERE id = ?")) {
            statement.setString(1, id.toString());
            statement.executeUpdate();
        } catch (SQLException ex) {
            plugin.getLogger().warning("Could not delete minion " + id + ": " + ex.getMessage());
        }
    }

    public synchronized void flush() {
        if (connection == null || pending.isEmpty()) {
            return;
        }
        List<StoredMinion> batch = new ArrayList<>();
        for (UUID id : List.copyOf(pending.keySet())) {
            StoredMinion row = pending.remove(id);
            if (row != null) {
                batch.add(row);
            }
        }
        if (batch.isEmpty()) {
            return;
        }
        String sql = """
                INSERT INTO minions (
                    id, type, level, world, x, y, z, yaw, owner, tool, storage,
                    link_world, link_x, link_y, link_z, balance, cursor,
                    skin, upgrades, fuel, fuel_left, fuel_speed, stat_actions, stat_items, stat_earned, placed_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    type = excluded.type, level = excluded.level, world = excluded.world,
                    x = excluded.x, y = excluded.y, z = excluded.z, yaw = excluded.yaw, owner = excluded.owner,
                    tool = excluded.tool, storage = excluded.storage,
                    link_world = excluded.link_world, link_x = excluded.link_x, link_y = excluded.link_y, link_z = excluded.link_z,
                    balance = excluded.balance, cursor = excluded.cursor,
                    skin = excluded.skin, upgrades = excluded.upgrades, fuel = excluded.fuel,
                    fuel_left = excluded.fuel_left, fuel_speed = excluded.fuel_speed,
                    stat_actions = excluded.stat_actions, stat_items = excluded.stat_items,
                    stat_earned = excluded.stat_earned, placed_at = excluded.placed_at
                """;
        boolean auto = true;
        try {
            auto = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                for (StoredMinion row : batch) {
                    bind(statement, row);
                    statement.addBatch();
                }
                statement.executeBatch();
            }
            connection.commit();
        } catch (SQLException ex) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {
            }
            for (StoredMinion row : batch) {
                pending.putIfAbsent(row.id(), row);
            }
            plugin.getLogger().warning("Could not save " + batch.size() + " minion(s), will retry: " + ex.getMessage());
        } finally {
            try {
                connection.setAutoCommit(auto);
            } catch (SQLException ignored) {
            }
        }
    }

    private static void bind(PreparedStatement statement, StoredMinion row) throws SQLException {
        statement.setString(1, row.id().toString());
        statement.setString(2, row.type());
        statement.setInt(3, row.level());
        statement.setString(4, row.world());
        statement.setDouble(5, row.x());
        statement.setDouble(6, row.y());
        statement.setDouble(7, row.z());
        statement.setDouble(8, row.yaw());
        statement.setString(9, row.owner().toString());
        statement.setString(10, row.tool());
        statement.setString(11, row.storage());
        statement.setString(12, row.linkWorld());
        if (row.linkX() == null || row.linkY() == null || row.linkZ() == null) {
            statement.setNull(13, java.sql.Types.INTEGER);
            statement.setNull(14, java.sql.Types.INTEGER);
            statement.setNull(15, java.sql.Types.INTEGER);
        } else {
            statement.setInt(13, row.linkX());
            statement.setInt(14, row.linkY());
            statement.setInt(15, row.linkZ());
        }
        statement.setDouble(16, row.balance());
        statement.setInt(17, row.cursor());
        statement.setString(18, text(row.skin()));
        statement.setString(19, text(row.upgrades()));
        statement.setString(20, row.fuel());
        statement.setLong(21, row.fuelLeft());
        statement.setDouble(22, row.fuelSpeed());
        statement.setLong(23, row.statActions());
        statement.setLong(24, row.statItems());
        statement.setDouble(25, row.statEarned());
        statement.setLong(26, row.placedAt());
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    private static Integer boxed(ResultSet result, String column) throws SQLException {
        int value = result.getInt(column);
        return result.wasNull() ? null : value;
    }

    public int pendingWrites() {
        return pending.size();
    }

    public void close() {
        ScheduledExecutorService current = writer;
        writer = null;
        if (current != null) {
            current.shutdown();
            try {
                if (!current.awaitTermination(10, TimeUnit.SECONDS)) {
                    current.shutdownNow();
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
        flush();
        synchronized (this) {
            if (connection == null) {
                return;
            }
            try {
                connection.close();
            } catch (SQLException ex) {
                plugin.getLogger().warning("Could not close minions.db: " + ex.getMessage());
            }
            connection = null;
        }
    }

    public record StoredMinion(
            UUID id,
            String type,
            int level,
            String world,
            double x,
            double y,
            double z,
            float yaw,
            UUID owner,
            String tool,
            String storage,
            String linkWorld,
            Integer linkX,
            Integer linkY,
            Integer linkZ,
            double balance,
            int cursor,
            String skin,
            String upgrades,
            String fuel,
            long fuelLeft,
            double fuelSpeed,
            long statActions,
            long statItems,
            double statEarned,
            long placedAt
    ) {
    }
}
