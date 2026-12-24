package in.ac.bmsce.bmsathi.service;

import in.ac.bmsce.bmsathi.repository.NoticeRepository;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class WebKnowledgeService {

    private static final List<String> SEED_URLS = List.of(
            "https://bmsce.ac.in/",
            "https://bmsce.ac.in/home/About-BMSCE",
            "https://bmsce.ac.in/home/Administration",
            "https://bmsce.ac.in/home/Admission-Process",
            "https://bmsce.ac.in/home/Under-Graduation",
            "https://bmsce.ac.in/home/Post-Graduation",
            "https://bmsce.ac.in/home/Contact-us",
            "https://bmsce.ac.in/home/Life-at-BMSCE",
            "https://bmsce.ac.in/home/Syllabus",
            "https://bmsce.ac.in/home/Computer-Science-and-Engineering-About",
            "https://bmsce.ac.in/home/Information-Science-and-Engineering-About",
            "https://bmsce.ac.in/home/Electronics-and-Communication-Engineering-About"
    );

    private final NoticeRepository noticeRepo;

    public WebKnowledgeService(NoticeRepository noticeRepo) {
        this.noticeRepo = noticeRepo;
    }

    public Map<String, Object> syncOfficialWebsite() {
        int synced = 0;
        int failed = 0;
        for (String url : SEED_URLS) {
            try {
                Document doc = Jsoup.connect(url)
                        .userAgent("BMSathi-Campus-Assistant/1.0")
                        .timeout(8000)
                        .get();
                String title = doc.title().isBlank() ? url : doc.title().trim();
                doc.select("script, style, noscript, iframe, svg, header, footer, nav").remove();
                Set<String> lines = new LinkedHashSet<>();
                for (Element el : doc.select("h1, h2, h3, h4, p, li")) {
                    String txt = el.text().replaceAll("\\s+", " ").trim();
                    if (txt.length() >= 16) lines.add(txt);
                }
                String content = String.join("\n", lines);
                if (content.length() > 14000) content = content.substring(0, 14000);
                if (!content.isBlank()) {
                    noticeRepo.upsertWebKnowledge(url, title, content);
                    synced++;
                }
            } catch (Exception e) {
                failed++;
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("synced", synced);
        out.put("failed", failed);
        out.put("totalUrls", SEED_URLS.size());
        return out;
    }
}
