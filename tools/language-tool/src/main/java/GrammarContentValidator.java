import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.languagetool.*;
import org.languagetool.rules.RuleMatch;

/** Review candidates only. Deliberate errors are tracked separately and never used as answer keys. */
public final class GrammarContentValidator {
    record Origin(String area,String key) {}

    static String cell(String value) {
        String clean = value.replaceAll("[\\t\\r\\n]+"," ");
        return clean.matches("^[-=+@].*") ? "'" + clean : clean;
    }
    public static void main(String[] args) throws Exception {
        Path input = Path.of(args[0]), output = Path.of(args[1]);
        var groups = new LinkedHashMap<String,Map<String,List<Origin>>>();
        int skipped = 0;
        for (String line : Files.readAllLines(input)) {
            String[] parts = line.split("\\t",4);
            if (parts.length != 4 || !Set.of("en-US","fr").contains(parts[0])) throw new IOException("Invalid corpus");
            if (parts[1].equals("intentional")) { skipped++; continue; }
            groups.computeIfAbsent(parts[0], k -> new LinkedHashMap<>())
                .computeIfAbsent(parts[3], k -> new ArrayList<>()).add(new Origin(parts[1],parts[2]));
        }
        if (groups.size()!=2 || skipped==0) throw new IOException("Incomplete bilingual corpus");
        Path tmp = output.resolveSibling(output.getFileName()+".part");
        try (var writer = Files.newBufferedWriter(tmp)) {
            writer.write("Sprache\tBereich\tQuelle\tText\tRegel\tArt\tStart\tEnde\tHinweis\tVorschläge\n");
            for (var entry : groups.entrySet()) {
                var origins = entry.getValue();
                Set<String> kinds = new HashSet<>();
                origins.values().forEach(rows -> rows.forEach(o -> kinds.add(o.area)));
                if (!kinds.containsAll(Set.of("dialogue","grammar","academy","exam","writing","generated","template")))
                    throw new IOException("Missing content category: " + entry.getKey());
                var lt = new JLanguageTool(Languages.getLanguageForShortCode(entry.getKey()));
                int done = 0, hits = 0;
                for (var text : origins.keySet()) {
                    for (RuleMatch match : lt.check(text)) {
                        for (var source : origins.get(text)) {
                            if (match.getRule().getId().equals("UPPERCASE_SENTENCE_START") &&
                                (source.area.equals("word") || source.area.equals("generated") &&
                                origins.get(text).stream().anyMatch(o -> o.area.equals("word")))) continue;
                            writer.write(String.join("\t",entry.getKey(),source.area,cell(source.key),cell(text),
                                match.getRule().getId(),String.valueOf(match.getRule().getLocQualityIssueType()),
                                String.valueOf(match.getFromPos()),String.valueOf(match.getToPos()),
                                cell(match.getMessage()),cell(String.join(" | ",match.getSuggestedReplacements())))+"\n");
                            hits++;
                        }
                    }
                    if (++done % 1000 == 0) System.out.printf("%s %d/%d%n",entry.getKey(),done,origins.size());
                }
                System.out.printf("%s unique=%d reviewRows=%d%n",entry.getKey(),done,hits);
            }
        }
        Files.move(tmp,output,StandardCopyOption.REPLACE_EXISTING);
        System.out.printf("Intentional errors excluded=%d. Review findings in %s%n",skipped,output);
    }
}
