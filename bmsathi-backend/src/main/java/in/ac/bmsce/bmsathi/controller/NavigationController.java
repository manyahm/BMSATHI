package in.ac.bmsce.bmsathi.controller;

import in.ac.bmsce.bmsathi.exception.ApiException;
import in.ac.bmsce.bmsathi.repository.CampusMapRepository;
import in.ac.bmsce.bmsathi.repository.FacultyRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/navigation")
public class NavigationController {

    private final CampusMapRepository mapRepo;
    private final FacultyRepository facultyRepo;

    public NavigationController(CampusMapRepository mapRepo, FacultyRepository facultyRepo) {
        this.mapRepo = mapRepo;
        this.facultyRepo = facultyRepo;
    }

    @GetMapping("/blocks")
    public Map<String, Object> blocks() {
        var blocks = mapRepo.findAllBlocks();
        return Map.of("success", true, "count", blocks.size(), "data", blocks);
    }

    @GetMapping("/facilities")
    public Map<String, Object> facilities() {
        var list = mapRepo.findAllFacilities();
        return Map.of("success", true, "count", list.size(), "data", list);
    }

    @GetMapping
    public Map<String, Object> allFloors(@RequestParam(value = "block", required = false) String block) {
        var floors = mapRepo.findAllFloors(block);
        var blocks = mapRepo.findAllBlocks();
        var facilities = mapRepo.findAllFacilities();
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("count", floors.size());
        res.put("blocks", blocks);
        res.put("facilities", facilities);
        res.put("data", floors);
        return res;
    }

    @SuppressWarnings("unchecked")
    @GetMapping("/search")
    public Map<String, Object> search(@RequestParam(value = "q", defaultValue = "") String q) {
        String term = q.trim().toLowerCase();
        if (term.isEmpty()) return Map.of("success", true, "count", 0, "matches", List.of());

        List<Map<String, Object>> matches = new ArrayList<>();
        List<Map<String, Object>> floors = mapRepo.findAllFloors(null);

        for (Map<String, Object> floor : floors) {
            List<Map<String, Object>> rooms = (List<Map<String, Object>>) floor.getOrDefault("rooms", List.of());
            for (Map<String, Object> r : rooms) {
                if (!Boolean.TRUE.equals(r.get("interactive"))) continue;
                String hay = (r.get("roomNo") + " " + r.get("label") + " " + r.get("type") + " "
                        + floor.get("floorName") + " " + floor.get("blockName")).toLowerCase();
                if (hay.contains(term)) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("blockId", floor.get("blockId"));
                    m.put("blockName", floor.get("blockName"));
                    m.put("floorKey", floor.get("floorKey"));
                    m.put("floorName", floor.get("floorName"));
                    m.put("floorNumber", floor.get("floorNumber"));
                    m.put("roomId", r.get("id"));
                    m.put("roomNo", r.get("roomNo"));
                    m.put("label", r.get("label"));
                    m.put("type", r.get("type"));
                    matches.add(m);
                }
            }
        }

        // Also match faculty cabins
        for (Map<String, Object> f : facultyRepo.search(term).stream().limit(8).toList()) {
            Object flObj = f.get("floor");
            if (!(flObj instanceof Number flNum)) continue;
            String building = String.valueOf(f.getOrDefault("building", "")).toLowerCase();
            String cabin = String.valueOf(f.getOrDefault("cabin", ""));
            for (Map<String, Object> floor : floors) {
                if (!building.isBlank() && !String.valueOf(floor.get("blockName")).toLowerCase().contains(building.contains("pg") ? "pg" : "pj")) continue;
                if (((Number) floor.get("floorNumber")).intValue() != flNum.intValue()) continue;
                List<Map<String, Object>> rooms = (List<Map<String, Object>>) floor.getOrDefault("rooms", List.of());
                Map<String, Object> hit = rooms.stream()
                        .filter(r -> Boolean.TRUE.equals(r.get("interactive")) && !String.valueOf(r.get("label")).toLowerCase().contains("toilet"))
                        .filter(r -> "cabin".equals(r.get("type")) || String.valueOf(r.get("label")).toLowerCase().contains("staff"))
                        .findFirst().orElse(null);
                if (hit != null) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("blockId", floor.get("blockId"));
                    m.put("blockName", floor.get("blockName"));
                    m.put("floorKey", floor.get("floorKey"));
                    m.put("floorName", floor.get("floorName"));
                    m.put("floorNumber", floor.get("floorNumber"));
                    m.put("roomId", hit.get("id"));
                    m.put("roomNo", hit.get("roomNo"));
                    m.put("label", hit.get("label"));
                    m.put("type", hit.get("type"));
                    m.put("note", f.get("name") + " · Cabin " + (cabin.isBlank() ? "Staff" : cabin));
                    matches.add(m);
                }
            }
        }

        return Map.of("success", true, "count", matches.size(), "matches", matches);
    }

    @GetMapping("/{floorKey}")
    public Map<String, Object> floor(@PathVariable String floorKey) {
        var f = mapRepo.findFloorByKey(floorKey)
                .orElseThrow(() -> ApiException.notFound("Floor not found."));
        return Map.of("success", true, "data", f);
    }

    @PostMapping("/{floorKey}/rooms")
    public ResponseEntity<Map<String, Object>> addRoom(@PathVariable String floorKey,
                                                       @RequestBody Map<String, Object> body) {
        String label = String.valueOf(body.getOrDefault("label", "")).trim();
        if (label.isEmpty()) throw ApiException.badRequest("Room label is required.");
        String roomCode = floorKey.toLowerCase() + "-" + System.currentTimeMillis();
        Map<String, Object> payload = new LinkedHashMap<>(body);
        payload.put("id", roomCode);
        payload.putIfAbsent("verificationStatus", "Admin Added");
        long id = mapRepo.insertRoom(floorKey, payload);
        if (id < 0) throw ApiException.notFound("Floor not found.");
        var updatedFloor = mapRepo.findFloorByKey(floorKey).orElseThrow();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("success", true, "room", payload, "data", updatedFloor));
    }

    @PutMapping("/{floorKey}/rooms/{roomId}")
    public Map<String, Object> updateRoom(@PathVariable String floorKey,
                                          @PathVariable String roomId,
                                          @RequestBody Map<String, Object> body) {
        if (mapRepo.updateRoom(floorKey, roomId, body) == 0) throw ApiException.notFound("Room not found.");
        var updatedFloor = mapRepo.findFloorByKey(floorKey).orElseThrow();
        return Map.of("success", true, "data", updatedFloor);
    }

    @DeleteMapping("/{floorKey}/rooms/{roomId}")
    public Map<String, Object> deleteRoom(@PathVariable String floorKey,
                                          @PathVariable String roomId) {
        if (mapRepo.deleteRoom(floorKey, roomId) == 0) throw ApiException.notFound("Room not found.");
        var updatedFloor = mapRepo.findFloorByKey(floorKey).orElseThrow();
        return Map.of("success", true, "data", updatedFloor);
    }
}
