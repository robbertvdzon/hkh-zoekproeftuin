import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import nl.vdzon.hkh.zoekproeftuin.ZoekproeftuinApplication;
import nl.vdzon.hkh.zoekproeftuin.graph.GraphIndex;
import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence;
import nl.vdzon.hkh.zoekproeftuin.search.internal.*;
import nl.vdzon.hkh.zoekproeftuin.search.model.*;
import nl.vdzon.hkh.zoekproeftuin.source.TextIndex;
import org.springframework.boot.SpringApplication;
import org.slf4j.MDC;

/** Proef 45. Alleen de vraag gaat naar de zoekroutes. Referenties blijven buiten de JVM. */
class ArchiveSearch extends TrialSearch {
    static final Path output = Path.of("prive/p45");
    final TextIndex text;
    final List<GraphEvidence> graph;
    final Map<String,List<Integer>> postings = new HashMap<>();

    ArchiveSearch(TextIndex text, GraphIndex graph) throws Exception {
        super(List.of());
        this.text = text;
        this.graph = graph.evidence();
        for (int i=0; i<passages.size(); i++) {
            for (var term : WordsKt.words(passages.get(i).text()))
                postings.computeIfAbsent(term, k -> new ArrayList<>()).add(i);
        }
    }

    // Pseudo-relevance feedback met bestaande vectoren. De drie startpassages zijn
    // gekozen op zeldzame woorden. Dit is geen onafhankelijke semantische vraagvector.
    double[] centroid(List<String> terms) {
        var weights = new HashMap<Integer,Double>();
        for (String term : terms) {
            var ids = postings.getOrDefault(term,List.of());
            double weight = Math.log(1.0 + (double)passages.size()/(ids.size()+1));
            for (int id : ids) weights.merge(id,weight,Double::sum);
        }
        if (weights.isEmpty()) return null;
        var vector = new double[1024];
        var seeds = weights.keySet().stream().sorted(Comparator
            .<Integer>comparingDouble(weights::get).reversed().thenComparingInt(i->i)).limit(3).toList();
        for (int id : seeds) {
            var values = passages.get(id).vector();
            for (int i=0;i<vector.length;i++) vector[i]+=weights.get(id)*values[i];
        }
        return unit(vector);
    }

    void measure(int number, String question) throws Exception {
        MDC.put("queryId","p45-"+number);
        try {
            var target = output.resolve("r"+number+".json");
            if (Files.exists(target)) return;
            var terms = WordsKt.words(question);
            var routes = new ArrayList<Ranking>();
            routes.add(new Ranking("exact",QueryTrial.asHits(text.exact(terms)),0,null));
            routes.add(new Ranking("fuzzy",QueryTrial.asHits(text.fuzzy(terms)),0,null));
            routes.add(new Ranking("graph",GraphRankingKt.rankGraph(graph,terms),0,null));
            var original = FusionKt.fuse(routes);
            var hits = queries.containsKey(question) ? search(question).stream()
                .map(h->QueryTrial.hit(h.getDocumentId(),h.getScore(),"Passagecentroïde",h.getPassage())).toList()
                : List.<Hit>of();
            routes.add(new Ranking("vector",hits,0,null));
            var combined = FusionKt.fuse(routes);
            var tmp = Files.createTempFile(output,"search",".tmp");
            json.writeValue(tmp.toFile(),Map.of("terms",terms,"rankings",routes,"baseline",original,"combined",combined));
            Files.move(tmp,target);
        } finally { MDC.clear(); }
    }

    public static void main(String[] args) throws Exception {
        try (var app=SpringApplication.run(ZoekproeftuinApplication.class,"--spring.profiles.active=trial",
                "--server.port=0","--spring.flyway.enabled=false","--spring.datasource.hikari.read-only=true");
             var pool=Executors.newFixedThreadPool(3)) {
            var bench=new ArchiveSearch(app.getBean(TextIndex.class),app.getBean(GraphIndex.class));
            var questions=Files.readAllLines(output.resolve("questions"));
            for (String q : questions) {
                var vector=bench.centroid(WordsKt.words(q));
                if (vector!=null) bench.queries.put(q,vector);
            }
            var jobs = new ArrayList<Future<?>>();
            for (int i=0;i<questions.size();i++) {
                int n=i+1;
                jobs.add(pool.submit(()->{bench.measure(n,questions.get(n-1));return null;}));
            }
            for (var job : jobs) job.get();
        }
    }
}
