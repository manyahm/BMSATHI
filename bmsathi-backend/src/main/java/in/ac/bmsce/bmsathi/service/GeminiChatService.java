package in.ac.bmsce.bmsathi.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import in.ac.bmsce.bmsathi.config.AppProperties;
import in.ac.bmsce.bmsathi.dto.ChatDtos.ChatLink;
import in.ac.bmsce.bmsathi.dto.ChatDtos.ChatReply;
import in.ac.bmsce.bmsathi.dto.ChatDtos.MapHighlight;
import in.ac.bmsce.bmsathi.repository.AcademicRepository;
import in.ac.bmsce.bmsathi.repository.CalendarRepository;
import in.ac.bmsce.bmsathi.repository.CampusMapRepository;
import in.ac.bmsce.bmsathi.repository.ClubRepository;
import in.ac.bmsce.bmsathi.repository.FacultyRepository;
import in.ac.bmsce.bmsathi.repository.NoticeRepository;
import in.ac.bmsce.bmsathi.repository.ScholarshipRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sathi AI service powered by Google Gemini API (configured via GEMINI_API_KEY).
 * All answers are grounded in verified MySQL records. Never hardcodes API keys.
 * Falls back to a clearly-labelled Demo Mode (MySQL-grounded summary) if GEMINI_API_KEY is not set.
 */
@Service
public class GeminiChatService {

    private static final Logger log = LoggerFactory.getLogger(GeminiChatService.class);
    private static final Set<String> STOP_WORDS = Set.of(
            "where", "what", "when", "which", "who", "how", "is", "are", "was", "were", "the", "a", "an",
            "of", "for", "in", "on", "at", "to", "and", "or", "me", "my", "tell", "find", "show", "give",
            "about", "please", "can", "you", "bmsce", "bms", "college", "do", "does", "i", "have"
    );

    private final AppProperties props;
    private final AcademicRepository academicRepo;
    private final CalendarRepository calendarRepo;
    private final FacultyRepository facultyRepo;
    private final CampusMapRepository mapRepo;
    private final ScholarshipRepository scholarshipRepo;
    private final ClubRepository clubRepo;
    private final NoticeRepository noticeRepo;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public GeminiChatService(AppProperties props,
                             AcademicRepository academicRepo,
                             CalendarRepository calendarRepo,
                             FacultyRepository facultyRepo,
                             CampusMapRepository mapRepo,
                             ScholarshipRepository scholarshipRepo,
                             ClubRepository clubRepo,
                             NoticeRepository noticeRepo) {
        this.props = props;
        this.academicRepo = academicRepo;
        this.calendarRepo = calendarRepo;
        this.facultyRepo = facultyRepo;
        this.mapRepo = mapRepo;
        this.scholarshipRepo = scholarshipRepo;
        this.clubRepo = clubRepo;
        this.noticeRepo = noticeRepo;
        if (props.isGeminiConfigured()) {
            log.info("Sathi AI initialized with Gemini ENABLED (model={}).", props.getGeminiModel());
        } else {
            log.info("Sathi AI initialized in MySQL Demo Mode (GEMINI_API_KEY not configured).");
        }
    }

    public boolean isGeminiConfigured() {
        return props.isGeminiConfigured();
    }

    public ChatReply answer(String question, List<Map<String, Object>> history) {
        List<String> keywords = extractKeywords(question);
        String qLow = question.toLowerCase();

        Map<String, Object> context = new LinkedHashMap<>();
        List<String> sources = new ArrayList<>();
        List<ChatLink> links = new ArrayList<>();

        List<Map<String, Object>> matchedFaculty = scoreAndPick(facultyRepo.findAllWithSchedule(), keywords, qLow, 6);
        List<Map<String, Object>> matchedCourses = scoreAndPick(academicRepo.findAllSubjects(), keywords, qLow, 10);
        List<Map<String, Object>> matchedCalendar = scoreAndPick(calendarRepo.findCombinedCalendar(), keywords, qLow, 8);
        List<Map<String, Object>> matchedScholarships = scoreAndPick(scholarshipRepo.findAll(), keywords, qLow, 8);
        List<Map<String, Object>> matchedClubs = scoreAndPick(clubRepo.findAll(), keywords, qLow, 6);
        List<Map<String, Object>> matchedNotices = scoreAndPick(noticeRepo.findAllNotices(), keywords, qLow, 4);
        List<MapHighlight> mapHighlights = resolveMapHighlights(question, keywords, matchedFaculty);

        if (!matchedFaculty.isEmpty()) { context.put("faculty", compactFaculty(matchedFaculty)); links.add(new ChatLink("Faculty Directory", "/faculty", false)); }
        if (!matchedCourses.isEmpty()) { context.put("courses", matchedCourses); links.add(new ChatLink("Courses", "/academics/courses", false)); }
        if (!matchedCalendar.isEmpty()) { context.put("calendar", matchedCalendar); links.add(new ChatLink("Year Calendar", "/academics/calendar", false)); }
        if (!matchedScholarships.isEmpty()) { context.put("scholarships", matchedScholarships); links.add(new ChatLink("Scholarships", "/scholarships", false)); }
        if (!matchedClubs.isEmpty()) { context.put("clubs", matchedClubs); links.add(new ChatLink("Clubs", "/clubs", false)); }
        if (!matchedNotices.isEmpty()) { context.put("notices", matchedNotices); }
        if (!mapHighlights.isEmpty()) {
            context.put("campusMapMatches", mapHighlights);
            MapHighlight first = mapHighlights.get(0);
            links.add(0, new ChatLink(
                    "Open Map (" + first.floorName() + ")",
                    "/map?block=" + enc(first.blockKey()) + "&floor=" + enc(first.floorKey()) + "&room=" + enc(first.roomId()),
                    false
            ));
        }

        if (!context.isEmpty()) {
            sources.add("BMSathi MySQL Database");
        }

        // Include web knowledge excerpts if available in MySQL
        List<Map<String, Object>> wk = scoreAndPick(noticeRepo.findAllWebKnowledge(true), keywords, qLow, 2);
        if (!wk.isEmpty()) {
            List<Map<String, Object>> excerpts = new ArrayList<>();
            for (Map<String, Object> d : wk) {
                String c = String.valueOf(d.getOrDefault("content", ""));
                excerpts.add(Map.of("title", d.get("title"), "url", d.get("url"),
                        "excerpt", c.length() > 1000 ? c.substring(0, 1000) : c));
            }
            context.put("bmsceWebsite", excerpts);
            sources.add("bmsce.ac.in");
        }

        List<ChatLink> trimmedLinks = links.stream().limit(4).toList();

        if (!props.isGeminiConfigured()) {
            String demoAnswer = buildDemoAnswer(question, matchedFaculty, matchedCourses, matchedCalendar,
                    matchedScholarships, matchedClubs, matchedNotices, mapHighlights, false);
            return new ChatReply(demoAnswer, "mysql-demo-mode", sources, trimmedLinks, mapHighlights, true);
        }

        if (context.isEmpty()) {
            return new ChatReply(
                    "I could not verify any matching BMSCE record in the BMSathi database for your question. "
                            + "Please try a specific course code, faculty name, room number, scholarship, or club name.",
                    "mysql-no-match",
                    List.of(),
                    List.of(new ChatLink("Explore BMSCE Website", "https://bmsce.ac.in/", true)),
                    List.of(),
                    false
            );
        }

        try {
            String geminiText = callGeminiApi(question, history, context);
            return new ChatReply(geminiText, "mysql+gemini", sources, trimmedLinks, mapHighlights, false);
        } catch (Exception e) {
            log.warn("Gemini API call failed ({}). Falling back to MySQL-grounded response.", e.getMessage());
            String demoAnswer = buildDemoAnswer(question, matchedFaculty, matchedCourses, matchedCalendar,
                    matchedScholarships, matchedClubs, matchedNotices, mapHighlights, true)
                    + "\n\n(Note: Live Gemini response was temporarily unavailable, so this summary came directly from verified MySQL records.)";
            return new ChatReply(demoAnswer, "mysql-demo-fallback", sources, trimmedLinks, mapHighlights, true);
        }
    }

    private String callGeminiApi(String question, List<Map<String, Object>> history, Map<String, Object> context) throws Exception {
        String model = props.getGeminiModel();
        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/"
                + URLEncoder.encode(model, StandardCharsets.UTF_8)
                + ":generateContent";

        StringBuilder historyText = new StringBuilder();
        int start = Math.max(0, history.size() - 6);
        for (int i = start; i < history.size(); i++) {
            Map<String, Object> m = history.get(i);
            historyText.append("user".equals(m.get("role")) ? "Student: " : "Sathi: ")
                    .append(String.valueOf(m.get("text"))).append("\n");
        }

        String prompt = """
                You are Sathi AI, the campus assistant for BMS College of Engineering (BMSCE), Bengaluru.
                Answer concisely in 2 to 5 sentences or short bullet points starting with "• ".
                Highlight key verified facts (rooms, floors, cabins, dates, amounts, course codes) using **bold**.
                STRICT RULES:
                - Use ONLY the verified MySQL database context below.
                - NEVER invent faculty details, cabin numbers, classroom positions, dates, or scholarship amounts.
                - If requested information is missing from the context, clearly state that it could not be verified.
                - Never output markdown tables or raw JSON.

                Conversation history:
                %s

                Student question: %s

                Verified MySQL context:
                %s
                """.formatted(historyText.toString(), question, mapper.writeValueAsString(context));

        Map<String, Object> payload = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                "generationConfig", Map.of("temperature", 0.2, "maxOutputTokens", 1200)
        );

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", props.getGeminiApiKey())
                .timeout(Duration.ofSeconds(25))
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)))
                .build();

        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException(describeGeminiHttpError(resp.statusCode()));
        }

        JsonNode root = mapper.readTree(resp.body());
        JsonNode parts = root.path("candidates").path(0).path("content").path("parts");
        StringBuilder answerText = new StringBuilder();
        if (parts.isArray()) {
            for (JsonNode part : parts) {
                if (part.path("thought").asBoolean(false)) {
                    continue;
                }
                String chunk = part.path("text").asText("");
                if (!chunk.isBlank()) {
                    if (!answerText.isEmpty()) answerText.append("\n");
                    answerText.append(chunk.trim());
                }
            }
        }
        String finalText = answerText.toString().trim();
        if (finalText.isEmpty()) {
            throw new IllegalStateException("Empty Gemini response (model=" + model + ")");
        }
        return finalText;
    }

    private String describeGeminiHttpError(int status) {
        return switch (status) {
            case 400 -> "Gemini HTTP 400 (bad request or invalid API key)";
            case 401, 403 -> "Gemini HTTP " + status + " (authentication/permission failed — check GEMINI_API_KEY)";
            case 404 -> "Gemini HTTP 404 (model not found — check GEMINI_MODEL)";
            case 429 -> "Gemini HTTP 429 (quota or rate limit exceeded)";
            default -> status >= 500
                    ? "Gemini HTTP " + status + " (Gemini service temporarily unavailable)"
                    : "Gemini HTTP " + status;
        };
    }

    private String buildDemoAnswer(String question,
                                   List<Map<String, Object>> faculty,
                                   List<Map<String, Object>> courses,
                                   List<Map<String, Object>> calendar,
                                   List<Map<String, Object>> scholarships,
                                   List<Map<String, Object>> clubs,
                                   List<Map<String, Object>> notices,
                                   List<MapHighlight> mapHighlights,
                                   boolean apiUnavailable) {
        List<String> lines = new ArrayList<>();
        lines.add(apiUnavailable
                ? "**MySQL Fallback (Gemini temporarily unavailable):** Here is what I found directly in the verified MySQL database:"
                : "**Demo Mode (Gemini API key not configured):** Here is what I found directly in the verified MySQL database:");

        if (!mapHighlights.isEmpty()) {
            MapHighlight h = mapHighlights.get(0);
            lines.add("• **Map match:** " + h.label() + " on **" + h.floorName() + "** (" + h.blockName() + ").");
        }
        if (!faculty.isEmpty()) {
            for (Map<String, Object> f : faculty.subList(0, Math.min(2, faculty.size()))) {
                String loc = List.of(str(f, "building"), f.get("floor") != null ? "Floor " + f.get("floor") : "",
                        !str(f, "cabin").isBlank() ? "Cabin " + str(f, "cabin") : "")
                        .stream().filter(s -> !s.isBlank()).reduce((a, b) -> a + ", " + b).orElse("Location not listed");
                lines.add("• **Faculty:** " + f.get("name") + " (" + defaultIfBlank(str(f, "designation"), "Faculty") + ") — " + loc + ".");
            }
        }
        if (!courses.isEmpty()) {
            for (Map<String, Object> c : courses.subList(0, Math.min(3, courses.size()))) {
                lines.add("• **Course:** " + defaultIfBlank(str(c, "courseCode"), "Elective") + " — **" + c.get("courseName") + "** (" + c.get("group") + ", " + c.get("credits") + " credits).");
            }
        }
        if (!scholarships.isEmpty()) {
            for (Map<String, Object> s : scholarships.subList(0, Math.min(3, scholarships.size()))) {
                lines.add("• **Scholarship:** **" + s.get("name") + "** (" + defaultIfBlank(str(s, "lastDate"), "Check portal") + ").");
            }
        }
        if (!calendar.isEmpty()) {
            for (Map<String, Object> e : calendar.subList(0, Math.min(3, calendar.size()))) {
                lines.add("• **Calendar:** **" + e.get("title") + "** — " + defaultIfBlank(str(e, "startDate"), str(e, "originalDateText")) + ".");
            }
        }
        if (!clubs.isEmpty()) {
            for (Map<String, Object> cl : clubs.subList(0, Math.min(3, clubs.size()))) {
                lines.add("• **Club:** **" + cl.get("name") + "** (" + cl.get("category") + ").");
            }
        }
        if (!notices.isEmpty()) {
            Map<String, Object> n = notices.get(0);
            lines.add("• **Notice:** **" + n.get("title") + "** — " + n.get("content"));
        }

        if (lines.size() == 1) {
            return "**Demo Mode:** No matching records could be verified in MySQL for “" + question + "”. Set `GEMINI_API_KEY` on the backend for full conversational Gemini responses.";
        }
        return String.join("\n", lines);
    }

    @SuppressWarnings("unchecked")
    public List<MapHighlight> resolveMapHighlights(String question, List<String> keywords, List<Map<String, Object>> facultyMatches) {
        List<Map<String, Object>> floors = mapRepo.findAllFloors(null);
        List<MapHighlight> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();

        // Faculty cabin matches
        for (Map<String, Object> f : facultyMatches.stream().limit(2).toList()) {
            Object flObj = f.get("floor");
            if (!(flObj instanceof Number flNum)) continue;
            String building = str(f, "building").toLowerCase();
            String cabin = str(f, "cabin");
            for (Map<String, Object> floor : floors) {
                if (!building.isBlank() && !String.valueOf(floor.get("blockName")).toLowerCase().contains(building.contains("pg") ? "pg" : "pj")) continue;
                if (((Number) floor.get("floorNumber")).intValue() != flNum.intValue()) continue;
                List<Map<String, Object>> rooms = (List<Map<String, Object>>) floor.get("rooms");
                Map<String, Object> hit = rooms.stream()
                        .filter(r -> Boolean.TRUE.equals(r.get("interactive")) && !str(r, "label").toLowerCase().contains("toilet"))
                        .filter(r -> (!cabin.isBlank() && (str(r, "roomNo") + " " + str(r, "label")).toLowerCase().contains(cabin.toLowerCase()))
                                || "cabin".equalsIgnoreCase(str(r, "type")))
                        .findFirst().orElse(null);
                if (hit != null) {
                    String key = floor.get("floorKey") + ":" + hit.get("id");
                    if (seen.add(key)) {
                        out.add(new MapHighlight(
                                str(floor, "blockId"), str(floor, "blockName"),
                                str(floor, "floorKey"), str(floor, "floorName"),
                                str(hit, "id"), str(hit, "roomNo"), str(hit, "label"),
                                f.get("name") + " · Cabin " + defaultIfBlank(cabin, "Staff")
                        ));
                    }
                }
            }
        }

        // Direct room search
        Pattern roomNum = Pattern.compile("\\b(\\d{3})\\b");
        Matcher m = roomNum.matcher(question);
        String numToken = m.find() ? m.group(1) : null;

        List<Map.Entry<Integer, MapHighlight>> scored = new ArrayList<>();
        for (Map<String, Object> floor : floors) {
            List<Map<String, Object>> rooms = (List<Map<String, Object>>) floor.get("rooms");
            for (Map<String, Object> r : rooms) {
                if (!Boolean.TRUE.equals(r.get("interactive"))) continue;
                String hay = (str(r, "roomNo") + " " + str(r, "label") + " " + floor.get("floorName")).toLowerCase();
                int score = 0;
                if (numToken != null && hay.contains(numToken)) score += 20;
                for (String k : keywords) {
                    if (k.length() > 1 && !Set.of("room", "floor", "block", "lab", "hall").contains(k) && hay.contains(k)) {
                        score += 6;
                    }
                }
                if (score >= 6) {
                    scored.add(Map.entry(score, new MapHighlight(
                            str(floor, "blockId"), str(floor, "blockName"),
                            str(floor, "floorKey"), str(floor, "floorName"),
                            str(r, "id"), str(r, "roomNo"), str(r, "label"),
                            floor.get("floorName") + " · " + r.get("label")
                    )));
                }
            }
        }
        scored.sort((a, b) -> Integer.compare(b.getKey(), a.getKey()));
        for (Map.Entry<Integer, MapHighlight> e : scored) {
            MapHighlight h = e.getValue();
            if (seen.add(h.floorKey() + ":" + h.roomId())) {
                out.add(h);
                if (out.size() >= 6) break;
            }
        }
        return out;
    }

    private List<Map<String, Object>> scoreAndPick(List<Map<String, Object>> rows, List<String> keywords, String qLow, int limit) {
        if (rows.isEmpty()) return List.of();
        List<Map.Entry<Integer, Map<String, Object>>> scored = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String hay = row.values().toString().toLowerCase();
            int score = 0;
            if (qLow.length() > 4 && hay.contains(qLow)) score += 10;
            for (String kw : keywords) {
                if (hay.contains(kw)) score += 3;
            }
            if (score > 0) scored.add(Map.entry(score, row));
        }
        scored.sort((a, b) -> Integer.compare(b.getKey(), a.getKey()));
        return scored.stream().limit(limit).map(Map.Entry::getValue).toList();
    }

    private List<Map<String, Object>> compactFaculty(List<Map<String, Object>> list) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> f : list) {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("name", f.get("name"));
            c.put("designation", f.get("designation"));
            c.put("department", f.get("department"));
            c.put("building", f.get("building"));
            c.put("floor", f.get("floor"));
            c.put("cabin", f.get("cabin"));
            c.put("email", f.get("email"));
            c.put("mobile", f.get("mobile"));
            Object sched = f.get("schedule");
            if (sched instanceof List<?> sl) {
                c.put("schedule", sl.subList(0, Math.min(10, sl.size())));
            }
            out.add(c);
        }
        return out;
    }

    private List<String> extractKeywords(String text) {
        return Arrays.stream(text.toLowerCase().replaceAll("[^a-z0-9\\s-]", " ").split("\\s+"))
                .filter(w -> w.length() > 1 && !STOP_WORDS.contains(w))
                .distinct()
                .limit(10)
                .toList();
    }

    private String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v == null ? "" : String.valueOf(v).trim();
    }
    private String defaultIfBlank(String s, String def) {
        return (s == null || s.isBlank()) ? def : s;
    }
    private String enc(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }
}
