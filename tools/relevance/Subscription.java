import java.io.*;
import java.util.Map;
import nl.vdzon.hkh.zoekproeftuin.codex.internal.CodexCli;
import tools.jackson.databind.ObjectMapper;

/** Offline proefadapter. Eén JSON-regel per opdracht, alleen via de bestaande abonnementsroute. */
class Subscription {
    public static void main(String[] args) throws IOException {
        var output = System.out;
        System.setOut(System.err);
        var json = new ObjectMapper();
        var client = new CodexCli(json, "codex");
        var input = new BufferedReader(new InputStreamReader(System.in));
        for (String line; (line = input.readLine()) != null;) {
            var task = json.readTree(line);
            long start = System.nanoTime();
            var answer = client.complete("gpt-6-luna", task.get("prompt").asString(), task.get("data").asString());
            if (answer == null) throw new IOException("Abonnementsroute gepauzeerd");
            output.println(json.writeValueAsString(Map.of("answer", answer,
                "ms", (System.nanoTime() - start) / 1000000)));
        }
    }
}
