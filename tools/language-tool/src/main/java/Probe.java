import org.languagetool.JLanguageTool;
import org.languagetool.Languages;

public class Probe {
    public static void main(String[] args) throws Exception {
        for (String code : new String[]{"en-US","fr"}) {
            long start = System.nanoTime();
            var engine = new JLanguageTool(Languages.getLanguageForShortCode(code));
            String sample = code.equals("fr") ? "Elle sont ici." : "She go to school.";
            var matches = engine.check(sample);
            long warm = System.nanoTime();
            for (int i=0; i<20; i++) engine.check(sample);
            long end = System.nanoTime();
            Runtime r = Runtime.getRuntime();
            System.out.printf("%s matches=%d firstMs=%d warmMeanMs=%.2f usedMiB=%d%n",code,
                matches.size(), (warm-start)/1000000, (end-warm)/20000000.0,
                (r.totalMemory()-r.freeMemory())/1048576);
        }
    }
}
