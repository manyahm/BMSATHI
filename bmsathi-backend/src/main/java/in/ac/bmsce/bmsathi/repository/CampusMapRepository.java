package in.ac.bmsce.bmsathi.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class CampusMapRepository {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper = new ObjectMapper();

    public CampusMapRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int countFloors() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM campus_floors", Integer.class);
        return n == null ? 0 : n;
    }

    public int countRooms() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM campus_rooms", Integer.class);
        return n == null ? 0 : n;
    }

    public List<Map<String, Object>> findAllBlocks() {
        return jdbc.query(
                """
                SELECT id, block_key, block_name, address, total_floors, is_schematic, plan_source, description
                FROM campus_blocks ORDER BY id ASC
                """,
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getInt("id"));
                    m.put("blockKey", rs.getString("block_key"));
                    m.put("blockName", rs.getString("block_name"));
                    m.put("address", rs.getString("address"));
                    m.put("totalFloors", rs.getInt("total_floors"));
                    m.put("isSchematic", rs.getBoolean("is_schematic"));
                    m.put("planSource", nullToEmpty(rs.getString("plan_source")));
                    m.put("description", nullToEmpty(rs.getString("description")));
                    return m;
                }
        );
    }

    public List<Map<String, Object>> findAllFloors(String blockKeyFilter) {
        String sql = """
                SELECT f.id, f.block_id, b.block_key, b.block_name, f.floor_key, f.floor_number,
                       f.floor_name, f.department_summary, f.mode, f.view_box, f.clip_outline,
                       f.outline_path, f.corridors_json, f.stairs_json, f.extra_labels_json,
                       f.layout_version, f.is_schematic, f.plan_note
                FROM campus_floors f
                JOIN campus_blocks b ON b.id = f.block_id
                """ + (blockKeyFilter != null && !blockKeyFilter.isBlank() ? "WHERE LOWER(b.block_key) = LOWER(?)\n" : "")
                + "ORDER BY b.id ASC, f.floor_number ASC";

        List<Map<String, Object>> floors = blockKeyFilter != null && !blockKeyFilter.isBlank()
                ? jdbc.query(sql, (rs, rn) -> mapFloor(rs), blockKeyFilter)
                : jdbc.query(sql, (rs, rn) -> mapFloor(rs));

        Map<Integer, List<Map<String, Object>>> roomsByFloor = loadRoomsByFloor();
        for (Map<String, Object> f : floors) {
            int floorId = (Integer) f.get("floorDbId");
            f.put("rooms", roomsByFloor.getOrDefault(floorId, List.of()));
        }
        return floors;
    }

    public Optional<Map<String, Object>> findFloorByKey(String floorKey) {
        return findAllFloors(null).stream()
                .filter(f -> String.valueOf(f.get("floorKey")).equalsIgnoreCase(floorKey))
                .findFirst();
    }

    public List<Map<String, Object>> findAllFacilities() {
        return jdbc.query(
                """
                SELECT id, name, category, block_id, floor_id, room_id, location_text, description, verification_status
                FROM campus_facilities
                ORDER BY category ASC, name ASC
                """,
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getInt("id"));
                    m.put("_id", rs.getInt("id"));
                    m.put("name", rs.getString("name"));
                    m.put("category", rs.getString("category"));
                    m.put("locationText", nullToEmpty(rs.getString("location_text")));
                    m.put("description", nullToEmpty(rs.getString("description")));
                    m.put("verificationStatus", nullToEmpty(rs.getString("verification_status")));
                    return m;
                }
        );
    }

    public int upsertBlock(String blockKey, String blockName, int totalFloors, boolean isSchematic,
                           String planSource, String description) {
        jdbc.update(
                """
                INSERT INTO campus_blocks (block_key, block_name, total_floors, is_schematic, plan_source, description)
                VALUES (?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                  block_name = VALUES(block_name),
                  total_floors = VALUES(total_floors),
                  is_schematic = VALUES(is_schematic),
                  plan_source = VALUES(plan_source),
                  description = VALUES(description)
                """,
                blockKey, blockName, totalFloors, isSchematic, planSource, description
        );
        Integer id = jdbc.queryForObject("SELECT id FROM campus_blocks WHERE block_key = ?", Integer.class, blockKey);
        return id == null ? -1 : id;
    }

    public int upsertFloor(int blockId, String floorKey, int floorNumber, String floorName,
                           String departmentSummary, String mode, String viewBox, boolean clipOutline,
                           String outlinePath, List<Map<String, Object>> corridors,
                           List<Map<String, Object>> stairs, List<Map<String, Object>> extraLabels,
                           String layoutVersion, boolean isSchematic, String planNote) {
        jdbc.update(
                """
                INSERT INTO campus_floors (block_id, floor_key, floor_number, floor_name, department_summary,
                    mode, view_box, clip_outline, outline_path, corridors_json, stairs_json, extra_labels_json,
                    layout_version, is_schematic, plan_note)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                  floor_name = VALUES(floor_name),
                  department_summary = VALUES(department_summary),
                  mode = VALUES(mode),
                  view_box = VALUES(view_box),
                  clip_outline = VALUES(clip_outline),
                  outline_path = VALUES(outline_path),
                  corridors_json = VALUES(corridors_json),
                  stairs_json = VALUES(stairs_json),
                  extra_labels_json = VALUES(extra_labels_json),
                  layout_version = VALUES(layout_version),
                  is_schematic = VALUES(is_schematic),
                  plan_note = VALUES(plan_note)
                """,
                blockId, floorKey, floorNumber, floorName, departmentSummary, mode, viewBox, clipOutline,
                outlinePath, toJson(corridors), toJson(stairs), toJson(extraLabels),
                layoutVersion, isSchematic, planNote
        );
        Integer id = jdbc.queryForObject(
                "SELECT id FROM campus_floors WHERE block_id = ? AND floor_key = ?",
                Integer.class, blockId, floorKey
        );
        return id == null ? -1 : id;
    }

    public boolean roomExistsOnFloor(int floorId, String roomCode) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM campus_rooms WHERE floor_id = ? AND room_code = ?",
                Integer.class, floorId, roomCode
        );
        return n != null && n > 0;
    }

    public long insertRoom(String floorKey, Map<String, Object> p) {
        Integer floorId = findFloorIdByKey(floorKey);
        if (floorId == null) return -1L;
        String roomCode = str(p, "id", floorKey.toLowerCase() + "-" + System.currentTimeMillis());
        return insertRoomByFloorId(floorId, roomCode, p);
    }

    public long insertRoomByFloorId(int floorId, String roomCode, Map<String, Object> p) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    """
                    INSERT INTO campus_rooms (floor_id, room_code, room_no, label, room_type, kind,
                        x, y, width, height, interactive, capacity, details, verification_status)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setInt(1, floorId);
            ps.setString(2, roomCode);
            ps.setString(3, str(p, "roomNo", ""));
            ps.setString(4, str(p, "label", "Room"));
            ps.setString(5, str(p, "type", "class"));
            ps.setString(6, blankNull(p.get("kind")));
            ps.setInt(7, toInt(p.get("x"), 40));
            ps.setInt(8, toInt(p.get("y"), 40));
            ps.setInt(9, toInt(p.get("width"), 120));
            ps.setInt(10, toInt(p.get("height"), 70));
            ps.setBoolean(11, p.get("interactive") == null || Boolean.TRUE.equals(p.get("interactive")));
            if (p.get("capacity") != null && !String.valueOf(p.get("capacity")).isBlank())
                ps.setInt(12, toInt(p.get("capacity"), 0));
            else ps.setNull(12, java.sql.Types.INTEGER);
            ps.setString(13, blankNull(p.get("details")));
            ps.setString(14, str(p, "verificationStatus", "Schematic"));
            return ps;
        }, kh);
        return kh.getKey() != null ? kh.getKey().longValue() : -1L;
    }

    public int updateRoom(String floorKey, String roomCode, Map<String, Object> p) {
        Integer floorId = findFloorIdByKey(floorKey);
        if (floorId == null) return 0;
        return jdbc.update(
                """
                UPDATE campus_rooms
                SET room_no = ?, label = ?, room_type = ?, x = ?, y = ?, width = ?, height = ?,
                    interactive = ?, details = ?, verification_status = COALESCE(NULLIF(?, ''), verification_status)
                WHERE floor_id = ? AND room_code = ?
                """,
                str(p, "roomNo", ""),
                str(p, "label", ""),
                str(p, "type", "class"),
                toInt(p.get("x"), 40),
                toInt(p.get("y"), 40),
                toInt(p.get("width"), 120),
                toInt(p.get("height"), 70),
                p.get("interactive") == null || Boolean.TRUE.equals(p.get("interactive")),
                blankNull(p.get("details")),
                str(p, "verificationStatus", ""),
                floorId, roomCode
        );
    }

    public int deleteRoom(String floorKey, String roomCode) {
        Integer floorId = findFloorIdByKey(floorKey);
        if (floorId == null) return 0;
        return jdbc.update("DELETE FROM campus_rooms WHERE floor_id = ? AND room_code = ?", floorId, roomCode);
    }

    public long upsertFacility(Map<String, Object> p) {
        jdbc.update(
                """
                INSERT INTO campus_facilities (name, category, location_text, description, verification_status)
                VALUES (?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                  category = VALUES(category),
                  location_text = VALUES(location_text),
                  description = VALUES(description),
                  verification_status = VALUES(verification_status)
                """,
                str(p, "name", ""), str(p, "category", "Facility"),
                str(p, "locationText", "Location pending verification"),
                blankNull(p.get("description")),
                str(p, "verificationStatus", "Admin Updated")
        );
        Long id = jdbc.queryForObject("SELECT id FROM campus_facilities WHERE name = ?", Long.class, str(p, "name", ""));
        return id == null ? -1L : id;
    }

    public int deleteFacility(long id) {
        return jdbc.update("DELETE FROM campus_facilities WHERE id = ?", id);
    }

    private Integer findFloorIdByKey(String floorKey) {
        List<Integer> ids = jdbc.query(
                "SELECT id FROM campus_floors WHERE LOWER(floor_key) = LOWER(?) LIMIT 1",
                (rs, rn) -> rs.getInt("id"),
                floorKey
        );
        return ids.isEmpty() ? null : ids.get(0);
    }

    private Map<Integer, List<Map<String, Object>>> loadRoomsByFloor() {
        Map<Integer, List<Map<String, Object>>> map = new HashMap<>();
        jdbc.query(
                """
                SELECT id, floor_id, room_code, room_no, label, room_type, kind, x, y, width, height,
                       interactive, capacity, details, verification_status
                FROM campus_rooms ORDER BY id ASC
                """,
                rs -> {
                    int fid = rs.getInt("floor_id");
                    Map<String, Object> r = new LinkedHashMap<>();
                    r.put("dbId", rs.getLong("id"));
                    r.put("id", rs.getString("room_code"));
                    r.put("roomNo", nullToEmpty(rs.getString("room_no")));
                    r.put("label", rs.getString("label"));
                    r.put("type", rs.getString("room_type"));
                    r.put("kind", rs.getString("kind"));
                    r.put("x", rs.getInt("x"));
                    r.put("y", rs.getInt("y"));
                    r.put("width", rs.getInt("width"));
                    r.put("height", rs.getInt("height"));
                    r.put("interactive", rs.getBoolean("interactive"));
                    int cap = rs.getInt("capacity");
                    r.put("capacity", rs.wasNull() ? null : cap);
                    r.put("details", nullToEmpty(rs.getString("details")));
                    r.put("verificationStatus", nullToEmpty(rs.getString("verification_status")));
                    map.computeIfAbsent(fid, k -> new ArrayList<>()).add(r);
                }
        );
        return map;
    }

    private Map<String, Object> mapFloor(java.sql.ResultSet rs) throws java.sql.SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("floorDbId", rs.getInt("id"));
        m.put("blockId", rs.getString("block_key"));
        m.put("blockName", rs.getString("block_name"));
        m.put("floorKey", rs.getString("floor_key"));
        m.put("floorNumber", rs.getInt("floor_number"));
        m.put("floorName", rs.getString("floor_name"));
        m.put("department", nullToEmpty(rs.getString("department_summary")));
        m.put("mode", rs.getString("mode"));
        m.put("viewBox", rs.getString("view_box"));
        m.put("clipOutline", rs.getBoolean("clip_outline"));
        m.put("outlinePath", rs.getString("outline_path"));
        m.put("corridors", fromJsonList(rs.getString("corridors_json")));
        m.put("stairs", fromJsonList(rs.getString("stairs_json")));
        m.put("extraLabels", fromJsonList(rs.getString("extra_labels_json")));
        m.put("layoutVersion", nullToEmpty(rs.getString("layout_version")));
        m.put("isSchematic", rs.getBoolean("is_schematic"));
        m.put("planNote", nullToEmpty(rs.getString("plan_note")));
        return m;
    }

    private String toJson(Object obj) {
        try { return mapper.writeValueAsString(obj == null ? List.of() : obj); }
        catch (Exception e) { return "[]"; }
    }

    private List<Map<String, Object>> fromJsonList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try { return mapper.readValue(json, new TypeReference<>() {}); }
        catch (Exception e) { return List.of(); }
    }

    private String nullToEmpty(String s) { return s == null ? "" : s; }
    private String blankNull(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o).trim();
        return s.isEmpty() ? null : s;
    }
    private String str(Map<String, Object> p, String key, String fallback) {
        Object v = p.get(key);
        if (v == null) return fallback;
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? fallback : s;
    }
    private int toInt(Object o, int fallback) {
        if (o == null || String.valueOf(o).isBlank()) return fallback;
        try { return (int) Math.round(Double.parseDouble(String.valueOf(o).trim())); }
        catch (NumberFormatException e) { return fallback; }
    }
}
