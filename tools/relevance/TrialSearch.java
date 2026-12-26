import java.nio.file.*;
import java.util.*;
import nl.vdzon.hkh.zoekproeftuin.ZoekproeftuinApplication;
import nl.vdzon.hkh.zoekproeftuin.graph.GraphIndex;
import nl.vdzon.hkh.zoekproeftuin.search.internal.SearchDetails;
import nl.vdzon.hkh.zoekproeftuin.search.internal.SearchService;
import nl.vdzon.hkh.zoekproeftuin.search.model.SearchQuery;
import nl.vdzon.hkh.zoekproeftuin.source.TextIndex;
import nl.vdzon.hkh.zoekproeftuin.vector.VectorIndex;
import nl.vdzon.hkh.zoekproeftuin.vector.model.*;
import org.springframework.boot.SpringApplication;
import org.slf4j.MDC;
import tools.jackson.databind.ObjectMapper;

/** Offline herhaling van proef 39 met bewaarde OpenRouter-vectoren. Geen modelaanroepen. */
class TrialSearch implements VectorIndex {
    static final Path folder = Path.of(System.getProperty("hkh.search.folder","prive/p39"));
    static final int documents = Integer.getInteger("hkh.search.documents",250);
    static final ObjectMapper json = new ObjectMapper();
    record Passage(long id, String text, double[] vector) {}
    final List<Passage> passages = new ArrayList<>();
    final Map<String,double[]> queries = new HashMap<>();

    TrialSearch(List<String> questions) throws Exception {
        var chunks = json.readTree(folder.resolve("chunks.json").toFile());
        for (int i = 0; i < chunks.size(); i = passages.size()) {
            var vectors = vectors("c" + i);
            if (vectors.length == 0) throw new IllegalStateException("Lege batch");
            for (int j = 0; j < vectors.length; j++) {
                var chunk = chunks.get(i+j);
                passages.add(new Passage(chunk.get(0).asLong(), chunk.get(1).asString(), unit(vectors[j])));
            }
        }
        if (passages.size()!=chunks.size() || passages.stream().map(Passage::id).distinct().count()!=documents)
            throw new IllegalStateException("Onvolledige proefindex");
        for (int i = 0; i < questions.size(); i++)
            queries.put(questions.get(i), unit(vectors("q" + i)[0]));
    }

    private double[][] vectors(String key) throws Exception {
        var data = json.readTree(folder.resolve(key+".json").toFile());
        return json.treeToValue(data.get("vectors"), double[][].class);
    }

    static double[] unit(double[] values) {
        double norm = Math.sqrt(Arrays.stream(values).map(v -> v*v).sum());
        if (values.length!=1024 || !(norm>0)) throw new IllegalArgumentException();
        for (int i = 0; i < values.length; i++) values[i] /= norm;
        return values;
    }

    public IndexState status() { return new IndexState(documents,documents,"baai/bge-m3",false); }
    public IndexState build() { throw new UnsupportedOperationException(); }

    public List<VectorHit> search(String query) {
        var vector = queries.get(query);
        var best = new HashMap<Long,VectorHit>();
        var order = Comparator.comparingDouble(VectorHit::getScore).reversed().thenComparingLong(VectorHit::getDocumentId);
        for (var p : passages) {
            double cosine = 0;
            for (int j = 0; j < vector.length; j++) cosine += vector[j]*p.vector[j];
            best.merge(p.id, new VectorHit(p.id,p.text,cosine), java.util.function.BinaryOperator.minBy(order));
        }
        return best.values().stream().sorted(order).limit(50).toList();
    }

    public static void main(String[] args) throws Exception {
        var questions = Files.readAllLines(folder.resolve("questions")).stream()
            .map(line -> line.split("[|]")[1]).toList();
        var index = new TrialSearch(questions);
        try (var app = SpringApplication.run(ZoekproeftuinApplication.class, "--spring.profiles.active=trial",
                "--server.port=0", "--spring.flyway.enabled=false","--spring.datasource.hikari.read-only=true")) {
            var search = new SearchService(app.getBean(TextIndex.class),app.getBean(GraphIndex.class),
                index,app.getBean(SearchDetails.class));
            for (int i = 0; i < questions.size(); i++) {
                MDC.put("queryId", "p39-"+i);
                var result = search.search(new SearchQuery(questions.get(i)));
                if (result.getSelectedIds()==null) throw new IllegalStateException("Route uitgevallen");
                json.writeValue(folder.resolve("result"+i+".json").toFile(), result);
                MDC.clear();
            }
        }
    }
}
