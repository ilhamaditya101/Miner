package com.silverite.miner.storage;

import com.silverite.miner.entity.MinerObject;
import com.silverite.miner.entity.ObjectType;
import com.silverite.miner.pickaxe.PickaxeManager;
import com.silverite.miner.washing.WashingZoneManager;
import org.bukkit.Material;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/** SQLite (driver bawaan Paper). Semua akses berjalan di satu thread khusus, tiap operasi satu transaksi. */
public final class DatabaseManager {
    private interface Work<T> {
        T run() throws SQLException;
    }

    private final Logger log;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "SilveriteMiner-DB");
        thread.setDaemon(true);
        return thread;
    });
    private Connection connection;

    public DatabaseManager(Logger log) {
        this.log = log;
    }

    public void open(File file) throws Exception {
        File parent = file.getAbsoluteFile().getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) throw new SQLException("Tidak bisa membuat folder " + parent);
        Class.forName("org.sqlite.JDBC");
        executor.submit(() -> {
            connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
            try (Statement st = connection.createStatement()) {
                st.execute("CREATE TABLE IF NOT EXISTS objects (id TEXT PRIMARY KEY, entity_uuid TEXT NOT NULL,"
                        + " type TEXT NOT NULL, model_id TEXT NOT NULL, world TEXT NOT NULL, x REAL, y REAL, z REAL,"
                        + " yaw REAL, pitch REAL, origin_x REAL, origin_y REAL, origin_z REAL,"
                        + " collision TEXT NOT NULL, status TEXT NOT NULL)");
                st.execute("CREATE TABLE IF NOT EXISTS collision_cells (object_id TEXT NOT NULL, x INTEGER,"
                        + " y INTEGER, z INTEGER, original TEXT NOT NULL, PRIMARY KEY (object_id, x, y, z))");
                st.execute("CREATE TABLE IF NOT EXISTS pickaxes (position INTEGER PRIMARY KEY, kind TEXT NOT NULL,"
                        + " material TEXT NOT NULL, mmo_type TEXT, mmo_id TEXT, cmd INTEGER, item TEXT NOT NULL)");
                st.execute("CREATE TABLE IF NOT EXISTS zones (id TEXT PRIMARY KEY, world TEXT NOT NULL,"
                        + " min_x INTEGER, min_y INTEGER, min_z INTEGER, max_x INTEGER, max_y INTEGER, max_z INTEGER)");
            }
            return null;
        }).get();
    }

    public List<MinerObject> loadObjects() throws Exception {
        return call(() -> {
            List<MinerObject> out = new ArrayList<>();
            try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery("SELECT * FROM objects")) {
                while (rs.next()) {
                    ObjectType type;
                    try {
                        type = ObjectType.valueOf(rs.getString("type"));
                    } catch (IllegalArgumentException e) {
                        continue;
                    }
                    MinerObject o = new MinerObject(UUID.fromString(rs.getString("id")), type, rs.getString("world"));
                    o.entityId = UUID.fromString(rs.getString("entity_uuid"));
                    o.modelId = rs.getString("model_id");
                    o.x = rs.getDouble("x");
                    o.y = rs.getDouble("y");
                    o.z = rs.getDouble("z");
                    o.yaw = (float) rs.getDouble("yaw");
                    o.pitch = (float) rs.getDouble("pitch");
                    o.originX = rs.getDouble("origin_x");
                    o.originY = rs.getDouble("origin_y");
                    o.originZ = rs.getDouble("origin_z");
                    o.collision = rs.getString("collision");
                    o.status = MinerObject.Status.valueOf(rs.getString("status"));
                    out.add(o);
                }
            }
            try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM collision_cells WHERE object_id=?")) {
                for (MinerObject o : out) {
                    ps.setString(1, o.id.toString());
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            o.cells.add(new MinerObject.Cell(rs.getInt("x"), rs.getInt("y"), rs.getInt("z"),
                                    rs.getString("original")));
                        }
                    }
                }
            }
            return out;
        });
    }

    public void saveObject(MinerObject object) throws Exception {
        call(objectWriter(object));
    }

    public void saveObjectLater(MinerObject object) {
        later(objectWriter(object));
    }

    // Nilai disalin di main thread sebelum dikirim ke thread database.
    private Work<Void> objectWriter(MinerObject o) {
        String id = o.id.toString();
        Object[] row = {id, o.entityId.toString(), o.type.name(), o.modelId, o.world, o.x, o.y, o.z,
                (double) o.yaw, (double) o.pitch, o.originX, o.originY, o.originZ, o.collision, o.status.name()};
        List<MinerObject.Cell> cells = List.copyOf(o.cells);
        return () -> {
            execute("INSERT OR REPLACE INTO objects VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", row);
            execute("DELETE FROM collision_cells WHERE object_id=?", id);
            for (MinerObject.Cell c : cells) {
                execute("INSERT INTO collision_cells VALUES (?,?,?,?,?)", id, c.x(), c.y(), c.z(), c.original());
            }
            return null;
        };
    }

    public void deleteObjectLater(UUID id) {
        later(() -> {
            execute("DELETE FROM objects WHERE id=?", id.toString());
            execute("DELETE FROM collision_cells WHERE object_id=?", id.toString());
            return null;
        });
    }

    public List<PickaxeManager.Entry> loadPickaxes() throws Exception {
        return call(() -> {
            List<PickaxeManager.Entry> out = new ArrayList<>();
            try (Statement st = connection.createStatement();
                 ResultSet rs = st.executeQuery("SELECT * FROM pickaxes ORDER BY position")) {
                while (rs.next()) {
                    Material material = Material.matchMaterial(rs.getString("material"));
                    if (material == null) continue;
                    out.add(new PickaxeManager.Entry(PickaxeManager.Kind.valueOf(rs.getString("kind")), material,
                            rs.getString("mmo_type"), rs.getString("mmo_id"), rs.getInt("cmd"), rs.getString("item")));
                }
            }
            return out;
        });
    }

    public void savePickaxes(List<PickaxeManager.Entry> entries) throws Exception {
        List<PickaxeManager.Entry> copy = List.copyOf(entries);
        call(() -> {
            execute("DELETE FROM pickaxes");
            int position = 0;
            for (PickaxeManager.Entry e : copy) {
                execute("INSERT INTO pickaxes VALUES (?,?,?,?,?,?,?)", position++, e.kind().name(),
                        e.material().name(), e.mmoType(), e.mmoId(), e.customModelData(), e.item());
            }
            return null;
        });
    }

    public List<WashingZoneManager.Zone> loadZones() throws Exception {
        return call(() -> {
            List<WashingZoneManager.Zone> out = new ArrayList<>();
            try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery("SELECT * FROM zones")) {
                while (rs.next()) {
                    out.add(new WashingZoneManager.Zone(rs.getString("id"), rs.getString("world"),
                            rs.getInt("min_x"), rs.getInt("min_y"), rs.getInt("min_z"),
                            rs.getInt("max_x"), rs.getInt("max_y"), rs.getInt("max_z")));
                }
            }
            return out;
        });
    }

    public void saveZone(WashingZoneManager.Zone z) throws Exception {
        call(() -> {
            execute("INSERT OR REPLACE INTO zones VALUES (?,?,?,?,?,?,?,?)", z.id(), z.world(),
                    z.minX(), z.minY(), z.minZ(), z.maxX(), z.maxY(), z.maxZ());
            return null;
        });
    }

    public void deleteZone(String id) throws Exception {
        call(() -> {
            execute("DELETE FROM zones WHERE id=?", id);
            return null;
        });
    }

    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) log.warning("Penulisan database belum selesai.");
            if (connection != null) connection.close();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (SQLException e) {
            log.log(Level.WARNING, "Gagal menutup database", e);
        }
    }

    private void execute(String sql, Object... values) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) ps.setObject(i + 1, values[i]);
            ps.executeUpdate();
        }
    }

    private <T> T transaction(Work<T> work) throws SQLException {
        connection.setAutoCommit(false);
        try {
            T result = work.run();
            connection.commit();
            return result;
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private <T> T call(Work<T> work) throws InterruptedException, ExecutionException {
        return executor.submit(() -> transaction(work)).get();
    }

    private void later(Work<?> work) {
        if (executor.isShutdown()) return;
        executor.execute(() -> {
            try {
                transaction(work);
            } catch (SQLException | RuntimeException e) {
                log.log(Level.SEVERE, "Gagal menulis database", e);
            }
        });
    }
}
