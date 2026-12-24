package in.ac.bmsce.bmsathi.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Exact architectural schematic geometry for BMSCE PJ Block (8 levels: Ground through 7th),
 * ported from the supplied fire-escape-plan.html / navigationBuilder.js.
 * Positions are approximate schematic representations.
 */
public final class PjBlockPlanBuilder {

    public static final String LAYOUT_VERSION = "2026-12-pj-wide-v2";
    public static final String OUTLINE_PATH = "M20 20H297V80H543V20H980V600Q820 625 700 600T400 605Q250 640 20 600Z";

    private static final int[][] GRID_RECTS = {
            {26, 26, 140, 80}, {26, 112, 140, 80}, {26, 220, 140, 80},
            {192, 90, 100, 100}, {300, 90, 100, 100}, {406, 90, 92, 100},
            {524, 86, 60, 50}, {524, 142, 60, 50}, {590, 30, 95, 160},
            {690, 30, 115, 160}, {842, 30, 132, 80}, {842, 116, 132, 76},
            {842, 220, 132, 86}, {192, 222, 115, 80}, {192, 306, 115, 100},
            {312, 222, 185, 80}, {312, 306, 185, 100}, {524, 222, 110, 70},
            {524, 296, 110, 110}, {640, 222, 170, 70}, {640, 296, 170, 110},
            {192, 436, 170, 80}, {192, 520, 170, 80}, {26, 520, 140, 76},
            {26, 436, 140, 76}, {524, 436, 90, 70}, {524, 510, 90, 80},
            {622, 436, 190, 160}, {842, 436, 132, 80}, {842, 520, 132, 70},
            {440, 436, 56, 70}
    };

    private static final int[][] STAIRS_RECTS = {
            {225, 24, 70, 38}, {543, 24, 50, 56}, {755, 24, 60, 48},
            {20, 352, 100, 48}, {372, 436, 64, 100}, {872, 352, 100, 48}
    };

    private static final int[][] CORRIDOR_RECTS = {
            {20, 198, 960, 16}, {20, 412, 960, 16},
            {171, 20, 16, 590}, {502, 20, 16, 590}, {820, 20, 16, 590}
    };

    private static final int[][] SX0 = {{20, 26}, {187, 192}, {518, 524}, {836, 842}};
    private static final int[][] SX1 = {{171, 166}, {502, 497}, {820, 815}, {980, 974}};
    private static final int[][] SY0 = {{20, 26}, {214, 220}, {428, 436}};
    private static final int[][] SY1 = {{198, 192}, {412, 406}, {600, 596}};

    private static final Map<Integer, String> CABIN_RANGES = Map.of(2, "204–222", 4, "401–421");
    private static final Pattern ROOM_NUM_PATTERN = Pattern.compile("\\b\\d{2,3}(?:\\s*/\\s*\\d{2,3})*(?:–\\d{2,3})?\\b");

    private record WideRoom(int x, int y, int w, int h, String label, String kind) {}

    public record FloorDef(
            String floorKey,
            int floorNumber,
            String floorName,
            String department,
            String mode,
            String viewBox,
            boolean clipOutline,
            String outlinePath,
            List<Map<String, Object>> corridors,
            List<Map<String, Object>> stairs,
            List<Map<String, Object>> extraLabels,
            List<RoomDef> rooms
    ) {}

    public record RoomDef(
            String roomCode,
            String roomNo,
            String label,
            String type,
            String kind,
            int x,
            int y,
            int width,
            int height,
            boolean interactive
    ) {}

    private PjBlockPlanBuilder() {}

    private static List<WideRoom> groundRooms() {
        return List.of(
                new WideRoom(20, 20, 75, 86, "G.toilet", null),
                new WideRoom(20, 110, 75, 84, "L.toilet", null),
                new WideRoom(99, 20, 72, 86, "Water dispenser", null),
                new WideRoom(99, 110, 72, 84, "Store", null),
                new WideRoom(20, 218, 151, 126, "Dining", null),
                new WideRoom(187, 84, 315, 110, "Auditorium 2 · Seminar Hall (cap. 178)", null),
                new WideRoom(187, 218, 315, 190, "Auditorium 1 · Seminar Hall (cap. 284)", null),
                new WideRoom(20, 432, 151, 56, "Vice Principal", null),
                new WideRoom(20, 492, 100, 108, "VIP ante room", null),
                new WideRoom(124, 492, 47, 44, "Record room", null),
                new WideRoom(124, 540, 47, 60, "Director cabin", null),
                new WideRoom(187, 432, 110, 168, "40-cap board room", null),
                new WideRoom(301, 432, 67, 168, "20 board room", null),
                new WideRoom(440, 436, 56, 70, "Lifts", null),
                new WideRoom(440, 510, 62, 90, "Lift lobby", null),
                new WideRoom(600, 24, 150, 56, "Ramp (1:8)", "c"),
                new WideRoom(524, 88, 60, 106, "Lifts", null),
                new WideRoom(588, 88, 70, 106, "Electrical room", null),
                new WideRoom(662, 88, 95, 106, "Account section", null),
                new WideRoom(761, 88, 55, 106, "G.toilet / L.toilet", null),
                new WideRoom(522, 218, 150, 190, "Lobby", null),
                new WideRoom(540, 330, 110, 72, "Lounge", null),
                new WideRoom(545, 222, 62, 52, "UPS room", null),
                new WideRoom(610, 222, 62, 52, "Battery", null),
                new WideRoom(676, 218, 56, 56, "8 pax meeting room", null),
                new WideRoom(736, 218, 80, 56, "Open pantry", null),
                new WideRoom(676, 280, 44, 70, "G.toilet / L.toilet", null),
                new WideRoom(676, 354, 44, 54, "First aid", null),
                new WideRoom(724, 280, 92, 128, "Offices", null),
                new WideRoom(524, 432, 60, 138, "Waiting / Reception", null),
                new WideRoom(588, 432, 140, 90, "Reception", null),
                new WideRoom(588, 526, 140, 44, "Offices", null),
                new WideRoom(840, 20, 64, 64, "Pantry", null),
                new WideRoom(908, 20, 72, 64, "Clean room", null),
                new WideRoom(840, 88, 92, 106, "Inc. Center 19", null),
                new WideRoom(936, 88, 44, 50, "Lab", null),
                new WideRoom(936, 142, 44, 52, "Lab", null),
                new WideRoom(840, 218, 92, 60, "Inc. Center 20", null),
                new WideRoom(936, 218, 44, 60, "Meeting room", null),
                new WideRoom(840, 282, 140, 66, "Inc. Center 12 / 13", null),
                new WideRoom(840, 432, 140, 80, "Establishment (Inc. 05, 03)", null),
                new WideRoom(840, 516, 66, 84, "Inc. Center 01", null),
                new WideRoom(910, 516, 70, 84, "Inc. Center 02", null)
        );
    }

    private static List<WideRoom> thirdRooms() {
        return List.of(
                new WideRoom(20, 20, 151, 84, "Class room 305", null),
                new WideRoom(20, 108, 151, 86, "Class room 304", null),
                new WideRoom(20, 218, 151, 130, "Class room 303", null),
                new WideRoom(20, 432, 151, 80, "Class room 302", null),
                new WideRoom(20, 516, 151, 84, "Class room 301", null),
                new WideRoom(187, 84, 70, 56, "G.toilet", null),
                new WideRoom(187, 142, 70, 52, "L.toilet", null),
                new WideRoom(262, 84, 58, 110, "Tutorial 307", null),
                new WideRoom(322, 84, 58, 110, "Tutorial 303", null),
                new WideRoom(382, 84, 58, 110, "Tutorial 302", null),
                new WideRoom(442, 84, 58, 110, "Tutorial 301", null),
                new WideRoom(187, 218, 135, 46, "G.toilet", null),
                new WideRoom(326, 218, 40, 46, "AHU", null),
                new WideRoom(370, 218, 44, 46, "Staff", null),
                new WideRoom(416, 218, 29, 46, "Sec.", null),
                new WideRoom(448, 218, 50, 46, "Dean", null),
                new WideRoom(192, 270, 50, 38, "Staff", null),
                new WideRoom(246, 270, 46, 38, "Staff", null),
                new WideRoom(296, 270, 46, 38, "Staff", null),
                new WideRoom(192, 312, 50, 38, "Staff", null),
                new WideRoom(246, 312, 46, 38, "Staff", null),
                new WideRoom(296, 312, 46, 38, "Staff", null),
                new WideRoom(346, 268, 152, 82, "Cut out", "c"),
                new WideRoom(187, 356, 135, 50, "L.toilet", null),
                new WideRoom(326, 356, 40, 50, "AHU", null),
                new WideRoom(370, 356, 44, 50, "Staff", null),
                new WideRoom(418, 356, 80, 50, "Dept. office", null),
                new WideRoom(192, 432, 54, 40, "Staff", null),
                new WideRoom(192, 474, 54, 40, "Staff", null),
                new WideRoom(192, 516, 54, 40, "Staff", null),
                new WideRoom(192, 558, 54, 38, "Staff", null),
                new WideRoom(250, 436, 27, 52, "Staff", null),
                new WideRoom(279, 436, 27, 52, "Staff", null),
                new WideRoom(250, 490, 27, 52, "Staff", null),
                new WideRoom(279, 490, 27, 52, "Staff", null),
                new WideRoom(320, 436, 50, 46, "Staff", null),
                new WideRoom(320, 486, 50, 52, "Staff", null),
                new WideRoom(320, 542, 50, 54, "Staff", null),
                new WideRoom(440, 436, 56, 70, "Lifts 24P", null),
                new WideRoom(546, 136, 38, 58, "Lifts 24P", null),
                new WideRoom(588, 136, 60, 58, "Elec. room", null),
                new WideRoom(598, 26, 52, 106, "Store room", null),
                new WideRoom(654, 26, 102, 168, "Seminar (120)", null),
                new WideRoom(762, 76, 54, 64, "G.toilet", null),
                new WideRoom(762, 142, 54, 52, "L.toilet", null),
                new WideRoom(524, 218, 43, 50, "Staff", null),
                new WideRoom(569, 218, 35, 50, "Staff", null),
                new WideRoom(608, 218, 41, 50, "Staff", null),
                new WideRoom(690, 218, 124, 50, "G.toilet", null),
                new WideRoom(526, 274, 162, 80, "Cut out", "c"),
                new WideRoom(692, 274, 82, 32, "Research scholar", null),
                new WideRoom(692, 310, 122, 44, "Dispatch library", null),
                new WideRoom(526, 358, 53, 48, "HOD", null),
                new WideRoom(583, 358, 24, 48, "Sec.", null),
                new WideRoom(609, 358, 42, 48, "Staff", null),
                new WideRoom(692, 358, 92, 48, "L.toilet", null),
                new WideRoom(788, 358, 28, 48, "Janitor", null),
                new WideRoom(526, 438, 44, 34, "Staff", null),
                new WideRoom(526, 474, 44, 34, "Staff", null),
                new WideRoom(572, 436, 114, 140, "Lab 304 (47)", null),
                new WideRoom(690, 436, 126, 52, "Lab 303 (34)", null),
                new WideRoom(690, 490, 126, 48, "Lab 302 (34)", null),
                new WideRoom(690, 540, 126, 56, "Lab 301 (34)", null),
                new WideRoom(840, 20, 140, 84, "Class room 306 (66)", null),
                new WideRoom(840, 108, 140, 86, "Class room 307 (66)", null),
                new WideRoom(840, 218, 140, 130, "Class room 308 (66)", null),
                new WideRoom(840, 432, 140, 80, "Class room 305 (66)", null),
                new WideRoom(840, 516, 140, 84, "Class room 304 (66)", null)
        );
    }

    private static int snap(int v, int[][] table) {
        for (int[] row : table) {
            if (Math.abs(v - row[0]) <= 9) return row[1];
        }
        return v;
    }

    private static String classifyRoom(String label, String kind) {
        if (label == null || label.isBlank()) return "empty";
        if ("c".equals(kind)) return "cut";
        if ("s".equals(kind)) return "util";
        String s = label.toLowerCase();
        if (s.matches(".*(toilet|lift|elec|ups|battery|cutout|cut out|store|pantry|dining|terrace|lockers|stairs|ahu|janitor|water dispenser|first aid).*"))
            return "util";
        if (s.matches(".*(lab|workshop|studio|clean room|inc\\.|incubation).*"))
            return "lab";
        if (s.matches(".*(seminar|auditorium|board room|conference|meeting|lounge|breakout).*"))
            return "hall";
        if (s.matches(".*(hod|principal|director|dean|account|reception|coordinator|librarian|section|book|library|department|dept\\.|offices|establishment|record|dispatch|waiting|lobby).*"))
            return "office";
        if (s.matches(".*(staff|sec\\.|research scholar).*"))
            return "cabin";
        return "class";
    }

    private static String extractRoomNo(String label, int floorNumber, int idx) {
        if (label == null || label.isBlank()) return "";
        Matcher m = ROOM_NUM_PATTERN.matcher(label);
        if (m.find()) {
            String candidate = m.group(0);
            if (!label.contains("(" + candidate + ")")) {
                return candidate.replaceAll("\\s+", "");
            }
        }
        String shortLbl = label.replaceAll("\\s*\\([^)]*\\)", "").trim();
        if (shortLbl.length() <= 14) return shortLbl;
        return "F" + floorNumber + "-R" + (idx + 1);
    }

    private static String enrichStaffLabel(String label, int floorNumber, String type) {
        if (label == null || label.isBlank()) return label;
        String range = CABIN_RANGES.get(floorNumber);
        if (range == null) return label;
        String low = label.toLowerCase();
        if (("cabin".equals(type) || low.contains("staff")) && !low.contains("toilet") && !label.matches(".*\\d{3}.*")) {
            return label + " (" + range + ")";
        }
        return label;
    }

    private static List<Map<String, Object>> corridors() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (int[] c : CORRIDOR_RECTS) {
            list.add(Map.of("x", c[0], "y", c[1], "width", c[2], "height", c[3]));
        }
        return list;
    }

    private static List<Map<String, Object>> stairs() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (int[] s : STAIRS_RECTS) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("x", s[0]);
            m.put("y", s[1]);
            m.put("width", s[2]);
            m.put("height", s[3]);
            m.put("label", "Stairs");
            list.add(m);
        }
        return list;
    }

    private static FloorDef buildWide(String key, int num, String name, String dept, List<WideRoom> raw) {
        List<RoomDef> rooms = new ArrayList<>();
        for (int i = 0; i < raw.size(); i++) {
            WideRoom wr = raw.get(i);
            int x0 = snap(wr.x(), SX0);
            int x1 = snap(wr.x() + wr.w(), SX1);
            int y0 = snap(wr.y(), SY0);
            int y1 = snap(wr.y() + wr.h(), SY1);
            String type = classifyRoom(wr.label(), wr.kind());
            String label = enrichStaffLabel(wr.label(), num, type);
            rooms.add(new RoomDef(
                    key.toLowerCase() + "-" + (i + 1),
                    extractRoomNo(label, num, i),
                    label,
                    type,
                    wr.kind(),
                    x0, y0, Math.max(10, x1 - x0), Math.max(10, y1 - y0),
                    label != null && !label.isBlank()
            ));
        }
        return new FloorDef(key, num, name, dept, "wide", "0 0 1000 640", true,
                OUTLINE_PATH, corridors(), stairs(), List.of(), rooms);
    }

    private static FloorDef buildGrid(String key, int num, String name, String dept, String pipeLabels,
                                      List<Map<String, Object>> extraLabels) {
        String[] labels = pipeLabels.split("\\|", -1);
        List<RoomDef> rooms = new ArrayList<>();
        for (int i = 0; i < GRID_RECTS.length; i++) {
            int[] g = GRID_RECTS[i];
            String rawLabel = i < labels.length ? labels[i].trim() : "";
            String type = classifyRoom(rawLabel, null);
            String label = enrichStaffLabel(rawLabel, num, type);
            boolean interactive = !label.isBlank();
            rooms.add(new RoomDef(
                    key.toLowerCase() + "-" + (i + 1),
                    interactive ? extractRoomNo(label, num, i) : "",
                    interactive ? label : "Unassigned Space",
                    type,
                    null,
                    g[0], g[1], g[2], g[3],
                    interactive
            ));
        }
        return new FloorDef(key, num, name, dept, "grid", "0 0 1000 640", false,
                OUTLINE_PATH, corridors(), stairs(), extraLabels, rooms);
    }

    public static List<FloorDef> buildAllFloors() {
        return List.of(
                buildWide("Ground", 0, "Ground Floor",
                        "Auditoriums · Reception · Board Rooms · Incubation Centre · Account Section",
                        groundRooms()),
                buildGrid("First", 1, "First Floor",
                        "Library · Digital Library · Reading Hall · Language Lab · Studio",
                        "|||G.toilet / L.toilet|Group study|Lockers|Lift|Electrical room|Book bank & evening college resources|Sitting (33)|Language lab|||Study area|Study area||Studio|Book stall|AHU|||Coordinator / Librarian|Study area (88)|Study area|Study area|Periodicals|Cut out below|Reading hall (88)|Digital library (116)|Breakout space|Lifts",
                        List.of(Map.of("x", 420, "y", 54, "text", "Terrace"))),
                buildGrid("Second", 2, "Second Floor",
                        "Classrooms 201–220 · Faculty Cabins · Dean & HOD",
                        "Class room 208|Class room 207|Class room 206|G.toilet / L.toilet|Class room 209|Class room 210|Lift|Elec. room|Class room 207|Class room 211 / 212|Class room 213|Class room 214|Class room 215|G.toilet|L.toilet / Staff|Staff / Sec / Dean|Cut out|Staff|Cut out|Staff / G.toilet|HOD / Sec / L.toilet|Class room 201 / 202|Class room 203|Class room 204|Class room 205|Staff|Staff|Class room 218 / 219 / 220|Class room 216|Class room 217|Lifts",
                        List.of()),
                buildWide("Third", 3, "Third Floor",
                        "Classrooms 301–308 · Tutorials · Labs 301–304 · Seminar (120)",
                        thirdRooms()),
                buildGrid("Fourth", 4, "Fourth Floor",
                        "CSE & PG Labs · Classrooms 401–408 · Seminar Hall",
                        "Class room 405|Class room 404|Class room 403|Staff G.toilet / L.toilet|PG Lab 11 (20)|PG Lab 10 (20)|Lift|Electrical room||Seminar (150)|Class room 406|Class room 407|Class room 408|G.toilet|Tutorial (36)|Staff|Cutout|Staff|Cutout|Staff / G.toilet|Research Scholars (14)|Staff|Staff|Class room 401|Class room 402|HOD / Sec|Lab 08 (30)|Labs 04–06 (34)|Lab 02 / 03 (40)|Lab 01 (40)|Lifts",
                        List.of()),
                buildGrid("Fifth", 5, "Fifth Floor",
                        "Project & UG Labs · Classrooms 501–508 · Seminar Hall",
                        "Class room 501|Class room 502|Class room 503|Staff G.toilet / L.toilet|PG Lab 11|PG Lab 10 (20)|Lift|Electrical room||Seminar (150)|Class room 506|Class room 507|Class room 508|G.toilet|Tutorial (36)|Staff|Cutout|Staff|Cutout|Staff / G.toilet|Research Scholars (14)|Lab 502|Lab 501|Class room 505|Class room 504|HOD / Sec|Staff|Project Lab 503|Class room||Lifts",
                        List.of()),
                buildGrid("Sixth", 6, "Sixth Floor",
                        "AI Labs · Communication & Electronics Labs · Classrooms 601–607",
                        "Class room 607|Class room 606|Class room 605|Staff G.toilet / L.toilet|Library|Meeting room|Lift|Electrical room|Lab 11 (20)|Seminar (100)|Class room 601|Class room 602|Class room 603|G.toilet|Tutorial (36)|Staff|Cutout / AC shaft|Staff|Cutout|Staff / G.toilet|AI Lab (24)|Communication Lab 2|Communication Lab 1|Electronic Circuits Lab|Class room 604|HOD|Staff|AI Lab (52)|AI Lab (55)|Digital Electronics Circuits Lab|Lifts",
                        List.of()),
                buildGrid("Seventh", 7, "Seventh Floor",
                        "Computer Lab · AI Labs · Library · Seminar Hall",
                        "Class room (66)|Class room (66)|Class room (66)|Staff G.toilet / L.toilet|Computer Lab (60)|Meeting room|Lift|Electrical room|Lab 11 (20)|Seminar (100)|Class room 03|Class room 02|Class room 01|G.toilet|Tutorial (36)|Staff|Cutout|Staff|Cutout|Staff / G.toilet|AI Lab (24)|Staff|Staff|Library|Class room (66)|Staff|Staff|AI Lab (52)|AI Lab (55)||Lifts",
                        List.of())
        );
    }
}
