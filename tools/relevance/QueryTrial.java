import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;
import nl.vdzon.hkh.zoekproeftuin.ZoekproeftuinApplication;
import nl.vdzon.hkh.zoekproeftuin.graph.GraphIndex;
import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence;
import nl.vdzon.hkh.zoekproeftuin.search.internal.*;
import nl.vdzon.hkh.zoekproeftuin.search.model.*;
import nl.vdzon.hkh.zoekproeftuin.source.TextIndex;
import nl.vdzon.hkh.zoekproeftuin.source.model.TextHit;
import org.springframework.boot.SpringApplication;
import org.slf4j.MDC;
import tools.jackson.databind.JsonNode;

/** Offline uitvoering van B op de bewaarde plannen, graphcodes en vraagvectoren van proef 42. */
class QueryTrial extends TrialSearch {
    static final Path trial = Path.of("prive/p42");
    final JsonNode nodes = json.readTree(trial.resolve("nodes.json").toFile());
    final JsonNode links = json.readTree(trial.resolve("links.json").toFile());
    final Map<Long,List<GraphEvidence>> graph;
    final TextIndex text;

    QueryTrial(TextIndex text, GraphIndex index) throws Exception {
        super(List.of());
        this.text = text;
        graph = index.evidence().stream().collect(Collectors.groupingBy(GraphEvidence::getDocumentId));
    }

    static JsonNode load(String kind, int number) throws Exception {
        for (int attempt=0; attempt<3; attempt++) {
            var path = trial.resolve(kind+"/"+number+"-"+attempt+".json");
            if (!Files.exists(path)) continue;
            var data = json.readTree(path.toFile());
            if (data.path("valid").asBoolean()) return data;
        }
        throw new IllegalStateException(kind+" "+number);
    }

    static List<String> terms(JsonNode plan, String... fields) {
        var items = new ArrayList<String>();
        for (String field : fields) for (var item : plan.get(field)) items.add(item.asString());
        return WordsKt.words(String.join(" ", items));
    }

    static Hit hit(long id, double score, String reason, String passage) {
        return new Hit(id,score,reason,passage,null,List.of());
    }

    static List<Hit> asHits(List<TextHit> rows) {
        return rows.stream().map(h -> hit(h.getDocumentId(),h.getScore(),h.getMatches(),"")).toList();
    }

    // maxBy in rankGraph voert de selector voor een enkele rij niet uit.
    // Test de woorden rechtstreeks, zonder de bestaande rangorde van A aan te passen.
    static boolean matches(GraphEvidence row,List<String> terms) {
        if (!Collections.disjoint(WordsKt.words(row.getLabel()),terms)) return true;
        return row.getDescription()!=null && !Collections.disjoint(WordsKt.words(row.getDescription()),terms);
    }

    // Alleen een knoop of verbinding met een woordtreffer kan extra punten krijgen.
    List<Hit> typedGraph(List<String> terms, Set<String> types) {
        var result = new ArrayList<Hit>();
        for (var rows : graph.values()) {
            var base = GraphRankingKt.rankGraph(rows,terms);
            if (base.isEmpty()) continue;
            var codes = new TreeSet<String>();
            for (var row : rows) {
                if (!matches(row,terms)) continue;
                codes.add(nodes.path(Long.toString(row.getNodeId())).asString(""));
                if (row.getDescription()!=null)
                    codes.add(links.path(Long.toString(row.getClaimId())).asString(""));
            }
            codes.retainAll(types);
            int bonus = codes.stream().anyMatch(c->c.startsWith("E")) ? 1 : 0;
            if (codes.stream().anyMatch(c->c.startsWith("R") || c.startsWith("G"))) bonus+=2;
            var h=base.getFirst();
            result.add(hit(h.getDocumentId(),h.getScore()+bonus,h.getReason()+" · "+codes+" +"+bonus,h.getPassage()));
        }
        return FusionKt.top(result);
    }

    static Future<Ranking> route(ExecutorService pool, String name, Callable<List<Hit>> query) {
        var id = MDC.get("queryId");
        return pool.submit(() -> {
            MDC.put("queryId",id);
            long start = System.nanoTime();
            try {
                var hits = query.call();
                return new Ranking(name,hits,(System.nanoTime()-start)/1000000,null);
            } finally { MDC.clear(); }
        });
    }

    void measure(int number) throws Exception {
        var plan = load("analysis",number).get("plan");
        var query = plan.get("semanticQuery").asString();
        queries.put(query,unit(json.treeToValue(load("vector",number).get("vectors").get(0),double[].class)));
        var exact = terms(plan,"entities","aliases","keywords","years");
        var fuzzy = terms(plan,"entities","aliases");
        if (fuzzy.isEmpty()) fuzzy = terms(plan,"keywords");
        var types = new HashSet<String>();
        for (var code : plan.get("types")) types.add(code.asString());
        long start = System.nanoTime();
        var routes = new ArrayList<Ranking>();
        try (var pool=Executors.newVirtualThreadPerTaskExecutor()) {
            var fuzzyTerms = fuzzy;
            var a = route(pool,"exact",()->asHits(text.exact(exact)));
            var b = route(pool,"fuzzy",()->asHits(text.fuzzy(fuzzyTerms)));
            var g = route(pool,"graph",()->typedGraph(exact,types));
            var v = route(pool,"vector",()->search(query).stream()
                .map(h->hit(h.getDocumentId(),h.getScore(),"Cosinus",h.getPassage())).toList());
            routes.add(a.get());
            routes.add(b.get());
            routes.add(g.get());
            routes.add(v.get());
        }
        long fusionStart = System.nanoTime();
        var combined = new Ranking("combined",FusionKt.fuse(routes),(System.nanoTime()-fusionStart)/1000000,null);
        var selected = Objects.requireNonNull(SelectionKt.shortlist(combined,routes,fuzzy.size()));
        routes.addFirst(combined);
        json.writeValue(trial.resolve("b"+number+".json").toFile(),Map.of("terms",exact,"fuzzy",fuzzy,
            "rankings",routes,"selectedIds",selected,"durationMs",(System.nanoTime()-start)/1000000));
    }

    // Dezelfde zoekwoorden zonder typebonus isoleren de invloed van de cataloguscodes.
    void checkGraph(int number) throws Exception {
        var data = json.readTree(trial.resolve("b"+number+".json").toFile());
        var terms = Arrays.asList(json.treeToValue(data.get("terms"),String[].class));
        var scores = typedGraph(terms,Set.of());
        json.writeValue(trial.resolve("plain"+number+".json").toFile(),scores);
    }

    public static void main(String[] args) throws Exception {
        try (var app=SpringApplication.run(ZoekproeftuinApplication.class,"--spring.profiles.active=trial",
                "--server.port=0","--spring.flyway.enabled=false","--spring.datasource.hikari.read-only=true")) {
            var bench=new QueryTrial(app.getBean(TextIndex.class),app.getBean(GraphIndex.class));
            for (int i=1;i<=100;i++) {
                MDC.put("queryId","p42-"+i);
                bench.measure(i);
                bench.checkGraph(i);
                MDC.clear();
            }
        }
    }
}
